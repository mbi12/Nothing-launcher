# Testing and verification record

## Checks actually performed in this environment

| Check | Result | Meaning / limit |
|---|---|---|
| Current XML well-formedness scan | **Passed locally** | All 30 source XML files parsed successfully after the latest edits. |
| Current AAPT2 resource compilation | **Passed locally** | Current layouts, drawables, values, wallpaper assets, and XML resources compiled successfully. |
| Current standalone AAPT2 resource link | **Passed locally with temporary AppCompat substitutions** | AndroidX AARs were unavailable locally, so only a temporary copy replaced the AppCompat parent and declared its two attributes. The delivered project was unchanged; hosted run `51855448705` subsequently supplied real AndroidX/AGP validation. |
| Current manifest/resource reference audit | **Passed locally** | Fresh R.java contained 157 fields; all 63 production `R.*` references resolved, with `missing=[]`. This is supplementary to real Gradle resource linking. |
| Current Kotlin source compiler check | **Passed locally with temporary stubs** | All production sources and all 21 JVM test sources compiled against Android 34 plus out-of-repo AndroidX API stubs. Test compilation used Kotlin friend paths like Gradle. This does not prove real dependency resolution or runtime behavior. |
| Current local pure tests | **16 passed** | Search/glyph/grid, gesture, migration, component-validation, and settings-default/bounds tests passed. Five JSON-dependent layout/backup tests were not executed locally. |
| Redesign real clean Gradle build | **Passed in hosted CI** | App-source commit `68fb09c39221b7118bcf21785610acd78e0cec4d`, run `51855448705`, job `160317895743`: `clean testDebugUnitTest assembleDebug assembleDebugAndroidTest` succeeded with real AGP/AndroidX dependencies. Later documentation-only commits do not alter those sources. |
| Redesign JVM test-report validation | **Passed in hosted CI** | Run `51855448705` reported **21 tests, 0 failures, 0 errors, 0 skipped**, including migration and backup clock-style tests. |
| Redesign APK badging and signature | **Passed on the CI runner** | Run `51855448705` verified the debug package/launchable `MainActivity` and `apksigner` signature. Artifact `Nothing-Launcher-debug` ID `17875412072`, 4,017,749 bytes. This is not installation or release-signing verification. |
| Earlier baseline real Gradle build | **Passed in GitHub Actions** | Baseline commit `fd865bd51e1413922694ba5402eebadec6b33b45`, run `51850146195`, passed `clean testDebugUnitTest assembleDebug assembleDebugAndroidTest`. This does not cover the redesign. |
| Earlier baseline JVM/APK checks | **Passed in GitHub Actions** | Baseline run reported 13 tests, zero failures/errors/skips, verified debug badging/signature, and uploaded artifacts. It is historical evidence only. |
| Physical device / EMUI / emulator tests | **Not run** | No device or emulator was available. No baseline or redesigned APK was installed or launched; readability and visual behavior remain unverified. |

### Verified redesign artifacts

