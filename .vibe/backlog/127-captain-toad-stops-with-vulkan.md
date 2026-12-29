---
status: in_progress
---
# Captain Toad Stops With Vulkan

## Description
Captain Toad: Treasure Tracker (Nintendo 3DS) stops every time at the same place, on the level of the title screen (Product Owner's Pixel 9a, v0.27.0, 2026-12-29). It is a known defect of Azahar 2127.1.1: https://github.com/azahar-emu/azahar/issues/2951, fixed by https://github.com/azahar-emu/azahar/pull/2968, which is in 2128.0-alpha1 and in no stable version.

## Acceptance Criteria
- [ ] The core shipped holds the fix
- [ ] The player is told that quick saves made with the previous core are not read by the new one; in-game saves are

## Notes
The core refuses a save state written by another revision (`Core::System::LoadStateBuffer`). Branch `trial/3ds-2128` holds the 2128.0-alpha1 core.
