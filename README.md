# dB Meter – Sound Level

A native Android sound pressure level (SPL) measurement application built with **Kotlin**, **Jetpack Compose**, **Material 3**, and progressive hardware-accelerated **Liquid Glass** rendering.

---

## Overview

**dB Meter – Sound Level** (`com.ninemoonsmusic.dbmeter`, developed by Nine Moons Music) captures real-time microphone audio via Android's `AudioRecord` API, computes Root Mean Square (RMS) acoustic energy in volatile RAM, applies selectable IEC 61672-1 exponential time-weighting (**Fast 125 ms** / **Slow 1000 ms**), and renders calibrated decibel readings (`0.0 – 130.0 dB` range) in real time.

---

## Features

- **Real-Time Acoustic Engine:** Captures 16-bit PCM mono audio across candidate sample rates (`44.1 kHz` primary with fallback rates), computing instantaneous RMS levels, selectable IEC 61672-1 exponential time-weighting (**Fast 125 ms** / **Slow 1000 ms**), and selectable frequency weighting (**Z-Weighted Flat** / **A-Weighted dBA**) entirely in RAM.
- **Premium Cold-Start Launch Intro:** Plays the approved 1080×1920 Liquid Glass acoustic MP4 animation (`res/raw/intro_animation.mp4`) on cold launch with an instant dark-navy poster frame, **Skip Intro** pill, reduced-motion handling, background/orientation replay guards, and automatic fallback to a 4-stage native Compose Liquid Glass animated gauge if decoding fails.
- **Global Sound News:** Dedicated acoustic, noise-pollution, hearing-health, and audio-technology RSS/Atom aggregator sourcing 10 verified HTTPS feeds with topic filtering, HTML sanitization, canonical deduplication, local offline JSON cache (`6h` TTL), WorkManager background refresh (`12h`), and external browser source attribution links.
- **Google AdMob & UMP Integration:** Strictly separates Google official demo units and `"Test Ad"` badges in `debug` from `local.properties`-injected production IDs in `release` (`0.dp` collapse on no-fill, AdMob Native Ad Validator clean, zero ads during live Meter measurement), plus debug-only Developer AdMob Diagnostics.
- **Advanced Noise Analytics:** Computes logarithmic energy-averaged `LAeq`, `Lmin`, `Lmax`, duration-weighted exceedance percentiles (`L10`, `L50`, `L90`), peak level, exposure timeline graphs, and side-by-side session comparisons.
- **Live FFT Frequency Analyzer:** Real-time preallocated Hann-windowed Radix-2 FFT (`1024` / `2048` / `4096` bins) with Nyquist-clamped logarithmic frequency plot, parabolic peak cursor, Bass/Mid/Treble band readouts, and Freeze/Resume controls.
- **PDF & CSV Document Export:** Exports multi-page A4 `PdfDocument` reports and streaming UTF-8 RFC-4180 CSVs (Current Session, Historical Session, or Summary) via Android's Storage Access Framework (`ACTION_CREATE_DOCUMENT`) with zero broad storage permissions.
- **Jetpack Glance Home Screen Widget:** Responsive `Small`, `Medium`, and `Large` layouts showing latest decibel snapshot, trend strip, quick launch/analytics actions, WorkManager periodic refresh, and privacy masking toggle in Settings.
- **Hardened GitHub Releases Updater:** Fixed authoritative discovery from `https://api.github.com/repos/Abhirup-Sahoo/db-meter-sound-level/releases` with host validation, pre-install APK package/version/certificate/checksum verification, and `FileProvider` install flow.
- **Liquid Glass Circular Decibel Gauge (`GlassGaugeSurface`):** Floating circular optical glass dial with 7-stage acoustic sweep arc, cached `0–120 dB` scale ticks, luminous droplet indicator, and real-time noise category badge.
- **Realtime & Rolling History Charts & Saved Sessions:** Smooth area waveform chart (`RealtimeDbGraph`), History rolling windows (`1 / 5 / 15 min`), and saved session summaries plus sampled dB timeline `.jsonl` records (without storing raw audio).
- **Interactive Calibration, Alerts & Themes:** Offset calibration (`-30` to `+30 dB`), threshold alerts with cooldown haptics, System/Dark/Light modes, Keep Screen On, and What's New dialog.

