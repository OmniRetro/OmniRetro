---
status: in_progress
depends_on: [124]
---
# Companion for uCity on Game Boy Color

## Description
uCity is a free city-building game for the Game Boy Color (GPLv3), already shown on the OmniRetro site. A companion showing the whole city beside the small screen would illustrate companions best. The Game Companion format and OmniRetro do not cover the Game Boy Color yet: this item adds it, for every game of the console.

## Acceptance Criteria
- [x] A companion beside a Game Boy Color game opens in OmniRetro and reads the memory of the game, with each of the two cores offered for this console
- [x] The Game Companion format, its checker and its simulator accept the Game Boy Color
- [x] uCity with its companion shows the whole city, and it changes when the player builds
- [ ] The companion is published in its own repository of the Game-Companion organization, and the sites show a picture of it

## Notes
Game: https://github.com/AntonioND/ucity (code GPLv3+, media CC BY-SA 4.0): the licence of the companion must fit if it reuses tiles or code.
Checked in game on 2026-12-29: Gambatte and mGBA both give the 32 KB of the Game Boy Color, banks in order, and the 8 KB of the Game Boy (ADR 074). uCity keeps its map in banks 1 to 5.
Places to extend: `COMPANION_CONSOLES` in `app/src/main/kotlin/dev/neolao/omniretro/companion/CompanionMemory.kt`; `format/consoles.json` and `docs/format.md` in the Game Companion repository.
The original Game Boy is added at the same time.
Left on 2026-12-29: the pictures of both sites wait for the release that accepts Game Boy Color companions, on the local branches `ucity-on-the-site` of the two repositories. The companion is published: https://github.com/Game-Companion/ucity
