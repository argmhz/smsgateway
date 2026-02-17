package dk.marz.smsgateway.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dk.marz.smsgateway.data.PendingAckRepository
import dk.marz.smsgateway.worker.OutboxFlushWorker
import dk.marz.smsgateway.worker.SendJobWorker
import dk.marz.smsgateway.util.SettingsStore

/** Cleans up stale pending acks and re-queues work for retry. */
class AckTimeoutWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    /** Scans for old pending acks and re-enqueues related work. */
    override suspend fun doWork(): Result {
        val repo = PendingAckRepository.from(applicationContext)
        val timeoutMin = SettingsStore.load(applicationContext).ackTimeoutMinutes
        val cutoff = System.currentTimeMillis() - (timeoutMin.toLong() * 60 * 1000L)
        val stale = repo.listOlderThan(cutoff)
        for (ack in stale) {
            repo.deleteByKey(ack.key)
            when (ack.ref) {
                "incoming_sms" -> OutboxFlushWorker.enqueue(applicationContext)
                "status" -> SendJobWorker.enqueue(applicationContext)
            }
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "ack_timeout_worker"
        /** Enqueues a cleanup worker run (at most one at a time). */
        fun enqueue(context: Context) {
            val work = OneTimeWorkRequestBuilder<AckTimeoutWorker>().build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.KEEP, work)
        }
    }
}
