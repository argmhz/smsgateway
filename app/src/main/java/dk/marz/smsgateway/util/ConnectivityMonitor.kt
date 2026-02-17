package dk.marz.smsgateway.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dk.marz.smsgateway.AppStatus
import dk.marz.smsgateway.SmsgatewayApp
import dk.marz.smsgateway.util.SettingsStore

/** Observes network state and connects/disconnects WS accordingly. */
class ConnectivityMonitor(context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val appContext = context.applicationContext

    private val callback = object : ConnectivityManager.NetworkCallback() {
        /** Called when network becomes available. */
        override fun onAvailable(network: Network) {
            AppStatus.setDetail("Online - genopkobler")
            val settings = SettingsStore.load(appContext)
            if (settings.providerUrl.isNotBlank() && settings.providerToken.isNotBlank()) {
                val app = appContext as SmsgatewayApp
                app.wsClient.connect(settings.providerUrl, settings.providerToken)
            }
        }

        /** Called when network is lost. */
        override fun onLost(network: Network) {
            val app = appContext as SmsgatewayApp
            app.wsClient.disconnect()
            AppStatus.setDetail("Offline - gemmer i kø")
        }
    }

    /** Registers network callbacks and sets initial state. */
    fun register() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, callback)
        updateInitialState()
    }

    /** Updates status based on current network availability. */
    private fun updateInitialState() {
        val network = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(network)
        if (capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true) {
            AppStatus.setDetail("Online - genopkobler")
            val settings = SettingsStore.load(appContext)
            if (settings.providerUrl.isNotBlank() && settings.providerToken.isNotBlank()) {
                val app = appContext as SmsgatewayApp
                app.wsClient.connect(settings.providerUrl, settings.providerToken)
            }
        } else {
            val app = appContext as SmsgatewayApp
            app.wsClient.disconnect()
            AppStatus.setDetail("Offline - gemmer i kø")
        }
    }
}
