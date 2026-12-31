---
date: 2026-12-31
status: accepted
---
# A game has its own page, and its settings can change without the game
**Context:** The game menu had grown to thirteen entries, and the settings of one game could only be changed from the pause menu, with the game running (issue #26).
**Decision:** The library has a page for each game, opened from the game menu, which keeps five frequent entries. The page changes the same stored settings as the pause menu, through the same rows (`settings/GameOptionRows.kt`); they apply when the game starts next. The core options are listed only once the core has run, since the core itself declares them.
**Reason:** One place per game leaves room for what a game gains later (the updates of its companion, #27), and one store with one set of rows keeps the page and the pause menu from differing.
**Rejected alternatives:** Opening the page by a tap on a game: a tap starts it, and most visits are to play. A page with settings of its own copied at start: two values to keep the same. Leaving the settings out of the page: the player would still have to start a game to change them.

What the page and the pause menu share:

```mermaid
flowchart LR
    Menu[Game menu, five entries] --> Page[Game page]
    Page --> Rows[Option rows, shared]
    Pause[Pause menu, game running] --> Rows
    Page --> Settings[GameSettings]
    Settings --> Store[(Settings of the game: options, picture, tilt, adapter)]
    Settings --> Profiles[(Touch profiles)]
    Pause --> Store
    Pause --> Profiles
    Store --> Start[Next start of the game]
    Profiles --> Start
```
