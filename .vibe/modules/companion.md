# companion/

Companions of the Game Companion format shown with a running game (item 121, ADR 067 and 085). Android types only in `CompanionView` and `CompanionArea`. `game/GameCompanion.kt` ties the page to the running game. The page of a game (ADR 086) names its companion, its author and its version, and updates it (ADR 087).

- `CompanionMemory.kt` — `COMPANION_CONSOLES`, one row per system that can have companions (Mega Drive, Super Nintendo, Game Boy and Game Boy Color): id in the format, byte order and areas of its main memory (two for the Game Boy Color, whose banks each have their own address: ADR 074), and whether the core swaps its bytes. `offsetsOf` and `bytesAt` turn console addresses into what the core holds.
- `CompanionManifest.kt` — `companion.json`: the games it names and its changes, each with the only places it may write.
- `CompanionFile.kt` — reads the zip in memory (8 MB a file, 32 MB together) into `CompanionReading`: `Ready`, `NewerFormat` or `Damaged`; `readManifestIn` stops at the description.
- `FindCompanionFile.kt` — the companion of a game among its siblings: same file name first, then the CRC.
- `CompanionRelease.kt` — `repositoryAt`: the GitHub repository of an `updates` address, null for one OmniRetro does not follow; its latest `.companion` file.
- `CompanionCheck.kt`, `CompanionSearch.kt` — the last check of a game, kept in the settings, and the search: once a day by itself (`look`), at any time when the player asks (`ask`).
- `DownloadVerdict.kt` — `verdictOn`: whether a downloaded companion is valid, the announced version and for this game.
- `CompanionReplacement.kt` — `replaceCompanion`, `settleReplacement`: the file replaced with the steps of a save, one that was cut being settled later.
- `LibraryCompanions.kt` (root package) — finds the companion beside a game, installs the newer one in the ROM folder; shown by `home/GameCompanionRows.kt` and `home/CompanionInstallDialog.kt`.
- `CompanionCalls.kt` — a message of the page as a checked `CompanionCall`, or a refusal with a code of the format.
- `GameContent.kt` — bytes of the game file, counted after a copier header, like its CRC.
- `CompanionWatches.kt` — what changed in the followed memory, at the rate of each watch; 256 watches at most.
- `CompanionMessages.kt` — the messages sent to the page.
- `CompanionPlacement.kt` — where it goes: under the picture in portrait, beside it in landscape, above the controls or between their two columns. On a small screen the controls may cover it.
- `CompanionView.kt` — the isolated web view: serves the files with the isolation headers, refuses the rest, survives a crash of the page. The web view takes WebRTC away before any script of a page or a frame; one too old for that throws, and the game runs without its companion (ADR 084).
- `game/GameCompanion.kt` — ties the page to the `CoreSession`: answers (64 calls at once at most), refuses a change while the game is stopped, keeps the state before the first change, follows nothing while the game is paused or the companion folded.
- `CompanionArea.kt` — the page under the bar that folds it, and the button that shows it again; neither takes the gamepad focus.
