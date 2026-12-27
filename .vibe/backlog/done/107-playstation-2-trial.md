---
status: done
depends_on: [104]
---
# PlayStation 2 Trial

## Description
Find out whether PlayStation 2 games are playable inside OmniRetro on the Product Owner's phone (a Pixel 9a), like the GameCube trial of item 072 (2026-12-27: "Ça sera possible de viser la PS2 ?"). This item is a trial: nothing is merged as is.

## Acceptance Criteria
- [x] A trial APK starts a PS2 game of the Product Owner on their Pixel 9a, or the reason it cannot is recorded.
- [x] The Product Owner reports the speed and decides whether to integrate it.
- [x] What an integration needs is listed: BIOS, disc formats, memory cards, save states, size added to the APK.

## Notes
- Seen on 2026-12-27: the libretro buildbot has a nightly `pcsx2_libretro_android.so` (LRPS2) for arm64-v8a (10,629,016 bytes, 2026-12-26) and x86_64, none for armeabi-v7a. Its strings name ARM64 recompilers and Vulkan 1.1. Its info file asks for a PS2 BIOS (`pcsx2/bios`) and lists desktop OpenGL and Direct3D, not OpenGL ES: Vulkan (item 104) is probably needed.
- The other core, Play!, needs no BIOS according to its authors' design (not checked) but its info file says "significantly lower compatibility".
- Not checked: speed on a phone, whether our Vulkan bridge fits this core.

## Trial log
2026-12-27, local branch `trial/ps2` (submodule branch `ps2-trial`), nothing pushed. First trial APKs given to the Product Owner, one per engine.
- Engines compared: NetherSX2 is an app patched from AetherSX2, its page shows no engine source and no libretro core: only an external emulator is possible. ARMSX2 (GPL-3.0, a PCSX2 fork for ARM64, libretro nightly for arm64 only) is the first candidate, PCEE2 (GPL-3.0, tracks today's PCSX2, arm64 and x86_64) the second. LRPS2 was not tried: its page still says it does not run on ARM, though an arm64 nightly exists.
- Seen on the emulator with PCEE2 (x86_64) and a home-made boot program: disc read in place from the ROM folder, picture through our Vulkan path (right way up, right colours), memory cards created, quick save and load.
- The arm64 builds of both engines stop at once on the emulator, which translates ARM and shows an AMD processor; the x86_64 build of PCEE2 does not. ARMSX2 therefore never ran before the Product Owner's trial.
- Added to our fork for the trial: the older way of creating the Vulkan device (ARMSX2 has no other), and a frame rate changed during a game (a 50 Hz game would run at 60).
- For an integration: a PS2 BIOS is required (found by its content, 4 MiB); `.iso` and `.chd` tried or planned, `.cso` and `.bin` left out; memory cards are 8 MB files kept inside the app for now; about 14.5 MB of core (ARMSX2, compressed) and 3 MB of its resource files.
- 2026-12-27, Product Owner's Pixel 9a, screenshots of the first gameplay scene of Final Fantasy XII (European version, 50 Hz): 50 frames per second with both engines, 1.4 ms per frame shown for ARMSX2 and 12.9 ms for PCEE2. These times only cover the call to the core: ARMSX2 emulates the console on its own thread (seen in its libretro source), so they do not compare the two engines.
- Second trial APKs, same day: the BIOS files page and the launch say whether each PS2 BIOS is good, and why not (PS1 BIOS, archive, cut or damaged file), with the rules of PCSX2; a report that can be shared after each PS2 game.
- The Product Owner could not start a game after choosing the BIOS folder in Settings, only from the first setup. Not reproduced on the emulator (Android 11): the folder chosen in Settings is used at the next launch. Seen there: the message "needs BIOS" stayed on screen after the folder was chosen, and the BIOS files page did not list the PS2. Both changed in the second trial; the message also stays in the released app (same code, not tried there), to fix on main.
- 2026-12-27, second trial APK with ARMSX2 on the Pixel 9a (Android 17), report shared by the Product Owner: Final Fantasy XII (France) from a `.chd`, 50 frames per second in the scene captured, played for at least 1 min 40 s, ended without a crash. Four PS2 BIOS files recognised (two USA, two Europe). Leaving the game took about 3.4 s from the sound stopping to the library, state of 11 MB.
- 2026-12-27, decision of the Product Owner: integrate PlayStation 2 with both engines as a choice ("fourni les 2 et ajoute des options pour afficher des mesures et créer des rapports. On verra plus tard à l'usage quand je rencontrerai des ralentissements"). Only Final Fantasy XII was tried; no demanding game was compared. Next: items 109, 106 and 110.
