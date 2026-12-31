# GamingAssistant Unity SDK

This folder contains the first engine adapter for GamingAssistant. It is designed to be reused by all of your current Unity Battle Royale games.

## Add it to a Unity game

1. Copy `Runtime/GamingAssistantBridge.cs` into your Unity project's `Assets/Plugins/GamingAssistant/` folder.
2. Create a GameObject named `GamingAssistantBridge` and attach the component.
3. Set a unique Game ID for each game (for example, `br-game-one`, `br-game-two`, `br-game-three`).
4. Create a game-specific subclass or modify `BuildState()` to read real player, match, inventory, enemy and safe-zone data from your own game systems.
5. Test only on a device where GamingAssistant's companion receiver is installed and paired.

## Important current limitation

This SDK source defines the initial telemetry contract and sends JSON packets to UDP loopback port 47831. The Android app receiver, authenticated pairing, command transport and AI decision engine still need to be implemented and tested before live AI play works. Adding this Unity file alone does not make the AI control a game.

## AI/manual control safety

- Manual mode must be the default.
- The game must validate every command against its own state and permissions.
- A STOP/manual takeover must immediately disable command execution.
- Never expose arbitrary code execution or unrestricted network commands to the game.
- Keep AI actions within the game's own authorized player controller API.

## Example state payload

```json
{
  "protocolVersion": 1,
  "type": "game_state",
  "payload": {
    "gameId": "br-game-one",
    "displayName": "Battle Royale One",
    "sessionId": "session-guid",
    "mode": "manual",
    "health": 100,
    "maxHealth": 100,
    "x": 0,
    "y": 0,
    "z": 0,
    "alivePlayers": 42,
    "inMatch": true,
    "safeZoneStatus": "shrinking"
  }
}
```
