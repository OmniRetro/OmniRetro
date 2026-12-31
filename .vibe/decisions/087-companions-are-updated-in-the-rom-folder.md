---
date: 2026-12-31
status: accepted
---
# A companion is updated in place, in the ROM folder
**Context:** A companion says its version and an address where newer ones are found (issue #25). The player had to look there, download the file and put it beside the game (issue #27). ROM folders were only ever read.
**Decision:**
- The game process looks for a newer version once the game runs, and the page of the game looks too, at most once a day per game together. Only the player installs, from the menu of the game or its page.
- The address is free text. `repositoryAt` recognises the ones of GitHub repositories; any other is ignored without a message, and another kind is added there.
- The switch of the app updates stops this search too. The page keeps a row that searches at any time.
- The new file replaces the old one under its name, with the steps of a save (`writeSave`), and no copy is kept. The name is noted in the settings during the replacement, so that one that was cut is settled at the next look.
- The right to write is asked when the first companion of a folder is installed, by picking the same folder again: Android gives it in no other way. A folder of our own browser already has it.

```mermaid
sequenceDiagram
    participant G as Game process
    participant S as Settings
    participant H as GitHub
    participant L as Library
    participant F as ROM folder
    G->>S: last check of this game
    opt older than a day, automatic searches on
        G->>H: latest release
        G->>S: version found
    end
    G->>G: message if it is newer
    L->>S: menu entry if a newer version is known
    Note over L: the player presses Install
    opt no right to write yet
        L->>F: the player picks the folder again
    end
    L->>H: the .companion file
    L->>L: valid, announced version, this game?
    L->>F: replace, step by step
```
**Reason:** The file beside the game stays the only source: another device, or a folder synced by the player, gets the update too.
**Rejected alternatives:** Keeping the downloaded companion in the app and preferring it: two files for one game, and the one in the folder would lie. Asking to write in every ROM folder when it is added: a right most players never need. Searching from the library for all games: many requests, when GitHub allows 60 an hour without an account.
