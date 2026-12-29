---
status: done
---
# GitHub Organisation For The Engines

## Description
Idea of the Product Owner (2026-12-29): a GitHub organisation for OmniRetro, with LibretroDroid and the cores in repositories. Proposed: only LibretroDroid and the cores we change (Genesis Plus GX, Mednafen PCE Fast, Azahar), each built by GitHub instead of on a developer's machine; a core used unchanged keeps coming from its own project.

## Acceptance Criteria
- [x] Each core we change has a public repository showing our changes over the original.
- [x] GitHub builds the library of each of them, and OmniRetro ships that file.
- [x] The LibretroDroid submodule comes from the organisation.

## Notes
The Product Owner creates the organisation; its name is to be chosen. Moving OmniRetro itself is a separate decision: the address of the site changes, and the installed apps must still find their updates (not checked).

Done on 2026-12-29 (ADR 073): github.com/OmniRetro holds LibretroDroid, azahar, Genesis-Plus-GX and beetle-pce-fast-libretro. The old address of LibretroDroid redirects to the new one. A quick save made with the former core loads with the one built by GitHub: Mega Drive and PC Engine on the emulator, Nintendo 3DS on the Product Owner's phone (`essai-3ds-4`).
