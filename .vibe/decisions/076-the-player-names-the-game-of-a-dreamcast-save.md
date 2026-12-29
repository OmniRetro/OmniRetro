---
date: 2026-12-29
status: accepted
---
# The player names the game of each Dreamcast save copied to the cards per game
**Context:** ADR 064 lets the player choose one Dreamcast memory card per game or one for all, but a change left the saves behind. ADR 063 solved it for the PlayStation 2, whose saves carry the serial of their disc. A Dreamcast save only has a file name of 12 characters and a free description: nothing in it says which disc made it.
**Decision:** The copy of ADR 063 serves both consoles (`MemoryCardCopy`); what differs is one object per console (`MemoryCardConsole`), and the file system of the Dreamcast card is read and written by `VmuCardImage`. From the shared card to the cards per game, the app lists the saves and proposes a game for each: the only one whose card already has a save of that name, else the one whose title is found in the description. The player checks, corrects or picks "Do not copy", and nothing is written before that. From the cards per game to the shared one, each name goes once, in its newest version, the newest saves first because 200 blocks are soon full; what found no room and the older versions of a name are named in the report.

```mermaid
flowchart TD
    A[Bring to the save folder what the app has not copied yet] --> D{Which way?}
    D -->|shared to per game| O[List the saves, propose a game for each]
    O --> V[The player checks, corrects or leaves out]
    V --> C
    D -->|per game to shared| N[Take the newest version of each name]
    N --> C{Same name, other contents on the target card?}
    C -->|yes| K[Ask with both dates: keep or replace]
    C -->|no| W
    K --> W[Back up the target card, add the saves, write the file]
    W --> R[Say what was copied and what was left, and why]
```

**Reason:** A wrong guess would put a save on the card of another game, where the player would not look for it. A list to check costs one screen and is right for every game. The other rules (source cards never written, target card backed up, damaged card refused, nothing while a game is open) are those of ADR 063, so one code keeps them the same on both consoles.
**Limits:** Only the card of the first controller is copied (`A1`). A mini-game must sit at the start of a card, so a card that already has one there cannot take a second: it is left and named. The dates of a card have no time zone; the one of the device is used.
**Rejected alternatives:** a table of the save names of every game (none was found that covers the console, and a home-made one would always miss games); copying every save to every card (each card would fill with the saves of the others); copying without asking when a clue is found (a description can hold the title of another game).