- [CI run `51855448705`](https://github.com/mbi12/Nothing-launcher/actions/runs/51855448705) / job `160317895743` / app-source commit `68fb09c39221b7118bcf21785610acd78e0cec4d` — **success**.
- [`Nothing-Launcher-debug` artifact `17875412072`](https://github.com/mbi12/Nothing-launcher/actions/runs/51855448705/artifacts/17875412072) — 4,017,749 bytes; includes APK, badging, and SHA-256 files.
- `unit-test-results` artifact `17874788662` — 11,143 bytes; `gradle-build-log` artifact `17874559164` — 1,569 bytes.
- CI annotations contained the 21-test success notice and APK verification notice, plus only the Node.js 20/actions and `setup-java` v4 deprecation warnings.

The temporary compiler stubs, downloaded tools, and linked resource-only validation APK are outside the repository and are not deliverables. A resource-only validation APK is not an installable launcher and is deliberately not presented as one. Signed CI artifact/log downloads failed with `EOF` in this sandbox, so artifact contents were not inspected locally; exact test/APK notices were read from the hosted run page. Use a browser or build locally.

## Automated tests included in the project

- `app/src/test/java/com/nothing/launcher/LauncherLogicTest.kt`
  - literal and case-insensitive app search
  - special-character queries that must not be treated as regex
  - hidden-package filtering
  - common glyph mapping and 7×7 matrix validation
  - grid capacity and slot normalization
- `app/src/test/java/com/nothing/launcher/GestureTrackerTest.kt`
  - pinch versus swipe/tap after pointer lift
  - multi-touch cancellation of pending double taps
  - ordinary swipe/double-tap behavior and interactive-area exclusion
- `app/src/test/java/com/nothing/launcher/LayoutValidationTest.kt`
  - page/dock/widget JSON round trip
  - duplicate slot, malformed component, invalid span, and system-widget rejection
  - component validation, readable visual defaults, and defensive settings bounds
  - uses a test-only JVM `org.json` dependency; it is not packaged in the APK
- `app/src/test/java/com/nothing/launcher/LegacyVisualMigrationTest.kt`
  - exact legacy-default migration, fresh defaults, partial-choice preservation
  - explicit clock-choice preservation and saved-version behavior
- `app/src/test/java/com/nothing/launcher/BackupManagerTest.kt`
  - clock-style round trip and older-backup digital default
  - unknown clock-style rejection
- `app/src/androidTest/java/com/nothing/launcher/LayoutJsonTest.kt`
  - instrumentation source for page/dock/widget JSON round trip and corrupt/unsupported schema rejection
  - compiled by CI; not executed without a device/emulator

Run them in Android Studio or with:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Required functional device matrix

Do not mark the project release-ready until every applicable row is tested on Android 10/EMUI 12 and at least one newer Android version.

### Readable visual defaults and migration

- [ ] Fresh install defaults to system sans, digital clock, visible dock labels, and recognizable installed artwork.
- [ ] Dot clock, Doto, and dot wallpaper work only when explicitly selected; switching back restores readable defaults.
- [ ] An existing install with the exact legacy Doto/hidden-label/no-clock-style combination migrates once; later choices survive restart.
- [ ] Partially customized legacy settings are not overwritten by the migration.
- [ ] Home, dock, drawer, handle, page indicator, clock, settings, and onboarding have clear hierarchy and usable contrast in dark and light themes.
- [ ] Long labels, non-Latin text, large system font sizes, narrow screens, and short landscape screens do not clip controls; onboarding buttons remain reachable by scrolling.
- [ ] Four/five dock slots remain fully visible after rotation and inset changes; large icon settings do not clip dock labels.
- [ ] Digital clock and AM/PM text fit narrow widgets; optional dot clock remains legible.
- [ ] Installed icons, missing icon-pack entries, uninstalled packs, and geometric/monogram fallbacks render without stale recycled artwork.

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
- [ ] Change drawer columns and alphabetical setting; rotate the device.
- [ ] Scroll a device with 100+ apps; inspect dropped frames and icon-cache behavior.
- [ ] Verify installed artwork, geometric/monogram fallback, and an installed standard icon pack; uninstall the pack and verify safe fallback.

### Home, pages, dock, and widgets

- [ ] Add/remove/reorder pages; swipe between them; kill and relaunch; confirm persistence.
- [ ] Long-press to edit; add/replace/remove shortcuts; drag within a page and across a page edge.
- [ ] Drag to the remove zone; verify the shortcut stays removed after restart.
- [ ] Change every dock slot, dock count, labels, icon size, grid rows/columns.
- [ ] Apply plain, dot, grid, system, and custom wallpapers in dark and light themes.
- [ ] Add/remove/resize every custom widget; verify clock/date/calendar/battery values against the system.
- [ ] Test weather granted, denied, offline, and no-last-known-location states.
- [ ] Test music with notification access granted/denied and playing/paused media.
- [ ] Test Screen Time with Usage Access granted/denied.
- [ ] Host a third-party AppWidget, configure it if required, resize/remove it, and reboot.

### Settings, gestures, and system integration

- [ ] Change every setting, force-stop/relaunch, and verify persistence and live application.
- [ ] Export backup, reset/wipe launcher data, import it, and compare layout/settings, including clock style.
- [ ] Restore an older schema-1 backup without `clockStyle`; verify the digital default and all other settings.
- [ ] Import malformed, invalid-clock-style, and wrong-schema backup files; verify graceful rejection.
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

A successful CI build, test task, and APK signature check are only rows in this matrix. Physical Huawei P40/EMUI behavior, APK installation, backup/icon-pack round trips, battery, and smoothness remain explicitly unverified until the corresponding rows are completed and recorded with device model, EMUI/Android version, date, and results.
