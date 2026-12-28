---
status: todo
depends_on: [106]
---
# Performance Recording To A File

## Description
For any console, the player starts a recording when a game slows down, stops it, and gets a report file. The file tells what ran, on which device and how fast, so that it can be read later or attached to a GitHub issue, by the Product Owner or by any other player (2026-12-27: "un système de profiling. Début et fin + rapport en fichier").

## Acceptance Criteria
- [ ] User can start then stop a recording during a game of any console, and sees that one is running.
- [ ] Stopping it, or leaving the game, writes one report file that the user can share or find again; a failed write is said.
- [ ] The report holds the app version, the device and Android version, the console, the engine and its version, the graphics API, the options changed from their defaults, the images per second over time with the slowest moments, the battery temperature, and the engine's warnings and errors.
- [ ] The report holds no account, no key and no folder path; the user can read it before sharing it.
- [ ] From the report, the user can open a new GitHub issue of the project already filled in, and nothing is sent without their action.

## Notes
- The measuring lives in the `SpeedMeasures` composable (item 106, ADR 065): move it out of it here, so that the line and the recording share it.
- The trial's report (`trial/Ps2Report.kt`, branch `trial/ps2`) shows what works: Android gives an app its own log lines and the reason its game process ended. The render messages of `GLThread` filled it: they must be left out.
- To decide: whether the game's name is in the report (useful to reproduce, but public in an issue), where the file is kept, how a long report reaches GitHub (an address has a limited length, so the file is probably attached by hand).
