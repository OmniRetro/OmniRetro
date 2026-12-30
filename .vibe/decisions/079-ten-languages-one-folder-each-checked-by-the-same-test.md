---
date: 2026-12-30
status: accepted
---
# Ten languages, one folder each, checked by the same test
**Context:** Issue #6 adds Spanish, German, Brazilian Portuguese, Italian, Japanese, Simplified Chinese, Korean and Russian to the app and its site, which were in English and French (ADR 037, 045).
**Decision:** A language is a `res/values-<language>` folder in `main` and one in the `drive` flavor, an entry of `res/xml/locales_config.xml`, a line of `LANGUAGES` in `site/build.py`, a text file in `site/texts/` and three screenshots. The tests start from the folders: a text, a placeholder, an entry of the Android list or a page of the site missing for one of them fails. No font is added: Lexend draws the Latin languages, and Android draws the letters it lacks (Cyrillic, Chinese, Japanese, Korean) with its own fonts, in the app and on the site.

```mermaid
flowchart LR
    V["values/ (English, the source)"] --> T["values-xx/ of each language"]
    T -->|same names and placeholders| C["TranslationsTest"]
    L["locales_config.xml (Android's list)"] -->|same languages| C
    T -->|same languages, console names| S["site/build.py: one page per language"]
    X["site/texts/xx.json"] --> S
```

The diagram shows what each language is made of, and which check holds the parts together.

**Reason:** Adding a language stays a matter of files, and nothing can be forgotten silently. A font with every letter weighs several megabytes per script, for letters every Android device already has.
**Limits:** The eight new translations are written by Claude and no native speaker has read them (English and French are the Product Owner's): the site links to the issues for a wrong text. A phone in Traditional Chinese gets English. The texts of the emulators' own options stay in English.
**Rejected alternatives:** Noto fonts in the APK (weight, for nothing seen on a device); a translation platform such as Crowdin (an account and a service to run, with no translator waiting).
