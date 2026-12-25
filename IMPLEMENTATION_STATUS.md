# Implementation status by phase

The checkboxes in `PHASES.md` are acceptance criteria, not claims that device testing occurred. Source for every phase is present on this branch. The latest readability direction supersedes conflicting dot-heavy visual defaults: system sans, a digital clock, installed artwork, readable dock labels, and solid progress are now the defaults; dot styling remains optional.

**Verification boundary:** redesign app-source commit `68fb09c39221b7118bcf21785610acd78e0cec4d` passed [hosted CI run `51855448705`](https://github.com/mbi12/Nothing-launcher/actions/runs/51855448705). Real clean Gradle/AGP compilation, resource linking, instrumentation-test compilation, all **21 JVM tests** (zero failures/errors/skips), and debug APK badging/signature checks passed. Local checks also passed 16 pure tests, XML parsing, AAPT2 compile/link, and resource-reference audits. Later documentation-only commits do not change the verified app sources. No physical-device, EMUI, installation, readability, or visual-runtime testing is claimed.

| Phase | Source status | Verification status / remaining work |
|---|---|---|
| **0 — Foundation & scaffold** | Implemented: Gradle settings/build files, wrapper, manifest, theme/resources, architecture classes, scrollable onboarding, default-home role flow | Real hosted build and APK badging checks passed for `68fb09c`; installation and default-home selection still need device tests |
| **1 — Core launcher** | Implemented: real discovery, package broadcasts, explicit launches, home/dock, drawer/search/hide, default launcher, rotation handling | Hosted JVM suite passed 21/21; local pure search/grid/gesture tests also passed. Install/remove/update/launch behavior needs device tests |
| **2 — Icon system & identity** | Implemented: readable digital-first clock with optional dots, 12/24-hour and date, minute broadcasts, installed-artwork-first icons, solid geometric/monogram fallbacks, bounded cache, optional Doto OFL font, dark/light surfaces with red accent | Real AGP compilation/resource linking passed. Visual sharpness, contrast, cache performance, recycling, migration, and appearance need device review |
| **3 — Pages, editing & wallpaper** | Implemented: ViewPager2 pages, add/remove/reorder, accent page indicator, validated persistent shortcuts, long-press edit, native drag/drop, edge moves, remove zone, grid reflow, dock picker, bundled/system/custom wallpapers | Hosted JSON/schema tests passed. Dock width/height rebinds after layout. Drag timing, failure injection, and EMUI behavior need physical-device QA |
| **4 — Widgets** | Implemented: six custom data-backed widgets, placement/removal/span resizing, entrance animations, digital/optional-dot clock, solid battery bar, real AppWidgetHost allocation/picker/bind/configure/delete flow with cleanup | Real compilation passed. Permission, provider, offline, media-session, restored-widget, and OEM widget behavior need device tests |
| **5 — Settings, gestures & system** | Implemented: eight separate settings sections, readable labels, optional clock/font choices, hidden apps, icon packs, wallpaper picker, gesture configuration, optional Accessibility/notification services, backup/restore actions, insets, versioned legacy visual migration | Hosted migration/default/backup JSON tests passed. Save-failure feedback and multi-touch state tests are included. Every control still needs a persistence/device pass |
| **6 — Animation, performance & EMUI** | Implemented: drawer/icon/page/widget/search animations, spring settling, reduced motion, speed control, first-frame log, no polling/service loop, loop-limited crash restart guard, validated atomic layout writes, accessibility descriptions | No RAM/battery/frame-rate/EMUI measurements were possible; these are release blockers, not claimed passes |
| **7 — Icon packs, backup & release** | Implemented: standard pack discovery/appfilter parsing with artwork preserved, schema-validated SAF backup/restore with optional `clockStyle`, prevalidation and rollback handling, 21 JVM tests, instrumentation test sources, install/limitations/testing docs | **Redesigned debug APK produced by run `51855448705`; artifact `17875412072` (4,017,749 bytes), badging and debug signature verified.** Icon-pack round trip, backup device round trip, installation, and final device QA remain |

## Deliverable checklist

1. Complete Android Studio project — **present**
2. Full Kotlin source — **present and compiled by real AGP for `68fb09c`**
3. `AndroidManifest.xml` — **present and compiled by real AGP**
4. Resources and custom icon/wallpaper assets — **present and linked by real AGP/AAPT2**
5. Launcher theme and styles — **present**
6. Gradle configuration and wrapper — **present and used successfully by CI**
7. Debug APK — **produced and verified in hosted run `51855448705`; artifact `17875412072`, not installed in this sandbox**
8. Installation instructions — **`INSTALL.md` present**
9. Default-home instructions — **`INSTALL.md` present**
10. Limitations list — **`LIMITATIONS.md` present**

The project is therefore a **build- and JVM-tested redesign with a CI debug artifact**, not a verified release APK or a device-tested EMUI launcher. See `TESTING.md` for exact checks and `LIMITATIONS.md` for the remaining release blockers.
