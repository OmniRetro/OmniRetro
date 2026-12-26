---
date: 2026-12-26
status: accepted
---
# GameCube with the Dolphin libretro core
**Context:** The Product Owner wants GameCube games inside OmniRetro. A trial on their Pixel 9a was smooth everywhere on OpenGL ES (item 072).
**Decision:** The Dolphin libretro core (buildbot nightly) is bundled for 64-bit devices, with its `Sys` folder as a core asset (ADR 034), on OpenGL ES 3. What it needs, each in the table that already holds that kind of fact:
- **64 bits:** there is no maintained 32-bit core. A new requirement, checked first at launch, says the game needs a 64-bit device and app.
- **Discs:** `.iso`, `.gcm`, `.ciso`, `.rvz` and `.gcz` are read in place. `.iso` is shared with the PSP, which keeps it unless the folder is named like the GameCube. "(Disc N)" images form a set, PSP ones still do not. Dolphin offers its disc control through the extended libretro interface only: our fork accepts it.
- **Titles:** by the 4-character game code of the disc header, for all but `.gcz`, from the Redump list of libretro (as ADR 049). A code of different games keeps the file name. Korean discs often share the code of the USA ones and show the USA title.
- **Controllers:** a port is empty for Dolphin until the frontend says what is in it, so "GameCube Controller" is set on the four ports, like the Nintendo 64.
- **Rumble** goes through the libretro interface like the other cores that have it; Dolphin's own messages on the picture are turned off by default.
- **States:** the core asks 64 MiB more than it writes. Our fork cuts the zeros at the end and gives them back on load. The state is then stored compressed, in version 3 of the container, for this core alone: a homebrew state goes from 59 to 2.2 MB. The debug variant of our fork is built optimised: unoptimised, copying such a state took over the 5 seconds the app waits. An older OmniRetro reads it as an unknown version.
- **In-game saves:** Dolphin writes one `.gci` file per save, one second after the game stopped writing, and never on a kill (ADR 013). Leaving a game waits 1.5 s before the files are read. They go to `gamecube/GC/<region>/Card A/` of the save folder, Dolphin's own layout, under the rules of the PSP saves (ADR 046), whose code is now shared by the two. A file whose size does not match its header is one being written: it is neither copied nor taken for a deletion.
**Reason:** Same guarantees as the other consoles, with files other emulators read.
**Limits:** The app says a game needs 64 bits or OpenGL ES 3 when it is launched, not in the library. No rewind. No GameCube BIOS (IPL): three files with the same name do not fit the BIOS catalog, and games run without it. Dolphin's "ubershaders" do not compile on OpenGL ES (seen on the emulator), so an effect can stutter the first time it shows. The saves do not go to Google Drive, like the PSP ones. Change disc was only tried with two copies of a homebrew, `.rvz` and `.ciso` with no real file.
**Rejected alternatives:** Launching the Dolphin app (its own controls and saves; the Product Owner chose the bundled core); compressing the states of every console (small already, and older versions could no longer read them); the memory card as one raw file (one conflict would touch the saves of every game).
