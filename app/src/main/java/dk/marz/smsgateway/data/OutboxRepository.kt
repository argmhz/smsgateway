package dk.marz.smsgateway.data

import android.content.Context
import dk.marz.smsgateway.SmsgatewayApp

/** Repository wrapper for outbox operations. */
class OutboxRepository(private val dao: OutboxDao) {
    /** Enqueues a new outbox message. */
    suspend fun enqueue(message: OutboxMessage): Long = dao.insert(message)
    /** Lists all outbox messages. */
    suspend fun listAll(): List<OutboxMessage> = dao.listAll()
    /** Counts outbox messages. */
    suspend fun countAll(): Int = dao.countAll()
    /** Counts outbox messages as Flow. */
    fun countAllFlow() = dao.countAllFlow()
    /** Updates retry attempt metadata. */
    suspend fun updateAttempt(id: Long, attemptCount: Int, lastAttemptAt: Long) {
        dao.updateAttempt(id, attemptCount, lastAttemptAt)
    }
    /** Deletes outbox messages by id list. */
    suspend fun deleteByIds(ids: List<Long>) {
        if (ids.isNotEmpty()) dao.deleteByIds(ids)
    }

    companion object {
        /** Creates repository using app database. */
        fun from(context: Context): OutboxRepository {
            val app = context.applicationContext as SmsgatewayApp
            return OutboxRepository(app.database.outboxDao())
        }
    }
}
