---
status: blocked
---
# Nintendo 3DS

## Description
OmniRetro plays Nintendo 3DS games with a bundled core, if one runs well enough on real phones. Moved out of item 054 (2026-12-08): the only libretro core, Citra, is arm64 only, about 32 MB, has no save states in Lemuroid, and may need hardware rendering that LibretroDroid 0.14.0 is not known to support.

## Acceptance Criteria
- [ ] A feasibility test on a real arm64 device shows whether a 3DS test game starts and runs at a playable speed inside OmniRetro; the result decides whether the rest of this item goes ahead
- [ ] If it goes ahead: a `.3ds` game starts with sound and saves, and the app tells the player clearly on a device or emulator where the 3DS core cannot run
- [ ] Settings shows any system files the 3DS core needs, and a game whose required file is missing does not start and says which file is missing

## Notes
Starts with a spike. Open questions: Citra libretro core availability and version for Android, hardware render support in LibretroDroid, save state support, app size (+32 MB), the circle pad (item 032) and the touch screen (item 033). The x86_64 emulator used for runtime checks has no Citra build, so KnownSystemsTest's two-ABI rule needs an exception.

## Trial log
- 2026-12-28: the PO asked for a trial on their Pixel 9a. Engine: Azahar 2127.1.1, successor of Citra, whose project publishes an arm64 libretro core (39 MB, GPL-3.0; Vulkan 1.1 or OpenGL ES 3.2, own save states already compressed, games read in place). Branch `trial/3ds`, never merged as is; test build `essai-3ds-1`.
- Checked on the Android 11 emulator with a copy of the core where two ARM instructions its translator does not know were neutralised, and the core's recompilers off: the free game Celeste Classic (`.3dsx`) plays with Vulkan in portrait and landscape; an encrypted game gives a message.
- Not checked: a quick save (with Vulkan it crashes the software renderer of the emulator each time), OpenGL ES (the emulator stops at ES 3.0), the touch screen, a commercial game.
- 2026-12-28, result on the PO's Pixel 9a: a commercial game shows 60 images/s with Vulkan (screenshot, both screens right in portrait); the in-game save and the quick save work. Not reported yet: landscape, touch on the lower screen, OpenGL ES, leaving and resuming.
- To do for the real integration: the save folder (saves are under `Azahar/`), screen layouts to choose as on the DS, the C-stick, game titles, the x86_64 exception and the tables of the tests.

## Blocked
Waits for the PO's approval of the integration plan.
