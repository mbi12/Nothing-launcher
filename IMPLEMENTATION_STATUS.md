# Implementation status by phase

The checkboxes in `PHASES.md` are acceptance criteria, not claims that device testing occurred. Source for every phase is present on this branch. A clean GitHub Actions build has compiled the real AndroidX/AGP project, run the JVM tests, compiled the instrumentation tests, assembled a debug APK, and checked its badging and debug signature. This is build verification, not physical-device or release verification.

| Phase | Source status | Verification status / remaining work |
|---|---|---|
| **0 — Foundation & scaffold** | Implemented: Gradle settings/build files, wrapper, manifest, theme/resources, architecture classes, onboarding, default-home role flow | Clean real Gradle build and CI APK badging checks passed; installation and default-home selection still need device tests |
| **1 — Core launcher** | Implemented: real discovery, package broadcasts, explicit launches, home/dock, drawer/search/hide, default launcher, rotation handling | JVM tests and report validation passed in CI; eight pure logic/gesture tests also passed locally. Install/remove/update/launch behavior needs device tests |
| **2 — Icon system & identity** | Implemented: Canvas dot clock, 12/24-hour and date, minute broadcasts, 7×7 glyphs, fallback renderer, bounded cache, Doto OFL font, monochrome themes | Real AGP compilation/resource linking passed in CI; visual sharpness, cache performance, recycling, and appearance need device review |
| **3 — Pages, editing & wallpaper** | Implemented: ViewPager2 pages, add/remove/reorder, validated persistent shortcuts, long-press edit, native drag/drop, edge moves, remove zone, grid reflow, dock picker, bundled/system/custom wallpapers | Schema and mutation code compile and JVM validation tests run in CI; drag timing, failure injection, and EMUI behavior need physical-device QA |
| **4 — Widgets** | Implemented: six custom data-backed widgets, placement/removal/span resizing, entrance animations, real AppWidgetHost allocation/picker/bind/configure/delete flow with cleanup | Permission, provider, offline, media-session, restored-widget, and OEM widget behavior need device tests |
| **5 — Settings, gestures & system** | Implemented: eight separate settings sections, listed controls, hidden apps, icon packs, wallpaper picker, gesture configuration, optional Accessibility/notification services, backup/restore actions, insets | Save-failure feedback and multi-touch state tests are included; every control still needs a persistence/device pass. Platform-limited gestures are documented rather than faked |
| **6 — Animation, performance & EMUI** | Implemented: drawer/icon/page/widget/search animations, spring settling, reduced motion, speed control, first-frame log, no polling/service loop, loop-limited crash restart guard, validated atomic layout writes, accessibility descriptions | No RAM/battery/frame-rate/EMUI measurements were possible; these are release blockers, not claimed passes |
| **7 — Icon packs, backup & release** | Implemented: standard pack discovery/appfilter parsing, schema-validated SAF backup/restore with prevalidation and rollback handling, JVM/instrumentation test sources, install/limitations/testing docs | **Debug APK produced by CI and uploaded as `Nothing-Launcher-debug`; badging and debug signature verified on the runner.** Icon-pack round trip, backup round trip, installation, and final device QA remain |

## Deliverable checklist

1. Complete Android Studio project — **present**
2. Full Kotlin source — **present**
3. `AndroidManifest.xml` — **present and compiled by AGP**
4. Resources and custom icon/wallpaper assets — **present and compiled by AGP**
5. Launcher theme and styles — **present**
6. Gradle configuration and wrapper — **present and used by CI**
7. Debug APK — **produced and verified in GitHub Actions; available from the successful run's artifacts, not installed in this sandbox**
8. Installation instructions — **`INSTALL.md` present**
9. Default-home instructions — **`INSTALL.md` present**
10. Limitations list — **`LIMITATIONS.md` present**

The project is therefore a **build-verified source project with a CI debug artifact**, not a verified release APK or a device-tested EMUI launcher. See `TESTING.md` for exact checks and `LIMITATIONS.md` for the remaining release blockers.
