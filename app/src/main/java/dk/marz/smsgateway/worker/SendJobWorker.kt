package dk.marz.smsgateway.worker

import android.content.Context
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dk.marz.smsgateway.AppStatus
import dk.marz.smsgateway.SmsgatewayApp
import dk.marz.smsgateway.data.SendJob
import dk.marz.smsgateway.data.SendJobRepository
import dk.marz.smsgateway.util.SettingsStore
import org.json.JSONObject
import kotlin.math.min
import kotlin.math.pow

/** Sends provider jobs via SmsManager and reports status over WS. */
class SendJobWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    /** Runs send-job processing and schedules retry if needed. */
    override suspend fun doWork(): Result {
        val settings = SettingsStore.load(applicationContext)
        if (settings.providerUrl.isBlank() || settings.providerToken.isBlank()) {
            AppStatus.setDisconnected("Mangler provider-konfiguration")
            return Result.retry()
        }

        val repo = SendJobRepository.from(applicationContext)
        val pending = repo.listPending()
        if (pending.isEmpty()) {
            AppStatus.setDetail("Online - klar til at sende")
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val eligible = pending.filter { isEligible(it, now) }
        if (eligible.isEmpty()) return Result.success()

        AppStatus.setDetail("Sender ${eligible.size} SMS-job(s)")

        val smsManager = getSmsManager()
        val app = applicationContext as SmsgatewayApp
        if (!app.wsClient.isConnected()) {
            AppStatus.setDisconnected("WS ikke forbundet")
            return Result.retry()
        }
        var minNextDelayMs: Long? = null

        for (job in eligible) {
            val ok = try {
                smsManager.sendTextMessage(job.to, null, job.body, null, null)
                true
            } catch (e: Exception) {
                Log.w("SendJobWorker", "SMS send failed: ${e.message}")
                false
            }

            if (!ok) {
                val attempts = job.attemptCount + 1
                val nextDelay = backoffMillis(attempts)
                repo.updateAttempt(job.jobId, attempts, now)
                minNextDelayMs = minNextDelayMs?.let { min(it, nextDelay) } ?: nextDelay
                continue
            }

            val reported = reportStatus(app, job, "sent")
            if (reported) {
                // wait for provider ack before delete
                app.wsClient.registerPendingAck("status:${job.jobId}")
            } else {
                repo.updateStatus(job.jobId, "sent")
                val attempts = job.attemptCount + 1
                val nextDelay = backoffMillis(attempts)
                repo.updateAttempt(job.jobId, attempts, now)
                minNextDelayMs = minNextDelayMs?.let { min(it, nextDelay) } ?: nextDelay
            }
        }

        if (minNextDelayMs != null) {
            enqueue(applicationContext, minNextDelayMs)
        }
        // Cleanup stale pending acks to avoid permanent blocking.
        AckTimeoutWorker.enqueue(applicationContext)
        return Result.success()
    }

    /** Reports job status over WS. */
    private fun reportStatus(
        app: SmsgatewayApp,
        job: SendJob,
        status: String
    ): Boolean {
        val payload = JSONObject()
            .put("id", job.jobId)
            .put("batchId", job.batchId)
            .put("status", status)
            .put("timestamp", System.currentTimeMillis())
        return app.wsClient.sendEvent("status", payload)
    }

    /** Returns a suitable SmsManager instance for the default subscription. */
    private fun getSmsManager(): SmsManager {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            applicationContext.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getSmsManagerForSubscriptionId(
                SubscriptionManager.getDefaultSmsSubscriptionId()
            )
        }
    }

    /** Checks whether a job is ready for retry based on backoff. */
    private fun isEligible(job: SendJob, now: Long): Boolean {
        if (job.attemptCount == 0) return true
        val waitMs = backoffMillis(job.attemptCount)
        return now - job.lastAttemptAt >= waitMs
    }

    /** Computes exponential backoff delay for failed sends. */
    private fun backoffMillis(attempts: Int): Long {
        val base = 5_000L
        val max = 60 * 60 * 1000L
        val exp = 2.0.pow(attempts.toDouble())
        return min((base * exp).toLong(), max)
    }

    companion object {
        private const val UNIQUE_WORK = "send_job_worker"

        /** Enqueues a one-time worker run with optional delay. */
        fun enqueue(context: Context, delayMs: Long? = null) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val builder = OneTimeWorkRequestBuilder<SendJobWorker>()
                .setConstraints(constraints)

            if (delayMs != null && delayMs > 0) {
                builder.setInitialDelay(delayMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            }

            val work = builder.build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.KEEP, work)
        }
    }
}
