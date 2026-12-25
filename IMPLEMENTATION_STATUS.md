# Implementation status by phase

The checkboxes in `PHASES.md` are acceptance criteria, not claims that device testing occurred. Source for every phase is present on this branch. The latest readability direction supersedes conflicting dot-heavy visual defaults: system sans, a digital clock, installed artwork, readable dock labels, and solid progress are now the defaults; dot styling remains optional.

**Verification boundary:** local production/test-source stub compilation, 16 pure tests, XML parsing, AAPT2 compile/link, and resource-reference audits pass for the current redesign. Five JSON-dependent JVM tests have not run locally. The current redesign's hosted Gradle/test/APK run is **pending**. Earlier baseline commit `fd865bd` passed CI run `51850146195` with 13 JVM tests and APK badging/signature checks; that older result is not evidence for the redesigned sources.

| Phase | Source status | Verification status / remaining work |
|---|---|---|
| **0 — Foundation & scaffold** | Implemented: Gradle settings/build files, wrapper, manifest, theme/resources, architecture classes, scrollable onboarding, default-home role flow | Current local source/resource checks pass; hosted redesign build pending. Installation and default-home selection still need device tests |
| **1 — Core launcher** | Implemented: real discovery, package broadcasts, explicit launches, home/dock, drawer/search/hide, default launcher, rotation handling | Current pure search/grid/gesture tests pass locally; full hosted suite pending. Install/remove/update/launch behavior needs device tests |
| **2 — Icon system & identity** | Implemented: readable digital-first clock with optional dots, 12/24-hour and date, minute broadcasts, installed-artwork-first icons, solid geometric/monogram fallbacks, bounded cache, optional Doto OFL font, dark/light surfaces with red accent | Current stub compilation and AAPT2 linking pass. Visual sharpness, contrast, cache performance, recycling, migration, and appearance need hosted build and device review |
| **3 — Pages, editing & wallpaper** | Implemented: ViewPager2 pages, add/remove/reorder, accent page indicator, validated persistent shortcuts, long-press edit, native drag/drop, edge moves, remove zone, grid reflow, dock picker, bundled/system/custom wallpapers | Schema and mutation code compile; JSON tests await hosted runtime. Dock width/height rebinds after layout. Drag timing, failure injection, and EMUI behavior need physical-device QA |
| **4 — Widgets** | Implemented: six custom data-backed widgets, placement/removal/span resizing, entrance animations, digital/optional-dot clock, solid battery bar, real AppWidgetHost allocation/picker/bind/configure/delete flow with cleanup | Source compilation passes. Permission, provider, offline, media-session, restored-widget, and OEM widget behavior need device tests |
| **5 — Settings, gestures & system** | Implemented: eight separate settings sections, readable labels, optional clock/font choices, hidden apps, icon packs, wallpaper picker, gesture configuration, optional Accessibility/notification services, backup/restore actions, insets, versioned legacy visual migration | Migration policy and defaults have local pure tests; backup JSON tests await hosted runtime. Save-failure feedback and multi-touch state tests are included. Every control still needs a persistence/device pass |
| **6 — Animation, performance & EMUI** | Implemented: drawer/icon/page/widget/search animations, spring settling, reduced motion, speed control, first-frame log, no polling/service loop, loop-limited crash restart guard, validated atomic layout writes, accessibility descriptions | No RAM/battery/frame-rate/EMUI measurements were possible; these are release blockers, not claimed passes |
| **7 — Icon packs, backup & release** | Implemented: standard pack discovery/appfilter parsing with artwork preserved, schema-validated SAF backup/restore with optional `clockStyle`, prevalidation and rollback handling, 21 JVM test sources, instrumentation test sources, install/limitations/testing docs | **Current hosted debug APK is pending.** The earlier baseline APK is not a redesigned deliverable. Icon-pack round trip, backup round trip, installation, and final device QA remain |

## Deliverable checklist

1. Complete Android Studio project — **present**
2. Full Kotlin source — **present; current stub compilation passes**
3. `AndroidManifest.xml` — **present; earlier real AGP compilation passed, current hosted compilation pending**
4. Resources and custom icon/wallpaper assets — **present; current AAPT2 compile/link passes**
5. Launcher theme and styles — **present**
6. Gradle configuration and wrapper — **present and used by CI**
7. Debug APK — **earlier baseline produced by CI; redesigned APK pending hosted build**
8. Installation instructions — **`INSTALL.md` present**
9. Default-home instructions — **`INSTALL.md` present**
10. Limitations list — **`LIMITATIONS.md` present**

The project is therefore a **locally checked redesign with a previously build-verified baseline**, not yet a redesigned CI artifact or a device-tested EMUI launcher. See `TESTING.md` for exact checks and `LIMITATIONS.md` for the remaining release blockers.
