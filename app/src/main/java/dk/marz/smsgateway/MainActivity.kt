package dk.marz.smsgateway

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dk.marz.smsgateway.ui.DotIndicatorView
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle

/** Entry screen showing basic connection status and navigation. */
class MainActivity : AppCompatActivity() {
    /** Requests SMS permissions at runtime and shows a toast on denial. */
    private val requestSmsPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { !it }) {
            Toast.makeText(this, R.string.permission_required, Toast.LENGTH_SHORT).show()
        }
    }

    /** Initializes UI, permissions, and status observers. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val settingsButton = findViewById<Button>(R.id.btn_open_settings)
        val statusButton = findViewById<Button>(R.id.btn_open_status)
        val statusText = findViewById<TextView>(R.id.status_text)
        val statusDetail = findViewById<TextView>(R.id.status_detail)
        val statusDot = findViewById<DotIndicatorView>(R.id.status_dot)

        if (!hasAllSmsPermissions()) {
            requestSmsPermissions.launch(
                arrayOf(
                    android.Manifest.permission.SEND_SMS,
                    android.Manifest.permission.RECEIVE_SMS,
                    android.Manifest.permission.READ_SMS
                )
            )
        }

        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        statusButton.setOnClickListener {
            startActivity(Intent(this, StatusActivity::class.java))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    AppStatus.state.collectLatest { state ->
                        val connected = (application as SmsgatewayApp).wsClient.isConnectedStable()
                        val connecting = state.headline == "Forbinder"
                        statusText.text = state.headline
                        statusDetail.text = state.detail
                        statusDetail.visibility = if (state.detail.isBlank()) View.GONE else View.VISIBLE
                        statusDot.setState(connected, connecting)
                    }
                }
            }
        }
    }

    /** Checks if all required SMS permissions are granted. */
    private fun hasAllSmsPermissions(): Boolean {
        val perms = arrayOf(
            android.Manifest.permission.SEND_SMS,
            android.Manifest.permission.RECEIVE_SMS,
            android.Manifest.permission.READ_SMS
        )
        return perms.all { perm ->
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }
    }
}
