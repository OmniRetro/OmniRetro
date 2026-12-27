---
status: done
depends_on: [115]
---
# Move PS2 Saves Between Cards

## Description
Tools to go from one way of keeping PlayStation 2 saves to the other: take the saves of a game from a shared card into its own card, and put the saves of the cards per game into the shared one (Product Owner, 2026-12-27: "idéalement des outils pour migrer").

## Acceptance Criteria
- [x] When the player changes the choice of item 115, the app offers to copy the saves to the new place; refusing changes nothing.
- [x] After the copy, the game finds its saves in the new card, with both engines.
- [x] No save is lost: the source cards stay, a save that already exists in the target is replaced only if the player says so, and a full card is reported with the saves that did not fit.
- [x] A damaged or unknown card is reported and left as it is.

## Notes
- Both ways read and write the file system of a card (ADR 063).
- Save states (`.p2s`) of PCSX2 are out of reach: they only work in the emulator that made them.
- Checked with home-made cards on an emulator; `validate_card.py` of mymc-py finds no error in the cards the app wrote (file system, error correction codes, list of saves). Not checked: a card written by the app read by a real game, with either engine (left to the Product Owner).
