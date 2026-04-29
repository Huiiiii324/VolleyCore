# VolleyCore

Paper/Spigot volleyball plugin with arena setup, teams, lineup/ready flow, display-based ball simulation, configurable physics, and in-world score displays.

Copyright (C) 2026 RIMUMURU.

VolleyCore is authored and maintained by RIMUMURU. See `AUTHORS.md`, `NOTICE`, and `LICENSE` before publishing or redistributing.

## Requirements

```text
Java 21
Paper/Spigot 1.21.x
WorldEdit or FastAsyncWorldEdit
Recommended FAWE version: 2.15.0
```

The resource pack is required for the intended ball and technique item visuals.

## Install

```text
1. Put the VolleyCore jar into plugins/.
2. Install WorldEdit or FastAsyncWorldEdit.
3. Host or configure VolleyCoreBallPack.zip as a server resource pack.
4. Restart the server.
5. Run /vc guide in game.
```

## Commands

```text
/vc arena list|create|edit|delete
/vc team create|invite|accept|leave|captain|disband|info
/vc ball scale <0.15-1.5>
/vc ball tune <key> <value>
/vc bot on [red|blue]
/vc bot off
/vc guide
/vc translate [ru|en]
/vc spawnball
```

## Files

```text
FULL_GUIDE_RU.md
plugins/VolleyCore/arenas.yml
plugins/VolleyCore/teams.yml
plugins/VolleyCore/rules.yml
plugins/VolleyCore/gameplay.yml
plugins/VolleyCore/locale.yml
```

## Local Test Server

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "C:\Volleyball\test-server\Start-Test-Server.ps1"
```

Local address:

```text
127.0.0.1:25565
```

## License

VolleyCore is distributed under GPL-3.0. See `LICENSE`, `NOTICE`, and `AUTHORS.md`.
