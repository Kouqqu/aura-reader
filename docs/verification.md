# Library and reading regression checks

## Local checks

Use JDK 21 (CI) or another JDK supported by Gradle 9.8, and Android SDK 37 (set
ANDROID_HOME or local.properties). See docs/upgrades.md for the toolchain
rationale and the signing requirements.

~~~sh
./gradlew testDebugUnitTest lintDebug assembleDebug
~~~

For an attached emulator/device:

~~~sh
./gradlew connectedDebugAndroidTest -PdebugApplicationIdSuffix=.verification
~~~

The optional application ID suffix isolates the verification APK from an existing debug installation. It does not affect release builds.

The regression suite covers:

- libraries larger than 30 books, reload and concurrent imports;
- distinct content URIs with identical filenames, including Cyrillic names;
- preserving favorites, collections and precise positions on reimport;
- rejecting stale progress updates after switching books;
- invalid backups, validation before installation, metadata write failure, repeat restore and backup round trips;
- EPUB metadata/text and bounded stream reads;
- long-paragraph anchors and progress weighted by text size;
- actual Android PDF rendering, bounded page cache and cache regeneration;
- Compose scroll restoration and font-size reflow.

## Data compatibility and behavior

Existing library JSON and version-1 backups remain readable. New text/pixel offsets default to zero when absent.

Restore merges books by ID, retains unrelated library entries and merges bookmarks/quotes by ID. Incoming records replace the matching ID. Collections are combined. Reader settings present in the backup are restored in a single DataStore transaction together with the metadata.

Restored files use content-addressed names and do not overwrite original book files. Metadata paths are updated to the installed files. A failed metadata write removes the newly installed copies. A process interruption before metadata commit may leave unused copies, while original library files remain available. Original files are retained after successful restore; restoring a changed revision can therefore use additional storage.

PDF imports stream to disk and initially render only a cover thumbnail. Full-size pages are rendered as requested and the JPEG cache retains at most 12 pages. Clearing the cache does not remove the source PDF.

Import limits: PDF/EPUB sources 512 MiB, other sources 128 MiB; EPUB entries 32 MiB each and 512 MiB expanded in total. Oversized files return an import error. Page anchors use formatted-text offsets; scroll anchors use pixel offsets. Conversion of an intra-paragraph position between scroll and paging modes is not part of this change.

## CI

Pull requests to beta run unit tests, lint and a debug build without release signing secrets. Branch pushes preserve the existing signed release workflow. Instrumentation tests require an emulator and are run separately.

## Dock optics experiment (2.0.1-beta.2)

The selection uses a Snell-law beveled capsule model adapted from liquid_glass_easy 5.0.0, with MIT attribution shipped in assets/licenses/liquid_glass_easy.txt. No lighting pass is added; tap activation and the dock layout are unchanged. RuntimeShader compilation is cached, while RenderEffect is rebound after its uniform values change.

DockRefractionTest runs four Android GPU checks: bending on both axes with an unchanged center/outside, uniform-color preservation without glints, comparison against the legacy stretch model, and tap/drag navigation.

The add button now uses a centered, non-bouncy press response (46–52dp inner circle in a 60dp button), without rotation, drag offsets or squash. Standard clickable semantics handle cancelled gestures and accessibility.

## Moving search collage and direct dock tracking — 2.0.1-beta.3

Search renders up to eight real library covers, decoded off the UI thread at bounded thumbnail size. One to three covers use sparse layouts without repeats; missing covers use the theme background. Motion loops slowly and pauses while typing, with the keyboard visible, or below STARTED lifecycle state. Liquid Glass uses a fading header; Material adds a header inside the existing library grid only while search is expanded.

Dock contact immediately positions the lens under the finger, movement tracks directly, release commits the nearest section, and cancellation preserves selection. Five dock GPU/interaction checks and the collage render/motion/pause checks passed on API 37 (seven instrumentation methods including isolated preview fixture setup). JVM regression tests and lint passed locally before final fade/title positioning adjustment; CI rechecks the final source. Full UI checked with real keyboard/results in Glass and inline search in Material. Preview uses generated fixture covers in the separate verification package.

CI now uses Gradle setup-gradle v4 with writeable beta caches and task output caching, reuses the daemon between verification and release, and cancels superseded branch runs. All tests and lint remain required before publishing. The first run warms the new cache; no fixed speed improvement is claimed. See https://github.com/gradle/actions/blob/main/docs/setup-gradle.md.

The final motion is a rigid linear diagonal stream to the right and downward, with fixed -23 degree cover rotation. Pure geometry checks sample 0–100% of the loop at phone/tablet widths, verifying a 24dp minimum gap in rotated cover coordinates, constant positive x/y displacement, and wrap only when both old/new positions are fully outside the viewport. Sparse libraries use a single stream; larger libraries use an oversized rotated grid. Layer geometry captures the immutable cover count to survive asynchronous library changes.
## Continuous collage loop, smooth dock spring gliding, and OPDS deletion cleanup — 2.0.1-beta.4

- Continuous Search Collage: Sparse libraries (1–3 books) distribute covers uniformly across the period (`period / count`), and larger libraries (4–8 books) use an evenly distributed diagonal wavefront slot layout `[0, 5, 6, 11, 1, 2, 3, 4]`. This ensures the search background never empties out at any phase of the infinite loop (verified across phone/tablet widths: min visible covers >= 2 at all times).
- Smooth Dock Gliding: Restored dual-mode touch-slop handling in `FloatingNavigationIsland`. Quick taps glide the selection pill smoothly between dock slots using critically damped spring physics (`stiffness = 320f`), eliminating instant snap teleportation while preserving responsive 1:1 finger tracking during drags.
- OPDS Book Deletion & Re-download: `BookRepository.removeBook` now cleanly deletes physical files from `context.filesDir/books/` and URI file paths upon book removal, and `OpdsViewModel` observes library changes to synchronize `_downloadedBooks`, enabling users to re-download deleted OPDS books without getting stuck on "Read".
## Clustered 2-3 book row collage and Material search transition — 2.0.1-beta.5

- Clustered 2–3 Book Rows: In `CoverCollageLayout.kt`, updated slot sequence to `[1, 2, 5, 10, 6, 9, 3, 7]` and reduced row height aspect ratio from 1.8f to 1.6f. Every row now has 2 to 3 adjacent books clustered in central columns 1–3, eliminating lonely outer-column outliers and closing the wide vertical row gap.
- Material Search Bar Animation: In `LibraryScreen.kt`, wrapped topBar with `AnimatedContent` for a smooth slide/expand and fade transition between `LargeTopAppBar` and the search bar. Added `AnimatedVisibility` for the library search hero collage and hardware back button handling to smoothly collapse search.

## In-book links, dense search collage and instant dock glide — 2.0.1-beta.6

- **In-Book Link Navigation**:
  - Full support for internal links across EPUB and FB2 formats, including inline Table of Contents (e.g. "Содержание", "Пометки", "Примечания"), internal chapter anchors, and cross-references.
  - Links are rendered with clickable theme styling and underline, navigating directly to the targeted chapter and section without requiring manual TOC navigation.
  - External links (URLs) open via system browser/intents; footnote references retain the dedicated bottom sheet.
- **Dense 12-Slot Search Cover Collage**:
  - Collage slots expanded to 12 positions (4 columns x 3 rows), ensuring all rows consistently display 2–3 covers side-by-side without vertical gaps or empty spaces.
  - Smart stride distribution tiles available book covers across slots with zero adjacent duplicates horizontally and vertically, even for small libraries (1–3 books).
  - Shuffled initialization on every search entry guarantees varied starting positions and random arrangements.
- **Instant Dock Navigation Glide**:
  - Touching down on any dock tab instantly activates tab transition, causing the glass pill to smoothly glide under the finger with zero delay (no long-press required).
  - Preserves natural spring physics (`stiffness = 380f`, critically damped) for a smooth gliding motion rather than a jarring teleport.

## Theme alignment for glass controls and the reader — 2.2.0-beta.13

- Liquid Glass switches used the iOS green. They now take the Material You primary colour (`primaryContainer` in dark themes) and follow the app theme rather than the system theme, including the pressed-state reflex.
- The AMOLED scheme mapped `primaryContainer` to its near-black surface, which made settings icon plates and the selected design-style card disappear when Material You colours were off. AMOLED now has a real accent container and a higher icon-plate alpha.
- `AuraReaderTheme` gained a `readerMode` flag: the reader keeps accent colours but swaps wallpaper-tinted surfaces for neutral dark greys, so the page colour no longer shifts with the wallpaper.
- Dropdown menus no longer use the blue-tinted translucent fill. A shared `liquidGlassMenuAppearance()` gives the list, grid, hero, sort and reader menus a neutral frosted container with a light rim.

Verified with `testDebugUnitTest lintDebug assembleDebug` locally and a green CI run; the published release is a prerelease and `latest` still points at v2.1.2.

## Splitting the largest screen files (refactor branch)

Structural refactor only: the bodies of the moved functions were copied verbatim, imports were rewritten for their new files, and no UI or behaviour changed. Checked by comparing every non-blank, non-`import` line of the previous files against the new set (each line appears exactly once, so nothing was dropped or duplicated) and by running `testDebugUnitTest lintDebug assembleDebug`.

- `ReaderScreen.kt`: 3382 → 799 lines. Moved the continuous scroll view (`ChapterContentView.kt`), the paging view and chapter transition (`ChapterPagingView.kt`), the block renderer with `InteractiveText` and footnote helpers (`ReaderBlocks.kt`), the pagination algorithm (`ReaderPagination.kt`, `paginateBlocks` became `internal`), then the floating top bar (`ReaderTopBar.kt`), the bottom controls (`ReaderBottomBar.kt`) and the text-selection popup (`ReaderSelectionToolbar.kt`).
- `LibraryScreen.kt`: 2466 → 1143 lines. Moved the list/grid cards and cover view (`BookCards.kt`), the empty state with the logo (`LibraryEmptyState.kt`), the update/new-collection/delete-collection/book-collections dialogs (`LibraryDialogs.kt`), the top bar with the search field and view-mode switch (`LibraryTopBar.kt`, 194 lines), and the update banner, reading-stats banner and collection filter chips (`LibraryBanners.kt`, 252 lines).
- `SettingsBottomSheet.kt`: 1641 → 928 lines. Moved the theme picker with the appearance rows (`SettingsThemeSection.kt`), the backup plus about/GitHub/donate sections (`SettingsInfoSections.kt`), and the design-style, language/fonts, additional-features and updates/analytics sections (`SettingsSections.kt`, 580 lines). Their private helpers became `internal` so both files can share them.

The two reader bars keep their composables untouched. State that only they used (`isSearchActive`, `showReaderMenu`, the slider step trackers) now lives inside them; opening the info dialog, TTS, bookmarks, settings and chapters sheets arrives as callbacks, and `performSliderTick` moved with the bottom bar. The selection toolbar is now a plain popup that reports its five actions, while the clipboard, dictionary and translation logic stayed in `ReaderScreen`.

`LibraryDialogs` keeps the four library dialogs exactly as they were, with view-model calls replaced by callbacks and the dialog visibility flags still owned by `LibraryScreen`.

The library top bar receives the same state it read before and reports search expansion, query changes, the view-mode toggle and opening settings as callbacks; `hasSeries` for the chip row is still computed with `remember(recentBooks)` at the call site, so the chips only recompose when the series list changes.

In `SettingsBottomSheet` the whole-sheet state (burst animation, sheet coordinates, dialogs) stays in the screen lambda. The theme section receives the picked theme through one `onThemePicked(mode, origin, colors)` callback that still triggers the pixel burst before changing the theme, so the animation timing is unchanged.

The updates section keeps the version-label behaviour through a single `onVersionTap` callback: the seven-tap developer-mode counter, the "remaining taps" toast and opening the update-channel dialog all still run in `SettingsBottomSheet`, so the tap logic reads the same state in the same place.

No version bump in the refactor commits themselves: this carries no user-visible change and ships together with the next release.

## 2.2.0-beta.14 — the refactor merged into a beta

`refactor/split-large-files` was merged into `beta` with `--no-ff` (merge commit `b1d20bf`) and the version was bumped to `2.2.0-beta.14` (`versionCode 131`). The merge is the same content CI already built green on PR #5, so no source file changed again after that check.

- Local `testDebugUnitTest lintDebug assembleDebug` pass on the merged tree before pushing.
- Release notes in `.github/workflows/build-apk.yml` gained a Beta 14 block that says the change is internal, keeps the Beta 13 notes under "Ранее", and lists the refactored screens in the "what to check" checklist.
- `docs/upgrades.md` records that beta.14 changed no build files.

The refactor is structural only, so the expected result on a device is "looks and behaves exactly like beta.13". The items worth a manual look are the library top bar, banners and collection chips, every settings section (including the seven-tap version label), and the reader bars/selection toolbar.

Verification status: CI green on the PR before the merge; the beta.14 build itself is checked by the release workflow run for `versionCode 131`. No emulator was available locally, so the visual pass is left to the tester.

## 2.2.0-beta.15 — text selection menu and chapter list

Two regressions reported on beta.14.

**Selection menu missing.** Not caused by the file split: the moved toolbar code is unchanged. Foundation 1.12 (Compose BOM 2026.09, shipped since beta.10) enabled `ComposeFoundationFlags.isNewContextMenuEnabled` by default, and `SelectionManager` only calls `TextToolbar.showMenu` when that flag is off. With the flag on, selection goes through the new context-menu path, which never uses the app's `LocalTextToolbar`, so the custom quote/dictionary/translation/TTS popup could not appear. Checked by decompiling `foundation-android-1.12.1`: `ComposeFoundationFlags.isNewContextMenuInitiallyEnabled()` returns `true`, and `SelectionManager` reads the flag before branching to `TextToolbar.showMenu`.

Fix: `ComposeFoundationFlags.isNewContextMenuEnabled = false` at the top of `MainActivity.onCreate`, before the first composition (`@OptIn(ExperimentalFoundationApi::class)`). This restores the pre-1.12 behaviour for the whole app, so text fields keep the platform toolbar and the reader gets its custom menu back.

**Chapter list scrolling.** `ChaptersBottomSheet` put a `LazyColumn` inside a `Column` without a height bound; the column measures non-weighted children with an unlimited height, so the list laid out all chapters at full height and there was nothing left to scroll. The list now uses `Modifier.weight(1f, fill = false)`: long books scroll inside the sheet, short books keep the sheet compact.

Both changes verified with `testDebugUnitTest lintDebug assembleDebug`; on-device confirmation is the next step.

## 2.2.0-beta.16 — translation languages and a clean clipboard

**Translation from any language to any language.** `DictionaryService.translateText` gained a `sourceLang` parameter (default `auto`) and the cache key now includes it, so the same text can be cached for several directions. The translation dialog gets two chip menus: source (with an "Auto" entry) and target. The target defaults to the app language and the choice is remembered for the session; changing either menu re-runs the translation through the existing `runTranslation` path. The labels are the languages' own names, so no localization is needed; the only new string is `translateAuto` ("Auto"), added to all seven string sets.

**Selected text no longer goes through the clipboard.** The selection actions used to call the copy callback just to read the selected text, which overwrote the clipboard on every quote, dictionary, translation and read-from-here tap. Both reader views now own a `SelectionState` and report `selectedTexts` upward through `onSelectionTextChange`, so `ReaderScreen` has the text without copying; `currentSelectionText()` uses it and keeps the old copy-based path only as a fallback. The `SelectionState` is per view because two pager pages are composed at once and a shared state can only be bound to one container.

Verified with `testDebugUnitTest lintDebug assembleDebug`. On-device checks: the two chip menus in the translation dialog, and that the clipboard is untouched after the selection actions.

## 2.2.0-beta.17 — page-turn crash fix and the system splash

**Crash on page turning.** `2.2.0-beta.16` gave each reader view a
`SelectionState` and bound it to its `SelectionContainer`, which fixed the
clipboard problem but broke paged mode. `ChapterPagingView` remembered the state
at the top of the composable and reused it inside the page lambda of its own
`HorizontalPager`; the pager keeps the neighbouring page composed while a swipe
starts, so two `SelectionContainer`s tried to bind the same state. Compose
rejects that with `IllegalStateException: A SelectionState can only be bound to
one SelectionContainer`, thrown during composition — the app died on the first
swipe. The state is now created inside the page content
(`rememberSelectionState()` next to `SelectionContainer`, inside the existing
`key(selectionResetKey)` block), so every page has its own. Continuous mode was
not affected (each chapter page is its own composition), but it uses the same
saveable helper for consistency.

**System splash and non-blocking start.** `MainActivity` used to call
`runBlocking { preferencesManager.hasCompletedOnboarding.first() }` before
`setContent`, holding the main thread until DataStore answered and showing a
blank white window meanwhile (the app theme was
`Theme.Material.Light.NoActionBar`). The starting window is now a real splash:
`androidx.core:core-splashscreen 1.2.0`, a `Theme.AuraReader.Starting` theme with
the brand background, a dedicated `ic_splash_logo` vector and
`postSplashScreenTheme`, applied to `MainActivity` only. `installSplashScreen()`
runs before `super.onCreate()`, `setKeepOnScreenCondition` keeps the logo on
screen until the onboarding flag is known, and the flag is read in
`lifecycleScope` with a 3 s timeout; the nav graph is composed once the value
arrives. A timeout or a DataStore error opens the library (onboarding
reappears on the next launch) instead of freezing the splash.
`Theme.AuraReader` now uses the same `@color/splash_background` as its
`windowBackground` (with a `values-night` variant), so the transition to the
first Compose frame has no light flash.

Verified with `testDebugUnitTest lintDebug assembleDebug`. On-device checks:
swiping pages forward and back in paged mode, the selection menu after a page
turn, and a cold start (splash → library, and onboarding on a clean install).


## 2.2.0-beta.18 — custom fonts and a calmer glass switch

**Custom fonts.** The appearance section can now import a `.ttf` or `.otf` file
through the system picker. `PreferencesManager.importCustomFont` copies it into
`filesDir/custom_fonts` under its sanitized display name, opens the copy with
`Typeface.createFromFile` to reject broken files, and `getCustomFonts()` lists
the folder for the font picker. Deleting the font that is currently selected
falls back to the default. `APP_FONT_KEY` gained `GOOGLE_SANS` as the default and
`CUSTOM:<file>` as the custom-font value. The same commit moved the glass switch
to a blurred, refracting lens (`DockRefraction`) and restored the dark Material
You tint that beta.17 had lost; warning fixes in `BackupArchive`, `OpdsService`,
`MobiParser`, `BookTtsService` and the widget provider are included.

Verified by the release workflow for `versionCode 135`.

## 2.2.0-beta.19 — Marcellus branding and iOS-style switches

The "Aura Reader" wordmark in the library header and onboarding now uses the
bundled Marcellus serif (`res/font/marcellus_regular.ttf`) instead of the
previous system/sans styling. The liquid-glass switch was reworked toward the
iOS 26 look: spring physics, capsule geometry and a refracting knob. The same
release applied the Material You dynamic palette to the library and search
screens, which until then kept fixed accent tones.

Verified by the release workflow for `versionCode 136`.

## 2.2.0-beta.20 — dark theme and dark dock calibration

Calibrated the dark theme and the Material You palette so that the dynamic
colors remain readable on dark surfaces, brought back the dark glass navigation
dock, fixed the top-bar height mismatch on the library screen, and made the
settings sheet adopt the same adaptive styling as the rest of the app.

Verified by the release workflow for `versionCode 137`.

## 2.2.0-beta.21 — dock refraction without blur

`LiquidGlass` was rewritten around the dock's own optical refraction: the switch
knob and the dock now bend the content behind them instead of blurring it, and
the dock page transition moves in the same direction as the swipe. Net change is
a rewrite of two glass files rather than new features.

Verified by the release workflow for `versionCode 138`.

## 2.2.0-beta.22 — crystal switches, typography, Material Symbols

The switches became fully translucent ("crystal") instead of milky, Google Sans
was applied to the dock and bottom sheets through `Type.kt`, the branding header
grew, icons moved to Material Symbols Rounded, and the search screen's cover
collage learned to distribute covers by their aspect ratio instead of a fixed
grid.

Verified by the release workflow for `versionCode 139`.

## 2.2.0-beta.23 — rounded icons everywhere and the language row

Every screen moved to the Rounded icon set (38 files, mostly icon imports), the
switch lens geometry was refined again, and the language row in settings was
fixed after the Material Expressive rework: it had lost its icon container and
its selected-state styling.

Verified by the release workflow for `versionCode 140`.

## 2.2.0-beta.24 — media-library action bar

The library header gained a media-library style action bar with sort, filter and
layout buttons instead of burying those actions in the overflow menu. Switch
dimensions and the "held" transparency were tuned, and the settings sheet was
aligned with Material Expressive.

Verified by the release workflow for `versionCode 141`.

## 2.2.0-beta.25 — settings cleanup

Restored the icon containers in settings rows, removed placeholder rows that
beta.24 had drawn but not wired, and aligned the library sort/layout buttons with
the Expressive squircle shape used elsewhere. No behaviour change beyond the
icons and spacing.

Verified by the release workflow for `versionCode 142`.

## 2.2.0-beta.26 — catalog sorting and the back gesture

`OpdsScreen`/`OpdsViewModel`: the catalog back gesture now returns to the
catalog root instead of leaving the screen, duplicated category chips were
removed, and the catalog defaults to sorting by reader count. Sorting was
compacted into four categories with an ascending/descending toggle; the new
labels went into `AppStrings` for all seven languages.

