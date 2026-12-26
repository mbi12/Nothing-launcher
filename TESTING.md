# Testing and verification record

## Checks actually performed for the current direction

| Check | Result | Meaning / limit |
|---|---|---|
| Current XML well-formedness scan | **Passed locally** | All 35 source XML files parsed successfully after the resource/layout edits. |
| Current manifest/resource reference audit | **Passed locally before the final source cleanup** | All production `R.*` references checked against declared IDs/resources resolved with `missing=[]`; the final hosted AGP build is authoritative. |
| Current `git diff --check` | **Passed locally** | No whitespace errors in the source edits. |
| Current real clean Gradle build | **Passed in hosted CI** | App-source commit `82dd968cdde558e0a73c4f2c576c0d747146e888`, run `51920593488`, job `160526653664`: `clean testDebugUnitTest assembleDebug assembleDebugAndroidTest` succeeded with real AGP/AndroidX dependencies. |
| Current JVM test-report validation | **Passed in hosted CI** | Run `51920593488` reported **23 tests, 0 failures, 0 errors, 0 skipped**, including OS 3 defaults, exact migration, backup round trips, and invalid-value rejection. |
| Current APK badging and signature | **Passed on the CI runner** | Run `51920593488` verified the debug package/launchable `MainActivity` and `apksigner` signature. This is not installation or release-signing verification. |
| Physical device / EMUI / emulator tests | **Not run** | No device or emulator was available. No current APK was installed or launched; readability, visual-reference matching, and runtime behavior remain unverified. |

Earlier local compiler stubs, temporary AAPT2 substitutions, and pure-test runners were supplementary historical checks only. They are not claimed as validation of this revision. The current hosted run supplied the real dependency resolution, Kotlin compilation, resource linking, tests, and APK checks.

### Verified current app-source artifacts

- [CI run `51920593488`](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488) / job `160526653664` / app-source commit `82dd968cdde558e0a73c4f2c576c0d747146e888` — **success**.
- [`Nothing-Launcher-debug` artifact `17901466078`](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488/artifacts/17901466078) — 4,024,599 bytes; includes APK, badging, and SHA-256 files.
- `unit-test-results` artifact `17901805146` — 11,171 bytes; `gradle-build-log` artifact `17900768173` — 1,564 bytes.
- CI annotations contained the 23-test success notice and APK verification notice, plus only the Node.js 20/actions and `setup-java` v4 deprecation warnings.

Signed CI artifact/log downloads failed with `EOF` in this sandbox, so artifact contents were not inspected locally. Exact test/APK notices were read from the hosted run page. Use a browser or build locally; no installation claim is made.

## Automated tests included in the project

There are **23 JVM tests** across five classes:

- `LauncherLogicTest.kt` — 4 tests: literal/case-insensitive search, hidden-package filtering, glyph mapping/matrix validation, grid capacity/slot normalization, and the bounded two-row fresh-home shortcut count.
- `GestureTrackerTest.kt` — 4 tests: pinch versus swipe/tap, multi-touch cancellation, ordinary swipe/double-tap behavior, and interactive-area exclusion.
- `LayoutValidationTest.kt` — 6 tests: page/dock/widget JSON round trip, duplicate/malformed data rejection, widget span/system fields, component validation, OS 3 visual defaults, and defensive settings bounds.
- `LegacyVisualMigrationTest.kt` — 7 tests: exact original and rejected-digital combinations, fresh OS 3 defaults, saved-version behavior, partial choices, explicit clock/wallpaper choices, and explicit new visual choices.
- `BackupManagerTest.kt` — 2 tests: visual-field round trip and older-backup defaults, plus unknown clock/icon/wallpaper rejection.

`app/src/androidTest/java/com/nothing/launcher/LayoutJsonTest.kt` contains instrumentation sources for JSON round trips and corrupt/unsupported schemas. CI compiles these sources but does not execute them without a device/emulator. The test-only JVM `org.json` dependency is not packaged in the APK.

Run them in Android Studio or with:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Required functional device matrix

Do not mark the project release-ready until every applicable row is tested on Android 10/EMUI 12 and at least one newer Android version.

### OS 3-inspired visual defaults and migration

