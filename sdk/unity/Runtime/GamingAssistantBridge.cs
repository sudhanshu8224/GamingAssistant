using System;
using System.Net;
using System.Net.Sockets;
using System.Text;
using UnityEngine;

namespace GamingAssistant.SDK
{
    /// <summary>
    /// Optional bridge to publish structured game state and receive authorized AI commands.
    /// Add this component to a persistent GameObject in each Unity game.
    /// The Android companion receiver must be paired and running on the same device.
    /// </summary>
    public sealed class GamingAssistantBridge : MonoBehaviour
    {
        [Header("Game identity")]
        [SerializeField] private string gameId = "my-battle-royale";
        [SerializeField] private string displayName = "My Battle Royale";
        [SerializeField] private int protocolVersion = 1;
        [Header("Local transport")]
        [SerializeField] private int assistantPort = 47831;
        [SerializeField] private float publishInterval = 0.25f;

        private UdpClient client;
        private float nextPublish;
        private string sessionId;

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
            public float x;
            public float y;
            public float z;
            public int alivePlayers;
            public bool inMatch;
            public string safeZoneStatus = "unknown";
        }

        private void Awake()
        {
            sessionId = Guid.NewGuid().ToString("N");
            client = new UdpClient();
            client.EnableBroadcast = false;
        }

        private void Update()
        {
            if (Time.unscaledTime < nextPublish) return;
            nextPublish = Time.unscaledTime + Mathf.Max(0.1f, publishInterval);
            PublishState(BuildState());
        }

        /// <summary>Override this method in your game's adapter to provide real match data.</summary>
        protected virtual GameState BuildState()
        {
            return new GameState
            {
                gameId = gameId,
                displayName = displayName,
                sessionId = sessionId,
                mode = "manual",
                inMatch = false
            };
        }

        public void PublishState(GameState state)
        {
            if (client == null || state == null) return;
            state.gameId = gameId;
            state.displayName = displayName;
            state.sessionId = sessionId;
            var envelope = JsonUtility.ToJson(new MessageEnvelope
            {
                protocolVersion = protocolVersion,
                type = "game_state",
                payload = JsonUtility.ToJson(state)
            });
            try
            {
                var bytes = Encoding.UTF8.GetBytes(envelope);
                client.Send(bytes, bytes.Length, new IPEndPoint(IPAddress.Loopback, assistantPort));
            }
            catch (Exception ex)
            {
                Debug.LogWarning("[GamingAssistant] State publish failed: " + ex.Message);
            }
        }

        /// <summary>Call only after your game validates an authenticated assistant command.</summary>
        public void NotifyCommand(string commandJson)
        {
            CommandReceived?.Invoke(commandJson);
        }

        private void OnDestroy()
        {
            client?.Close();
            client = null;
        }

        [Serializable]
        private class MessageEnvelope
        {
            public int protocolVersion;
            public string type;
            public string payload;
        }
    }
}
