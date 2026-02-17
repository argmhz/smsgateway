package dk.marz.smsgateway.ws

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import dk.marz.smsgateway.AppStatus
import dk.marz.smsgateway.data.SendJob
import dk.marz.smsgateway.data.SendJobRepository
import dk.marz.smsgateway.worker.SendJobWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

/** WebSocket client that handles connection, events, and reconnect logic. */
class WsClient(private val context: Context) {
    // WebSocket client with reconnect + heartbeat (ping/pong).
    private val client = OkHttpClient()
    private var socket: WebSocket? = null
    private var currentUrl: String = ""
    private var currentToken: String = ""
    @Volatile private var connected: Boolean = false
    @Volatile private var lastConnectedAt: Long = 0L
    @Volatile private var stableConnected: Boolean = false
    private var stalePongCount = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private var reconnectAttempt = 0
    private var reconnectScheduled = false
    private var heartbeatScheduled = false
    private var lastPongAt: Long = 0
    private val heartbeatIntervalMs = 10_000L
    private val heartbeatTimeoutMs = 25_000L
    private val pendingAcks = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** Connects to provider WS using base URL and token. */
    fun connect(baseUrl: String, token: String) {
        if (baseUrl.isBlank() || token.isBlank()) return
        currentToken = token
        val wsUrl = try {
            normalizeWsUrl(baseUrl)
        } catch (e: IllegalArgumentException) {
            AppStatus.setDisconnected("Ugyldig URL")
            return
        }
        currentUrl = wsUrl
        socket?.close(1000, "reconnect")

        val request = try {
            Request.Builder()
                .url(currentUrl)
                .addHeader("Authorization", "Bearer $token")
                .build()
        } catch (e: IllegalArgumentException) {
            AppStatus.setDisconnected("Ugyldig URL")
            return
        }

        socket = client.newWebSocket(request, listener)
        AppStatus.setConnecting("Forbinder til provider")
    }

    /** Closes the WS connection and resets state. */
    fun disconnect() {
        socket?.close(1000, "manual")
        socket = null
        connected = false
        reconnectAttempt = 0
        heartbeatScheduled = false
        AppStatus.setDisconnected("Afkoblet")
    }

    /** Returns current WS connection state. */
    fun isConnected(): Boolean = connected

    /** Returns a debounced connection state to avoid UI flicker. */
    fun isConnectedStable(): Boolean = stableConnected

    /** Sends an event with payload over the WS connection. */
    fun sendEvent(event: String, payload: JSONObject): Boolean {
        val ws = socket ?: return false
        val message = JSONObject()
            .put("event", event)
            .put("payload", payload)
        return ws.send(message.toString())
    }

    private val listener = object : WebSocketListener() {
        /** Updates state when WS connects. */
        override fun onOpen(webSocket: WebSocket, response: Response) {
            connected = true
            lastConnectedAt = System.currentTimeMillis()
            reconnectAttempt = 0
            lastPongAt = System.currentTimeMillis()
            stalePongCount = 0
            stableConnected = true
            scheduleHeartbeat()
            AppStatus.setConnected("WS forbundet")
        }

        /** Dispatches incoming text messages. */
        override fun onMessage(webSocket: WebSocket, text: String) {
            handleMessage(text)
        }

        /** Updates state when WS closes. */
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            connected = false
            AppStatus.setDisconnected("WS lukket", reason)
            scheduleReconnect("WS lukket")
        }