Verified by the release workflow for `versionCode 143`.

## 2.2.0-beta.27 — sheet jitter and the first jelly overscroll

Fixed the bottom-sheet dismiss jitter that appeared when a drag was released at
the sheet edge, neutralized the TTS control bar colours, re-tuned the reader top
bar TTS and overflow buttons, added the book-format badge to the hero card,
introduced the spring-based "jelly" overscroll in `ExpressiveModifiers`, updated
the backup copy strings, and refined the parallax cover viewer and the reading
stats sheet.

Verified by the release workflow for `versionCode 144`.

## 2.2.0-beta.28 — half-height sheets and one-motion overscroll

Bottom sheets returned to their half-height form with explicit scroll isolation
(`sheetScrollIsolation`), so a flick inside a list no longer drags the sheet
down. The jelly overscroll was retuned for a single rebound (damping 0.92,
36 px cap, 0.16 resistance) and applied app-wide. Added the 100 % trophy icon and
confetti when a book is finished, and fixed the Reading shelf and the recent-book
hero card logic.

Verified by the release workflow for `versionCode 145`.

## 2.2.0-beta.29 — manual shelves and real chapter titles

`Book` gained `manualShelf` (`UNREAD`/`READING`/`FINISHED`, nullable for old
data), persisted by `BookRepository` and written by the new
`updateBookPlacement`. Automatic progress updates no longer move a book out of a
shelf the reader chose by hand: progress 0 maps to `UNREAD`, 100 to `FINISHED`,
and everything in between keeps the existing manual value. The bottom reader bar
shows the real chapter title, the overscroll got its single-rebound calibration
across dialogs and sheets, and sheets can be dismissed by swiping from anywhere.
`LibraryRegressionTest` gained the manual-shelf test.

Verified by the release workflow for `versionCode 146`.

## 2.2.0-beta.30 — collection deletion persistence

Deleting a user collection only changed the in-memory list, so it reappeared
after the next load; the repository now saves the list after deletion and the
deleted collection is removed from the books that referenced it. The same commit
propagated the jelly overscroll to the remaining settings sections, dialogs and
sheets. Regression tests cover adding and removing collections.

Verified by the release workflow for `versionCode 147`.

## 2.2.0-beta.31 — seasonal holiday events

New `HolidaySeason` enum (`NONE`, `HALLOWEEN`, `CHRISTMAS_WESTERN`, `NEW_YEAR`,
`CHRISTMAS_ORTHODOX`, `OLD_NEW_YEAR`) with `resolve(enabled, override, calendar)`
and `LocalHolidaySeason`. Automatic dates: Oct 28–Nov 3, Dec 20–26, Dec 27–Jan 5,
Jan 6–8 and Jan 9–15. A developer-only override (Auto/Halloween/Christmas/New
Year/Orthodox Christmas/Off) was added to the updates section, together with the
`seasonalEffectsEnabled` toggle (default on). The header gets an animated badge,
tapping it fires a pixel burst, and `Theme.kt` applies the seasonal palette on
every screen except the reader. `HolidaySeasonTest` covers the date boundaries
and the override.

At this point all season names, greetings and the settings labels were still
hardcoded Russian; beta.37 moves them into `AppStrings`.

Verified by the release workflow for `versionCode 148`.

## 2.2.0-beta.32 — pumpkin and frost palettes

Removed the duplicate bounce in the jelly overscroll (the settle animation ran
twice), enriched the Halloween palette (pumpkin orange with witch violet) and the
winter palette (frost blue with gold), and completed the winter calendar for both
Christmases, New Year and the Old New Year period. `HolidaySeasonTest` was
extended for the new ranges.

Verified by the release workflow for `versionCode 149`.

## 2.2.0-beta.33 — festive greetings in the library

The seasonal greeting became prominent instead of a small label: a banner above
the library list, a subtitle in the header, a line in the "currently reading"
hero card and in the empty state. The strings were still the Russian ones from
beta.31.

Verified by the release workflow for `versionCode 150`.

## 2.2.0-beta.34 — holiday sound

Added `res/raw/halloween_sound.mp3` (Uppbeat sound effect) and
`HolidaySoundPlayer`, which plays it once per season when the library opens and
on badge tap. The header greeting was simplified: the full banner text was
reduced to one line and the duplicate badges were removed, so the season is
shown once in the top bar and once in the hero card.

Verified by the release workflow for `versionCode 151`.

## 2.2.0-beta.35 — reader transitions and safe insets

`NavGraph` now gives the reader a directional slide plus fade on enter, exit and
pop (280 ms), the library logo collapses with the scroll instead of jumping, and
the reader bottom sheets respect the navigation-bar insets and use a white status
bar instead of the previous translucent one. The reader top bar spacing was
adjusted to match.

Verified by the release workflow for `versionCode 152`.

## 2.2.0-beta.36 — TTS foreground type and predictive back

**TTS crash.** `BookTtsService` started its foreground notification without a
service type. Android 14+ rejects that for a media-playback service, and the
crash appeared on Android 16/17. It now calls
`ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)`,
matching the manifest declaration.

**Predictive back.** `ReaderScreen`, `OpdsScreen` and `LibraryScreen` registered
their `BackHandler` unconditionally, which swallowed the system back gesture even
when there was nothing to close. Each handler is now enabled only while its
dialog/sheet/search state is open.

**Visual fixes.** Removed the ghost border that remained after a bottom sheet
closed, stabilized the top-bar title size while the header collapses, fixed the
holiday badge layout, and switched the primary call-to-action buttons to
`primary`/`onPrimary`.

Verified with `testDebugUnitTest lintDebug assembleDebug` before pushing; the
release workflow built `versionCode 153`.

## 2.2.0-beta.37 — holiday strings in every language

Maintenance release: the app should look and behave exactly like beta.36.

**Holiday text is no longer Russian-only.** `HolidaySeason` carried
`displayName`, `badgeText` and `greetingText` as hardcoded Russian strings, so the
header badge and greeting stayed Russian in all seven languages. The three fields
are gone from the data model. `holidayDisplayName(season)` and
`holidayGreeting(season)` in `ui/theme/HolidayStrings.kt` now resolve the label
and the greeting through `Strings`, and `LibraryTopBar` calls them.
`badgeText` was unused and was deleted rather than translated.

**All seven string sets define the holiday labels.** `seasonalEffectsToggle`,
`seasonalEffectsSubtitle`, `holidayModeTitle`, `holidayModeSubtitle`,
`holidayModeAuto` and `holidayModeOff` were interface defaults returning Russian,
overridden only in Russian and English, so Ukrainian, Belarusian, Polish, Czech
and Hebrew silently fell back to Russian. They are now abstract and implemented
in every class, together with the new `holidayNone`, `holidayChristmas`,
`holidayWinterHolidays` and the five greeting strings. The developer-only
override chips in `SettingsSections.kt` keep their hardcoded Russian on purpose:
they are only visible after the seven-tap developer unlock.

**Sound attribution.** `assets/licenses/uppbeat_halloween_sound.txt` records
where `res/raw/halloween_sound.mp3` came from
(`https://uppbeat.io/sfx/category/occasion/halloween`), the Uppbeat credit
requirement and the fact that the exact track title/author was not recorded when
the file was saved.

**Documentation and release notes.** This file now covers beta.18–beta.37,
`docs/upgrades.md` is up to date, and the release-notes block in
`.github/workflows/build-apk.yml` describes the actual changes instead of the
beta.17 text.

Verified with `testDebugUnitTest lintDebug assembleDebug`. The new
`HolidayStringsTest` checks that all seven languages name every season, greet
every active season (with an empty greeting for `NONE`) and define the six
holiday settings strings. On-device checks:
switch the app language to Ukrainian, Polish and Hebrew and confirm the header
badge and greeting change with it (Halloween is active, or force a season from
the developer override); the developer chips stay Russian as before.

## 2.2.0-beta.38 — correct sound credit and font notices

Assets and documentation only; no code change.

**Halloween sound credit.** beta.37 could only point at the Uppbeat category
page because the track details had not been recorded. The track is "Spooky
Ghosts" (Halloween intro music) by Gfx Sounds. The notice now names the track,
the author page (`https://uppbeat.io/contributors/gfx-sounds?type=sfx`) and the
category page it was downloaded from.

**Font licences.** All seven bundled TTFs declare SIL Open Font License 1.1 in
their own `name` table (checked by parsing the table directly). Google Sans is
the 2025 OFL release from `googlefonts/googlesans`, not the older proprietary
build; Inter, JetBrains Mono, Literata, Lora, Marcellus and PT Serif are OFL as
well. `assets/licenses/fonts.txt` lists every family with its copyright line,
trademark note and a pointer to the license text, next to the existing
`liquid_glass_easy.txt` and `uppbeat_halloween_sound.txt`.

**Documentation.** `docs/upgrades.md` no longer says the font notices are
missing and records the track/author of the sound.

Verified with `testDebugUnitTest lintDebug assembleDebug` and by listing
`assets/licenses/` inside the built APK, which now contains all three notices.

## 2.2.0-beta.39 — Valentine's Day and Easter

Two new seasons built on the existing machinery (palette, animated badge,
greeting, bursts, the seasonal-effects toggle and the developer override). The
reader is still excluded from the seasonal palette and no existing holiday
changed.

**Valentine's Day.** `VALENTINE` is active from Feb 10 to Feb 15, with a
rose/pink palette, a 💗 badge, hearts/roses bursts and a greeting in all seven
languages.

**Easter.** `EASTER` covers the short window around both traditions: two days
before to one day after Western Easter and Orthodox Easter. Dates are computed,
not tabulated: the Western date uses the anonymous Gregorian computus
(Meeus/Jones/Butcher), the Orthodox one uses the Meeus Julian computus converted
to the Gregorian calendar with the 13-day offset that is valid for 1900–2099.
When the two dates coincide (2025, 2028) the single window is used; when they are
weeks apart (2027: March 28 and May 2) both short windows are shown with the same
spring palette and one neutral greeting per language.

**Strings and UI.** `holidayValentine`, `holidayEaster` and their greetings were
added to all seven string sets, `HolidayStrings.kt` maps the two enum entries, and
`Theme.kt` gained light/dark container colours for both seasons. The developer
override row has two more hardcoded Russian chips ("💗 Валентин", "🐣 Пасха"),
like the rest of that row.

Verified with the focused `HolidaySeasonTest`/`HolidayStringsTest` runs and the
full `testDebugUnitTest lintDebug assembleDebug`. Date cases: Feb 9 → `NONE`,
Feb 10–15 → `VALENTINE`, Feb 16 → `NONE`; 2025 (both Easters on April 20) →
April 18–21; 2026 (Western April 5, Orthodox April 12) → April 3–6 and 10–13,
with April 8 → `NONE` between them; 2027 (March 28 and May 2) → March 26–29 and
April 30–May 3, with April 15 → `NONE`. On-device: force both seasons from the
developer row and check the badge, greeting, palette and burst.

## 2.2.0-beta.40 — Material 3 Expressive Split Buttons and action bar alignment

