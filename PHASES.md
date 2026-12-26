# Nothing Launcher — Complete Phased Plan

> Source: original project prompt (Sections 1–14 + Final Objective).
> Rule: **every requirement in the prompt appears in exactly one phase below.**
> A traceability matrix at the end proves nothing was dropped.
> No code is written until this plan is approved. Phases run in order — later phases depend on earlier ones.
>
> **Implementation note:** source for all phases has now been added on the active branch. Checkboxes below remain acceptance criteria, not claims of device testing. See `IMPLEMENTATION_STATUS.md` for the honest phase/deliverable status and `TESTING.md` for checks actually run.
>
> **Current Nothing OS 3-inspired direction:** the user selected the OS 3 stock-home structure and an analog clock default. The implementation uses an original blue wallpaper, analog clock/date shelf, circular original installed artwork, optional grayscale monochrome, readable system-sans labels, visible home/dock labels, solid progress, a bottom dock, and pill search. Digital/dot clocks, Doto, geometric glyph fallbacks, and dot wallpaper remain optional. This supersedes the rejected red-accent/digital-header direction; it is not an exact proprietary OS reproduction. Functional requirements and every unchecked acceptance/device test remain applicable. Original bullets are retained for traceability rather than presented as the current default design.

---

## Locked Technical Decisions (apply to all phases)

| Decision | Choice | Why |
|---|---|---|
| Language | Kotlin | Prompt requirement; modern, null-safe, concise |
| UI toolkit | Views + XML (not Compose) | API 26 compatibility, smaller APK, predictable behavior on EMUI 12 / Huawei P40, no extra runtime |
| Min / Target SDK | minSdk 26 (Android 8.0), compile/target SDK 34, compatibility target API 29 (Android 10 / EMUI 12) | Prompt requirement; P40 runs Android 10-based EMUI 12, but no device testing is claimed |
| Dependencies | AndroidX only (AppCompat, RecyclerView, ViewPager2, Lifecycle, DataStore). **No Google Play Services. No unnecessary libraries.** | Prompt requirement; keeps APK small and Huawei-compatible |
| Persistence | DataStore (settings) + lightweight JSON store (pages/shortcuts/hidden apps) | Survives process death, no database overhead |
| Icon rendering | Custom `Canvas` dot-matrix renderer + LRU bitmap cache | Sharp, consistent, fast; no blurry scaling |
| Clock rendering | Custom `View` drawing dot-matrix digits on Canvas | Nothing-style look without shipping a proprietary font |
| Font | Free/open dot-matrix-style font bundled as resource (NOT the proprietary Nothing font) | Licensing — see Limitations |
| Background work | **No ordinary background services or polling.** Time updates via system broadcast; only optional user-enabled Accessibility/notification system bindings and short requested icon/weather work exist. | Battery / RAM requirement |
| Build environment note | The sandbox initially lacked a complete Android SDK; the branch now also has a clean GitHub Actions Gradle build and APK verification workflow. Local Android Studio builds remain supported. No device testing is claimed. | Honesty requirement (Section 14) |

---

## PHASE 0 — Foundation & Project Scaffold

**Goal:** A clean, buildable Android Studio project that can be set as default launcher and shows a black home screen.

### Scope
- [ ] Android Studio project structure: `app/`, `gradle/`, `settings.gradle`, root + app `build.gradle` (Kotlin, AGP, minSdk 26, compileSdk 34)
- [ ] `AndroidManifest.xml`:
  - Main launcher activity with `ACTION_MAIN` + `CATEGORY_HOME` + `CATEGORY_LAUNCHER`
  - `<queries>` block for package visibility (Android 11+ safety, harmless on API 29)
  - `QUERY_ALL_PACKAGES` **not** requested unless needed; use launcher intent query instead (see Phase 1)
  - Theme, status bar, navigation bar declarations
- [ ] Launcher theme & styles: pure black background (`#000000`), white text, grey dividers (`#2A2A2A`-ish), no gradients, no Material color
- [ ] Base resources: colors, dimens, strings, dot-matrix font resource, black/mono wallpaper assets
- [ ] App architecture skeleton (classes exist, logic filled in later phases):
  - `MainActivity` (single-activity launcher)
  - `HomeScreenManager`, `AppDrawerFragment`, `AppDiscoveryManager`
  - `IconEngine`, `WidgetHost`/`CustomWidget` system, `GestureManager`
  - `LauncherSettings` (DataStore), `ThemeManager`, `AnimationController`
