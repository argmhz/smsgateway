package dk.marz.smsgateway.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** DAO for pending ack records. */
@Dao
interface PendingAckDao {
    /** Inserts or replaces a pending ack. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(pending: PendingAck)

    /** Counts all pending acks. */
    @Query("SELECT COUNT(*) FROM pending_acks")
    suspend fun countAll(): Int

    /** Counts pending acks as a Flow for UI updates. */
    @Query("SELECT COUNT(*) FROM pending_acks")
    fun countAllFlow(): Flow<Int>

    /** Lists pending acks older than a given timestamp. */
    @Query("SELECT * FROM pending_acks WHERE createdAt < :cutoffMs")
    suspend fun listOlderThan(cutoffMs: Long): List<PendingAck>

    /** Deletes a pending ack by key. */
    @Query("DELETE FROM pending_acks WHERE key = :key")
    suspend fun deleteByKey(key: String)
}
