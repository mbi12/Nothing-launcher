# Limitations and honest release notes

## Verification limitation for this handoff

- App-source commit `82dd968cdde558e0a73c4f2c576c0d747146e888` passed hosted CI run `51920593488`: a clean real Gradle/AGP build, **23 JVM tests** with zero failures/errors/skips, instrumentation-test compilation, and APK badging/signature checks. Later documentation-only commits do not alter those app sources; use the run matching the commit you install.
- CI produced `Nothing-Launcher-debug` artifact `17901466078` (4,024,599 bytes). The sandbox's signed artifact and log downloads fail with `EOF`, so the APK was not downloaded, installed, or run here. CI verification is not release signing or device validation.
- No physical Huawei P40, EMUI 12 device, emulator, or Android 10 device was available. No claim of device, battery, frame-rate, readability, visual-reference matching, or EMUI testing is made.
- Earlier local stubs were supplementary only; the current hosted run supplied the real AndroidX/AGP dependency and compilation check. No local stub or resource-only result is presented as runtime proof. Runtime behavior still requires the device matrix in `TESTING.md`.

## Android platform restrictions

1. **Swipe-down for notifications:** an ordinary launcher cannot programmatically expand the system notification shade. The optional implementation uses an Accessibility service that the user must enable manually. If it is disabled, the launcher explains the limitation instead of pretending the gesture worked. EMUI may revoke or restrict accessibility services.
2. **Double-tap lock:** this also requires the optional Accessibility service and Android 9+ (`GLOBAL_ACTION_LOCK_SCREEN`). It is not available as a normal launcher API and is not forced on the user. Device Admin was deliberately not requested.
3. **System widgets:** `AppWidgetHost` is implemented, including picker, bind, configure, hosting, and deletion. Widget behavior still depends on each provider and OEM. A provider can reject binding, require a configuration screen, or render differently on EMUI. Failures show a placeholder rather than crashing.
4. **Package visibility:** Android 11+ visibility rules are addressed with launcher/home/icon-pack `<queries>`. A device or OEM that further restricts package queries can reduce the apps visible to the drawer. The target P40/API 29 does not use the newer visibility enforcement.
5. **Wallpapers:** system wallpaper uses the normal `SHOW_WALLPAPER` window flag. Live-wallpaper behavior, wallpaper colors, and EMUI's launcher transitions are controlled by the system. Custom wallpaper access is URI-based and can be revoked by the user.
6. **Gesture navigation:** window insets are handled for status/navigation bars, but OEM gesture areas and EMUI's own launcher gestures can conflict with launcher gestures. Three-button and gesture navigation both need on-device verification.

## Design and licensing

- The proprietary Nothing OS font and original Nothing icon artwork are not bundled. Installed app/icon-pack artwork is rendered from the device at runtime. Original solid geometric symbols, monograms, and the optional dot-matrix clock provide fallbacks or accents. **Doto** is bundled as an optional OFL-licensed font; its license is included under `app/src/main/assets/fonts/`.
- The selected direction is Nothing OS 3-inspired: an original blue wallpaper, analog clock/date shelf, circular icons, bottom dock, and pill search. System sans and original installed artwork are the defaults; digital/dot clocks, Doto, dot wallpapers, and grayscale monochrome icons are optional. This is not an exact proprietary OS reproduction.
- Installed artwork is inset and clipped to circles, so badges, adaptive-icon masks, transparent artwork, and OEM icon shapes can look different from the system's original presentation. Grayscale monochrome is a treatment of installed artwork, not designer-drawn Nothing icons; geometric/monogram fallbacks are also not identical to Nothing assets.
- Icon packs are supported through common `appfilter.xml` conventions and standard pack-discovery intents. Proprietary pack formats, dynamic icon-pack APIs, and every third-party pack cannot be guaranteed.
- Readability, contrast, font scaling, dock fit, drawer hierarchy, and visual similarity still require on-device review; source inspection and resource linking cannot prove them.

## Data and optional services

- Weather requires network access and a usable last-known location. It uses Open-Meteo without an API key or Play Services. No continuous location polling is performed; offline/permission-denied states are shown. Weather data is cached for the last successful response.
- Music controls depend on Android exposing an active `MediaSession` and the user granting notification access. Some apps/OEMs do not expose sessions or accept transport controls.
- Screen Time depends on Usage Access and the data retained by Android's `UsageStatsManager`. It is a device-reported estimate, not a tamper-proof parental-control measure.
- Calendar is a real current-month date grid. It does not read private calendar events and therefore does not request calendar permission.
- Backup is a versioned JSON file containing launcher settings/layout, not a backup of other apps or their data. Restore parses and validates the complete file before changing either store, and rolls back the layout if the settings commit fails. Layout and `file:` URI writes use `AtomicFile`; generic SAF document providers do not expose atomic rename, so content-URI export stages, syncs, verifies, and makes a best-effort rollback of the previous contents instead. A provider failure or process death during that copy can still leave a partial destination. Restoring a component whose app is no longer installed leaves no fake launch action; only confirmed missing components are reconciled away.

## Performance and OEM behavior

- The launcher has no ordinary background service, wake lock, location loop, or clock polling loop. Optional Accessibility/notification services are bound by Android only after the user enables them. Short icon/weather coroutines run only when requested.
- Actual cold-start time, RAM use, battery drain, drag/drop smoothness, and 60 fps scrolling must be measured on the target device. A first-frame timing log is included for that measurement.
- EMUI process management, AppGallery packages, custom icon shapes, and Huawei's default-app prompts can differ from stock Android. These require physical-device QA before release.
- Drag between pages uses page-edge detection and Android's native drag/drop framework. Fast drags near an edge can be OEM/animation-timing sensitive and should be tested on the P40.

## Security and scope

No root access, protected-system modification, device-owner privilege, accessibility content collection, or Google Play Services dependency is used. The optional accessibility service does not retrieve window content. The notification listener is used only to authorize media-session access; notification content is not displayed or stored.
