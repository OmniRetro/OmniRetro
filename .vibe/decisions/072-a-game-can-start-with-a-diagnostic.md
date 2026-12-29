---
date: 2026-12-29
status: accepted
---
# A Game Can Start With A Diagnostic

**Context:** Record performance starts from the pause menu, so the start of a game is always missed, and a game that stops at once cannot be recorded (item 129). A game that stopped at once also left no crash report on the Product Owner's phone (item 128). This completes ADR 069 and changes three of its choices: the single look for a stopped game, the reasons that count as an unexpected stop and, with a diagnostic only, the write every 10 seconds.

**Decision:** "Start with diagnostic", last entry of the menu of a game in the library, starts it with the performance recording on from the loading. It is not offered for a game played in an external emulator, which OmniRetro cannot measure. With a diagnostic:
- a `logcat` child process of the game process writes the log of the app to `game-engine.log` (1 MB, plus one older file) as it comes. The log of the device is shared and short: read afterwards, it may have lost the start. The child ends with the game;
- the seconds measured are written every second during the first minute, then every 10 seconds;
- the report has a section "Start of the game" with the first steps of the journal, and keeps the first 150 and last 250 messages, those of the engine at every level and the warnings and errors of the rest;
- the recording is opened before the core, so that a game that fails to load leaves its performance report too.

The library looks for a stopped game every 500 ms while it is in sight and the game process is still ending, instead of once. Three more reasons of Android count as an unexpected stop when the marker of the game is still there: ended by itself, killed by a signal, out of memory. A force stop and an update of the app still do not.

```mermaid
sequenceDiagram
    participant L as Library
    participant G as Game process (:game)
    participant C as logcat (child of the game)
    participant F as Files in the app
    L->>G: Start with diagnostic
    G->>C: starts
    C->>F: engine log, as it comes
    G->>F: steps of the start, speed every second
    alt the player stops recording or quits
        G->>F: performance report
    else the game stops unexpectedly
        L->>L: looks every 500 ms until the process has ended
        L->>F: crash report, engine log included
    end
```

The diagram shows who writes what while a game runs with a diagnostic, and which report comes out of it.

**Reason:** What explains a stop at the start is in the first seconds, which only a recording begun before the core holds.

**Limits:** Which of the two gaps (the single look, the three reasons) hid the Product Owner's stop is not known. Writing every second changes the measure a little: accepted for a minute, in a diagnostic only.

A game being quit clears its marker as soon as its screen closes: Android may kill the process before the end for lack of memory, which is not a stop of the game.

**Rejected alternatives:** A switch in the settings to record every game: the cost would be paid at every launch and the switch forgotten. Reading the log of the device at the end only: the start may be gone.
