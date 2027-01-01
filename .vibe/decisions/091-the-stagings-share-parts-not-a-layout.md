---
date: 2027-01-01
status: accepted
---
# The stagings share parts, not a layout
**Context:** Magazine (#10) and Selection (#9) join The bedroom. All three choose a console then a game, and show the chosen game being played.
**Decision:** `home/staging/` holds what the stagings have in common: the scale of a stage, the edges of the screen, the picture or the video of a game, its title and its facts, the letter button, the focus of the chosen item. Each staging places these parts itself, in its own package, and reads its own dressing. Where a staging prints each console in its own colours (Magazine, Selection), they are in the file of the theme, one entry per system, and a test requires them all.
**Reason:** The behaviour (what a press, a direction or a missing picture does) must be the same everywhere, while nothing in the three layouts is alike.
**Rejected alternatives:** One layout with options, for the reason of ADR 088. A copy of the parts in each staging: a correction of the video or of the focus would have to be made three times. The colours of the consoles shared by the themes: printed paper wants light grounds, white names want dark ones.

What each staging takes:

```mermaid
flowchart TD
    Library[LibraryScreen] --> Bedroom[home/bedroom]
    Library --> Magazine[home/magazine]
    Library --> Selection[home/selection]
    Bedroom --> Parts[home/staging: scale, picture and video, facts, focus, letters]
    Magazine --> Parts
    Selection --> Parts
    Parts --> Home[home: GameUi, settings access, cover of a game]
    Parts --> Ui[ui: covers, focus ring, buttons]
```
