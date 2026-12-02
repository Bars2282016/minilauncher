# Mini Launcher

From the creator: Yo, I might be on 4pda soon, and by the way, once I hit 5 downloads, I’m starting a Telegram channel!!!

A home screen for Android with zero third-party libraries. Only `android.*` from the framework,
so the APK is ~33 KB instead of tens of megabytes.

[Русская версия](README.md)

<p align="center">
  <img src="docs/screenshot-home.png" width="330" alt="Home screen">
</p>

| Search | Tap the clock to open the Clock app |
|:---:|:---:|
| <img src="docs/screenshot-search.png" width="300" alt="Search"> | <img src="docs/screenshot-clock.png" width="300" alt="Clock"> |

<p align="center">
  <img src="docs/screenshot-tablet.png" width="300" alt="Samsung Galaxy Tab A7 Lite, Android 14">
</p>

- Package: `io.github.bars2282016.minilauncher`
- minSdk 23 (Android 6+), targetSdk 34
- Language: Java 8, built without Gradle

## Compatibility

- **Minimum: Android 6.0** (API 23, Marshmallow).
- **Target:** Android 14 (`targetSdk 34`).
- **Tested on a phone: Android 11** — OnePlus Nord N10 (BE2029), real device: installation,
  home screen, search, launching apps, uninstalling via long press, tap on the clock.
- **Tested on a tablet: Android 14** — Samsung Galaxy Tab A7 Lite (SM-T220): installation,
  home screen, search (1–2 letters match names, 3+ also match package names), launching apps,
  "App info", uninstall dialog, tap on the clock, scrolling and screen rotation.
  The grid adapts: 6 columns in portrait, 11 in landscape.
- Android 6–10 should work too, but has not been tested on real hardware: everything added
  after API 23 is either behind a version check or simply ignored by the system.
- **1.1 is tested on a phone: Android 11** — OnePlus Nord N10 5G (BE2029): installation,
  home screen, dark and light theme, columns 4 → 6, 24 → 12 hour clock, hiding and
  restoring apps, JSON export and import, settings kept after a restart. Permissions:
  only `REQUEST_DELETE_PACKAGES` and `SET_ALARM`, no `INTERNET`. The JSON format and
  settings validation are also covered by 34 JVM tests (`SettingsJson` and `SettingsData`
  have no Android dependencies).

## Screenshots

OnePlus Nord N10 (Android 11):

- [Home screen](docs/screenshot-home.png) — clock, search, app grid
- [Search](docs/screenshot-search.png) — typing "you" leaves only YouTube and YT Music
- [Tap the clock](docs/screenshot-clock.png) — opens the system Clock app

Samsung Galaxy Tab A7 Lite (Android 14):

- [Home screen](docs/screenshot-tablet.png) — clock, search, 6 columns in portrait
- [Landscape](docs/screenshot-tablet-landscape.png) — 11 columns, grid across the full width

## Links

