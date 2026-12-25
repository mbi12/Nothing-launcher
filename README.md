# Nothing Launcher

A native Android launcher inspired by the minimalist, monochrome design language of Nothing OS. It is a real `HOME` launcher: installed applications are discovered through `PackageManager`, shortcuts launch explicit Android components, and the app can be selected as the device's default home app.

> **Status:** all eight planned source phases are represented in this branch. A clean GitHub Actions build has compiled the real project, run JVM tests, assembled a debug APK, and verified its badging and debug signature. The APK is available from the successful Actions run; no physical Huawei P40/EMUI installation or device testing is claimed. See `IMPLEMENTATION_STATUS.md`, `TESTING.md`, and `LIMITATIONS.md` before calling it release-ready.

## Project facts

- Kotlin + Android Views/XML (no Compose runtime)
- `minSdk 26` / Android 8.0; `compileSdk` and `targetSdk` 34
- Android 10 / API 29 behavior is the compatibility target for the Huawei P40 / EMUI 12
- No Google Play Services, root, device-owner, or device-admin requirement
- AndroidX dependencies only, plus Kotlin coroutines and test-only dependencies
- DataStore for settings; versioned JSON with atomic writes for pages, dock, shortcuts, and widgets
- Doto variable font bundled under the SIL Open Font License (`app/src/main/assets/fonts/OFL.txt`)

## Implemented source areas

| Area | Implementation |
|---|---|
| Launcher entry | `MainActivity` declares `ACTION_MAIN` with `CATEGORY_HOME`, `CATEGORY_DEFAULT`, and `CATEGORY_LAUNCHER`; internal first-run onboarding avoids a second launcher icon |
| App discovery | Real `LAUNCHER` activities, alphabetical labels, package add/remove/change/replace broadcasts, explicit-component launching |
| Home | ViewPager2 pages, page add/remove/reorder, grid shortcuts, edit mode, drag/drop, page-edge moves, remove zone, dock editing |
| Drawer | RecyclerView grid, instant literal search, clear button, fast scrolling configuration, hide apps, app info and system uninstall intent |
| Nothing style | Canvas dot-matrix clock, hand-designed 7×7 glyphs, contrast-aware dotted fallback, exact-size bitmap rendering and bounded LRU cache |
| Icon packs | Standard ADW/GO/Nova/Nothing pack discovery and `appfilter.xml` component/package mapping with safe fallback |
| Widgets | Clock, calendar, weather, battery, music, screen time; optional real `AppWidgetHost` widgets with bind/configure flow |
| Settings | Separate Home, Drawer, Icons, Clock, Theme, Gestures, Hidden Apps, and Advanced screens; live persisted controls |
| Gestures | Swipe-up drawer, optional swipe-down notifications, optional double-tap lock, double-tap app, pinch edit mode |
| System | Status/navigation insets, gesture-navigation compatibility, system/custom/bundled wallpapers, battery/time integration |
| Backup | SAF export/import of validated settings + layout JSON; no broad storage permission |
| Reliability | Atomic layout writes, package/update reconciliation, crash restart guard, reduced-motion and animation-speed controls |

## Important source files

```
app/src/main/java/com/nothing/launcher/
├── MainActivity.kt                 # lifecycle, drawer, gestures, widget results
├── OnboardingActivity.kt
├── SettingsActivity.kt             # sectioned settings UI
├── model/                          # app/layout/widget models + strict JSON
├── data/                           # discovery, DataStore, atomic layout, backup
├── icon/                           # glyphs, icon packs, cached rendering engine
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

The expected local output is `app/build/outputs/apk/debug/app-debug.apk`. CI additionally runs a clean build, validates the JVM test XML, compiles instrumentation tests, checks APK badging with AAPT2 and its debug signature with `apksigner`, and uploads `Nothing-Launcher-debug`. Use the successful Actions run's artifact or build locally; the sandbox cannot download the signed artifact blob. See `INSTALL.md` for installation and default-home instructions.

## Tests and documentation

- `PHASES.md` — original requirement-to-phase traceability matrix
- `IMPLEMENTATION_STATUS.md` — phase-by-phase source and verification status
- `TESTING.md` — automated checks actually run and the device test matrix
- `INSTALL.md` — build, install, default launcher, and optional permissions
- `LIMITATIONS.md` — Android/EMUI, licensing, network, and OEM constraints

Nothing Launcher is an independent design exercise and is not affiliated with or endorsed by Nothing.
