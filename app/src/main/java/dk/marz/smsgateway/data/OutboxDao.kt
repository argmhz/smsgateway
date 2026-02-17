package dk.marz.smsgateway.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** DAO for outbox messages. */
@Dao
interface OutboxDao {
    /** Inserts a new outbox message and returns its id. */
    @Insert
    suspend fun insert(message: OutboxMessage): Long

    /** Lists all outbox messages in FIFO order. */
    @Query("SELECT * FROM outbox ORDER BY timestamp ASC")
    suspend fun listAll(): List<OutboxMessage>

    /** Counts all outbox messages. */
    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun countAll(): Int

    /** Counts outbox messages as a Flow for UI updates. */
    @Query("SELECT COUNT(*) FROM outbox")
    fun countAllFlow(): Flow<Int>

    /** Updates retry attempt metadata for a message. */
    @Query("UPDATE outbox SET attemptCount = :attemptCount, lastAttemptAt = :lastAttemptAt WHERE id = :id")
    suspend fun updateAttempt(id: Long, attemptCount: Int, lastAttemptAt: Long)

    /** Deletes outbox messages by id list. */
    @Query("DELETE FROM outbox WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
