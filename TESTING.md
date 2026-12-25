# Testing and verification record

## Checks actually performed in this environment

| Check | Result | Meaning / limit |
|---|---|---|
| XML well-formedness scan | Passed | All source XML files parsed successfully. |
| AAPT2 resource compilation | Passed | Layouts, drawables, values, PNG wallpaper tiles, and XML resources compiled. |
| Standalone AAPT2 resource link | Passed with temporary platform-theme substitutions | AndroidX AARs were unavailable, so `Theme.AppCompat` and its attributes were replaced only in a temporary copy for linking. The delivered Gradle project still uses AppCompat. |
| Manifest badging inspection | Passed | Confirmed package, minSdk 26, targetSdk 34, and MainActivity `HOME`/`LAUNCHER` declarations. |
| Kotlin resource-reference audit | Passed | Every production `R.*` reference was found in the actual AAPT2-generated `R.java`; no missing IDs/assets. |
| Pure Kotlin model/logic compilation | Passed | Models, JSON, settings snapshot, search, grid math, and glyph definitions compiled against Android 34 and Kotlin tooling. |
| Full Kotlin source compiler check | Passed with temporary AndroidX stubs | All production Kotlin sources compiled with zero errors against Android 34 plus out-of-repo AndroidX API stubs. This is not a substitute for resolving real AndroidX AARs with Gradle. |
| Local logic tests | 4 passed | Search literals/case handling, hidden packages, glyph mapping/matrix validity, and grid normalization were executed with a temporary lightweight JUnit-compatible runner. |
| Gradle `assembleDebug` | **Not run** | No complete Android SDK/Google Maven toolchain was available. No APK was produced. |
| Physical device / EMUI / emulator tests | **Not run** | No device or emulator was available. |

The temporary compiler stubs, downloaded tools, and linked resource-only validation APK are outside the repository and are not deliverables. A resource-only validation APK is not an installable launcher and is deliberately not presented as one.

## Automated tests included in the project

- `app/src/test/java/com/nothing/launcher/LauncherLogicTest.kt`
  - literal and case-insensitive app search
  - special-character queries that must not be treated as regex
  - hidden-package filtering
  - common glyph mapping and 7×7 matrix validation
  - grid capacity and slot normalization
- `app/src/androidTest/java/com/nothing/launcher/LayoutJsonTest.kt`
  - page/dock/widget JSON round trip
  - corrupt/unsupported schema rejection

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

A successful source compile is only one row in this matrix. Physical Huawei P40/EMUI behavior, APK installation, battery, and smoothness remain explicitly unverified until the corresponding rows are completed and recorded with device model, EMUI/Android version, date, and results.