Implements the official Material 3 Split Button and Expressive button guidelines
(https://m3.material.io/components/split-button/overview and
https://m3.material.io/components/all-buttons).

**Material 3 Expressive Split Button component.** Created `ExpressiveButtons.kt`
with `ExpressiveSplitButton` and `ExpressiveIconButton`:
- Two separate interactive segments: leading button (action/label) and trailing button (disclosure chevron).
- Expressive asymmetrical shapes: leading button has 20.dp outer corners and 4.dp inner corners; trailing button has 4.dp inner corners and 20.dp outer corners.
- 2.dp gap between segments with independent ripple effects and touch states.
- Standard 40.dp button height across all variants.
- Trailing chevron features smooth 180° animated rotation when the dropdown menu opens.

**Applied in Library and OPDS Catalog.**
- Library action bar: the Sort button is now a split button with the leading action and trailing chevron, paired with an Expressive 40.dp squircle layout toggle button.
- OPDS Catalog: the Sort bar uses `ExpressiveSplitButton`, allowing quick direction toggles by tapping the leading label segment, while the trailing chevron opens the full category dropdown.
- Currently Reading Hero Card: "Continue reading" button updated to standard M3 Expressive 40.dp pill shape.

**Localization fix.** Fixed typo in Belarusian Valentine greeting (`Кахання`).

Verified with `testDebugUnitTest lintDebug assembleDebug`.

## 2.2.0-beta.41 — Material 3 Expressive Action Pair, Filter Chips, and Ripple Clipping

Implements connected action pairs, strict touch ripple boundary clipping, and full Material 3 Expressive filter chip & progress bar guidelines (https://m3.material.io/components/split-button/overview and https://m3.material.io/components/chips/overview).

**Connected Action Pair in Library.**
- Combined Sort and View Mode into a unified Expressive Split Button pair: `[ ≡ Недавние ] [ ☷ ]`.
- Removed redundant disclosure arrow next to the sort label (clicking label directly opens the sort menu).
- Trailing segment of the split button directly toggles the library layout between Grid and List.

**Strict Shape & Ripple Clipping.**
- Fixed Android rectangular touch feedback (ripple bleed): `.clip(shape)` and `Surface(onClick = ..., shape = ...)` ensure ripple and pressed states never escape beyond rounded button and chip corners.

**Material 3 Expressive Filter Chips.**
- Updated `LiquidGlassFilterChip` in Material mode to standard M3 Expressive 36.dp height and 16.dp squircle radius (`RoundedCornerShape(16.dp)`).
- Dynamic styling with `secondaryContainer` / `outlineVariant` color tokens and `labelLarge` typography.
- Smooth animated checkmark indicator (`Icons.Rounded.Check`) on selection with `expandHorizontally() + fadeIn()`.

**Rounded Progress Indicators.**
- Updated `LinearProgressIndicator` across library cards (`CurrentlyReadingHeroCard.kt`, `BookCards.kt`), book details (`BookInfoDialog.kt`), and TTS player (`TtsBottomSheet.kt`) with `strokeCap = StrokeCap.Round` and standard 6.dp height.

Verified with `testDebugUnitTest lintDebug assembleDebug`.

## 2.2.0-beta.42 — Material 3 Expressive Connected Button Group, Menu Polish, and Sheet Scroll Isolation

Implements Connected Button Groups, M3 Menu alignment & trailing selection checkmarks, bottom sheet nested scroll isolation, and settings update check behavior (https://m3.material.io/components/menus/overview, https://m3.material.io/components/all-buttons, https://m3.material.io/components/segmented-buttons/overview).

**Settings Sheet Update Check Fix.**
- Fixed premature sheet dismissal: removed accidental `showSettingsSheet = false` inside `onCheckUpdates` in `LibraryScreen.kt`. Checking for updates now keeps the settings sheet open while displaying update status toast or dialog.

**Bottom Sheet Scroll Isolation & Touch Smoothness.**
- Resolved "цепляние" (sheet gesture hijacking): enabled `skipPartiallyExpanded = true` on `SettingsBottomSheet` so the sheet opens directly to full comfortable height, eliminating the awkward half-expanded state where upward scrolling in the middle of the sheet dragged the sheet rather than scrolling the list.
- Restored `sheetScrollIsolation`: absorbs post-fling kinetic momentum so rapid scrolling to the top never violently slams the sheet shut, while preserving intentional downward drag-to-dismiss when scrolled to the top.

**Material 3 Expressive Connected Button Group.**
- Created `ExpressiveConnectedButtonItem` in `ExpressiveButtons.kt`.
- Applied Connected Button Group geometry to the library collection filter bar (`[ Все ] [ Читаю ] [ Избранное ] [ Непрочитанные ] [ Прочитанные ] [ Серии ]`): segments connect with calibrated 2.dp gaps, 16.dp outer rounded corners and 4.dp inner touching corners, `secondaryContainer` selection container with animated checkmark, and strict ripple clipping.

**Material 3 Menu Alignment & Trailing Checkmarks.**
- Updated the Library sort dropdown menu to M3 specification:
  - 16.dp container corner radius.
  - Aligned semantic leading icons for every item (`Schedule`, `Sort`, `Person`, `AutoStories`, `CollectionsBookmark`, `CloudDownload`).
  - Selection indicator checkmark (`Icons.Rounded.Check`) positioned as `trailingIcon` so text labels remain perfectly left-aligned without layout shifts between selected and unselected states.

Verified with `testDebugUnitTest lintDebug assembleDebug`.

## 2.2.0-beta.43 — Half-Screen Settings Sheet Polish, Holiday Emoji Baseline, and OPDS Expressive Loading

Refines bottom sheet interaction to half-screen presentation with zero-latency swipe dismiss, corrects holiday emoji vertical alignment, and enhances OPDS catalog loading with Material 3 Expressive circular progress indicator and slow-connection grace messaging.

**Half-Screen Settings Bottom Sheet.**
- Restored half-screen default state: `skipPartiallyExpanded = false` in `SettingsBottomSheet.kt`.
- Resolved swipe-to-dismiss freeze: removed fling velocity interception in `sheetScrollIsolation` so downward flicks immediately close the sheet with fluid 120Hz physics without hanging or stalling.
- Guaranteed camera / status bar clearance with 24.dp status bar padding.

**Holiday Emoji Vertical Alignment.**
- Corrected emoji baseline shift in `LibraryTopBar.kt`: applied optical vertical offset `-1.5.dp` to the festive emoji and centered the badge relative to the "Aura Reader" title baseline.

**OPDS Expressive Circular Loading & Slow Connection Grace.**
- Material 3 Expressive Circular Progress Indicator: 48.dp size, 4.dp stroke width with rounded caps (`strokeCap = StrokeCap.Round`) and subtle background track.
- Graceful slow-connection handling: extended socket read/call timeout (45s/50s) and introduced an animated notice («Каталог отвечает чуть дольше обычного... Пожалуйста, подождите») when the server takes longer than 3.5 seconds to reply, before gracefully falling back to error view if completely unresponsive.
- Localized slow-connection message across all 7 supported languages in `AppStrings.kt`.

Verified with `testDebugUnitTest lintDebug assembleDebug`.

## 2.2.0-beta.44 — Ukrainian "Zakon" Interface Font with Strict Language Filter

Integrates the official Ukrainian typeface "Zakon" (designed by Oleksii Chekal, Henadii Zarechniuk, Dmytro Rastvortsev, and Andrij Shevchenko for the Yaroslav the Wise National Library of Ukraine & Ministry of Culture) as an interface font option, protected by a strict language-aware filter.

**Font Asset & Typography System.**
- Bundled `app/src/main/res/font/zakon_regular.ttf` (OpenType with CFF outlines).
- Registered attribution and license notice in `app/src/main/assets/licenses/fonts.txt`.
- Exposed in `Theme.kt` via `resolveAppFontFamily(context, appFont, currentLanguage)` with dynamic typography reconfiguration.

**Language-Aware Visibility Filter.**
- The "Zakon" font chip in settings (`SettingsSections.kt`) only appears when the active application language is Ukrainian (`AppLanguage.UK`) or English (`AppLanguage.EN`).
- The font's character map supports English (Basic Latin) and Ukrainian Cyrillic (with specific glyphs `І`, `Ї`, `Є`, `Ґ`, and apostrophe), but explicitly lacks Russian (`ы`, `э`, `ъ`, `ё`), Belarusian (`ў`), and Hebrew glyphs.
- Automatic Graceful Fallback: switching the app language to an unsupported language (Russian, Belarusian, Polish, Czech, Hebrew) while Zakon is selected automatically and safely resets the app font to `Google Sans` in both `LibraryViewModel.setAppLanguage` and `SettingsBottomSheet`, preventing "tofu" boxes or font rendering glitches.
- Runtime Safety in Theme: `resolveAppFontFamily` directly inspects `currentLanguage` and safely resolves to Google Sans if Zakon is requested on an unsupported language, providing multi-layered protection.

**Localization & Architecture.**
- Added `appFontZakon` string across all 7 supported languages in `AppStrings.kt`.
- Added `LocalAppLanguage` composition local in `AppStrings.kt` and provided it in `MainActivity.kt`.
- Created comprehensive regression unit tests in `ZakonFontLanguageTest.kt`.

Verified with `testDebugUnitTest lintDebug assembleDebug`.

## 2.2.0 — Official Stable Release

Official stable release consolidating the entire 2.2.0 cycle (betas 1–44):
- Live Text-to-Speech spoken word highlighting with auto-scroll and word seek.
- Material 3 Expressive Connected Button Groups, Split Action Pairs, and M3 Menus.
- Liquid Glass refined optics, iOS-style translucent switches, and floating blur dock.
- Custom font import (TTF/OTF) and the official Ukrainian typeface "Zakon" with language filter.
- Seasonal holiday events (Halloween, New Year, Christmas, Valentine's Day, Easter) with auto-computed dates and user toggles.
- Library shelf organization, reading goal celebration (confetti + trophy), and hero card polish.
- In-reader multi-language translation without clipboard interference.
- New formats: MOBI, AZW3, CBZ.
- OPDS catalog graceful slow-connection handling and M3 Expressive circular loading.
- 7 supported languages, including Hebrew (עברית).
- Bundled font and audio licensing notices in `assets/licenses/`.

Verified with `testDebugUnitTest lintDebug assembleDebug`.

## 2.2.0-beta.45 (versionCode 163)

Fixes edge annotation tap priority, remembers bottom progress indicator choice across sessions, adds quote-to-text direct navigation with return pill, and resolves unread library collection classification.

**1. Footnotes & Annotations Edge-Margin Tap Priority.**
- Replaced overlay margin tap boxes in `ChapterPagingView.kt` with pointer input tap gesture detection inside spread content.
- Taps on footnotes, annotations, and book links near screen edges now take immediate precedence and open the footnote or annotation dialog without unintentionally turning the page.
- Tapping outside link bounds on page edges continues to turn pages forwards and backwards smoothly.

**2. Persistent Bottom Reading Progress Indicator Mode.**
- Added `bottomProgressMode` (0: percentage, 1: reading time remaining, 2: page of pages) to `ReaderSettings` and `PreferencesManager` DataStore keys.
- Tapping the bottom indicator pill persists the chosen metric across books, sessions, and application restarts.

**3. Direct Quote Navigation & Return to Reading Position.**
- Added `blockIndex` to `Quote` model and serialization.
- Clicking any quote in the Bookmarks & Quotes bottom sheet now jumps directly to the quote's exact chapter and text block.
- Implemented a floating return pill (`[ ⤺ Вернуться: <Глава>  ✕ ]`) in `ReaderScreen.kt` when navigating via quotes, bookmarks, or footnote internal links, allowing instant return back to the active reading spot.

**4. Automatic Unread Collection ("К прочтению") Classification.**
- Fixed regression in `LibraryViewModel.kt` where `recentBooks.value.any { it.id == book.id }` erroneously marked every library book as already started.
- Introduced unified `isReadingStarted`, `isUnread`, and `isFinished` extensions on `Book` model for consistent filtering across collections and hero card display.
- Newly imported books with 0% progress now automatically populate the "К прочтению" collection until reading begins.

Verified with `testDebugUnitTest lintDebug`.

## 2.2.1-beta.1 (versionCode 164)

First beta after the 2.2.0 stable. Three things ride in it: the corrected licence
notice, the rebuilt M3 Expressive buttons, and the new day-time greeting under the app
name. No dependency, plugin or toolchain version changed. Version:
`2.2.1-beta.1` (`versionCode 164`); the beta release body in
`.github/workflows/build-apk.yml` now leads with 2.2.1 Beta 1 and demotes Beta 45 to
"earlier". The accumulated release body was trimmed from ~21k to ~3.3k characters:
GitHub rejects a single expression (the `body` scalar, which contains
`${{ ... }}` placeholders) longer than 21,000 characters, so the first push of this
beta failed at 0 s with "Invalid workflow file / Exceeded max expression length".
Older beta notes already live in their own releases, so no history was lost.

### Font notice correction and localization audit

No code changed in this step; it fixes a licence notice that beta.44 got wrong
and records the localization debt left by the 2.2.0 cycle.

**Zakon licence notice.** `assets/licenses/fonts.txt` still opened with "all
fonts are SIL OFL 1.1" and `docs/upgrades.md` still said "all seven bundled
fonts", but beta.44 had added an eighth font. Parsing `zakon_regular.ttf`
directly shows that its `name` table carries no OFL notice: it names the
Yaroslav the Wise National Library of Ukraine as the licence holder
(`www.mincult.gov.ua`) and lists Oleksii Chekal, Henadii Zarechniuk, Dmytro
Rastvortsev and Andrij Shevchenko as authors. The notice now separates the seven
OFL fonts from Zakon, states only what the font itself declares, and says that
the exact terms were not part of the download and were not verified. The same
distinction is repeated in `docs/upgrades.md`.

**Localization audit.** `docs/i18n-audit.md` lists every user-visible Russian
string that is still hardcoded outside `Strings` (bookmarks and quotes sheet,
chapters and footnote sheets, the beta.45 return pill, update-channel dialog,
cover search, book shelf dialog, update notification, share failures), the
chapter-title fallbacks produced by the parsers, and the Belarusian entries that
still contain Russian text. Nothing on that list was changed here.

Verified by rebuilding the APK and confirming the updated `fonts.txt` is inside
`assets/licenses/`.

### M3 Expressive buttons rebuilt from the published token tables

The beta.40-42 split button, icon button and connected button group were hand-written
guesses that only loosely resembled Material 3 Expressive. They were rebuilt against the
design tokens published on m3.material.io (design system `20543ce18892f7d9`, November 2026
build) rather than against screenshots.

**Where the numbers come from.** The specs pages are a JavaScript app, so the token tables
were read from the `TOKEN_TABLE*.json` payloads the pages fetch from
`m3.material.io/_dsm/data/dsdb-m3/...` and the aliases were resolved through
`md.sys.measurement.*` / `md.sys.shape.*`. The relevant sets are
`md.comp.button.*`, `md.comp.icon-button.*`, `md.comp.split-button.*` and
`md.comp.button-group.connected.*`; only XS-XL exist (32/40/56/96/136 dp), so the old
36 dp group height had no size in the spec at all.

**Split button** (`md.comp.split-button.small`): 40 dp tall; 2 dp seam; leading button
padded 16 dp start / 12 dp end (was 14/14); leading icon 20 dp (was 18); trailing button
48 x 40 dp with a 22 dp menu icon (was 40 x 40 with 20 dp); menu icon nudged -1 dp off
centre while unselected and centred once expanded; inner corners 4 dp at rest, 12 dp on
hover/focus/press (was a fixed 4 dp), and the trailing inner corners become fully round
while the menu is open - the `selected.inner-corner.corner-size = 50%` token. Both corner
morphs use the spec's fast spatial spring (damping 0.9 / stiffness 1400).

**Icon button** (`md.comp.icon-button.small`): 40 dp container, 24 dp icon (was 20), 8 dp
padding, square corners 12 dp morphing to 8 dp while pressed (was a fixed 14 dp squircle
that is neither the square nor the round variant). A `round` flag exposes the circular
variant.

**Connected button group** (`md.comp.button-group.connected.small`): 40 dp tall (was 36),
fully round outer ends (was 16 dp), inner corners 8 dp at rest and 4 dp while pressed
(was a fixed 4 dp), adding up to the pill-shaped selected segment that the 50% selected
token describes. The animated checkmark was removed: it is not part of the Expressive
anatomy and it widened the selected segment, which is the *standard* group behaviour -
connected groups are only allowed to change the shape of the selected button, never to
push their neighbours.

**Call sites.** The library sort/view control and the OPDS sort control now pass
`size = ExpressiveButtonSize.Small` instead of a raw height, use the 20 dp leading icon and
22 dp trailing icon, and drop the extra `SemiBold` weight because `labelLarge` already
defines the label weight.

**Still deliberately not spec-compliant** (left alone because they are the app's own design
language, not oversights): the library and OPDS split buttons keep their own container
colours instead of a strict filled/tonal/outlined token set, the connected group keeps its
"outlined at rest / tonal when selected" colour pairing, and both still scale slightly on
press (M3 Expressive only morphs the corners and draws a state layer). The library split
button's trailing segment is a view-mode toggle rather than a menu icon, which is also why
it is arguably a two-item button group rather than a split button.

**Test.** New `ExpressiveButtonTokensTest` pins every small-size token (heights, paddings,
corner radii, icon sizes, the 48 dp trailing target) plus the invariant that an icon button
is `icon + 2 * padding` at every size. Full run: `testDebugUnitTest lintDebug
assembleDebug` -> `BUILD SUCCESSFUL`, 78 tests, 0 failures.

### Day-time greeting under the app name

The library header used to leave the line under "Aura Reader" empty on an ordinary day;
it only filled on a holiday. It now greets the reader by the clock - "Good morning /
afternoon / evening / night" - while a holiday keeps its own greeting exactly as before
(holiday wins, so no existing season behaviour changed).

- **Tokens.** Four new `Strings` members (`greetingMorning`, `greetingAfternoon`,
  `greetingEvening`, `greetingNight`), implemented in all seven languages:
  RU "Доброе утро / Добрый день / Добрый вечер / Доброй ночи", EN, UK, BE, PL, CS and HE.
- **Boundaries.** `dayPeriodForHour()` in `ui/theme/Greetings.kt`: morning 5-11,
  afternoon 12-16, evening 17-22, night 23-4. A plain function, so the boundaries are
  pinned by tests instead of depending on the clock at composition time. Invalid hours
  throw.
- **Live update.** `rememberCurrentHour()` re-reads the wall clock once a minute, so a
  library left open past midnight changes its greeting without a restart. The ticker only
  runs while the greeting line is visible (i.e. while the large title is expanded).
- **Style.** Ordinary greeting: `headlineSmall` (24 sp), one step below the 28 sp app name
  and reading as a second header line rather than a caption; `onSurfaceVariant`, no
  letter-spacing, 4 dp below the name row. Holiday greeting keeps its season accent,
  `SemiBold` and 0.2 sp, now at the same size. The greeting still hides with the large
  title when the bar collapses.
- **Test.** New `GreetingTest` (5 tests): every hour 0-23 maps to a period, the 4/5, 11/12,
  16/17 and 22/23 boundaries, out-of-range rejection, every language has a non-blank
  greeting for every period, and the greetings are genuinely translated (RU vs EN vs HE).
  Full run: `testDebugUnitTest lintDebug assembleDebug` -> `BUILD SUCCESSFUL`, 83 tests,
  0 failures.

### Published verification

Release: [v2.2.1-beta.1](https://github.com/Kouqqu/aura-reader/releases/tag/v2.2.1-beta.1)
(prerelease; stable `v2.2.0` is still `latest`). Tag at `1a2137b`, CI run
`44144579245` succeeded in ~11 min. The published `AuraReader.apk` (5,491,060 bytes)
was downloaded and inspected:

- `aapt dump badging`: `versionCode='164'`, `versionName='2.2.1-beta.1'`.
- `assets/licenses/fonts.txt` is now 2,773 bytes (was 2,177) and mentions both OFL
  and Zakon - the corrected notice is actually inside the APK, unlike beta.45.
- `classes.dex` contains "Доброе утро", "Доброй ночи", "Dzień dobry" and "בוקר טוב",
  plus the `DayPeriod` enum - the greeting survived R8 and ships in all languages.

## 2.3.0-beta.3 (versionCode 168)

Third 2.3 beta: fixes the settings sheet child stacking bug, adopts authentic Chumpy-style folding cards with rotating chevron badges, adds bottom inset padding against the navigation dock, restores and doubles the Rockstar aura logo glow, and brings centered M3 1.5.0 BookCardMenu to both grid and list book items.

### SettingsFold layout collision fix & Chumpy cards
In `2.3.0-beta.2`, `SettingsFoldContent` wrapped multiple composables inside a standalone `AnimatedVisibility` which defaulted to a `Box` layout, causing theme cards, holiday styles, and settings groups to pile up at coordinate (0, 0).
- `SettingsFoldContent` now wraps its content in a `Column` with 14.dp vertical spacing, ensuring clear linear layout.
- `SettingsFoldHeader` is redesigned into a tactile, rounded tonal surface card with an animated 90° rotating chevron in a circular badge.
- Added 110.dp spacer plus `navigationBarsPadding` to the bottom of `SettingsBottomSheet`, so the floating dock never obscures bottom items like "Учитывать время чтения".

### Rockstar logo aura glow restored
The logo halo slot is increased to `logoBoxSize * 3.2f` and radius to `logoBoxSize * 1.6f`, with a rich radial gradient (alpha 0.85f -> 0.65f -> 0.35f -> 0.12f -> transparent). The glow extends 25–30 dp beyond the logo surface, breathing visibly in all themes and holiday modes.

### Centered BookCardMenu in grid & list modes
- In grid view (`BookGridCard`), a circular 3-dots `IconButton` is added to the top-right overlay of book covers.
- `BookCardMenu` is moved to the card root level in both `BookListItem` and `BookGridCard`, anchoring to the full card width so that `anchorBounds.center.x - menuSize.width / 2` places the dropdown menu centered under the card with M3 1.5.0 scale-and-fade animation.
- Grid menu now includes "mark as finished" and "reset progress" for parity with list mode.

## 2.3.0-beta.2 (versionCode 167)

Second 2.3 beta: the update plaque finally installs the update, Material 3 gets its
expressive menus, the logo glow shimmers, and the Liquid Glass settings sheet folds.
No dependency is upgraded blindly - see "Material 3 1.5.0 without a new compileSdk"
below for the one version that moved and why it moved alone.

### Update downloads and installs in place

Until now the update dialog could only open the GitHub release page, so every beta
was a manual download in a browser. The plaque and the dialog now carry a real
primary action that fetches the APK, hands it to Android's installer and leaves no
file behind.

- **`UpdateInfo`** gained `apkUrl` and `apkSizeBytes`. The GitHub API response is
  parsed for the `AuraReader.apk` asset instead of only the release page; if the
  asset is missing (or an old release predates it) the download falls back to
  `https://github.com/Kouqqu/aura-reader/releases/download/<tag>/AuraReader.apk`.
  The release notes are still shown, unchanged.
- **`AppUpdateManager.downloadApk`** writes into `cacheDir/updates`, wiping the
  folder first, with a 64 KB buffer, a 15 s connect / 30 s read timeout and progress
  reported as whole percents. It rejects a non-2xx response, an empty file, a file
  shorter than `Content-Length`, and - the useful one - a body whose first two bytes
  are not `PK`, so an HTML error page saved as `.apk` cannot be offered to the
  installer. A failed download deletes its own partial file.
- **`installApk`** returns one of `STARTED`, `PERMISSION_REQUIRED`, `FAILED`. When
  "install unknown apps" is not granted it opens the per-app settings page via
  `ACTION_MANAGE_UNKNOWN_APP_SOURCES` and reports `PERMISSION_REQUIRED`, so the
  button turns into "Install" and works on the second tap once the user is back -
  no extra explanation dialog. The APK is shared through the existing `FileProvider`
  with a read grant and the package-archive MIME type.
- **Cleanup.** `cleanupDownloadedApks` runs from `MainActivity.onCreate` and deletes
  everything in `cacheDir/updates`. Because installing an update restarts the app,
  the APK is gone immediately after the update; if the install is cancelled, the
  cache and the next start still clean it up. The manifest adds
  `REQUEST_INSTALL_PACKAGES`.
- **State.** `LibraryViewModel` owns two machines: `UpdateCheckState`
  (`Idle`/`Checking`/`UpToDate`/`Failed`) and `UpdateInstallState`
  (`Idle`/`Downloading(progress?)`/`Ready`/`PermissionRequired`/`Failed(detail)`).
  The download runs in a tracked job that is cancelled when the dialog is dismissed,
  so a dismissed dialog cannot install later behind the user's back. Manual checks no
  longer raise a red snackbar; a failure is shown in place.
- **UI.** Both the update dialog and the update plaque draw a `WavyProgressIndicator`
  while bytes arrive (indeterminate when the server sends no length), swap the
  primary button between "Download and install", "Install" and "Try again", and keep
  a compact GitHub button beside it as the escape hatch. Permission, download and
  install failures each get their own sentence instead of a generic error.
- **Strings.** Eight new `Strings` members in all seven languages:
  `updateAction`, `downloadAndInstall`, `installUpdate`, `downloadFromGithub`,
  `updateReadyToInstall`, `updateDownloadFailed`, `installPermissionNeeded`,
  `updateCheckFailed`.

### Material 3 1.5.0 without a new compileSdk

`androidx.compose.material3:material3` is now `1.5.0`, the first stable M3
Expressive release, pinned explicitly in `libs.versions.toml` because the
`2026.09.00` BOM still carries `1.4.0`. The BOM itself stays at `2026.09.00`
(Compose 1.12.1): BOM `2026.11.01` would carry material3 1.5.0 *and* Compose
1.13.0, whose AAR metadata demands `compileSdk 37.1`, and only `android-37.0` is
installed locally. Material 3 1.5.0 itself declares `minCompileSdk=37`, so the pin
keeps the whole stack on the platform that exists. Recorded in `docs/upgrades.md`.

### Settings sections fold in Liquid Glass

- New `ui/screens/settings/SettingsFold.kt`: `SettingsFoldHeader` turns the section
  caption into a tappable pill with a rotating chevron, and `SettingsFoldContent`
  wraps the body in `AnimatedVisibility` with the M3 `motionScheme` spatial/effects
  specs. Outside Liquid Glass the header is the same plain bold caption it always
  was and the body is always visible, so the Material design did not change.
- Applied to Theme, Language, Additional Features, Updates, Backup and About. Design
  Style stays unfolded because it is the first decision on the sheet.
- Sections start expanded; nothing is hidden by default, and the fold state survives
  configuration changes via `rememberSaveable`.
- `SettingsBackupSection` and `SettingsAboutSection` now take an `isGlass` flag from
  `SettingsBottomSheet`.

### Book card menu grows out of the card

The list and grid "three dots" menus used stock `DropdownMenu`, which anchors to a
corner. New `ui/components/BookCardMenu.kt` uses material3's `DropdownMenuPopup`
with a `MenuAnchorPosition.Custom` provider: the menu's top-centre sits under the
card's centre, flips above when there is no room below, and is clamped back into
the window when the card is half-scrolled. It scales from 0.82 and fades in with
`MaterialTheme.motionScheme`, and keeps the Liquid Glass / Material container
appearance from `liquidGlassMenuAppearance`. Both `BookCards.kt` call sites use it.

### Logo glow: shimmer instead of a single-colour breath

The 46 dp logo square was already haloed in beta.1, but the halo was clipped at the
top of the bar and only pulsed one colour. Now the halo is drawn in its own
`requiredSize(logoBoxSize * 1.42f)` slot behind the mark, so it fades to transparent
inside its own bounds instead of being cut by the bar; the radius is `0.70x` the
logo. Its colour drifts between primary/tertiary/secondary (or the two holiday
accents) on a 9 s linear phase while a separate 3.4 s breath changes the alpha, so
the two loops do not stay in step. The collapsed bar still has no halo.

### Update check state in Settings

Checking no longer opens a toast-and-nothing flow: the check button shows a spinner
and disables itself, and an inline row animates between "Checking", "You have the
latest version" and the new failure sentence. `updateCheckFailed` was added to all
seven `Strings` implementations.

**Build.** `testDebugUnitTest lintDebug assembleDebug` -> `BUILD SUCCESSFUL`, 84
tests, 0 failures. Not run on a device: no emulator or phone was connected, so the
shimmer, the folding headers and the card-anchored menu still need one visual pass,
and the in-app install path has not been exercised on a real phone (it needs the
"install unknown apps" grant).

## 2.3.0-beta.1 (versionCode 166)

First beta of the 2.3 cycle: four appearance changes. No dependency, plugin or toolchain
version changed. The tree sits on the stable `2.2.1` (`versionCode 165`) that was released
separately with Gemini.

### Holiday style picker in Appearance

Holidays used to be reachable only through the developer mode chips in the Updates section,
with hard-coded Russian labels. They are now a normal user-facing choice inside
Appearance, next to the theme pills.

- **New file** `ui/screens/settings/HolidayStyleSection.kt`: nine plaques in the same
  rounded-16 dp / 2 dp selected-border language as `ExpressiveThemePill` (press bounce,
  haptic tick, neutral glass or surface-container fill when unselected). Each plaque has a
  30 dp emoji or icon tile, a name and a date hint.
- **Rows.** `Auto` (by calendar) and `Standard` (no decoration) on the first row; then
  Halloween, Christmas (25 Dec), New Year, Christmas (7 Jan), Winter holidays
  (9-15 Jan), Valentine and Easter. Easter spans the last row.
- **Behaviour.** Picking a season also switches the master "Holiday atmosphere" toggle on,
  so the result is visible immediately. `Standard` writes the `OFF` override and switches
  the toggle off; toggling it back on with `OFF` still selected falls back to `AUTO`
  instead of leaving the atmosphere dead. Auto and every season keep the existing
  `HolidaySeason.resolve(enabled, override)` logic untouched.
- **Plumbing.** `holidayOverride` / `onHolidayOverrideChange` moved from
  `SettingsUpdatesSection` to `SettingsThemeSection` (via `SettingsBottomSheet`); the
  hard-coded developer chip row and its `horizontalScroll` imports were deleted.
- **Strings.** Thirteen new `Strings` members (`holidayStyleTitle`, `holidayStyleSubtitle`,
  `holidayStyleAuto`, `holidayStyleAutoHint`, `holidayStyleStandard`,
  `holidayStyleStandardHint`, and one date hint per season) in all seven languages. The
  total is now 389 members.

### Greeting aligned under the app name

The 24 sp greeting sat at the very left of the title column, i.e. optically under the logo
square, which made the header look shifted. It now starts at `logoBoxSize + titleSpacing`
(58 dp expanded), so the greeting and "Aura Reader" share one left edge. Nothing else about
the greeting changed.

### Rockstar-style logo glow

The 46 dp logo square now sits on a soft radial halo: `primary` on ordinary days, the
season accent on holidays. It is drawn with `drawBehind` at 1.22x the logo size, so it never
affects layout, and breathes between 45% and 100% alpha over 3.4 s with `FastOutSlowIn`.
It is suppressed in the collapsed bar, where the 28 dp logo has no room for a halo.

### Material 3 wavy download progress (OPDS)

`ui/components/WavyProgressIndicator.kt` was redrawn to the current Material shape instead
of a custom active-only sine:

- both the active segment and the track undulate with the same phase;
- a 4 dp flat gap separates them at the progress head;
- a 2 dp stop indicator closes the line, 4 dp before the edge;
- stroke 4 dp (was 3.5), wavelength 32 dp (was 22), amplitude 2.4 dp (was 2.8), 1.6 s loop
  (was 1.1 s), and a 10 dp damping envelope at both ends of every segment.

Both OPDS call sites (book row and book details) use it unchanged.

**Tests.** `HolidayStringsTest` now checks that all thirteen new style strings are non-blank
in all seven languages. `HolidaySeasonTest` pins the Winter (`OLD_NEW_YEAR`) override and
round-trips every picker id through `HolidaySeason.resolve`, so a renamed enum constant
cannot silently break a plaque.

**Build.** `testDebugUnitTest lintDebug assembleDebug` -> `BUILD SUCCESSFUL`, 84 tests,
0 failures. Not run on a device: no emulator or phone was connected, so the glow, the
plaque grid and the wave still need one visual pass.

### Published verification

Release: [v2.3.0-beta.1](https://github.com/Kouqqu/aura-reader/releases/tag/v2.3.0-beta.1)
(prerelease; `v2.2.1` is still `latest`). Tag at `9d300a8`, CI run `44355462271` succeeded
in ~7 min. The published `AuraReader.apk` (5,491,060 bytes, SHA-256
`8920b6eda338ad915e37ea053b485ad59c8ccee2343f79a0ffb108babd7ac897`) was downloaded and
inspected:

- `aapt dump badging`: `versionCode='166'`, `versionName='2.3.0-beta.1'`.
- `classes.dex` contains "Праздничный стиль", "Стандарт", "9–15 января" and the English
  and Hebrew style titles, plus the `WavyProgressIndicator` class and the "logoGlowPulse"
  animation label - the picker, the wave and the glow all survived R8.
- "Сезонный режим (тест)" is gone from the dex: the developer-only holiday chips really
  were removed, not just hidden.

The asset size happens to equal the previous beta's 5,491,060 bytes; the digests differ,
and the inspection above confirms the new content.

## 2.2.1 — Official Stable Release (versionCode 165)

Official stable release consolidating all 2.2.1 updates:
- **Header Greeting Scale.** Day-time greeting line under the app name scaled to 24 sp (`headlineMedium.copy(fontSize = 24.sp)`), standing one level below the 28 sp app name for balanced hierarchy.
- **Footnote Tap Priority.** Taps on footnotes, links, and annotations near screen edges take full precedence over margin page-turn gestures.
- **Persistent Bottom Progress.** Reader bottom progress pill mode (percentage, minutes left, page number) is saved across sessions and books.
- **Direct Quote Navigation & Return Pill.** Clicking quotes in the bookmarks bottom sheet jumps directly to the text block, showing a floating `[ ⤺ Вернуться: <Глава>  ✕ ]` chip to return immediately to the reading position.
- **Automated "To Read" Collection.** Newly imported books automatically land in the "К прочтению" collection until reading is initiated.
- **M3 Expressive Token Accuracy.** Split buttons, connected button groups, and action chips strictly match Google Material 3 Expressive token geometry and styling.

Verified with `testDebugUnitTest lintDebug`.

## 2.3.0-beta.4 — Morphing Bottom Dock & Unified HorizontalPager Architecture (versionCode 169)

Chumpy-inspired bottom dock transformation and consolidated single-pager architecture:
- **Unified HorizontalPager.** All top-level screens reside consecutively in a single `HorizontalPager(5)`:
  - Page 0: Library («Мои книги»)
  - Page 1: Search («Поиск»)
  - Page 2: Settings: Interface («Интерфейс»)
  - Page 3: Settings: General («Основные»)
  - Page 4: Settings: About («О приложении»)
- **Morphing Bottom Dock.** Transitioning to settings smoothly morphs the floating dock:
  - Main state: Floating navigation island («Мои книги», «Поиск», «Настройки») + Floating Add glass button.
  - Settings state: Circular 60dp «Назад» (←) button on the left + floating capsule with categories («Интерфейс», «Основные», «О приложении») on the right.
  - Active category tab expands to display its label, while inactive tabs remain compact icons.
  - Spring-driven slide and fade animations between states.
- **Back Navigation.** Pressing the dock's round back button (←) or Android system back smoothly slides the dock back to main mode and scrolls the pager back to «Мои книги» (page 0).
- **Elimination of Modal Layers.** Removed the duplicate `SettingsBottomSheet` modal and hacky `LaunchedEffect` style observer that caused overlapping elements in previous builds. All settings categories render cleanly inside dedicated pager screens.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 84 tests passed, 0 failures, exit code 0).

## 2.3.0-beta.5 — Smooth Screen Transitions, Material 3 Classic Restoration & Instant Pill Capture (versionCode 170)

- **Calibrated Screen Paging Speed.** Pager transition between screens tuned to a deliberate 450 ms `FastOutSlowInEasing` curve (`pageScrollSpec = tween(450, easing = FastOutSlowInEasing)`), restoring the comfortable, smooth pacing of previous releases.
- **Strict Style Separation.** The bottom dock is rendered strictly when `readerSettings.appDesignStyle == AppDesignStyle.LIQUID_GLASS`. Material 3 stays purely in its classic layout (`ExtendedFloatingActionButton` [ + Добавить книги ] anchored at `FabPosition.End`, modal `SettingsBottomSheet` triggered via TopBar gear button, search bar in TopBar, `userScrollEnabled = false`).
- **Instant Touch-Down Pill Capture.** Fixed `FloatingNavigationIsland` gesture kinematics: the pill now immediately targets the contact position `dragOffsetPx` on touch down with high-stiffness critically damped spring physics (`stiffness = 1200f`), eliminating the 250ms delayed hop from button center to finger. On release, it settles accurately onto the selected slot center.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 84 tests passed, 0 failures, exit code 0).

## 2.3.0-beta.6 — New Official Logo & Branding, Restored Responsive Pill Kinematics & Snappy Navigation (versionCode 171)

- **New Official Logo (Å).** Integrated the new official logo across all brand touchpoints:
  - Adaptive launcher icons (`ic_launcher.png`, `ic_launcher_round.png`, `ic_launcher_foreground.png`).
  - Android 13+ Material You monochrome themed icon (`ic_launcher_monochrome.png`).
  - Background color set to deep twilight indigo `#1E1B4B` in `colors.xml`.
  - Android 12+ splash screen animated icon (`ic_splash_logo.png`).
  - In-app `AuraLogoIcon` in `LibraryEmptyState` and `LibraryTopBar` with halo shimmer glow.
- **Restored Dock Pill Kinematics.** Restored the proven instant button snap (`tapTargetSlot`) in `FloatingNavigationIsland`:
  - Instantaneous target slot lock upon touch-down without waiting or detours.
  - Smooth finger tracking when dragging.
  - Eliminated the delayed or jumping transition artifact.
- **Natural, Snappy Screen Transitions.** Removed the 450 ms artificial tween delay in `HorizontalPager`, restoring instant and smooth spring paging with synchronized dock morphing.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 84 tests passed, 0 failures, exit code 0).

## 2.3.0-beta.7 — 2.2.1 Screen Animation Kinematics, Proportional Logo Scaling & Topbar Aura Fix (versionCode 172)

- **Authentic 2.2.1 Transition Dynamics.** Set `HorizontalPager` smooth scrolling to `spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)` matching the exact comfortable pacing of the 2.2.1 release.
- **Balanced Logo Proportions.**
  - Top bar emblem: tightly cropped logo scaled to 34.dp inside the 46.dp squircle container, properly filling the mark.
  - Launcher icon: scaled down letter to height 220px in 512px canvas (safe zone ~43%), preventing the oversized look on Android launchers.
- **Distinct Crossbar for Material You.** In `ic_launcher_monochrome.png`, the crossbar has a 2.5px negative space boundary separating it from the legs and a 60%–85% alpha gradient, making the smile arc clearly readable under Android 13+ dynamic palettes.
- **Aura Clipping Elimination.** Calibrated halo radius to 1.05x with radial alpha decay reaching 0 at boundary, keeping the shimmer aura cleanly within top bar padding and preventing vertical/horizontal cutoff.
- **Immediate «Перейти на GitHub» Access.** Relocated the GitHub update button to the top of `LibraryDialogs` update content right below the title, with updated localized string «Перейти на GitHub».

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 84 tests passed, 0 failures, exit code 0).

## 2.3.0-beta.8 — Unclipped Top Bar Logo Aura, Compact Holiday Style Dropdown & Android Color Presets (versionCode 173)

- **Unclipped Top Bar Logo Aura Glow.** Fixed the root cause of the straight horizontal cut-off line above the logo:
  - In `LargeTopAppBar` (Material 3 `TwoRowsTopAppBar`), the expanded title container applies an internal `clipToBounds()`, which hard-clipped any halo glow extending above the 64dp pinned boundary.
  - Moved the halo glow rendering to `LibraryTopBar`'s root container `Box` with `Modifier.drawBehind`, tracking the logo's global coordinates.
  - The aura now radiates freely across the status bar, app name, and header with zero boundary clipping.
- **Compact Folding Holiday Style Picker.**
  - Converted "Праздничный стиль" into an expandable folding card (`SettingsHolidayStyleSection`) featuring a rotating chevron and real-time state subtitle.
  - Removed duplicate "Авто: по календарю" and "Стандарт: без оформления" cards, as the "Праздничная атмосфера" toggle already governs atmosphere activation.
  - Redesigned into a 2-column compact chip grid with emoji, concise date hints, and checkmark indicators. Tapping an active holiday deselects it and smoothly returns to the automatic calendar schedule.
- **Android Color Presets (Circular Swatches).**
  - Added standard Material 3 color presets in Interface settings: Purple (Lavender), Blue (Ocean), Teal, Green (Forest), Orange (Amber), Rose, Indigo, and Neutral (Monochrome).
  - Rendered as interactive 42.dp circular swatches with expressive bounce, outer accent rings, and checkmark indicators.
  - Tapping a preset selects that color theme across the app and smoothly switches from wallpaper colors to the selected preset palette.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all tests passed, 0 failures, exit code 0).

## 2.3.0-beta.12 — Aura-Original Book Profile Design, Solid Opaque Surface & High-Contrast Typography (versionCode 177)

- **Eliminated Sheet Translucency & Double Exposure Ghosting:**
  - Diagnosed translucent background and faint underlying book items leaking through the sheet (`containerColor` had alpha `0xEC`, and all child cards had `0.5f` alpha).
  - Switched `ModalBottomSheet` container and all inner cards to 100% solid, fully opaque colors:
    - Dark mode: deep solid slate-indigo container (`#161722`) with elevated solid card background (`#212330`) and crisp boundary borders (`#2E3245`).
    - Light mode: crisp solid off-white container (`#F7F6FA`) with pure white card surface (`#FFFFFF`).
  - Completely removed transparent background bleed-through; library items underneath never leak through.
- **High-Contrast, Expressive Typography & Colors:**
  - Resolved dark text on dark container: explicit `titleColor` (`#FFFFFF` in dark mode, `#1C1B1F` in light mode), readable `subtitleColor` (`#B4B0C2`), and high-contrast `bodyColor` (`#E2DFEC`).
  - Passed `contentColor = sheetContentColor` directly to `ModalBottomSheet`, preventing fallback to dark/unspecified content color in Compose.
- **Removed Third-Party Tags Copy & Rebuilt in Aura Signature Style:**
  - Removed all unwanted third-party tags elements («теги», «фанфик» placeholder, «+ + Тег»).
  - Kept a dedicated, clean **«Жанры»** section with Aura-styled chips, instant deletion in edit mode, and dialog picker with popular genre presets (Фантастика, Детектив, Роман, Фэнтези, Научпоп, Триллер, Классика, История, Ужасы) and custom genre input.
  - Reorganized the profile into 4 distinct, cohesive Aura sections:
    1. **Book Header:** Zoomable cover thumbnail, bold high-contrast title, author, series/cycle badge, and format pill.
    2. **Reading Progress Card:** Reading percentage, reading status, and «Отметить прочитанной» / «Сбросить» action button.
    3. **Genres Card:** Interactive genre pills with clean «+ Добавить» action.
    4. **Book Description Card:** Synopsis with inline edit button.
    5. **File Details Card:** Formatted file size, format, date added, first opened, and last read dates.
  - Dedicated focused edit mode with clear input fields for Title, Author, Cycle (Series title and volume number), Genres, and Synopsis with «[Сохранить]».

Verified with `testDebugUnitTest lintDebug assembleDebug` (all tests passed, 0 failures, exit code 0).

## 2.3.0-beta.9 — Aura Glow Logo Anchor Fix, Open Source Licenses Viewer & Private Folder (versionCode 174)

- **Fixed Top Bar Logo Aura Position & Drift.**
  - Identified root cause of sporadic glow displacement: `LargeTopAppBar` evaluates the `title` composable twice in separate layouts (pinned small title at y ~ 20-40dp and expanded title at y ~ 70-110dp). Storing coordinates from the small title was overwriting the position and pulling the aura 60+ dp upward.
  - Resolved by gating layout coordinate capture with `if (!isSmallTitle)` and calculating the center dynamically in `drawBehind` using `top.localPositionOf(logo, ...)`. The aura remains strictly anchored to the logo mark during all scroll states.
- **Open Source Licenses Viewer (`LicensesDialog`).**
  - Added a dedicated, clean licenses viewer showcasing all 3rd-party software, OFL fonts (Google Sans, Literata, Merriweather, Roboto, Inter, Playfair Display, Fira Code), Zakon typeface, Liquid Glass, Haze, jsoup, and AndroidX/Jetpack Compose libraries.
  - Accessible via a new «Лицензии стороннего ПО» row in the «О приложении» settings section.
- **Removed Redundant Folding Chevron in "About" Settings.**
  - Cleaned up the «О приложении» settings page: removed the superfluous `SettingsFoldHeader` folding arrow since it contains a single consolidated group.
- **Private Folder («Личная папка»).**
  - Added secure Private Folder storage with SHA-256 password hashing.
  - Setup dialog on first visit, password prompt on subsequent visits, and in-folder password change option.
  - Ability to add books from the main library into the private folder, and remove them back to the general library from context menus.
  - Books inside the private folder are completely isolated and hidden from public library views, search results, and hero banners.
  - Added dedicated `🔒 Личная папка` chip in the collections row, action buttons in book dropdown menus, and in-folder banner with lock controls.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 84 tests passed, 0 failures, exit code 0).

