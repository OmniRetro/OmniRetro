---
date: 2026-12-31
status: accepted
---
# A theme shows screenshots and videos fetched from ScreenScraper
**Context:** The bedroom shows the chosen game being played, on a handheld, a television or an arcade cabinet (issue #7). libretro has screenshots, not videos. The Product Owner asked for the videos of ScreenScraper, fetched each time it is asked, with the screenshot as a fallback, and muted by default.
**Decision:** ScreenScraper is asked for three kinds of media: the cover, the screenshot and the video, each kept in its own folder of the app. A staging lists what it shows of a game being played, the preferred first; nothing more than that is fetched, so Classic fetches covers only. In automatic mode the media of the game on screen are fetched; the search of the whole library fetches, for each game, the first kind it has. The rules of ADR 052 to 057 hold for all of them: one request at a time, and what a game does not have is remembered. A video must start like an MP4 file and hold at most 20 MiB. It plays through Android's `MediaPlayer` on a `TextureView`, which is drawn like any element, so the matrix that places a picture on the screen of a photo also places the video.
**Reason:** One lookup of a game gives the address of every kind, so the video costs one download and no more lookups. `MediaPlayer` reads these files without a new dependency.
**Rejected alternatives:** ExoPlayer: a large library to loop one local file. `VideoView` or `SurfaceView`: drawn in a window of its own, which cannot be turned or seen at an angle. Fetching videos whatever the theme: much space for something nobody sees. A separate switch or Wi-Fi only: refused by the Product Owner.

Where the picture of the chosen game comes from:

```mermaid
flowchart TD
    Game[Chosen game] --> Still{Still picture}
    Still -->|libretro has a screenshot| Shot[Screenshot]
    Still -->|ScreenScraper has one| Shot
    Still -->|neither| Cover[Cover, else the title written]
    Shot --> Screen[Screen of the device]
    Cover --> Screen
    Game -->|chosen for a second, animations on| Video{Video kept?}
    Video -->|yes| Plays[Loops over the still picture, muted by default] --> Screen
    Video -->|no| Screen
```
