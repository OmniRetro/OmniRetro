---
status: done
---
# A Decrypted 3DS Game Is Called Encrypted

## Description
Bravely Default (Europe), decrypted, is refused with "this 3DS game is encrypted" (Product Owner, 2026-12-29). Its contents are in clear, only the mark in its header still says encrypted: some tools decrypt a game without changing it. The Azahar core refuses it on the same mark.

## Acceptance Criteria
- [x] A 3DS game whose contents are in clear starts, whatever its header says, and the player's file is not changed.
- [x] A game that is really encrypted still says how to decrypt it.