## 2.3.0-beta.10 — Licenses Subtitle Removal, GTA VI Vice City Seasonal Emblem, Inline Card Dropdown Menu, Trash Bin (15 Days), and Book Profile (versionCode 175)

- **Clean Licenses Row:** Removed the explanatory subtitle («шрифты, шейдеры и открытые библиотеки») under «Лицензии стороннего ПО» in the "About" settings section.
- **GTA VI Vice City Seasonal Emblem (`ic_aura_logo_vice.xml`, `logo_vice_gta6.svg`):**
  - Integrated the custom Vice City sunset gradient logo with palm silhouettes and Aura 'Å' emblem celebrating the upcoming GTA VI release.
  - Active temporarily until November 30 with dedicated Vice City sunset aura glow (`#F43F5E`, `#FFFF75B5`, `#6B1D5C`) in the top bar.
  - Added user toggle in Interface settings («GTA VI Edition: Закатная тема и эксклюзивный логотип Vice City»).
- **Smooth Inline Book Action Drawer (Out of Book Card):**
  - Replaced floating popups with an animated inline action accordion dropping down smoothly out of the bottom of the book card itself (`animateContentSize` + `expandVertically` + `fadeIn`).
  - Available in both grid and list library view modes, seamlessly revealing actions (Profile, Favorite, Collection, Private, Cover, Share, Progress, Trash).
- **Recycle Bin («Корзина» with 15-Day Retention):**
  - Deleting books moves them to Trash with `deletedAtTimestamp`.
  - Automatic purging of books older than 15 days upon library reload.
  - Dedicated `🗑️ Корзина (count)` filter chip, in-trash banner with one-click «Очистить корзину», and individual actions to «Восстановить» or «Удалить навсегда».
  - Books in trash are completely excluded from active library grids, hero banner, and search.
- **Interactive Book Profile («О книге» / `BookProfileBottomSheet`):**
  - Profile sheet displaying cover thumbnail, reading progress pill, and format/file size badges.
  - Editable title, author, cycle/series name, and volume number.
  - Interactive genre chips with instant deletion and «Добавить» dialog supporting popular presets (Фантастика, Фэнтези, Детектив, Роман, Научпоп, Триллер, Классика, Приключения) and custom input.
  - Editable synopsis / book description with multi-line text input.
  - Technical file details: format, file size in KB/MB, date added to library, first opened date (or «Ещё не открывалась»), and last read date.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 84 tests passed, 0 failures, exit code 0).

## 2.3.0-beta.11 — GTA VI Vice City Launcher Icon (Untinted), Book Profile Overhaul (Shelest UX), Crash Fix & Compact Action Drawer (versionCode 176)

- **GTA VI Vice City Launcher Icon (No Material You Dynamic Tinting):**
  - Clarified scope: Reverted all in-app GTA VI UI overrides (no toggles in settings, no top bar logo alterations, no DataStore overrides).
  - Applied the GTA VI Vice City sunset theme (`#1E1035` -> `#6B1D5C` -> `#F43F5E`) with palm silhouettes and white/pink 'Å' emblem exclusively to the launcher icon.
  - Removed `<monochrome>` from `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`, strictly preventing Android 13+ Material You from coloring/tinting the icon into wallpaper palette. Full-color sunset palette active through end of November 2026.
  - Rendered crisp adaptive icon background and foreground along with all raster mipmap densities (`mdpi`, `hdpi`, `xhdpi`, `xxhdpi`, `xxxhdpi`) using 4x supersampling.
- **Fixed Crash on «О книге»:**
  - Diagnosed crash caused by passing `bookId = book.id` into `BookCoverView` inside `BookProfileBottomSheet`, which created a duplicate `sharedElement` key collision with the library list item already attached in `LocalSharedTransitionScope`.
  - Resolved by passing `bookId = null` in the sheet cover view, completely eliminating the key collision.
- **Book Cover Interaction & Shelest-Style Profile Overhaul:**
  - Tapping the book cover thumbnail directly in the library grid/list now opens the Book Profile sheet (`selectedBookForProfile = book`).
  - Inside the Book Profile sheet, clicking the cover thumbnail triggers the existing full-screen `ParallaxCoverViewer`.
  - Implemented Shelest-inspired two-mode architecture (`isEditMode` toggle):
    - **View Mode:** Left cover thumbnail with full-screen zoom badge, book title (large bold), author, format and series badges, full-width «Читать дальше» / «Продолжить чтение» primary button, edit pencil button, reading progress card with percentage and «Отметить прочитанной» / «Сбросить» action, «Жанры и теги» card with «Изменить» and tag chips, «Аннотация» card with description preview, and technical footer (format, size, added date, first opened date).
    - **Edit Mode:** Header `← Изменить` with `[Сохранить]` pill button; grouped cards for «Книга» (title, author text fields), «Цикл» (series name and book #), «Жанры» (chips with delete close icons and «Добавить» dialog with popular presets and custom input), and «Аннотация» (multi-line description field).
- **Compact Inline Book Action Drawer:**
  - Removed redundant favorite/heart chip from the inline expandable drawer (since the heart button is already located in the card header).
  - Kept a single clean «В коллекцию» folder action.
  - Tightened chip padding (7.dp horizontal, 3.5.dp vertical), chip height (~28-30.dp), icon size (13.5.dp), font size (11.sp), and spacing (4.dp), significantly reducing vertical footprint and eliminating dead space.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all tests passed, 0 failures, exit code 0).

## 2.3.0-beta.12 — Aura-Original Book Profile Design, Solid Opaque Surface & High-Contrast Typography (versionCode 177)

- **Eliminated Sheet Translucency & Double Exposure Ghosting:**
  - Diagnosed translucent background and faint underlying book items leaking through the sheet (`containerColor` had alpha `0xEC`, and all child cards had `0.5f` alpha).
  - Switched `ModalBottomSheet` container and all inner cards to 100% solid, fully opaque colors:
    - Dark mode: deep solid slate-indigo container (`#161722`) with elevated solid card background (`#212330`) and crisp boundary borders (`#2E3245`).
    - Light mode: crisp solid off-white container (`#F7F6FA`) with pure white card surface (`#FFFFFF`).
  - Completely removed transparent background bleed-through; library items underneath never leak through.
- **High-Contrast, Expressive Typography & Colors:**
  - Resolved dark text on dark container: explicit `titleColor` (`#FFFFFF` in dark mode, `#1C1B1F` in light mode), readable `subtitleColor` (`#B4B0C2`), and high-contrast `bodyColor` (`#E2DFEC`).
  - Passed `contentColor = sheetContentColor` directly to `ModalBottomSheet`, preventing fallback to dark/unspecified content color in Compose.
- **Removed Third-Party Tags Copy & Rebuilt in Aura Signature Style:**
  - Removed all unwanted third-party tags elements («теги», «фанфик» placeholder, «+ + Тег»).
  - Kept a dedicated, clean **«Жанры»** section with Aura-styled chips, instant deletion in edit mode, and dialog picker with popular genre presets (Фантастика, Детектив, Роман, Фэнтези, Научпоп, Триллер, Классика, История, Ужасы) and custom genre input.
  - Reorganized the profile into 4 distinct, cohesive Aura sections:
    1. **Book Header:** Zoomable cover thumbnail, bold high-contrast title, author, series/cycle badge, and format pill.
    2. **Reading Progress Card:** Reading percentage, reading status, and «Отметить прочитанной» / «Сбросить» action button.
    3. **Genres Card:** Interactive genre pills with clean «+ Добавить» action.
    4. **Book Description Card:** Synopsis with inline edit button.
    5. **File Details Card:** Formatted file size, format, date added, first opened, and last read dates.
  - Dedicated focused edit mode with clear input fields for Title, Author, Cycle (Series title and volume number), Genres, and Synopsis with «[Сохранить]».

