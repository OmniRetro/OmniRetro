# Bundled Libretro cores

The cores are prebuilt binaries, vendored for `arm64-v8a`, `x86_64` and `armeabi-v7a` (Dolphin, Flycast and PCEE2: the first two only; ARMSX2 and Azahar: the first only): from LemuroidCores 1.17.0 (`lemuroid_core_<name>`) except where the table says otherwise. Genesis Plus GX (ADR 046), Mednafen PCE Fast (ADR 048) and Azahar (ADR 071) are the only ones we change: GitHub builds them in our organisation, `tools/cores/cores.tsv` lists their releases and `tools/cores/fetch-cores.sh` installs them (ADR 073).

The dates in the table are those of the 64-bit files. The `armeabi-v7a` files of the libretro buildbot cores are the nightlies of 2026-12-21 (PPSSPP: 2026-12-22); those of LemuroidCores have the same version as the 64-bit ones.

| Core | File | Systems | Licence |
|---|---|---|---|
| mGBA | `libmgba_libretro_android.so` | Game Boy Advance, and Game Boy and Game Boy Color when chosen | MPL-2.0 |
| FCEUmm | `libfceumm_libretro_android.so` | NES | GPL-2.0 (not verified against the core sources) |
| Snes9x | `libsnes9x_libretro_android.so` | Super Nintendo | non-commercial Snes9x licence (not verified against the core sources) |
| Gambatte | `libgambatte_libretro_android.so` | Game Boy, Game Boy Color | GPL-2.0 (not verified against the core sources) |
| Genesis Plus GX | `libgenesis_plus_gx_libretro_android.so` | Mega Drive, Sega CD, Master System, Game Gear | not verified; the commit LemuroidCores 1.17.0 ships (`cecccacf`) with our changes: [OmniRetro/Genesis-Plus-GX](https://github.com/OmniRetro/Genesis-Plus-GX) |
| melonDS DS | `libmelondsds_libretro_android.so` | Nintendo DS | GPL-3.0 (not verified against the core sources); libretro buildbot nightly `melondsds_libretro_android.so` of 2026-12-08, not LemuroidCores |
| Stella | `libstella_libretro_android.so` | Atari 2600 | GPL-2.0 (not verified against the core sources); libretro buildbot nightly of 2026-12-09, not LemuroidCores |
| ProSystem | `libprosystem_libretro_android.so` | Atari 7800 | GPL-2.0 (not verified against the core sources); libretro buildbot nightly of 2026-12-09, not LemuroidCores |
| Handy | `libhandy_libretro_android.so` | Atari Lynx | zlib (not verified against the core sources); libretro buildbot nightly of 2026-12-09, not LemuroidCores |
| Mednafen PCE Fast | `libmednafen_pce_fast_libretro_android.so` | PC Engine, PC Engine CD | GPL-2.0 (not verified against the core sources); the commit of the libretro buildbot nightly of 2026-12-12 (`2e08e70`) with our changes: [OmniRetro/beetle-pce-fast-libretro](https://github.com/OmniRetro/beetle-pce-fast-libretro) |
| Mednafen NGP | `libmednafen_ngp_libretro_android.so` | Neo Geo Pocket, Neo Geo Pocket Color | GPL-2.0 (not verified against the core sources); libretro buildbot nightly of 2026-12-12, not LemuroidCores |
| Mednafen WonderSwan | `libmednafen_wswan_libretro_android.so` | WonderSwan, WonderSwan Color | GPL-2.0 (not verified against the core sources); libretro buildbot nightly of 2026-12-12, not LemuroidCores |
| FinalBurn Neo | `libfbneo_libretro_android.so` | Arcade | non-commercial FBNeo licence (https://github.com/finalburnneo/FBNeo/blob/master/src/license.txt); libretro buildbot nightly of 2026-12-14, not LemuroidCores |
| PCSX ReARMed | `libpcsx_rearmed_libretro_android.so` | PlayStation | GPL-2.0 (not verified against the core sources); version "PCSX-ReARMed r25l-80-g228c14e1" |
| Mupen64Plus-Next (GLES3) | `libmupen64plus_next_gles3_libretro_android.so` | Nintendo 64 | GPL-2.0 (not verified against the core sources); version "2.8-Vulkan 222acbd" |
| PPSSPP | `libppsspp_libretro_android.so` | PSP | GPL-2.0 (not verified against the core sources); libretro buildbot nightly of 2026-12-15, not LemuroidCores |
| Dolphin | `libdolphin_libretro_android.so` | GameCube | GPL-2.0-or-later (its libretro info file); libretro buildbot nightly of 2026-12-25 (Dolphin 2612, commit string `5bd5ebed8074` in the file), not LemuroidCores; no `armeabi-v7a` file: none is maintained |
| Flycast | `libflycast_libretro_android.so` | Dreamcast | GPL-2.0 (its libretro info file); libretro buildbot nightly of 2026-12-28 (commit string `fca27f0` in the file), the first here that can draw with Vulkan (ADR 077), not LemuroidCores; no `armeabi-v7a` file: the one of the buildbot crashed at the start of a game in the only 32-bit test we have (ADR 064) |
| ARMSX2 | `libarmsx2_libretro_android.so` | PlayStation 2 | GPL-3.0 (its libretro info file); libretro nightly of 2026-12-26, not LemuroidCores; `arm64-v8a` only: no other is built |
| PCEE2 | `libpcee2_libretro_android.so` | PlayStation 2, when chosen | GPL-3.0 (its libretro info file); not LemuroidCores; no `armeabi-v7a` file: none is built |
| Azahar | `libazahar_libretro_android.so` | Nintendo 3DS | GPL-3.0 (the licence of its repository); the tag 2127.1.1 (`5f88522`) with our changes (why: ADR 071): [OmniRetro/azahar](https://github.com/OmniRetro/azahar); `arm64-v8a` only: no other is built |

A core of a new system is added here and to `Core` in `rom/RomResolver.kt`; `KnownSystemsTest` fails when a known system has no core in one of the three folders (Dolphin, Flycast and PCEE2: the two 64-bit ones; ARMSX2 and Azahar: `arm64-v8a` only).

The PSP core reads fonts and a compatibility list from `PPSSPP/` in its system directory: `../assets/ppsspp.zip` is the libretro buildbot `assets/system/PPSSPP.zip` of 2026-12-16 (sha256 `4c4c4fad...df90`, 181 entries under a top-level `PPSSPP/` folder), unpacked at the first PSP launch.

The GameCube core reads per-game settings and fonts from `dolphin-emu/Sys/` in its system directory: `../assets/dolphin.zip` is the libretro buildbot `assets/system/Dolphin.zip` of 2026-12-25 without its `Themes` folder and `wiitdb-*.txt` files, which a libretro core does not show. It holds no BIOS of Nintendo.

The PlayStation 2 cores read their shaders, fonts and game lists from `pcsx2/resources/` in their own system directory: `../assets/armsx2.zip` and `../assets/pcee2.zip` hold that folder from the sources of each core. They hold no BIOS.
