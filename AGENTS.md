# AGENTS.md — NuvioMobile (`netflix-tv` branch)

Handoff guide for continuing the Netflix-style Android TV customization built on top of [NuvioMedia/NuvioMobile](https://github.com/NuvioMedia/NuvioMobile) (`cmp-rewrite` base).

> **Keep upstream rebases clean:** All custom features live in standalone files wherever possible, with minimal hooks into upstream files. Check `git diff cmp-rewrite..HEAD --stat` before adding changes to upstream files.

---

## 1. Target Device, Constraints & Environment

- **Target device:** Rooted **JioSTB `JMSB200A`** (Android 11, `armeabi-v7a,armeabi`, **1990 MB RAM**, 1920×1080 @ 320 dpi → `960dp × 540dp`).
  - Typical live ADB address: `192.168.1.112:5555` (`adb connect 192.168.1.112`).
  - Remote input devices: `JIO BLE Remote` (`/dev/input/event8`, `event9` — standard `KEY_UP`, `KEY_DOWN`, `KEY_LEFT`, `KEY_RIGHT`, `KEY_BACK`), `ir_keypad` (`event4`), `Abhay's iPhone` HID (`event10–12`).
  - App package (debug build): `com.nuviodebug.com` (launcher alias `com.nuvio.app.launcher.AppIconDefault`).
  - Observed PSS memory: ~154 MB splash, ~214–226 MB Profile Gate, ~245 MB Home with live catalogs.
- **Hard 2 GB RAM constraints:**
  - Do **not** add heavy blur shaders, auto-playing hero video previews, or in-app Node.js scrapers.
  - Keep recommendation/catalog servers off-device on the always-on Alpine NAS.
- **Always-on NAS (addon host):** Samsung A23 running Alpine Linux v3.20 (`aarch64`) bare metal with Docker at **`192.168.1.5`** (main i3 Jellyfin server stays off unless needed).
  - Container `streaming-catalogs` (`node:18-alpine`, `--restart unless-stopped`, port **`7000`**): self-hosted `rleroi/Stremio-Streaming-Catalogs-Addon` (`http://192.168.1.5:7000/manifest.json`).
  - Container `local-rec-addon` (`node:22-alpine`, `--restart unless-stopped`, port **`7001`**): custom per-profile Netflix CSV recommendation addon (`http://192.168.1.5:7001/manifest.json`, health at `/health`).
- **Build prerequisites:**
  - JDK 23 (used locally: 23.0.2) + Android SDK configured via **gitignored** `local.properties` (`sdk.dir=<path-to-android-sdk>` — required by `:composeApp:generateRuntimeConfigs` even if `ANDROID_HOME` is set).
  - Debug fat APK path: `androidApp/build/outputs/apk/full/debug/androidApp-full-debug.apk` (includes `armeabi-v7a` and `arm64-v8a`).
  - Local AVD (optional): `jiostb_2gb` (`android-34;android-tv;arm64-v8a`, 1920×1080, density 320, 2048 MB RAM; set `hw.keyboard=yes`, `hw.keyboard.lid=no` in `~/.android/avd/jiostb_2gb.avd/config.ini` so D-pad works).
- **Git branches & remotes:**
  - `upstream` → `https://github.com/NuvioMedia/NuvioMobile`
  - `cmp-rewrite` → untouched upstream base (`6b1e92eea`)
  - `netflix-tv` → active development branch (rebase onto upstream with `git fetch upstream && git rebase upstream/cmp-rewrite`).

---

## 2. Build, Test, Install & Verify Commands

```bash
# Build full debug APK (armeabi-v7a + arm64-v8a)
./gradlew :androidApp:assembleFullDebug

# Run custom unit tests (4 test files in composeApp/src/androidHostTest/)
./gradlew :composeApp:testAndroidHostTest

# Install & launch on JioSTB
adb connect 192.168.1.112
adb -s 192.168.1.112:5555 install -r androidApp/build/outputs/apk/full/debug/androidApp-full-debug.apk
adb -s 192.168.1.112:5555 shell am force-stop com.nuviodebug.com
adb -s 192.168.1.112:5555 shell monkey -p com.nuviodebug.com -c android.intent.category.LAUNCHER 1

# Dump focused node bounds (useful for pure D-pad tests)
adb -s 192.168.1.112:5555 shell "uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && cat /sdcard/ui.xml"

# Capture screenshot passively
adb -s 192.168.1.112:5555 exec-out screencap -p > screen.png

# Inspect physical remote events without injecting keys
adb -s 192.168.1.112:5555 shell getevent -l
```

---

## 3. Architecture & Complete Change Log (`cmp-rewrite..HEAD`)

Total committed footprint before latest uncommitted polish: **26 files, +1,812 / -54 lines** across 21 commits on `netflix-tv`.

### A. New Standalone Files (safe during upstream rebases)

| File | Purpose |
| --- | --- |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/TvFocusModifiers.kt` | Lightweight `Modifier.tvFocusRing(shape, borderWidth, borderColor, focusedScale)` — pure border + `graphicsLayer` scale, no blur shaders. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/NetflixCategoryTabs.kt` | `NetflixCategoryTab` enum (7 tabs: `Home`, `TV Shows`, `Movies`, `Anime`, `New & Popular`, `My List`, `Languages`), keyword/target catalog matching, single unified translucent `NetflixCategoryTabBar` (`NUVIO \| 7 tabs \| Search Library Profile`), Focus = Activate on the 7 tabs, `red #E50914` border when active+focused, D-pad edge navigation (`Languages ↔ Search`), and `TvHomeBackGuard` object. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/addons/DefaultRecommendationAddons.kt` | `DefaultRecommendationAddons` seeding 4 starter manifests once when a profile has zero addons: Cinemeta, Kitsu Anime, self-hosted Streaming Catalogs (`http://192.168.1.5:7000/manifest.json`), and local-rec-addon (`http://192.168.1.5:7001/manifest.json`). |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/profiles/NetflixCsvImporter.kt` | Pure Kotlin parser for Netflix viewing-history CSV exports (`Title,Date`) → grouped series/movie seed model (`NetflixWatchHistorySeed`). |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/profiles/LocalWatchHistoryStorage.kt` | `expect object LocalWatchHistoryStorage` for local-only per-profile watch history persistence. |
| `composeApp/src/androidMain/kotlin/com/nuvio/app/features/profiles/LocalWatchHistoryStorage.android.kt` | Android `SharedPreferences` implementation (initialized in `MainActivity.onCreate`). |
| `composeApp/src/iosMain/kotlin/com/nuvio/app/features/profiles/LocalWatchHistoryStorage.ios.kt` | iOS `NSUserDefaults` implementation. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/profiles/LocalWatchHistoryStore.kt` | `StateFlow`-backed store (`ensureLoaded`, `importCsvForProfile`, `getSeed`, `clearProfile`, `clearAll`, `exportJson`). |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/profiles/NetflixCsvImportCard.kt` | In-app card rendered in `ProfileEditScreen` for importing Netflix CSV watch history per local profile. |
| `composeApp/src/androidHostTest/kotlin/com/nuvio/app/features/addons/DefaultRecommendationAddonsTest.kt` | Unit tests for default addon manifest entries & category filtering. |
| `composeApp/src/androidHostTest/kotlin/com/nuvio/app/features/home/NetflixCategoryTabsTest.kt` | Unit tests for Netflix category tab matching rules. |
| `composeApp/src/androidHostTest/kotlin/com/nuvio/app/features/profiles/LocalWatchHistoryStoreTest.kt` | Unit tests for local watch history store persistence/reset. |
| `composeApp/src/androidHostTest/kotlin/com/nuvio/app/features/profiles/NetflixCsvImporterTest.kt` | Unit tests for Netflix CSV parsing & series/movie grouping. |

### B. Minimal Hooks into Upstream Files

| File | Change Summary |
| --- | --- |
| `composeApp/src/androidMain/kotlin/com/nuvio/app/MainActivity.kt` | +2 lines: import & call `LocalWatchHistoryStorage.initialize(applicationContext)`. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/AppGate.kt` | Always show the Profile Gate (`"Who's watching?"`) as the first screen on cold launch (even with 1 profile); disabled auto-skip `LaunchedEffect` (`if (false && ...)`). |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/AppShellComponents.kt` | +4 lines: added `onSelectTab: ((AppScreenTab) -> Unit)?` to `AppTabActions` and wired `onSearchClick`, `onLibraryClick`, `onProfileClick` into `HomeScreen`. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/MainAppContent.kt` | Wired `onSelectTab = ::handleRootTabClick`; routed root `onBack` on `Home` through `TvHomeBackGuard.tryConsumeBack()` before toggling `showExitConfirmation`; called `TvHomeBackGuard.restoreFocus()` when dismissing `Exit app`. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/MainTabsDestination.kt` | Hid Nuvio's duplicate `FloatingNavigationBar` on `Home` (`selectedTab != AppScreenTab.Home`) so only the unified Netflix top bar is visible. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/NavigationBar.kt` | +3 lines: D-pad `tvFocusRing` support on navigation bar items. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/ShelfComponents.kt` | Forwarded `cardFocusRequester` to the **inner clickable `Box`** (not outer `Column`). **Uncommitted update (see Section 5):** moved red `#E50914` focus ring + `1.05x` scale onto that inner artwork `Box` so titles are never clipped. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/profiles/ProfileSelectionScreen.kt` | Show & focus `AddProfileCard` when `isEditMode \|\| profiles.isEmpty()`; added `firstProfileFocus` `FocusRequester` and `tvFocusRing` (3.dp border, 1.07x scale) to profile/add cards. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/profiles/ProfileEditScreen.kt` | +6 lines: render `NetflixCsvImportCard(profileIndex)` when editing an existing local profile (`profileIndex > 0`). |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/components/HomeCatalogSection.kt` | Forwarded `firstItemFocusRequester` in **both** `if (sectionPadding != null)` and `else` branches of `HomeCatalogRowSection`. **Uncommitted update (see Section 5):** set `useLandscapeBackdropMode = true` for Netflix-style 16:9 rows. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/components/HomePosterCard.kt` | Wired `cardFocusRequester` and focus highlight. **Uncommitted update (see Section 5):** removed outer `Column` white `tvFocusRing` (ring now lives inside `NuvioPosterCard`) and set `showTitleBelow = !isLandscapeMode && !posterCardStyle.hideLabelsEnabled`. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/components/HomeHeroSection.kt` | Replaced carousel dots with `Play` (red `#E50914` focus ring, white fill) and `More Info` (white `3.dp` focus ring, dark gray fill); Left/Right moves between buttons and switches hero slides only at the left (`Play`) / right (`More Info`) edges; `UP` jumps to top bar; `focusProperties { canFocus = false }` on logo/title so `DOWN` lands directly on `Play` without gray box highlight; pauses 8s auto-scroll while `Play` or `More Info` is focused. |
| `composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/HomeScreen.kt` | Per-tab `LazyListState` (`tabListStates`); per-tab `tabFocusRequesters` & `rowFocusRequesters`; `preloadedHeroByTab` caches 5 artwork-bearing items per tab and `combinedHomeHeroItems` pools `Movies + TV Shows + Anime` for `Home`; full-bleed hero as row 1 on `Home`, centered row 3 (`tab_hero_*`, `listState = null` to disable parallax shift) on non-`Home` tabs; `focusTopBar()` returns synchronously to **its own active tab** (no `Home` reset, no scroll reset); `focusContentBelowTopBar()` uses `FocusRequester.requestFocus(FocusDirection.Enter)` (real `Boolean` return in Compose 1.13.0) and prefers rows with `info.offset >= 0`; root `Box` tracks `hasAnyHomeFocus` + paired `KeyDown`/`KeyUp` `.onPreviewKeyEvent` for `Key.Back` / `Key.Escape`; registers `TvHomeBackGuard` callbacks via `DisposableEffect`. |

### C. Commit History (`cmp-rewrite..HEAD`)

1. `49507066c` — Add Netflix-style TV top bar, D-pad focus rings, and local CSV watch history
2. `02ef33b6a` — Keep Profile Gate visible on single-profile cold launch
3. `f6218b011` — Auto-seed Cinemeta, Kitsu Anime, and local A23 NAS recommendation addon
4. `60add7865` — Float translucent Netflix top bar over full-bleed hero billboard
5. `c964f958f` — Add New & Popular tab and wire self-hosted Streaming Catalogs NAS addon
6. `d37a1e4aa` — Tighten top bar pill spacing so all 7 tabs fit without clipping
7. `b5efef601` — Show and focus Add Profile card when Profile Gate has zero profiles
8. `9a24d04a1` — Fix D-pad focus on top tabs and hide hero when leaving Home tab
9. `2b4a65974` — Replace hero dots with Play and More Info buttons and D-pad pager control
10. `7e75aac22` — Add poster focus rings, fix top bar DPAD_UP/DOWN, and add per-tab hero row
11. `bed478289` — Fix DPAD_DOWN from Search/Library/Profile and DPAD_LEFT from Search to Languages
12. `fb8d8143d` — Add Play/More Info edge pager, hero UP to top bar, and Back to top bar
13. `0d83fbecd` — Fix DOWN from top bar on all tabs and after returning to Home
14. `980e306b4` — Pin hero at top on Play focus, fix More Info ring, preserve scroll on BACK
15. `851380913` — Auto-activate tabs on focus, lock hero for both buttons, keep scroll on DOWN
16. `800c2d186` — Audit & fix focus architecture: clickable Box requester, per-tab requesters, remove delays
17. `bd1755ce2` — Use per-tab LazyListState and focus first visible row on DOWN
18. `86bb4c06e` — Forward firstItemFocusRequester in HomeCatalogRowSection non-null padding branch
19. `44447a46c` — Reset active tab to Home and retry focus on BACK without resetting scroll *(superseded by `b6a53d508`)*
20. `b6a53d508` — Return BACK to active tab with red ring, center tab heroes, preload 5 hero items per tab
21. `4af9f42dd` — Fix single-BACK focus recovery, DOWN boolean focus check, hero logo focus, and auto-scroll pause

---

## 4. Key Gotchas Learned (Save Yourself Hours!)

1. **`FocusRequester.requestFocus()` (0-arg) returns `Unit`, NOT `Boolean`.**
   - In Compose Multiplatform `1.13.0` (`androidx.compose.ui:ui-android:1.13.0`), `runCatching { req.requestFocus() }.isSuccess` evaluates to `true` even when focus silently fails to move on an off-screen/clipped row. Always use `req.requestFocus(FocusDirection.Enter)` (returns real `Boolean`).
2. **Focus requester placement inside `NuvioPosterCard`:**
   - `.posterCardClickable(...)` (which owns `.combinedClickable`) sits on the **inner `Box`**, not the outer `Column`. Always attach `cardFocusRequester` and `onFocusChanged` on that inner `Box`.
3. **`HomeCatalogRowSection` has two branches:**
   - `HomeScreen` always passes non-null `sectionPadding`. Both `if (sectionPadding != null)` and `else` must forward `firstItemFocusRequester`.
4. **Separate `LazyListState` per Netflix tab:**
   - Sharing one `LazyListState` breaks `firstVisibleItemIndex` when rows differ between tabs. Keep `tabListStates` keyed per `NetflixCategoryTab`.
5. **Non-`Home` tab hero parallax:**
   - Passing `listState = activeListState` to `tab_hero_*` shifts the hero backdrop off-screen whenever `firstVisibleItemIndex > 0`. Pass `listState = null` for embedded tab heroes.
6. **`RootTabHost` uses its own `LifecycleOwner`:**
   - `MainTabsDestination`'s `PlatformBackHandler` can beat `HomeScreen`'s when focus drops to blank (`[]`). `TvHomeBackGuard` prevents accidental `Exit app` popups and guarantees single-`BACK` always focuses the current tab's own pill.
7. **Hero logo focus & auto-scroll:**
   - `HeroContentBlock`'s logo/title used to be focusable, stealing `DOWN` focus from `Play` and triggering `FOCUSED=[]` when the 8s auto-scroll replaced the keyed node. Both are now fixed (`focusProperties { canFocus = false }` + auto-scroll pause while `Play`/`More Info` is focused).
8. **White-on-white active tab pill:**
   - Selected tabs have a white fill; focusing them with a white border looked identical to unfocused. `isSelected && isFocused` now uses a `2.5.dp` Netflix red (`#E50914`) border.
9. **Personal watch history CSVs:**
   - Do **not** commit real Netflix viewing-history CSVs (`netflix view data/*.csv`) or generated personal seed JSONs to public repos.

---

## 5. Current Status & Immediate Next Steps

### Verified live on JioSTB (`192.168.1.112:5555`) at `4af9f42dd`
All 26 D-pad + single-`BACK` checks passed with zero blank `[]` focus states and zero accidental `Exit app` popups:
- **`Home`:** `DOWN` → `Play` (red ring), `RIGHT` → `More Info` (white ring), single `BACK` → `Home` (red ring); scroll down to `Steps` → single `BACK` → `Home` (red ring, scroll preserved) → `DOWN` resumes right on `Steps`.
- **`TV Shows`:** `DOWN` × 3 → `Play` (centered hero, red ring, no gray logo highlight), held 9s with auto-scroll paused on `Play`, single `BACK` → `TV Shows` (red ring, scroll preserved), `DOWN` resumes right on `Play`.
- **`Movies`:** `DOWN` → Poster #1, single `BACK` → `Movies`.
- **`Anime`:** `DOWN` → Poster #1, single `BACK` → `Anime`.

### Just-built / Pending Live Visual Verification (Landscape Cards + Red Card Ring)
The latest change (3 files: `ShelfComponents.kt`, `HomeCatalogSection.kt`, `HomePosterCard.kt`) **compiled cleanly** (`./gradlew :androidApp:assembleFullDebug` → `BUILD SUCCESSFUL in 1m 11s`) but has **not yet been installed or visually verified on the JioSTB**:
- Switched Home catalog rows to 16:9 landscape (`useLandscapeBackdropMode = true`, `PosterLandscapeAspectRatio = 1.77f`, `landscapePoster -> banner -> poster` fallback) with bottom-left logo/title overlay scrim and no duplicate title/year row underneath (`showTitleBelow = !isLandscapeMode && !posterCardStyle.hideLabelsEnabled`).
- Moved the active focus highlight off the outer `Column` (which previously wrapped & clipped title/year text in white) onto an inner artwork overlay `Box` (`3.dp` red `#E50914` border + `1.05x` scale, `4.dp` vertical breathing room).

### Suggested Next Tasks for Continuing
1. **Install & visually verify** the landscape card + red ring build on the JioSTB:
   - Check how rows look when items lack a `banner`/`landscapePoster` (e.g., local CSV items falling back to portrait cropped to 16:9).
   - Check whether the `1.05x` scale + `3.dp` red border gets clipped horizontally/vertically inside `LazyRow` (`itemSpacing = 10.dp` in `NuvioShelfSection`).
   - Consider applying the red `#E50914` focus ring consistently to `DetailPosterRailSection` / `LibraryScreen` if desired, or keeping `HomePosterCard` landscape-only vs user-toggleable.
2. **Test the remaining tabs end-to-end on JioSTB:** `New & Popular`, `My List`, `Languages`, plus `Search`, `Library`, and `Profile` icons (`DPAD_LEFT` from `Search` → `Languages`, `DPAD_DOWN` from each).
3. **Hero slide switching test:** verify `DPAD_LEFT` on `Play` and `DPAD_RIGHT` on `More Info` cycle through all 5 preloaded items per tab smoothly.
4. **Companion NAS tooling (included in this repo under `tools-netflix-tv/`):**
   - `tools-netflix-tv/parse_netflix_csv.py` — zero-dependency parser generating per-profile JSON seeds from Netflix CSV exports (keep personal `.csv` and generated `profile_seeds/*.json` **out of git**!).
     ```bash
     python3 tools-netflix-tv/parse_netflix_csv.py path/to/NetflixViewingHistory.csv --out profile_seeds
     ```
   - `tools-netflix-tv/local-rec-addon/` — zero-dependency Node.js Stremio addon serving per-profile watch-history catalogs on port `7001`:
     ```bash
     docker run -d --name local-rec-addon --restart unless-stopped \
       -p 7001:7001 \
       -v /opt/local-rec-addon:/app:ro \
       -e SEEDS_DIR=/app/profile_seeds -e PORT=7001 \
       node:22-alpine node /app/server.js
     # Health: http://192.168.1.5:7001/health
     # Manifest: http://192.168.1.5:7001/manifest.json
     ```
   - External self-hosted addon **`streaming-catalogs`** (port `7000`): clone and Dockerize [rleroi/Stremio-Streaming-Catalogs-Addon](https://github.com/rleroi/Stremio-Streaming-Catalogs-Addon) on the NAS (`node:18-alpine`, `--restart unless-stopped`, `-p 7000:7000`, manifest at `http://192.168.1.5:7000/manifest.json`).
   - Note: `DefaultRecommendationAddons.DEFAULT_NAS_ADDON_HOST` defaults to `http://192.168.1.5`; adjust if running on a different LAN.
5. **Re-run unit tests** whenever touching `NetflixCategoryTabs.kt`, `DefaultRecommendationAddons.kt`, or CSV import code:
   `./gradlew :composeApp:testAndroidHostTest`.

---

## 6. Upstream Rebase & Maintenance

```bash
# Keep netflix-tv up to date with upstream NuvioMobile
git fetch upstream
git checkout cmp-rewrite && git pull --ff-only upstream cmp-rewrite
git checkout netflix-tv && git rebase cmp-rewrite
```

When resolving rebase conflicts, prefer keeping all Netflix TV UI logic inside the standalone files listed in Section 3A and re-applying only the small hooks listed in Section 3B.
