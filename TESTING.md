# Testing and verification record

## Checks actually performed in this environment

| Check | Result | Meaning / limit |
|---|---|---|
| XML well-formedness scan | Passed locally | All source XML files parsed successfully after the latest edits. |
| AAPT2 resource compilation | Passed locally | Layouts, drawables, values, PNG wallpaper tiles, and XML resources compiled during the earlier resource check. |
| Standalone AAPT2 resource link | Passed earlier with temporary platform-theme substitutions | AndroidX AARs were unavailable locally, so `Theme.AppCompat` and its attributes were replaced only in a temporary copy. The delivered project uses real AndroidX dependencies in CI. |
| Real clean Gradle build | **Passed in GitHub Actions** | `clean testDebugUnitTest assembleDebug assembleDebugAndroidTest` resolved real AGP/AndroidX dependencies, compiled production and instrumentation sources, ran JVM tests, and assembled the debug APK. |
| JVM test-report validation | **Passed in GitHub Actions** | CI requires result XML, at least one test, and zero failures/errors; the summary is uploaded with the reports. Signed artifact download was unavailable in the sandbox, so per-test output was not inspected locally. |
| APK badging and signature | **Passed on the CI runner** | AAPT2 confirmed the debug package and launchable `MainActivity`; `apksigner verify --print-certs` passed. SHA-256 and badging are uploaded with `Nothing-Launcher-debug`. This is not installation or release-signing verification. |
| Manifest/resource reference checks | Passed earlier locally | The resource-only check confirmed package, minSdk 26, targetSdk 34, HOME/LAUNCHER declarations, and no missing production `R.*` references. CI independently compiles the current resources/manifest. |
| Full Kotlin source compiler check | Passed locally with temporary stubs | All current production Kotlin sources compiled with zero errors against Android 34 plus out-of-repo AndroidX API stubs. Real AGP compilation in CI is the authoritative dependency check. |
| Local pure logic tests | 8 passed | Four original search/glyph/grid tests plus four multi-touch/gesture state tests executed with a temporary lightweight JUnit-compatible runner. |
| Physical device / EMUI / emulator tests | **Not run** | No device or emulator was available. The CI APK was not installed or launched. |

The temporary compiler stubs, downloaded tools, and linked resource-only validation APK are outside the repository and are not deliverables. A resource-only validation APK is not an installable launcher and is deliberately not presented as one. GitHub Actions artifact metadata is visible, but this sandbox's signed blob downloads fail with `EOF`; use the Actions artifact in a browser or build locally.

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
  - component validation and defensive settings bounds
  - uses a test-only JVM `org.json` dependency; it is not packaged in the APK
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
- [ ] Verify common glyphs, unknown-app fallback, and an installed standard icon pack; uninstall the pack and verify fallback.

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
- [ ] Export backup, reset/wipe launcher data, import it, and compare layout/settings.
- [ ] Import malformed and wrong-schema backup files; verify graceful rejection.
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
