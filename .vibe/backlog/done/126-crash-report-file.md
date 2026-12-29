---
status: done
---
# Crash Report File

## Description
When a game stops unexpectedly, OmniRetro keeps a text file that says why and where, so that the player can hand it over for debugging. It holds as many useful facts as possible (Product Owner, 2026-12-29).

## Acceptance Criteria
- [x] After a game stops unexpectedly, the message offers to read the report, which was saved without asking
- [x] The report gives the game, the console, the core and its version, the graphics API, the options changed, the device, the cause and the place of the stop, the last things done in the game and the last messages of the core
- [x] The report can be read, shared, copied to a file, sent to a GitHub issue already filled in and deleted, from the same page as the performance reports
- [x] When a performance recording was started, the report holds its measures up to at most 10 seconds before the stop
- [x] No folder path, address, account nor memory content is in it, and nothing is sent without the player
- [x] On a device whose Android keeps no trace of the stop, the report is still written and says what is missing

## Notes
Android gives the trace of a native crash from Android 12 (API 31) and of a frozen app from Android 11 (`ApplicationExitInfo.getTraceInputStream`, a protobuf described by `tombstone.proto`). Asked after Captain Toad stopped on the Product Owner's Pixel 9a (item 127). No test build wanted.

Checked for real on 2026-12-29 with a free Game Boy Color game. Android 16 emulator: native crashes, a Kotlin exception, a frozen app, a report open while the screen turns, the library process ended while the message is up. Android 10 emulator: a native crash during a performance recording, reported once. "Copy to a file" could not be tried there (no system file picker).
