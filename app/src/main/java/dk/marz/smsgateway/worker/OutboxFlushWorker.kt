package dk.marz.smsgateway.worker

import android.content.Context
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
import dk.marz.smsgateway.data.OutboxRepository
import dk.marz.smsgateway.util.SettingsStore
import org.json.JSONObject
import kotlin.math.min
import kotlin.math.pow

/** Sends outbox messages to provider over WS with retry/backoff. */
class OutboxFlushWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    /** Runs the outbox flush cycle and schedules retry if needed. */
    override suspend fun doWork(): Result {
        val repo = OutboxRepository.from(applicationContext)
        val settings = SettingsStore.load(applicationContext)

        if (settings.providerUrl.isBlank() || settings.providerToken.isBlank()) {
            AppStatus.setDisconnected("Mangler provider-konfiguration")
            return Result.retry()
        }

        val outbox = repo.listAll()
        if (outbox.isEmpty()) {
            AppStatus.setDetail("Online - klar til at sende")
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val eligible = outbox.filter { isEligible(it, now) }
        if (eligible.isEmpty()) {
            AppStatus.setConnected("Afventer retry (backoff)")
            return Result.success()
        }

        AppStatus.setDetail("Sender ${eligible.size} beskeder")

        val app = applicationContext as SmsgatewayApp
        if (!app.wsClient.isConnected()) {
            AppStatus.setDisconnected("WS ikke forbundet")
            return Result.retry()
        }
        var minNextDelayMs: Long? = null
        for (message in eligible) {
            val ok = sendToProvider(app, message)
            if (!ok) {
                Log.w("OutboxFlushWorker", "Send failed for ${message.id}")
                val attempts = message.attemptCount + 1
                val nextDelay = backoffMillis(attempts)
                repo.updateAttempt(message.id, attempts, now)
                minNextDelayMs = minNextDelayMs?.let { min(it, nextDelay) } ?: nextDelay
                continue
            }
            // wait for provider ack before delete
            app.wsClient.registerPendingAck("incoming_sms:${message.id}")
        }

        if (minNextDelayMs != null) {
            AppStatus.setDetail("Nogle beskeder fejlede - prøver igen")
            enqueue(applicationContext, minNextDelayMs)
        } else {
            AppStatus.setDetail("Online - klar til at sende")
        }
        // Cleanup stale pending acks to avoid permanent blocking.
        AckTimeoutWorker.enqueue(applicationContext)
        return Result.success()
    }

    /** Checks whether a message is ready for retry based on backoff. */
    private fun isEligible(message: dk.marz.smsgateway.data.OutboxMessage, now: Long): Boolean {
        if (message.attemptCount == 0) return true
        val waitMs = backoffMillis(message.attemptCount)
        return now - message.lastAttemptAt >= waitMs
    }

    /** Computes exponential backoff delay for failed sends. */
    private fun backoffMillis(attempts: Int): Long {
        val base = 5_000L
        val max = 60 * 60 * 1000L
        val exp = 2.0.pow(attempts.toDouble())
        return min((base * exp).toLong(), max)
    }

    /** Sends an incoming SMS event over WS. */
    private fun sendToProvider(
        app: SmsgatewayApp,
        message: dk.marz.smsgateway.data.OutboxMessage
    ): Boolean {
        val payload = JSONObject()
            .put("id", message.id)
            .put("direction", message.direction)
            .put("address", message.address)
            .put("body", message.body)
            .put("timestamp", message.timestamp)
        return app.wsClient.sendEvent("incoming_sms", payload)
    }

    companion object {
        private const val UNIQUE_WORK = "outbox_flush"

        /** Enqueues a one-time worker run with optional delay. */
        fun enqueue(context: Context, delayMs: Long? = null) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val builder = OneTimeWorkRequestBuilder<OutboxFlushWorker>()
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
