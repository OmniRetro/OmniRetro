---
status: todo
depends_on: [108]
---
# Dreamcast With Vulkan

## Description
Offer Vulkan for the Dreamcast, as for the GameCube, in case some games are badly drawn or slow with OpenGL ES.

## Acceptance Criteria
- [ ] **Graphics** in the Dreamcast settings offers OpenGL ES (default) and Vulkan, from the next start of a game.
- [ ] A device that cannot use it runs the game with OpenGL ES and says so.

## Notes
- Tried in item 108 on the emulator: the game does not start, "The core cannot render with Vulkan". Read in the Flycast source: `VkCreateDevice` (`core/rend/vulkan/vk_context_lr.cpp`) ignores the device extensions the frontend asks for, which our LibretroDroid fork needs to share the frames with OpenGL ES (ADR 059).
- A way not tried: give the core a `vkGetInstanceProcAddr` whose `vkCreateDevice` adds our extensions.
