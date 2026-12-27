---
status: todo
---
# Dreamcast Games

## Description
OmniRetro plays Dreamcast games with the Flycast libretro core, like its other consoles: they show in the library with their title and cover, start with sound and touch controls, and keep their saves and save states (Product Owner, 2026-12-27: "ajoute dreamcast").

## Acceptance Criteria
- [ ] A Dreamcast game (`.chd`, `.gdi`, `.cdi` or a `.cue` with its tracks) of a ROM folder named like the console ("Dreamcast", "DC"…) shows once in the library, with its title and cover, and starts with sound and touch controls, up to four gamepads.
- [ ] The memory card saves (VMU) go to the save folder and are still there after a restart; save states work, automatic save on leaving included.
- [ ] A game on several discs lists once and offers Change disc, like the other disc games (ADR 036).
- [ ] Without the BIOS the game still starts if the core allows it (its info file marks `dc/dc_boot.bin` as optional, not checked in practice); otherwise the message names the file and where to put it.

## Notes
- Seen on 2026-12-27: the libretro buildbot has a nightly `flycast_libretro_android.so` for arm64-v8a, x86_64 and armeabi-v7a (arm64: 4,913,862 bytes zipped, 2026-12-26), GPL-2.0, OpenGL ES 2 or later or Vulkan 1.1 or later. Its extensions: `chd|cdi|elf|bin|cue|gdi|lst|zip|rar|dat|7z|m3u`. Unlike Dolphin, it runs on 32 bits, so the Xiaomi TV is possible.
- The same core also plays Naomi, Naomi 2 and Atomiswave arcade games from the MAME romsets (BIOS zips in `dc/`): out of scope here, to be decided apart (Arcade is FinalBurn Neo today, ADR 033).
- Not checked: speed on the Product Owner's Pixel 9a, which controller types the core offers, how it keeps VMU saves (files in its system folder, probably like Dolphin: ADR 058, ADR 046), the size of its states, the game titles (libretro database `Sega - Dreamcast`, serial read in the disc, ADR 049).
- `.bin` is shared with Mega Drive, Atari 2600 and 7800, and `.chd`, `.cue` with PlayStation, Sega CD and PC Engine CD: the folder name decides (ADR 021).
- Start from the work of items 105 (GameCube) and 034 (disc games); a trial APK for the Product Owner first is wise, as a Dreamcast is heavy for a phone.
