---
date: 2026-12-28
status: accepted
---
# A Performance Report Is A Text File Kept In The App

**Context:** Item 110 lets a player record how a game runs and hand the result to someone else, possibly in a public GitHub issue.

**Decision:** The report is one plain text file in English, in the app's private storage, listed in the settings, where the player reads it, shares it, saves a copy, opens an issue already filled in, or deletes it. It is written again each time the game stops running (pause menu, app left, error), without asking a core that failed; leaving the game waits for that write, 4 seconds at most, and says whether the report is there. An option or a picture setting changed while recording is dated in the report. The recording and the on-screen measures read the same speed (ADR 065), one reading per second for the recording. From the log of the game process only the warnings and errors of the core (the engine, for the player) are kept, and every folder path and document address in them is replaced, too much rather than too little. The issue address carries a summary, never the engine messages nor the options: the player attaches the file.

A second is slow under 80 % of the median of the run: the rate an engine announces is only quoted (Dolphin announced 119.9 for the GameCube program tried).

**Reason:** A text file is read by anyone before it is shared, and English is the language of the project's issues. An address has a limited length. Paths can name the player or their folders.

**Consequence:** A game process that crashes loses what was recorded since the last pause, and a write longer than the wait is lost.

**Rejected alternatives:** Writing in the save folder (synchronised with other devices, and seen by Batocera). Sending the report from the app (needs a server or an account). Writing every second (disk work that changes what is measured).
