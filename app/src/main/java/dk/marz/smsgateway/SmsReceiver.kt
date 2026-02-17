package dk.marz.smsgateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import dk.marz.smsgateway.data.OutboxMessage
import dk.marz.smsgateway.data.OutboxRepository
import dk.marz.smsgateway.worker.OutboxFlushWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Receives incoming SMS and enqueues them for provider delivery. */
class SmsReceiver : BroadcastReceiver() {
    /** Handles SMS_RECEIVED and pushes to outbox. */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        CoroutineScope(Dispatchers.IO).launch {
            val repo = OutboxRepository.from(context)
            for (message in messages) {
                val from = message.displayOriginatingAddress ?: "unknown"
                val body = message.displayMessageBody ?: ""
                Log.d("SmsReceiver", "SMS from $from: $body")
                repo.enqueue(
                    OutboxMessage(
                        direction = "incoming",
                        address = from,
                        body = body,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
            OutboxFlushWorker.enqueue(context)
        }
    }
}
