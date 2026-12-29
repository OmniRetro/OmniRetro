---
date: 2026-12-29
status: accepted
---
# A Crash Report Is Written At The Next Look

**Context:** A game stopped unexpectedly on the Product Owner's Pixel 9a (item 127) and nothing was left to debug it with (item 126). The game runs in its own process (`:game`), which is dead when the library screen notices. A dead process cannot be asked anything, so everything the report needs must be left behind while it lives, or be given by Android afterwards.

**Decision:** The report is a plain English text file of the same list as the performance reports, `crash-yyyyMMdd-HHmmss.txt`, written automatically the first time `MainActivity` sees the game stopped unexpectedly (where it shows the crash message), once per launch, off the main thread. The message appears at once; its button "View report" appears when the file is written and opens the report's page in place of the library, Back returning to the message, from which the game can still be restarted. Restart and Back to library do not wait for the report: the files of the game process are read at the moment of the look (a few kilobytes, deliberately on the main thread), so a game started again may erase them. The report written for a launch is remembered on disk (`game-crash-report.txt`: launch id and file name), so that a library process started again while the message is up finds it, shows the button and never writes the same crash twice. The page stays open when the screen turns. The 20 newest crash reports are kept; older crash reports are deleted when a new one is written, performance reports never.

What the game process leaves, in the folder of the crash marker, each with the launch id so that another launch's files are never mixed in, and erased at each launch, off the main thread, best effort (a failure is logged and never stops nor slows the game; nothing is written per frame):
- `game-facts.properties`: engine name and version, library file, graphics API in use and chosen, picture settings, rewind, refresh rate, options changed from the defaults. Written before the core answers anything (a game that stops while it loads still says which core it ran), when the core is loaded, after the first image, and when the game comes back from the pause, where options and display change.
- `game-journal.log`: one line per event, appended, with the time since the launch (game loaded, first image, pause and resume, app left and back, Back pressed, states saved or loaded or failed, in-game save written or failed, option changed from -> to, picture settings applied, screen or window turned, fast forward, rewind, disc changed, gamepads connected, restart, performance recording started and stopped). Past 1000 lines it is rewritten with the last 60. The report tells the last 60.
- `game-exception.txt`: an uncaught exception handler in the `:game` process only, which writes the stack trace with its causes and then calls the previous handler: the process dies as before.
- `game-recording.log`: only while a performance recording runs (below).

What Android gives afterwards (`ApplicationExitInfo`, the record of the marker's pid for a process named `:game`, the latest): the reason, the description, how much the player saw the app, memory (Android 11). The trace of a frozen app is text (Android 11), the trace of a native crash a protobuf described by `tombstone.proto` (Android 12). The record may come a moment after the return to the library: it is waited for 3 seconds at most, then the report is written without it and says so: its date line reads `Stopped: unknown (report written <date>)`, the time since the launch is "at least" the time of the last journal event, and the list still shows the writing date, which also names the file. Before Android 11 the report is written from the files alone and says what is missing. The log of the device is read once for the last 300 lines of the core, LibretroDroid, `libc` and `AndroidRuntime` of the dead process, at every level; the lines of the tombstone are used only when the device gives none.

The tombstone is read by a small reader of the protobuf wire format, written for the fields the report needs (signal, abort message, causes, crash details, threads with frames and registers, log lines). Every other field is skipped without being decoded, so no memory dump, memory map, open file, command line, user id nor security label is ever read. A stream is read up to 32 MB and a cut or malformed message gives what was read before. No protobuf library is added: it would be one more dependency to lock, scan and keep patched (the lockfiles and the security overrides) for about 250 lines.

The report holds, in this order: the game and the stop date; what happened; the crashed thread (frames by field: the file by its name only, the function name as it is, so a C++ template stays readable; for an exception its stack trace; for a frozen app the main thread then the others); the engine; the device; the last things done; the performance recording; the options changed; the engine messages; the registers; the other threads (60 at most, 12 frames each); the libraries of the backtraces with their build id. A fact that is not known says "unknown" and a section with nothing says why. What happened, the crashed thread and the engine are never cut; the other sections are cut, the last ones first, at about 200 KB. Texts from outside go through the same hiding of folders and addresses as the performance report. The issue address carries the sections up to the crashed thread, asks the player to attach the file, and the title starts with "Crash: ".

**The performance recording in the report.** A player who recorded the speed before the crash wants those seconds, but ADR 066 keeps the report file for each stop of the game and so loses what was measured since the last pause. While a recording runs, and only then, the seconds measured, the settings changed and the last battery temperature and highest thermal status are appended to `game-recording.log` every 10 seconds, in one write off the main thread, and once more when the recording stops. At most the last 10 seconds are lost; the report says so. ADR 066 refused a write every second because disk work changes what is measured; one small append per 10 seconds, off the main thread, is not that, and it completes ADR 066's consequence (a crash loses what was recorded since the last pause) without changing its choices. The section reuses the speed lines of the performance report, tells whether the recording was still running, and names the performance report file when one was written. A long recording keeps its last 30 minutes: the end of the run matters most.

```mermaid
sequenceDiagram
    participant G as Game process (:game)
    participant F as Files in the app
    participant A as Android
    participant L as Library screen
    participant R as Crash report
    G->>F: marker, facts, journal, recording seconds (every 10 s)
    G->>F: exception trace, if one reaches the top
    G--xA: stops unexpectedly
    A->>A: exit record, trace of the stop
    L->>F: reads the files of the launch at once
    L->>L: shows the crash message
    L->>A: asks the exit record (3 s at most)
    A-->>L: reason, memory, trace
    L->>R: writes crash-yyyyMMdd-HHmmss.txt, keeps the 20 newest
    R-->>L: the button View report appears
    L->>R: the page opens, Back returns to the message
```

The diagram shows what the game process leaves while it lives, what Android adds when it dies, and how the library screen assembles them into the report without making the player wait.

**Reason:** The player asked for as many useful facts as possible to hand to a developer. Only the game process knows its engine and its history; only Android knows how it ended. Reading at the look, not at the crash, is the only moment the process cannot be asked and the player is there.

**Limits:** The report depends on what Android keeps: before Android 11 there is no reason, before Android 12 no native trace. A game killed so fast that nothing was written has only the marker. The GPU name and driver version have no line of their own: they are among the engine messages when the engine logs them, as LibretroDroid does with OpenGL ES. A report that cannot be written (disk full) is only logged: the message offers no button and says nothing more.

**Rejected alternatives:** A protobuf library (a dependency to lock and scan for one small message). Writing the report from the game process (it is the dead one). Writing the journal in memory only (lost with the process). Writing every second while recording (ADR 066). Asking the exit record for ever (the library screen would never settle).
