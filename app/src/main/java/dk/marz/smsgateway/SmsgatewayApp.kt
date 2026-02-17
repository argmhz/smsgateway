package dk.marz.smsgateway

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import dk.marz.smsgateway.data.AppDatabase
import dk.marz.smsgateway.util.ConnectivityMonitor
import dk.marz.smsgateway.util.SettingsStore
import dk.marz.smsgateway.ws.WsClient

/** Application singleton that initializes DB, WS client, and services. */
class SmsgatewayApp : Application() {
    lateinit var database: AppDatabase
        private set

    private lateinit var connectivityMonitor: ConnectivityMonitor
    lateinit var wsClient: WsClient
        private set

    /** Initializes core singletons and starts the gateway service. */
    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.build(this)
        wsClient = WsClient(this)
        connectivityMonitor = ConnectivityMonitor(this)
        connectivityMonitor.register()

        val serviceIntent = Intent(this, GatewayService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)
    }
}
