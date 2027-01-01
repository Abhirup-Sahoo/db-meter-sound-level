# Changelog – dB Meter: Sound Level

All notable changes to the **dB Meter – Sound Level** project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.5.2] - 2027-01-01 - FULL WORLDWIDE 7-CONTINENT NOISE HEATMAP & STABILITY FIXES (Build 54)

### Added
- **Full Worldwide 7-Continent Overview:** World Noise Map now opens directly on a global portrait overview (`North America`, `South America`, `Europe`, `Asia`, `Africa`, `Oceania`, and `Antarctica`), sampling 3,083 genuine Noise-Planet GeoJSON features (~245 KB compressed via HTTP Range).
- **Live 226-Country Directory & Search:** Added searchable Country Picker fetching and caching the full Noise-Planet dump index (`data.noise-planet.org/dump/`) with path-traversal filtering, offline fallback to 39 curated archives, a **World (7 continents)** chip, and global quick-jump region chips.

### Fixed
- **MapLibre Heatmap Color Expression:** Replaced integer color arguments with `Expression.rgba(...)` in `heatmapColor`, eliminating `E Mbgl` JNI errors on Android 17.
- **World Overview Report Accuracy:** Fixed RFC 1123 archive date comparison (preventing `2023` from sorting newer than `2025`), prevented antimeridian bounds clipping at world zoom, tuned low-zoom heatmap intensity/radius across `z0..z17`, shortened header/report labels to avoid truncation, and hid right-edge floating controls while Country Picker or Search is open.
- **Meter Timing Accuracy:** Preserved sub-second session duration across Pause/Resume (`accumulatedDurationMs`) and reset graph/history sampling timers cleanly in `resetStatistics()`.

## [1.5.1] - 2026-12-31 - GLOBAL NOISE HEATMAP, NEWS REFRESH AUDIT & MATERIAL 3 EXPRESSIVE WEB (Build 53)

### Added
- **Data-Driven Global Noise Heatmap:** Added a MapLibre `HeatmapLayer` strictly weighted by measured GeoJSON `LAeq` values (`Blue → Cyan/Green → Yellow → Orange → Red → Purple`), leaving unmeasured regions completely clear with zero synthetic interpolation.
- **Global Continent & Country Picker:** Expanded World Noise Map navigation from 6 hardcoded countries to **38 live-verified Noise-Planet archives** across Asia, Europe, North America, South America, Africa, and Oceania (227 archives confirmed on server), with continent overview jumps and automatic starter-region loading.
- **Visualization Mode Switcher & Controls:** Added `Heatmap` / `Hexagons` / `Points` toggles, a dynamic 6-band `dB(A)` legend (with honest `Lden`/`Lnight` omission notice), a **Recenter** button when Location is ON, and a **Refresh** action inside the noise report panel.
- **Material 3 Expressive Web Edition:** Published the interactive web companion at `https://abhirup-sahoo.github.io/db-meter-sound-level/` featuring real Android phone mockups, a 6-screen rotating-blob carousel, scroll-linked harmonic shapes, live Web Audio SPL & FFT tools, and open Noise-Planet mapping.

### Fixed
- **Global Sound News Live Refresh:** Removed `nature_acoustics` after live testing confirmed it returns an anti-bot HTML challenge page instead of RSS XML, leaving 9 verified active HTTPS RSS sources.
- **Honest Cache Age Indicators:** Updated the News cached/offline status banner to display relative cache age (e.g., `Offline • cached 2h ago`) so older cached articles are never mistaken for freshly published news.

## [1.5.0] - 2026-12-30 - WORLD NOISE MAP (NOISE-PLANET ODbL), LIVE GLASS UI & STABLE RELEASE (Build 52)

