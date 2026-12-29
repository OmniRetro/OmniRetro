---
date: 2026-12-29
status: accepted
---
# The Cores We Change Are Built In Our Organisation

**Context:** We change three cores: Genesis Plus GX (ADR 046), Mednafen PCE Fast (ADR 048) and Azahar (ADR 071). Our changes were patch files in `tools/cores/`, and the libraries were built on a developer's machine. The Product Owner created the GitHub organisation OmniRetro for the engines (item 130).

**Decision:** Each of these cores is a public fork in github.com/OmniRetro, and so is LibretroDroid, moved there from the account of the Product Owner. Our changes are commits of the branch `omniretro`, on top of the commit of the original we shipped until now. GitHub builds each push; a tag `omniretro-N` publishes the libraries and their SHA-256. `tools/cores/cores.tsv` lists the files OmniRetro ships, `tools/cores/fetch-cores.sh` downloads them and refuses any other SHA-256, and the CI checks that the committed libraries are those of the list. The libraries stay committed in OmniRetro: a build needs no download. This replaces the build described in ADR 046, 048 and 071, whose other choices stand.

```mermaid
flowchart LR
    original[Original project] -->|commit we start from| fork[Fork in OmniRetro<br>branch omniretro: our changes]
    fork -->|tag omniretro-N| release[GitHub build<br>libraries and SHA-256]
    release -->|fetch-cores.sh, checked against cores.tsv| libs[jniLibs of the app]
    libs -->|fetch-cores.sh --check| ci[CI of OmniRetro]
```

The diagram shows the way of a changed core, from its original project to the app.

**Reason:** Anyone can read what we change and get the library again from public sources, and a library replaced by hand is seen by the CI.

**The revision written in a core stays the one of the original:** the build puts our changes back on the original commit without committing them. Azahar refuses the save states of any other revision, and the two other cores show it in their version.

**Limits:** A core used unchanged still comes from its own project, without this check. OmniRetro itself stays on the account of the Product Owner: the address of the site would change, and whether the installed apps would still find their updates was not checked.

**Rejected alternatives:** Forking every core: about fifteen repositories to follow for nothing we change. Downloading the libraries at each build: a build would depend on the network and on the releases staying there.
