---
date: 2026-12-30
status: accepted
---
# PlayStation symbols are drawn, not written
**Context:** The cross, circle, square and triangle of the PlayStation, PlayStation 2 and PSP touch controls were text characters (item #13).
**Decision:** What a button shows is either a text or a symbol, two cases the compiler makes every screen handle. Symbols are strokes sized from the button, colored as on the controller, on a near-black fill in game and with one set of colors per theme in the menus. Sentences and screen readers use a translated name.
**Reason:** A character depends on the font of the device, has no color of its own and is read out badly. The colors do not reach a 3:1 contrast on the violet fill of the other consoles.
**Rejected alternatives:** Characters in color (still tied to the font); white symbols (the Product Owner chose the colors); keeping the violet fill with an outline around each symbol; one image file per symbol, when four strokes are enough at every size.
