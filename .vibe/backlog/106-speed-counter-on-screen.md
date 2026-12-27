---
status: todo
depends_on: [104]
---
# Speed Counter On Screen

## Description
An option, off by default, shows over the game how fast it runs: the graphics API of the core (OpenGL ES or Vulkan), the images per second and the time each one takes. The Product Owner liked the counter of the Vulkan trial (2026-12-27: "Un option d'affichage du moteur graphique et des fps est pas mal. On peut le garder quelque part").

## Acceptance Criteria
- [ ] User can turn the counter on and off, and it is off by default.
- [ ] While a game runs, the counter shows images per second and milliseconds per image, updated every few seconds, for every console; the graphics API is shown for the consoles that offer a choice.
- [ ] The counter covers neither the pause menu nor a touch control, stays clear of the camera notch, and is readable at font scale 1.3.

## Notes
- The trial counter: `retro_run` timed in `LibretroDroid::step`, read every 2 seconds, never committed.
