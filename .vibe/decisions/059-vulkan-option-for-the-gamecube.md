---
date: 2026-12-27
status: accepted
---
# Vulkan as an option for the GameCube
**Context:** The Product Owner wants to choose Vulkan for GameCube games, although OpenGL ES is smooth on their Pixel 9a. LibretroDroid only knew OpenGL ES.
**Decision:** The GameCube settings have a "Graphics" choice, OpenGL ES by default, stored on the device and read when a game starts. With Vulkan, our fork of LibretroDroid gives Dolphin the libretro Vulkan interface and copies each of its frames to a hardware buffer that is also an OpenGL ES texture. The rest of the picture path (filters, HD mode, position, screenshots) is unchanged.

```mermaid
flowchart LR
    D[Dolphin] -- Vulkan image --> C[VulkanContext: copy]
    C -- hardware buffer --> R[VulkanRenderer: OpenGL ES texture]
    R --> V[Video: filters, position, screen]
```

- The core has no option for this: it asks the app which one it prefers. The choice is offered for Dolphin alone, and the other cores are refused Vulkan, so they render as before.
- Three buffers are in flight. The GPU waits for the end of a copy through a shared fence; a device without that extension makes the emulation thread wait.
- Vulkan 1.1 and shared images are needed (Android 8 or later). When one is missing, the core falls back to OpenGL ES by itself and the app says so.
- A failure after that (the device of the core, a frame) cannot fall back in the same session, as the core has already chosen: the game stops, the choice goes back to OpenGL ES and a message asks to start the game again.
- The core only creates its images for a real surface: it gets one that nothing is drawn to.

- The option values now reach a core before it declares its options: Dolphin sizes its picture from them at that moment, so its internal resolution was ignored until then. Changed during a game, it takes its full effect at the next start.

**Reason:** One display path for both, so nothing the player sees around the game depends on the choice.
**Measured:** Pixel 9a, a game of the Product Owner, 2026-12-27: 50 frames per second and 12 ms per frame with both. At three times the internal resolution both still hold 48 to 50, at 11 to 15 ms. Vulkan brings no clear speed there; other devices were not tried. No picture fault was reported. The wait of the thread was only used on the emulator, so its cost on a phone is unknown.
**Rejected alternatives:** A full Vulkan display (every filter and the picture layout written twice); Vulkan by default (no gain seen, and less tried).
