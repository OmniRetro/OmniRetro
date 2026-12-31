---
date: 2026-12-31
status: accepted
---
# A theme is a staging of the app and a dressing written in a file
**Context:** The player picks the look of the library (issue #7). The Product Owner refused themes that only change colours: a theme is a complete presentation. Three are planned, then themes a player installs (#8).
**Decision:** A theme has two parts. The staging, code of the app, is how a console then a game is chosen (`Staging`, `home/bedroom/` for the first one). The dressing is a file, `assets/themes/<id>/theme.json`: colours, fonts, pictures, materials, texts and settings, read by one parser that refuses an unknown format, staging or a missing text. The built-in themes use that same file. Classic is the look without a theme: it stays the default, and Light, Dark and Automatic only concern it (this amends ADR 022, which gave the menus one palette). The settings and the pause menu take the palette and the title font, and keep their layout.
**Reason:** The three worlds place things too differently for one configurable layout, while a creator can dress a staging again without any code running from a file. Using the format for our own themes proves it before it is opened to others.
**Rejected alternatives:** Colour themes: refused by the Product Owner. A layout language in the file, as in EmulationStation: a second interface toolkit to write, and slow screens nobody could check. Themes in Kotlin only: nothing to install later.

What the choice of a theme goes through:

```mermaid
flowchart LR
    File[theme.json, fonts, pictures] --> Parser[Theme file reader]
    Parser --> Theme[Theme]
    Choice[Options the player chose, kept per theme] --> Appearance
    Theme --> Appearance[Appearance]
    Appearance --> Look[Palette and title font: settings, pause menu, dialogs]
    Appearance --> Staging{Staging}
    Staging -->|none| Classic[Classic: grid of consoles, list of games]
    Staging -->|bedroom| Bedroom[The bedroom: shelf, games, playing device]
```
