package dk.marz.smsgateway.data

import android.content.Context
import dk.marz.smsgateway.SmsgatewayApp

/** Repository wrapper for send job operations. */
class SendJobRepository(private val dao: SendJobDao) {
    /** Inserts a job if not present. */
    suspend fun insert(job: SendJob) = dao.insert(job)
    /** Inserts multiple jobs if not present. */
    suspend fun insertAll(jobs: List<SendJob>) = dao.insertAll(jobs)
    /** Lists pending jobs. */
    suspend fun listPending(): List<SendJob> = dao.listPending()
    /** Counts pending jobs. */
    suspend fun countPending(): Int = dao.countPending()
    /** Counts pending jobs as Flow. */
    fun countPendingFlow() = dao.countPendingFlow()
    /** Updates retry attempt metadata. */
    suspend fun updateAttempt(jobId: String, attemptCount: Int, lastAttemptAt: Long) {
        dao.updateAttempt(jobId, attemptCount, lastAttemptAt)
    }
    /** Updates job status string. */
    suspend fun updateStatus(jobId: String, status: String) {
        dao.updateStatus(jobId, status)
    }
    /** Deletes a job by id. */
    suspend fun delete(jobId: String) = dao.deleteById(jobId)

    companion object {
        /** Creates repository using app database. */
        fun from(context: Context): SendJobRepository {
            val app = context.applicationContext as SmsgatewayApp
            return SendJobRepository(app.database.sendJobDao())
        }
    }
}
