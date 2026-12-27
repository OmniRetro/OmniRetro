---
status: done
depends_on: [104, 107]
---
# PlayStation 2 Games With Two Engines

## Description
OmniRetro plays PlayStation 2 games like its other consoles, with two engines the player chooses between: ARMSX2 and PCEE2. The trial of item 107 ran Final Fantasy XII at full speed with both on the Product Owner's Pixel 9a; the Product Owner wants both, to compare them in use (2026-12-27: "fourni les 2").

## Acceptance Criteria
- [x] A PS2 game (`.iso`, `.chd`) of a ROM folder named like the console shows in the library with its title and cover, and starts with sound, touch controls and gamepads.
- [x] User can choose ARMSX2 or PCEE2 in the PlayStation 2 settings; a quick save of the other engine is named as such and never loaded (ADR 051).
- [x] Settings > BIOS files says whether a PS2 BIOS is good or why not, and a game without a good one does not start and gives the reason.
- [x] A save made in a game (memory card) is still there after a restart, and goes to the save folder.
- [x] Where the engines cannot run (32-bit device, no Vulkan) the app says so clearly.

## Notes
- Starting point: local branch `trial/ps2` (submodule branch `ps2-trial`), a trial: each choice is looked at again, nothing is merged as is. Worth keeping from the fork: the older Vulkan device negotiation, the frame rate changed during a game.
- Proposed default: ARMSX2 (made for ARM phones). It has no x86_64 build: only PCEE2 can be checked on the emulator.
- Not looked at: whether both engines can share the memory cards, game titles by the serial read in the disc (ADR 049), `.cso` and `.bin`, multitap, rumble, which BIOS an engine picks among several regions.
- Size: about 15 to 17 MB per engine in the 64-bit APK (compressed, resource files included).

## Findings before the plan
- 2026-12-27, seen in the engines: each writes memory cards as `.ps2` files (`Mcd001.ps2`); PCEE2 keeps them in `<saves>/pcsx2/memcards`. That a card of one opens in the other is not tried.
- The libretro Redump dat for the PlayStation 2 has the serials, written with three dashes (`SLES---54355`): titles by serial are possible as for the PlayStation.
- Baseline on 29515c6: 2908 standard and 2973 drive tests, no failure; the build passes.

## Progress
Done on 2026-12-27 (ADR 060), released in v0.22.0.
- Seen on the emulator with PCEE2, a home-made BIOS and boot program: titles, BIOS page and messages, card created through the link, card both ways with its backup, conflict set aside, card recovered after a kill, quick save, load and resume; 32-bit APK; PSP and GameCube still fine.
- Full review (17 agents), then corrections checked by hand and by the tests, not reviewed again. One real bug found: in the 32-bit APK the GameCube and the PlayStation 2 had no engine at all.
- Not tried before the release, by decision of the Product Owner ("publie une version et je testerais"): ARMSX2 with the final code, a save made in a real game and found again after a restart, the same card opened by the other engine.
