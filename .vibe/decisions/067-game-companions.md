---
date: 2026-12-28
status: accepted
---
# Game companions run in an isolated web view

**Context:** Companions (item 121) are small pages written by other people that show information about a game beside its picture and can change it. The format is defined outside OmniRetro, by the Game Companion project (https://game-companion.github.io/). The trials of item 114 showed that it works on the phone of the PO.

**Decision:**
- The library side finds the `.companion` file beside the game (its name first, then the CRC its `companion.json` names) and gives its document to the game screen. The game process reads it whole in memory, within the limits of the format, and unpacks nothing.
- The page runs in a web view that receives the files of the companion, `game.js` and one message port. Every other request is refused. The file headers and the line that removes WebRTC are those of `docs/emulators.md` in the Game Companion repository.
- The page is not trusted: `companionCallOf` checks each message against the memory of the console and the changes of `companion.json` before anything reaches the core. The change is written between two frames, whole or not at all, by two functions of our LibretroDroid fork.
- The first change waits until the state of the game is kept. The player can go back to it from the pause menu, after a confirmation, because everything played since is lost. The way back stays after a restart or a loaded state: a change may already be in the save or in that state.
- Folded or not, and cheats allowed or not, are kept per game on this device, in the settings file.
- On a small screen the touch controls may cover the companion: the game keeps its size, and the player folds the companion or plugs a gamepad in.
- A web view that is missing, or whose page crashes, costs the companion only: the game goes on.
- `assets/companion/game.js` is a copy of `api/game.js` of the Game Companion repository (commit 3da065b). It changes there first.
- A game restarted after a crash comes back without its companion, which may have caused it.

```mermaid
sequenceDiagram
    participant L as Library
    participant G as Game screen
    participant P as Page (web view)
    participant C as Core
    L->>G: game and document of the companion
    G->>G: reads the file, checks companion.json
    G->>P: files, then a port
    P->>G: watch these addresses
    loop when the memory changed
        G->>C: copy of the memory, between two frames
        G->>P: bytes
    end
    P->>G: change this value
    G->>G: declared? running? cheat allowed?
    G->>C: keeps the state (first change only)
    G->>C: writes, between two frames
    G->>P: done, or the reason of the refusal
```

**Reason:** A page is what most people can write, and the web view already isolates it in its own process. The checks, the player's permission included, live in pure code, tested without a device.

**Rejected alternatives:**
- Companions written in the app: each game would need a release of OmniRetro.
- A script engine and drawing calls of our own: a second format to learn, and an isolation to build ourselves.
- Letting the page check its own writes: it is the part that cannot be trusted.
- Keeping the choices in the game options, which the config folder shares: a permission to cheat should not travel with a shared file.
- Moving or resizing the companion by hand: later, when the need is clearer.
