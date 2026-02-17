package dk.marz.smsgateway.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** DB row representing a provider send job. */
@Entity(tableName = "send_jobs")
data class SendJob(
    @PrimaryKey val jobId: String,
    val batchId: String?,
    val to: String,
    val body: String,
    val status: String = "pending",
    val attemptCount: Int = 0,
    val lastAttemptAt: Long = 0
)