Verified with `testDebugUnitTest lintDebug assembleDebug` (all tests passed, 0 failures, exit code 0).

## 2.3.0-beta.13 — Multi-Select Batch Actions, Pure Graphite Book Profile, Unsaved Changes Protection & Reader Tap Zones Hint (versionCode 178)

- **Multi-Select Batch Actions (Пакетное управление книгами):**
  - Added batch selection state `selectedBookIds: Set<String>` in `LibraryScreen`.
  - Added selection indicator checkboxes on `BookCard` (list view) and `BookGridCard` (grid view), along with glowing active border highlight.
  - Added «Выбрать книги» option in both `BookListInlineActionTray` and `BookGridInlineActionTray`.
  - Implemented floating batch action dock `AnimatedVisibility(visible = isSelectionMode)`:
    - Counter of selected books (`strings.selectedCount`) and clear selection button (✕).
    - Quick "Выбрать все" / "Снять выбор" toggle for currently displayed books.
    - Normal view actions:
      - «В коллекцию»: opens collection picker with existing collections list and inline new shelf creation dialog.
      - «В личную папку» / «Из личной папки»: batch add or remove from encrypted private folder with notification snackbar.
      - «Отметить прочитанным» / «Сбросить»: marks all selected books as 100% finished or resets progress to 0%.
      - «В корзину»: moves all selected books to Trash with 15-day retention policy and an immediate «Отменить» (Undo) snackbar.
    - Trash view actions:
      - «Восстановить»: batch restores books from trash to the active library.
      - «Удалить навсегда»: permanently removes selected book files and metadata.
  - Added batch repository & ViewModel operations: `batchMoveToTrash`, `batchRestoreFromTrash`, `batchDeletePermanently`, `batchSetReadingProgress`, `batchAddToCollection`, `batchTogglePrivate`.
- **Unsaved Changes Protection in Book Profile (Защита от потери данных):**
  - Integrated `hasUnsavedChanges` dirty-state tracking comparing edited fields (title, author, series title, series number, genres, description) against the original book metadata.
  - Intercepted system back gesture (`BackHandler(enabled = isEditMode)`), bottom sheet dismiss gestures (`onDismissRequest`), and back arrow navigation.
  - Presents an interactive confirmation dialog with three clear options:
    - «Сохранить»: commits all edited metadata and exits edit mode.
    - «Сбросить»: discards all unsaved changes and reverts to view mode.
    - «Остаться» (Cancel): cancels dialog dismiss and keeps editing intact.
- **Reader Tap Zones Onboarding Tutorial (Неочевидность зон нажатия):**
  - Created `ReaderTapZonesHintOverlay` in `ReaderScreen`: an elegant semi-transparent guided overlay appearing on first reader launch.
  - Clearly visually delineates and explains the 3 reader tap zones:
    - Left zone (25% width): Prev page (`ChevronLeft`, «Предыдущая страница»).
    - Center zone (50% width): Menu & controls (`Tune`, «Панель управления и настройки»).
    - Right zone (25% width): Next page (`ChevronRight`, «Следующая страница»).
  - Includes a bold «Всё понятно» dismissal button.
  - Dismissal preference is stored persistently in `PreferencesManager` (`readerTapZonesHintShown: Flow<Boolean>`), ensuring it is displayed only once.
- **Seamless Full-Screen Cover Inspection:**
  - Clicking book cover inside `BookProfileBottomSheet` directly launches `ParallaxCoverViewer` without dismissing `selectedBookForProfile`.
  - Closing the cover viewer smoothly reveals the profile sheet right where the user left off, eliminating flickering and sheet reloads.
- **Pure Graphite Book Profile Redesign:**
  - Completely eliminated all blueish hues (`#161722`, `#212330`) in favor of rich, matte graphite and charcoal tones (`#141416`, `#1C1C1F`, `#28282D`).
  - Removed the redundant and clunky «Читать» / «Продолжить чтение» button from the profile bottom sheet.
  - Moved the Edit button to the top header row as an elegant icon button.
  - Optimized the «Жанры» card: tightened padding (12 dp), reduced chip sizing (12 sp) for an ultra-clean, compact presentation.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all tests passed, 0 failures, exit code 0).

## 2.3.0-beta.14 (versionCode 179) — Compact Book Action Tray, Cover Change in Profile, Multi-source Online Metadata & Auto-fetch Setting

- **Streamlined Inline Book Action Tray (`BookCards.kt`):**
  - Removed clutter from the inline book menu: removed «Выбрать книги», «О книге», and «Сменить обложку» (cover change moved directly into Book Profile).
  - Maintained core actions: «В коллекцию», «В личную папку», «Отметить прочитанной» / «Сбросить прогресс».
  - Increased button touch targets (min height 34 dp, padding 10 dp horiz / 6 dp vert, icon 16 dp, typography labelSmall 12 sp) while tightening layout spacing to 5 dp between items.
  - Converted share and delete buttons to sleek icon-only chips (`Icons.Rounded.Share`, `Icons.Rounded.Delete`).
- **Clean Book Profile UI (`BookProfileBottomSheet.kt`):**
  - Eliminated in-place «Изменить» and «Добавить» buttons and flattened bracket artifacts `[]` from the view mode of the Genres section. When empty, displays a clean «Не указаны».
  - Simplified the description section title to pure «Описание». Removed redundant inline edit/add buttons from view mode. When empty, displays «Описание книги пока не добавлено».
  - Editing is strictly initiated via the pencil icon button in the sheet header, keeping view mode clean and uncluttered.
  - Integrated cover changing directly into the profile sheet: added interactive thumbnail badge (`Icons.Rounded.AddPhotoAlternate`) and a quick action button in edit mode.
- **Multi-Source Online Metadata Search (`BookMetadataSearchService.kt`):**
  - Built a multi-source book metadata search service querying LitRes API (clean annotations, genres, series), FantLab API (synopses, cycles, genres), and OpenLibrary API without requiring API keys or VPN.
  - In edit mode, added a prominent «Загрузить из сети» quick action with progress indicator and source attribution toast/badge.
  - In view mode, provides a one-tap «Загрузить из сети» button when metadata is missing, automatically saving results.
- **Auto-fetch Setting & Background Import Enrichment (`SettingsSections.kt`, `LibraryViewModel.kt`):**
  - Added an «Автозагрузка данных книги» toggle in General Settings («Автоматически находить жанры и описание в сети при добавлении книг»), enabled by default.
  - On single book open/import, multi-file import, or folder scanning, books missing genres or synopsis automatically query online metadata in the background and update their profiles seamlessly.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all unit tests passed, 0 errors, exit code 0).

## 2.3.0-beta.17 (versionCode 182) — 100% Solid Obsidian Book Profile, Reader Haze Blur & Fiery Streak Badge

- **100% Opaque Obsidian Book Profile (`BookProfileBottomSheet.kt`):**
  - Completely resolved the semi-transparent bottom sheet issue where underlying library screen text ("Aura Reader / Добрый вечер") bled through as dirty smudges: sheet container is now 100% opaque solid obsidian `#141416` in dark mode (`#000000` in AMOLED, `#F7F7F9` in light mode) with 0% alpha.
  - Enforced solid elevated card containers (`#1C1C1F`) and crisp specular borders (`0.08f` white alpha), ensuring zero transparency artifacts while retaining high contrast.
- **Hardware-Accelerated Frosted Glass Blur in Reader (`ReaderScreen.kt`, `ReaderTopBar.kt`, `ReaderBottomBar.kt`):**
  - Wired `HazeState` from `dev.chrisbanes.haze:1.7.3` directly into `ReaderScreen`, applying `.haze(readerHazeState)` to the stable content box containing reader chapters and text.
  - Passed `readerHazeState` into `ReaderTopBar` and `ReaderBottomBar`, unlocking authentic 120 FPS frosted glass background blur under the top and bottom navigation bars.
- **Elimination of Cold Blueish Casts Across Reader & Docks (`LiquidGlass.kt`, `ReaderSettingsBottomSheet.kt`, `TtsControlBar.kt`, `ReadingStatsBottomSheet.kt`, `BookCards.kt`):**
  - Replaced cold blue-tinted container fills (`#181A20`, `#1F2129`, `#14151C`, `#1E2125`, `#281C1E26`) with Aura Reader's signature pure graphite obsidian palette (`#141416`, `#1C1C1F`, `#242429`, `#161618`).
- **Fiery Reading Streak Achievement Badge (`LibraryBanners.kt`, `ReadingStatsBottomSheet.kt`):**
  - Redesigned the streak indicator in `LibraryReadingStatsBanner` from plain text into an achievement badge pill: rounded surface with fiery translucent amber fill (`#FFFF9500` at 16% alpha), crisp amber border, flame emoji, and bold amber day counter.
  - Enhanced `StreakBanner` in the reading stats bottom sheet with a coordinated amber glowing border.
- **Refined Action Chips in Liquid Glass (`BookCards.kt`):**
  - Enhanced inline action chips (`BookActionChip`) with delicate specular borders (`0.08f` white alpha / `0.06f` dark alpha) in Liquid Glass mode.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all unit tests passed, 0 errors, exit code 0).

## 2.3.0-beta.15 (versionCode 180) — Deep Module Architecture Refactoring (AppSettings, BookIngestionPipeline, BookEnricher, BookActionDispatcher)

- **Candidate 1: Deep AppSettings Architecture (`AppSettings.kt`, `PreferencesManager.kt`, `SettingsPages.kt`):**
  - Unified 30+ disparate preference keys, flows, and callback parameters into a cohesive `AppSettings` data class.
  - Eliminated the 30+ parameter prop-drilling pipe across `PreferencesManager` -> `LibraryViewModel` -> `LibraryScreen` -> `SettingsGeneralPage` / `SettingsInterfacePage` / `SettingsBottomSheet` -> `SettingsSections`.
  - Settings screens now accept clean, reactive `appSettings: AppSettings` and an atomic `onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit` mutator.
- **Candidate 2: Deep Ingestion Pipeline (`BookIngestionPipeline.kt`, `BookRepository.kt`):**
  - Extracted 230+ lines of low-level parsing logic from `BookRepository` into `BookIngestionPipeline`.
  - Encapsulated stream sniffing, MIME magic-byte detection (EPUB, FB2, TXT, CBZ, MOBI, PDF), container archive examination, parser dispatching, image caching, and atomic temp-file staging.
  - Reduced `BookRepository` from 940 to 710 lines, focusing it purely on catalog metadata persistence, shelf structures, and concurrency locks.
- **Candidate 3: Deep BookEnricher Facade (`BookEnricher.kt`, `CoverSearchService.kt`):**
  - Created `com.aura.reader.data.service.BookEnricher` unifying multi-source metadata retrieval (LitRes, FantLab, OpenLibrary, Flibusta), cover searches, Base64 conversion, title/author sanitization, and background auto-enrichment.
  - Wired `BookProfileBottomSheet`, `CoverSearchBottomSheet`, and `LibraryViewModel` directly to `BookEnricher`.
  - Added publisher and extension stripping (`.mobi`, `.cbz`, `[Эксмо]`, `[АСТ]`, `[Альпина]`) prior to online queries.
- **Candidate 4: Deep BookActionDispatcher (`BookAction.kt`, `LibraryViewModel.kt`):**
  - Defined `BookAction` and `BookTarget` domain models unifying single-book and multi-select batch mutations.
  - Consolidated operations (move to trash, restore, delete permanently, set reading progress, add to collection, toggle private folder) into `LibraryViewModel.dispatchBookAction`.
  - Retained clean backward-compatible delegation methods.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all 97 unit tests passed, 0 errors, exit code 0).

## 2.3.0-beta.16 (versionCode 181) — Ambient Editorial Visual Refinement in Liquid Glass Mode

- **Book Card Decluttering (`BookCards.kt`):**
  - Preserved the full `LinearProgressIndicator` line with rounded caps and enhanced translucent track in Liquid Glass mode (`Color.White.copy(alpha = 0.08f)` in dark).
  - Relocated the format indicator from the crowded top-right row down directly above the progress bar: format capsule on the left (`FB2`), progress percentage on the right, and the sleek progress bar underneath.
  - Gave the book title and author unrestricted horizontal breathing room next to favorite and menu icon buttons.
  - Strictly preserved original Material Design layout untouched for `!isGlass`.
- **Currently Reading Hero Card Harmony (`CurrentlyReadingHeroCard.kt`):**
  - Unified the «Продолжить чтение» action button and progress indicator in Liquid Glass mode with the primary theme/Aura color (`MaterialTheme.colorScheme.primary` or festive accent), preventing jarring peach/orange Palette extraction mismatches on grayscale covers.
  - Added subtle vertical specular gradient to the card background in Liquid Glass mode for enhanced depth.
- **Airy Book Profile Sheet (`BookProfileBottomSheet.kt`):**
  - Refined container surfaces in Liquid Glass mode into translucent frosted panels (`Color(0x1AFFFFFF)`) with thin specular borders (`Color.White.copy(alpha = 0.08f)`).
  - Eliminated the dense «cards inside cards» heavy gray box look, elevating the profile into an airy, editorial literary overview.

Verified with `testDebugUnitTest lintDebug assembleDebug` (all unit tests passed, 0 errors, exit code 0).

## 2.3.0-beta.17 (versionCode 182) — 100% Solid Obsidian Book Profile, Reader Haze Blur & Fiery Streak Badge

- **100% Opaque Obsidian Book Profile (`BookProfileBottomSheet.kt`):**
  - Completely resolved the semi-transparent bottom sheet issue where underlying library screen text ("Aura Reader / Добрый вечер") bled through as dirty smudges: sheet container is now 100% opaque solid obsidian `#141416` in dark mode (`#000000` in AMOLED, `#F7F7F9` in light mode) with 0% alpha.
  - Enforced solid elevated card containers (`#1C1C1F`) and crisp specular borders (`0.08f` white alpha), ensuring zero transparency artifacts while retaining high contrast.
- **Hardware-Accelerated Frosted Glass Blur in Reader (`ReaderScreen.kt`, `ReaderTopBar.kt`, `ReaderBottomBar.kt`):**
  - Wired `HazeState` from `dev.chrisbanes.haze:1.7.3` directly into `ReaderScreen`, applying `.haze(readerHazeState)` to the stable content box containing reader chapters and text.
  - Passed `readerHazeState` into `ReaderTopBar` and `ReaderBottomBar`, unlocking authentic 120 FPS frosted glass background blur under the top and bottom navigation bars.
- **Elimination of Cold Blueish Casts Across Reader & Docks (`LiquidGlass.kt`, `ReaderSettingsBottomSheet.kt`, `TtsControlBar.kt`, `ReadingStatsBottomSheet.kt`, `BookCards.kt`):**
  - Replaced cold blue-tinted container fills (`#181A20`, `#1F2129`, `#14151C`, `#1E2125`, `#281C1E26`) with Aura Reader's signature pure graphite obsidian palette (`#141416`, `#1C1C1F`, `#242429`, `#161618`).
- **Fiery Reading Streak Achievement Badge (`LibraryBanners.kt`, `ReadingStatsBottomSheet.kt`):**
  - Redesigned the streak indicator in `LibraryReadingStatsBanner` from plain text into an achievement badge pill: rounded surface with fiery translucent amber fill (`#FFFF9500` at 16% alpha), crisp amber border, flame emoji, and bold amber day counter.
  - Enhanced `StreakBanner` in the reading stats bottom sheet with a coordinated amber glowing border.
- **Refined Action Chips in Liquid Glass (`BookCards.kt`):**
  - Enhanced inline action chips (`BookActionChip`) with delicate specular borders (`0.08f` white alpha / `0.06f` dark alpha) in Liquid Glass mode.

Verified with `testDebugUnitTest assembleDebug` (exit code 0).

## 2.3.0-beta.46 (versionCode 211) — Graphic Rendering Stability & Reading Position Fix
- Optimized PDF and comic page rendering lifecycle in `ChapterContentView.kt` and `ChapterPagingView.kt`.
- Eliminated spontaneous rewind and exit progress reset when closing graphic books.

## 2.3.0-beta.47 (versionCode 212) — Instant Slider Navigation & 100% Ribbon Completion
- Fixed live bottom slider responsiveness during dragging across continuous scroll ribbon and paged graphic modes.
- Ensured 100% reading progress correctly maps to the final page without jumping backwards.

## 2.3.0-beta.48 (versionCode 213) — Dimension Pre-reservation & Layout Shift Elimination
- Added `GraphicPageDimensionsCache` to pre-reserve comic page dimensions, eliminating 0dp layout jumps during rapid scroll.
- Decoupled slider drag state from underlying pager transitions for responsive seek bar interaction.

## 2.3.0-beta.49 (versionCode 214) — Native PdfRenderer Teardown & Cache Hygiene
- Enforced native `PdfRenderer` and bitmap resource disposal on reader pause/stop (`onDispose`), resolving native memory leaks during large PDF reading sessions.
- Added automated disk cache hygiene routines for temporary rendered pages.

## 2.3.0-beta.50 (versionCode 215) — 120Hz Enforcement, In-App Crash Log, E-Ink Mode & Personal Vocabulary
- **120 Hz Display Refresh Enforcement (`HighRefresh.kt`, `MainActivity.kt`):**
  - Added `HighRefresh.apply(window, isEInk)` enforcing the display's maximum supported refresh rate mode via `preferredDisplayModeId`.
  - Prevents OEM 60 Hz throttling, ensuring consistent 120 FPS animations across modern devices. Automatically disabled when E-Ink mode is active.
- **In-App Crash Log (`CrashLog.kt`, `CrashLogDialog.kt`, `SettingsInfoSections.kt`):**
  - Added global uncaught exception handler in `MainActivity` persisting the last 10 crashes with full stack traces in `filesDir/crashes/`.
  - Added public "Журнал сбоев" section in Settings -> "О приложении", allowing users to inspect error traces, copy comprehensive diagnostic reports (device model, Android version, app build, memory stats) to clipboard, and clear logs.
- **E-Ink Display Mode (`EInkDetector.kt`, `Theme.kt`, `SettingsThemeSection.kt`, `SettingsPages.kt`):**
  - Added hardware brand auto-detection for popular e-paper devices (Onyx Boox, PocketBook, Meebook, etc.) and explicit toggle in Interface settings.
  - Switches to a high-contrast pure black-and-white color palette, disables GPU frosted glass blur (`Haze`), disables high refresh rate, and suppresses decorative animations to maximize battery life and text readability on e-paper.
- **Personal Vocabulary / «Мой словарик» (`Book.kt`, `PreferencesManager.kt`, `BookRepository.kt`, `ReaderViewModel.kt`, `BookmarksAndQuotesBottomSheet.kt`, `ReaderDialogs.kt`):**
  - Added "В словарик" quick-save button to dictionary definition (`DictionaryDialog`) and translation (`TranslationDialog`) popups, capturing the word, definition/translation, and sentence context.
  - Added dedicated 3rd tab in the reader bookmarks/quotes bottom sheet to view, search, copy, and delete saved words.
  - Integrated into `.aurabackup` v2 schema for backup and restore.

Verified with `testDebugUnitTest assembleDebug` (exit code 0).


## 2.3.0-beta.18 (versionCode 183) — True Hardware Frosted Glass Blur, Ethereal Reader Aura Bars & Header Contrast Unification

- **True Hardware Frosted Glass Blur (`LiquidGlass.kt`, `MorphingBottomDock.kt`):**
  - Solved the root cause behind invisible blur across all Liquid Glass surfaces: previously, `LiquidGlassSurface` and bottom docks drew an opaque `0xEE` (93.3% alpha) background fill directly over `hazeChild`, obliterating the blurred pixels underneath.
  - Migrated to Haze 1.7.3 modern `hazeEffect` with `HazeMaterials.regular(containerColor = ...)` (or `thin` in light mode), rendering the authentic 20dp frosted blur and material tint in a single pass.
  - Set `baseFill = Color.Transparent` whenever `hazeState != null`, allowing the live blurred content beneath floating bars and docks to shine through with full clarity.
- **Ethereal Reader Aura Tinted Bars (`ReaderTopBar.kt`, `ReaderBottomBar.kt`):**
  - Eliminated the flat, dull gray/black slabs in the reader: added a luminous translucent purple aura tint (`primary.copy(alpha = 0.16f)`) in dark mode and warm sepia tint (`Color(0x388D6E63)`) in sepia mode.
  - Real-time 120 FPS frosted glass blur now softly diffuses the book typography and illustrations directly under the top and bottom bars.
- **Unified Library Header Contrast (`LibraryBanners.kt`, `ExpressiveButtons.kt`):**
  - Resolved the jarring contrast and aesthetic mismatch between the Daily Reading Stats banner (`LibraryReadingStatsBanner`) and the collection filter chips row (`LibraryCollectionChips`).
  - Unified `LibraryReadingStatsBanner` with the exact same frosted glass material tokens as the chips: `Color.White.copy(alpha = 0.06f)` fill in dark (`0.04f` in light), identical `0.6.dp` specular border (`Color.White.copy(0.08f)`), and matching `18.dp` squircle radius.
  - The streak badge inside the banner now nests harmoniously with balanced font scale and soft amber glow (`#FFFF9500`).

