---
status: todo
---
# Companion Panel Pack Trial

## Description
A trial: next to a game, OmniRetro shows a companion panel (map, health, inventory) that comes from a separate pack file given by the player, like a BIOS. OmniRetro itself knows nothing about any game (Product Owner, 2026-12-27: "Il faudrait pouvoir externaliser les panneaux secondaires. Il faudra donc fournir la ROM du jeu ET le « truc » supplémentaire"). First pack: Ecco the Dolphin (Mega Drive), converted from MD Companion.

## Acceptance Criteria
- [ ] With a pack for Ecco the Dolphin in the panels folder chosen in Settings, starting the game shows its panel on the same screen: stacked in portrait, side by side in landscape. The panel follows the game live.
- [ ] Without a pack for the game, or with a broken one, the game plays as before; a broken pack is reported by name.
- [ ] A pack cannot reach the network or the player's files, and can only read the memory of the game.
- [ ] The app holds no code, address or name of a particular game.
- [ ] The trial says how fast the game runs on the Product Owner's Pixel 9a with and without the panel, and whether the interface given to packs is enough for other games.

## Notes
- Trial on a branch, not merged as is. The pack format is not frozen before it.
- Proposed pack: a zip with a manifest (console, content CRCs of the ROMs, name) and a small web page (HTML, JavaScript) shown in a WebView. The interface is the same for every game: memory snapshots, the ROM, the panel size.
- Source of the first pack: https://github.com/MDCompanion/md-companion (v0.70, GPL-3.0-only, first published 2026-12-23), `packages/games/ecco-the-dolphin`. The converter and the packs stay out of this repository. To check before giving out any pack: what the licence asks.
- Read in their code, nothing run: 47 games have panels; by a text search 21 use only the work RAM and the ROM (Ecco the Dolphin among them), 26 also read the video memory or follow the execution, which our core does not give.
- Our side: the Genesis Plus GX source returns its work RAM through `retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM)` (upstream source read, not checked on our build, nor its byte order); the LibretroDroid fork only reads `RETRO_MEMORY_SAVE_RAM` today.
- Later, not in this trial: a second physical screen (Retroid Pocket Duo and similar), other consoles, cheats or touch actions that write to the game.
- Similar projects: https://github.com/kyannon/gba-ds (GBA), https://github.com/iosue-iulianus/retro-ds (Super Nintendo, PlayStation).
- ARMSX2 3.1 (2026-12-27, sent by the Product Owner) shows panels of 87 PlayStation 2 games on a second screen, by its release notes. Read in its code, nothing run: each panel is C++ built into the emulator (`pcsx2/GamePanels/`, GPL-3.0), found by the serial and CRC of the disc, almost all of USA discs. It reads the main memory at fixed addresses, takes its pictures from the memory of the game, and writes to that memory to hide the gauges of the game. It is what this item avoids (games inside the engine), but its files say which addresses to read: a source for later PlayStation 2 packs, for the same discs only. Our ARMSX2 core does not have it. Two needs it adds to the interface of the packs: pictures read from the memory of the game, and hiding what the panel already shows.
- 2026-12-28, Product Owner: drawing belongs to each panel (HTML); what is universal is an API behind it that gives the data of the game. It is meant for other panel makers too, and may become a project of its own. Proposed order: cost of HTML on the Pixel 9a, Ecco with a simple panel, a second game on another console, then the separate project.
- Research of 2026-12-28 (files read on GitHub, nothing run): no universal format exists. Closest: EmuLnk (HTML panel, a JSON file per game naming addresses, 12 consoles; PolyForm Noncommercial, addresses tied to the core), GameHook (named values, HTTP and WebSocket, only the changes are sent; AGPL-3.0). rcheevos (MIT) has a memory map per console that can be reused.
- API proposed, nothing built: `game.info()`, `game.watch(names, cb)`, `game.watchMemory(ranges, cb)`, `game.read(ranges)`, `game.rom(start, size)`, `game.on(event, cb)`; addresses and byte order of the console, never of the core; read only; no network. The file per game names the values (address, type). For panel makers: a simulator in the browser that replays recorded data, a template, a package checker.
- Correction: the map of Ecco the Dolphin needs the video memory for its colours (`packages/games/shared/eccomap.ts` in MD Companion); air, health, level and position are in the work RAM.
- Cost trial published 2026-12-28 as the pre-release `essai-panneau-1` (branch `trial/panels`, never merged): a dummy panel beside a PlayStation 2 or GameCube game, none / 10 / 60 updates a second, 30 seconds each, measured by the performance report. Waiting for the Product Owner's reports from the Pixel 9a.
- First report of the cost trial (Product Owner, Pixel 9a, 2026-12-28, Final Fantasy XII with ARMSX2, 78 seconds): 24.7 images per second without panel, 25 with it at 10 and at 60 updates a second once it is open, for a game that draws 25. Two slow seconds (18 and 21) when the page opens: create it before the game runs. The page drew 57 to 59 images per second, about 1 ms each. The game process held 802 MB then 934 MB, without a measure before the panel, and the page has a process of its own that is not counted. Not measured: the reserve of speed left (fast forward), the GameCube, the battery.
