# UI inventory — OmniRetro

> Written by `/ux:discover`, refreshed by `/ux:implement`. Describes the UI as it *is*, not as it should be.
> Paths below are relative to `app/src/main/kotlin/dev/neolao/omniretro/` unless they start with `app/` or `.ux/`.

## UI stack

- **Framework / UI layer:** Jetpack Compose (BOM 2024.10.01, `app/build.gradle.kts:153`) in three activities: `MainActivity` (library), `settings/SetupActivity` (setup), `game/GameActivity` (game, `:game` process). Manifest theme `@android:style/Theme.Material.NoActionBar` (`app/src/main/AndroidManifest.xml:15`).
- **Component library / design system:** Material 3 themed by the "Console" style (`.ux/style.md`, ADR `.vibe/decisions/022-app-theme-tokens-and-focus.md`); shared pieces in `ui/` (`OmniRetroTheme`, `Palette`, `FocusRing`, `ScreenHeader`, `SettingsGroup`, `Rows`, `AppButton`, `StatusLine`, `SystemBars`, `ContentWidth`, `GameCover`, `SystemName`, `SliderRow`, `Busy`).
- **Styling approach:** theme tokens from `ui/Palette.kt` and `ui/OmniRetroTheme.kt` (colours, Lexend type scale, shapes), or from the theme the player chose (`theme/`, ADR 088); in-game touch buttons keep their own literals (`touch/ButtonLook.kt`, one look per console; PlayStation symbols in `touch/PlayStationSymbol.kt`).
- **UI state management:** Compose state (`remember`/`rememberSaveable`) fed by the application object and stores; no ViewModel.
- **Routing / navigation:** state-based, no NavHost: the open group of games and the settings in `home/LibraryScreen.kt`, which also swaps in the game page, save states, backups; console screen `opened` state `settings/SettingsScreen.kt:38-43`; pause sub-screens sealed `PauseScreen` (`game/PauseNavigation.kt`, `game/PausePanel.kt:95-107`); setup `enum SetupStep` (`settings/SetupActivity.kt:31,46`); `BackHandler` on each sub-screen.
- **i18n:** Android string resources, snake_case keys, `app/src/main/res/values/strings.xml` (English) and one `values-<language>/` folder for each of the nine other languages (ADR 079); one hardcoded label `game/TouchEditScreen.kt:491`.
- **UI testing:** none (no `app/src/androidTest`); screens are checked on the emulator.

## Design tokens

| Token family | Source file | Values / scale |
|---|---|---|
| Colors | `ui/Palette.kt` | light and dark palettes (`.ux/style.md` Palette table); touch button colors in `touch/ButtonLook.kt`; icon colors in `app/src/main/res/values/colors.xml` |
| Typography | `ui/OmniRetroTheme.kt` | Lexend (bundled, `res/font/`), scale 32/22/18/16/14/12 sp |
| Spacing | none (style.md scale 4/8/12/16/24/32/48) | literals per composable; shared `ROW_MIN_HEIGHT`, `MIN_TOUCH_TARGET`, `FOCUS_RING_ROOM` (`ui/Rows.kt`, `ui/FocusRing.kt`) |
| Radii / borders | `ui/OmniRetroTheme.kt` | shapes 12/16/24 dp; `outline` (≥ 3:1) for controls, `border` (decorative) on outlineVariant |
| Breakpoints | `ui/ContentWidth.kt` | `WIDE_WINDOW_DP = 600` (game page); the pause menu takes one to four columns by its width and the text size (`pauseColumns` in `game/PauseMenu.kt`); reading width 600 dp; a theme scales as a whole (`home/staging/StageScale.kt`), except Grid, whose columns follow the width |
| Motion | `ui/FocusRing.kt` | focus scale 1.04 in 120 ms, off when animations are off; springs for the light of the bedroom, the bands of Selection and the scrolling of the themes (none in Grid, where the scroll jumps), the pages of Magazine, and videos, off too |
| Theming (dark mode…) | `theme/`, `settings/Appearance.kt`, `ui/OmniRetroTheme.kt` | Classic with Light / Dark / Automatic (Automatic follows the phone), or a theme with its own settings; menus over a game in the look of the theme, else dark; no dynamic color |

## Screens / views

