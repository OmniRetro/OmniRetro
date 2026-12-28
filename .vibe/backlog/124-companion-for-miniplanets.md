---
status: todo
depends_on: [121, 122]
---
# Companion for Miniplanets

## Description
Miniplanets is a free Mega Drive game (zlib licence), already shown on the OmniRetro site. A companion for it gives both sites real pictures of a game with its companion, and gives companion makers an example they can try at once, game and companion included.

## Acceptance Criteria
- [ ] In OmniRetro, Miniplanets with `Miniplanets.companion` beside it shows values of the running game that change as the player plays
- [ ] The companion is published in its own repository of the Game-Companion organization, with its source, its licence and a `.companion` file to download, and is listed on the Game Companion site
- [ ] The guide for makers points to it as the example to start from, with where to get the game
- [ ] The OmniRetro and Game Companion sites show a picture of the game with its companion, with the credits of the game

## Notes
Game: https://github.com/sikthehedgehog/miniplanets (the repository holds a ready ROM, `Miniplanets REMIX Ver (REV04).bin`, and the source).
Content to settle from the source, not checked yet: map of the planet, items left, time. The addresses come from the source or a build of it, and are tried on the published ROM.
The sites do not list the supported consoles (PO, 2026-12-28: the list will grow).
