# GamingAssistant Universal AI Player

## Goal

One Android companion app should support multiple games and engines. Current games use Unity; future games may use Unreal, Godot or a custom engine.

## Architecture

- Android companion: installed-game picker, game profiles, AI Play / Manual Play, emergency stop and pairing.
- Universal protocol: engine-independent JSON messages and capability definitions.
- Engine adapters: Unity first, then Unreal, Godot and other engines.
- Game integration: each owned game exposes structured state and a limited, validated command API.
- AI policy: consumes game state and proposes actions through the adapter. It must never bypass the game's own controller or security checks.

## Modes

- MANUAL: default; AI commands are rejected.
- AI_PLAY: enabled only after explicit user activation and successful game pairing.
- STOP: immediately reject new AI commands and return control to the human player.

## Message contract

Every message includes `protocolVersion`, `type`, `gameId`, and `sessionId`. State updates should include only information the game intentionally exposes. Commands should include a unique ID, action name, bounded parameters, expiry time and acknowledgement.

## Rollout

1. Implement and validate Unity telemetry for each of the three existing games.
2. Implement Android local receiver, pairing and per-game profile storage.
3. Add a strict command allowlist and STOP/manual takeover.
4. Add a deterministic test policy and validate it in a development build.
5. Add AI decision-making and gameplay tests.
6. Add Unreal/Godot adapters when those games are developed.

## Current status

The Unity bridge source and protocol documentation are added. The Android UDP receiver, command channel, AI policy and real game-specific state mapping are not yet implemented. AI Play is therefore not ready for real gameplay.
