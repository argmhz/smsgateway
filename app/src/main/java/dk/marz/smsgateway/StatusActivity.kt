package dk.marz.smsgateway

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.appbar.MaterialToolbar
import dk.marz.smsgateway.data.OutboxRepository
import dk.marz.smsgateway.data.PendingAckRepository
import dk.marz.smsgateway.data.SendJobRepository
import dk.marz.smsgateway.util.SettingsStore
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Shows detailed connection status, pong timing, and queue counters. */
class StatusActivity : AppCompatActivity() {
    /** Initializes UI and subscribes to status and DB counters. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_status)

        val toolbar = findViewById<MaterialToolbar>(R.id.status_toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val headline = findViewById<TextView>(R.id.status_headline)
        val detail = findViewById<TextView>(R.id.status_detail)
        val meta = findViewById<TextView>(R.id.status_meta)
        val tokenStatus = findViewById<TextView>(R.id.token_status)

        var countsText = ""
        var lastState: StatusState? = null

        /** Renders meta line with pong age, error, and counters. */
        fun renderMeta(state: StatusState, counts: String) {
            val pong = state.lastPongAt?.let { ts ->
                val seconds = ((System.currentTimeMillis() - ts) / 1000).coerceAtLeast(0)
                "pong for ${seconds}s siden"
            } ?: "ingen pong"
            val err = state.lastError?.let { " • fejl: $it" } ?: ""
            meta.text = "Seneste ping/pong: $pong$err$counts"
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    AppStatus.state.collectLatest { state ->
                        lastState = state
                        headline.text = state.headline
                        detail.text = state.detail
                        detail.visibility = if (state.detail.isBlank()) View.GONE else View.VISIBLE
                        renderMeta(state, countsText)
                    }
                }
                launch {
                    val outboxFlow = OutboxRepository.from(this@StatusActivity).countAllFlow()
                    val jobsFlow = SendJobRepository.from(this@StatusActivity).countPendingFlow()
                    val ackFlow = PendingAckRepository.from(this@StatusActivity).countAllFlow()
                    combine(outboxFlow, jobsFlow, ackFlow) { outbox, jobs, acks ->
                        " • kø: $outbox • jobs: $jobs • ack: $acks"
                    }.collectLatest { counts ->
                        countsText = counts
                        lastState?.let { renderMeta(it, countsText) }
                    }
                }
                launch {
                    val settings = SettingsStore.load(this@StatusActivity)
                    val hasToken = settings.providerToken.isNotBlank()
                    tokenStatus.text = if (hasToken) {
                        getString(R.string.token_status_set)
                    } else {
                        getString(R.string.token_status_missing)
                    }
                }
            }
        }
    }

    /** Handles toolbar back navigation. */
    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
