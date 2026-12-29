---
date: 2026-12-29
status: accepted
---
# Site published from its own repository
**Context:** The app moved to the GitHub organisation OmniRetro, and the Product Owner wants its site at the root, https://omniretro.github.io/. GitHub serves that address only from a repository named `omniretro.github.io`.
**Decision:** The site is still made here, in `site/` (ADR 045). The repository `OmniRetro/omniretro.github.io` holds only the workflow that checks this one out, runs the tests of the site, builds it with the latest release and publishes it: every six hours, and at once when it is started by hand, which is done after a release or a change of the site. `site.yml` is gone from this repository.

```mermaid
flowchart LR
    A["OmniRetro/OmniRetro: site/, texts of the app, releases"] -->|read, no secret| W["omniretro.github.io: site.yml"]
    W -->|publishes| P["https://omniretro.github.io/"]
    H["every 6 hours, or by hand"] --> W
```

**Reason:** Both repositories are public, so reading needs no key.
**Limits:** A release shows on the site up to six hours later when nobody starts the workflow. GitHub stops the schedule of a public repository after 60 days without a change in it: it is turned on again from its Actions page.
**Rejected alternatives:** The address `omniretro.github.io/OmniRetro/` (no second repository, but not the address wanted); this repository pushing the site to the other one (the organisation forbids deploy keys, and a personal token would open far more than the site).
