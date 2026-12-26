---
status: done
depends_on: [072]
---
# GameCube Games In The App

## Description
OmniRetro plays GameCube games with the Dolphin libretro core on OpenGL ES, like its other consoles. The trial of item 072 runs them smoothly on the Product Owner's Pixel 9a; this item turns it into a real feature.

## Acceptance Criteria
- [x] GameCube games (`.iso`, `.gcm`, `.gcz`, `.ciso`, `.rvz`) of a ROM folder named like the console show in the library with their title and cover, and start with sound, touch controls and gamepads, up to four players.
- [x] The progress saved by a game (memory card) is still there after a restart, and goes to the save folder like the saves of the other consoles.
- [x] Save states work, automatic save on leaving included; if the core cannot do it, the entries are not shown and the reason is recorded in an ADR.
- [x] PSP `.iso` games keep working as before, and the app says clearly that GameCube is not available where the core cannot run (32-bit devices, no OpenGL ES 3).

## Notes
- Starting point: local branch `trial/gamecube` (commits fa9d010, 17e43c5). It is a trial: each of its choices is looked at again, nothing is merged as is.
- Known from the trial (item 072): saving a state fails, cause not looked for; "GameCube Controller" must be set on each port; the ubershader mode does not compile on OpenGL ES, at least on the emulator; the core reads discs in place.
- Not looked at: games on two discs, titles by the game id read in the disc (like item 087), the GameCube IPL as an optional BIOS, rumble, size added to the APK (about 6 MB for the core and 1.6 MB for Dolphin's data, compressed).
- There is no maintained 32-bit core: not for the Product Owner's Xiaomi TV.

## Progress
2026-12-26, local branch `feature/gamecube` (worktree in the session scratchpad; submodule branch `gamecube-states`; nothing pushed). Third trial APK given to the Product Owner.
- Done and checked on the emulator with a homebrew and made-up files: quick save and load (59 MB state stored in 2.2 MB), memory card files both ways with the backup, titles from the game id, cover, disc set, Change disc offered.
- Not proven: that disc 2 is really read, four pads, `.rvz` and `.ciso` headers, a save made by a real game just before leaving.
- Left: the Product Owner's trial, ADRs, docs (`tools/gamedb/README.md` too), CHANGELOG, full review, push of the fork, then the merge.

2026-12-26, Product Owner, Pixel 9a, third APK, `.iso` games: a save made in a game is still there after leaving and starting again; still smooth. No two-disc game to try.

2026-12-26, done. Full review (18 agents), then corrections: an `.iso` the released app had indexed as PSP is placed again (index version 10), a state file cannot make the app allocate the size it claims, `.wia` and `.dol` dropped. Checked again on the emulator: update from v0.20.0, states, resume, GameCube and PSP saves both ways, the 64-bit message with the 32-bit APK. The Product Owner confirmed the covers.
Still not proven: disc 2 really read, four pads, rumble, `.rvz` and `.ciso` with a real game.
