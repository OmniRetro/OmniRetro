---
date: 2026-12-27
status: superseded by 062 (one memory card per game only: now a choice)
---
# PlayStation 2 with two engines
**Context:** The Product Owner wants PlayStation 2 games inside OmniRetro. In a trial on their Pixel 9a, Final Fantasy XII held 50 frames per second with two libretro cores, ARMSX2 and PCEE2, both built on PCSX2 (item 107). They asked for both, to be compared in use.
**Decision:** Both cores are bundled, ARMSX2 by default, chosen like the Game Boy ones (ADR 051). What is new:
- **Vulkan only:** these cores have no OpenGL ES renderer. They need a 64-bit process, Android 8 and Vulkan 1.1, checked before launch. ADR 059 offered Vulkan to Dolphin alone, with a way back to OpenGL ES: these two always use it, and a failure only asks to start the game again.
- **A core missing from the APK:** ARMSX2 has no x86_64 library. A core whose library is not in the APK is neither offered nor chosen; when none is there (32-bit APK), the default stays, so that its requirement tells the player why the game cannot start.
- **A system folder per core:** their resource files have the same names and different contents.
- **BIOS:** not in the catalog, which knows files by CRC. A BIOS is recognised by its content, as PCSX2 does. Only one is given to the core, which would take the first it finds: the region of the game first, then the newest version.
- **One memory card per game:** `ps2/<game>.ps2` in the save folder, a standard 8 MB card, under the rules of the PSP and GameCube saves (ADR 046, 058). Both cores open `Mcd001.ps2`: before each start this is made a symbolic link to the card of the game. PCSX2 writes through buffered streams, so our fork flushes them before the card is read.
- **States:** compressed as those of Dolphin (container version 3, ADR 058), which are no longer alone in this.
- **Our fork** also accepts the older way of creating the Vulkan device, the only one ARMSX2 has, and follows a frame rate changed during a game (50 Hz games).

```mermaid
flowchart LR
    S["Save folder: ps2/Game.ps2"] <-->|"synced at start and on leaving"| A["App: core-saves/ps2/Game.ps2"]
    L1["ARMSX2: Mcd001.ps2 (link)"] --> A
    L2["PCEE2: Mcd001.ps2 (link)"] --> A
```

**Reason:** One card per game keeps a conflict or a damaged card to one game, and gives each game its own backups.
**Limits:** A game does not see the saves of another one. No `.cso`, `.bin`, rewind, disc set or multitap. A `.chd` whose first sectors are stored with Huffman or FLAC shows its file name. ARMSX2 only runs on a phone: on the emulator only PCEE2 can be checked. About 30 MB more in the 64-bit APK.
**Rejected alternatives:** NetherSX2 (an app, no engine source, not embeddable); one engine only (the Product Owner wants to judge in use); one card for all the games, as on the console (one conflict would touch every game); copying the card in and out instead of linking it (a game killed would lose its last save).
