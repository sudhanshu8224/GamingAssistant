# GamingAssistant Unity SDK

The Unity bridge supports authenticated telemetry and signed high-level AI intents over Android loopback UDP.

## Setup

1. Copy `Runtime/GamingAssistantBridge.cs` into your Unity project's `Assets/Plugins/GamingAssistant/` folder.
2. Add the component to a persistent GameObject.
3. Set a unique Game ID and display name for this game.
4. Set a random pairing secret of at least 24 characters in the Unity component's Inspector.
5. Open GamingAssistant on the same Android device, paste the exact same secret into **Pairing secret**, and tap **PAIR WITH MY GAME SDK**.
6. Override `BuildState()` (or adapt the class) to publish real values from your own game systems. Do not leave the default placeholder state for live use.
7. Subscribe to `CommandReceived` in a game-specific adapter. Parse the JSON intent, validate it against current match/player state, then call only your game's allowlisted player-controller methods.

## Authenticated protocol

- Telemetry: Unity → Android, UDP loopback port 47831, type `game_state`.
- Commands: Android → Unity, UDP loopback port 47832, type `ai_command`.
- Both packet types use HMAC-SHA256 over `timestamp|nonce|type|payload`.
- Packets older than 10 seconds and replayed nonces are rejected.
- Pairing secret must be at least 24 characters. Use a unique random secret per game/device pairing; do not commit it to source control or share it publicly.
- Android pairing is currently in-memory and must be entered again after the app process restarts.

## Baseline AI intent policy

The Android baseline policy currently emits high-level intents:
- Critical health (≤30%): `seek_cover_and_heal`
- Safe-zone pressure: `move_to_safe_zone`
- Visible enemy with ammo available: `engage_visible_target`
- Otherwise: `seek_cover`

These are **not universal controller commands**. Each game's adapter must safely map or reject each intent. The adapter must keep manual mode as default, enforce cooldowns and bounds, reject commands when not in a match, and provide an immediate manual/STOP override. Do not let a command directly execute arbitrary code.

## Current test boundary

The Android app can authenticate signed telemetry and send signed intents. The SDK can authenticate and surface those intents to the Unity main thread through `CommandReceived`. The SDK does not know your proprietary movement, aiming, inventory, healing, or navigation APIs. Until your game-specific adapter implements and tests those mappings, AI mode is a protocol/decision-engine test—not autonomous gameplay.

## Example adapter hook

```csharp
bridge.CommandReceived += json => {
    // Deserialize a strict command DTO.
    // Validate action, match state, cooldown and player permissions.
    // Map only allowlisted intents to your own game controller.
    // Reject everything else. Manual takeover must stop all AI actions.
};
```


## Example safe adapter

See `Examples/BattleRoyaleAiAdapterExample.cs` for an allowlisted adapter
pattern. It checks manual override, match state and per-action validation before
calling game-owned controller methods. Your game must implement
`IBattleRoyaleAiActions`; the example does not know your proprietary controller
or automatically move/aim a player.

For an engine-neutral contract and telemetry guidance, see
`../protocol/PROTOCOL.md`.
