---
status: todo
depends_on: [115]
---
# Move PS2 Saves Between Cards

## Description
Tools to go from one way of keeping PlayStation 2 saves to the other: take the saves of a game from a shared card into its own card, and put the saves of the cards per game into the shared one (Product Owner, 2026-12-27: "idéalement des outils pour migrer").

## Acceptance Criteria
- [ ] When the player changes the choice of item 115, the app offers to copy the saves to the new place; refusing changes nothing.
- [ ] After the copy, the game finds its saves in the new card, with both engines.
- [ ] No save is lost: the source cards stay, a save that already exists in the target is replaced only if the player says so, and a full card is reported with the saves that did not fit.
- [ ] A damaged or unknown card is reported and left as it is.

## Notes
- Shared to per game can start as a copy of the whole card. Per game to shared needs to read and write the file system of a card (folders of saves, allocation table, error correction codes): the larger part of the work.
- Save states (`.p2s`) of PCSX2 are out of reach: they only work in the emulator that made them.