---

## Technology Stack

| Component | Technology / Version |
| :--- | :--- |
| Language | Kotlin `2.0.0` |
| UI Toolkit | Jetpack Compose (BOM `2024.12.01`) & Material 3 |
| Graphics / Glass | Adapted `compose-glass` AGSL `RuntimeShader` + `RenderEffect` + Compose Canvas (`drawWithCache`) |
| Architecture | Single-Activity MVVM (`StateFlow` / `collectAsStateWithLifecycle`) & Navigation Compose (`2.7.7`) |
| Concurrency | Kotlin Coroutines Android (`1.8.1`) + `AudioRecord` capture loop + WorkManager (`2.10.0`) |
| Home Screen Widget | Jetpack Glance (`glance-appwidget:1.1.1`, `glance-material3:1.1.1`) |
| Local Persistence | AndroidX DataStore Preferences (`1.1.1`) + local `.jsonl` sampled dB timelines |
| Build System | Gradle `8.7` / Android Gradle Plugin `8.5.2` / JVM `17` |
| Benchmarking | AndroidX Macrobenchmark (`:benchmark` module with `benchmark-macro-junit4:1.3.4`) |
| Testing | JUnit 4 (`85` JVM unit tests across 17 classes) & AndroidX JUnit4 (`9` on-device instrumented tests) |

---

## Android Requirements & Liquid Glass Compatibility

- **Application ID:** `com.ninemoonsmusic.dbmeter`
- **Current Version:** `1.4.0` (`versionCode = 18`, Release Channel: `Release`)
- **Minimum SDK:** Android `7.0` Nougat (API `24`)
- **Compile / Target SDK:** Android `17` (API `37`)
- **Supported ABIs:** `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

### Progressive Liquid Glass Rendering Tiers

| Android API Level | Rendering Tier | Capabilities |
| :--- | :--- | :--- |
| **API `33+` (Android 13+)** | GPU AGSL Optical Glass | Full `GlassBodyShader` & `GlassInkShader` (`RuntimeShader`), edge refraction, chromatic dispersion, `TiltKeyLight` room lighting, frosted `RenderEffect` blur |
| **API `31–32` (Android 12–12L)** | `RenderEffect` Frosted Fallback | Hardware Gaussian blur over sampled backdrop clipped via `clipPath`, multi-stop tinting, hairline strokes |
| **API `24–30` (Android 7–11)** | Multi-Pass Translucent Fallback | Translucent rounded fills, top specular sheen, radial touch lamp illumination, hairline border |

---

## Permissions & Privacy

| Permission | Purpose |
| :--- | :--- |
| `android.permission.RECORD_AUDIO` | Requested explicitly when measurement starts to read PCM samples into volatile RAM. Audio is never written to disk, recorded, or transmitted. |
| `android.permission.VIBRATE` | Used only when high-noise threshold haptic vibration alerts are enabled. |
| `android.permission.INTERNET` & `ACCESS_NETWORK_STATE` | Used for querying the official GitHub Releases API (`api.github.com/repos/Abhirup-Sahoo/db-meter-sound-level/releases`), fetching public Global Sound News RSS/Atom feeds over HTTPS, loading Google Mobile Ads on History & Analytics, and Google UMP consent checks where required. |
| `android.permission.REQUEST_INSTALL_PACKAGES` | Used only when the user explicitly confirms installing a signature-verified release APK via `FileProvider`. |

No location tracking, audio recording uploads, or custom third-party analytics SDKs exist in the application.

---

## Project Structure

```text
.
├── app/
│   ├── build.gradle.kts                 # App config, BuildConfig, signing, runUnitTests task
│   ├── proguard-rules.pro               # ProGuard / R8 configuration
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # App manifest with networkSecurityConfig
│       │   ├── res/                     # Adaptive icons, strings, themes, network_security_config
│       │   └── java/com/ninemoonsmusic/dbmeter/
│       │       ├── MainActivity.kt
│       │       ├── data/                # audio/, preferences/, repository/, update/
│       │       ├── domain/              # alert/, changelog/, model/
│       │       ├── ui/
│       │       │   ├── SoundMeterApp.kt
│       │       │   ├── components/      # CircularDbGauge, Graphs, GlassComponents, NavBar, Dialogs
│       │       │   ├── glass/           # Shaders, Painter, Material, Backdrop, TiltKeyLight
│       │       │   ├── navigation/
│       │       │   ├── screens/         # Meter, History, Calibration, Settings, About, Privacy, WhatsNew
│       │       │   ├── theme/
│       │       │   └── viewmodel/
│       │       └── util/
│       ├── debug/res/xml/               # Debug-only loopback HTTP network_security_config
│       ├── benchmark/                   # Benchmark manifest (<profileable android:shell="true" />)
│       ├── androidTest/                 # Instrumented GPU shader verification tests
│       └── test/                        # JVM unit tests (DSP, alerts, history, update security, glass)
├── benchmark/                           # AndroidX Macrobenchmark module (:benchmark)
├── gradle/                              # Gradle wrapper & properties
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── CHANGELOG.md
├── CONTRIBUTING.md
├── NOTICE
└── THIRD_PARTY_LICENSES.md
```

---

## Build & Testing Instructions

### Prerequisites
- **JDK 17** installed and configured
- **Android SDK** with Platform `37` and Build-Tools `34.0.0+`

### 1. Run Unit Tests
```bash
./gradlew runUnitTests
```
> Executes all 8 JUnit 4 unit test classes cleanly via `JavaExec`.

### 2. Build Debug APK
```bash
./gradlew assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### 3. Build Benchmark APK
```bash
./gradlew :benchmark:assembleBenchmark
```

