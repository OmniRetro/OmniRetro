---
status: todo
depends_on: [108]
---
# Move Dreamcast Saves Between Cards

## Description
When the player changes the Dreamcast memory card choice, offer to copy the saves to the new place, as for the PlayStation 2 (item 116, ADR 063).

## Acceptance Criteria
- [ ] Changing the choice offers to copy the saves; refusing changes nothing.
- [ ] No save is lost: the source cards stay, a save on both sides is replaced only if the player says so, and the saves that do not fit are named.

## Notes
- Announced to the Product Owner in the plan of item 108 as a separate item.
- A card (VMU) is 128 KB: 256 blocks of 512 bytes, a FAT and a flat directory. A save does not carry the serial of its disc: which game it belongs to is an open question for the way from shared to per game.
