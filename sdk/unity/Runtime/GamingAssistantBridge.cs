using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using UnityEngine;

namespace GamingAssistant.SDK
{
    /// <summary>Authenticated loopback telemetry and high-level command bridge.
    /// Set the same 24+ character pairing key in this component and the Android app.
    /// Commands are intents only; the game's adapter must validate and safely map them.</summary>
    public class GamingAssistantBridge : MonoBehaviour
    {
        [Header("Game identity")]
        [SerializeField] private string gameId = "my-battle-royale";
        [SerializeField] private string displayName = "My Battle Royale";
        [SerializeField] private int protocolVersion = 1;
        [Header("Pairing — use the same secret in Android app")]
        [SerializeField] private string pairingSecret = "";
        [Header("Local transport")]
        [SerializeField] private int assistantPort = 47831;
        [SerializeField] private int commandPort = 47832;
        [SerializeField] private float publishInterval = 0.25f;

        private UdpClient client;
        private UdpClient commandReceiver;
        private Thread receiveThread;
        private volatile bool receiving;
        private float nextPublish;
        private string sessionId;
        private readonly ConcurrentQueue<string> pendingCommands = new ConcurrentQueue<string>();
        private readonly HashSet<string> seenNonces = new HashSet<string>();
        private readonly Queue<string> nonceOrder = new Queue<string>();

        public event Action<string> CommandReceived;

        [Serializable]
        public class GameState
        {
            public string gameId;
            public string displayName;
            public string sessionId;
            public string mode = "manual";
            public float health;
            public float maxHealth;
            public float x, y, z;
            public int alivePlayers;
            public int ammo = -1;
            public bool enemyVisible;
            public bool inMatch;
            public string safeZoneStatus = "unknown";
        }

        [Serializable] private class Envelope
        {
            public int protocolVersion;
            public string type;
            public long timestamp;
            public string nonce;
            public string payload;
            public string signature;
        }

        private void Awake()
        {
            sessionId = Guid.NewGuid().ToString("N");
            client = new UdpClient();
            if (string.IsNullOrWhiteSpace(pairingSecret) || pairingSecret.Length < 24)
                Debug.LogError("[GamingAssistant] Pairing secret must be at least 24 characters.");
            else StartCommandReceiver();
        }

        private void Update()
        {
            while (pendingCommands.TryDequeue(out var command))
                CommandReceived?.Invoke(command); // Game adapter validates and maps this on Unity main thread.

            if (Time.unscaledTime < nextPublish) return;
            nextPublish = Time.unscaledTime + Mathf.Max(0.1f, publishInterval);
            PublishState(BuildState());
        }

        protected virtual GameState BuildState()
        {
            return new GameState { gameId = gameId, displayName = displayName, sessionId = sessionId, mode = "manual", inMatch = false };
        }

        public void PublishState(GameState state)
        {
            if (client == null || state == null || pairingSecret.Length < 24) return;
            state.gameId = gameId; state.displayName = displayName; state.sessionId = sessionId;
            string payload = JsonUtility.ToJson(state);
            long timestamp = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            string nonce = Guid.NewGuid().ToString("N");
            string signature = Sign(pairingSecret, timestamp, nonce, "game_state", payload);
            string envelope = JsonUtility.ToJson(new Envelope {
                protocolVersion = protocolVersion, type = "game_state", timestamp = timestamp,
                nonce = nonce, payload = payload, signature = signature
            });
            try {
                byte[] bytes = Encoding.UTF8.GetBytes(envelope);
                client.Send(bytes, bytes.Length, new IPEndPoint(IPAddress.Loopback, assistantPort));
            } catch (Exception ex) { Debug.LogWarning("[GamingAssistant] Publish failed: " + ex.Message); }
        }

        private void StartCommandReceiver()
        {
            try {
                commandReceiver = new UdpClient(new IPEndPoint(IPAddress.Loopback, commandPort));
                receiving = true;
                receiveThread = new Thread(() => {
                    var endpoint = new IPEndPoint(IPAddress.Loopback, 0);
                    while (receiving) {
                        try {
                            byte[] bytes = commandReceiver.Receive(ref endpoint);
                            var envelope = JsonUtility.FromJson<Envelope>(Encoding.UTF8.GetString(bytes));
                            if (envelope == null || envelope.protocolVersion != 1 || envelope.type != "ai_command") continue;
                            long now = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
                            if (Math.Abs(now - envelope.timestamp) > 10000) continue;
                            if (!FixedEquals(Sign(pairingSecret, envelope.timestamp, envelope.nonce, envelope.type, envelope.payload), envelope.signature)) continue;
                            lock (seenNonces) {
                                if (!seenNonces.Add(envelope.nonce)) continue;
                                nonceOrder.Enqueue(envelope.nonce);
                                while (nonceOrder.Count > 256) seenNonces.Remove(nonceOrder.Dequeue());
                            }
                            pendingCommands.Enqueue(envelope.payload);
                        } catch (SocketException) { if (receiving) Debug.LogWarning("[GamingAssistant] Command socket interrupted."); }
                          catch (Exception ex) { if (receiving) Debug.LogWarning("[GamingAssistant] Invalid command: " + ex.Message); }
                    }
                });
                receiveThread.IsBackground = true;
                receiveThread.Start();
            } catch (Exception ex) { Debug.LogError("[GamingAssistant] Command receiver failed: " + ex.Message); }
        }

        private static string Sign(string secret, long timestamp, string nonce, string type, string payload)
        {
            using (var hmac = new HMACSHA256(Encoding.UTF8.GetBytes(secret))) {
                byte[] hash = hmac.ComputeHash(Encoding.UTF8.GetBytes(timestamp + "|" + nonce + "|" + type + "|" + payload));
                var sb = new StringBuilder(hash.Length * 2);
                foreach (byte b in hash) sb.Append(b.ToString("x2"));
                return sb.ToString();
            }
        }

        private static bool FixedEquals(string a, string b)
        {
            if (a == null || b == null || a.Length != b.Length) return false;
            int diff = 0;
            for (int i = 0; i < a.Length; i++) diff |= a[i] ^ b[i];
            return diff == 0;
        }

        private void OnDestroy()
        {
            receiving = false;
            commandReceiver?.Close();
            receiveThread?.Join(500);
            client?.Close();
            client = null;
        }
    }
}
