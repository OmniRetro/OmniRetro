---
date: 2026-12-31
status: accepted
---
# What comes from elsewhere is bounded where it enters

**Context:** The app reads files the player downloads (games, companions, states of another device), answers of other apps (document providers, pickers) and answers of servers. The security audit of issue #17 looked at each of these entries.

**Decision:** Each entry has one check, at the place where the data comes in. Past it, the rest of the code trusts what it gets.

```mermaid
flowchart LR
    P[Document provider] -->|"names: isSafeName"| F[Folders and trees]
    F -->|"depth: MAX_FOLDER_DEPTH"| S[Library and BIOS scans]
    Z[Zipped game] -->|"unpacked size: BoundedZip"| S
    Z --> L[Launch]
    T[Save state] -->|"size: withinMemory, inflated"| G[Game]
    T -->|"picture: decodeSavedPicture"| U[Pause menu, Save states]
    C[Companion] -->|"WebRTC removed before the page, watches and calls counted"| G
    N[Servers] -->|"readCapped, jsonObjectOf"| A[Covers, updates]
    N -->|"APK: isUpdateOf"| I[Android installer]
```

- A refused file is an ordinary damaged file for the player: not listed, or the message of an unreadable one. A refused zip is kept in the index without a system, so that it is not read again at each scan.
- The sizes are those of real things (the largest cartridge, a DVD of two layers, five discs of 99 tracks), not round numbers of comfort.
- WebRTC is taken away from a companion by the web view itself (`addDocumentStartJavaScript` of androidx.webkit), before any script of any frame. This replaces the line that ADR 067 took from the Game Companion repository, added to each script, which a page could undo. A web view that cannot do it shows no companion; the game goes on.
- A downloaded update is given to the installer only when its package, its signature and its version are those expected. Android refuses another signature for the same package, but would install another package as a new app.
- A game that Android closes by itself is saved like one the player quits. The end of the game process waits for that save.

**What stays open:** a companion can change the values it declares without the player asking for it: nothing can tell whether a value of a game matters. The way back in the pause menu covers it until the game is left (ADR 085).

**Rejected alternatives:** Keeping companions on an old web view with the former line: the protection would only be apparent. Checking each use instead of each entry: one forgotten use is enough. A limit on the free space left during a copy: the copy is already deleted when it fails, and the previous one now goes first.
