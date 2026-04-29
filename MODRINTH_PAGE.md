# Modrinth Page Draft

## Project Fields

```text
Project type: Plugin
Name: VolleyCore
Slug: volleycore
Summary: Semi-realistic volleyball for Paper/Spigot with arenas, teams, custom ball visuals, abilities and match flow.
License: GPL-3.0
Source code: https://github.com/Huiiiii324/VolleyCore
Issue tracker: https://github.com/Huiiiii324/VolleyCore/issues
Client side: Unsupported
Server side: Required
Categories: Game Mechanics, Minigame, Utility
Loaders: Paper, Spigot, Bukkit
Game versions: 1.21.10
Dependency: FastAsyncWorldEdit or WorldEdit required/recommended for arena setup
```

## Description

# VolleyCore

VolleyCore is a volleyball plugin for Paper/Spigot servers. It adds configurable volleyball arenas, team/captain flow, lineup assignment, match scoring, custom display-based ball visuals, a resource-pack ball model, technique hotbar items, and a growing semi-realistic hit system.

The plugin is currently in beta. The core match flow works, but physics and UX will continue to be tuned through playtesting.

## Features

- Arena setup GUI through `/vc arena create <id>`
- WorldEdit/FAWE arena splitting into red and blue sides with a one-block net stripe
- Persistent arena preview particles
- Team creation, invitations, captain flow and lineup assignment
- Ready flow, score, sets and side-specific in-world score displays
- Display-entity volleyball model instead of a slime
- Technique hotbar: receive, set, attack, block and serve
- Client-side ability radius aura for the selected technique
- Passive block near the net
- Rotation after side-out
- Frozen serve ball flow
- Practice bot for solo testing
- Russian guide through `/vc guide`
- Technique item translation through `/vc translate`, `/vc translate ru`, and `/vc translate en`

## Requirements

- Java 21
- Paper/Spigot 1.21.x
- WorldEdit or FastAsyncWorldEdit
- Recommended: FastAsyncWorldEdit 2.15.0

## Installation

1. Put `VolleyCore-1.3.18.jar` into the server `plugins` folder.
2. Install WorldEdit or FastAsyncWorldEdit.
3. Add `VolleyCoreBallPack.zip` as a server resource pack or host it somewhere your players can download it.
4. Restart the server.
5. Run `/vc guide` in game.

## Basic Commands

```text
/vc arena list
/vc arena create <id>
/vc arena edit <id>
/vc arena delete <id>
/vc team create|invite|accept|leave|captain|disband|info
/vc bot on [red|blue]
/vc bot off
/vc ball scale <0.15-1.5>
/vc guide
/vc translate [ru|en]
```

## Notes

VolleyCore is GPL-3.0 and authored by RIMUMURU. See the GitHub repository for source code, license, notice and authorship files.

Minecraft, Paper, Spigot, WorldEdit and FastAsyncWorldEdit are separate projects and are not affiliated with VolleyCore.
