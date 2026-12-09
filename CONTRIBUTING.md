# Contributing to dB Meter – Sound Level

Thank you for contributing to **dB Meter – Sound Level** (`com.ninemoonsmusic.dbmeter`). Please review these repository conventions before opening pull requests or pushing commits.

---

## Repository Hygiene

Never commit machine-specific configuration, signing artifacts, API credentials, private monetization configuration, build outputs, or binary release files.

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

1. Confirm Kotlin formatting, Compose stability, and Android resource hygiene across affected files.
2. Verify unit tests cover any modified logic without regressions.
3. Verify that audio processing remains off the main thread and microphone data stays in memory only.
4. **Secret & Artifact Hygiene:**
   - Run `git status` and inspect `git diff --cached` before committing to ensure zero `.jks`, `.keystore`, `keystore.properties`, `local.properties`, `.apk`, `.log`, or personal paths are staged.

---

## Documentation Updates

When introducing user-facing features, bug fixes, or dependency changes:
- Update [`CHANGELOG.md`](./CHANGELOG.md) under the active version section.
- Keep `ChangelogProvider.kt` and `VersionTrackingTest.kt` synchronized strictly with verified functionality.
- Update [`THIRD_PARTY_LICENSES.md`](./THIRD_PARTY_LICENSES.md) if adding or modifying third-party libraries.
