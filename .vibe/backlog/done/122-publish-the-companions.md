---
status: done
---
# Publish the Companions

## Description
What goes with the release that has the companions (item 121): the OmniRetro site presents them (PO, 2026-12-28: "Il va falloir aussi mettre à jour le site de OmniRetro pour mettre en avant cette fonctionnalité"), and Game Companion offers its files.

## Acceptance Criteria
- [x] The OmniRetro site presents companions, published with the release that has them.
- [x] The three companions (Ecco the Dolphin, F-Zero, Zelda: A Link to the Past) can be downloaded as `.companion` files from their repositories.
- [x] The Game Companion site no longer says that no released emulator opens companions.

## Notes
- The section of the site is written and tested on the branch `site-companions`. The site is published at each push of `site/` on main: merge it with the release, not before.
- Done on 2026-12-28 with v0.26.0, approved by the PO.
