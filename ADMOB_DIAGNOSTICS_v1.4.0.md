# AdMob & UMP Diagnostics Report (`v1.4.0` Build 18)

**Package:** `com.ninemoonsmusic.dbmeter`  
**Google Mobile Ads SDK:** `com.google.android.gms:play-services-ads:23.6.0`  
**Google UMP SDK:** `com.google.android.ump:user-messaging-platform:3.1.0`  
**Preferred Store:** `Uptodown` (preserved; no automated store submissions performed)

---

## 1. Build Separation & Configuration Audit

| Configuration | `debug` (`com.ninemoonsmusic.dbmeter.debug`) | `release` (`com.ninemoonsmusic.dbmeter`) |
| :--- | :--- | :--- |
| **App ID Source** | `app/src/debug/AndroidManifest.xml` (`ca-app-pub-3940256099942544~3347511713`) | `app/src/release/AndroidManifest.xml` (`${ADMOB_APP_ID}` from untracked `local.properties`) |
| **Banner Unit (History)** | Google Official Demo Adaptive Banner (`.../6300978111`) | Injected from `local.properties` `ADMOB_BANNER_AD_UNIT_ID` (`ca-app-pub-****/227832`) |
| **Native Unit (Analytics)** | Google Official Demo Native Advanced (`.../2247696110`) | Injected from `local.properties` `ADMOB_NATIVE_AD_UNIT_ID` (`ca-app-pub-****/390357`) |
| **Test Badges & Mode** | `ENABLE_TEST_ADS = true`, `IS_TEST_AD_MODE = true` (`"Test Ad"` shown) | `ENABLE_TEST_ADS = false`, `IS_TEST_AD_MODE = false` (honors `ADMOB_TEST_DEVICE_IDS` if registered) |
| **Live Meter / Settings / Calibration / About / News** | Strictly **0 ads** (`ENABLE_ADS` placements limited to History & Analytics) | Strictly **0 ads** |
| **Interstitial / Rewarded / App-Open** | Not implemented (`0` present) | Not implemented (`0` present) |
| **Missing Production ID Fail-Safe** | N/A | `ENABLE_ADS = false`, `0.dp` collapse |

---

## 2. Live Runtime Observations (`Pixel_10a`, Android 17 API 37 Emulator)

### Debug Build (`app-debug.apk`)
- **SDK Initialization:** `MobileAds initialized. build=debug adapters=[MobileAds=READY]`
- **History Banner:** Official Google `468x60 test ad` (`"Nice job! This is a 468x60 test ad."`) loaded and rendered cleanly inside `HistoryBannerAdCard` after fixing the 1dp preloader constraint via a zero-height unconstrained adaptive measure layout (`layout(placeable.width, 0)`).
- **Analytics Native Advanced:** Google's built-in on-device **AdMob native ad validator** popped a green verified banner: `"No implementation issues found"`, confirming valid `NativeAdView`, `MediaView`, Headline/Body/CTA/Icon binding, and Ad attribution.

### Release Build (`app-release.apk` with Production IDs)
Live logcat output captured from `AdMobDiag` on Release cold launch & History/Analytics navigation:
1. **UMP Consent Check Result:**  
   `UMP consent update error: 3 Publisher misconfiguration: Failed to read publisher's account configuration; no form(s) configured for the input app ID.`  
   - *Diagnosis:* No European/privacy message form is currently published for this App ID in Google AdMob Console -> Privacy & messaging. Because UMP still permits non-consent-blocked regions (`canRequestAds = true`), `MobileAds.initialize` still executes safely rather than deadlocking the SDK.
2. **SDK Initialization:**  
   `MobileAds initialized. build=release adapters=[MobileAds=READY] accountRestriction=Uptodown (Limited Serving)`
3. **Production History Banner Request:**  
   `Banner failed: code=3 domain=com.google.android.gms.ads msg=Account not approved yet. <https://support.google.com/admob/answer/9905175#1>` -> classified as `APP_NOT_APPROVED` cleanly with container collapsed (`0.dp`).
4. **Production Analytics Native Request:**  
   `Native failed: code=3 domain=com.google.android.gms.ads msg=Account not approved yet. <https://support.google.com/admob/answer/9905175#1>` -> classified as `APP_NOT_APPROVED` cleanly with container collapsed (`0.dp`).

---

## 3. Root Cause Distinction: Client SDK vs. Account & Store Eligibility

**Client SDK / Manifest / UI Integration Status:** **HEALTHY (Verified)**  
- Manifest metadata, UMP invocation, background initialization, native asset binding, adaptive banner sizing, 60s retry backoff, and `0.dp` collapse are all verified working cleanly.

**External Account / Store Policy Blockers (Cannot be fixed in Kotlin code):**
1. **`APP_NOT_APPROVED` / `PAYMENT_SETUP_INCOMPLETE`:** AdMob Console requires publisher payment details/identity verification and app readiness review completion before serving paid inventory.
2. **`LIMITED_AD_SERVING` (Unsupported Store Selection):** AdMob's app-readiness store linking currently supports **Google Play, Amazon Appstore, OPPO App Market, Samsung Galaxy Store, VIVO App Store, and Xiaomi GetApps**. **Uptodown** is not in Google's supported store list, so apps distributed exclusively via Uptodown remain under limited/unapproved ad serving.
3. **UMP Form Missing:** Publish a GDPR/Privacy consent message under **AdMob Console -> Privacy & messaging** for this App ID so European/UK EEA users receive full UMP consent prompts.

---

## 4. Developer-Only Diagnostics Screen

Added `AdMobDiagnosticsScreen.kt` (compiled and routed strictly under `if (BuildConfig.DEBUG)` — **never exposed in Release builds**). Records live SDK init state, adapters, UMP consent status, privacy-options requirement, test-device count, Banner/Native `LoadAdError` code/domain/message/`ResponseInfo`, masked ad unit suffix, and separate Account/Store eligibility documentation.
