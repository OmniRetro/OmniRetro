---
date: 2026-12-30
status: accepted
---
# `.cia` files are read in place or installed by the app
**Context:** A Nintendo 3DS game, its update and its DLC all come as `.cia` files (issue #3). The Azahar libretro core opens none of them: it has no command to install one. It does read what is installed in its virtual SD card, `core-saves/Azahar/sdmc`.
**Decision:** The app does both jobs, without changing the core.
- **A game** in a ROM folder is listed and read in place. Its first content is an executable the core reads (`.cxi`): the core is given that part of the file alone, through a virtual file with an offset and a length, new in our fork of LibretroDroid.
- **An update or a DLC** is never listed. The player adds it from the menu of the game, **Updates and DLC**. The app copies its contents where the core looks for them.
- **An installation is whole or absent:** the files are written beside the SD card, then put in place by renames. What an interruption leaves is repaired at the next look, or before a 3DS game starts.
- **Kept in the app only:** what is installed is not copied to the save folder. On another device the `.cia` is added again.
- **Only decrypted files,** as for the other 3DS games (ADR 068).
- **Hashes are not checked:** the core does not check them, and decrypting a file can leave them wrong. Sizes and structure are checked.

```mermaid
flowchart TD
    F[".cia file"] --> W{What does it hold?}
    W -->|game, in a ROM folder| L[Listed in the library]
    L -->|only the executable part| C[Azahar core]
    W -->|update or DLC, added from the game menu| K{Decrypted, same game, whole, enough room?}
    K -->|no| M[Message with the next step]
    K -->|yes| S["Copy in Azahar/installing"]
    S -->|renames| T["Azahar/sdmc: title/0004000e or 0004008c"]
    T -->|read at the next start| C
```

The diagram shows the two ways a `.cia` reaches the core.
**Reason:** A game takes no more room than its file, and an update or DLC is one choice in a menu.
**Limits:** A save state made before an update or DLC is added or removed may no longer suit the game: the screen says so. A `.cia` in a zip is not handled. The core does not run on the emulator: the start of a `.cia` game and the effect of an update or DLC were read in the core's source, then confirmed on the Product Owner's phone (2026-12-30, `essai-3ds-5`).
**Rejected alternatives:** installing the game too (its size twice on the device); adding an install command to our build of Azahar (one more change to keep at each new version); copying what is installed to the save folder (up to gigabytes to synchronise, for files the player already has).
