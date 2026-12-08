package com.ninemoonsmusic.dbmeter.data.ads

import com.google.android.gms.ads.AdRequest

enum class AdDiagnosticCode(val label: String, val isAccountRestriction: Boolean = false) {
    READY("Ready / Loaded", isAccountRestriction = false),
    ADS_DISABLED("Ads Disabled (Missing Config)", isAccountRestriction = false),
    SDK_NOT_INITIALIZED("SDK Not Initialized", isAccountRestriction = false),
    INVALID_AD_UNIT("Invalid Ad Unit / Request", isAccountRestriction = false),
    NO_FILL("No Ad Inventory Fill (Code 3)", isAccountRestriction = false),
    NETWORK_ERROR("Network Error (Code 2)", isAccountRestriction = false),
    CONSENT_REQUIRED("UMP Consent Required", isAccountRestriction = false),
    APP_NOT_APPROVED("App Requires AdMob Review", isAccountRestriction = true),
    LIMITED_AD_SERVING("Limited Ad Serving (No Supported Store Linked)", isAccountRestriction = true),
    PAYMENT_SETUP_INCOMPLETE("AdMob Payment Setup Incomplete", isAccountRestriction = true)
}

data class AdFormatDiagnostic(
    val formatName: String,
    val requestStatus: String,
    val diagnosticCode: AdDiagnosticCode,
    val usingTestAdUnit: Boolean,
    val adUnitSummary: String,
    val loadAdErrorCode: Int? = null,
    val errorDomain: String? = null,
    val errorMessage: String? = null,
    val responseInfoSummary: String? = null,
    val updatedAtMs: Long = 0L
)

data class AccountEligibilityAssessment(
    val preferredDistributionStore: String = "Uptodown",
    val isPreferredStoreAdMobSupported: Boolean = false,
    val supportedStores: List<String> = listOf(
        "Google Play",
        "Amazon Appstore",
        "OPPO App Market",
        "Samsung Galaxy Store",
        "VIVO App Store",
        "Xiaomi GetApps"
    ),
    val recordedBlockers: List<AdDiagnosticCode> = listOf(
        AdDiagnosticCode.PAYMENT_SETUP_INCOMPLETE,
        AdDiagnosticCode.APP_NOT_APPROVED,
        AdDiagnosticCode.LIMITED_AD_SERVING
    ),
    val note: String = "Account/dashboard status reflects manual AdMob Console verification: " +
        "Uptodown is not an AdMob-supported app store for store-link approval, so AdMob limits " +
        "production serving independently of client SDK configuration."
)

data class AdMobDiagnosticsSnapshot(
    val buildTypeLabel: String,
    val isAdsEnabled: Boolean,
    val isTestAdMode: Boolean,
    val isSdkInitialized: Boolean,
    val adapterStatusSummary: String,
    val consentStatusLabel: String,
    val canRequestAds: Boolean,
    val privacyOptionsRequired: Boolean,
    val registeredTestDevicesCount: Int,
    val bannerDiagnostic: AdFormatDiagnostic,
    val nativeDiagnostic: AdFormatDiagnostic,
    val accountEligibility: AccountEligibilityAssessment
)

object AdMobDiagnosticsClassifier {

    private val GOOGLE_DEMO_PREFIX = "ca-app-pub-3940256099942544/"
    private val VALID_UNIT_REGEX = Regex("^ca-app-pub-\\d{16}/\\d{10}$")

    fun isGoogleDemoUnit(adUnitId: String): Boolean = adUnitId.startsWith(GOOGLE_DEMO_PREFIX)

    fun isWellFormedUnitId(adUnitId: String): Boolean = VALID_UNIT_REGEX.matches(adUnitId.trim())

    fun redactUnitId(adUnitId: String): String {
        val trimmed = adUnitId.trim()
        if (trimmed.isEmpty()) return "(not configured)"
        if (isGoogleDemoUnit(trimmed)) return trimmed
        val suffix = trimmed.takeLast(6)
        return "ca-app-pub-****/$suffix"
    }

    /**
     * Classifies a real Google Mobile Ads `LoadAdError` into an explicit SDK/server diagnostic category.
     * Only reports `APP_NOT_APPROVED` when Google's actual response message explicitly states so.
     */
    fun classifyLoadAdError(
        errorCode: Int,
        consentGranted: Boolean,
        sdkInitialized: Boolean,
        errorMessage: String? = null
    ): AdDiagnosticCode {
        if (!consentGranted) return AdDiagnosticCode.CONSENT_REQUIRED
        if (!sdkInitialized) return AdDiagnosticCode.SDK_NOT_INITIALIZED
        if (errorMessage != null && errorMessage.contains("Account not approved", ignoreCase = true)) {
            return AdDiagnosticCode.APP_NOT_APPROVED
        }
        return when (errorCode) {
            AdRequest.ERROR_CODE_INVALID_REQUEST,
            AdRequest.ERROR_CODE_APP_ID_MISSING -> AdDiagnosticCode.INVALID_AD_UNIT
            AdRequest.ERROR_CODE_NETWORK_ERROR -> AdDiagnosticCode.NETWORK_ERROR
            AdRequest.ERROR_CODE_NO_FILL,
            AdRequest.ERROR_CODE_MEDIATION_NO_FILL -> AdDiagnosticCode.NO_FILL
            else -> AdDiagnosticCode.NO_FILL
        }
    }
}
