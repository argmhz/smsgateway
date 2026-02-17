package dk.marz.smsgateway

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Represents the current UI-visible connection and health state. */
data class StatusState(
    val connected: Boolean,
    val headline: String,
    val detail: String,
    val lastError: String? = null,
    val lastPongAt: Long? = null
)

/** Global holder for app status and UI binding. */
object AppStatus {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(
        StatusState(
            connected = false,
            headline = "Ikke forbundet",
            detail = "Venter på forbindelse til provider",
            lastError = null,
            lastPongAt = null
        )
    )
    val state: StateFlow<StatusState> = _state

    /** Replaces the entire status state. */
    fun update(state: StatusState) {
        _state.value = state
    }

    /** Marks the app as connected with a detail message. */
    fun setConnected(detail: String) {
        _state.value = _state.value.copy(
            connected = true,
            headline = "Forbundet",
            detail = detail,
            lastError = null
        )

        if (detail == "Online - klar til at sende") {
            val currentDetail = detail
            mainHandler.postDelayed({
                val now = _state.value
                if (now.detail == currentDetail) {
                    _state.value = now.copy(detail = "")
                }
            }, 3000)
        }
    }

    /** Marks the app as disconnected with optional error text. */
    fun setDisconnected(detail: String, error: String? = null) {
        _state.value = _state.value.copy(
            connected = false,
            headline = "Ikke forbundet",
            detail = detail,
            lastError = error
        )
    }

    /** Marks the app as connecting/reconnecting. */
    fun setConnecting(detail: String) {
        _state.value = _state.value.copy(
            connected = false,
            headline = "Forbinder",
            detail = detail
        )
    }

    /** Records the last pong timestamp. */
    fun setLastPong(ts: Long) {
        _state.value = _state.value.copy(lastPongAt = ts)
    }

    /** Updates only the detail line without changing connected/headline. */
    fun setDetail(detail: String) {
        _state.value = _state.value.copy(detail = detail)
    }
}
