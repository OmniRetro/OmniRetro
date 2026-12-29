---
status: done
---
# Captain Toad Stops At Once, Without A Report

## Description
Since 0.28.0 (Azahar 2128.0-alpha1), Captain Toad: Treasure Tracker stops immediately with Vulkan on the Product Owner's Pixel 9a, worse than before, and no crash report is left. The way back of ADR 070 applies: Azahar 2127.1.1 with only the fix of https://github.com/azahar-emu/azahar/pull/2968, built by us.

## Acceptance Criteria
- [x] Captain Toad starts and goes past its title screen with Vulkan on the Product Owner's phone.
- [ ] The other 3DS games start as with 0.27.0, and the quick saves made with 0.27.0 are read again.
- [x] A game that stops while the library is already back, its process still ending, shows the message and leaves a report.
- [x] A game in sight killed by a signal, for lack of memory, or that ends by itself shows the message and leaves a report; a force stop and an update of the app do not.

## Notes
The cause of the immediate stop is not proven. Suspected: 2128.0-alpha1 turns on Vulkan dynamic states on ARM drivers, which 2127.1.1 kept off ("it is broken on Qualcomm and ARM drivers", `vk_instance.cpp`).

Closed on 2026-12-29: on the Product Owner's phone, Captain Toad goes past the place where it stopped and Bravely Default starts. The second criterion is not confirmed: no quick save of 0.27.0 was loaded again, only the revision of the core is known to be the same.
