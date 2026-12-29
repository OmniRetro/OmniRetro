---
date: 2026-12-29
status: accepted
---
# Each memory bank has its own address for a companion

**Context:** Companions now also work beside Game Boy and Game Boy Color games (item 125). The Game Boy Color has eight banks of memory but shows its banks 1 to 7 one at a time, at the same address (`0xD000`): an address of the console alone does not say which bank is meant.

**Decision:** The Game Companion format gives each bank its own place, whichever one the game uses at that moment: banks 0 and 1 from `0xC000`, banks 2 to 7 from `0x10000`. `CompanionConsole` holds a list of areas, that the core keeps one after the other. A place asked by a page must be inside a single area. The original Game Boy has one area, `0xC000`.

```mermaid
flowchart LR
    subgraph page ["Addresses a companion uses"]
        A["0xC000 to 0xDFFF<br/>banks 0 and 1"]
        B["0x10000 to 0x15FFF<br/>banks 2 to 7"]
    end
    subgraph core ["Memory the core gives (32 KB)"]
        C["first 8 KB"]
        D["next 24 KB"]
    end
    A --> C
    B --> D
```

**Reason:** The addresses of banks 0 and 1 are the ones the Game Boy uses and the documents of the console give. RetroAchievements numbers the banks the same way, so the addresses its community has found can be reused. The page sees the whole memory at once: uCity keeps its city in four of these banks.

**Rejected alternatives:**
- The address as the game sees it, with the bank in use: a companion would read another bank from one frame to the next.
- A bank number beside each address: a new field in the format, for one family of consoles.
- The 32 KB in one block from `0xC000`: shorter to write, but bank 2 would sit at `0xE000`, where the console has something else, and at an address nobody else uses.
