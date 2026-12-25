# Nothing Launcher

A native Android launcher inspired by Nothing's minimalist design language without making every element a dot. It is a real `HOME` launcher: installed applications are discovered through `PackageManager`, shortcuts launch explicit Android components, and the app can be selected as the device's default home app.

> **Status:** redesign app-source commit `68fb09c` passed [hosted CI run `51855448705`](https://github.com/mbi12/Nothing-launcher/actions/runs/51855448705): clean real Gradle/AGP build, **21 JVM tests with zero failures/errors/skips**, instrumentation-test compilation, and debug APK badging/signature verification. The [debug APK artifact](https://github.com/mbi12/Nothing-launcher/actions/runs/51855448705/artifacts/17875412072) is available. Later documentation-only commits do not change those app sources; use the Actions run matching the commit you install. No physical Huawei P40/EMUI, emulator, installation, readability, or visual-device testing is claimed. See `TESTING.md` for exact evidence and limits.

## Current visual defaults

- Readable system-sans labels and a digital clock; dock labels are on by default.
- Installed app artwork is primary, with solid geometric symbols or monograms only as fallbacks.
- Clear home/dock/drawer surfaces, solid battery progress, and an accent page indicator.
- Monochrome dark/light surfaces with a restrained red accent.
- Dot-matrix clock, Doto font, and dot wallpaper remain optional accents, not the default visual system.

Existing installs with the exact old persisted combination of Doto, hidden dock labels, and no explicit clock-style choice receive a conservative one-time visual-default migration. A saved migration version preserves later choices.

## Project facts

- Kotlin + Android Views/XML (no Compose runtime)
- `minSdk 26` / Android 8.0; `compileSdk` and `targetSdk` 34
- Android 10 / API 29 behavior is the compatibility target for the Huawei P40 / EMUI 12, not a tested environment
- No Google Play Services, root, device-owner, or device-admin requirement
- AndroidX dependencies only, plus Kotlin coroutines and test-only dependencies
- DataStore for settings; versioned JSON with atomic writes for pages, dock, shortcuts, and widgets
- Optional Doto variable font bundled under the SIL Open Font License (`app/src/main/assets/fonts/OFL.txt`)

## Implemented source areas

| Area | Implementation |
|---|---|
| Launcher entry | `MainActivity` declares `ACTION_MAIN` with `CATEGORY_HOME`, `CATEGORY_DEFAULT`, and `CATEGORY_LAUNCHER`; internal first-run onboarding avoids a second launcher icon |
| App discovery | Real `LAUNCHER` activities, alphabetical labels, package add/remove/change/replace broadcasts, explicit-component launching |
| Home | ViewPager2 pages, page add/remove/reorder, grid shortcuts, edit mode, drag/drop, page-edge moves, remove zone, dock editing |
| Drawer | RecyclerView grid, instant literal search, clear/close controls, hide apps, app info and system uninstall intent |
| Readable style | Digital-first clock, system-sans defaults, installed-artwork-first icons, solid fallback renderer, bounded exact-size LRU cache |
| Optional accents | Dot-matrix clock, Doto OFL font, dot/grid wallpapers, original geometric glyph fallbacks |
| Icon packs | Standard ADW/GO/Nova/Nothing pack discovery and `appfilter.xml` component/package mapping with safe fallback |
| Widgets | Clock, calendar, weather, battery, music, screen time; optional real `AppWidgetHost` widgets with bind/configure flow |
| Settings | Separate Home, Drawer, Icons, Clock, Theme, Gestures, Hidden Apps, and Advanced screens; live persisted controls |
| Gestures | Swipe-up drawer, optional swipe-down notifications, optional double-tap lock, double-tap app, pinch edit mode |
| System | Status/navigation insets, gesture-navigation compatibility, system/custom/bundled wallpapers, battery/time integration |
| Backup | SAF export/import of validated settings + layout JSON; older backups without `clockStyle` restore with the digital default |
| Reliability | Atomic layout writes, package/update reconciliation, crash restart guard, reduced-motion and animation-speed controls |

## Important source files

```
app/src/main/java/com/nothing/launcher/
├── MainActivity.kt                 # lifecycle, drawer, gestures, widget results
├── OnboardingActivity.kt           # scrollable first-run/default-home setup
├── SettingsActivity.kt             # sectioned settings UI
├── model/                          # app/layout/widget models + strict JSON
├── data/                           # discovery, DataStore, migration, atomic layout, backup
├── icon/                           # real artwork, solid fallbacks, icon packs, cache
├── home/HomeScreenManager.kt       # pages, dock, editing, drag/drop
├── drawer/AppDrawerFragment.kt     # real app drawer and search
├── widget/                         # custom widgets, weather, AppWidgetHost
├── gesture/GestureManager.kt
└── ui/                             # clock, icons, theme, animation, services
```

## Build

Open the repository in a current Android Studio (JDK 17), allow Gradle to download the Android SDK 34 and dependencies, then run:

```bash
./gradlew :app:assembleDebug
```

The expected local output is `app/build/outputs/apk/debug/app-debug.apk`. CI runs a clean build, validates the JVM test XML, compiles instrumentation tests, checks APK badging with AAPT2 and its debug signature with `apksigner`, and uploads `Nothing-Launcher-debug`. Use a successful Actions run for the corresponding commit or build locally. See `INSTALL.md` for installation and default-home instructions.

## Tests and documentation

- `PHASES.md` — original requirement-to-phase traceability matrix; its checkboxes remain unchecked acceptance criteria
- `IMPLEMENTATION_STATUS.md` — phase-by-phase source and verification status
- `TESTING.md` — automated checks actually run and the device test matrix
- `INSTALL.md` — build, install, default launcher, and optional permissions
- `LIMITATIONS.md` — Android/EMUI, licensing, network, and OEM constraints

Nothing Launcher is an independent design exercise and is not affiliated with or endorsed by Nothing.