- [ ] `.gitignore`, `README.md` skeleton, `INSTALL.md` skeleton
- [ ] First-launch onboarding screen: explains how to set as default launcher (fires `ACTION_HOME` / `RoleManager.ROLE_HOME` on API 29+), handles EMUI's own prompt gracefully

### Acceptance tests
- [ ] Project opens in Android Studio with zero errors
- [ ] App installs, appears in launcher picker, can be set as default
- [ ] Black screen, no crash on launch, survives rotation

### Deferred to later phases
Everything functional (drawer, icons, widgets, settings UI) — Phase 0 is scaffold only.

---

## PHASE 1 — Core Launcher (MVP: the part that makes it a *real* launcher)

**Goal:** A usable launcher: real apps discovered, tappable, launchable, searchable.

### Scope
- [ ] **Application discovery (`AppDiscoveryManager`)**
  - Query `PackageManager` with `ACTION_MAIN` + `CATEGORY_LAUNCHER` intent (real installed apps only, never hardcoded)
  - Listen for `ACTION_PACKAGE_ADDED / REMOVED / REPLACED` broadcasts → refresh list dynamically
  - Handle app updates (label/icon changes) on refresh
  - Sort alphabetically by label
- [ ] **Home screen (single page for now)**
  - Clock + date widget (see Phase 2 for dot-matrix rendering; Phase 1 uses placeholder text clock)
  - App grid area (fixed grid, e.g. 4 columns — customizable in Phase 5)
  - **Fixed bottom dock:** 4–5 slots, customizable apps, optional labels, tap-to-launch, subtle press scale animation
  - Default dock apps resolved by intent (dialer, SMS, browser, camera) with graceful fallback if missing
- [ ] **App drawer**
  - Swipe-up / tap button to open, smooth slide+fade animation, black background
  - `RecyclerView` with fast scrolling, alphabetical order, minimalist labels
  - **Instant search:** filter as you type, no lag, clear button
  - Tap app → launch via its real `Intent` (`FLAG_ACTIVITY_NEW_TASK`); long-press → app info / uninstall shortcut
  - Customizable grid columns (stored in settings, applied in Phase 5 UI)
  - Hide-app support: hidden apps excluded from drawer (management UI in Phase 5)
- [ ] **App launching**
  - Every shortcut launches the correct installed app — no fake actions, no dead buttons
  - Crash-safe: if launch intent fails, show toast, don't crash
- [ ] **Default launcher support**
  - `RoleManager` (API 29+) + fallback `ACTION_HOME` intent
  - Re-prompt handling if user switches back to another launcher
- [ ] **Orientation / screen-size handling**
  - `configChanges` + layout re-measure; grid adapts to width; no lost state on rotation

### Acceptance tests
- [ ] Install a new app → appears in drawer without restart
- [ ] Uninstall an app → disappears from drawer and dock slot clears
- [ ] Tap any app → correct app opens
- [ ] Search "cam" → Camera appears instantly; clearing search restores full list
- [ ] Set as default → Home button opens Nothing Launcher
- [ ] Rotate device → no crash, layout intact
- [ ] Deny permissions → no crash (launcher needs no dangerous permissions to run)

---

## PHASE 2 — Nothing Icon System & Visual Identity

**Goal:** The signature look: dot-matrix typography + dotted icons, rendered sharply and cached.

### Scope
- [ ] **Dot-matrix clock**
  - Custom `View` drawing digits as dot grids on Canvas
  - 12-hour / 24-hour toggle (setting wired in Phase 5)
  - Date line underneath (configurable format)
  - Updates via `ACTION_TIME_TICK` broadcast (once per minute) — **no polling, no redraw storms**
  - Optional weather line (placeholder in Phase 2, real data in Phase 4)
- [ ] **Icon rendering engine (`IconEngine`)**
  - Consistent dot size, spacing, icon proportions across all sizes
  - High-resolution rendering, sharp edges, no blurry scaling (render at target size, cache bitmap)
  - White dots on black; monochrome only
  - **LRU bitmap cache** (memory-bounded) so scrolling never re-renders
  - Rendering happens off the main thread / pre-warmed for visible items