        /** Updates state when WS fails. */
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.w("WsClient", "WS failure: ${t.message}")
            connected = false
            AppStatus.setDisconnected("WS fejl - prøver igen", t.message)
            scheduleReconnect(t.message ?: "WS fejl")
        }
    }

    /** Parses and dispatches incoming WS messages. */
    private fun handleMessage(text: String) {
        try {
            val json = JSONObject(text)
            when (json.optString("event")) {
                "send_sms" -> handleSingle(json.optJSONObject("payload") ?: JSONObject())
                "send_bulk" -> handleBulk(json.optJSONObject("payload") ?: JSONObject())
                "pong" -> {
                    lastPongAt = System.currentTimeMillis()
                    stalePongCount = 0
                    stableConnected = true
                    AppStatus.setLastPong(lastPongAt)
                }
                "ack" -> handleAck(json.optJSONObject("payload") ?: JSONObject())
                else -> Log.w("WsClient", "Unknown message: $text")
            }
        } catch (e: Exception) {
            Log.w("WsClient", "Bad WS message: ${e.message}")
        }
    }

    /** Handles a single send job from provider. */
    private fun handleSingle(json: JSONObject) {
        val jobId = json.optString("id")
        val to = json.optString("to")
        val body = json.optString("body")
        if (jobId.isBlank() || to.isBlank() || body.isBlank()) return

        val repo = SendJobRepository.from(context)
        CoroutineScope(Dispatchers.IO).launch {
            repo.insert(
                SendJob(
                    jobId = jobId,
                    batchId = null,
                    to = to,
                    body = body
                )
            )
            sendAck(jobId)
            SendJobWorker.enqueue(context)
        }
    }

    /** Handles a bulk send job from provider. */
    private fun handleBulk(json: JSONObject) {
        val batchId = json.optString("batchId")
        val items: JSONArray = json.optJSONArray("items") ?: return
        val jobs = mutableListOf<SendJob>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val jobId = item.optString("id")
            val to = item.optString("to")
            val body = item.optString("body")
            if (jobId.isBlank() || to.isBlank() || body.isBlank()) continue
            jobs.add(
                SendJob(
                    jobId = jobId,
                    batchId = batchId,
                    to = to,
                    body = body
                )
            )
        }
        if (jobs.isEmpty()) return

        val repo = SendJobRepository.from(context)
        CoroutineScope(Dispatchers.IO).launch {
            repo.insertAll(jobs)
            sendAck(batchId)
            SendJobWorker.enqueue(context)
        }
    }

    /** Sends ack for a received job/batch. */
    private fun sendAck(id: String) {
        val payload = JSONObject().put("id", id)
        sendEvent("ack", payload)
    }

    /** Records a pending ack in memory and DB. */
    fun registerPendingAck(key: String) {
        pendingAcks[key] = System.currentTimeMillis()
        val parts = key.split(":", limit = 2)
        if (parts.size == 2) {
            val ref = parts[0]
            val id = parts[1]
            CoroutineScope(Dispatchers.IO).launch {
                dk.marz.smsgateway.data.PendingAckRepository.from(context)
                    .insert(
                        dk.marz.smsgateway.data.PendingAck(
                            key = key,
                            ref = ref,
                            id = id,
                            createdAt = System.currentTimeMillis()
                        )
                    )
            }
        }
    }

    /** Clears a pending ack in memory and DB. */
    fun clearPendingAck(key: String) {
        pendingAcks.remove(key)
        CoroutineScope(Dispatchers.IO).launch {
            dk.marz.smsgateway.data.PendingAckRepository.from(context)
                .deleteByKey(key)
        }
    }

    /** Handles ack messages and deletes corresponding local records. */
    private fun handleAck(payload: JSONObject) {
        val id = payload.optString("id")
        val ref = payload.optString("ref")
        when {
            ref == "incoming_sms" && id.isNotBlank() -> {
                CoroutineScope(Dispatchers.IO).launch {
                    dk.marz.smsgateway.data.OutboxRepository.from(context)
                        .deleteByIds(listOf(id.toLong()))
                }
                clearPendingAck("incoming_sms:$id")
            }
            ref == "status" && id.isNotBlank() -> {
                CoroutineScope(Dispatchers.IO).launch {
                    dk.marz.smsgateway.data.SendJobRepository.from(context)
                        .delete(id)
                }
                clearPendingAck("status:$id")
            }
            id.isNotBlank() -> {
                clearPendingAck(id)
            }
        }
    }

    /** Schedules a reconnect with backoff. */
    private fun scheduleReconnect(reason: String) {
        if (currentUrl.isBlank() || currentToken.isBlank()) return
        if (reconnectScheduled) return
        reconnectScheduled = true
        reconnectAttempt += 1
        val delayMs = backoffMillis(reconnectAttempt)
        AppStatus.setConnecting("Genforbinder om ${delayMs / 1000}s - $reason")
        mainHandler.postDelayed({
            reconnectScheduled = false
            connect(currentUrl, currentToken)
        }, delayMs)
    }

    /** Starts periodic ping/pong heartbeat monitoring. */
    private fun scheduleHeartbeat() {
        if (heartbeatScheduled) return
        heartbeatScheduled = true
        mainHandler.postDelayed(object : Runnable {
            override fun run() {
                if (!connected) {
                    heartbeatScheduled = false
                    return
                }
                val now = System.currentTimeMillis()
                val sincePong = now - lastPongAt
                if (sincePong > heartbeatTimeoutMs) {
                    stalePongCount += 1
                    if (stalePongCount >= 2) {
                        stableConnected = false
                    }
                    AppStatus.setDisconnected("WS timeout - genforbinder", "heartbeat timeout")
                    socket?.close(1001, "heartbeat timeout")
                    scheduleReconnect("heartbeat timeout")
                    return
                }
                // Keep UI green while heartbeat is fresh.
                stableConnected = true
                sendEvent("ping", JSONObject())
                mainHandler.postDelayed(this, heartbeatIntervalMs)
            }
        }, heartbeatIntervalMs)
    }

    // No-op: debounced state computed from lastConnectedAt.

    /** Calculates exponential backoff for reconnect/worker retry. */
    private fun backoffMillis(attempt: Int): Long {
        val base = 2_000L
        val max = 60_000L
        val exp = 1L shl minOf(attempt, 5)
        return (base * exp).coerceAtMost(max)
    }

    /** Converts a base URL into a ws://.../ws endpoint. */
    private fun normalizeWsUrl(baseUrl: String): String {
        val trimmed = baseUrl.trimEnd('/')
        val withWs = when {
            trimmed.startsWith("ws://") || trimmed.startsWith("wss://") -> trimmed
            trimmed.startsWith("https://") -> trimmed.replaceFirst("https://", "wss://")
            trimmed.startsWith("http://") -> trimmed.replaceFirst("http://", "ws://")
            else -> "ws://$trimmed"
        }
        return if (withWs.endsWith("/ws")) withWs else "$withWs/ws"
    }
}