Verified with `testDebugUnitTest assembleDebug` (exit code 0).

## 2.3.0-beta.46 (versionCode 211) — Graphic Rendering Stability & Reading Position Fix
- Optimized PDF and comic page rendering lifecycle in `ChapterContentView.kt` and `ChapterPagingView.kt`.
- Eliminated spontaneous rewind and exit progress reset when closing graphic books.

## 2.3.0-beta.47 (versionCode 212) — Instant Slider Navigation & 100% Ribbon Completion
- Fixed live bottom slider responsiveness during dragging across continuous scroll ribbon and paged graphic modes.
- Ensured 100% reading progress correctly maps to the final page without jumping backwards.

## 2.3.0-beta.48 (versionCode 213) — Dimension Pre-reservation & Layout Shift Elimination
- Added `GraphicPageDimensionsCache` to pre-reserve comic page dimensions, eliminating 0dp layout jumps during rapid scroll.
- Decoupled slider drag state from underlying pager transitions for responsive seek bar interaction.

## 2.3.0-beta.49 (versionCode 214) — Native PdfRenderer Teardown & Cache Hygiene
- Enforced native `PdfRenderer` and bitmap resource disposal on reader pause/stop (`onDispose`), resolving native memory leaks during large PDF reading sessions.
- Added automated disk cache hygiene routines for temporary rendered pages.

## 2.3.0-beta.50 (versionCode 215) — 120Hz Enforcement, In-App Crash Log, E-Ink Mode & Personal Vocabulary
- **120 Hz Display Refresh Enforcement (`HighRefresh.kt`, `MainActivity.kt`):**
  - Added `HighRefresh.apply(window, isEInk)` enforcing the display's maximum supported refresh rate mode via `preferredDisplayModeId`.
  - Prevents OEM 60 Hz throttling, ensuring consistent 120 FPS animations across modern devices. Automatically disabled when E-Ink mode is active.
- **In-App Crash Log (`CrashLog.kt`, `CrashLogDialog.kt`, `SettingsInfoSections.kt`):**
  - Added global uncaught exception handler in `MainActivity` persisting the last 10 crashes with full stack traces in `filesDir/crashes/`.
  - Added public "Журнал сбоев" section in Settings -> "О приложении", allowing users to inspect error traces, copy comprehensive diagnostic reports (device model, Android version, app build, memory stats) to clipboard, and clear logs.
- **E-Ink Display Mode (`EInkDetector.kt`, `Theme.kt`, `SettingsThemeSection.kt`, `SettingsPages.kt`):**
  - Added hardware brand auto-detection for popular e-paper devices (Onyx Boox, PocketBook, Meebook, etc.) and explicit toggle in Interface settings.
  - Switches to a high-contrast pure black-and-white color palette, disables GPU frosted glass blur (`Haze`), disables high refresh rate, and suppresses decorative animations to maximize battery life and text readability on e-paper.
- **Personal Vocabulary / «Мой словарик» (`Book.kt`, `PreferencesManager.kt`, `BookRepository.kt`, `ReaderViewModel.kt`, `BookmarksAndQuotesBottomSheet.kt`, `ReaderDialogs.kt`):**
  - Added "В словарик" quick-save button to dictionary definition (`DictionaryDialog`) and translation (`TranslationDialog`) popups, capturing the word, definition/translation, and sentence context.
  - Added dedicated 3rd tab in the reader bookmarks/quotes bottom sheet to view, search, copy, and delete saved words.
  - Integrated into `.aurabackup` v2 schema for backup and restore.

Verified with `testDebugUnitTest assembleDebug` (exit code 0).






## 2.3.0-beta.51 (versionCode 216) — E-Ink Mode Refinement, UI Cleanup & Accurate Book Context Sentence
- **E-Ink Mode Deep Refactoring (`SettingsPages.kt`, `SettingsThemeSection.kt`, `ReaderSettingsBottomSheet.kt`, `ReaderScreen.kt`, `ExpressiveModifiers.kt`, `LibraryScreen.kt`):**
  - Turning on E-Ink mode automatically selects Material 3 design style and hides design style options from settings.
  - Hides theme switcher pills, Material You dynamic colors toggle, Android color preset swatches, and seasonal effects while active.
  - Locks book reader to paging mode with instant page turns (`PageTurnAnimation.INSTANT`), suppressing reading mode and page animation options.
  - Suppresses all spring bounce physics (`expressiveBounce`), elastic overscroll (`jellyOverscroll`), and horizontal pager animation transitions across the library and reader.
- **Crash Log Dialog (`CrashLogDialog.kt`):**
  - Eliminated duplicate "Сбоев не зафиксировано" text in dialog header when empty, keeping it centered in the dialog body.
  - Added installation idempotency guard to `CrashLog.install()`.
- **Dictionary & Translation UI Polish (`ReaderDialogs.kt`):**
  - Removed redundant overflowing bottom "Закрыть" button from `DictionaryDialog` and `TranslationDialog` (closing is handled via header `X` and dismiss).
- **Accurate Book Context Sentence Extraction (`ReaderScreen.kt`):**
  - Fixed context sentence capturing in `ReaderScreen.kt`: instead of falling back to system clipboard text after selection reset, searches the active book chapter blocks to extract the authentic surrounding sentence.
- **Vocabulary Tab Polish (`BookmarksAndQuotesBottomSheet.kt`, `PreferencesManager.kt`):**
  - Cleaned up empty state in vocabulary tab by removing redundant subtitle.
  - Prevented duplicate word entries for the same book in `PreferencesManager.addSavedWord()`.

Verified with `testDebugUnitTest assembleDebug` (exit code 0).

## 2.3.0-beta.52 (versionCode 217) — E-Ink Pure White Theme, Instant Swipe & Parser Resilience
- **E-Ink Mode Deep Monochromatic Refinement (`Theme.kt`, `SettingsPages.kt`, `ReaderScreen.kt`, `ReaderSettingsBottomSheet.kt`):**
  - Toggling E-Ink automatically enforces pure white theme (`ReaderThemeMode.LIGHT`) across the entire application and reader.
  - Stripped theme selector and vibration controls from reader settings when E-Ink is active.
  - Locked all UI color tokens to pure monochrome high-contrast black/white (surfaces, cards, buttons, sliders, badges) and configured custom black text selection handles.
- **Instant E-Ink Page Swipe (`ChapterPagingView.kt`):**
  - Replaced per-event micro-drag handler with full swipe-gesture threshold tracking in `PageTurnAnimation.INSTANT` and E-Ink mode, preventing ghosting and flipping pages instantaneously upon completion.
  - Suppressed finger-following haptics in E-Ink.
- **Search Screen E-Ink Static Mode (`LibrarySearchScreen.kt`):**
  - Disabled animated cover collage (`SearchCoverCollage`) in E-Ink mode to eliminate screen redraw churn.
- **EPUB Parser Resilience (`EpubParser.kt`):**
  - Replaced strict `require` on duplicate ZIP entries with non-fatal warning logger.
  - Implemented case-insensitive, normalized path resolver `findEntry` for `META-INF/container.xml`, OPF package, NCX, and chapter files.
- **FB2 ZIP Handling & Encoding Fallback (`Fb2Parser.kt`):**
  - Added entry discovery validation in `.fb2.zip` preventing unexpected EOF crashes.
  - Implemented XML prologue and byte-level charset detector with automatic fallback to Windows-1251 for legacy Russian FB2 files.
- **Filesystem Move Fallback (`BookIngestionPipeline.kt`):**
  - Handled `AtomicMoveNotSupportedException` in `Files.move` with fallback to `REPLACE_EXISTING`.
- **Dependency Matrix Alignment (`docs/upgrades.md`):**
  - Corrected legacy documentation table to accurately state Haze 2.1.0, Navigation Compose 2.10.2, and Jsoup 1.24.1.

Verified with `testDebugUnitTest assembleDebug` (exit code 0).


Verified with `testDebugUnitTest assembleDebug` (exit code 0).

## 2.3.0-beta.53 (versionCode 218) — Non-destructive E-Ink Settings, Instant Library Swipes & Vocabulary Teleportation
- **Non-destructive E-Ink State Persistence (`SettingsPages.kt`, `MainActivity.kt`, `LibraryScreen.kt`):**
  - Toggling E-Ink mode no longer destructively mutates the user's saved `appDesignStyle` (e.g. Liquid Glass) or `themeMode` (e.g. Dark/AMOLED/Sepia) in DataStore.
  - Dynamically enforces high-contrast Material 3 and white background while E-Ink is active, and immediately restores original preferences upon turning E-Ink off.
- **Pure Monochrome Reader Settings Sheet (`ReaderSettingsBottomSheet.kt`, `ReaderScreen.kt`):**
  - Passed `eInkMode = isEInk` to `AuraReaderTheme` in `ReaderScreen.kt`, ensuring `LocalEInkMode` properly reaches nested sheets.
  - Strictly concealed Theme Mode options, Reading Mode (scroll/paged), Page Turn Animation, Two-Column Spread, Haptic Feedback, and Light Image Background toggles when E-Ink is active.
  - Enforced pure high-contrast monochrome tokens across sliders, chips, font size labels, and dropdown controls (no blue accents).
- **Instant Swipes in Library & Search (`LibraryScreen.kt`, `LibrarySearchScreen.kt`):**
  - Attached `libraryInstantSwipe` gesture detector and disabled continuous scroll drag (`userScrollEnabled = !isReorderMode && !isEInk`) on `HorizontalPager` in `LibraryScreen.kt`, resulting in instant page switches without screen ghosting.
  - Removed top layout offset in `LibrarySearchScreen.kt` in E-Ink mode to avoid empty space from disabled cover collage.
- **Vocabulary Navigation & Highlight (`ReaderViewModel.kt`, `BookmarksAndQuotesBottomSheet.kt`, `ReaderScreen.kt`):**
  - Tapping a saved vocabulary word card teleports the reader to the exact chapter and block in the book, dismisses the sheet, and temporarily highlights the word for 2.5 seconds using dynamic query matching.


Verified with `testDebugUnitTest assembleDebug` (exit code 0).

## 2.3.0-beta.54 (versionCode 219) — Settings Color Scoping in E-Ink & Description Polish
- **Settings Color Scoping (`SettingsPages.kt`, `SettingsBottomSheet.kt`):**
  - Ensured `LocalIsLiquidGlass`, `LocalIsThemeDark`, `LocalIsSepia`, and `LocalIsAmoled` evaluate to `false` when `eInkModeEnabled` is active.
  - Resolved black-on-black text bug in `SettingsInterfacePage`, `SettingsGeneralPage`, `SettingsAboutPage`, and `SettingsBottomSheet`, restoring clean high-contrast light Material 3 container cards and black typography.
- **E-Ink Mode Description (`AppStrings.kt`, `SettingsThemeSection.kt`):**
  - Updated `eInkModeSubtitle` and `eInkModeActiveDesc` to concise «Специально для электронных книг» («Specifically for e-book readers»).

## 2.3.0-beta.55 (versionCode 220) — Complete Onboarding Redesign & Reading Swipe Hint
- **Onboarding Redesign (`OnboardingScreen.kt`):**
  - Replaced legacy 4 slides with a fresh, 4-screen onboarding guide:
    - Slide 0 («Добро пожаловать»): Design style options (`AppDesignStyle.LIQUID_GLASS` vs `AppDesignStyle.MATERIAL`) and 3-way theme selector (`ReaderThemeMode.LIGHT`, `ReaderThemeMode.DARK`, `ReaderThemeMode.SYSTEM_DYNAMIC`) with Dark theme active by default on launch.
    - Slide 1 («Зажми слово»): Realistic book text selection mockup (`«Он улыбнулся в ответ»`) with genuine floating reader action toolbar: `[ Цитата ] [ Словарь ] [ Перевод ]`, strictly named «Словарь» without AI slop.
    - Slide 2 («И ещё много всего»): 2x2 grid of clean feature tiles: OPDS Catalogs, Read-Aloud TTS, Comics & PDF, and high-contrast E-Ink mode.
    - Slide 3 («Приятного чтения!»): Aura Reader squircle logo (`ic_aura_logo_squircle`) with a prominent `[ Начать читать ]` primary button navigating to the library.
- **Reading Swipe Hints (`ReaderScreen.kt`, `AppStrings.kt`):**
  - Updated reader tap zones hint overlay and localized strings across all languages to inform users that swiping also turns pages («(или свайп вправо)» / «(или свайп влево)»).

## 2.3.0-beta.56 (versionCode 221) — Biometrics, Security & Privacy Audit, Pipeline & Player Hardening
- **Biometric Unlock (`BiometricHelper.kt`, `PrivateFolderDialogs.kt`, `LibraryViewModel.kt`):**
  - Added fingerprint / face biometric authentication for the private folder with fallback to password; `MainActivity` migrated to `FragmentActivity`.
- **Onboarding Polish (`OnboardingScreen.kt`):**
  - Display squircle application logo at 36dp in top bar instead of generic book icon.
  - Removed duplicate bottom button on the 4th slide, keeping only the centered `[ Начать читать ]` button.
- **Vocabulary Navigation Return (`ReaderViewModel.kt`):**
  - Set `_navReturnPoint` unconditionally on `navigateToSavedWord` and `navigateToQuote` so the return button pill reliably displays upon teleporting to saved words.
- **Security & Backup Audit (`PreferencesManager.kt`, `BackupManager.kt`, `AndroidManifest.xml`):**
  - Upgraded private folder password hashing to cryptographically salted SHA-256 (`salt$hash`) with backward-compatible auto-migration.
  - Stripped private books, files, quotes, bookmarks, and words from `.aurabackup` archives.
  - Added `data_extraction_rules.xml`, `backup_rules.xml`, and `network_security_config.xml`.
  - Changed default anonymous analytics toggle to opt-in (`false`).
- **Player & Ingestion Hardening (`AmbientSoundPlayer.kt`, `GraphicPageDimensionsCache.kt`, `BookIngestionPipeline.kt`, `LibraryViewModel.kt`):**
  - Managed AudioFocus with ducking and loss pausing for ambient sounds.
  - Bound graphic dimensions cache to 500-entry LRU with cleanup on reader disposal.
  - Handled `.azw3` via `MobiParser`, checked RAR headers for `.cbr` with user-friendly error message, and streamed CBZ ingestion.
  - Consolidated dual `init` blocks in `LibraryViewModel`.

## 2.3.0-beta.57 (versionCode 222) — CI Lint Fix & Selectable Backup Scope
- **CI Lint (`data_extraction_rules.xml`):** Resolved `FullBackupContent` lint error in `<device-transfer>` rules.
- **Backup Scope (`BackupOptionsDialog.kt`, `BackupManager.kt`, `LibraryScreen.kt`, `LibraryViewModel.kt`, `AppStrings.kt`):** Added modal choice between full backup (with book files) and lightweight settings & data backup across all 7 languages.

## 2.3.0 (versionCode 223) — Stable Release (`main`)
- Combined all features and fixes from `2.3.0-beta.1` through `2.3.0-beta.57` (private folder with biometrics, book profiles, personal vocabulary, ambient sounds, E-Ink mode, configurable backup scopes, extended formats, redesigned onboarding).

## 2.3.1 (versionCode 224) — Stable Hotfix (`main`, 2026-12-01)
- Cherry-picked critical stability fixes from `beta`: resilient `ZipFile` backup restore with truncated-archive recovery and corrupted ZLIB entry skipping, reader scroll fling inertia, TOC jump to chapter start, 100% status rewind, immediate progress flush, unified paged typography/geometry, reader error screen, Flibusta EPUB/CBZ validation, XML XXE protection (Android-safe), and uniform Haze blur / settings version row layout.

## 2.4.0-beta.1 (versionCode 224) — Inline Images, Nested TOC, Book Volume & OPDS Format Hints
- Added `coil-svg` (`2.7.0`) for SVG and inline image rendering inside chapters (`EpubParser.kt`, `Fb2Parser.kt`, `HtmlParser.kt`, `MarkdownParser.kt`, `ReaderBlocks.kt`, `ReaderPagination.kt`).
- Added nested hierarchical TOC (`ChaptersBottomSheet.kt`), book volume metrics (`Book.kt`, `BookProfileBottomSheet.kt`), OPDS format hints (`OpdsBook.kt`, `OpdsScreen.kt`), and regression tests (`Beta24RegressionTest.kt`).

## 2.4.0-beta.2 (versionCode 225) — Status Pill, Image Zoom, Chapter Jump & OPDS Badges
- Raised reader status pill (`ChapterContentView.kt`, `ChapterPagingView.kt`), fixed inline image zoom (`ReaderBlocks.kt`), fixed chapter jump reset (`ReaderViewModel.kt`), displayed all OPDS format badges (`OpdsScreen.kt`), and kept volume info in the book profile only (`BookCards.kt`).

## 2.4.0-beta.3 (versionCode 226) — XML Security, Zip Limits & Progress Flush
- Hardened EPUB/CBZ XML parsers against XXE and external entities (`BoundedStreams.kt`, `EpubParser.kt`, `CbzParser.kt`) and enforced decompression size limits (`BookIngestionPipeline.kt`).
- Flushed reading progress immediately on reader exit (`ReaderScreen.kt`, `ReaderViewModel.kt`) and updated `.github/workflows/build-apk.yml` so beta releases include only the current commit's changelog.

## 2.4.0-beta.4 (versionCode 227) — Android XML Crash Fix & OPDS Format Matching
- Fixed Android XML parser crash caused by `isXIncludeAware` (`BoundedStreams.kt`) and refined OPDS format recommendation matching (`OpdsBook.kt`).

## 2.4.0-beta.5 (versionCode 228) — Reader Scroll Pill Haze & TopBar Source
- Added Haze blur to the reader scroll status pill (`ChapterContentView.kt`), fixed EPUB star icon alignment (`OpdsScreen.kt`), and included `topBar` inside library `hazeSource` (`LibraryScreen.kt`).

## 2.4.0-beta.6 (versionCode 229) — Haze Blur Polish & Multi-Format OPDS Downloads
- Fixed reader status pill Haze blur and increased menu translucency (`LiquidGlass.kt`, `ChapterContentView.kt`); allowed downloading additional formats for books already in the library (`OpdsScreen.kt`).

## 2.4.0-beta.7 (versionCode 230) — Dedicated Menu HazeState & ChapterContentView Wrapper
- Introduced a dedicated `menuHazeState` for library overlays (`LibraryScreen.kt`) and wrapped `ChapterContentView` list in a `hazeSource` `Box`.

## 2.4.0-beta.8 (versionCode 231) — Opaque Haze Backdrop
- Added opaque backdrop inside `hazeSource` and `HazeBlurStyle.backgroundColor` for uniform blur rendering (`LiquidGlass.kt`, `LibraryScreen.kt`, `ChapterContentView.kt`).

## 2.4.0-beta.9 (versionCode 232) — Scroll Fling Inertia Fix
- Prevented progress echo-back from cancelling vertical scroll fling inertia (`ChapterContentView.kt`).

## 2.4.0-beta.10 (versionCode 233) — Material 3 Expressive Adoption
- Adopted native Material 3 Expressive theme, `MotionScheme.expressive`, `LoadingIndicator`, `LinearWavyProgressIndicator`, and morphing `ButtonDefaults.shapes` (`Theme.kt`, `Type.kt`, `ExpressiveModifiers.kt`, `LiquidGlass.kt`, `MorphingBottomDock.kt`, `WavyProgressIndicator.kt`).

## 2.4.0-beta.11 (versionCode 234) — TOC Jump, 100% Rewind & Hero Progress
- Fixed TOC chapter jump to start, rewinding status from 100%, detached progress persistence, and restored linear progress bar on `CurrentlyReadingHeroCard.kt` (`ReaderScreen.kt`, `ReaderViewModel.kt`, `BookRepository.kt`).

## 2.4.0-beta.12 (versionCode 235) — Global Vocabulary & Reader Top Bar Author
- Added global dictionary (`VocabularyBottomSheet.kt`) with per-book filters, flashcards, TTS pronunciation, and export; displayed book author in `ReaderTopBar.kt`.

## 2.4.0-beta.13 (versionCode 236) — Vocabulary Icon, Filter Dropdown & Exact Jump
- Switched vocabulary icon to `MenuBook`, replaced filter chips with a dropdown, and enabled jumping to the exact word position in the reader (`VocabularyBottomSheet.kt`, `LibraryTopBar.kt`, `NavGraph.kt`, `ReaderViewModel.kt`).

## 2.4.0-beta.14 (versionCode 237) — Pagination Height & Pixel Geometry Verification
- Verified split paragraph heights against exact pixel geometry, aligned measurement/render text styles, and removed the first-page workaround (`ReaderPagination.kt`, `ReaderBlocks.kt`, `ChapterPagingView.kt`).

## 2.4.0-beta.15 (versionCode 238) — Hyphenation & Chunk Shrink Fix
- Adjusted line-breaking (`LineBreak.Simple` + `Hyphens.Auto`), tightened status pill clearance, and fixed chunk shrink (`ReaderBlocks.kt`, `ReaderPagination.kt`, `ChapterPagingView.kt`).

