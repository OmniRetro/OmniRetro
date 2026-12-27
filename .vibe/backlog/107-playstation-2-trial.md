---
status: todo
depends_on: [104]
---
# PlayStation 2 Trial

## Description
Find out whether PlayStation 2 games are playable inside OmniRetro on the Product Owner's phone (a Pixel 9a), like the GameCube trial of item 072 (2026-12-27: "Ça sera possible de viser la PS2 ?"). This item is a trial: nothing is merged as is.

## Acceptance Criteria
- [ ] A trial APK starts a PS2 game of the Product Owner on their Pixel 9a, or the reason it cannot is recorded.
- [ ] The Product Owner reports the speed on at least one light and one demanding game, and decides whether to integrate it.
- [ ] What an integration needs is listed: BIOS, disc formats, memory cards, save states, size added to the APK.

## Notes
- Seen on 2026-12-27: the libretro buildbot has a nightly `pcsx2_libretro_android.so` (LRPS2) for arm64-v8a (10,629,016 bytes, 2026-12-26) and x86_64, none for armeabi-v7a. Its strings name ARM64 recompilers and Vulkan 1.1. Its info file asks for a PS2 BIOS (`pcsx2/bios`) and lists desktop OpenGL and Direct3D, not OpenGL ES: Vulkan (item 104) is probably needed.
- The other core, Play!, needs no BIOS according to its authors' design (not checked) but its info file says "significantly lower compatibility".
- Not checked: speed on a phone, whether our Vulkan bridge fits this core.
