package dk.marz.smsgateway.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** DB row representing an SMS event pending delivery to provider. */
@Entity(tableName = "outbox")
data class OutboxMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: String,
    val address: String,
    val body: String,
    val timestamp: Long,
    val attemptCount: Int = 0,
    val lastAttemptAt: Long = 0
)
