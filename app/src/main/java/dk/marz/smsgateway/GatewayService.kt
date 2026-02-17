package dk.marz.smsgateway

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dk.marz.smsgateway.util.SettingsStore

/** Foreground service to keep the gateway and WS alive in background. */
class GatewayService : Service() {
    /** Starts foreground notification and connects WS if configured. */
    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())

        val settings = SettingsStore.load(this)
        if (settings.providerUrl.isNotBlank() && settings.providerToken.isNotBlank()) {
            val app = application as SmsgatewayApp
            app.wsClient.connect(settings.providerUrl, settings.providerToken)
        }
    }

    /** Ensures the service is restarted by the system if killed. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    /** No binding is provided. */
    override fun onBind(intent: Intent?): IBinder? = null

    /** Builds the persistent foreground notification. */
    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle(getString(R.string.app_name))
        .setContentText(getString(R.string.service_running))
        .setSmallIcon(android.R.drawable.stat_notify_chat)
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .also { ensureChannel() }
        .build()

    /** Creates the notification channel on Android O+. */
    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.service_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "smsgateway_service"
        private const val NOTIFICATION_ID = 1001
    }
}
