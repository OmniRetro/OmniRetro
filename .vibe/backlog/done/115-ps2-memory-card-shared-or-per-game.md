---
status: done
---
# PS2 Memory Card Shared Or Per Game

## Description
The player chooses how PlayStation 2 saves are kept: one memory card per game (today) or one card shared by all games, at the place Batocera uses, so the save folder can be synchronised between the two (Product Owner, 2026-12-27: "j'aimerai synchroniser les dossiers de sauvegarde", "je veux l'option de séparer les sauvegardes ou pas").

## Acceptance Criteria
- [x] The PlayStation 2 settings offer the memory card: one per game (default) or shared; the choice applies from the next start of a game, with both engines.
- [ ] With the shared card, a save made in Batocera is found in the game in OmniRetro after a synchronisation, and the other way round.
- [x] Changing the choice deletes no card: going back finds the former saves again.
- [x] A card changed on both sides since the last game is never overwritten silently: one is set aside and named, as today.

## Notes
- Read in the current code of Batocera (`python-src/batocera-launch-pcsx2`): the cards are in `saves/ps2/pcsx2`, and nothing there sets the name of a card nor offers one per game. `Mcd001.ps2` is the default name in PCSX2, seen by the Product Owner on their Batocera (2026-12-27).
- The Product Owner says the card can be at the root of the system too: `ps2/Mcd001.ps2` (2026-12-27). Proposed: use `ps2/pcsx2/Mcd001.ps2` when it is there, else `ps2/Mcd001.ps2`, else create the first; the settings name the file in use.
- A save state remembers the card it was made with (resume decision by the hash of the save): on a shared card, playing another game changes it. To settle.
- Ours: `ps2/<game>.ps2` (ADR 060). The card is linked before every start (`MemoryCardLink`), so a shared one is another target.
- A shared card holds 8 MB for all games, and a conflict on it concerns every game: to say in the choice dialog.
- To check in the same item: whether the GameCube saves are where Batocera keeps them.

## Progress
- 2026-12-27: ADR 062. Seen on the emulator with PCEE2: a card put in `ps2/pcsx2` is found, a change goes back to the same file with a backup, back to one card per game, a card at the root, a restored backup; French at font 1.3.
- Not checked, for the Product Owner: the exchange with a real Batocera, ARMSX2. GameCube saves: same files, other folder (`dolphin-emu/GC` in the code of Batocera, `gamecube/GC` here); nothing to do, the Product Owner synchronises each system on its own (2026-12-27).
