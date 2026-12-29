---
status: todo
depends_on: [066]
---
# 3DS DLC From CIA Files

## Description
Nintendo 3DS downloadable content comes as `.cia` files, which the Azahar core does not play and item 066 leaves out. The player can add the DLC of a 3DS game in OmniRetro, and the game then offers it.

## Acceptance Criteria
- [ ] The player can pick a DLC `.cia` file for a 3DS game, and the game shows that content when it runs
- [ ] A `.cia` that is not DLC, is for another game, or cannot be installed is refused with a message that says why
- [ ] The installed DLC is kept in the app and in the save folder with the game's saves, and the player can see which DLC a game has and remove it
- [ ] A `.cia` file in a ROM folder is not listed as a game

## Notes
Left out of item 066 by the PO's plan (updates and DLC). Open questions, none verified yet:
- Does the libretro build of Azahar (2128.0-alpha1 since ADR 070) install a `.cia` itself? The core reads `3ds|3dsx|app|axf|cci|cxi|elf|z3dsx|zcci|zcxi`, and its source has a `cia_container` and a title installer, but whether the libretro frontend can reach them is not known.
- DLC of the 3DS store are normally encrypted: the same decision as for encrypted games applies (the app does not decrypt, ADR to come with 066), so only decrypted `.cia` files could be accepted.
- Installed DLC lives in the console's virtual SD card under `title/0004008c/<low>/content` (not a save: item 066 leaves it out of the save sync), so where it is kept and whether it is copied to the save folder is a decision for this item.
- Updates (`title/0004000e`) are the same problem and may be handled together if the PO wants them.