| Screen | Entry point (route / menu / panel) | Source | Purpose | Capture |
|---|---|---|---|---|
| Consoles — Classic | app launch | `home/GameGroups.kt` | Recent, Favorites and the consoles with their game counts | none |
| Games of a console — Classic | a console, Recent or Favorites | `home/GameGroups.kt`, `home/GameRows.kt` | list of games | none |
| Library — Grid (default) | app launch | `home/grid/GridGroups.kt`, `home/grid/ConsoleRow.kt`, `home/grid/GameGrid.kt` | the consoles in a row, the covers of the chosen one under it, the title of the chosen game; play, favorite, jump by letter | none |
| Consoles — The bedroom | app launch | `home/bedroom/ConsoleShelf.kt` | the consoles on a shelf, the chosen one lit; Open | none |
| Games of a console — The bedroom | the chosen console | `home/bedroom/GameShelf.kt`, `home/bedroom/GameStage.kt` | covers on shelves, the chosen game on its device; play, favorite, jump by letter | none |
| Consoles — Magazine | app launch | `home/magazine/ConsoleCovers.kt` | a cover per console, turned by a gesture or the directions; Leaf through | none |
| Games of a console — Magazine | the cover of a console | `home/magazine/ContentsPage.kt` | numbered list, cover and photo of the chosen game; play, favorite, jump by letter | none |
| Consoles — Selection | app launch | `home/selection/ConsoleSelection.kt` | the consoles in slanted bands, the chosen one wide | none |
| Games of a console — Selection | the chosen band | `home/selection/GameSelection.kt` | grid of covers, the chosen game large; Start, favorite, jump by letter | none |
| Cover search | Game page › Search for a cover | `home/CoverSearchScreen.kt` | suggested name to edit, Search, covers found in a grid (waiting, loaded, unavailable), searching, no result, problem | — |
| Settings | icon at the top of the library, or START | `settings/SettingsScreen.kt`, `settings/*Section.kt` | folders, resume, save write, orientation, fast forward, rewind, covers (with the ScreenScraper choice, its account dialog, the search of missing covers with its progress and Stop, a status line and a deletion row), consoles, ROM and BIOS folders, updates | `.ux/captures/baseline/settings-1.png`…`settings-5.png`, `.ux/captures/baseline/settings-landscape.png` |
| BIOS files | Settings › BIOS files | `settings/BiosScreen.kt` | one card per console, each file with its status; checking, found, missing (optional or required), wrong version, not prepared | — |
| Reports | Settings › Reports; the "View report" button of the crash message (`ReportPage`) | `settings/ReportsScreen.kt` | the performance and crash reports newest first, each row with its kind and date, empty state; a report opens its actions (share, save a copy, open an issue, delete with confirmation) above its text | — |
| Console screen | Settings › Systems › a console | `settings/ConsoleScreen.kt`, `settings/DisplaySection.kt`, `settings/CoreOptionsSection.kt`, `settings/TouchProfilesSection.kt` | per-console display, core options, touch profiles (each row chooses the default; its Edit button opens the touch controls editor) | `.ux/captures/baseline/console-screen.png`, `.ux/captures/baseline/console-screen-2.png` |
| Game page | long press a game › Game page | `home/GamePage.kt` | everything about one game: facts, Play, favorite, own settings (Display and Game options open their own page), saves, companion (its version, and a row that looks for a newer one or installs it), cover, tools; two columns in a wide landscape window | none |
| Save states screen | long press a game › Save states, or Game page | `home/SaveStatesScreen.kt` | view and delete states | none — needs a game with states |
| Save backups screen | Game page › Restore previous save | `home/SaveBackupsScreen.kt` | restore an older save | none — needs backups |
| Updates and DLC screen | Game page of a 3DS game › Updates and DLC | `home/AddOnsScreen.kt` | add, see and remove the update and DLC of a game | none — needs a 3DS game |
| Setup (3 steps) | first launch, or Settings › Set up again | `settings/SetupActivity.kt` | ROM, save and BIOS folders | `.ux/captures/baseline/setup.png` |
| Pause menu | Back during a game | `game/PausePanel.kt:94-246` | resume, states, display, options, touch, restart, quit | `.ux/captures/baseline/pause-menu.png` |
| Pause › slot grid | Save to slot / Load slot | `game/PausePanel.kt:267-366` | pick a slot | `.ux/captures/baseline/pause-slots.png` |
| Pause › Display | Display | `game/PausePanel.kt:548`, `settings/DisplayControls.kt` | picture settings over the game | `.ux/captures/baseline/pause-display.png` |
| Pause › Game options | Game options | `game/GameOptionsScreen.kt`, rows in `settings/GameOptionRows.kt` | per-game core options and display overrides (side bands included) | none |
| Pause › Touch profiles | Touch profile: X | `game/ProfileDialog.kt` | choose/manage touch profiles | none |
| Touch controls editor | Pause › Touch controls; Settings › Systems › a console › Edit on a touch profile (grey rectangles in place of the game; a message when Android refuses to turn the screen) | `game/TouchEditScreen.kt`, `settings/TouchEditorActivity.kt` | select, move (drag, arrows, TalkBack actions) and resize touch buttons; the toolbar folds into a bar (Collapse) | none |
| Save problem / error screen | automatic on a save or load error | `game/GameActivity.kt:2002` | explain and choose what to do | none — error path |

## Reusable components

