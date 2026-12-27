---
date: 2026-12-27
status: accepted
---
# Copying PlayStation 2 saves between the shared card and the cards per game
**Context:** ADR 062 lets the player choose one card per game or one for all, but a change left the saves behind on the other cards. The Product Owner wants to go from one to the other without losing any.
**Decision:** The app reads and writes the file system of a card itself (`Ps2CardImage`). Changing the choice offers the copy, and a row of the PlayStation 2 settings starts it at any time, always towards the choice in force. A save of the shared card goes to the card of the game whose disc serial starts its name (`BESLES-54355…` for `SLES-54355`); the saves of the cards per game all go to the shared one, taken from the card of their own game when several have them, else the newest. The source cards are never written. The card written is first kept among the previous saves of the game. A save both sides have with other contents is asked about, with both dates; an answer only holds for the dates shown, so a card another device changes meanwhile is asked about again. A card to create starts as a copy of a source card with its saves removed, which needs no formatting code.

```mermaid
flowchart TD
    A[Bring to the save folder what the app has not copied yet] --> P[Read the cards, list the saves to copy]
    P --> Q{Same save, other contents, not answered yet?}
    Q -->|yes| K[Ask: keep or replace, then start again]
    Q -->|no| W
    K --> A
    W[Back up the target card, add the saves, write the file]
    W --> R[Say what was copied and what was left, and why]
```

The shared card also changes the resume question: an autosave is compared with the saves of the serial of its game only, and with the whole card when it has none. This replaces the limit of ADR 062 that made a resumed game ask as soon as another game changed the card.
**Reason:** The format is public ("PlayStation 2 Memory Card File System", Ross Ridge), and copying inside the app needs no other tool on the phone. Working on the save folder and not on the copies of the app keeps the rules of ADR 046: the next start brings the new card to the app.
**Limits:** A game that saves under the serial of another version is not recognised: its saves stay on the shared card and are named, and its autosave is compared with the whole card. The error correction codes detect a damaged cluster, not every possible change; nothing is corrected, and a card with two files on the same clusters is refused. A card whose last write was interrupted is refused: the next game repairs it. Copying is refused while a game is open.
**Rejected alternatives:** copying the whole shared card for each game (every card would hold the saves of all the games, and nothing for the way back); splitting and merging at each start (a mistake there would touch every game each time); using the code of an existing tool (myMCpp is GPL, the others are not in Kotlin).
