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
import java.util.concurrent.atomic.AtomicBoolean

/** Receives structured telemetry from an explicitly integrated game SDK. No game input is injected. */
class LocalGameBridgeService : Service() {
    private val running = AtomicBoolean(false)
    @Volatile private var socket: DatagramSocket? = null
    private var worker: Thread? = null

    override fun onCreate() {
        super.onCreate()
        if (running.compareAndSet(false, true)) {
            worker = Thread({
                try {
                    val server = DatagramSocket(PORT, InetAddress.getByName("127.0.0.1"))
                    socket = server
                    server.soTimeout = 1000
                    val buffer = ByteArray(8192)
                    while (running.get()) {
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            server.receive(packet)
                            val raw = String(packet.data, packet.offset, packet.length, StandardCharsets.UTF_8)
                            parseTelemetry(raw)
                        } catch (_: java.net.SocketTimeoutException) {
                        } catch (e: Exception) {
                            if (running.get()) Log.w(TAG, "Receive error", e)
                        }
                    }
                    server.close()
                } catch (e: Exception) {
                    receiverStatus = "Receiver error: " + (e.message ?: "unknown")
                    Log.e(TAG, "Receiver failed", e)
                } finally {
                    socket = null
                    running.set(false)
                }
            }, "GamingAssistant-GameBridge").apply { isDaemon = true; start() }
        }
    }

    private fun parseTelemetry(raw: String) {
        try {
            val envelope = JSONObject(raw)
            if (envelope.optInt("protocolVersion") != 1 || envelope.optString("type") != "game_state") return
            val state = JSONObject(envelope.optString("payload", "{}"))
            val id = state.optString("gameId", "unknown")
            val name = state.optString("displayName", id)
            val hp = if (state.has("health")) state.optInt("health") else -1
            val maxHp = if (state.has("maxHealth")) state.optInt("maxHealth") else -1
            val alive = if (state.has("alivePlayers")) state.optInt("alivePlayers") else -1
            val match = state.optBoolean("inMatch", false)
            val zone = state.optString("safeZoneStatus", "unknown")
            val hpText = if (hp < 0) "Health: not provided" else "Health: " + hp + "/" + if (maxHp < 0) "?" else maxHp.toString()
            val aliveText = if (alive < 0) "Alive: not provided" else "Alive: " + alive
            latestGameState = name + "\n" + hpText + " • " + aliveText + "\nMatch: " +
                (if (match) "active" else "not active") + " • Zone: " + zone
            connectedGameId = id
            lastPacketAt = System.currentTimeMillis()
            receiverStatus = "Receiving game telemetry"
        } catch (e: Exception) {
            Log.w(TAG, "Invalid telemetry ignored", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running.set(false)
        socket?.close()
        worker?.interrupt()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "LocalGameBridge"
        const val PORT = 47831
        @Volatile var latestGameState = "Waiting for a Unity game SDK connection…"
            private set
        @Volatile var connectedGameId = ""
            private set
        @Volatile var lastPacketAt = 0L
            private set
        @Volatile var receiverStatus = "Starting local receiver…"
            private set
    }
}
