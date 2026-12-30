---
date: 2026-12-30
status: accepted
---
# Touch buttons look like the original ones
**Context:** Every console drew its touch buttons with the same round shapes and two fills. The default layouts already follow the original controllers (ADR 081); the look did not (item #20).
**Decision:**
- One table, `ButtonLook.kt`, gives for each touch pad the paint of each kind of button and the forms that differ: a cross in four arms, on a disc or in four round buttons, square buttons, a triangular Start. A paint is a fill, a pressed fill and the color of the label; a test holds each label at 4.5:1 or more on both fills. The models followed are listed in `.vibe/modules/touch.md`.
- Where the colors changed with the region, the Super Nintendo takes those of Europe and Japan; the arcade takes the four Neo Geo colors, and light grey for 5 and 6 (Product Owner).
- The X and Y of the GameCube are two controls of their own, `KidneyX` and `KidneyY`, whose shape is also the area touched. Stored layouts name them "X" and "Y" like the round ones they replace, so a layout made before still reads and nothing moves in it.
- The other shapes are only drawn, inside the area the control already had: a square button, the arms of a cross and the triangle keep their former touch area. The four round C buttons press their direction wherever they are drawn; between two of them nothing is pressed, as before.
- A layout the player changed takes the new look too (Product Owner). The menu button, the actions and the combinations stay violet, darker when pressed: white on the former lighter violet was 4.0:1. One exception, unchanged from ADR 080: a combination that shows PlayStation symbols keeps their dark fill, where their colors are readable.
- No manufacturer logo is drawn.

**Reason:** A table can be compared with a photo of the controller, as for the layouts. A shape drawn inside its touch area never leaves a finger without an answer.
**Rejected alternatives:** Pictures of the buttons (one set per console to draw, blurred when a button is resized, no color to change later); one generic kidney control for any button (only the GameCube has them); a triangular touch area for Start (smaller than the 48 dp a finger needs).
