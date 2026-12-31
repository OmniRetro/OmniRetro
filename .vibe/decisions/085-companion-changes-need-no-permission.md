---
date: 2026-12-31
status: accepted
---
# The changes of a companion need no permission

**Context:** ADR 067 refused a change marked `cheat` until the player allowed cheats for the game in the pause menu. The Product Owner had asked for companions that cheat, never for that permission.

**Decision:** Every change a companion declares is written at once while the game runs. The permission, its pause entry, its message and its setting are gone. The field `cheat` of `companion.json` is ignored, so the companions already made work unchanged. This replaces what ADR 067 says about allowing cheats; the rest of it stands: only declared places are written, and the state kept before the first change stays in the pause menu.

```mermaid
flowchart LR
    P[Page asks for a change] --> D{declared?}
    D -->|no| R[refused]
    D -->|yes| G{game running?}
    G -->|no| R
    G -->|yes| K{state before the first change kept?}
    K -->|no| R
    K -->|yes| W[written between two frames]
```

**Reason:** The player put the companion beside the game and touches its button: asking again adds a step and no safety. A dishonest companion had only to leave the mark out.

**Rejected alternatives:** Cheats allowed by default with a switch to stop them: a companion that is not wanted is removed from beside the game. Folding only hides it and stops what it follows: its page can still change the game.
