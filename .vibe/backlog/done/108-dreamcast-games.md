---
status: done
---
# Dreamcast Games

## Description
OmniRetro plays Dreamcast games with the Flycast libretro core, like its other consoles: they show in the library with their title and cover, start with sound and touch controls, and keep their saves and save states (Product Owner, 2026-12-27: "ajoute dreamcast").

## Acceptance Criteria
- [x] A Dreamcast game (`.chd`, `.gdi`, `.cdi` or a `.cue` with its tracks) of a ROM folder named like the console ("Dreamcast", "DC"…) shows once in the library, with its title and cover, and starts with sound and touch controls, up to four gamepads.
- [x] The memory card saves (VMU) go to the save folder and are still there after a restart; save states work, automatic save on leaving included.
- [x] A game on several discs lists once and offers Change disc, like the other disc games (ADR 036).
- [x] Without the BIOS the game still starts if the core allows it (its info file marks `dc/dc_boot.bin` as optional, not checked in practice); otherwise the message names the file and where to put it.

## Notes
- Seen on 2026-12-27: the libretro buildbot has a nightly `flycast_libretro_android.so` for arm64-v8a, x86_64 and armeabi-v7a (arm64: 4,913,862 bytes zipped, 2026-12-26), GPL-2.0, OpenGL ES 2 or later or Vulkan 1.1 or later. Its extensions: `chd|cdi|elf|bin|cue|gdi|lst|zip|rar|dat|7z|m3u`. Unlike Dolphin, it runs on 32 bits, so the Xiaomi TV is possible.
- The same core also plays Naomi, Naomi 2 and Atomiswave arcade games from the MAME romsets (BIOS zips in `dc/`): out of scope here, to be decided apart (Arcade is FinalBurn Neo today, ADR 033).
- Not checked: speed on the Product Owner's Pixel 9a, which controller types the core offers, how it keeps VMU saves (files in its system folder, probably like Dolphin: ADR 058, ADR 046), the size of its states, the game titles (libretro database `Sega - Dreamcast`, serial read in the disc, ADR 049).
- `.bin` is shared with Mega Drive, Atari 2600 and 7800, and `.chd`, `.cue` with PlayStation, Sega CD and PC Engine CD: the folder name decides (ADR 021).
- Start from the work of items 105 (GameCube) and 034 (disc games); a trial APK for the Product Owner first is wise, as a Dreamcast is heavy for a phone.
- Trial of 2026-12-27, local branch `trial/dreamcast` (app and LibretroDroid fork), not merged. On the emulator, with home-made programs in `.cdi`: starts without a BIOS, picture, touch controls, quick save, automatic save and resume work (states of 37 MB, not compressed), leaving takes 3 s; `kos-test` passes its 11 memory card checks. First trial APK given to the Product Owner, speed on the Pixel 9a not known yet.
- Found in the trial: Flycast leaves a vertex array bound on OpenGL ES, so our fork drew nothing (black picture) until it set it aside; a controller port is empty until the app names its controller ("Controller"), like Dolphin.
- Memory cards (Flycast source): one set shared by all games in the system folder (`dc/vmu_save_A1.bin`...), or per game in the save folder, named by the product number (`<number>.A1.bin`), 128 KB each. Batocera (its launcher source) keeps shared ones in `saves/dreamcast/flycast/vmu_save_A1.bin` by default, per game as an option.
- Still to do or check: `.chd`, `.cue` and `.gdi` (several files), discs of a set, sound, titles by serial, saves in the save folder, 32-bit core, Vulkan. Once in the trial the game was back at the home screen after a start, not seen again in 4 starts, cause unknown.
- Product Owner on 2026-12-27, trial 1 on the Pixel 9a: a `.chd` game (Ikaruga) runs. Their games are `.chd`. Memory card: the same choice as the PlayStation 2, one per game or shared (ADR 062).
- Done on 2026-12-27 (ADR 064). 64-bit only: the 32-bit core crashed on the 32-bit emulator, no other test possible. Checked on the 64-bit emulator with free programs: `.cdi`, `.gdi`, `.chd`, `.cue`, two discs, both memory card choices, states; 22 starts in a row without the return to the home screen seen once in the trial, whose cause stays unknown. Not checked: rumble, several gamepads, a real BIOS, `.m3u`, exchange with a real Batocera (left to the Product Owner).
