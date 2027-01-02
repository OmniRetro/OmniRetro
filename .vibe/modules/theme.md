# Module: theme
**Role:** Themes (ADR 088). A theme is a staging, code of the app that places things (`Staging`: the grid, the bedroom, the magazine, the selection screen), and a dressing read from `assets/themes/<id>/theme.json`: palette, title font, corner radius, materials, words and settings. The parser refuses an unknown format or staging, a colour that is not `#RRGGBB` and a text without English. Each setting of a theme has options, the first one being the default; the chosen option replaces some materials (`Theme.dressingWith`). A staging says which media of a game being played it shows, the preferred first (`Staging.played`), so that nothing else is fetched. Classic is the absence of a theme, stored as `CLASSIC_ID`; a player who never chose gets the grid (`chosenTheme`, ADR 094). The names a staging reads in the dressing and in the words are checked for the built-in themes by `GridDressingTest`, `BedroomDressingTest`, `MagazineDressingTest` and `SelectionDressingTest` (all but the bedroom's also require the colours of every known system and check that the texts read), their languages and files by `BuiltInThemesTest`.

How a theme reaches the screen:

```mermaid
flowchart LR
    File["assets/themes/ID/theme.json"] --> Parse[parseTheme]
    Parse --> Theme
    Settings["Settings: themeId, themeOption"] --> Appearance
    Theme --> Appearance
    Appearance -->|palette, title font, corner| Look["Look: settings, pause menu, dialogs"]
    Appearance -->|materials| Staged["home/grid, home/bedroom, home/magazine or home/selection"]
    Theme -->|staging.played| Media["cover: screenshots and videos to fetch"]
```

**Files:** `app/src/main/kotlin/dev/neolao/omniretro/theme/Theme.kt`, `app/src/main/kotlin/dev/neolao/omniretro/theme/ThemeFile.kt`, `app/src/main/kotlin/dev/neolao/omniretro/theme/ThemeTexts.kt`, `app/src/main/kotlin/dev/neolao/omniretro/theme/BuiltInThemes.kt`, `app/src/main/assets/themes/` (`theme.json`, fonts, icon and preview of each), `app/src/main/assets/consoles/` (a picture per console and group), `app/src/main/assets/licenses/README.md` (where the fonts and pictures come from)
**Exports:** `Theme`, `chosenTheme(themes, id)`, `DEFAULT_THEME_ID`, `CLASSIC_ID`, `Staging`, `ThemeText`, `ThemeSetting`, `ThemeOption`, `playedMediaOf(theme)`, `parseTheme(id, text)`, `parseColor(text)`, `THEME_FORMAT`, `ThemeText.shown()`, `BUILT_IN_THEME_IDS`, `loadBuiltInThemes(assets)`, `themeDir(id)`, `themeFont(id, file, assets)`, `themeAddress(id, file)`, `assetAddress(path)`, `previewAddress(id)`
**Depends on:** `modules/app.md` (`Palette`), `modules/cover.md` (`GameMedia`)
