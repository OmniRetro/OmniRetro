---
status: done
---
# Nintendo 3DS

## Description
OmniRetro plays Nintendo 3DS games with a bundled core, if one runs well enough on real phones. Moved out of item 054 (2026-12-08): the only libretro core, Citra, is arm64 only, about 32 MB, has no save states in Lemuroid, and may need hardware rendering that LibretroDroid 0.14.0 is not known to support.

## Acceptance Criteria
- [x] A feasibility test on a real arm64 device shows whether a 3DS test game starts and runs at a playable speed inside OmniRetro; the result decides whether the rest of this item goes ahead
- [x] If it goes ahead: a `.3ds` game starts with sound and saves, and the app tells the player clearly on a device or emulator where the 3DS core cannot run
- [x] Settings shows any system files the 3DS core needs, and a game whose required file is missing does not start and says which file is missing

## Notes
Starts with a spike. Open questions: Citra libretro core availability and version for Android, hardware render support in LibretroDroid, save state support, app size (+32 MB), the circle pad (item 032) and the touch screen (item 033). The x86_64 emulator used for runtime checks has no Citra build, so KnownSystemsTest's two-ABI rule needs an exception.

## Trial log
- 2026-12-28: the PO asked for a trial on their Pixel 9a. Engine: Azahar 2127.1.1, successor of Citra, whose project publishes an arm64 libretro core (39 MB, GPL-3.0; Vulkan 1.1 or OpenGL ES 3.2, own save states already compressed, games read in place). Branch `trial/3ds`, never merged as is; test build `essai-3ds-1`.
- Checked on the Android 11 emulator with a copy of the core where two ARM instructions its translator does not know were neutralised, and the core's recompilers off: the free game Celeste Classic (`.3dsx`) plays with Vulkan in portrait and landscape; an encrypted game gives a message.
- Not checked: a quick save (with Vulkan it crashes the software renderer of the emulator each time), OpenGL ES (the emulator stops at ES 3.0), the touch screen, a commercial game.
- 2026-12-28, result on the PO's Pixel 9a: a commercial game shows 60 images/s with Vulkan (screenshot, both screens right in portrait); the in-game save, the quick save and touch on the lower screen work. Not reported yet: landscape, OpenGL ES, leaving and resuming.
- To do for the real integration: the save folder (saves are under `Azahar/`), screen layouts to choose as on the DS, the C-stick, game titles, the x86_64 exception and the tables of the tests.

## Approved plan
Approved by the PO on 2026-12-28, without a release:
1. Console "Nintendo 3DS" in the library for decrypted games (`.3ds`, `.cci`, `.cxi`, `.3dsx`, `.zcci`, `.zcxi`), no BIOS, Vulkan by default, OpenGL ES as a choice.
2. In-game saves in a 3DS subfolder of the save folder, with an identical copy in the app, as for PSP and GameCube.
3. Screen layout chosen separately for portrait and landscape: stacked, side by side, one big and one small, one screen.
4. C-stick by touch and gamepad.
5. Titles and covers if a reliable name database exists, otherwise the file name.
6. Clear messages: an encrypted game says to decrypt it with GodMode9; a device that cannot run the core is told.

Left out: `.cia`, rewind, stereoscopic 3D, game updates and DLC. To look into: bringing over the saves made in the trial app.

## Result
- 2026-12-29: integrated (ADR 068). The saves made in the trial app stay in the app's own folder and are copied to the save folder at the first launch of a build installed over it (seen on the emulator with saves made by hand).
- For the PO's phone, the emulator being unable to show them: the big picture in landscape at full speed, OpenGL ES, leaving and resuming, a save written by a real game, the C-stick in a game that uses it.
- System files: none is asked for, so there is no missing file to name.
- 2026-12-29, `essai-3ds-2` on the PO's Pixel 9a: everything works. OpenGL ES works too but is too slow to play; Vulkan stays the default.
