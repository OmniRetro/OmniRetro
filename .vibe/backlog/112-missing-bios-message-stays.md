---
status: todo
---
# Missing BIOS Message Stays After The Folder Is Chosen

## Description
Bug: when a game needs a BIOS, the message stays at the top of every tab even after the player has chosen the BIOS folder in Settings, which makes the choice look useless. Seen on the PS2 trial on the emulator (2026-12-27); the released app has the same code, not tried there.

## Acceptance Criteria
- [ ] Once a BIOS folder is chosen or changed, the message about the missing BIOS goes away.
- [ ] Any other message stays as it does today.

## Notes
- `MainActivity.message` is only cleared at the next launch. Tried in the trial: `dropWhenBiosFolderChanges`, branch `trial/ps2`.