- [Download the latest version](https://github.com/Bars2282016/minilauncher/releases/latest)
- [YouTube channel Bars Studio](https://www.youtube.com/@bars22820)
- [Telegram channel Bars Studio](https://t.me/BarsStudio2282016)
- [Source code and issues](https://github.com/Bars2282016/minilauncher)

## Features

- Grid of all installed apps; the number of columns adapts to the screen width.
- Alphabetical sorting that respects the locale: in Russian "Ё" goes after "Е", not before "А".
- Search by app name and by package name, right under the clock. The Home button clears the filter.
- Tap an icon to launch; long press for "Open / App info / Hide / Uninstall".
- Clock in the header, refreshed every 20 seconds. Tap it to open the system Clock app.
- Gear icon next to the clock — settings: theme (dark / light / follow system), number of
  columns (auto or 4–7), clock format (24 or 12 hours), "show hidden apps".
- Long press → "Hide": the app disappears from the grid but stays installed. Bring it back by
  enabling "Show hidden apps" and choosing "Show".
- Export and import settings as JSON through the system file picker. No storage permissions
  and no `INTERNET`: the file is written wherever the user puts it.
- The list refreshes itself when apps are installed or removed — no full rescan every time you
  return to the home screen.
- Registers as a home screen (`CATEGORY_HOME`), so Android offers it alongside the stock launcher.
  The stock launcher is not removed — you can switch back at any time.

## Settings and transfer

Settings live in `SharedPreferences` and apply immediately. Export writes a
`minilauncher-settings.json` file like this:

```json
{
  "app": "io.github.bars2282016.minilauncher",
  "format": 1,
  "exported_at": "2026-11-14T18:40:12Z",
  "settings": {
    "columns": 5,
    "clock24": false,
    "theme": "light",
    "show_hidden": false
  },
  "hidden": [
    "com.android.chrome"
  ]
}
```

Import validates:

- `app` — a file from another app is rejected ("This is a settings file of another app");
- `format` — a newer file still parses, but the user gets a warning;
- `columns` — only `0` (auto) or 4–7, otherwise auto;
- `theme` — only `dark`, `light`, `system`, otherwise dark;
- `hidden` — only strings with valid package names; numbers, `null` and junk are dropped.

Broken JSON, an empty file and a file without the `settings` block never break the app:
settings stay as they were and an error message is shown.

## Layout

```
AndroidManifest.xml                          manifest, minSdk 23, targetSdk 34
res/layout/main.xml                          clock + search + GridView
res/layout/settings.xml                      settings screen
res/layout/item_app.xml                      icon + label
res/drawable/ic_launcher.xml                 app icon (vector)
res/drawable/ic_settings.xml                 gear icon (vector)
res/values/attrs.xml, styles.xml, colors.xml theme: dark and light
src/io/github/bars2282016/minilauncher/      MainActivity, SettingsActivity,
                                             AppEntry, Prefs, SettingsData, SettingsJson
docs/screenshot-home.png                     home screen
docs/screenshot-search.png                   search
docs/screenshot-clock.png                    tap on the clock
build.ps1                                    Gradle-free build
CHANGELOG.md                                 version history
```

## Build requirements

- JDK 17 (looked up in `C:\Program Files\Eclipse Adoptium\jdk-17*`, or pass `-Jdk`).
- Android SDK: `platforms;android-34`, `build-tools;35.0.0` (path via `-Sdk`).

## Building

Important: `aapt2` fails on paths containing non-ASCII characters, so copy the project to a
Latin-only path (e.g. `C:\ml`) and run the script from there.

```powershell
robocopy . C:\ml /E /XD build dist
cd C:\ml
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

Steps inside: `aapt2 compile` → `aapt2 link` → `javac --release 8` → `d8` → inject
`classes.dex` into the APK → `zipalign -f 4` → `apksigner` (creates `debug.keystore` on first run).

With `-Minify`, R8 runs instead of `d8` in shrink mode: it drops unused code but does **not**
rename classes, so stack traces stay readable. That saves about 4 KB (37.7 → 33.6 KB).
There is little left to cut: the v1 signature takes ~2 KB, and `resources.arsc` cannot be
compressed — Android 11+ requires it uncompressed.

Output: `dist\minilauncher-debug.apk`, signed with a debug key (`debug.keystore` is created on the
first run and is not committed).

### Release build

Publishing needs a separate signing key (kept outside the repository, e.g.
`C:\Users\<you>\.android-keys\minilauncher-release.jks`):

```powershell
$env:MINILAUNCHER_KEYSTORE_PASS = "keystore password"
powershell -File .\build.ps1 -Release -Keystore C:\Users\<you>\.android-keys\minilauncher-release.jks `
    -VersionCode 2 -VersionName "1.0.1"
```

Output: `dist\minilauncher-release.apk`.

Keep the key and password outside the repository and never lose them: without them you cannot ship
an update that Android will install over an existing version.

Options: `-Sdk <path>`, `-BuildTools <version>`, `-Platform <android-XX>`, `-Jdk <path>`,
`-VersionCode <N>`, `-VersionName <x.y.z>`, `-Release`, `-Minify`, `-Keystore <path>`,
`-StorePass <password>`, `-KeyAlias <alias>`.

## Installation

```powershell
adb install -r dist\minilauncher-debug.apk
adb shell cmd package set-home-activity io.github.bars2282016.minilauncher/.MainActivity
```

The second command makes it the home app right away (Android 10+). Without it, the system asks
when you press Home.

If `adb install` fails with an empty error, disable incremental install:

```powershell
adb install -r --no-incremental dist\minilauncher-release.apk
```

On Android 6–7 enable "Unknown sources" in security settings first; on Android 8+ grant the
permission per app.

## Updating and uninstalling

- Rebuild and `adb install -r` — data is preserved.
- Uninstall: `adb uninstall io.github.bars2282016.minilauncher`.
- Restore the stock launcher:
  ```powershell
  adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME
  adb shell cmd package set-home-activity <stock.launcher.package>/.<Activity>
  ```

## Permissions and privacy

Permissions:

- `REQUEST_DELETE_PACKAGES` — the system uninstall dialog (Android 11+).
- `com.android.alarm.permission.SET_ALARM` — needed to open the system Clock app when you tap the
  clock in the header. On some ROMs (e.g. OnePlus) `SHOW_ALARMS` throws `SecurityException` without
  it. The permission does nothing else: the launcher never creates alarms.

No `INTERNET` permission: the launcher has no network access and sends nothing anywhere.
No data collection, no analytics.

## License

MIT — see [LICENSE](LICENSE).

Author: Bars2282016
