package dk.marz.smsgateway

import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import androidx.appcompat.app.AppCompatActivity
import dk.marz.smsgateway.util.ProviderSettings
import dk.marz.smsgateway.util.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dk.marz.smsgateway.SmsgatewayApp

/** Allows configuring provider URL/token and testing WS connection. */
class SettingsActivity : AppCompatActivity() {
    /** Initializes UI, loads settings, and wires actions. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val toolbar = findViewById<MaterialToolbar>(R.id.settings_toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val urlInput = findViewById<EditText>(R.id.input_provider_url)
        val tokenInput = findViewById<EditText>(R.id.input_provider_token)
        val ackInput = findViewById<EditText>(R.id.input_ack_timeout)
        val saveButton = findViewById<MaterialButton>(R.id.btn_save_settings)
        val testButton = findViewById<MaterialButton>(R.id.btn_test_connection)

        val current = SettingsStore.load(this)
        urlInput.setText(current.providerUrl)
        tokenInput.setText(current.providerToken)
        ackInput.setText(current.ackTimeoutMinutes.toString())

        saveButton.setOnClickListener {
            val settings = ProviderSettings(
                providerUrl = urlInput.text.toString().trim(),
                providerToken = tokenInput.text.toString().trim(),
                ackTimeoutMinutes = ackInput.text.toString().toIntOrNull() ?: 60
            )
            SettingsStore.save(this, settings)
            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
            val app = application as SmsgatewayApp
            if (settings.providerUrl.isBlank()) {
                return@setOnClickListener
            }
            app.wsClient.connect(settings.providerUrl, settings.providerToken)
        }

        testButton.setOnClickListener {
            val url = urlInput.text.toString().trim()
            val token = tokenInput.text.toString().trim()
            if (url.isBlank() || token.isBlank()) {
                Toast.makeText(this, R.string.missing_config, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            testButton.isEnabled = false
            CoroutineScope(Dispatchers.IO).launch {
                val ok = testConnection()
                withContext(Dispatchers.Main) {
                    testButton.isEnabled = true
                    val msg = if (ok) R.string.test_ok else R.string.test_failed
                    Toast.makeText(this@SettingsActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /** Handles toolbar back navigation. */
    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    /** Sends a ping event over WS to validate connectivity. */
    private fun testConnection(): Boolean {
        val app = application as SmsgatewayApp
        val payload = org.json.JSONObject()
        return app.wsClient.sendEvent("ping", payload)
    }
}
