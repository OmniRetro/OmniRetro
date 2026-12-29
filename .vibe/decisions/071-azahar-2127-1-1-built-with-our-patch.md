---
date: 2026-12-29
status: accepted
---
# Azahar 2127.1.1, Built With Our Patch

**Context:** With Azahar 2128.0-alpha1 (ADR 070), Captain Toad: Treasure Tracker stopped at once with Vulkan on the Product Owner's Pixel 9a, worse than the defect it was to fix (item 128). Separately, Azahar and OmniRetro refused Bravely Default, decrypted by a tool that left the mark "encrypted" in its header (item 131).

**Decision:** The core is the tag 2127.1.1 of Azahar with `tools/cores/azahar.patch`, built by `tools/cores/build-azahar.sh` as its project builds its releases. The patch holds two changes: the fix of Captain Toad (https://github.com/azahar-emu/azahar/pull/2968), and a game marked as encrypted is accepted when its contents are in clear. OmniRetro applies the same test before the launch (`isEncryptedThreeDsGame`): in clear, the extended header repeats the program id of the header, which it cannot do once encrypted. The player's file is never changed. The patch is applied without a commit, so that the revision written in the core stays the one of the tag.

**Reason:** 2127.1.1 is the stable version the other games were tried with. The core refuses the save states of any other revision: keeping the one of the tag is meant to let the quick saves made with OmniRetro 0.27.0 be read again.

**Consequence:** The 3DS quick saves made with OmniRetro 0.28.0 are not read any more; the CHANGELOG says so. The first stable version that holds the fix replaces this build, with the second change alone if Azahar has not taken it.

**Limits:** On the Product Owner's Pixel 9a, Captain Toad goes past the place where it always stopped, with Vulkan, and Bravely Default reached its title screen (2026-12-29). The cause of the stop with 2128.0-alpha1 is not proven: it turns on Vulkan dynamic states on ARM drivers, which 2127.1.1 keeps off as "broken on Qualcomm and ARM drivers". The next version must be tried on that phone before it is adopted. The script was run from start to end on 2026-12-29 and gives a core of the same revision; the file in the app was built with the same commands, by hand.

**Rejected alternatives:** 2128.0-alpha1 with the dynamic states off: the cause is not proven. Asking the player to repair the header of their game: the file is right, only its mark is wrong. Trusting the mark in OmniRetro alone: the core refuses the game too.
