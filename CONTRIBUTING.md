# Contributing to dB Meter – Sound Level

Thank you for contributing to **dB Meter – Sound Level** (`com.ninemoonsmusic.dbmeter`). Please review these repository conventions before opening pull requests or pushing commits.

---

## Development Setup

1. Install **JDK 17** and Android SDK Platform `37` (`minSdk = 24`).
2. Clone the repository and open the root directory in Android Studio or build directly with `./gradlew`.
3. Never commit machine-specific paths (`local.properties`), signing files (`*.jks`, `*.keystore`, `keystore.properties`), build outputs, or APK binaries.

---

## Code Style & Architecture Guidelines

- Follow standard Kotlin official style (`kotlin.code.style=official`) and MVVM unidirectional state flow patterns (`ViewModel` -> `StateFlow` -> `collectAsStateWithLifecycle`).
- Avoid per-frame allocations inside Compose `Canvas` and `Modifier.drawBehind` blocks; prefer `Modifier.drawWithCache` and reused `Path` / `Paint` / `Brush` instances.
- Preserve volatile RAM-only audio guarantees: raw PCM buffers captured in `AudioCaptureService` must never be persisted to disk or sent over the network.
- Maintain strict release HTTPS enforcement in `network_security_config.xml` and `AppUpdateService`.
- Any changes to files under `app/src/main/java/com/ninemoonsmusic/dbmeter/ui/glass/` must preserve existing Apache License 2.0 attribution and modification notices (see [`NOTICE`](./NOTICE) and [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md)).

---

## Verification Checklist Before Committing

Run all checks locally before pushing changes:

1. **Unit Tests (JVM):**
   ```bash
   ./gradlew runUnitTests
   ```
2. **Debug / Release / Benchmark Builds:**
   ```bash
   ./gradlew assembleDebug :benchmark:assembleBenchmark assembleRelease
   ```
3. **Android Instrumented Shader Tests (device or API 33+ emulator attached):**
   ```bash
   ./gradlew connectedDebugAndroidTest
   ```
4. **Secret & Artifact Hygiene:**
   - Run `git status` and inspect `git diff --cached` before committing to ensure zero `.jks`, `.keystore`, `keystore.properties`, `local.properties`, `.apk`, `.log`, or personal paths are staged.

---

## Documentation Updates

When introducing user-facing features, bug fixes, or dependency changes:
- Update [`CHANGELOG.md`](./CHANGELOG.md) under the active version section.
- Keep `ChangelogProvider.kt` and `VersionTrackingTest.kt` synchronized strictly with verified functionality.
- Update [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md) if adding or modifying third-party libraries.
