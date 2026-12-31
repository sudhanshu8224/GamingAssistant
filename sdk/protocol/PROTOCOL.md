# GamingAssistant engine-neutral integration protocol (v1)

This protocol is for games you own or are authorized to modify. The Android app is
the assistant; each game supplies a small adapter for its own engine and controller.

## Components

- Android assistant: user-selected game, screen capture, AI policy, manual stop.
- Game adapter: reads authoritative game state and maps allowlisted intents to
  game-native movement, inventory, aiming and combat APIs.
- Engine SDK: transport/authentication helper. Unity is the first implementation;
  Unreal/Godot adapters can implement this same contract later.

## Transport (same Android device)

| Direction | Loopback UDP port | Type |
|---|---:|---|
| Game -> Android | 47831 | game_state |
| Android -> Game | 47832 | ai_command |

Envelope fields: protocolVersion (1), type, timestamp (Unix milliseconds),
nonce (unique per packet), payload (JSON encoded as a string), signature.

Signature is lowercase hex HMAC-SHA256 over the UTF-8 bytes of:
`timestamp|nonce|type|payload`

Reject packets with invalid signatures, timestamps more than 10 seconds from
local time, duplicate nonces, unknown protocol versions or unexpected message types.
Use a random pairing secret of at least 24 characters per game/device pairing.
Never commit the secret to source control.

## Telemetry payload

Minimum useful fields:
- gameId, displayName, sessionId
- inMatch, mode, health, maxHealth, ammo
- enemyVisible, safeZoneStatus, alivePlayers

Recommended additions (game-specific):
- player state (alive/downed/reloading), weapon readiness and cooldown
- visible target identifier, distance, line-of-sight and target position
- safe-zone center/radius and current player position
- input/manual-override state and capability flags

Only publish facts the game can authoritatively provide. Do not infer enemy head
locations from a boolean field.

## AI intent payload

Current Android baseline emits one of these allowlisted high-level intents:
- seek_cover_and_heal
- move_to_safe_zone
- engage_visible_target
- seek_cover

These are requests, not direct button presses. The game adapter must verify current
match state, player state, cooldowns, line-of-sight, ammunition, distance and manual
override before executing. Reject unknown actions. Never execute arbitrary code
or trust an intent merely because it is authenticated.

## Headshot / aiming boundary

The protocol does not currently contain a trained head detector, target tracker,
aim controller or recoil model. For a game you own, implement those against
authoritative in-game target transforms and weapon mechanics inside the game adapter,
or supply labelled frames + paired action telemetry to a separate training pipeline.
A screen recording alone is not ground-truth action data and cannot prove headshot
accuracy. Validate in a private test build before enabling live control.

## Safety requirements

- Manual play is the default.
- Manual override must pre-empt and cancel queued AI actions.
- Stop AI on stale telemetry, disconnect, death, pause or scene transition.
- Clamp movement/aim values and rate-limit commands in the game adapter.
- Keep all controls within game APIs you own; no anti-cheat bypass.
