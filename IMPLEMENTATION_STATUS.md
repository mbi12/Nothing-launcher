# Implementation status by phase

The checkboxes in `PHASES.md` are acceptance criteria, not claims that device testing occurred. Source for every phase is present on this branch. The table distinguishes implementation from verification.

| Phase | Source status | Verification status / remaining work |
|---|---|---|
| **0 — Foundation & scaffold** | Implemented: Gradle settings/build files, wrapper, manifest, theme/resources, architecture classes, onboarding, default-home role flow | Resources and manifest checked with AAPT2; normal Android Studio Gradle sync/APK build still required |
| **1 — Core launcher** | Implemented: real discovery, package broadcasts, explicit launches, home/dock, drawer/search/hide, default launcher, rotation handling | Four local logic tests passed; install/remove/update/launch behavior needs device tests |
| **2 — Icon system & identity** | Implemented: Canvas dot clock, 12/24-hour and date, minute broadcasts, 7×7 glyphs, fallback renderer, bounded cache, Doto OFL font, monochrome themes | Compiler/resource checks passed; visual sharpness, cache performance, and appearance need device review |
| **3 — Pages, editing & wallpaper** | Implemented: ViewPager2 pages, add/remove/reorder, persistent shortcuts, long-press edit, native drag/drop, edge moves, remove zone, grid reflow, dock picker, bundled/system/custom wallpapers | Persistence logic is present; drag timing and EMUI behavior need physical-device QA |
| **4 — Widgets** | Implemented: six custom data-backed widgets, placement/removal/span resizing, entrance animations, real AppWidgetHost picker/bind/configure/delete flow | Permission, provider, offline, media-session, and OEM widget behavior need device tests |
| **5 — Settings, gestures & system** | Implemented: eight separate settings sections, all listed controls, hidden apps, icon packs, wallpaper picker, gesture configuration, optional Accessibility/notification services, backup/restore actions, insets | Every control needs a persistence/device pass; platform-limited gestures are documented rather than faked |
| **6 — Animation, performance & EMUI** | Implemented: drawer/icon/page/widget/search animations, spring settling, reduced motion, speed control, first-frame log, no polling/service loop, crash guard, atomic writes, accessibility descriptions | No RAM/battery/frame-rate/EMUI measurements were possible; these are release blockers, not claimed passes |
| **7 — Icon packs, backup & release** | Implemented: standard pack discovery/appfilter parsing, schema-validated SAF backup/restore, unit/instrumentation test sources, install/limitations/testing docs | **Debug APK not produced** in this environment. Real dependency resolution, icon-pack round trip, backup round trip, and final device QA remain |

## Deliverable checklist

1. Complete Android Studio project — **present**
2. Full Kotlin source — **present**
3. `AndroidManifest.xml` — **present and resource-linked**
4. Resources and custom icon/wallpaper assets — **present**
5. Launcher theme and styles — **present**
6. Gradle configuration and wrapper — **present**
7. Debug APK — **not produced here; build instructions supplied**
8. Installation instructions — **`INSTALL.md` present**
9. Default-home instructions — **`INSTALL.md` present**
10. Limitations list — **`LIMITATIONS.md` present**

The project should therefore be described as a complete **source implementation handoff**, not a verified release APK.
