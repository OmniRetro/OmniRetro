---
status: done
depends_on: [121, 122]
---
# Companion for Miniplanets

## Description
Miniplanets is a free Mega Drive game (zlib licence), already shown on the OmniRetro site. A companion for it gives both sites real pictures of a game with its companion, and gives companion makers an example they can try at once, game and companion included.

## Acceptance Criteria
- [x] In OmniRetro, Miniplanets with `Miniplanets.companion` beside it shows values of the running game that change as the player plays
- [x] The companion is published in its own repository of the Game-Companion organization, with its source, its licence and a `.companion` file to download, and is listed on the Game Companion site
- [x] The guide for makers points to it as the example to start from, with where to get the game
- [x] The OmniRetro and Game Companion sites show a picture of the game with its companion, with the credits of the game

## Notes
Game: https://github.com/sikthehedgehog/miniplanets (the repository holds a ready ROM, `Miniplanets REMIX Ver (REV04).bin`, and the source).
Content: map of the planet with an arrow to the next key, keys, time, lives, stage. The addresses come from the source and were checked on the published ROM, on ten stages.
The sites do not list the supported consoles (PO, 2026-12-28: the list will grow).
Published 2026-12-29: https://github.com/Game-Companion/miniplanets (v1.0.0). The simulator runs no game, so this companion only shows its waiting text there; the guide says to read its code and try it in the game.
