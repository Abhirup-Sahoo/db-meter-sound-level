# dB Meter – Sound Level

A native Android sound pressure level (SPL) measurement application built with **Kotlin**, **Jetpack Compose**, **Material 3**, and progressive hardware-accelerated **Liquid Glass** rendering.

---

## Overview

**dB Meter – Sound Level** (`com.ninemoonsmusic.dbmeter`, developed by Nine Moons Music) captures real-time microphone audio via Android's `AudioRecord` API, computes Root Mean Square (RMS) acoustic energy in volatile RAM, applies selectable IEC 61672-1 exponential time-weighting (**Fast 125 ms** / **Slow 1000 ms**), and renders calibrated decibel readings (`0.0 – 130.0 dB` range) in real time.

---

## Features

- **Real-Time Acoustic Engine:** Captures 16-bit PCM mono audio across candidate sample rates (`44.1 kHz` primary with fallback rates), computing instantaneous RMS levels and smoothed dB values entirely in RAM.
- **Liquid Glass Circular Decibel Gauge (`GlassGaugeSurface`):** Floating circular optical glass dial with 7-stage acoustic sweep arc, cached `0–120 dB` scale ticks, luminous droplet indicator, and real-time noise category badge.
- **Realtime & Rolling History Charts:** Smooth area waveform chart (`RealtimeDbGraph`) at 10 Hz sampling with Min/Avg/Max reference lines, plus a dedicated History tab with `1 min`, `5 min`, and `15 min` observation windows.
- **Saved Measurement Sessions:** Save session summaries (title, timestamp, duration, Min/Avg/Max dB, notes) locally via Jetpack DataStore Preferences (`SavedSessionRepository`) without storing raw audio.
- **Interactive Microphone Calibration:** Adjust offset from `-30.0 dB` to `+30.0 dB` with quick step controls (`-5`, `-1`, `Reset`, `+1`, `+5`) and live microphone test preview.
- **Custom Noise Threshold Alerts:** Configurable decibel threshold (`40 – 120 dB`) with 500 ms sustained breach debouncing, visual meter banner, and cooldown-protected haptic vibration.
- **Floating Liquid Glass Navigation Dock:** Continuous capsule navigation bar (`FloatingLiquidGlassNavBar`) with animated spring droplet selector, tactile `CLOCK_TICK` tab haptics, and touch illumination.
- **HTTPS In-App Update Client:** Configurable remote release metadata check (`AppUpdateService`) enforcing HTTPS in release builds (debug loopback test exception via `network_security_config.xml`), payload size bounds, and one-time What's New presentation.
- **Themes & Ergonomics:** System, Dark, and Light theme modes, optional Keep Screen On wake-lock control, and responsive compact screen support.

---

## Technology Stack

| Component | Technology / Version |
| :--- | :--- |
| Language | Kotlin `2.0.0` |
| UI Toolkit | Jetpack Compose (BOM `2024.12.01`) & Material 3 |
| Graphics / Glass | Adapted `compose-glass` AGSL `RuntimeShader` + `RenderEffect` + Compose Canvas (`drawWithCache`) |
| Architecture | Single-Activity MVVM (`StateFlow` / `collectAsStateWithLifecycle`) & Navigation Compose (`2.7.7`) |
| Concurrency | Kotlin Coroutines Android (`1.8.1`) + `AudioRecord` capture loop |
| Local Persistence | AndroidX DataStore Preferences (`1.1.1`) |
| Build System | Gradle `8.7` / Android Gradle Plugin `8.5.2` / JVM `17` |
| Benchmarking | AndroidX Macrobenchmark (`:benchmark` module with `benchmark-macro-junit4:1.3.4`) |
| Testing | JUnit 4 (`36` JVM unit tests) & AndroidX JUnit4 (`LiquidGlassShaderInstrumentedTest`) |

---

## Android Requirements & Liquid Glass Compatibility

- **Application ID:** `com.ninemoonsmusic.dbmeter`
- **Current Version:** `1.2.6` (`versionCode = 11`, Release Channel: `Beta`)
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
| `android.permission.INTERNET` & `ACCESS_NETWORK_STATE` | Used strictly for checking user-configured or official remote release metadata JSON (`HTTPS`-enforced in release builds). |

Zero ads, analytics SDKs, location tracking, or audio uploads exist in the application.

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

### 4. Configure Signed Release Builds (Local Only)
Release builds read signing credentials from an untracked `keystore.properties` file in the repository root (never commit keystores or `.properties` credential files):

```properties
storeFile=release-keystore.jks
keyAlias=sounddbmeter
storePassword=YOUR_STRONG_STORE_PASSWORD
keyPassword=YOUR_STRONG_KEY_PASSWORD
```

To generate a local keystore if needed:
```bash
keytool -genkeypair -v -keystore release-keystore.jks -alias sounddbmeter -keyalg RSA -keysize 2048 -validity 10000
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
