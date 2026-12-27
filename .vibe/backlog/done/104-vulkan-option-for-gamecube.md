---
status: done
depends_on: [105]
---
# Vulkan Option For GameCube

## Description
The player can choose how GameCube games are drawn: OpenGL ES, the default, or Vulkan. The Product Owner wants the option even though OpenGL ES is smooth on their Pixel 9a (2026-12-26: "Je veux quand même une option vulkan").

## Acceptance Criteria
- [x] The GameCube settings have a choice "OpenGL ES" or "Vulkan"; it applies at the next launch of a game, and the game runs with the chosen one.
- [x] With Vulkan, the picture filters, the picture position, the touch controls, pause, save states and coming back to the app work as with OpenGL ES.
- [x] On a device that cannot run it, the choice is not offered, or the game falls back to OpenGL ES and says so.
- [x] A trial APK is tried by the Product Owner before release, and a short comparison (speed shown on screen, picture faults) is recorded in an ADR.

## Notes
- LibretroDroid handles OpenGL ES only (no `vk*` symbol in 0.14.0, checked on 2026-12-09; nothing about Vulkan in our fork, checked on 2026-12-25). It means providing `retro_hw_render_interface_vulkan` to the core; for display, a bridge to the existing GL pipeline through `AHardwareBuffer` is preferred over a full Vulkan swapchain, so shaders, picture rectangle and DS layouts stay unchanged.
- The Product Owner accepts changing our fork of LibretroDroid for this (2026-12-09).
- The Dolphin core accepts Vulkan >= 1.0 (its info file, 2026-12-25).

## Progress
2026-12-26, local branch `feature/vulkan` (submodule branch `gamecube-vulkan`), nothing pushed. First trial APK given to the Product Owner, with a speed counter that only the trial has.
- Done and seen on the emulator with a homebrew: "Graphics" choice in the GameCube settings, right picture with Vulkan, a state saved with OpenGL ES resumed with Vulkan, quick save and load, rotation, leaving and coming back, filters, HD mode, clean exit, return to OpenGL ES with a message when the device cannot (the message itself was not seen). PSP and Nintendo 64 still run.
- Not proven: any real game; the GPU-side wait for each frame (the emulator lacks it, so it used the wait of the thread); a higher internal resolution.
2026-12-27, Product Owner, Pixel 9a, real game: 50 frames per second and 12 ms per frame with both choices. ADR 059, docs and full review done.

2026-12-27, done. Review corrections: a Vulkan failure at start or during a game ends it with a message and goes back to OpenGL ES (both simulated on the emulator); the error codes of the engine were lost and now reach the app. Found by the Product Owner's trials and fixed here: the internal resolution never reached the picture, a tiny picture with OpenGL ES, and states that took tens of seconds on Android 16.
Not proven: the message shown when a device has no Vulkan at all, a device other than the Pixel 9a.