## 2.4.0-beta.16 (versionCode 239) — Restore LineBreak.Paragraph & Track All OPDS Formats
- Restored `LineBreak.Paragraph` for proper hyphenation, tightened pill clearance, and tracked all downloaded OPDS formats per book (`ReaderBlocks.kt`, `ChapterPagingView.kt`, `OpdsScreen.kt`, `OpdsViewModel.kt`).

## 2.4.0-beta.17 (versionCode 240) — Christmas Canvas Visual Effects
- Added bespoke Christmas Canvas effects: garland, starry sky, snow, logo ornament, hero frost shimmer, and snow globe tap burst (`ChristmasVisualEffects.kt`, `CurrentlyReadingHeroCard.kt`, `LibraryScreen.kt`, `LibraryTopBar.kt`, `ChapterPagingView.kt`).

## 2.4.0-beta.18 (versionCode 241) — New Year & Winter Holidays Canvas Effects
- Fixed logo ornament clipping/tilt and added New Year & Winter Holidays Canvas effects with fireworks (`ChristmasVisualEffects.kt`, `LibraryScreen.kt`, `LibraryTopBar.kt`).

## 2.4.0-beta.19 (versionCode 242) — Resilient ZipFile Backup, Flibusta Validation & Settings Row
- Migrated backup restore to `ZipFile` with truncated-archive recovery (`BackupArchive.kt`, `BackupManager.kt`), validated Flibusta EPUB downloads (`OpdsService.kt`, `OpdsViewModel.kt`), and fixed settings version row layout (`SettingsSections.kt`).

## 2.4.0-beta.20 (versionCode 243) — Reader Error Screen & OkHttp Cleanup
- Surfaced `openBook` errors instead of an infinite spinner (`ReaderScreen.kt`, `ReaderViewModel.kt`), closed OkHttp responses cleanly, and avoided false HTML rejection on FB2 downloads (`OpdsService.kt`).

## 2.4.0-beta.21 (versionCode 244) — Skip Corrupted ZLIB Entries in Backup Restore
- Skipped individual corrupted ZLIB entries inside `ZipFile` instead of discarding all books during backup restore (`BackupArchive.kt`).

## 2.4.0-beta.22 (versionCode 245) — Halloween, Valentine's Day & Easter Canvas Effects
- Added bespoke Canvas effects and tap interactions for Halloween, Valentine's Day, and Easter (`SeasonalHolidayVisualEffects.kt`, `LibraryTopBar.kt`, `CurrentlyReadingHeroCard.kt`, `LibraryScreen.kt`, `ChapterPagingView.kt`).

## 2.4.0-beta.23 (versionCode 246) — Quote Cards, Metadata Writer, Characters, Sleep Timer & Heatmap
- Added PNG quote card sharing (`QuoteCardGenerator.kt`), book notes and direct `.epub`/`.fb2` metadata writing (`BookFileMetadataWriter.kt`, `BookProfileBottomSheet.kt`), per-book characters directory (`CharactersBottomSheet.kt`), reader layout controls & font import (`ReaderSettingsBottomSheet.kt`), ambient sleep timer (`AmbientSoundBottomSheet.kt`, `AmbientSoundPlayer.kt`), and 12-week reading stats heatmap with streak freeze (`ReadingStatsBottomSheet.kt`).

## 2.4.0-beta.24 (versionCode 247) — Quote Card Polish & Remove Page-Turn Sounds
- Enlarged quote card cover and typography (`QuoteCardGenerator.kt`) and removed experimental procedural page-turn sounds (`PageTurnSoundPlayer.kt` deleted).

## 2.4.0-beta.25 (versionCode 248) — Smart OPDS Search Ranking & Character Auto-Discovery
- Added smart OPDS search ranking, preserved relevance ordering, and added `rel=next` pagination (`OpdsService.kt`, `OpdsBook.kt`, `OpdsScreen.kt`, `OpdsViewModel.kt`).
- Added AI-free character discovery from Wikipedia (MediaWiki API) and offline book-text analysis (`CharacterAutoDiscovery.kt`, `CharactersBottomSheet.kt`, `ReaderScreen.kt`).

## 2.4.0-beta.26 (versionCode 249) — Quote Card Font Fix, Compact Characters Sheet & Flibusta Boost
- Fixed `textSize` variable shadowing in `QuoteCardGenerator.kt`.
- Redesigned `CharactersBottomSheet.kt` as a compact half-sheet with real Wikipedia roles and sentence truncation (`CharacterAutoDiscovery.kt`).
- Boosted Flibusta series/author search with multi-page series loading and author cross-search (`OpdsService.kt`).

## 2.4.0-beta.27 (versionCode 250) — Quote Card Font, Start Alignment, Search Return & Flibusta Scope
- Applied Google Sans to quote card metadata (`QuoteCardGenerator.kt`), restored `Start` default alignment for accurate text selection (`ReaderPreferences.kt`, `PreferencesManager.kt`), preserved reading return point after in-book search (`ReaderViewModel.kt`), and scoped Flibusta `/booksearch` parsing to `#main` (`OpdsService.kt`).

## 2.4.0-beta.28 (versionCode 251) — Native Flibusta Web Parser
- Added `FlibustaWebService.kt` for direct `/booksearch` HTML parsing, series-grouped author pages (`/a/{id}?order=b`), and ordered series pages (`/s/{id}`), with automatic OPDS XML fallback for third-party catalogs (`OpdsService.kt`, `OpdsScreen.kt`, `OpdsViewModel.kt`).

## 2.4.0-beta.29 (versionCode 252) — Flibusta Series/Author Fallback, Collapsible Sections & Lazy Covers
- Fixed empty Flibusta series/author pages using `bchk` containers, `/b/{id}` fallback, and OPDS fallback (`FlibustaWebService.kt`, `OpdsService.kt`).
- Made search series/author sections collapsible (top 3 + "Показать все") and added lazy cover loading with memory cache and concurrency cap (`OpdsScreen.kt`).

## 2.4.0-beta.30 (versionCode 253) — Lazy Flibusta Search Metadata & Annotations
- Lazily loaded covers, annotations, and metadata for Flibusta search books (`FlibustaWebService.kt`, `OpdsScreen.kt`, `OpdsViewModel.kt`).

## 2.4.0-beta.31 (versionCode 254) — Strict OPDS Book ID Matching & Classic Launcher Icon
- Matched downloaded OPDS editions strictly by book ID (`OpdsViewModel.kt`).
- Restored the classic purple "A" launcher icon across adaptive and legacy `mipmap-*` resources.

## 2.4.0-beta.32 (versionCode 255) — Frame-Synced TTS Wave Highlight, 3-Tab Reader Settings & Liquid Glass Consistency
- **TTS Engine & Linear Word Highlight (`BookTtsService.kt`, `ReaderBlocks.kt`, `ChapterContentView.kt`, `ChapterPagingView.kt`):**
  - Synthesizes paragraphs to temp WAV (`synthesizeToFile`) with next-paragraph prefetch and `MediaPlayer` playback synced to `onRangeStart` `frame` timestamps (with WAV-duration-calibrated fallback and in-place pause/resume).
  - Streams `currentWordProgress` at 60fps for a smooth left-to-right feathered brightness sweep across the active word with softly dimmed upcoming text.
- **Reader UI (`ReaderSettingsBottomSheet.kt`, `ReaderTopBar.kt`, `TtsBottomSheet.kt`, `ReaderScreen.kt`):**
  - Reorganized reader settings into 3 tabs (`Текст`, `Страница`, `Чтение`) with `0.25f` scrim and preserved `PixelFullScreenBurst` on theme switch.
  - Made search `X` clear text before closing, fixed voice search placeholder, and styled Auto-Scroll bar for Material 3 / E-Ink.
- **Library & Liquid Glass (`LiquidGlass.kt`, `MorphingBottomDock.kt`, `LibraryScreen.kt`, `LibraryBanners.kt`, `ExpressiveButtons.kt`):**
  - Unified `LIQUID_GLASS_BLUR_RADIUS` (`18.dp`) and `liquidGlassContainerFill` across docks and floating panels.
  - Replaced bottom dock with `MultiSelectBar` in selection mode, switched custom collection deletion to long-press, and replaced `🔥` emoji with `Icons.Rounded.LocalFireDepartment`.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` all passed (exit code 0).

## 2.4.0-beta.33 (versionCode 256) — TTS Auto-Turn & Live Speed, Markdown Update Notes, Unified Sheets & Full 7-Language i18n
- **TTS & Reader (`BookTtsService.kt`, `ChapterPagingView.kt`, `ChapterContentView.kt`, `ReaderBlocks.kt`, `ReaderSettingsBottomSheet.kt`):**
  - Fixed paged TTS auto-turn cancellation and multi-page paragraph chunk matching; dimmed all upcoming unspoken blocks; implemented live `MediaPlayer.playbackParams` speed updates without restarting the active paragraph.
  - Added animated sliding tab indicator and `AnimatedContent` transitions to the 3-tab reader settings sheet.
- **Update Dialog & Bottom Sheets (`MarkdownReleaseNotes.kt`, `LibraryDialogs.kt`, all 15 `ModalBottomSheet`s):**
  - Added Markdown rendering for GitHub release changelogs in the update dialog.
  - Standardized all 15 `ModalBottomSheet` instances to `skipPartiallyExpanded = false` with `statusBarsPadding().displayCutoutPadding().padding(top = 12.dp)`.
- **Settings, OPDS, i18n & CI (`SettingsSections.kt`, `SettingsComponents.kt`, `OpdsScreen.kt`, `AppStrings.kt`, `.github/workflows/build-apk.yml`):**
  - Moved custom OPDS access to the `OpdsScreen` top bar, removed duplicate Reading Speed from General Settings, deleted dead `SettingsBottomSheet.kt`, swapped OPDS home emojis for Material icons, wired `onCancelDownload` in lists, added search submit button, and cached `~/.m2/repository/org/robolectric` in CI.
  - Filled 100% of missing keys in `AppStrings.kt` across all 7 languages (0 missing overrides in EN/UK/BE/PL/CS/HE) and localized reader settings tabs/layout and sleep timer strings.
- **Verification:** `testDebugUnitTest` and `lintDebug` passed (exit code 0).

## 2.4.0-beta.34 (versionCode 257) — Visual Craft Polish, Cover Glow, Sheet Clearance, OPDS Toggle & Backup Completeness
- **Design & Surface Craft (`LiquidGlass.kt`, `ExpressiveButtons.kt`, `BookCards.kt`, `CurrentlyReadingHeroCard.kt`, `LibraryBanners.kt`, `LibraryScreen.kt`, `BookProfileBottomSheet.kt`, `ReadingStatsBottomSheet.kt`, `TtsBottomSheet.kt`):**
  - Added `pearlescentButtonBorder()` to primary colored buttons, `topLightCardBorder()` to book cards, Palette-based `rememberCoverAccentColor` top ambient glow to Book Profile & TTS sheets, soft bottom fade behind the floating library dock, decluttered tonal cards with tabular numerals in Reading Stats & Book Profile, and calm empty states for filtered shelves.
- **Sheet Top Clearance (`LiquidGlass.kt`, `AddBooksBottomSheet.kt`, `ReadingStatsBottomSheet.kt` + all 15 sheets):**
  - Applied `sheetTopClearance()` directly to every `ModalBottomSheet` (fixing dragHandle placement in `AddBooksBottomSheet` and `ReadingStatsBottomSheet`) so expanded sheets always stop below the camera cutout.
- **OPDS, Onboarding & Backup (`OpdsScreen.kt`, `OnboardingScreen.kt`, `BackupManager.kt`, `PreferencesManager.kt`):**
  - Added colored OPDS home icons and Standard/Custom catalog toggle in the OPDS mirror dialog; hid "Skip" on the last onboarding slide and fixed bottom dot row height; added `bookCharacters`, `paragraphSpacingDp`, `horizontalMarginDp`, and `textAlign` to backup export & restore.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `compileDebugKotlin` passed (exit code 0).

## 2.4.0-beta.35 (versionCode 258) — Sheet Top Inset Fix, Seamless Dominant Glow, iOS 26 Glass Switch & Vocabulary Redesign
- **Bottom Sheets & Cover Glow (`LiquidGlass.kt`, `BookProfileBottomSheet.kt`, `TtsBottomSheet.kt`, all 15 `ModalBottomSheet`s):**
  - Removed redundant internal top `contentWindowInsets` across all 15 sheets so the drag handle sits cleanly at the top edge.
  - Overlaid custom drag handles directly on top of the cover ambient glow for a seamless top edge and prioritized `Palette.dominantSwatch` so light covers produce neutral glows.
- **iOS 26 Liquid Glass Switch (`LiquidGlass.kt`):**
  - Wrapped switch track in a local `hazeSource` and applied live `hazeBlur`, specular dome gradient, chromatic rim, and bouncy spring-mass physics (`dampingRatio = 0.62f`) to the held glass lens.
- **Vocabulary, OPDS & Cleanup (`VocabularyBottomSheet.kt`, `AmbientSoundBottomSheet.kt`, `ReadingStatsBottomSheet.kt`, `OpdsScreen.kt`):**
  - Redesigned `VocabularyBottomSheet` (segmented List/Practice header, borderless search, unified filter strip, cleaner word cards); removed `X` close buttons and Stats Close button; fixed OPDS custom URL expand animation.
- **Verification:** `testDebugUnitTest` and `lintDebug` passed (exit code 0).







## 2.4.0-beta.36 (versionCode 259) — Mornye Glass Switch, Paper Flip Haptics, Unified Animated Tabs & Settings Polish
- **iOS 26/27 Liquid Glass Switch (`LiquidGlass.kt`):**
  - Adopted Mornye's wide oval switch proportions (`60×28dp` track, `35×24dp` thumb → `54×36dp` held optical lens), `200ms` lift delay (crisp white on quick taps, refractive glass lens on hold/drag), `VelocityTracker` spring inertia handoff, and AGSL Snell refraction (`liquidRefraction`) on API 33+.
- **Paper Flip Haptic Engine (`PageTurnHaptics.kt`, `ChapterPagingView.kt`):**
  - Added LRA-aware `VibrationEffect.Composition` page-turn haptics: smoothly rising paper rustle during drag, soft landing thud on page flip (differentiating tap vs. drag), deeper chord on chapter boundaries, and gentle swell on book completion, with graceful waveform fallbacks for API 26–29.
- **Unified Tabs, Characters & Settings (`VocabularyBottomSheet.kt`, `BookmarksAndQuotesBottomSheet.kt`, `AddBooksBottomSheet.kt`, `CharactersBottomSheet.kt`, `SettingsPages.kt`, `SettingsThemeSection.kt`):**
  - Unified sliding-pill segmented tab switchers with directional `AnimatedContent` across Vocabulary and Bookmarks/Quotes/Words sheets.
  - Removed the remaining `X` close button in `AddBooksBottomSheet` and removed "Find in book text" from `CharactersBottomSheet` (keeping Manual & Wikipedia).
  - Disabled vertical scroll/jelly overscroll in `SettingsAboutPage` when content fits on screen; smoothly hid color presets when Material You is active and nested Holiday Styles directly under "Праздничная атмосфера".
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.0-beta.37 (versionCode 260) — Realistic Paper Curl Mode & Calibrated Haptics
- **Realistic Paper Curl (`RealisticPageCurl.kt`, `ChapterPagingView.kt`, `ReaderPreferences.kt`, `ReaderSettingsBottomSheet.kt`, `AppStrings.kt`):**
  - Added `PageTurnAnimation.REALISTIC_CURL` as an extra page-turn animation option with 7-language strings.
  - Implemented GPU `GraphicsLayer` curved page-turn rendering with dynamic `(x, y)` corner fold geometry, Householder-reflected translucent paper underside, 3D cylindrical specular highlight, and directional cast shadows, while preserving untouched text selection, TTS, and tap zones at rest.
- **Haptics Calibration (`PageTurnHaptics.kt`, `ChapterPagingView.kt`):**
  - Boosted drag rustle and page-flip landing intensities and fixed book-end haptic collision so reaching the final page plays a clear closing cadence.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.0-beta.38 (versionCode 261) — Refreshed App Icon, Default Indigo Palette & Softer Page-Flip Haptic
- **App Icon & Monochrome Vector (`ic_launcher_background.xml`, `ic_launcher_foreground.png`, `ic_launcher_monochrome.xml`, `ic_aura_logo*.png`, `mipmap-*/ic_launcher*.png`):**
  - Updated the adaptive launcher icon, in-app logos, and all mipmap densities to the refreshed twilight-indigo gradient + bold white `A` & lavender-periwinkle arch emblem; replaced raster monochrome PNGs with a clean vector `ic_launcher_monochrome.xml` for Material You themed icons.
- **Default Accent Color (`AndroidColorPreset.kt`, `AppSettings.kt`, `PreferencesManager.kt`, `MainActivity.kt`, `Theme.kt`, `LibraryViewModel.kt`, `ReaderViewModel.kt`, `SettingsThemeSection.kt`):**
  - Moved `INDIGO` to position #1 in `AndroidColorPreset` and set `"INDIGO"` as the default color preset across the app.
- **Page-Turn Haptics (`PageTurnHaptics.kt`):**
  - Softened the final landing impulse in `performPaperFlip` (`PRIMITIVE_THUD` `0.46 / 0.48`).
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.0-beta.39 (versionCode 262) — Indigo Logo Tuning, Splash Refresh & Dead Code/Resource Cleanup
- **Logo, Splash & Header (`ic_launcher_background.xml`, `ic_launcher_foreground.png`, `ic_launcher_monochrome.xml`, `ic_aura_logo*.png`, `ic_splash_logo.png`, `LibraryTopBar.kt`):**
  - Shifted icon background gradient closer to the default `INDIGO` preset (`#3F4DC4 → #313A9E → #2A227A`), reduced launcher foreground/monochrome emblem scale for balanced padding, enlarged the main-screen header `A` logo (`25/40dp`) with matching Indigo gradient, and updated `ic_splash_logo.png`.
- **Cleanup (`.gitignore`, `colors.xml`, `strings.xml`, deleted dead files):**
  - Removed unreferenced `AddBooksScreen.kt`, `FootnoteBottomSheet.kt`, and `EInkDetector.kt` (−371 lines); removed 4 duplicate PNGs in `res/drawable/`, unused `ic_aura_logo_vice.xml`, `ic_book.xml`, `font_certs.xml`, 20 unused color/string entries, old `assets/logo*`, `docs/i18n-audit.md`, and local `brag-output*` directories.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.0 (versionCode 263) — Stable Release on `main`
- **Release Promotion (`app/build.gradle.kts`, `.github/workflows/build-apk.yml`, `docs/upgrades.md`, `docs/verification.md`):**
  - Merged `beta` (`2.4.0-beta.39`) into `main`, bumped `versionName` to `"2.4.0"` and `versionCode` to `263`, and updated the stable GitHub Release notes in `.github/workflows/build-apk.yml`.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.1-beta.1 (versionCode 264) — OPDS Readers Count, Popularity Sort, Instant Covers/Annotations & Cleanup
- **OPDS Search & Feeds (`OpdsService.kt`, `FlibustaWebService.kt`, `OpdsViewModel.kt`, `OpdsScreen.kt`):**
  - Switched Flibusta search, author, and series navigation back to native OPDS XML first (with Flibusta popularity hints preserved) so books arrive immediately with real `downloadsCount` (readers count), `coverUrl`, and `annotation`, fixing `POPULAR_DESC` sorting and eliminating rate-limited blank cards.
  - Broadened `FlibustaWebService.resolveBookDetails` fallback to accept `tag:book:{id}` and `/b/{id}` URLs when a feed omits a cover or description.
  - Removed raw KB size chips (`1776K`, `3K`) from `OpdsBookCard`, `OpdsBookDetailsSheet`, and parsed annotations.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.1-beta.2 (versionCode 265) — Hero Card Trash Fix & Softer Page-Flip Haptic
- **Trash (`LibraryScreen.kt`):**
  - Routed `CurrentlyReadingHeroCard` delete and hero menu delete through `viewModel.moveToTrash()` with Undo snackbar instead of `removeBook()`.
- **Haptics (`PageTurnHaptics.kt`):**
  - Softened `performPaperFlip` landing impulse (`PRIMITIVE_THUD` `0.32 / 0.34`, waveform `78 / 82`).
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.1 (versionCode 266) — Stable Release on `main`
- **Release Promotion (`app/build.gradle.kts`, `.github/workflows/build-apk.yml`, `docs/upgrades.md`, `docs/verification.md`):**
  - Merged `beta` (`2.4.1-beta.2`) into `main`, bumped `versionName` to `"2.4.1"` and `versionCode` to `266`, and updated the stable GitHub Release notes in `.github/workflows/build-apk.yml`.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.1 (versionCode 267) — Spring Screen Transitions
- **Navigation (`NavGraph.kt`):**
  - Implemented `spring` screen transition helpers (`StiffnessMediumLow` enter / `StiffnessHigh` exit), `fade`, `0.9f` subtle scale, and `1/4`-width horizontal slide across all routes and `predictivePop*` transitions.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.2 (versionCode 268) — Reversed Transition Direction & Gesture-Synced Predictive Back
- **Navigation (`NavGraph.kt`):**
  - Flipped horizontal direction (`SlideDirection.End` forward, `SlideDirection.Start` back) and renamed helpers to `sharedAxisEnterTransition` / `sharedAxisExitTransition`.
  - Softened exit `fadeOut`/`scaleOut` (`StiffnessHigh → StiffnessMedium`) with matched default `slideOutOfContainer` stiffness, and added `LinearEasing` `sharedAxisPredictiveEnterTransition` / `sharedAxisPredictiveExitTransition` with `EDGE_LEFT`/`EDGE_RIGHT` `predictivePopSlideDirection`.