### 4. Configure Signed Release Builds & Optional AdMob IDs (Local Only)
Release builds read signing credentials from an untracked `keystore.properties` file in the repository root (never commit keystores or `.properties` credential files):

```properties
storeFile=your-keystore.jks
keyAlias=your-key-alias
storePassword=YOUR_STRONG_STORE_PASSWORD
keyPassword=YOUR_STRONG_KEY_PASSWORD
```

To generate a local keystore if needed:
```bash
keytool -genkeypair -v -keystore your-keystore.jks -alias your-key-alias -keyalg RSA -keysize 2048 -validity 10000
```

Optionally configure release AdMob IDs in untracked `local.properties` (debug builds automatically use Google's official test ad units):
```properties
ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
ADMOB_BANNER_AD_UNIT_ID=ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ
ADMOB_NATIVE_AD_UNIT_ID=ca-app-pub-XXXXXXXXXXXXXXXX/WWWWWWWWWW
```

Then build the signed release APK:
```bash
./gradlew assembleRelease
```
Output: `app/build/outputs/apk/release/app-release.apk`

---

## Installation Instructions

1. Enable **USB Debugging** in **Developer Options** on your Android device (Android 7.0+ / API 24+).
2. Install the APK via ADB:
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
3. Or transfer the signed APK to your device and open it from your file manager (grant *"Install unknown apps"* permission if prompted).

---

## Third-Party Licenses & Attribution

- Adapted optical glass rendering code in `app/src/main/java/com/ninemoonsmusic/dbmeter/ui/glass/` is derived from [`angelomarzocchi/compose-glass`](https://github.com/angelomarzocchi/compose-glass) under the **Apache License, Version 2.0**.
- Full license notices, modification summaries, and complete dependency attributions are maintained in [`NOTICE`](./NOTICE) and [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md).

---

## Legal & Acoustic Accuracy Disclaimer

Smartphone microphones vary widely across manufacturers, are typically tuned for speech (`300 Hz – 3.4 kHz`), and apply hardware Automatic Gain Control (AGC). **dB Meter – Sound Level** is intended for educational, hobbyist, and general environmental reference only. It is **not** a certified Class 1 or Class 2 sound level meter under IEC 61672 standards and must not be used for occupational safety compliance or legal proceedings.
