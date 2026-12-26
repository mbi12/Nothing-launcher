# Nothing Launcher

A native Android launcher with a **Nothing OS 3-inspired stock-home structure**. It is an independent design exercise, not the standalone Nothing Launcher beta and not a proprietary Nothing OS clone. Installed applications are discovered through `PackageManager`, shortcuts launch explicit Android components, and the app can be selected as the device's default home app.

> **Status:** app-source commit `82dd968cdde558e0a73c4f2c576c0d747146e888` passed [hosted CI run `51920593488`](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488), job `160526653664`: clean real Gradle/AGP build, **23 JVM tests with zero failures/errors/skips**, instrumentation-test compilation, and debug APK badging/signature verification. The [debug APK artifact](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488/artifacts/17901466078) is `Nothing-Launcher-debug` ID `17901466078` (4,024,599 bytes). Later documentation-only commits do not change those app sources; use the Actions run matching the commit you install. No physical Huawei P40/EMUI, emulator, installation, readability, or visual-device matching is claimed. See `TESTING.md` for evidence and limits.

## Current visual direction

- Nothing OS 3-inspired blue wallpaper, a hideable analog clock/date shelf, circular app icons, a bottom dock, and a pill search field.
- **Analog clock by default**, as selected for this revision; readable digital and optional dot-matrix clocks remain available.
- **Original installed artwork by default**, clipped to circular backgrounds. Optional monochrome mode applies grayscale to the same artwork rather than replacing every app with dots.
- Readable system-sans labels, home and dock labels on by default, solid battery progress, and neutral page indicators.
- No permanent red Settings link, oversized digital header, or invented Apps title/close header. Settings is available in edit mode and the drawer overflow.
- Fresh homes start with two rows of shortcuts (eight on four columns, ten on five), leaving wallpaper visible. The drawer still exposes every installed app; existing initialized layouts are not rewritten.
- Digital/dot clocks, Doto font, dot/grid wallpapers, and monochrome icons remain optional choices.

Existing installs migrate only when the complete persisted legacy default combination matches. Versioned migration preserves partial choices, explicit clock/wallpaper/icon/label choices, and later user changes. New visual fields are included in validated backup/restore JSON.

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
| Drawer | RecyclerView grid, instant literal search, rounded search field, overflow Settings action, hide apps, app info and system uninstall intent |
| OS 3-inspired style | Analog-first clock, circular original-artwork icons, optional grayscale treatment, blue bundled wallpaper, bottom dock/search pill, neutral accents |
| Optional accents | Digital/dot-matrix clocks, Doto OFL font, dot/grid wallpapers, geometric glyph and monogram fallbacks |
| Icon packs | Standard ADW/GO/Nova/Nothing pack discovery and `appfilter.xml` component/package mapping with safe fallback |
| Widgets | Clock, calendar, weather, battery, music, screen time; optional real `AppWidgetHost` widgets with bind/configure flow |
| Settings | Separate Home, Drawer, Icons, Clock, Theme, Gestures, Hidden Apps, and Advanced screens; live persisted controls |
| Gestures | Swipe-up drawer, optional swipe-down notifications, optional double-tap lock, double-tap app, pinch edit mode |
| System | Status/navigation insets, gesture-navigation compatibility, stock/system/custom/bundled wallpapers, battery/time integration |
| Backup | SAF export/import of validated settings + layout JSON, including clock/icon/label/clock-visibility choices; older missing visual fields receive current defaults |
| Reliability | Atomic layout writes, package/update reconciliation, crash restart guard, reduced-motion and animation-speed controls |

## Important source files

```
app/src/main/java/com/nothing/launcher/
├── MainActivity.kt                 # lifecycle, drawer, gestures, widget results
├── OnboardingActivity.kt           # scrollable first-run/default-home setup
├── SettingsActivity.kt             # sectioned settings UI
├── model/                          # app/layout/widget models + strict JSON
├── data/                           # discovery, DataStore, migration, atomic layout, backup
├── icon/                           # real artwork, circular renderer, icon packs, cache
├── home/HomeScreenManager.kt       # pages, dock, editing, drag/drop
├── drawer/AppDrawerFragment.kt     # real app drawer and search
├── widget/                         # custom widgets, weather, AppWidgetHost
├── gesture/GestureManager.kt
└── ui/                             # analog/digital/dot clock, icons, theme, animation, services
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

Nothing Launcher is not affiliated with or endorsed by Nothing. Proprietary Nothing/Google artwork is not copied; the bundled blue wallpaper and generic search/clock drawing are original resources.
