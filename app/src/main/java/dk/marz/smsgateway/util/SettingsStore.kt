package dk.marz.smsgateway.util

import android.content.Context

/** Provider configuration stored in local preferences. */
data class ProviderSettings(
    val providerUrl: String,
    val providerToken: String,
    val ackTimeoutMinutes: Int
)

/** Loads and saves provider settings in SharedPreferences. */
object SettingsStore {
    private const val PREFS = "smsgateway_settings"
    private const val KEY_URL = "provider_url"
    private const val KEY_TOKEN = "provider_token"
    private const val KEY_ACK_TIMEOUT_MIN = "ack_timeout_min"

    /** Loads provider settings from preferences. */
    fun load(context: Context): ProviderSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ProviderSettings(
            providerUrl = prefs.getString(KEY_URL, "") ?: "",
            providerToken = prefs.getString(KEY_TOKEN, "") ?: "",
            ackTimeoutMinutes = prefs.getInt(KEY_ACK_TIMEOUT_MIN, 60)
        )
    }

    /** Saves provider settings to preferences. */
    fun save(context: Context, settings: ProviderSettings) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_URL, settings.providerUrl)
            .putString(KEY_TOKEN, settings.providerToken)
            .putInt(KEY_ACK_TIMEOUT_MIN, settings.ackTimeoutMinutes)
            .apply()
    }
}
