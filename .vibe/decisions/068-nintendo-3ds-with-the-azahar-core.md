---
date: 2026-12-29
status: accepted
---
# Nintendo 3DS with the Azahar libretro core
**Context:** The Product Owner wants Nintendo 3DS games in the app (item 066). A trial on their Pixel 9a ran a commercial game at 60 images a second with Vulkan, with its saves and its touch screen.
**Decision:** The Azahar 2127.1.1 libretro core (official release, GPL-3.0) is bundled for 64-bit ARM, the only Android build Azahar publishes. What it needs, each in the table that already holds that kind of fact:
- **Games:** `.3ds`, `.cci`, `.cxi`, `.3dsx`, `.zcci` and `.zcxi`, read in place, decrypted. The header says whether a game is encrypted: the app reads it before the launch and explains what to do, because the core only fails to load.
- **Devices:** the gate asks whether the APK holds the core's library, which answers for 32-bit ARM and x86 at once, then for Vulkan 1.1 or OpenGL ES 3.2, the version the core asks for.
- **Drawing:** Vulkan by default, OpenGL ES as a choice. The core draws with Vulkan on Android whatever context it is given, so the choice is also sent as its option `citra_graphics_api`. A device without Vulkan 1.1 uses OpenGL ES whatever was chosen; the stored choice stays.
- **Screens:** the settings of the Nintendo DS (ADR 024, 026) serve both consoles. What depends on the core (options, picture size, touch area, gap) is behind `TwoScreenCore`, one object per core. The 3DS has no gap: its core offers none. In its big and small picture the core leaves black bars above and below, which the touch area counts.
- **Saves:** the save of a title is a tree of files, in the layout the core uses, kept the same in the app and in the save folder as for the PSP (ADR 046). Installed titles, updates and DLC are left out. Each save is read in turn and only its digest is kept, for every console: together they would fill the memory as games are added. A file or folder in the way of a save is replaced; a hidden file or a conflict copy never is.
- **Stick clicks:** never sent to the core, which would swap the screens (L3) or touch the lower one (R3) without the app knowing.
- **Index:** version 12, so a zip holding a 3DS game, listed before without a console, is read again.
- **Titles:** by the product code of the header, from the No-Intro lists. A code shared by several regions gives no title: the file name is kept.
- **Language:** the console speaks the language of the app until the player chooses another.

```mermaid
flowchart LR
    F[Game file] --> D{Core in this APK?}
    D -->|no| N["Message: needs a 64-bit ARM device"]
    D -->|yes| V{Vulkan 1.1 or OpenGL ES 3.2?}
    V -->|no| O["Message: what the device lacks"]
    V -->|yes| H{Header}
    H -->|encrypted| M["Message: decrypt it with GodMode9"]
    H -->|decrypted| C[Azahar core]
    C <--> A["core-saves/Azahar/sdmc (app)"]
    A <-->|copied at start and at save| S["3ds/Azahar/sdmc (save folder)"]
    T[TwoScreenCore] -->|layout options| C
    T -->|touch area| P[Finger on the lower screen]
```

The diagram shows the checks a game goes through before the core starts, where its saves are kept, and what the screen layout decides.
**Reason:** Same guarantees as the other consoles, with a save folder in the core's own layout.
**Limits:** OpenGL ES works but is too slow to play on the Product Owner's Pixel 9a (2026-12-29), so a device without Vulkan 1.1 will probably be too slow as well. No half-written save can be told from a whole one, so none is held back. Every save of the console is read at each start: the time it takes with large extra data is not measured. No rewind, no stereoscopic 3D, no update nor DLC (item 123 for the DLC).
**Rejected alternatives:** decrypting games in the app: it needs the keys of a console, which the app must not ship; the external app Azahar alone: no save folder, no touch layouts, no save states of the app; a copy of the Nintendo DS screen code for the 3DS: two sets of settings to keep the same.