### Added
- **Read-Only World Noise Map (Noise-Planet / NoiseCapture):** Integrated official ODbL-licensed country datasets (`https://data.noise-planet.org/dump/`) with MapLibre Native Android and OpenFreeMap Liberty vector tiles (zero API keys, zero app-user noise or coordinate uploads).
- **Incremental HTTP Range Loading & Caching:** Reads only the ZIP Central Directory (`~90 KB` for India's `313` districts) after checking `ETag` / `Last-Modified`, and fetches/caches individual regional GeoJSON files on demand (`*.areas.geojson` & `*.tracks.geojson`) with offline fallback.
- **Historical Noise Reports & Filters:** Added **Areas / Tracks** toggles, historical year filters (`All dates`, `2024+`, `2023+`, `2021+`), Indian city chips & alias matching (`Bengaluru`, `Calcutta`, `New Delhi`, etc.), energy-averaged `LAeq` / `LA50` report panel with original measurement dates, dataset update date, sample-size confidence status, and ODbL 1.0 / DbCL 1.0 attribution.
- **Explicit Location ON/OFF Toggle:** Defaults to **OFF**, requests `ACCESS_COARSE_LOCATION` only when toggled ON, cancels immediately when OFF, and never collects location in the background.

### Improved
- Unified live `compose-glass:2.4.0` optical rendering across all screens with refined rim depth, softer active dock/tab pills, and crisp status-bar contrast over light vector map tiles.
- Cleared stale report state immediately when switching regions on the World Noise Map and ensured complete non-truncated ODbL/OpenFreeMap/OSM attribution.
- Frame-synced Live Meter display interpolation, monotonic DSP timing, honest Standby readout, and Global Sound News category/thumbnail stability.

### Security
- Added ZIP Range path-traversal and zip-bomb safety guards (`ZipRangeReader`), strict HTTPS-only fetches, and maintained `ACCESS_COARSE_LOCATION`-only location permissions.

## [1.4.50] - 2026-12-29 - GLASS UI, METER TRANSITION, NEWS & MAP ATTRIBUTION POLISH (Build 51 Beta)

### Improved
- **Live Optical Glass Across Screens:** Switched `GlassCard`, `SmokedOpticSurface`, `SmokedGlassSurface`, `LiquidGlassTabIndicator`, and `NewsArticleListCard` to live `compose-glass:2.4.0` backdrop sampling, upgraded `GlassTopBar` to `AppGlassPreset.LIQUID`, enriched ambient luminous depth orbs, and softened card hairlines and active dock/tab pill opacity to eliminate flat boxy outlines.
- **Meter Startup & Display Smoothing:** Replaced the restarting `LaunchedEffect(rawDb)` loop in `MeterScreen` with a single frame-synced `withFrameNanos` EMA display interpolation loop, added smooth `Crossfade` readout and arc sweep transitions in `AppGlassGauge`, and updated `NoiseLevelCard` to display an honest `Ready to Measure / STANDBY` state before the first valid reading arrives (raw `AudioRecord`, history, analytics, and calibration math remain untouched).
- **Monotonic DSP Time Weighting:** Passed `SystemClock.elapsedRealtime()` into `applyTimeWeighting` so wall-clock jumps cannot distort smoothing deltas.

### Fixed
- **World Map Attribution Visibility:** Dynamically measured the bottom overlay stack height in `WorldMapScreen` and updated MapLibre attribution and logo margins so `MapLibre` and `(i)` attribution stay cleanly visible whether the legend is collapsed or expanded.
- **Global Sound News Accuracy & Image Stability:** Reset `produceState` value on `lookupKey` change in `NewsThumbnailImage` to prevent stale recycled-row thumbnails, tightened `GOVERNMENT_CATEGORY` so research articles mentioning `"report"` are no longer mis-classified as `GOVERNMENT REPORTS`, skipped generic `cdc-logo` / `default-logo` / `placeholder` URLs, and added concise cache/refresh diagnostics.

## [1.4.50] - 2026-12-28 - WORLD NOISE MAP BETA, FROSTED GLASS UI, dB SMOOTHING & SECURITY FIXES (Build 50 Beta)

### Added
- **World Noise Map (Beta):** Full-screen MapLibre Native Android (`13.8.1`) map using OpenFreeMap Liberty vector tiles (`https://tiles.openfreemap.org/styles/liberty`, zero API keys) with clustered circular noise markers, `Live` / `1h` / `24h` / `7d` filters, bundled offline city search (`628` cities), intensity legend, approximate location button (`ACCESS_COARSE_LOCATION` only), opt-in `"Contribute anonymously"` consent flow, and genuine `"No community readings yet."` empty state.
- **Supabase Backend Schema (Ready for Connection):** Added `supabase/migrations/20261226000001_world_noise_map.sql` with RLS, `>= 3` distinct contributor suppression, server-side logarithmic energy averaging, symmetric coarse grid quantization (`* 20.0`), rate limiting, and optional Edge Function template.
- **Presentation-Only dB Smoothing:** Added `DbDisplaySmoother` time-based EMA filter (instant first valid sample, fast attack/calm release, reduced-motion bypass) leaving raw measurement, history, and calibration records untouched.
- **Release Pipeline Tooling:** Added `.github/workflows/release-uptodown.yml` (`workflow_dispatch`, fail-closed signing, approval gate) and `scripts/prepare-uptodown-release.ps1` for manual Uptodown submission packaging.

### Improved
- Refined dark obsidian frosted-glass surfaces, ambient luminous depth orbs, and crisp specular hairline rims using `compose-glass:2.4.0`.
- Added automatic stale-news refresh (`refreshIfStale()`, 30-min TTL + `ON_RESUME`), embedded HTML `<img>` & Atom enclosure image extraction, bounded HTTPS-only `og:image`/`twitter:image` fallback, and `image/` `Content-Type` validation.

### Security & Fixes
- Neutralized CSV formula injection in `CsvExportManager`, added XML `FEATURE_SECURE_PROCESSING` / `load-external-dtd = false`, enforced bounded HTTPS-only redirects + private-host SSRF guards on news image loaders, and stripped MapLibre's transitive `ACCESS_FINE_LOCATION` permission via `tools:node="remove"`.
- Replaced `java.util.Base64.getUrlDecoder()` (API 26+) with an API 24+/JVM Base64URL decoder for Supabase anon key validation (`0` lint errors).
- Fixed IEEE-754 grid half-tie rounding in `CoarseLocationGrid` / SQL migration and relaxed `WorldMapViewModel` network check to avoid false offline states when `NET_CAPABILITY_VALIDATED` lags.

## [1.4.11] - 2026-12-22 - RELEASE METADATA, INSET & NEWS POLISH (Build 24)

### Fixed
- Separated installed build channel metadata (`Stable Release` / `Beta Prerelease` from `BuildConfig.RELEASE_CHANNEL`) from the user's selectable update-check channel across **About**, **What's New**, update dialogs, and update notifications.
- Derived GitHub release channel metadata strictly from GitHub's `prerelease` flag (never `versionName`) and switched `ChangelogProvider` to read `BuildConfig` dynamically.
- Added a divider and bottom spacing above the `CONTINUE` button on **What's New** to prevent overlap with the final bullet.
- Guarded the brief `0.0 dB SPL` flash when tapping `START` on **Meter** before the first valid audio frame arrives.
- Added `.navigationBarsPadding()` on **News Detail** and extracted pure `computeBottomDockClearance(...)` for deterministic dock clearance across destinations.

### Improved
- Increased **Global Sound News** headline, summary, and attribution line limits across Home and News to reduce excessive truncation.
- Replaced the fixed thumbnail fallback with a size-aware `BoxWithConstraints` editorial layout (clean circular waveform on compact cards, category badge and label on wide cards) and updated the thumbnail loader `User-Agent` to follow `BuildConfig.VERSION_NAME`.
- Added validated optional `-PreleaseChannel=Release|Beta` Gradle property and unit tests covering release metadata independence and navigation inset calculations.

## [1.4.10] - 2026-12-21 - COMPOSE-GLASS 2.4.0 LIVE REFRACTION, CHANNEL SWITCHING & UI POLISH (Build 23)

### Added
- Replaced the app-owned glass renderers and copied shader/backdrop implementations with the published `compose-glass:2.4.0` artifact, pinned to commit `a28516212fd1ee8c410f16a834bc869299637c8e` and protected by Gradle dependency verification.
- Added sibling `pageBackdrop` recording (`SoundMeterApp.kt`) so the floating navigation dock and top bar visibly refract live scrolling cards, text, and charts underneath without self-recording.
- Added selectable **Release (Stable)** and **Beta (Early Access)** update channels in **About → App Updates** with unambiguous active badges, destination-labeled action buttons, confirmation dialogs, and channel-scoped update notifications.
- Upgraded to Android 37 compatible AGP, Gradle, Kotlin, and Compose versions, and pinned Guava to `33.7.2-android`.

### Improved
- Tuned `compose-glass:2.4.0` optical presets (`LIQUID`, `REGULAR`, `CLEAR`, `CRYSTAL`, `LENS`, `MATTE`) to navy-matched tints with refined hairline depth, preventing harsh dark secondary buttons and blinding white touch glare.
- Refined the calibration slider track and optical capsule thumb (`30 × 22 dp`), `AppGlassToggle` (`50 × 28 dp`), Settings row spacing and right-edge alignment, and confirmation dialog button contrast.

### Fixed
- Removed the redundant `Scaffold` wrapper in `SoundMeterApp.kt`, resolving `UnusedMaterial3ScaffoldPaddingParameter` (`0` lint errors).
- Updated third-party attribution to describe the unmodified Apache-2.0 library artifact and removed notices for deleted copied renderers.

## [1.4.9-beta.1] - 2026-12-20 - COMPOSE-GLASS 2.4.0 PRE-RELEASE (Build 22)

### Changed
- Initial `compose-glass:2.4.0` integration and Release/Beta channel switching pre-release.

## [1.4.9] - 2026-12-17 - NATIVE OPTICAL LIQUID GLASS DOCK, CALIBRATION & METER LAYOUT FIXES, AND SOUND NEWS NOTIFICATIONS (Build 21)

### Added
- **Native Optical Liquid Glass Engine & Floating Navigation Dock (`ui/liquidglass/*`, `SoundMeterApp.kt`, `NOTICE`, `THIRD_PARTY_LICENSES.md`):**
  - Ported optical principles from `the-best-liquid-glass` (MIT License) into native Jetpack Compose (`Regular`, `Clear`, and `Crystal` presets) with Android 13+ (`API 33+`) AGSL `RuntimeShader` curved-rim Snell refraction, Gaussian chromatic dispersion, OKLab specular glare, Fresnel reflections, and contact shadows, plus `API 31–32` `RenderEffect` blur and `API 24–30` multi-pass Canvas fallbacks.
  - Rebuilt `NativeLiquidGlassNavigation` using Two-Pass Optical Glass (`Pass 0` clear-center curved-rim bar over live page backdrop via single-FBO bottom-strip sampling + `Pass 1` lifted `Crystal` optical droplet during press and horizontal slide) with isolated `.graphicsLayer()` RenderNodes.
- **Global Sound News System Notifications & Dedicated News Screen (`NewsNotificationManager.kt`, `NewsNotificationPolicy.kt`, `NewsNotificationStateStore.kt`, `NewsScreen.kt`, `NewsDetailScreen.kt`):**
  - Added Android `"Global Sound News"` notification channel, Android 13+ `POST_NOTIFICATIONS` permission flow, Settings toggle, grouped notification digests, duplicate article suppression, and deep-link tap navigation to the target article summary.
  - Added dedicated editorial Global Sound News hub with featured story, horizontal carousel, category filters, debounced search, and offline/empty/retry handling while keeping Home compact.
- **OPTIC Micro-Interactions (`OpticGlassComponents.kt`, `OpticInteractionPolicy.kt`, `OpticTokens.kt`):**
  - Added Liquid Tabs, Magnetic Save, Live Download progress, Liquid Copy (`-- dB` guarded), Live Search, Hold to Delete (with accessible confirmation action), Theme Switch, and Split Confirm dialogs.

### Fixed
- **Meter Bottom Navigation Overlap (`MeterScreen.kt`, `SoundMeterApp.kt`):**
  - Applied dynamic bottom clearance from measured dock height and system navigation bar insets so `LIVE TELEMETRY` and the real-time graph scroll cleanly above the floating dock.
- **Calibration Slider Contrast & Copy (`CalibrationScreen.kt`):**
  - Upgraded the `-30 dB` to `+30 dB` calibration slider with a visible inactive track, cyan/teal active track, curved `Crystal` thumb, `>= 48 dp` target, and accurate reference sound-level meter calibration instructions.

---

## [1.4.5] - 2026-12-09 - HOME SCREEN SOUND NEWS, SKIP-FREE INTRO & ADMOB AD INSPECTOR (Build 19)

### Changed
- **Global Sound News Moved to Home Screen (`MeterScreen.kt`, `HomeGlobalSoundNewsSection.kt`, `NewsThumbnailImage.kt`, `SoundMeterApp.kt`):**
  - Promoted Global Sound News directly onto the main Home (`Meter`) screen right beneath the app header (`WorkspaceToolbar` + settings pills): displays title `"GLOBAL SOUND NEWS"`, subtitle, **View All News** action, compact Featured Story card, and horizontal Latest News cards with off-main-thread cached thumbnails cleanly above the circular decibel gauge, controls, live statistics, and graph.
  - Isolated `MeterLiveWorkspace` from `HomeGlobalSoundNewsSection` and derived settings via `distinctUntilChanged()` so live 10 Hz sound measurements never trigger news card recompositions.
  - Updated category display labels (`Noise & Public Health`, `Government Reports`) and removed duplicate card clutter from `AboutScreen.kt`.
- **Full Uninterrupted Startup Intro (`StartupIntroOverlay.kt`, `StartupIntroPolicy.kt`):**
  - Removed the `Skip Intro` pill button, text, click handler, and `SKIPPED` state completely so cold app launches play the full animated intro sequence cleanly before automatically navigating into Home/Meter.
- **Ad Lifecycle & Network Diagnostics (`AdsManager.kt`, `AdMobDiagnostics.kt`):**
  - Added `ConnectivityManager` network state reporting and improved SDK response classification.

---

## [1.4.0] - 2026-12-08 - PREMIUM STARTUP INTRO, GLOBAL SOUND NEWS & ADMOB DIAGNOSTICS (Build 18)

### Added
- **Premium Liquid Glass Startup Intro (`StartupIntroPolicy.kt`, `StartupIntroOverlay.kt`, `res/raw/intro_animation.mp4`):**
  - Plays the approved `1080×1920` (`3.92s`) cold-start acoustic gauge MP4 animation over a dark-navy poster backdrop (`#080E1A`) with top-right **Skip Intro** pill, system reduced-motion support, and a 4-stage native Compose Liquid Glass animated fallback on missing/failed decoder playback.
  - Guarded by `StartupIntroSession` + saved instance checks so it never replays on background resume, orientation change, or widget shortcut launches, and initializes DataStore / measurement / UMP consent concurrently.
- **Global Sound News (`NewsModels.kt`, `SoundNewsSourceRegistry.kt`, `RssFeedParser.kt`, `NewsCacheManager.kt`, `SoundNewsRepository.kt`, `NewsRefreshWorker.kt`, `SoundNewsViewModel.kt`, `NewsDetailViewModel.kt`, `NewsScreen.kt`, `NewsDetailScreen.kt`):**
  - Dedicated news hub accessible from **About** (keeping the 5-tab floating Liquid Glass bottom dock intact), covering 7 sound-focused categories across 10 live-verified HTTPS RSS/Atom feeds (`ScienceDaily Acoustics`, `ScienceDaily Hearing & Exposure`, `Phys.org Acoustics`, `Acoustics Today`, `Acoustical Society of America`, `Nature Acoustics`, `Mix Audio Technology`, `European Environment Agency`, `World Health Organization`, `CDC Public Health`).
  - Topic relevance filtering, HTML/script sanitization, tracking-param canonical URL deduplication, offline disk JSON cache (`6h` TTL), conservative WorkManager `12h` periodic refresh, explicit offline/empty/error states (zero synthetic/fake stories), and external original-article attribution opening.
- **Ad Initialization & Consent Handling (`AdsManager.kt`, `AdMobDiagnostics.kt`):**
  - Structured debug-only diagnostics distinguishing SDK initialization, UMP consent state, network reachability, and ad-load response codes.

### Improved
- **AdMob Adaptive Banner Preloader & Retry Cooldown (`GlassAdComponents.kt`, `AdsManager.kt`):**
  - Replaced `1.dp` preloader constraint with a zero-height full-adaptive-height layout pass so Google Mobile Ads measures true adaptive banner bounds cleanly before reveal while occupying `0 px` visually until filled.
  - Added `60s` failure retry cooldown to eliminate tight retry loops on `NO_FILL`, synced SDK-ready diagnostic states cleanly, and failed safely when production IDs are absent.
- **Upgrade & Privacy Continuity (`UserPreferencesRepository.kt`, `PrivacyPolicyScreen.kt`, `ChangelogProvider.kt`):**
  - Non-destructive `v1.4.0` (`versionCode = 18`) DataStore schema v2 tracking preserving all calibration offsets, alerts, weighting, themes, widget privacy settings, and `.jsonl` saved sessions; disclosed Global Sound News RSS access cleanly in Privacy Policy.

---

## [1.3.5] - 2026-12-07 - NEW LOGO, TRANSLUCENT BOTTOM DOCK, ADMOB + UMP & UPDATER VERIFICATION FIX (Build 17)

### Added
- **New dB Meter Brand Logo & Adaptive Launcher Icons (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_db_meter_logo.png`, `mipmap-*`, `ic_splash_logo.xml`, `values-v31/themes.xml`):**
  - Replaced placeholder vector logo with adaptive safe-zone foreground (7-segment rainbow gauge arc, radial ticks, amber needle, bold `dB` lettering, spectrum waveform, and liquid sheen over deep-navy radial glass backdrop), legacy `mdpi`–`xxxhdpi` PNGs, Android 12+ & pre-31 splash branding, and `AboutScreen.kt` / `WhatsNewScreen.kt` artwork.
- **Google AdMob & UMP Consent Support:**
  - Configured build-type separation keeping sample test units isolated to `debug` builds and integrating Google User Messaging Platform (`UMP`) consent verification and privacy choices while collapsing unloaded slots cleanly.

### Fixed
- **Bottom Navigation Black Capsule & Lag (`FloatingLiquidGlassNavBar.kt`, `GlassTokens.kt`, `SoundMeterApp.kt`, `Theme.kt`):**
  - Removed opaque Layer-0 shader sampling over Layer-1 scrolled content and rebuilt `GlassNavigationBar` with cached `drawWithCache` translucent navy/frosted-glass gradients, crisp rim hairlines, draw-phase pill translation (`180 ms` tween), stabilized `navigateTopLevel`, TalkBack tab semantics, horizontal `displayCutout` insets, and `isNavigationBarContrastEnforced = false` on API 29+.

---

## [1.3.0 - Build 14] - 2026-12-07 - LIQUID GLASS PERFORMANCE OVERHAUL, ABOUT UPDATER & TEST ADS

### Added
- **Unified Liquid Glass Design System (`GlassTokens.kt`, `GlassTopBar.kt`, `GlassComponents.kt`):**
  - Added `GlassTokens` shared geometry, spacing, restrained Light/Dark translucency palette, and elevation constants across top bars, navigation dock, cards, buttons, switches, dialogs, and bottom sheets.
  - Added `GlassTopBar` with `WindowInsets.statusBars`, animated title crossfade, back navigation slot, and hairline separator.
  - Added unified `GlassDialog` and `GlassBottomSheet`, migrating legacy `AlertDialog`s (`PermissionDialogs.kt`, `SaveSessionDialog.kt`, `SessionDetailDialog.kt`, Settings Reset dialog).
- **Debug-Only Ad Test Integration (`AdsManager.kt`, `GlassAdComponents.kt`, `layout_native_test_ad.xml`):**
  - Integrated Google Mobile Ads SDK (`com.google.android.gms:play-services-ads:23.6.0`) using official Google sample units cleanly isolated to `debug` builds, while keeping Meter and live measurement flows strictly ad-free.

### Improved
- **GPU, Shader & Recomposition Performance (`GlassPainter.kt`, `TiltKeyLight.kt`, `CircularDbGauge.kt`, `MainActivity.kt`, `Theme.kt`, `FloatingLiquidGlassNavBar.kt`, `FrequencyAnalyzerScreen.kt`):**
  - Replaced per-card AGSL shader compilation with `SharedAgslTemplates` and cached fallback `Path`/`Brush`/`RenderEffect` layers in `FallbackRenderCache`.
  - Throttled gyroscope key-light polling (`SENSOR_DELAY_UI`, `48 ms`, `1.6f` deadband) and skipped key-light subscriptions when `backdrop == null`.
  - Isolated measurement/keep-screen-on state updates in `MainActivity.kt` and isolated animated dial state in `GaugeDialAndReadout` (`CircularDbGauge.kt`) and FFT flow in `LiveFftSpectrumSection` (`FrequencyAnalyzerScreen.kt`).
- **Relocated Compact App Updates to About (`AboutScreen.kt`, `SettingsScreen.kt`):**
  - Removed the oversized `App Updates` card from Settings and placed compact `Installed Version`, `Update Status`, `CHECK UPDATES`, and `WHAT'S NEW` controls inside About without any repository URLs or developer settings.

---

## [1.3.0] - 2026-12-04 - NOISE ANALYTICS, LIVE FFT, PDF/CSV EXPORT, WIDGET & HARDENED UPDATER

### Added
- **Advanced Noise Analytics (`AnalyticsScreen.kt`, `LeqCalculator.kt`, `PercentileCalculator.kt`):**
  - Real logarithmic energy-averaged `LAeq` (`10 * log10(sum(dt * 10^(L/10)) / sum(dt))`), `Lmin`, `Lmax`, duration-weighted exceedance percentiles (`L10`, `L50`, `L90`), peak level, sample count, elapsed exposure chart, and side-by-side session comparison.
  - Clear handling of legacy `v1.2.6` summary sessions without fabricating `LAeq` or percentiles when historical time-series samples are absent.
- **Live FFT Frequency Analyzer (`FrequencyAnalyzerScreen.kt`, `FftProcessor.kt`, `FrequencyAnalyzer.kt`):**
  - Preallocated circular PCM ring buffer, Hann window, iterative Radix-2 Cooley-Tukey FFT (`1024`, `2048`, `4096` bins), Relative `dBFS`, Nyquist-clamped logarithmic frequency curve (`20 Hz – min(20 kHz, Nyquist)`), peak frequency cursor with parabolic bin interpolation, Bass/Mid/Treble band indicators, and Freeze/Resume controls.
- **PDF & CSV Document Export (`PdfReportGenerator.kt`, `CsvExportManager.kt`, `ExportScreen.kt`):**
  - Storage Access Framework (`ACTION_CREATE_DOCUMENT`) export with zero broad storage permissions and zero raw PCM export.
  - Multi-page A4 `PdfDocument` reports with summary metadata, exposure curve, paginated timeline tables, and acoustic reference disclaimer.
  - Streaming UTF-8 RFC-4180 CSV exports for Current Session, Historical Session, and All Sessions Summary.
- **Jetpack Glance Home Screen Widget (`SoundMeterWidget.kt`, `SoundWidgetUpdater.kt`):**
  - Responsive `Small`, `Medium`, and `Large` layouts with 30-minute WorkManager periodic refresh (15-minute initial delay to avoid cold-launch contention), privacy masking (`Hide Widget Measurements`), live Settings preview, and API 26+ launcher pin request button.
- **Selectable A-Weighting (`WeightingFilter.kt`):**
  - Three-biquad IEC 61672-1 A-weighting IIR filter cascade normalized to `0.0 dB` at `1000 Hz`, switchable with `Z-Weighting (Unweighted RMS)` in Settings.
- **Pre-Install Verified In-App Updater (`AppUpdateService.kt`, `ApkDownloadAndVerifier.kt`, `file_paths.xml`):**
  - Authoritative GitHub Releases API discovery (`https://api.github.com/repos/Abhirup-Sahoo/db-meter-sound-level/releases`) with prerelease channel filtering, `403`/`404`/`429`/`5xx` handling, approved host validation, and `FileProvider`-backed package installation after verifying package name, monotonic `versionCode`, signing certificate SHA-256 match, and optional release checksum.

### Improved
- **Single-Stream Microphone Coordination (`AudioCaptureManager.kt`):** Coordinates Meter measurement and Live FFT analysis over one shared `AudioRecord` session, activating FFT computation only when the Live FFT workspace is open.
- **Simplified App Updates UI & Migration (`SettingsScreen.kt`, `UserPreferencesRepository.kt`):** Removed user-editable update URL controls and migrated legacy custom URL preferences cleanly without touching calibration, alerts, themes, or saved sessions.
- **Cold-Start Frame Pacing (`UpdateViewModel.kt`, `SoundMeterApp.kt`, `WhatsNewScreen.kt`):** Added `isPrefsLoaded` gate preventing double composition/teardown before DataStore resolves, deferred WorkManager scheduling off the main thread, and used lightweight glass rendering on `What's New` cards.

### Fixed
- **HTTP 404 Update Check Root Cause:** Replaced obsolete `raw.githubusercontent.com/ninemoonsmusic/db-meter/...` endpoint and stale persisted custom URL overrides with the fixed GitHub Releases API endpoint for `Abhirup-Sahoo/db-meter-sound-level`.

---

## [1.2.6-Beta] - 2026-11-27 - AUDIT REMEDIATION, PERFORMANCE & SECURITY HARDENING

### Added
- **Optical Gauge Component & Feedback Banners (`GlassComponents.kt`, `MeterScreen.kt`):**
  - Added dedicated `GlassGaugeSurface` lens wrapper for the circular dB dial.
  - Surfaced live threshold alert banner (`isAlertActive` / `alertMessage`), dismissible audio error card (`errorMessage`), and session-saved toast banner (`sessionSavedMessage`) on `MeterScreen`.
- **AndroidX Macrobenchmark & Security Test Suite (`:benchmark`, `SecurityAndUpdateServiceTest.kt`):**
  - Added `:benchmark` module with `benchmark` build type (`profileable` shell enabled) and 10 startup/scroll/navigation/stress scenarios (`DbMeterMacrobenchmark.kt`).
  - Added 6 JVM security and loopback HTTP tests in `SecurityAndUpdateServiceTest.kt` (total: 36 unit tests across 8 classes).
- **Apache 2.0 License Compliance:** Added root `LICENSE`, `NOTICE`, and `THIRD_PARTY_LICENSES.md` plus modification headers across all adapted `ui/glass` files.

### Improved
- **Render Pipeline & Memory Allocations:**
  - Eliminated nested full-screen `screenBackdrop` FBO re-recording in `SoundMeterApp.kt` (dock now samples static `ambientBackdrop`), tuned `GlassMaterial.frosted()` blur to `7.dp`, and made `rememberGlassPainter` conditionally allocate `GraphicsLayer` instances by API tier (`31+` / `33+`) and non-null backdrop.
  - Migrated `CircularDbGauge`, `RealtimeDbGraph`, `HistoryGraph`, and `AmbientGlassBackground` to `Modifier.drawWithCache` with cached `Paint`, `Brush`, `Stroke`, and rewound `Path` instances.
  - Reused cached immutable `graphHistory` snapshots in `MeterViewModel` and filtered `CalibrationViewModel` collection via `.map { it.calibrationOffset }.distinctUntilChanged()`.
- **Compact & Tactile Navigation (`FloatingLiquidGlassNavBar.kt`, `MeterScreen.kt`):** Added `CLOCK_TICK` haptic feedback on tab switches plus compact `320 dp` width support preventing `Calibration`, `RESUME`, and `STOP` wrapping.

### Fixed
- **About Version Accuracy & Changelog Fidelity:** Updated `AboutScreen.kt` from hardcoded `"Version 1.2.5 (Build 10) • Beta"` to dynamic `BuildConfig` values (`Version 1.2.6 (Build 11) • Beta`), and aligned `ChangelogProvider.kt` and `VersionTrackingTest.kt` strictly with implemented changes.
- **Audio Capture Concurrency Race (`AudioCaptureService.kt`):** Guarded `start`/`pause`/`stop` and `AudioRecord` lifecycle with `lock` + monotonic `captureToken`.
- **Network Security & Update URL Validation (`AndroidManifest.xml`, `AppUpdateService.kt`, `UpdateViewModel.kt`):** Replaced global `usesCleartextTraffic="true"` with `network_security_config.xml` (release HTTPS-only, debug loopback HTTP), enforced HTTPS validation on update metadata and browser download URLs, blocked HTTPS downgrades on redirects, and bounded update payloads to 512 KB.

---

## [1.2.5-Beta] - 2026-11-25 - REAL LIQUID GLASS RENDERING UPGRADE

### Added
- **Genuine `compose-glass` GPU AGSL Engine (`ui/glass`):**
  - Integrated hardware-accelerated `GlassBackdrop`, `Modifier.glassBackdrop`, `GlassPainter`, `GlassBodyShader`, `GlassInkShader`, `StillGlassBackdrop`, and `TiltKeyLight` (adapted under Apache 2.0 from `angelomarzocchi/compose-glass`) alongside `compose-bom:2024.12.01` (`Compose UI 1.7.6`) without upgrading AGP (`8.5.2`), Kotlin (`2.0.0`), Gradle, or `minSdk` (`24`).
  - Added `AmbientGlassBackground` Layer-0 canvas and `rememberTiltKeyLight()` room lighting respecting `rememberPrefersReducedMotion()`.
  - Added refractive **`GlassSlider`** (`CalibrationScreen` & `SettingsScreen`) with sibling `GlassMaterial.lens` droplet thumb sampling track groove & fill in real time.
  - Added `GlassRenderingTest` and on-device `LiquidGlassShaderInstrumentedTest`.

### Improved
- **Floating Continuous Liquid Glass Bottom Dock (`FloatingLiquidGlassNavBar`):** Single continuous `GlassSurface` capsule sampling scrolling `screenBackdrop`, with integrated `selection` shader illumination and engraved icons/labels.
- **Meter Dashboard & Dock Overlap Resolution:** Optical circular lens gauge dome (`CircularDbGauge`), dynamic `WindowInsets.navigationBars` `dockClearance`, compact framing keeping the entire `RealtimeDbGraph` unobstructed above the dock, and full `GlassSwitch` / `GlassSegmentedControl` consistency across all screens.

### Fixed
- **Rendering & Clipping Integrity:** Prefilled offscreen backdrop layers with `backdropBaseColor(dark)`, clipped API 31–32 `RenderEffect` layers via `clipPath`, switched `lamp` glow to `drawRoundRect`, resolved theme mismatch via `isAppDarkTheme()`, fixed crossfade screen ghosting in `NavHost`, isolated Dialog window coordinates, and verified clean `BuildConfig` version display (`1.2.5`, Build `10`).

---

## [1.2.2-Beta] - 2026-11-21 - ADVANCED LIQUID GLASS UPGRADE

### Added
- **Advanced Liquid Glass Engine (`ui/glass`):** Complete glass rendering architecture inspired by `compose-glass` and `PrismalAGSL`:
  - **Optical Refraction & Chromatic Dispersion:** Android 13+ (API 33+) AGSL runtime shader (`GlassBodyShader`) calculating Signed Distance Field (SDF) box boundaries, outward surface normals, and multi-tap RGB chromatic aberration at the bevel rim.
  - **Fresnel Rim Lighting & Specular Sheen:** Dynamic directional lighting model with Fresnel edge brightening (`pow(1.0 - n.z, 2.0)`), directional specular keylight highlights, and sub-pixel antialiased hairline rim borders.
  - **Unified Glass Material Definition:** Configurable `GlassMaterial` data model with presets for `liquid()`, `frosted()`, `clear()`, and `accent()` glass styles.
  - **Backdrop Sampling & Dynamic Coordination:** `rememberGlassBackdrop()` and `Modifier.glassBackdrop()` for multi-layer backdrop sampling.
  - **Touch Lamp Interaction:** Organic finger touch lamp following (`GlassLamp`, `Modifier.glassLampFollowsFinger`) with spring glide and illumination falloff.
- **Unified Glass Component System (`ui/components/GlassComponents.kt`):**
  - `GlassSurface`: Foundation container automatically selecting AGSL shaders on API 33+, RenderEffect blur on API 31–32, and high-performance multi-pass gradients on API 24–30.
  - `GlassCard`: Reusable frosted glass container with configurable corner radius, accent rim, and translucency.
  - `GlassButton`: Tactile action button with glossy top specular arc, spring press animation, and high-contrast typography.
  - `GlassIconButton`: Compact squircle glass action button for Reset and Save actions.
  - `GlassSegmentedControl`: Sliding liquid droplet selector with spring physics (`dampingRatio = 0.70f, stiffness = 320f`).
  - `GlassSwitch`: Organic pill glass toggle with spring-animated liquid bubble.
  - `GlassStatCard`: Specialized statistics card for MIN, AVG, MAX decibel metrics with glowing headers and zero artifacts.
  - `GlassNavigationDock`: Floating pill bottom dock with traveling water-drop droplet selection indicator.

### Improved
- **Water-Drop Selection Physics:** Refined droplet animation in `FloatingLiquidGlassNavBar` with dynamic elongation (`stretchFactor = 1.0f + delta * 0.14f`), curved top specular reflection arc, and glowing cyan pip.
- **Graceful Multi-Pass Fallbacks (API 24–32):** Android 7.0 to 12 devices enjoy multi-pass translucent glass gradients with specular rim strokes, zero degradation, and zero frame drops.
- **Fluid 60 FPS Rendering:** High-efficiency shader compiling with uniform caching, avoiding redundant recompositions and eliminating expensive off-screen render passes.
- **Bottom Navigation Dock Clearance:** 160.dp bottom clearance spacer ensuring real-time decibel graphs, reference standards, and settings scroll fully above the floating dock.

### Fixed
- **Permanent Elimination of Black Rectangular Artifacts:**
  - Resolved nested rectangular dark overlays inside MIN, AVG, MAX statistic cards by introducing `GlassStatCard`.
  - Removed unclipped rectangular background fills and legacy shadow layers.
  - Guaranteed that all internal decorative glass layers, specular arcs, and gradients strictly follow the parent's corner radius (`CornerRadius`).
- **Text & Metric Contrast:**
  - Perfected high-contrast font weights and accessible colors across Light and Dark themes.
  - Maintained crisp readability for live decibel numbers, response speed pills, and calibration indicators.

### Verified & Preserved
- **In-App Update System:** Configurable remote release check, automatic startup detection, and mandatory/optional update dialogs fully preserved.
- **What's New Experience:** Automatically presented on first launch after upgrading to v1.2.2 Beta (versionCode 9).
- **100% Local Volatile RAM Audio Processing:** Zero disk writes for audio streams, zero audio transmissions, and complete local privacy.
- **Automated Testing Suite:** All 24 unit tests passing with 100% success.

---

## [1.2.1-Beta] - 2026-11-18 - BETA RELEASE

### Added
- **In-App Update System:** Automated release check mechanism querying configurable remote update metadata endpoints (`update_info.json`). Supports dynamic version comparison (`versionCode`), channel matching, update size display, and categorized release notes.
- **Dedicated What's New Screen:** Elegant full-screen Liquid Glass experience automatically presented on the first launch of a new version. Showcases the app icon, version badge, release date, and organized changelog tags (NEW, IMPROVED, FIXED).
- **Persistent Version Acknowledgement:** Built-in DataStore version tracker (`lastAcknowledgedVersionCode`) ensuring What's New is displayed exactly once per upgrade upon tapping "Continue".
- **Settings "App Updates" Control Center:** Added dedicated App Updates card in Settings featuring installed version information, release channel badge, auto-check toggle, live update status, "Check Updates" trigger button, manual "What's New" launcher, and configurable metadata source URL dialog.
- **Mandatory Update Handling:** Update modal dynamically adapts when `isMandatory: true` is configured, hiding optional dismiss actions and highlighting critical upgrade urgency.
- **Direct Official Download Integration:** One-tap action routing users securely to official APK release download pages or update distribution endpoints.
- **Automated Test Suite Expansion:** Added unit test coverage for `AppUpdateInfo` JSON parser, semantic version comparison, payload corruption fallbacks, and DataStore upgrade tracking (24/24 unit tests passing).

### Improved
- **Transparent Material Integrity:** Seamless Liquid Glass card rendering with zero black rectangular hardware shadow artifacts across all device form factors.
- **Network Resilience:** Graceful timeout and HTTP error handling for update checking without affecting local audio metering pipelines.
- **Privacy Enforcement:** Network access (`INTERNET`, `ACCESS_NETWORK_STATE`) is restricted solely to remote metadata check requests; all microphone audio streams remain strictly 100% on-device in volatile RAM.

---

## [1.2.0] - 2026-11-12 - STABLE PRODUCTION RELEASE

### Added
- **ColorOS 17 & iOS Liquid Glass 2.0 UI Architecture:** Complete visual overhaul implementing genuine translucent frosted-glass surfaces, realistic specular highlights, layered depth, and ambient reflections across all screens.
- **Floating Pill-Shaped Liquid Glass Dock:** Replaced flat bottom navigation with an elevated horizontal capsule dock floating above system gesture insets.
- **Authentic Water-Drop Selection Droplet:** An organic, glossy cyan-blue liquid droplet bubble dynamically travels and morphs between navigation tabs using spring physics (`dampingRatio = 0.68f, stiffness = 290f`), featuring an upper specular arc and bottom refraction point.
- **Liquid Glass 2.0 Circular dB Gauge:** Scaled to 250.dp with curved dome specular sheen, 7-color dynamic sound sweep, and multi-layered glowing liquid droplet needle indicator.
- **Interactive Squircle Action Buttons:** Added `LiquidGlassIconButton` with spring touch feedback (`scale = 0.92f`) for Reset and Save Session actions.
- **Liquid Glass Segmented Controls:** Sliding water-drop selector bubble for duration options (1m, 5m, 15m), response modes (Fast, Slow), and themes (System, Light, Dark).
- **Translucent Area Charts:** Realtime and History charts updated with vertical liquid gradient fills, horizontal gradient paths, and glowing active reading nodes.
- **LiquidGlassPrimitives Component Suite:** Added modular `LiquidGlassCard`, `LiquidGlassButton`, `LiquidGlassIconButton`, `LiquidGlassSegmentedControl`, and `FloatingLiquidGlassNavBar`.

### Fixed & Stabilized
- **Black Rectangular Rendering Artifact Elimination:** Removed hardware RenderNode `.shadow(...)` calls that projected dark ambient plates through translucent composables. Passed explicit `shape` parameters to `.background(...)` modifiers to eliminate rectangular clipping fallbacks. Removed multi-brush contrast drops, resulting in seamless, continuous Liquid Glass surfaces.
- **Detached Water-Drop Cyan Dot Removal:** Removed detached cyan circle below the active tab in `FloatingLiquidGlassNavBar`, creating a single unified, organic liquid-glass bubble.
- **Primary Button Readability & Contrast:** Updated button text and icon colors to pure `Color.White` with bold weight across Start, Stop, Save Calibration, Microphone Test, and Privacy Policy actions.
- **Bottom Navigation Dock Overlap Resolution:** Scaled gauge to 250.dp, optimized vertical card spacing, and expanded bottom clearance spacer to 160.dp. Scrolled view guarantees the entire graph (including 30 dB line, timestamps, and padding) is 100% visible with complete clearance above the dock.
- **App Launch Crash Fix:** Resolved companion object initialization order in `Screen.kt` by transforming `bottomNavItems` into an accessor property. Fixes the system "Clear cache because this app has a bug" dialog.
- **True Translucency Restoration:** Removed opaque background layers under gradients in `LiquidGlassCard`, restoring true frosted-glass transparency.

### Verified & Preserved
- **Audio Measurement Precision:** Maintained 16-bit PCM digital streaming at 44.1 kHz, RMS power math, and IEC 61672-1 Fast/Slow time-weighting.
- **Microphone Calibration:** -30.0 dB to +30.0 dB range with real-time test preview and DataStore persistence.
- **Sound History & Saved Sessions:** Rolling 1m, 5m, 15m timeframes and full session management preserved.
- **Custom Noise Alerts:** Configurable threshold (40–120 dB) with 500 ms debounce and haptic vibration cooldown.
- **Absolute Privacy (Zero Internet):** 100% on-device volatile RAM computation; zero network permissions declared.

---

## [1.1.0] - 2026-11-11 - STABLE PRODUCTION RELEASE

### Added
- **Official Target SDK 37 Support:** Updated project build target to Android 17 (API 37) while maintaining full backward compatibility down to Android 7.0 (API 24).
- **Universal Multi-ABI APK:** Universal standalone release packaging containing native support for `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
- **Unit Test Coverage Suite:** Added automated unit test suite covering `AudioProcessingEngine`, `AlertDetector`, `SoundHistoryRepository`, and `SavedSessionRepository` (18/18 passing).
- **Hardened Release Signing Pipeline:** Full cryptographic v2 APK signing integrated via local secure keystore properties.

### Optimized
- **Acoustic Smoothing Engine:** Refined IEC 61672-1 exponential smoothing algorithms for Fast (125 ms) and Slow (1000 ms) response time-weightings.
- **Compose UI Lifecycle Management:** Optimized ViewModel lifecycle observers to release microphone buffers and cancel active measurement threads automatically when the activity transitions to background or stop state.
- **Component Modernization:** Upgraded Material 3 UI components, replacing deprecated layout elements with modern equivalents (`HorizontalDivider`).

### Verified & Preserved
- **Sound History:** 1-minute, 5-minute, and 15-minute rolling timeframes with 1 Hz ring buffer.
- **Session Save & Local DataStore Persistence:** Seamless session archiving with metadata, atomic serialization, and zero cloud dependency.
- **Custom Noise Alert System:** 40 dB to 120 dB threshold monitoring with 500 ms sustained breach debouncing and configurable haptic vibration cooldown.
- **Microphone Calibration:** -30.0 dB to +30.0 dB offset adjustments with live real-time test preview.
- **Zero Internet Guarantee:** Absolute privacy assurance with 0% network permissions declared and 100% on-device volatile RAM computation.

---

## [1.0.0] - 2026-10-28

### Added
- Baseline stable release configuration (Version Code `5`).
- Initial Material 3 Jetpack Compose sound level meter user interface.
- Microphone calibration slider and preset buttons.
- Real-time animated circular decibel gauge and rolling graph.

---

## [0.9.2] - 2026-09-16

### Added
- Dedicated **History** screen with rolling 1m, 5m, and 15m timeframes.
- **Session Save** feature with custom name and notes persistence using DataStore.
- **High Noise Alert** with configurable threshold, debounce protection, and haptic feedback.
