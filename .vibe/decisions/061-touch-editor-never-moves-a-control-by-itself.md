---
date: 2026-12-27
status: accepted
---
# The touch editor never moves a control by itself
**Context:** The editor pushed the controls under its toolbar just below it, then stored those places as soon as the player changed anything else (item 111). On a tall phone L1 and L2 ended at the same place. This replaces the part of ADR 016 that keeps controls out of the panel.
**Decision:** Only the control the player acts on moves, anywhere in the area. The toolbar gives access to what it covers: it folds into a bar (Collapse), folds after a button is added or shown again, and is not drawn during a drag. The folded bar goes to the bottom while the selected control is at the top, so a control dropped there can be taken again.
**Reason:** What the editor shows is what Done stores; a place the player did not choose cannot be saved by mistake.
**Rejected alternatives:** pushing the controls on screen only (two layouts to keep apart, and the player would edit places that are not the real ones); a toolbar that changes side by itself (always hides half of the screen); a toolbar moved by the finger (still large, and needs another way on a gamepad). Layouts already stored with pushed controls are not repaired: nothing tells them from a choice of the player.
