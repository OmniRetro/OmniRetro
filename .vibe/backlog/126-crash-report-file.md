---
status: in_progress
---
# Crash Report File

## Description
When a game stops unexpectedly, OmniRetro keeps a text file that says why and where, so that the player can hand it over for debugging. It holds as many useful facts as possible (Product Owner, 2026-12-29).

## Acceptance Criteria
- [ ] After a game stops unexpectedly, the message offers to read the report, which was saved without asking
- [ ] The report gives the game, the console, the core and its version, the graphics API, the options changed, the device, the cause and the place of the stop, the last things done in the game and the last messages of the core
- [ ] The report can be read, shared, copied to a file, sent to a GitHub issue already filled in and deleted, from the same page as the performance reports
- [ ] No folder path, address, account nor memory content is in it, and nothing is sent without the player
- [ ] On a device whose Android keeps no trace of the stop, the report is still written and says what is missing

## Notes
Android gives the trace of a native crash from Android 12 (API 31) and of a frozen app from Android 11 (`ApplicationExitInfo.getTraceInputStream`, a protobuf described by `tombstone.proto`). Asked after Captain Toad stopped on the Product Owner's Pixel 9a (item 127). No test build wanted.
