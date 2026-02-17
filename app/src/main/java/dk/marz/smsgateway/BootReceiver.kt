package dk.marz.smsgateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dk.marz.smsgateway.util.SettingsStore

/** Starts the gateway service after device boot if settings are present. */
class BootReceiver : BroadcastReceiver() {
    /** Receives BOOT_COMPLETED and starts the foreground service. */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val settings = SettingsStore.load(context)
        if (settings.providerUrl.isBlank() || settings.providerToken.isBlank()) return
        val serviceIntent = Intent(context, GatewayService::class.java)
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
