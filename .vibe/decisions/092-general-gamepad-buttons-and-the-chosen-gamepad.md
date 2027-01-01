---
date: 2027-01-01
status: accepted
---
# General gamepad buttons, and the gamepad the player chose
**Context:** On an Anbernic RG353P the library moves with the built-in gamepad, but no button can be assigned: the gamepad screen shows "joy2touch". OmniRetro only took the keys of a device Android calls a gamepad, and edited the first one listed. The buttons were also to be set console by console (ADR 030).
**Decision:** The player can name the device that is the gamepad, by pressing one of its buttons or in a list of every device with buttons. Its keys are then gamepad keys whatever Android says, the volume keys excepted, and it is player 1. Automatic stays the default. Whatever is chosen, joy2touch, which Android lists as a gamepad on Anbernic handhelds, ranks after the real gamepads, where ADR 038 ranked every pad by controller number alone: it sends touches, and would take player 1 from the built-in gamepad. Each pad model also has a general table: the ten buttons, the shortcuts and the pause combination. A console with no table of its own for the pad derives its own from it; the first edit of a console stores its whole table, as before (ADR 030 stands). In the general table a shortcut may share the input of a game button; a console that plays with that button drops the shortcut.
A button given to a role sends that very button to the core. The default table says which key sits at the place of each button (key A, at the bottom of an Android gamepad, plays B, at the bottom of a Super Nintendo one; likewise X and Y), where the game screen used to exchange them after the table, so that a button set as A played B. Tables are now written as version 2; those of version 1 are read with A and B, and X and Y, exchanged, so each key keeps playing what it played.
**Reason:** No rule on what Android says can cover every handheld, while the player knows which buttons they press. A whole table per console keeps a general change from moving a button the player set for one console. Without the sharing, no shortcut could sit on L2 or R2, where they are today.
**Rejected alternatives:** A default by name (key A plays A): on most gamepads every game would change under the thumb, and the cross of a PlayStation pad would play the circle. Reading the tables of version 1 as they were shown: buttons the player is used to would move. Recognising more devices by rules (each new handheld would need its own). Overriding a console button by button (a general change could put one input on two roles of that console). A choice of gamepad per console (the device is the same whatever is played).

Where the buttons of a console come from:

```mermaid
flowchart LR
  key[Key pressed] --> pad{Gamepad source,<br/>or the chosen device?}
  pad -- no --> android[Left to Android]
  pad -- yes --> own{Table of this console<br/>for this pad?}
  own -- yes --> console[Its own table]
  own -- no --> general[General table of the pad]
  general --> derived[Buttons the console has,<br/>shortcuts on free keys]
  console --> route[Game button or shortcut]
  derived --> route
```
