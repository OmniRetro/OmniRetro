---
date: 2026-12-30
status: accepted
---
# Touch layouts are edited outside a game in their own activity
**Context:** A touch layout could only be edited from the pause menu of a running game, in the orientation the game was in (issue #21).
**Decision:**
- `TouchEditorActivity`, opened from a profile's row in a console's settings, shows the same `TouchEditScreen` as the pause menu, over grey rectangles that stand for the game picture (and for the touch screen of a Nintendo DS or 3DS).
- It asks Android for the orientation of the profile. When the window still has the other shape after one second (split screen), it says so instead of showing the editor.
- One rule places the picture and the pad: `GameShape` (pad id, picture size, room kept clear). The game builds it from the game it runs, the settings from the pad id and the console's display settings.
- `MainActivity` handles a turn of the phone itself, like `GameActivity`, instead of being created again.

**Reason:** Turning the screen from the settings themselves would have turned them under the player's eyes. With a copied placement rule, what is set in the settings could have differed from what the game shows. Created again after a turn, the settings went back to the top of the page, and a player can turn the phone while editing.
**Rejected alternatives:** Editing inside the settings screen; drawing a landscape layout reduced on an upright screen (Product Owner: the screen turns); saving the place in the settings across a new creation (each screen would have to do it, and the console page loads its options late, so its scroll position was lost).
**Consequence:** A single game's own display settings are not known there: its picture can differ a little from the grey rectangle.

The two ways into the editor and what they share:

```mermaid
flowchart LR
    pause["Pause menu<br/>(GameActivity)"] --> gameShape["GameShape of the running game"]
    settings["Console settings<br/>(MainActivity)"] --> activity["TouchEditorActivity"]
    activity --> padShape["GameShape of the pad id"]
    gameShape --> split["splitScreen, pictureLayout"]
    padShape --> split
    split --> editor["TouchEditScreen"]
    editor -->|Done| profiles["TouchProfiles.saveEdit"]
```
