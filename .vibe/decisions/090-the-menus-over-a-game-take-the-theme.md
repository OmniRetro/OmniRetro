---
date: 2026-12-31
status: accepted
---
# The menus over a game take the look of the theme, and the bedroom shows the focus its own way
**Context:** The first theme (issue #7, ADR 088) changes two rules of ADR 022: the game process always uses the dark palette, and one shared ring shows the focus everywhere. It also changes when ScreenScraper is asked: ADR 052 and 057 only ask for a game that has no libretro cover.
**Decision:** The pause menu and the touch controls editor take the palette and the title font of the theme; they stay dark with Classic, whatever its brightness. On the shelves of the bedroom, the focused console is lit by a lamp and the focused game gets a white frame; the buttons, the settings and the dialogs keep the shared ring. A game that has a libretro cover is still looked up when the theme shows a video or a screenshot of it. The rest of ADR 022, 052 and 057 stands.
**Reason:** The Product Owner asked for a complete presentation: a violet pause menu over a wooden room would break it. A ring around a photo without edges, or around covers side by side, is less clear than the light or the frame, and both stay visible without animation. A video cannot come from libretro.
**Rejected alternatives:** The dark Classic look over every game: two looks in one session. The shared ring on the shelves: it is drawn outside the element, over the neighbouring covers.
