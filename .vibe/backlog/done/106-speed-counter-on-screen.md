---
status: done
depends_on: [104]
---
# Speed Counter On Screen

## Description
An option, off by default, shows over the game how fast it runs: the graphics API of the core (OpenGL ES or Vulkan), the images per second and the time between two images. The Product Owner liked the counter of the Vulkan trial (2026-12-27: "Un option d'affichage du moteur graphique et des fps est pas mal. On peut le garder quelque part").

## Acceptance Criteria
- [x] User can turn the counter on and off, and it is off by default.
- [x] While a game runs, the counter shows images per second and milliseconds between two images, updated every few seconds, for every console; the graphics API is shown for the consoles that offer a choice.
- [x] The counter covers neither the pause menu nor a touch control, stays clear of the camera notch, and is readable at font scale 1.3.

## Notes
- 2026-12-27, Product Owner: "ajoute des options pour afficher des mesures", to see the slowdowns met in use; the saved report is item 110, which shares the measuring.
- The time of the call to the core is not the cost of the emulation for a core that works on its own thread (ARMSX2: 1.4 ms shown, item 107): do not present it as such.
- The trial counter: `retro_run` timed in `LibretroDroid::step`, read every 2 seconds, never committed.
