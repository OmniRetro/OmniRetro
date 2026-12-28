---
date: 2026-12-28
status: accepted
---
# The On-Screen Measures Count The New Images

**Context:** Item 106 shows over the game how fast it runs, for every console. Several numbers could be called "images per second": the calls to the core, the refreshes of the screen, or the images the core gives (named pictures in the code).

**Decision:** The counter is the number of new images the core gives, counted in our LibretroDroid fork and read every 2 seconds with the time of the reading. The time shown is the average between two images. The measure restarts when the game resumes or the player comes back to the app, and there is none while the player rewinds. The line takes the first free place of the top row of the picture (left, centre, right), then of each row below, inside the usable area and clear of the touch controls and of the fast forward indicator. It is not drawn when there is no such place.

**Reason:** It is what the player sees, and it cannot be flattered by a core that works on its own thread: the call to ARMSX2 lasted 1.4 ms whatever the game cost (item 107).

**Consequence:** For a core that says when an image repeats, a game that draws 30 images per second shows 30 at full speed. A core that gives every image again shows 60 for the same game.

**Rejected alternatives:** Counting the calls to the core (says nothing of a core working on its own thread). Showing the time of the call (same reason). A fixed corner (covers a button in a layout the player made).
