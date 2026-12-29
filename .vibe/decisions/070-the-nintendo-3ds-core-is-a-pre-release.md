---
date: 2026-12-29
status: superseded by 071
---
# The Nintendo 3DS Core Is A Pre-release

**Context:** Captain Toad: Treasure Tracker stopped every time at the same place with Azahar 2127.1.1 and Vulkan on the Product Owner's Pixel 9a (item 127). It is a known defect (https://github.com/azahar-emu/azahar/issues/2951), fixed by https://github.com/azahar-emu/azahar/pull/2968, which only 2128.0-alpha1 holds.

**Decision:** The official Azahar 2128.0-alpha1 libretro core replaces 2127.1.1 (ADR 068, whose other choices stand). It is to be replaced by the first stable version that holds the fix.

**Reason:** The file is the one the project publishes, and a game that cannot be played is worse than the risk of a pre-release.

**Consequence:** The core refuses a save state written by another version of itself: quick saves, slots and the automatic resume of 3DS games made before are not read any more. In-game saves are files of the console and are kept. The same will happen at each change of this core, so the CHANGELOG must say it each time.

**Limits:** Checked with a free program on an emulator, in portrait and landscape with Vulkan. Captain Toad itself is to be confirmed on the Product Owner's phone.

**Rejected alternatives:** Waiting for a stable version: none is dated. Building 2127.1.1 with only this fix: one more core to build and maintain ourselves; it stays the way back if the pre-release misbehaves.
