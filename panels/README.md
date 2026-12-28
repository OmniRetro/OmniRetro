# Game panels (draft, trial)

A panel is a small web page shown beside a game. It reads live data of the game: health, position, items… It knows neither the emulator nor the phone. A text editor and a browser are enough to make one.

**Draft:** the format may change until two games on two consoles have used it.

## A pack

A zip file whose name ends with `.panel`, with these files at its top:

- `panel.json`: which game it is for, and where its values are.
- `index.html`: the page. It includes the API with `<script src="game.js"></script>`; the file is given by the app, do not put it in the pack.
- any image, font, style or script the page uses.

Scripts are files of the pack (`<script src="panel.js"></script>`): a script written inside the page, `onclick="…"` or `eval` does not run. The page has no storage (`localStorage`, cookies): it starts afresh with each game.

To read the pixels of an image of the pack from a canvas, load it with `crossorigin` (`<img src="tiles.png" crossorigin>`).

```json
{
  "api": 1,
  "name": "My panel",
  "author": "Your name",
  "license": "MIT",
  "games": [{ "console": "megadrive", "crc": "45547390" }],
  "values": {
    "health": { "at": "0xFFB634", "type": "u16", "max": 56 }
  }
}
```

- `crc`: the CRC32 of the game file, 8 hexadecimal digits.
- `at`: the address **on the console**, never the one of an emulator.
- `type`: `u8`, `s8`, `u16`, `s16`, `u32` or `s32`, in the byte order of the console (`"endian": "big"` or `"little"` for an exception).
- `shift`: for a number with binary decimals, how many bits they take. `max` is only used by the simulator.

Consoles today: `megadrive` (work RAM, `0xFF0000` to `0xFFFFFF`) and `supernintendo` (work RAM, `0x7E0000` to `0x7FFFFF`).

## The API

```js
const stop = await game.watch(["health"], (values, frame) => { … }, { rate: 30 });
```

| Call | Gives |
|---|---|
| `game.info()` | `{ api, console, crc, areas, host }` |
| `game.watch(names, callback, { rate })` | every named value at first, then each time one changed |
| `game.watchMemory(ranges, callback, { rate })` | the bytes of `[address, size]` ranges, all of the same frame, when one changed |
| `game.read(ranges)` | the same, once |
| `game.rom(start, size)` | bytes of the game file, 1 MB at most |
| `game.change(name, { value: number })` | changes the game, see below |
| `game.on("pause" or "resume", callback)` | what happens to the game |

`rate` is how many times a second at most: 10 unless you say otherwise, 60 at most. A panel cannot reach the network or open a file outside its pack.

The page is resized with its place: wide and low under the picture, narrow and tall beside it. Use `resize` or CSS to adapt.

## Change the game

A panel changes only what `panel.json` announces, by the names of `values`:

```json
"changes": {
  "item": { "values": ["cursor", "held"] },
  "hearts": { "values": ["heartsToFill"], "cheat": true }
}
```

```js
await game.change("item", { cursor: 2, held: 2 });
```

- Every number of one call is written between the same two frames.
- `"cheat": true` is for what the game does not let the player do, such as filling the hearts. Cheats are off until the player turns them on for the game, in the pause menu.
- The call fails (`error.message`) when the cheats are off, when the game is paused, or for a value the change does not name.
- The app keeps the game as it was before the first change: the player can go back to it from the pause menu.
- Write only when the game is ready for it: not in a menu or a dialogue.

## Try it

1. Copy `template/`.
2. Open `simulator/index.html` in a browser on a computer and choose your folder. It checks `panel.json`, shows the page and gives a slider for each value.
3. Zip the files, name the zip `anything.panel`, put it in the same folder as the game, start the game.

The `crc` finds the game whatever the names are. A pack with the same name as the game (`My game.md`, `My game.panel`) is used even for another version of it, a translation for example.

Never put pictures or parts of a game in a pack: read them from the player's own game with `game.rom`.
