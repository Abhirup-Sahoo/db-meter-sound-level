<div align="center">

# dB Meter – Sound Level

**A native Android sound pressure level (SPL) meter, frequency spectrum analyzer, and acoustic research companion crafted with Jetpack Compose and Liquid Glass UI.**

`Android 7.0+ (API 24)` · `Kotlin & Jetpack Compose` · `Material 3 Expressive` · `Version 1.5.1`

**[Live Web Edition (Material 3 Expressive)](https://abhirup-sahoo.github.io/db-meter-sound-level/)**

</div>

---

## Overview

**dB Meter – Sound Level** (`com.ninemoonsmusic.dbmeter`, developed by **Nine Moons Music**) captures real-time ambient acoustic pressure through your device microphone, computes Root Mean Square (RMS) decibel levels strictly in volatile RAM, and pairs acoustic metering with **Global Sound News** right on the Home screen.

No audio recordings are ever saved to disk or transmitted over the network.

---

## Web Edition — Material 3 Expressive

Try **dB Meter – Sound Level** directly in your browser with zero installation:

- **Website:** https://abhirup-sahoo.github.io/db-meter-sound-level/
- Built with **Google Material 3 Expressive** — airy tonal surfaces, real Android phone mockups, an interactive 6-screen rotating-blob carousel, scroll-linked harmonic shapes, stadium-to-squircle morphing buttons, and Light/Dark theme switching.
- Includes a live RAM-only Web Audio SPL Meter, Live FFT Spectrum Analyzer, interactive Noise-Planet (ODbL) World Noise Map, and live GitHub Releases download card with SHA-256 checksum copy.

---

## Key Features

- **Global World Noise Map (Noise-Planet ODbL):** Interactive MapLibre Native Android map using OpenFreeMap Liberty vector tiles and free read-only Noise-Planet / NoiseCapture open GeoJSON datasets (zero API keys, zero user noise uploads). Supports **38 live-verified country archives** across all 6 inhabited continents (227 archives on the server), a data-driven **`HeatmapLayer`** (`Blue → Cyan/Green → Yellow → Orange → Red → Purple`), `Heatmap` / `Hexagons` / `Points` mode switching, incremental HTTP Range loading, dynamic `LAeq`/`LA50` report panel with Refresh, offline regional caching, and an explicit Location ON/OFF toggle (`ACCESS_COARSE_LOCATION` only, default OFF) with Recenter.
- **Global Sound News & System Notifications:** Dedicated Global Sound News reader and compact Home card with RSS/Atom category filtering, debounced live search, offline JSON caching, original publisher attribution, and opt-in Android system notifications (`POST_NOTIFICATIONS` on Android 13+) with grouped digests and duplicate suppression.
- **Liquid Glass Startup Intro:** Smooth, uninterrupted cold-start acoustic gauge launch animation with automatic native Compose fallback when hardware decoding is unavailable.
- **Real-Time Acoustic Engine:** Captures 16-bit PCM mono audio entirely in RAM with selectable IEC 61672-1 exponential time-weighting (**Fast 125 ms** / **Slow 1000 ms**) and frequency weighting (**Z-Weighted Flat** / **A-Weighted dBA**).
- **Liquid Glass Circular Decibel Gauge:** Floating optical glass dial with 7-stage acoustic sweep arc, `0–120 dB` scale markings, real-time category badge, and progressive hardware-accelerated rendering tiers.
- **Advanced Noise Analytics:** Energy-averaged `LAeq`, `Lmin`, `Lmax`, duration-weighted exceedance percentiles (`L10`, `L50`, `L90`), exposure timeline charts, and side-by-side session comparisons.
- **Live FFT Frequency Analyzer:** Preallocated Hann-windowed Radix-2 FFT (`1024` / `2048` / `4096` bins) with logarithmic frequency plotting up to Nyquist, Bass/Mid/Treble bands, interactive cursor readout, and Freeze/Resume controls.
- **PDF & CSV Document Export:** Multi-page A4 PDF reports and UTF-8 CSV exports (Current Session, Historical Session, or Summary) saved cleanly via Android's Storage Access Framework (`ACTION_CREATE_DOCUMENT`).
- **Jetpack Glance Home Screen Widget:** Responsive `Small`, `Medium`, and `Large` widgets displaying recent decibel snapshots, trend strips, and an optional privacy masking toggle.
- **Calibration, Threshold Alerts & Themes:** Offset calibration (`-30` to `+30 dB`), configurable dB alerts with cooldown haptics, System/Light/Dark appearance, Keep Screen On, and verified GitHub Releases update checks.

---

## Technology Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.4.21` |
| **UI Framework** | Jetpack Compose (BOM `2026.09.00`) & Material 3 |
| **Optical Rendering** | [`compose-glass` `2.4.0`](https://github.com/angelomarzocchi/compose-glass) with API-aware quality tiers and recorded sibling backdrops |
| **Architecture** | Single-Activity MVVM (`StateFlow` + `collectAsStateWithLifecycle`) & Navigation Compose |
| **Concurrency & Background** | Kotlin Coroutines (`Dispatchers.IO` / `Default`) & AndroidX WorkManager |
| **Home Screen Widget** | Jetpack Glance (`glance-appwidget` & `glance-material3`) |
| **Local Storage** | AndroidX DataStore Preferences & local `.jsonl` sampled dB timelines |

---

## Version & Platform Compatibility

- **Package Name:** `com.ninemoonsmusic.dbmeter`
- **Current Version:** `1.5.1` (Build `53`)
- **Web Edition:** https://abhirup-sahoo.github.io/db-meter-sound-level/
- **Minimum Supported Android:** Android `7.0` Nougat (`API 24`)
- **Target Android:** Android `17` (`API 37`)
- **Project Status:** Active Development (Maintained)

### compose-glass Quality Tiers

| Android API Level | Rendering Tier | Behaviour |
| :--- | :--- | :--- |
| **Android 13+ (`API 33+`)** | Full | AGSL glass material with refraction and edge lighting |
| **Android 12–12L (`API 31–32`)** | Frosted | Frosted backdrop with flat lighting |
| **Android 7–11 (`API 24–30`)** | Tinted | Tinted surfaces and flat lighting, without off-screen shader effects |

The library can choose a lower tier on low-memory devices or while battery saver is enabled.

---

## Permissions & Privacy

| Permission | Purpose |
| :--- | :--- |
| `RECORD_AUDIO` | Explicitly requested when starting sound measurement; PCM samples remain strictly in volatile RAM and are never recorded or uploaded |
| `VIBRATE` | Triggered only when custom high-noise threshold haptic alerts are enabled |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Used for fetching public Global Sound News RSS/Atom feeds over HTTPS and checking official software releases |
| `POST_NOTIFICATIONS` | Optional runtime permission on Android 13+ for Global Sound News alerts when enabled in Settings |
| `ACCESS_COARSE_LOCATION` | Optional runtime permission requested only when the user enables **Location: ON** on the World Noise Map to center the map locally (never uploaded or collected in the background) |
| `REQUEST_INSTALL_PACKAGES` | Used only when the user explicitly confirms installing a verified release update package |

---

## Credits & Acknowledgements

- **UI Aesthetic Inspiration:** Clean open-source project presentation inspired by **Pixel Music**.
- **Optical Glass Rendering:** Uses the published [`compose-glass` `2.4.0`](https://github.com/angelomarzocchi/compose-glass) artifact under the Apache License, Version 2.0. Its source commit and checksum are recorded in [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md).
- **Attributions & Dependency Notices:** Maintained in [`NOTICE`](./NOTICE) and [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md).

---

## Acoustic Accuracy Notice

Smartphone microphones vary across manufacturers, are typically tuned for human voice frequencies (`300 Hz – 3.4 kHz`), and apply hardware Automatic Gain Control (AGC). **dB Meter – Sound Level** is designed for environmental monitoring, educational, and hobbyist reference only and is **not** a certified Class 1 or Class 2 sound level meter under IEC 61672 standards.