- [ ] Fresh install shows the original blue wallpaper, analog clock/date shelf, circular original artwork, bottom dock, pill search, system-sans labels, and visible home/dock labels.
- [ ] Fresh four-column home shows at most eight initial shortcuts and five-column home at most ten; the drawer still shows every installed app.
- [ ] Digital clock, dot clock, Doto, dot/grid wallpaper, and grayscale monochrome icons work only when explicitly selected; switching back restores the selected defaults.
- [ ] An existing install with either exact legacy default combination migrates once; later choices survive restart.
- [ ] Partially customized legacy settings and explicit clock/wallpaper/icon/label/clock-visibility choices are not overwritten.
- [ ] Home, dock, drawer, search pill, page indicator, clock/date shelf, settings, and onboarding have clear hierarchy and usable contrast in dark and light themes.
- [ ] Long labels, non-Latin text, large system font sizes, narrow screens, and short landscape screens do not clip controls; onboarding buttons remain reachable by scrolling.
- [ ] Four/five dock slots remain fully visible after rotation and inset changes; large icon settings do not clip dock labels.
- [ ] Analog hands/ticks, digital AM/PM text, and optional dot clock remain legible in narrow widgets.
- [ ] Installed icons, missing icon-pack entries, uninstalled packs, grayscale treatment, and geometric/monogram fallbacks render without stale recycled artwork.
- [ ] Compare the result with the user's chosen Nothing OS 3 reference on the actual device; do not treat source inspection as visual equivalence.

### Discovery and launching

- [ ] Fresh install discovers real installed launcher activities; no sample apps appear.
- [ ] Install an app while the drawer is open: it appears without restarting the launcher.
- [ ] Remove an app: drawer entry disappears and home/dock references are reconciled.
- [ ] Update an app: label/icon refresh and launch still opens the correct component.
- [ ] Launch phone, messages, browser, camera, settings, and a third-party app from home, dock, and drawer.
- [ ] Deny optional permissions: launcher still opens and no permission-related crash occurs.

### Drawer and icons

- [ ] Search empty query, no match, mixed case, package name, spaces, `[`, `.*`, and non-Latin text.
- [ ] Clear search restores the complete list; hidden apps remain excluded.
- [ ] Open Settings from drawer overflow and return without losing drawer state.
- [ ] Change drawer columns and alphabetical setting; rotate the device.
- [ ] Scroll a device with 100+ apps; inspect dropped frames and icon-cache behavior.
- [ ] Verify installed artwork, grayscale treatment, geometric/monogram fallback, and an installed standard icon pack; uninstall the pack and verify safe fallback.

### Home, pages, dock, and widgets

- [ ] Add/remove/reorder pages; swipe between them; kill and relaunch; confirm persistence.
- [ ] Long-press to edit; add/replace/remove shortcuts; drag within a page and across a page edge.
- [ ] Drag to the remove zone; verify the shortcut stays removed after restart.
- [ ] Change every dock slot, dock count, home/dock labels, icon size, grid rows/columns.
- [ ] Hide/show the home clock/date shelf and verify the setting survives restart.
- [ ] Apply stock blue, plain, dot, grid, system, and custom wallpapers in dark and light themes.
- [ ] Add/remove/resize every custom widget; verify clock/date/calendar/battery values against the system.
- [ ] Test weather granted, denied, offline, and no-last-known-location states.
- [ ] Test music with notification access granted/denied and playing/paused media.
- [ ] Test Screen Time with Usage Access granted/denied.
- [ ] Host a third-party AppWidget, configure it if required, resize/remove it, and reboot.

### Settings, gestures, and system integration

- [ ] Change every setting, force-stop/relaunch, and verify persistence and live application.
- [ ] Export backup, reset/wipe launcher data, import it, and compare layout/settings, including analog/digital/dot clock, icon style, labels, and clock visibility.
- [ ] Restore an older schema-1 backup without the newer visual fields; verify current defaults and all other settings.
- [ ] Import malformed, invalid-clock/icon/wallpaper, and wrong-schema backup files; verify graceful rejection.
- [ ] Set default home through the role prompt and through EMUI Settings; switch away and back.
- [ ] Test swipe up, swipe down, double-tap app, double-tap lock, and pinch with each gesture enabled/disabled.
- [ ] Verify double-tap on an app icon does not additionally trigger the empty-home gesture.
- [ ] Test accessibility/notification permission revoked while the launcher is running.
- [ ] Test status bar, three-button navigation, gesture navigation, rotation, split-screen/multi-window if supported.
- [ ] Enable system reduced motion and each launcher animation-speed option.

### Performance and recovery

- [ ] Measure cold start using the `NothingLauncher: First frame` log on a mid-range device.
- [ ] Measure RAM and battery over an idle hour; confirm no ordinary launcher service or polling loop is running.
- [ ] Force-stop and reopen repeatedly; verify settings/layout are not corrupted.
- [ ] Trigger a controlled crash in a debug build; verify restart guard and atomic layout recovery.
- [ ] Test low storage and revoked wallpaper/backup URIs.

## Release rule

A successful CI build, test task, and APK signature check are only rows in this matrix. Physical Huawei P40/EMUI behavior, APK installation, backup/icon-pack round trips, battery, smoothness, and Nothing OS 3 visual matching remain explicitly unverified until the corresponding rows are completed and recorded with device model, EMUI/Android version, date, and results.
