# Implementation status by phase

The checkboxes in `PHASES.md` are acceptance criteria, not claims that device testing occurred. Source for every phase is present on this branch. The current direction is the user-selected **Nothing OS 3-inspired stock home**: analog clock/date shelf, original installed artwork in circles, optional grayscale monochrome, readable system-sans labels, visible home/dock labels by default, solid progress, blue wallpaper, bottom dock, and pill search. Digital/dot clocks and Doto remain optional. This supersedes the rejected red-accent/digital-header direction without claiming an exact proprietary OS match.

**Verification boundary:** app-source commit `82dd968cdde558e0a73c4f2c576c0d747146e888` passed [hosted CI run `51920593488`](https://github.com/mbi12/Nothing-launcher/actions/runs/51920593488), job `160526653664`. Real clean Gradle/AGP compilation, resource linking, instrumentation-test compilation, all **23 JVM tests** (zero failures/errors/skips), and debug APK badging/signature checks passed. XML parsing, `git diff --check`, and a resource-reference audit also passed locally before the final source commit. No physical-device, EMUI, installation, readability, or visual-runtime testing is claimed.

| Phase | Source status | Verification status / remaining work |
|---|---|---|
| **0 — Foundation & scaffold** | Implemented: Gradle settings/build files, wrapper, manifest, theme/resources, architecture classes, scrollable onboarding, default-home role flow | Real hosted build and APK badging checks passed for `82dd968`; installation and default-home selection still need device tests |
| **1 — Core launcher** | Implemented: real discovery, package broadcasts, explicit launches, home/dock, drawer/search/hide, default launcher, rotation handling | Hosted JVM suite passed 23/23. Install/remove/update/launch behavior needs device tests |
| **2 — Icon system & identity** | Implemented: analog-first clock with digital/dot alternatives, 12/24-hour and date, minute broadcasts, original-artwork-first circular icons, optional grayscale treatment, geometric/monogram fallbacks, bounded cache, optional Doto OFL font, neutral surfaces | Real AGP compilation/resource linking passed. Visual sharpness, contrast, cache performance, recycling, migration, and appearance need device review |
| **3 — Pages, editing & wallpaper** | Implemented: ViewPager2 pages, add/remove/reorder, neutral page indicator, validated persistent shortcuts, long-press edit, native drag/drop, edge moves, remove zone, grid reflow, dock picker, original blue/system/custom/bundled wallpapers; fresh homes use two shortcut rows | Hosted JSON/schema tests passed. Existing initialized layouts are preserved. Drag timing, failure injection, and EMUI behavior need physical-device QA |
| **4 — Widgets** | Implemented: six custom data-backed widgets, placement/removal/span resizing, entrance animations, analog/digital/dot clock, solid battery bar, real AppWidgetHost allocation/picker/bind/configure/delete flow with cleanup; separate hideable home clock/date shelf | Real compilation passed. Permission, provider, offline, media-session, restored-widget, and OEM widget behavior need device tests |
| **5 — Settings, gestures & system** | Implemented: eight separate settings sections, readable labels, analog/digital/dot and original/monochrome choices, independent home/dock labels, clock visibility, hidden apps, icon packs, wallpaper picker, gesture configuration, optional Accessibility/notification services, backup/restore actions, insets, versioned visual migration | Hosted migration/default/backup JSON tests passed. Save-failure feedback and multi-touch state tests are included. Every control still needs a persistence/device pass |
| **6 — Animation, performance & EMUI** | Implemented: drawer/icon/page/widget/search animations, spring settling, reduced motion, speed control, first-frame log, no polling/service loop, loop-limited crash restart guard, validated atomic layout writes, accessibility descriptions | No RAM/battery/frame-rate/EMUI measurements were possible; these are release blockers, not claimed passes |
| **7 — Icon packs, backup & release** | Implemented: standard pack discovery/appfilter parsing with artwork preserved, schema-validated SAF backup/restore with visual fields and older-backup defaults, prevalidation and rollback handling, 23 JVM tests, instrumentation test sources, install/limitations/testing docs | **Debug APK produced by run `51920593488`; artifact `17901466078` (4,024,599 bytes), badging and debug signature verified.** Icon-pack round trip, backup device round trip, installation, and final device QA remain |

## Deliverable checklist

1. Complete Android Studio project — **present**
2. Full Kotlin source — **present and compiled by real AGP for `82dd968`**
3. `AndroidManifest.xml` — **present and compiled by real AGP**
4. Resources and original icon/wallpaper assets — **present and linked by real AGP/AAPT2**
5. Launcher theme and styles — **present**
6. Gradle configuration and wrapper — **present and used successfully by CI**
7. Debug APK — **produced and verified in hosted run `51920593488`; artifact `17901466078`, not installed in this sandbox**
8. Installation instructions — **`INSTALL.md` present**
9. Default-home instructions — **`INSTALL.md` present**
10. Limitations list — **`LIMITATIONS.md` present**

The project is therefore a **build- and JVM-tested OS 3-inspired redesign with a CI debug artifact**, not a verified release APK, an exact Nothing OS reproduction, or a device-tested EMUI launcher. See `TESTING.md` for exact checks and `LIMITATIONS.md` for remaining release blockers.
