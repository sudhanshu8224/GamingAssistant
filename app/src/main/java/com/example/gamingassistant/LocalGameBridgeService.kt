package com.example.gamingassistant

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** HMAC-authenticated loopback bridge. Game-side adapter remains responsible for validating/executing intents. */
class LocalGameBridgeService : Service() {
    private val running = AtomicBoolean(false)
    @Volatile private var socket: DatagramSocket? = null
    @Volatile private var pairedSecret: String = ""
    @Volatile private var aiEnabled = false
    @Volatile private var lastDecisionAt = 0L
    @Volatile private var lastState: JSONObject? = null
    private val seenNonces = LinkedHashSet<String>()

    override fun onCreate() {
        super.onCreate()
        instance = this
        if (running.compareAndSet(false, true)) {
            worker = Thread({
                try {
                    val server = DatagramSocket(PORT, InetAddress.getByName("127.0.0.1"))
                    socket = server
                    server.soTimeout = 500
                    val buffer = ByteArray(8192)
                    while (running.get()) {
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            server.receive(packet)
                            parseTelemetry(String(packet.data, packet.offset, packet.length, StandardCharsets.UTF_8))
                        } catch (_: java.net.SocketTimeoutException) { }
                        runAiTick()
                    }
                    server.close()
                } catch (e: Exception) {
                    receiverStatus = "Receiver error: " + (e.message ?: "unknown")
                    Log.e(TAG, "Receiver failed", e)
                } finally {
                    socket = null
                    running.set(false)
                }
            }, "GamingAssistant-AuthenticatedBridge").apply { isDaemon = true; start() }
        }
    }

    fun pair(secret: String) {
        pairedSecret = secret.trim()
        receiverStatus = if (pairedSecret.length >= 24) "Pairing key loaded — waiting for signed game telemetry" else "Pairing key must be at least 24 characters"
    }

    fun setAiEnabled(enabled: Boolean) {
        aiEnabled = enabled
        lastDecisionAt = 0L
        if (!enabled) receiverStatus = "MANUAL mode — AI commands stopped"
    }

    private fun parseTelemetry(raw: String) {
        try {
            val envelope = JSONObject(raw)
            if (envelope.optInt("protocolVersion") != 1 || envelope.optString("type") != "game_state") return
            val timestamp = envelope.optLong("timestamp")
            val nonce = envelope.optString("nonce")
            val payload = envelope.optString("payload", "{}")
            val signature = envelope.optString("signature")
            val secret = pairedSecret
            if (!AuthenticatedProtocol.verify(secret, timestamp, nonce, "game_state", payload, signature)) {
                receiverStatus = "Rejected unsigned/invalid game packet"
                return
            }
            synchronized(seenNonces) {
                if (!seenNonces.add(nonce)) return
                while (seenNonces.size > 256) seenNonces.remove(seenNonces.first())
            }
            val state = JSONObject(payload)
            lastState = state
            val id = state.optString("gameId", "unknown")
            val name = state.optString("displayName", id)
            val hp = if (state.has("health")) state.optInt("health") else -1
            val maxHp = if (state.has("maxHealth")) state.optInt("maxHealth") else -1
            val alive = if (state.has("alivePlayers")) state.optInt("alivePlayers") else -1
            val match = state.optBoolean("inMatch", false)
            val zone = state.optString("safeZoneStatus", "unknown")
            val hpText = if (hp < 0) "Health: not provided" else "Health: $hp/" + if (maxHp < 0) "?" else maxHp.toString()
            val aliveText = if (alive < 0) "Alive: not provided" else "Alive: $alive"
            latestGameState = "$name\n$hpText • $aliveText\nMatch: " +
                (if (match) "active" else "not active") + " • Zone: $zone"
            connectedGameId = id
            lastPacketAt = System.currentTimeMillis()
            receiverStatus = "Authenticated game telemetry connected"
        } catch (e: Exception) {
            Log.w(TAG, "Invalid telemetry ignored", e)
        }
    }

    private fun runAiTick() {
        if (!aiEnabled || pairedSecret.length < 24) return
        val now = System.currentTimeMillis()
        if (now - lastDecisionAt < 1000L) return
        val state = lastState ?: return
        if (now - lastPacketAt > 3000L) {
            aiEnabled = false
            receiverStatus = "AI stopped: telemetry connection lost"
            return
        }
        val decision = AiDecisionEngine.decide(state) ?: return
        lastDecisionAt = now
        sendCommand(decision.action, decision.reason)
    }

    private fun sendCommand(action: String, reason: String) {
        try {
            val payload = JSONObject().put("commandId", UUID.randomUUID().toString())
                .put("action", action).put("reason", reason).put("issuedAt", System.currentTimeMillis()).toString()
            val timestamp = System.currentTimeMillis()
            val nonce = UUID.randomUUID().toString().replace("-", "")
            val signature = AuthenticatedProtocol.sign(pairedSecret, timestamp, nonce, "ai_command", payload)
            val envelope = JSONObject().put("protocolVersion", 1).put("type", "ai_command")
                .put("timestamp", timestamp).put("nonce", nonce).put("payload", payload)
                .put("signature", signature).toString()
            val bytes = envelope.toByteArray(StandardCharsets.UTF_8)
            DatagramSocket().use { it.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName("127.0.0.1"), COMMAND_PORT)) }
            receiverStatus = "AI intent sent: $action (game adapter must accept it)"
        } catch (e: Exception) {
            receiverStatus = "Command send failed: " + (e.message ?: "unknown")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        instance = null
        running.set(false)
        socket?.close()
        worker?.interrupt()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "LocalGameBridge"
        const val PORT = 47831
        const val COMMAND_PORT = 47832
        @Volatile var latestGameState = "Waiting for a paired game SDK connection…"
            private set
        @Volatile var connectedGameId = ""
            private set
        @Volatile var lastPacketAt = 0L
            private set
        @Volatile var receiverStatus = "Starting authenticated receiver…"
            private set
        @Volatile var instance: LocalGameBridgeService? = null
            private set
    }

    private var worker: Thread? = null
}
