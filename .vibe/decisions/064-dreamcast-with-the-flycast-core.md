---
date: 2026-12-27
status: accepted
---
# Dreamcast with the Flycast libretro core
**Context:** The Product Owner wants Dreamcast games in the app. A first trial on their Pixel 9a ran a `.chd` game. Their games are `.chd`, and they want the same memory card choice as on PlayStation 2 (ADR 062).
**Decision:** The Flycast libretro core (buildbot nightly, GPL-2.0) is bundled for 64-bit devices, on OpenGL ES. What it needs, each in the table that already holds that kind of fact:
- **Discs:** `.cdi` and `.gdi` are only Dreamcast; `.chd`, `.cue` and `.m3u` go by their folder. A `.gdi` is a track sheet like a `.cue` (ADR 036). The high-density area of a disc starts with its third track: the reader takes the header there, in a `.chd` too.
- **Titles:** by the product number of the header, letters and digits only, because a disc writes `MK-5105950` for the `MK-51059-50` of the list. The files of many `.gdi` games have the same names and sizes, so the same sheet text: the product number is mixed into the key of a `.gdi` game, or one game would start for another. A `.gdi` named like any other (`disc.gdi`) gives its game the name of its folder, or games would share their saves.
- **Memory card:** the card of the first controller, one per game (`dreamcast/<game>.A1.bin`, default) or shared (`dreamcast/flycast/vmu_save_A1.bin`, where Batocera has it by default). Flycast always opens the same file; the app links it to the card in use, as for the PlayStation 2, whose code now serves both (`MemoryCardSaveData`). The core option that would choose the file is hidden.
- **Controllers:** a port is empty until the app names its controller, as with Dolphin.
- **BIOS:** optional, the core has its own. `dc_boot.bin` is in the catalog, which can now place a file in a subfolder (`dc/`).
- **States:** 28 to 38 MB, stored compressed like those of the GameCube.

```mermaid
flowchart LR
    F["Flycast opens dc/vmu_save_A1.bin"] -->|link| C{Memory card setting}
    C -->|one per game| G["core-saves/dreamcast/Game.A1.bin"]
    C -->|shared| S["core-saves/dreamcast_shared/vmu_save_A1.bin"]
    G <-->|copied at start and at save| GF["dreamcast/Game.A1.bin"]
    S <-->|copied at start and at save| SF["dreamcast/flycast/vmu_save_A1.bin (Batocera)"]
```

**In our fork of LibretroDroid:** a frame is drawn with no vertex array and no buffer bound, which Flycast leaves bound (the picture was black), and a path with a repeated slash finds its virtual file (`/disc//track01.bin`).
**Reason:** Same guarantees as the other disc consoles, with files other emulators read.
**Limits:** Only the card of the first controller goes to the save folder; those of the others stay in the app, shared by all games. With the shared card, a resumed game asks which progress to use as soon as another game saved: unlike a PlayStation 2 save, a Dreamcast one does not name its disc. A `.cdi` keeps its file name for a title. The key of a `.gdi` changes when its third track, still being copied at the first scan, is read: a favorite set in between is lost. No rewind.
**Rejected alternatives:** the 32-bit core of the buildbot: a game crashed at its start on the 32-bit emulator, which translates ARM code; whether a real device would crash too is not known, and no game was ever seen running with it; Flycast's own file per game (named by product number, which changes with the disc of a set and tells the player nothing); Vulkan (Flycast ignores the device extensions the frontend asks for, which our fork needs: backlog item 119); Naomi and Atomiswave games, which the core also runs (Arcade is FinalBurn Neo, ADR 033).
