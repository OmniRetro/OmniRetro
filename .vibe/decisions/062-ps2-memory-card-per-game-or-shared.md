---
date: 2026-12-27
status: accepted
---
# PlayStation 2 memory card, one per game or shared
**Context:** ADR 060 gives each game its own card, `ps2/<game>.ps2`. The Product Owner also plays on Batocera, which keeps one card for all the games and offers nothing else, and wants to synchronise the save folder between the two. This replaces the part of ADR 060 that refused one card for all the games.
**Decision:** A PlayStation 2 setting chooses the card: one per game (default, unchanged) or shared. The shared card is `ps2/pcsx2/Mcd001.ps2`, where Batocera has it; when that one is missing and `ps2/Mcd001.ps2` exists, that one. The settings show the file in use. It is one more layout of the emulator's file saves, under the same rules (ADR 046): in the app it has its own folder and record, so changing the choice loses no card. It is recorded, backed up and set aside under its own name and not the one of a game, and restoring a backup says that every game goes back. For both choices, a card found in the folder is the save of the game even if the game never wrote to it here: a resumed game must not hide newer progress made elsewhere.

```mermaid
flowchart LR
    C{Memory card} -->|one per game| G["ps2/Game.ps2"]
    C -->|shared| B{"ps2/pcsx2/Mcd001.ps2 there, or no card yet?"}
    B -->|yes| P["ps2/pcsx2/Mcd001.ps2 (Batocera)"]
    B -->|"no, and ps2/Mcd001.ps2 there"| R["ps2/Mcd001.ps2"]
```

**Reason:** The same file for both, without a conversion at each start.
**Limits:** A conflict on the shared card concerns every game, as do its 8 MB and its three previous versions kept as backups. A resumed game asks which progress to use as soon as another game changed the card. A card PCSX2 keeps as a folder is refused.
**Rejected alternatives:** shared only (the Product Owner wants both); splitting and merging a shared card at each start (needs to write the file system of a card, item 116, and a mistake there would touch every game); choosing the newest of two cards found (the file in use would change by itself).
