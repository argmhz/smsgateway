package dk.marz.smsgateway.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** DB row tracking an event waiting for provider ack. */
@Entity(tableName = "pending_acks")
data class PendingAck(
    @PrimaryKey val key: String,
    val ref: String,
    val id: String,
    val createdAt: Long
)