- [ ] **Hand-designed glyph collection** (vector dot patterns) for:
  - Phone, Messages, Browser, Camera, Gallery, Settings, Files, Calculator, Calendar, Clock, Music, Video, Maps, Email, Social apps, and a generic "Other" glyph
  - Matched to apps by package name first, then by intent category (dialer/SMS/browser/camera), then fallback
- [ ] **Automatic fallback for unsupported apps**
  - Simplified silhouette/monogram derived from the app's own icon alpha channel — *not* a naive full bitmap-to-dots conversion (which produces mush on complex icons)
  - Fallback must still be recognizable and consistent
- [ ] **Visual identity pass**
  - Pure black backgrounds, white/monochrome elements, generous spacing, geometric layouts, subtle grey dividers, no gradients, no colorful cards, no generic Material look
  - Dot-matrix font applied to clock, headers, and key labels

### Acceptance tests
- [ ] Clock renders as dot-matrix, toggles 12/24h correctly, updates once per minute
- [ ] Top 15 system apps show correct dotted glyphs
- [ ] An unknown third-party app shows a clean fallback, not a crash or blank
- [ ] Fast drawer scrolling stays smooth (cache hit rate high, no jank)
- [ ] Icons look identical in dock, home grid, and drawer (same engine everywhere)

---

## PHASE 3 — Home Screen Power: Pages, Edit Mode, Drag & Drop, Wallpaper

**Goal:** A customizable home screen, not just a fixed one.

### Scope
- [ ] **Multiple home pages**
  - `ViewPager2` swipe left/right between pages, page indicator dots
  - Add page, remove page, rearrange pages
  - Pages + shortcuts persisted to JSON store, restored on launch
- [ ] **Edit mode**
  - Long-press on home screen enters edit mode (visual cue: subtle jiggle/scale, grey dividers appear)
  - Drag and drop icons between cells and between pages (spring-like movement via `AnimationController`)
  - Remove shortcut (drag to remove zone or tap ×), add shortcut (pick from drawer)
  - Exit edit mode on back press / tap outside
- [ ] **Customizable icon grid**
  - Grid columns/rows adjustable (setting UI in Phase 5, applied here)
  - Icon size adjustable (setting UI in Phase 5, applied here)
- [ ] **Wallpaper settings**
  - Pick from bundled black/mono wallpapers
  - Pick system wallpaper (via `WallpaperManager` / image picker, no root, no protected APIs)
  - Support black and monochrome wallpapers; dark overlay option for legibility
- [ ] **Dock customization (full)**
  - Change any dock slot to any installed app
  - Toggle dock labels on/off

### Acceptance tests
- [ ] Create 3 pages, swipe between them, restart app → pages and order preserved
- [ ] Long-press → edit mode → drag icon to another cell → persists after restart
- [ ] Drag icon across page edge → moves to next page
- [ ] Remove a shortcut → slot empties, no crash
- [ ] Change wallpaper → applies immediately, survives restart
- [ ] Change grid columns → layout reflows without overlap

---

## PHASE 4 — Widgets System

**Goal:** Nothing-style monochrome widgets, plus honest handling of system widgets.

