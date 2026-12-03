<div align="center">

# Files

**Local file manager and document picker with recent-first browsing for compact Android phones.**

[![CI](https://github.com/crowleysimon/files/actions/workflows/ci.yml/badge.svg)](https://github.com/crowleysimon/files/actions/workflows/ci.yml)
![Android 14+](https://img.shields.io/badge/Android-14%2B-3DDC84?logo=android&logoColor=white)
![Kotlin · Jetpack Compose](https://img.shields.io/badge/Kotlin_%C2%B7_Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

</div>

<p align="center"><img src="docs/screenshots/recent-light.png" width="240" alt="Files recent tab grouped by date with file type badges in light theme" />&nbsp;&nbsp;<img src="docs/screenshots/files-dark.png" width="240" alt="Files directory shortcuts tab in dark theme" /></p>

Finding a downloaded PDF or picking an attachment shouldn't mean squinting through nested folders on a cramped screen. Files opens straight onto your recent files, keeps common storage shortcuts one key press away, and lets you browse, copy, move, search, or satisfy system document-picker requests using only the D-pad and numbered keys — while still letting you tap whenever you want.

## Highlights

- **Recent first** — opens on new, changed, or recently opened files grouped by Today, Yesterday, This week, and Earlier.
- **Full local browser** — browse internal storage and SD cards, toggle hidden files, and sort by name, date, size, or type.
- **File actions** — open, share, rename, copy, move, delete, details, new folder, and multi-select for batch copy/move/delete.
- **Recursive & MediaStore search** — `#` searches the current folder recursively and queries `MediaStore` globally, with duplicate paths collapsed.
- **Document picker & DocumentsProvider** — handles `ACTION_OPEN_DOCUMENT` and `ACTION_GET_CONTENT` with MIME filtering and single/multi-select, returning `content://` URIs via the strictly read-only `FilesDocumentsProvider` so Files can also appear as a source in Android's DocumentsUI.
- **Storage summary** — total and free space for each storage volume.
- **Settings** — sort mode and direction, hidden files, hint-bar style and theme mode (following shared Panel preferences unless overridden locally, with **Follow family** reset), All Files Access status/jump, and storage info.

### Architecture & file safety

- `HomeViewModel` preserves separate Recent/Files state while a custom `Navigator` stack survives process death and `AppController` routes Call/`*`/`#` keys.
- Copy, move, and delete operations run behind a pushed Operation screen with per-item progress; conflicting targets are never overwritten and copies stage in hidden temp siblings before moving without `REPLACE_EXISTING`.
- `FilesDocumentsProvider` is strictly read-only and never exposes write modes.

## Keypad controls

| Context | Keys |
|---|---|
| Recent / Files | Up/Down browse (wraps); Left/Right switch tabs; OK open; Call open/select |
| Recent / Files | `*` actions; `#` search; `1`–`9` jump to first nine rows |
| Picker (single-select) | OK/Call selects and returns immediately; `*` details |
| Picker (multi-select) | OK/Call toggles file; Call while files selected returns selection; `*` select all/clear/details |
| Actions | Up/Down browse; OK/Call run; `1`–`9` run numbered action |
| Search | Type a name; Down searches and moves focus to results; Up from first result returns to field; OK opens; `*` details |
| Text fields | OK/IME action saves; Down leaves field; first Back closes IME |
| Destination | OK enters folder; Call copies/moves here; `*` creates folder; Back goes up |
| Operation | Back cancels while running; Call/OK dismisses finished report |
| Global | Back clears selection → goes up a folder → switches Files root to Recent → exits or cancels picker |

Every shortcut has an on-screen equivalent in the pinned `HintBar`. Action keys fire only on initial press while held directions repeat for scrolling.

## Privacy & permissions

- **No accounts, no analytics, no tracking, and no crash SDKs.**
- **No `INTERNET` permission.** `app/src/main/AndroidManifest.xml` declares `MANAGE_EXTERNAL_STORAGE` (plus `<queries>` for `MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`) with `android:usesCleartextTraffic="false"`.
- **Backup exclusions.** `android:allowBackup="true"` is paired with `fullBackupContent` (`res/xml/backup_rules.xml`) and `dataExtractionRules` (`res/xml/data_extraction_rules.xml`) excluding `files.db`, `files.db-wal`, and `files.db-shm` from both cloud backup and device transfer so open-history paths stay on the device while DataStore preferences can restore.
- **All Files Access.** Files uses `MANAGE_EXTERNAL_STORAGE` and direct `java.io.File`/`java.nio.file` APIs so it can browse arbitrary user folders; first launch explains the permission and opens system settings when requested.

## Building from source

Requires JDK 21 and Android SDK (`minSdk` 34, `compileSdk` 37.1, `targetSdk` 37).

Clone [`crowleysimon/family-ui`](https://github.com/crowleysimon/family-ui) next to this repository (`../family-ui`), or pass `-PfamilyUiDir=/path/to/family-ui` / set `FAMILY_UI_DIR`:

```sh
git clone https://github.com/crowleysimon/family-ui.git
git clone https://github.com/crowleysimon/files.git
cd files
```

Create a gitignored `local.properties` with `sdk.dir=/path/to/Android/Sdk` if `ANDROID_HOME` is not set. To enable release APK signing, copy `keystore.properties.example` to `keystore.properties` (gitignored) and point it at your keystore; without `keystore.properties`, release builds fall back to the debug signing config.

Single production `:app` module plus `:benchmark` for baseline profiles and Macrobenchmark (`androidTest` is disabled in favor of Robolectric integration tests). Run Android Lint and Robolectric unit tests as **separate** Gradle invocations (co-running K2 FIR lint analysis with test sources can intermittently crash):

```sh
./gradlew :app:lintDebug --console=plain
./gradlew :app:testDebugUnitTest --console=plain
./gradlew :app:assembleDebug --console=plain
./gradlew :benchmark:assemble --console=plain
```

Baseline and startup profiles are stored under `app/src/main/generated/baselineProfiles/` and exercised via `:benchmark`.

### Project layout

```text
app/src/main/java/com/crowleysimon/files/
├── FilesApplication.kt  Hilt application entry point
├── MainActivity.kt      Single activity, picker intent handling, hardware key routing
├── data/                FileOperations, FileRepository, Room open-history, MediaStore source, SettingsDataStore
├── di/                  Hilt modules (app, database, settings, storage)
├── domain/              FileEntry, FileSort, NameRules, DestinationRules, PickerRequest, MimeTypes
├── provider/            Read-only FilesDocumentsProvider and DocumentIds encoding
└── ui/                  FilesRoot, Navigator/AppController, theme, and screen composables
benchmark/               Macrobenchmark and baseline profile generator
```

## Part of the keypad suite

Built for compact Android keypad phones (such as the Doov R77 Pro and Qin F25) — touch still works when you want it, but every screen is designed to be 100% usable with the physical keypad alone. All twelve apps share [`family-ui`](https://github.com/crowleysimon/family-ui):

- [Browser](https://github.com/crowleysimon/browser) — WebView browser with host ad-blocking & reader mode
- [Clock](https://github.com/crowleysimon/clock) — Alarms, timers, and stopwatch
- [Contacts](https://github.com/crowleysimon/contacts) — System address book with T9 search
- [Files](https://github.com/crowleysimon/files) — Local file manager and document picker
- [Gallery](https://github.com/crowleysimon/gallery) — Local photo and video gallery
- [Games](https://github.com/crowleysimon/games) — Offline keypad games shelf (Sudoku, 2048)
- [Launcher](https://github.com/crowleysimon/launcher) — 9-slot home screen launcher
- [Notes](https://github.com/crowleysimon/notes) — Voice-first local notes and checklists
- [Panel](https://github.com/crowleysimon/panel) — Notification & quick-settings panel
- [Podcasts](https://github.com/crowleysimon/podcasts) — Offline-capable podcast player
- [RSS](https://github.com/crowleysimon/rss) — Local RSS/Atom feed reader
- [Weather](https://github.com/crowleysimon/weather) — Local-first forecasts and radar

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE) for the full text.

- [CONTRIBUTING.md](CONTRIBUTING.md)
- [SECURITY.md](SECURITY.md)
- [THIRD_PARTY.md](THIRD_PARTY.md)
