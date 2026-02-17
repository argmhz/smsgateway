package dk.marz.smsgateway.data

import android.content.Context
import dk.marz.smsgateway.SmsgatewayApp

/** Repository wrapper for pending ack operations. */
class PendingAckRepository(private val dao: PendingAckDao) {
    /** Inserts or replaces a pending ack. */
    suspend fun insert(pending: PendingAck) = dao.insert(pending)
    /** Counts pending acks. */
    suspend fun countAll(): Int = dao.countAll()
    /** Counts pending acks as Flow. */
    fun countAllFlow() = dao.countAllFlow()
    /** Lists pending acks older than a given timestamp. */
    suspend fun listOlderThan(cutoffMs: Long) = dao.listOlderThan(cutoffMs)
    /** Deletes a pending ack by key. */
    suspend fun deleteByKey(key: String) = dao.deleteByKey(key)

    companion object {
        /** Creates repository using app database. */
        fun from(context: Context): PendingAckRepository {
            val app = context.applicationContext as SmsgatewayApp
            return PendingAckRepository(app.database.pendingAckDao())
        }
    }
}
