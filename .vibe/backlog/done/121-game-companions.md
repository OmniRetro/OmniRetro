---
status: done
---
# Game Companions

## Description
A game can come with a companion: a file made by someone else that shows information about the game beside its picture (map, gauges, items) and can act on it. OmniRetro opens the companion found beside the game, following the Game Companion format (https://game-companion.github.io/). It replaces the trials of item 114. Plan approved by the PO on 2026-12-28.

## Acceptance Criteria
- [x] A `.companion` file beside a Mega Drive or Super Nintendo game, with the name of the game or naming its CRC, shows when the game starts: under the picture in portrait, beside it in landscape. When it cannot be opened, a message says so and the game starts without it.
- [x] A button folds the companion, the pause menu shows or hides it too, and OmniRetro remembers the choice for this game.
- [x] A cheat of a companion is refused until the player allows cheats for this game in the pause menu; after a change, the pause menu brings the game back to where it was before the first one.
- [x] A companion reaches only its own files and the memory it declares: no network, no write its `companion.json` does not name, and a companion that crashes does not stop the game.

## Notes
- Moving or resizing the companion by hand comes later. No release without the approval of the PO.
- The site and the release of the companions are item 122.
- On a small screen the touch controls may cover the companion (PO, 2026-12-28: the player can use a gamepad or no companion).
- Knowledge of the trials: item 114 and the branch `trial/panels`, never merged.
