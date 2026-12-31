using System;
using UnityEngine;

namespace GamingAssistant.SDK.Examples
{
    /// <summary>
    /// Implement this interface in a component that already owns your game's
    /// player-controller APIs. Never expose arbitrary reflection or raw code execution.
    /// </summary>
    public interface IBattleRoyaleAiActions
    {
        bool IsInMatch { get; }
        bool ManualOverrideActive { get; }
        bool CanExecuteAiIntent(string action);
        void SeekCoverAndHeal();
        void MoveToSafeZone();
        void EngageVisibleTarget();
        void SeekCover();
    }

    /// <summary>
    /// Example allowlisted adapter. Attach beside GamingAssistantBridge and assign
    /// a component implementing IBattleRoyaleAiActions. Replace the action methods
    /// with calls into your own game's validated controller APIs.
    /// </summary>
    public sealed class BattleRoyaleAiAdapterExample : MonoBehaviour
    {
        [SerializeField] private GamingAssistantBridge bridge;
        [SerializeField] private MonoBehaviour actionProvider;

        private IBattleRoyaleAiActions actions;

        [Serializable]
        private sealed class AiCommand
        {
            public string commandId;
            public string action;
            public string reason;
            public long issuedAt;
        }

        private void Awake()
        {
            if (bridge == null) bridge = GetComponent<GamingAssistantBridge>();
            actions = actionProvider as IBattleRoyaleAiActions;
            if (bridge == null) Debug.LogError("[GamingAssistant] Bridge reference is missing.");
            if (actions == null) Debug.LogError("[GamingAssistant] Action provider must implement IBattleRoyaleAiActions.");
        }

        private void OnEnable()
        {
            if (bridge != null) bridge.CommandReceived += HandleCommand;
        }

        private void OnDisable()
        {
            if (bridge != null) bridge.CommandReceived -= HandleCommand;
        }

        private void HandleCommand(string json)
        {
            if (actions == null || string.IsNullOrEmpty(json)) return;
            if (actions.ManualOverrideActive || !actions.IsInMatch) return;

            AiCommand command;
            try { command = JsonUtility.FromJson<AiCommand>(json); }
            catch (Exception ex) {
                Debug.LogWarning("[GamingAssistant] Command parse rejected: " + ex.Message);
                return;
            }
            if (command == null || string.IsNullOrEmpty(command.action)) return;
            if (!actions.CanExecuteAiIntent(command.action)) return;

            switch (command.action)
            {
                case "seek_cover_and_heal":
                    actions.SeekCoverAndHeal();
                    break;
                case "move_to_safe_zone":
                    actions.MoveToSafeZone();
                    break;
                case "engage_visible_target":
                    actions.EngageVisibleTarget();
                    break;
                case "seek_cover":
                    actions.SeekCover();
                    break;
                default:
                    // Unknown actions are always rejected.
                    break;
            }
        }
    }
}
