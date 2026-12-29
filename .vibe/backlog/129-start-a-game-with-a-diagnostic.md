---
status: todo
---
# Start A Game With A Diagnostic

## Description
Record performance starts only from the pause menu, so the start of a game is always missed, and a game that stops at once cannot be recorded (Product Owner, 2026-12-29: "sinon on rate toujours le début", "Histoire de mieux debugger"). The player starts a game with a diagnostic, which records from the very start and leaves a report even when the game stops at once.

## Acceptance Criteria
- [ ] The menu of a game in the library offers to start it with a diagnostic.
- [ ] The report covers the loading and the first image, not only what follows.
- [ ] A game that stops within its first seconds leaves what was recorded until then, engine messages included.

## Notes
Plan approved by the Product Owner on 2026-12-29: an entry in the menu of the game (long press), recording from the loading on (steps of the start, speed, engine messages), all written as it goes, the result in Settings > Reports, Record performance staying in the pause menu. Name: "Diagnostic" ("Lancer avec diagnostic"), as "performance" does not cover the engine messages nor the stop. The seconds measured are written every 10 seconds today (ADR 069): too rare for the start.