### Scope
- [ ] **Custom Nothing widgets** (in-launcher views, monochrome, geometric):
  - Clock widget (dot-matrix, large)
  - Calendar widget (next events / date grid, monochrome)
  - Weather widget (temperature + condition glyph; uses system/location only if user grants permission — graceful offline state)
  - Battery widget (percentage + dotted level bar; reads `BatteryManager` / sticky broadcast, no polling)
  - Music widget (track title, play/pause via `MediaSession` / media button intent where available)
  - Screen time widget (today's usage via `UsageStatsManager` — only if user grants Usage Access; graceful "not granted" state)
- [ ] **Widget placement**
  - Add/remove/resize custom widgets on home pages
  - Gentle entrance animation (fade + slight scale, respects reduced motion)
- [ ] **System AppWidgets (`AppWidgetHost`)** — *separate, harder subsystem, explicitly scoped:*
  - Host third-party widgets (e.g. a clock widget from another app) via `AppWidgetManager`/`AppWidgetHost`
  - Widget picker integration, resize handling, EMUI quirks documented
  - If a widget fails to bind, show placeholder, never crash
- [ ] All widgets: monochrome design, clean geometric layout, no colorful cards

### Acceptance tests
- [ ] Each custom widget displays real data (battery % matches system, clock matches time)
- [ ] Deny location/usage permission → weather/screen-time widgets show a clean empty state, no crash
- [ ] Add/remove widget on a page → persists
- [ ] Host one third-party widget → renders; remove it → no leak/crash

---

## PHASE 5 — Settings Screen, Gestures & System Integration

**Goal:** Full user control + system-level integration, with honest limitation notes.

### Scope
- [ ] **Settings screen (sectioned, NOT one long scroll)**
  - Sections: *Home Screen, App Drawer, Icons, Clock & Date, Theme & Wallpaper, Gestures, Hidden Apps, Advanced*
  - Each section its own screen, Nothing-styled (black, white text, grey dividers)
  - Settings included:
    - Icon size, icon grid size (columns/rows)
    - Dock configuration (which apps, labels on/off)
    - Clock appearance, 12/24-hour, date format
    - Dot-matrix font selection (from bundled open fonts)
    - Theme: dark (default, pure black) — light theme only if it can stay monochrome; otherwise documented as dark-only
    - Wallpaper selection (links to Phase 3)
    - App drawer layout (grid columns, sort order)
    - Hidden applications (list + toggle)
    - Animation speed (slider: off / subtle / standard)
    - Gesture configuration (toggles per gesture below)
    - Backup & restore (Phase 7)
  - All settings persisted via DataStore, applied live without restart
- [ ] **Gestures (`GestureManager`)**
  - Swipe up → open app drawer ✅ (fully supported)
  - Swipe down → notifications: **limited.** Android doesn't let a launcher pull the system shade. Implement via optional `AccessibilityService` (user must enable manually) OR show own notification summary. Document clearly.
  - Double-tap → lock screen: **only if compatible.** Requires Device Admin or Accessibility; optional, off by default, with in-app explanation. Never forced.
  - Double-tap → open selected app ✅ (fully supported, configurable target)
  - Pinch → enter home edit mode ✅ (fully supported, conflicts resolved with page swipe)
  - Every gesture toggleable; disabled gestures never trigger accidentally
- [ ] **Status & system integration**
  - Status bar: transparent/black, icons legible, no overlap with clock
  - Navigation bar: 3-button and gesture navigation both supported (insets handled)
  - Battery info (Phase 4 widget + optional status line)
  - Date/time integration (system clock, no custom time source)
  - System wallpaper access (Phase 3)
  - App launch integration (Phase 1)
  - `HOME` intent support (Phase 0)
  - No root, no protected system features modified

### Acceptance tests
- [ ] Every settings toggle changes something visible and persists after restart
- [ ] Swipe up opens drawer; swipe down behaves per documented limitation (no crash either way)
- [ ] Double-tap lock works *only* when user enabled the required permission; otherwise explains why not
- [ ] Pinch enters edit mode; normal pinch on a page doesn't misfire
- [ ] Gesture navigation + 3-button navigation both look correct

---

## PHASE 6 — Animations, Performance & EMUI Hardening

**Goal:** It *feels* like Nothing OS and stays smooth on mid-range Huawei hardware.

### Scope
- [ ] **Animations (`AnimationController`)**
  - App drawer open/close (slide + fade)
  - Icon press scale (subtle, spring-like)
  - Page transitions (ViewPager2, smooth)
  - Widget entrance (fade + scale)
  - Search field expansion
  - Drag spring movement (from Phase 3, polished here)
  - Animation speed setting respected; **reduced-motion accessibility setting respected** (animations shorten/disable)
  - No excessive GPU effects, no blur, no gradients animating
- [ ] **Performance**
  - Fast cold start (measure: time to first frame; lazy-load drawer, pre-warm only visible icons)
  - No background services, no wake locks, no periodic polling anywhere
  - Minimal RAM: bounded icon cache, `RecyclerView` recycling, no leaked contexts
  - No excessive redraws: clock updates once/minute, battery via sticky broadcast
  - Handle app install/remove/update dynamically (Phase 1, verified under load)
  - **Crash recovery:** top-level `UncaughtExceptionHandler` → safe restart to home state, settings/layout never corrupted (atomic writes)
- [ ] **EMUI 12 / Huawei P40 hardening**
  - Test behavior with EMUI's launcher prompt, AppGallery apps, EMUI gesture nav
  - Handle EMUI killing background processes (launcher is foreground, so mostly safe — verify)
  - Handle "no Google Play Services" devices: zero GMS calls anywhere
  - Document any EMUI-specific quirks in `LIMITATIONS.md`
- [ ] **Accessibility**
  - Content descriptions on icons/widgets, touch target sizes, reduced motion, TalkBack labels on drawer items

### Acceptance tests
- [ ] Cold start under ~1s to interactive home on a mid-range device profile
- [ ] 60fps drawer scrolling with 100+ apps installed (no dropped frames from icon rendering)
- [ ] Battery: no measurable drain from launcher over 1 hour idle (no services running)
- [ ] Force-crash the app → relaunch → layout/settings intact
- [ ] Enable reduced motion → animations minimize

---

## PHASE 7 — Icon Packs, Backup/Restore, Final QA & Release

**Goal:** Ship it: complete deliverables, honest docs, verified build.

### Scope
- [ ] **Custom icon pack support**
  - Detect installed icon packs (launcher intent + pack metadata)
  - Parse pack's `appfilter.xml` to map package → drawable
  - Apply pack icons through the same dot-matrix engine (pack glyph → dotted rendering) or direct drawable if pack is already dotted
  - Fallback to Phase 2 glyphs when pack has no entry
- [ ] **Backup & restore**
  - Export: settings + pages + shortcuts + dock + hidden apps → single JSON file (Storage Access Framework picker, no broad storage permission)
  - Import: restore onto a fresh install, validate schema, reject corrupt files gracefully
  - Round-trip test: export → wipe → import → identical layout
- [ ] **Final QA checklist (Section 14 of prompt)**
  - [ ] Compile complete application, zero errors/warnings that matter
  - [ ] App discovery tested (install/remove/update)
  - [ ] App launching tested (every shortcut type)
  - [ ] Drawer search tested (empty query, no match, special characters)
  - [ ] Icon rendering tested (glyph apps, fallback apps, icon pack apps)
  - [ ] Home navigation tested (pages, dock, edit mode, drag-drop)
  - [ ] Launcher selection tested (set default, switch away, switch back)
  - [ ] Settings persistence tested (kill + restart)
  - [ ] Android 10 / API 29 behavior verified
  - [ ] Huawei EMUI compatibility verified *as far as the test environment allows* — and explicitly stated where it wasn't tested
- [ ] **Deliverables (Section 13 of prompt)**
  1. Complete Android Studio project ✅
  2. Full Kotlin source code ✅
  3. `AndroidManifest.xml` ✅
  4. All resources + custom icon assets ✅
  5. Launcher theme & styles ✅
  6. Gradle configuration ✅
  7. Debug APK — OS 3-inspired app-source commit `82dd968` built and signature/badging-checked by GitHub Actions run `51920593488`; artifact `17901466078` and local build instructions are provided
  8. Installation instructions (`INSTALL.md`)
  9. Instructions for selecting as default home app (`INSTALL.md`)
  10. Limitations list (`LIMITATIONS.md`) — including: swipe-down notifications, double-tap lock, proprietary font, AppWidgetHost quirks, untested-on-real-P40 if applicable

### Acceptance tests
- [ ] Fresh clone → open in Android Studio → build debug APK → install → set as default → works
- [ ] Backup/restore round-trip passes
- [ ] Icon pack installed → icons change; uninstall pack → icons revert, no crash
- [ ] `LIMITATIONS.md` honestly lists everything not fully implemented

---

## Traceability Matrix — every prompt requirement → its phase

| Prompt section | Requirement | Phase |
|---|---|---|
| 1 | Android native, Huawei P40, EMUI 12 / Android 10 compat | 0, 6 |
| 1 | Min SDK 26, Kotlin, Android Studio project | 0 |
| 1 | No mandatory Play Services | 0, 6 |
| 1 | Selectable default launcher, HOME intent, native app discovery/launch | 0, 1 |
| 2 | Pure black, white/mono, dot-matrix type, dotted icons, spacing, geometric, grey dividers, no gradients, no Material color | 0, 2, 5 |
| 3 | Dot-matrix clock, 12/24h, date, optional weather, smooth updates | 2, 4, 5 |
| 3 | Fixed dock 4–5, dotted, customizable, tap animation, optional labels | 1, 3, 5 |
| 3 | Multiple pages, swipe, add/remove/rearrange, long-press edit, drag-drop, grid size, wallpaper, black/mono wallpaper | 3, 5 |
| 3 | Widgets: clock, calendar, weather, battery, music, screen time (monochrome) | 4 |
| 4 | Drawer: auto-discover real apps, launch, dotted icons, instant search, alphabetical, grid columns, smooth animation, black bg, labels, hide-app, fast scroll | 1, 2, 5 |
| 5 | Icon engine: dot-matrix, consistent size/spacing, hi-res, sharp, no blur, consistent proportions, white-on-black, icon packs, fallback | 2, 7 |
| 5 | Glyph collection: Phone, Messages, Browser, Camera, Gallery, Settings, Files, Calculator, Calendar, Clock, Music, Video, Maps, Email, Social, Other | 2 |
| 5 | No fake launch actions | 1 |
| 6 | Status bar, nav bar, gesture nav, battery, date/time, wallpaper access, app launch, HOME intent, no root/protected features | 0, 1, 3, 4, 5 |
| 7 | Animations: drawer, icon scale, page, widget entrance, search expansion, fade/scale, spring drag; smooth, lightweight, battery-efficient, mid-range, reduced-motion | 1, 3, 4, 6 |
| 8 | Settings: icon size, grid size, dock, clock, date format, font selection, theme, wallpaper, drawer layout, hidden apps, animation speed, gestures, backup/restore; sectioned design | 5, 7 |
| 9 | Gestures: swipe up drawer, swipe down notifications (limited), double-tap lock (if compatible), double-tap app, pinch edit; EMUI/Android limitations explained | 5 |
| 10 | Performance: fast start, no bg services, minimal RAM, no battery drain, smooth scroll, no excessive redraws, icon cache, dynamic install/remove, app updates, crash recovery | 1, 2, 6 |
| 11 | Architecture: main activity, home manager, drawer, discovery, icon engine, widgets, gestures, settings, theme, animation controller; native components; minimal deps | 0 (skeleton), 1–5 (filled) |
| 12 | Functional: open apps, search, dynamic updates, default launcher, preserve settings, orientation/screen size, EMUI behavior, no crash on denied permissions | 1, 5, 6 |
| 13 | Deliverables 1–10 (project, Kotlin, manifest, resources/icons, theme, Gradle, debug APK, install instructions, default-launcher instructions, limitations list) | 0, 7 |
| 14 | Build & testing: compile, fix errors, test discovery/launch/search/icons/navigation/launcher selection/persistence/Android 10/EMUI; no false testing claims | 6, 7 |

**Nothing from the prompt is unassigned.** Items marked "limited" (swipe-down notifications, double-tap lock, light theme, proprietary font) are platform/licensing constraints, not omissions — each gets a documented explanation in `LIMITATIONS.md`.

---

## Phase Order & Dependencies

```
Phase 0 (scaffold)
   └─> Phase 1 (core launcher) ──> Phase 2 (icons + clock)
            │                            │
            └─> Phase 3 (pages/edit) ──> Phase 4 (widgets)
                        │                    │
                        └──────> Phase 5 (settings + gestures)
                                        │
                                        └─> Phase 6 (animations/perf/EMUI)
                                                │
                                                └─> Phase 7 (icon packs, backup, QA, release)
```

- Phase 1 is the point of no return: once real apps launch from a real drawer, everything else is enhancement.
- Phases 2–4 can be reordered relative to each other if desired, but 5 depends on 1–4 (settings need things to set), and 6–7 must be last (polish + release).

## Estimated Effort

| Phase | Effort (senior Android dev) |
|---|---|
| 0 — Scaffold | 0.5 day |
| 1 — Core launcher | 1.5–2 days |
| 2 — Icon engine + clock | 1.5–2 days |
| 3 — Pages / edit / drag-drop / wallpaper | 2–3 days |
| 4 — Widgets (+ AppWidgetHost) | 2–3 days |
| 5 — Settings + gestures + system integration | 1.5–2 days |
| 6 — Animations / performance / EMUI | 1–2 days |
| 7 — Icon packs / backup / QA / release | 1–2 days |
| **Total** | **~11–17 working days** |

---

*Next step after approval: begin Phase 0 on branch `arena/9a67d240-nothing-launcher`.*
