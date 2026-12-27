---
status: todo
---
# List Only the Useful PS2 BIOS Files

## Description
BIOS files lists every good PlayStation 2 BIOS, also those the app never starts a game with. The Product Owner wants only the useful ones (2026-12-27: "il faut afficher que les BIOS utiles").

## Acceptance Criteria
- [ ] Among the good PlayStation 2 BIOS files, only those a game can start with are listed: the one the app picks for each region.
- [ ] A line says how many other good ones are not used; it is absent when there are none.
- [ ] Unusable files stay listed with their reason.
- [ ] The BIOS a game starts with does not change, nor do the lists of the other consoles.

## Notes
- `chooseBios` in `bios/Ps2Bios.kt` makes the choice: region first, then the newest version, then the name.
- Plan approved by the Product Owner on 2026-12-27.
