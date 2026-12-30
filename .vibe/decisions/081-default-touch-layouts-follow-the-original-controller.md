---
date: 2026-12-30
status: accepted
---
# Default touch layouts follow the original controller
**Context:** The default place of each touch control was computed from which buttons a pad has, so every console looked alike, and no default layout had a button for the pause menu (item #19).
**Decision:**
- One table, `PadArrangement.kt`, gives for each touch pad where each control sits, from the edge of its half of the screen. `splitScreen` reads it and only scales.
- Every default layout has the menu button (☰), 48 dp at every scale, near Start and Select; in landscape it is at the bottom left, alone in the corner when Select is not there (Product Owner, on the pictures). It is an added `Action`, not a default control of the console.
- The Mega Drive and the Sega CD follow the 6-button pad. Its Mode button is left out: games use it at power-on only.
- In landscape Start and Select are on the sides. Two shoulder rows go side by side when the screen is too low to stack them, and the scale may go under 0.75, never under 0.5, when even one row would touch the buttons under it.
- On the Mega Drive in landscape, Start is at the bottom right and not above X Y Z as on the pad.
- A layout the player changed stays as it was. The three new Mega Drive buttons are hidden in it, and the editor can show them.

**Reason:** A table can be compared with a photo of the controller, console by console. A saved layout must hold every default control of the console, or the whole set of profiles is refused: as an added action, the menu button can be missing from the older ones. Start above X Y Z left no room for a companion above the buttons and made the game picture nearly half as wide (the Product Owner compared both on real pictures).
**Rejected alternatives:** Adding rules to the computed placement (each console needed its own exception); the menu button as a default control (refuses every saved layout); the 3-button Mega Drive pad (Product Owner); adding the menu button to the layouts already changed (Product Owner: nothing changes there); shrinking the game picture to keep it clear of the buttons.
**Consequence:** The menu button counts among the 8 buttons a player can add to a layout.
