---
status: done
depends_on: [106]
---
# Performance Recording To A File

## Description
For any console, the player starts a recording when a game slows down, stops it, and gets a report file. The file tells what ran, on which device and how fast, so that it can be read later or attached to a GitHub issue, by the Product Owner or by any other player (2026-12-27: "un système de profiling. Début et fin + rapport en fichier").

## Acceptance Criteria
- [x] User can start then stop a recording during a game of any console, and sees that one is running.
- [x] Stopping it, or leaving the game, writes one report file that the user can share or find again; a failed write is said.
- [x] The report holds the app version, the device and Android version, the console, the engine and its version, the graphics API, the options changed from their defaults, the images per second over time with the slowest moments, the battery temperature, and the engine's warnings and errors.
- [x] The report holds no account, no key and no folder path; the user can read it before sharing it.
- [x] From the report, the user can open a new GitHub issue of the project already filled in, and nothing is sent without their action.

## Notes
- The trial's report (`trial/Ps2Report.kt`, branch `trial/ps2`) shows what works: Android gives an app its own log lines and the reason its game process ended. The render messages of `GLThread` filled it: they must be left out.
- Decided with the plan (Product Owner, 2026-12-28): the name of the game is in the report, the files stay in the app, and the player attaches the file to the issue.