| Component | Source | Used for | States / variants supported |
|---|---|---|---|
| `OmniRetroTheme` | `ui/OmniRetroTheme.kt` | every activity | light, dark, or the look of a theme |
| `GameCover` | `ui/GameCover.kt:28-55` | cards and rows | placeholder (initials on a hue), art loaded, art known missing, kept cover (the player's or fetched from ScreenScraper) |
| `FavoriteStar` | `home/GameRows.kt` | rows, the themes | on, off; colour of the star on a ground of its own |
| `GameRow` | `home/GameRows.kt` | Classic lists | default; long press opens Game menu |
| `Pill` / `DarkPill` | `home/bedroom/Pill.kt` | the bedroom | main action, other action |
| `LargestText` | `home/staging/LargestText.kt` | titles of Magazine and Selection | the largest of several sizes that holds |
| `SlantedTag` | `home/selection/Slants.kt` | Selection | bright slanted label |
| `CutOut` / `TapedPhoto` | `home/magazine/Print.kt` | Magazine | picture cut out in white; framed photo with tape |
| `SettingsButton` | `home/SettingsAccess.kt` | top of the library | icon of the app or of the theme |
| `GameMenu` | `home/GameMenu.kt:34` | long press on a game | bottom sheet of entries |
| `ChoiceDialog` | `settings/OptionChoices.kt:24` | core options, game options | radio list, Cancel |
| `ChoiceRow` | `settings/OptionChoices.kt:61` | picture filter, HD quality, aspect ratio, picture position (console Display, pause Display), Nintendo DS screens (console Display), brightness, settings of a theme, orientation, save writing, rewind and fast forward (Settings) | current value at the end of the row, or under the title for long values (`valueBelow`), opens `ChoiceDialog`; enabled/disabled |
| `Choice` | `settings/DisplayControls.kt:243` | radio rows | selected |
| `DisplayControls` | `settings/DisplayControls.kt:60` | console screen, pause Display | enabled/disabled HD quality, band width slider shown while side bands are on |
| `AppButton`, `ListRow` | `ui/AppButton.kt`, `ui/Rows.kt` | every button and list row | title on up to two lines, enabled, disabled (dimmed), a row without action only informs, busy (spinner, taps ignored, focus kept, announced "In progress") |
| `SymbolText` | `ui/SymbolText.kt` | gamepad screen rows, combination dialog, hidden buttons menu | a text, with a PlayStation symbol before it when the button has one; the symbol follows the text size and is not announced |
| `CompanionArea`, `UnfoldButton` | `companion/CompanionArea.kt` | the companion of a game, under its picture or beside it | a bar with its name folds it, a round-cornered 48 dp button shows it again; neither takes the gamepad focus; no bar on a television|
| `GameCoreOptionRows`, `GamePlayRows`, `GameDisplayRows` | `settings/GameOptionRows.kt` | the own settings of a game: pause Game options, game page | each row opens its dialog; a hidden row does not apply to the game |
| `BackButton` | `ui/ScreenHeader.kt` | `ScreenHeader`, game page | default |
| `Chip` | `game/Chip.kt` | rewind and fast forward indicators, on-screen measures | a label over the picture, takes no touch, optional text style |
| `BusyDialog` | `ui/Busy.kt` | copy of saves, config export and read | cannot be dismissed |
| `ConfigUnreachableGroup` | `settings/ConfigUnreachableGroup.kt` | console screen without the config folder | error line under the group title |
| `SliderRow` | `ui/SliderRow.kt` | touch editor size and opacity, side band width (console Display, pause Display, game options dialog) | enabled/disabled, stepped or continuous; says its name and value to TalkBack |

## Interaction patterns in use

- Settings change on tap, no Save button; switch rows are `toggleable` with an explanation line below (7 copies, e.g. `settings/ResumeSection.kt:30-43`).
- Destructive actions confirmed by `AlertDialog` in the library, by inline confirmation screens in the pause menu (`game/PausePanel.kt:326,387,405`).
- Long press on a game opens the Game menu; TalkBack gets it as a custom action (`home/GameRows.kt:53-67`).
- Gamepad and TV remote: every screen asks for a start focus (`ui/StartFocus.kt`); holding OK on a game opens its menu (item 019).
- Errors: plain text, error-colored text or Toasts (`game/GameOptionsScreen.kt:150,157`, `settings/DisplaySection.kt:51`).

## Known gaps

- Closed by item 056 (2026-12-08): literal overlay colours, hand-copied headers/rows, mixed row heights, missing focus indication, no light theme, gamepad unable to reach tabs/Settings/game menu.
- Hardcoded percent label `game/TouchEditScreen.kt` (backlog 058).
- Closed by item 057 (2026-12-23): empty messages during the first scan (F16), core options and display hidden without the config folder (F17), no busy state on a restore, the pause entries, Rescan and config import/export (F18, F29), no Retry on a failed save copy (F30).
- Closed by item 059 (2026-12-23): touch controls moved by dragging only (F19), sliders without a name or value for TalkBack (F22).
- Confirmations still drawn two ways: inline pages in the pause panel vs `AlertDialog` in the library (audit F15), now both themed.
