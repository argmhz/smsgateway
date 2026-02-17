package dk.marz.smsgateway.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** DAO for provider send jobs. */
@Dao
interface SendJobDao {
    /** Inserts a job if it does not already exist. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(job: SendJob)

    /** Inserts multiple jobs if they do not already exist. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(jobs: List<SendJob>)

    /** Lists pending jobs. */
    @Query("SELECT * FROM send_jobs WHERE status = 'pending' ORDER BY jobId ASC")
    suspend fun listPending(): List<SendJob>

    /** Counts pending jobs. */
    @Query("SELECT COUNT(*) FROM send_jobs WHERE status = 'pending'")
    suspend fun countPending(): Int

    /** Counts pending jobs as a Flow for UI updates. */
    @Query("SELECT COUNT(*) FROM send_jobs WHERE status = 'pending'")
    fun countPendingFlow(): Flow<Int>

    /** Updates retry attempt metadata for a job. */
    @Query("UPDATE send_jobs SET attemptCount = :attemptCount, lastAttemptAt = :lastAttemptAt WHERE jobId = :jobId")
    suspend fun updateAttempt(jobId: String, attemptCount: Int, lastAttemptAt: Long)

    /** Updates job status. */
    @Query("UPDATE send_jobs SET status = :status WHERE jobId = :jobId")
    suspend fun updateStatus(jobId: String, status: String)

    /** Deletes a job by id. */
    @Query("DELETE FROM send_jobs WHERE jobId = :jobId")
    suspend fun deleteById(jobId: String)
}
