---
date: 2027-01-02
status: accepted
---
# The grid theme, made to be fast, is the default look
**Context:** The library scrolls slowly on the Anbernic RG353P with the three richer themes (issue #29). The Product Owner asked for a simple, good-looking and fast theme, and for it to be the default.
**Decision:** The staging `Grid` (`home/grid/`) shows the consoles in a row above the covers of the chosen one, on one screen. It is the theme of a player who never chose one (`DEFAULT_THEME_ID`), and stands in for a theme that is gone. Classic is stored under an id of its own, `classic`; this amends ADR 088, where no stored theme meant Classic. To stay fast, the grid draws still pictures only, fetches no screenshot nor video from ScreenScraper, scrolls to the chosen item without an animation, writes the title of a game only when it has no cover, and marks the focus with a plain frame instead of the shared focus ring, which gives each item a layer. While a direction is held along the consoles, the games stay those of the last one shown until it is released.
**Reason:** On the emulator, finger flings through 240 games took 6 ms of app work per frame at the 90th percentile, against 41 ms with Selection (2027-01-01, `dumpsys gfxinfo framestats`, 640x480). Not measured on the RG353P.
**Rejected alternatives:** Classic as the fast choice: a list without the covers in sight. A lighter mode of each theme: four looks to keep fast instead of one. Keeping Classic for the players who already use the app: nothing stored tells those who chose it from those who never chose.

Which look a player gets:

```mermaid
flowchart LR
    Stored{Stored theme} -->|none, or a theme that is gone| Grid
    Stored -->|classic| Classic[Classic: lists, light or dark]
    Stored -->|another theme| Theme[That theme]
```
