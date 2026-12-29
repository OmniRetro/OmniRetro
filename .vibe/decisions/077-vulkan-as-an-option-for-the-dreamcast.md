---
date: 2026-12-29
status: accepted
---
# Vulkan as an option for the Dreamcast
**Context:** ADR 064 left Vulkan out: the bundled Flycast ignored the device extensions our fork of LibretroDroid asks for, and without them a frame cannot reach the screen (ADR 059). Flycast has enabled them since its commit `a14c02e2b`, which our build did not hold.
**Decision:** The bundled Flycast becomes the libretro buildbot nightly of 2026-12-28 (commit `fca27f0`), used with both choices. The Dreamcast settings have the same **Graphics** choice as the GameCube: OpenGL ES by default, or Vulkan. What happens when Vulkan is missing or stops working is the behaviour of ADR 059, for both consoles. Its message had stopped showing on a device without Vulkan 1.1 since the 3DS (ADR 068): it shows again, only where the player picked Vulkan, not where it is the default.

```mermaid
flowchart LR
    S{Graphics setting} -->|OpenGL ES| G["Flycast draws with OpenGL ES"]
    S -->|Vulkan| Q{Can this device use it?}
    Q -->|no, the app says so| G
    Q -->|yes| V["Flycast draws with Vulkan"]
    V --> B["Shared buffers (ADR 059)"]
    G --> D["Filters, position, screen"]
    B --> D
```

**Reason:** A way out for a game OpenGL ES draws badly or slowly, for one more core in a table.
**Checked:** On the emulator, a free game is drawn correctly with both, and a quick save made with one loads with the other, as does one made with the earlier Flycast. The Product Owner tried the test build on their Pixel 9a and found nothing wrong; no speed was noted.
**Rejected alternatives:** Adding our extensions behind the back of the core, by giving it our own `vkCreateDevice` (not needed any more); building Flycast ourselves, as Azahar (nothing to change in it); Vulkan by default (no gain known).
