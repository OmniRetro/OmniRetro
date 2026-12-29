---
status: in_progress
---
# GitHub Organisation For The Engines

## Description
Idea of the Product Owner (2026-12-29): a GitHub organisation for OmniRetro, with LibretroDroid and the cores in repositories. Proposed: only LibretroDroid and the cores we change (Genesis Plus GX, Mednafen PCE Fast, Azahar), each built by GitHub instead of on a developer's machine; a core used unchanged keeps coming from its own project.

## Acceptance Criteria
- [ ] Each core we change has a public repository showing our changes over the original.
- [ ] GitHub builds the library of each of them, and OmniRetro ships that file.
- [ ] The LibretroDroid submodule comes from the organisation.

## Notes
The Product Owner creates the organisation; its name is to be chosen. Moving OmniRetro itself is a separate decision: the address of the site changes, and the installed apps must still find their updates (not checked).