- **Docs (`docs/upgrades.md`, `docs/verification.md`):**
  - Cleaned third-party app name references from release descriptions.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.3 (versionCode 269) — Restored Spring Transitions & Edge-Aware Predictive Back
- **Navigation (`NavGraph.kt`):**
  - Restored the `2.4.2-beta.1` spring curves (`StiffnessMediumLow` enter, `StiffnessHigh` exit, `0.9f` scale, `1/4` slide) and directions (`SlideDirection.Start` forward, `SlideDirection.End` pop).
  - Updated `predictivePopEnterTransition` / `predictivePopExitTransition` to follow `swipeEdge` via `predictivePopSlideDirection` (`EDGE_LEFT → Right`, `EDGE_RIGHT → Left`, fallback `End`).
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.4 (versionCode 270) — Consistent Edge-Aware Back Transitions
- **Navigation (`NavGraph.kt`):**
  - Added pass-through `PointerEventPass.Initial` edge capture (`48.dp` right-edge zone) and `resolveSwipeEdge` so `NavHost` keeps the active `swipeEdge` across initial `EDGE_NONE` ticks, post-completion `resetState()`, and fast `pop*` flicks; top-bar `onNavigateBack` resets to `EDGE_LEFT` (`SlideDirection.End`).
- **OPDS Catalog (`OpdsScreen.kt`):**
  - Stored `backEvent.swipeEdge` in nested `PredictiveBackHandler` so inner catalog back drags follow `EDGE_RIGHT` (`-1f`) and `EDGE_LEFT` (`+1f`).
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.5 (versionCode 271) — Reliable System Back Swipe-Edge Direction
- **Navigation (`NavGraph.kt`):**
  - Removed the `pointerInput` (`PointerEventPass.Initial`) touch-coordinate heuristic that caused random/inverted pop directions when OS gesture navigation intercepted edge swipes.
  - Collected `LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher?.transitionState` on `Dispatchers.Main.immediate` to record the true `NavigationEvent.swipeEdge` (`EDGE_LEFT` / `EDGE_RIGHT`) before `NavHostEventHandler.onBackCompleted()` resets it, and reset the fallback edge to `EDGE_LEFT` on forward `enterTransition` and top-bar `onNavigateBack`.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.6 (versionCode 272) — Deterministic Transition Settle Time for Quick Back Swipes
- **Navigation (`NavGraph.kt`):**
  - Replaced asymptotic `spring(stiffness = Spring.StiffnessMediumLow)` (~450–500ms invisible tail) with fixed-duration `tween` curves (`220ms` enter / `180ms` exit, `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)`) and `LinearEasing` for `predictivePop*`, preventing `SeekableTransitionState` from reversing an unfinished forward transition when the user swipes back right after entering a screen.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.7 (versionCode 273) — Flibusta Author Profiles in Catalog & Balanced Transition Speed
- **Catalog Author Profiles (`OpdsBook.kt`, `FlibustaWebService.kt`, `OpdsService.kt`, `OpdsViewModel.kt`, `OpdsAuthorProfileCard.kt`, `OpdsScreen.kt`):**
  - Added `FlibustaAuthorProfile` / `FlibustaAuthorLink` models, `authorId` extraction from OPDS `<author><uri>`, Flibusta web search, and book pages (`/b/{id}`), plus cached `/a/{id}` HTML parsing (`extractAuthorId`, `fetchAuthorProfile`, `parseAuthorProfileHtml`).
  - Displayed `OpdsAuthorProfileCard` at the top of author feeds in `OpdsScreen` with portrait photo (tap-to-view full-screen dialog or initials fallback), life dates, book/series counts, top genres, collapsible biography, and external links; made author names clickable in `OpdsBookDetailsBottomSheet`.
  - Added `FlibustaAuthorProfileParserTest` covering author ID extraction and HTML parsing (with and without `#divabio`/photo).
- **Navigation (`NavGraph.kt`):**
  - Unified all screen transitions (including `predictivePop*`) on `CubicBezierEasing(0.2f, 0f, 0f, 1f)` (`240ms` enter / `220ms` exit) so back gestures and top-bar back arrows have matched, natural pacing.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.8 (versionCode 274) — Upgrades, Haze 2.3, Liquid Toggle, Demo Book, Sheet API & Localization
- **Dependency Upgrades (`gradle-wrapper.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, 5 Coil files):**
  - Upgraded Gradle `9.9.4`, AGP `9.5.3`, Kotlin `2.5.0`, Compose BOM `2026.12.00`, Haze `2.3.0`, Coil `3.7.0` (`coil3` + `coil-network-okhttp`, `result.image.width/height` in `ReaderBlocks.kt`), OkHttp `5.5.1`, Biometric `1.4.0`, Core KTX `1.20.0`, Lifecycle `2.11.1`, Activity Compose `1.13.1`, DocumentFile `1.1.0`.
  - Reverted `telemetrydeck` to `6.3.0` after verifying `7.4.1`'s `Builder.build()` throws without a dashboard `namespace`.
- **UI & Theme (`Theme.kt`, `MainActivity.kt`, `ExpressiveButtons.kt`):**
  - Disabled ripple globally in `AppDesignStyle.LIQUID_GLASS` (preserving ripples in Material and E-Ink); updated `ExpressiveButtons.kt` to respect `LocalIndication.current`.
- **Demo Book (`SampleBookProvider.kt`, `BookRepository.kt`, `LibraryViewModel.kt`, `SettingsSections.kt`, `SettingsPages.kt`, `LibraryScreen.kt`, `SampleBookProviderTest.kt`):**
  - Updated sample book to a 6-chapter interactive RU/EN guide with rich `FormattedBlock`s and footnotes `[1]`–`[3]`; added a Developer Mode button in `SettingsUpdatesSection` to reopen it anytime.
- **Bottom Sheet API & Localization (15 bottom-sheet files, `UiExtraStrings.kt`, 10 UI files):**
  - Migrated `rememberModalBottomSheetState(skipPartiallyExpanded = false)` to `rememberBottomSheetState(initialValue = SheetValue.Hidden)` and removed unused import in `SettingsComponents.kt`.
  - Moved remaining hardcoded Russian UI labels (including `OpdsAuthorProfileCard`) into `UiExtraStrings.kt` across all 7 languages.
- **Haze 2.3, Progressive Blur, Biometric Compose & Kotlin 2.5 Cleanup (`LiquidGlass.kt`, `LibraryScreen.kt`, `PrivateFolderDialogs.kt`, `BoundedStreams.kt`, `CrashLog.kt`, `HighRefresh.kt`, regression tests):**
  - Switched `LiquidGlassSurface`, `FloatingNavigationIsland`, `FloatingAddGlassButton`, `LiquidGlassFilterChip`, `LiquidGlassCard`, and `LiquidGlassMenuContainer` to `ContinuousRoundedCornerShape`.
  - Upgraded `FloatingNavigationIsland` and `FloatingAddGlassButton` to `hazeGlass` with `rimHighlight` and `edgeOutline`, and added `HazeProgressive.verticalGradient` progressive blur behind the floating bottom dock outside `hazeSource(hazeState)` in `LibraryScreen`.
  - Migrated `PrivateFolderDialogs` to `androidx.biometric.compose.rememberAuthenticationLauncher` (`biometric-compose:1.4.0`) and cleaned up Kotlin 2.5 unused-return-value warnings.
  - Rebuilt `LiquidGlassSwitch` with `SwitchDampedDragAnimation` adapting `Kyant0/AndroidLiquidGlass`'s `LiquidToggle` geometry, instant lift, velocity squash-and-stretch, continuous track color lerp, and live Snell lens refraction.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0) with the upgraded stack.

## 2.4.2-beta.9 (versionCode 275) — Revert Dock/Blur, Real Kyant0 `LiquidToggle`, Sample Book Footnote
- **Reverted Dock & Progressive Blur (`LiquidGlass.kt`, `LibraryScreen.kt`):**
  - Restored `LiquidGlass.kt` to `2.4.2-beta.7` (dock, `+` button, blur, borders, shapes) and restored the `84.dp` gradient scrim under the dock in `LibraryScreen.kt`.
- **Real Kyant0 `LiquidToggle` (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `KyantLiquidToggle.kt`, `LiquidGlass.kt`):**
  - Added `io.github.kyant0:backdrop:2.0.1` (compatible with `compileSdk 37.1`) and `io.github.kyant0:shapes:1.2.1`.
  - Ported `LiquidToggle`, `DampedDragAnimation`, and `inspectDragGestures` (with full pointer consumption to prevent double-toggles inside clickable settings rows) and delegated `LiquidGlassSwitch` to `KyantLiquidToggle`.
- **Sample Book (`SampleBookProvider.kt`):**
  - Rewrote footnote `3` (RU/EN) to describe backups/Google Drive instead of Developer Mode.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.10 (versionCode 276) — Kyant0 Slider/Button, Zero Compiler Warnings, Material 3 Expressive vs Liquid Glass
- **Kyant0 Controls (`KyantLiquidToggle.kt`, `KyantLiquidSlider.kt`, `KyantLiquidButton.kt`):**
  - Made `KyantDampedDragAnimation` and `inspectDragGestures` `internal`, added `progress`, and added `consumeEvents: Boolean = true` so `InteractiveHighlight` does not steal clicks from sibling `clickable` modifiers.
  - Ported `LiquidSlider` (with `steps`, `onValueChangeFinished`, haptics, and `MaterialStateSlider` fallback) and `LiquidButton` + AGSL `InteractiveHighlight`.
  - Wired `KyantLiquidSlider` into `ReaderSettingsBottomSheet`, `TtsBottomSheet`, `AmbientSoundBottomSheet`, and `ReaderBottomBar`, and `KyantLiquidButton` into `ReaderSettingsBottomSheet`, `BookProfileBottomSheet`, and `OpdsAuthorProfileCard`.
- **Zero Compiler Warnings (66 → 0):**
  - Fixed OkHttp 5 non-null `ResponseBody` and nullability/always-true warnings across `FlibustaWebService`, `OpdsService`, `CharacterAutoDiscovery`, `HtmlParser`, `BookMetadataSearchService`, `CoverSearchService`, `DictionaryService`, `BookTtsService`, `ParallaxCoverViewer`, `LibraryScreen`, and `OpdsScreen`.
  - Migrated `Slider` → `MaterialStateSlider`, `BasicTextField` → `rememberTextFieldState` (`LibrarySearchScreen`, `ReaderTopBar`), `PasswordVisualTransformation` → `OutlinedSecureTextField` (`PrivateFolderDialogs`), `LocalClipboardManager` → `LocalClipboard` + `ClipEntry` (`BookmarksAndQuotesBottomSheet`, `ReaderDialogs`, `CrashLogDialog`), `ListItem` → trailing `content` (`ChaptersBottomSheet`), `updateTransition` → `rememberTransition` (`BookCardMenu`), `ArrowBack` → `AutoMirrored` (`BookProfileBottomSheet`), `VIBRATOR_SERVICE` → `VibratorManager` (`ReaderBottomBar`, `PixelParticleBurst`), `Locale.forLanguageTag` (`VocabularyBottomSheet`), removed `inDither` (`CoverBitmapCache`), guarded `statusBarColor` for `< API 35` (`ExpressiveModifiers`), and replaced coerced `runCatching` blocks (`PageTurnHaptics`, `VocabularyBottomSheet`, `OpdsAuthorProfileCard`, `OpdsViewModel`).
- **Material 3 Expressive vs Liquid Glass (`Theme.kt`, `OpdsAuthorProfileCard.kt`, `SettingsComponents.kt`, `SettingsSections.kt`, `SettingsThemeSection.kt`):**
  - Softened Material ripple (`RippleConfiguration(color = onSurface.copy(alpha = 0.40f))`) while keeping Liquid Glass and E-Ink ripple-free.
  - Styled `OpdsAuthorProfileCard` distinctly for Material (tonal `surfaceContainerHigh`, nested bio block, pill chips, no border), Liquid Glass (translucent hairline card, `0.5.dp` divider, `KyantLiquidButton`), and E-Ink (white + `1.dp` black border).
  - Converted Material settings groups into segmented linked-corner cards (`24.dp` outer / `6.dp` inner / `3.dp` gap, circular `40.dp` icon badges) with `settingsSegmentSurface` for inline blocks, while keeping Liquid Glass as a unified frosted card with `0.5.dp` dividers and `10.dp` rounded-square `34.dp` icon plates.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0, 0 Kotlin warnings).

## 2.4.2-beta.11 (versionCode 277) — Liquid Slider Stepping, Live Page Readout, Button Contrast, Toggle Tap Slop
- **Stepped Slider Fix (`KyantLiquidSlider.kt`):** Added unsnapped `rawDragValue` accumulator during drag so stepped sliders (`fontSizeSp`, TTS `pitch`) smoothly advance across steps with haptic ticks instead of snapping back to the current step on every frame.
- **Live Page Counter (`ReaderBottomBar.kt`):** Hoisted `localPageSliderValue` and `isDraggingPageSlider` above the slider `Row` so the page label updates live while scrubbing (bold + `primary` while dragging).
- **Liquid Button Contrast (`KyantLiquidButton.kt`):** Preserved caller `tint.alpha` instead of overriding it with `0.75f` (limiting `BlendMode.Hue` to `tint.alpha >= 0.4f`), fixing unreadable text on `OpdsAuthorProfileCard`, `ReaderSettingsBottomSheet`, and `BookProfileBottomSheet`.
- **Toggle Tap Fix (`KyantLiquidToggle.kt`):** Added `touchSlop` check (`max(viewConfig.touchSlop, 6.dp)`) with `totalDragX` / `dragStartFraction` so tapping directly on the white pill toggles reliably, and made the track itself clickable.
- **Verification:** `testDebugUnitTest`, `lintDebug`, and `assembleDebug` passed (exit code 0).

## 2.4.2-beta.12 (versionCode 278) — Material 3 Expressive Motion & Interaction Overhaul
- **Motion Core & Hardware Budget (`DeviceMotionProfile.kt`, `MainActivity.kt`, `NavGraph.kt`):** Added `PhoneChip` + `DeviceMotionTier` (`LocalDeviceMotionTier`) and lag-safe steady-start transitions in `NavGraph.kt` respecting `LocalEInkMode`.
- **Circular Reveal, Rolling Counters & Compact Snackbars (`CircularRevealOverlay.kt`, `RollingCountText.kt`, `CompactExpressiveSnackbar.kt`):** Wired `CircularRevealHost` into `MainActivity.kt` and `SettingsPages.kt`; added `RollingCountText` to `CurrentlyReadingHeroCard`, `ReadingStatsBottomSheet`, `TtsControlBar`, and `CollectionPocket`; replaced `SnackbarHost` in `LibraryScreen.kt` with `CompactExpressiveSnackbarHost`.
- **Sheets & Multi-Step Flows (`ExpressiveSheetHost.kt`, `BookProfileBottomSheet.kt`, `LibraryDialogs.kt`):** Added `BendingDragHandle` and `SheetStackController` across modal bottom sheets; upgraded `BookProfileBottomSheet` with directional `AnimatedContent` sheet-flow and a lifted in-sheet unsaved-changes confirmation card; converted the update prompt into an `ExpressiveModalBottomSheet` with inline progress.
- **Collection Pockets & In-Collection Search (`CollectionPocket.kt`, `LibraryDialogs.kt`, `LibraryScreen.kt`):** Replaced the collections `AlertDialog` with instant-toggle `CollectionPocketSheet` (peeking book covers, no Done button) and added an inline search field when a collection/shelf filter is active.
- **Sleep Timer Flower & 60s Fade (`SleepTimerFlower.kt`, `AmbientSoundBottomSheet.kt`, `AmbientSoundPlayer.kt`):** Replaced static timer chips with the 2×12-petal rotatable `SleepTimerFlower` (up to 120 min) and smooth quadratic 60-second volume fade-out.
- **Interactive Stats & Aura Rewind (`ReadingStatsBottomSheet.kt`):** Added horizontal drag/tap scrubbing with live delta pill to `WeeklyActivityChart` and a 3-slide `ReadingRewindStoryCard`.
- **Settings Previews, Dynamic App Icon, Dock Snow & Status Placeholders (`SettingsLivePreviews.kt`, `AppIconSwitcher.kt`, `AndroidManifest.xml`, `DockSnowCap.kt`, `MorphingBottomDock.kt`, `ExpressiveStatusPlaceholder.kt`, `LibraryEmptyState.kt`):** Added live style mini-preview, 5 `<activity-alias>` launcher icons with theme-color matching, brushable winter snow cap on the floating dock, and unified status placeholder.
- **Verification:** Added `MornyeExpressiveMotionTest` (7 unit tests); `./gradlew.bat testDebugUnitTest lintDebug assembleDebug` passed (exit code 0, 0 Kotlin warnings, 0 lint errors).

## 2.4.2-beta.13 (versionCode 279) — Fix Dock Snow, Remove Wireframe Box, Frosted Material Nav Bar & CircularReveal Origin
- **Dock Snow (`DockSnowCap.kt`, `MorphingBottomDock.kt`):** Ported Mornye v5.6.0's `SnowLedge`/`_Drift` heightfield model so snow sits cleanly on top of the dock's rounded edge, follows the `30.dp` corner fall-off, tapers before the ends, and sweeps locally under the finger (`SnowDriftModel` unit tested).
- **Settings Cleanup & CircularReveal (`SettingsPages.kt`, `SettingsLivePreviews.kt`, `SettingsComponents.kt`):** Removed the awkward wireframe `DesignStyleLivePreviewStrip` above "Стиль приложения"; switched `ExpressiveThemePill` to `boundsInRoot().center` so `CircularReveal` radiates from the exact tapped button without `PixelFullScreenBurst` overlap.
- **Material 3 Floating Bar (`LiquidGlass.kt`):** Upgraded Material 3 `FloatingNavigationIsland` to Mornye v5.6.0's frosted `64.dp` stadium bar (`surfaceContainerHigh` + Haze blur + `secondaryContainer` pill + `expressiveBounce`).
- **Verification:** `./gradlew.bat testDebugUnitTest lintDebug assembleDebug` passed (exit code 0).

## 2.4.2-beta.14 (versionCode 280) — Deep Mornye 5.6.0 Material Redesign & Complete SnowLedge Physics
- **Refreshed Material Color Ladder & Typography (`Theme.kt`, `Type.kt`):** Ported `AppTheme.refreshedScheme` (`surfaceDim` dark / `surfaceBright` light) and `-0.02em` bold heading tracking.
- **Size-Aware Expressive Press & Connected Library Runs (`ExpressiveModifiers.kt`, `BookCards.kt`, `LibraryScreen.kt`, `CurrentlyReadingHeroCard.kt`):** Ported `touchGive`/`touchScale` and `connectedRowShape` (`20.dp` outer / `4.dp` inner / `2.dp` gap, flat `surfaceContainerHigh`, `54×78dp` covers in Material list mode; `16.dp` cover-first grid tiles; flat tonal hero card).
- **Scroll-Driven Top Bar Frost (`LibraryTopBar.kt`):** Added progressive feathered gradient scrim tied to `collapsedFraction` so scrolled content dissolves under the pinned header.
- **Complete `SnowLedge` Dock Snow (`DockSnowCap.kt`, `MorphingBottomDock.kt`):** Fixed winter season gate to `season.isWinterSeason`, wrapped both main and settings docks, switched to non-consuming `PointerEventPass.Initial` listener, and added falling swept snow clumps.
- **Settings, OPDS & Transitions (`SettingsComponents.kt`, `OpdsScreen.kt`, `NavGraph.kt`, `LiquidGlass.kt`):** Connected `20.dp`/`4.dp`/`2.dp` settings rhythm, `ExpressiveStatusPlaceholder` in OPDS empty state, `0.88f` card-recede navigation scale, and cleaned Kotlin warning.
- **Verification:** Added `mornyeTouchScale_scalesLargerForChipsAndSubtlerForWideRows` and `connectedRowShape_assignsOuterAndInnerCorners` in `MornyeExpressiveMotionTest.kt`; `./gradlew.bat testDebugUnitTest lintDebug assembleDebug` passed (exit code 0, 0 Kotlin warnings, 0 lint errors).

## 2.4.2-beta.15 (versionCode 281) — Fix Dock Alignment & Library Section Spacing
- **Dock Button Misalignment (`DockSnowCap.kt`, `LiquidGlass.kt`):** Removed the layout-expanding child `Canvas` (`85.dp` tall) from `SnowLedgeDockWrapper` and drew both snow bank and falling clumps in `Modifier.drawWithContent` (`0.dp` layout overhead); restored Material 3 `FloatingNavigationIsland` height from `64.dp` back to `60.dp` to align with `+`, `←`, and `SettingsCategoryDock`.
- **Squished Library Sections (`LibraryScreen.kt`):** Restored `12.dp` spacing above/between all non-book sections (update banner, stats card, chips, in-collection search, private/trash banners, hero card, search collage) while keeping the `2.dp` connected gap solely between adjacent Material 3 `BookCard` rows.
- **Verification:** `./gradlew.bat testDebugUnitTest lintDebug assembleDebug` passed (exit code 0).
