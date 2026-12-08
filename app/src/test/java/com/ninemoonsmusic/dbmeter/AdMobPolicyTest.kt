package com.ninemoonsmusic.dbmeter

import com.google.android.gms.ads.AdRequest
import com.ninemoonsmusic.dbmeter.data.ads.AccountEligibilityAssessment
import com.ninemoonsmusic.dbmeter.data.ads.AdDiagnosticCode
import com.ninemoonsmusic.dbmeter.data.ads.AdMobDiagnosticsClassifier
import com.ninemoonsmusic.dbmeter.data.ads.AdMobPolicy
import org.junit.Assert.*
import org.junit.Test

/**
 * Verifies AdMob build separation (Debug test units vs Release production units),
 * test-mode badge gating, and registered physical test-device ID parsing.
 */
class AdMobPolicyTest {

    private fun isGoogleDemoAdUnit(adUnitId: String): Boolean =
        adUnitId.startsWith("ca-app-pub-3940256099942544")

    @Test
    fun releaseBuild_enablesProductionAdsWithoutTestModeOrDemoUnits() {
        val bannerId = "ca-app-pub-0000000000000000/1111111111"
        val nativeId = "ca-app-pub-0000000000000000/2222222222"

        assertTrue(
            AdMobPolicy.isAdsEnabled(
                enableAdsFlag = true,
                bannerUnitId = bannerId,
                nativeUnitId = nativeId
            )
        )
        assertFalse(
            AdMobPolicy.isTestAdMode(
                isDebugBuild = false,
                isTestModeFlag = false
            )
        )
        assertFalse(isGoogleDemoAdUnit(bannerId))
        assertFalse(isGoogleDemoAdUnit(nativeId))
    }

    @Test
    fun debugBuild_strictlyUsesOfficialGoogleDemoUnitsAndTestMode() {
        val debugBanner = "ca-app-pub-3940256099942544/6300978111"
        val debugNative = "ca-app-pub-3940256099942544/2247696110"

        assertTrue(isGoogleDemoAdUnit(debugBanner))
        assertTrue(isGoogleDemoAdUnit(debugNative))
        assertTrue(AdMobPolicy.isAdsEnabled(true, debugBanner, debugNative))
        assertTrue(AdMobPolicy.isTestAdMode(isDebugBuild = true, isTestModeFlag = true))
    }

    @Test
    fun benchmarkOrDisabledBuild_disablesAdsSafely() {
        assertFalse(
            AdMobPolicy.isAdsEnabled(
                enableAdsFlag = false,
                bannerUnitId = "",
                nativeUnitId = ""
            )
        )
    }

    @Test
    fun parseTestDeviceIds_supportsPhysicalTestDevicesInReleaseAndEmulatorInDebug() {
        val releaseIds = AdMobPolicy.parseTestDeviceIds(
            configuredCsv = " ABCDEF0123456789ABCDEF0123456789 , 11223344556677889900AABBCCDDEEFF ",
            includeEmulatorDevice = false
        )
        assertEquals(
            listOf("ABCDEF0123456789ABCDEF0123456789", "11223344556677889900AABBCCDDEEFF"),
            releaseIds
        )

        val debugIds = AdMobPolicy.parseTestDeviceIds(
            configuredCsv = "",
            includeEmulatorDevice = true
        )
        assertEquals(listOf(AdRequest.DEVICE_ID_EMULATOR), debugIds)
    }

    @Test
    fun missingOrMalformedAdUnits_failSafelyAndAreRejected() {
        assertFalse(
            AdMobPolicy.isAdsEnabled(
                enableAdsFlag = true,
                bannerUnitId = "",
                nativeUnitId = "ca-app-pub-0000000000000000/2222222222"
            )
        )
        assertFalse(
            AdMobPolicy.isAdsEnabled(
                enableAdsFlag = true,
                bannerUnitId = "invalid-unit",
                nativeUnitId = "ca-app-pub-0000000000000000/2222222222"
            )
        )
        assertTrue(AdMobDiagnosticsClassifier.isWellFormedUnitId("ca-app-pub-0000000000000000/1111111111"))
        assertEquals("ca-app-pub-****/111111", AdMobDiagnosticsClassifier.redactUnitId("ca-app-pub-0000000000000000/1111111111"))
    }

    @Test
    fun diagnosticsClassifier_mapsActualSdkErrorCodesAndConsentSeparatelyFromAccountBlockers() {
        assertEquals(
            AdDiagnosticCode.CONSENT_REQUIRED,
            AdMobDiagnosticsClassifier.classifyLoadAdError(
                errorCode = AdRequest.ERROR_CODE_NO_FILL,
                consentGranted = false,
                sdkInitialized = true
            )
        )
        assertEquals(
            AdDiagnosticCode.SDK_NOT_INITIALIZED,
            AdMobDiagnosticsClassifier.classifyLoadAdError(
                errorCode = AdRequest.ERROR_CODE_NO_FILL,
                consentGranted = true,
                sdkInitialized = false
            )
        )
        assertEquals(
            AdDiagnosticCode.NO_FILL,
            AdMobDiagnosticsClassifier.classifyLoadAdError(
                errorCode = AdRequest.ERROR_CODE_NO_FILL,
                consentGranted = true,
                sdkInitialized = true
            )
        )
        assertEquals(
            AdDiagnosticCode.NETWORK_ERROR,
            AdMobDiagnosticsClassifier.classifyLoadAdError(
                errorCode = AdRequest.ERROR_CODE_NETWORK_ERROR,
                consentGranted = true,
                sdkInitialized = true
            )
        )
        assertEquals(
            AdDiagnosticCode.INVALID_AD_UNIT,
            AdMobDiagnosticsClassifier.classifyLoadAdError(
                errorCode = AdRequest.ERROR_CODE_INVALID_REQUEST,
                consentGranted = true,
                sdkInitialized = true
            )
        )
        assertEquals(
            AdDiagnosticCode.APP_NOT_APPROVED,
            AdMobDiagnosticsClassifier.classifyLoadAdError(
                errorCode = AdRequest.ERROR_CODE_NO_FILL,
                consentGranted = true,
                sdkInitialized = true,
                errorMessage = "Account not approved yet."
            )
        )

        val account = AccountEligibilityAssessment()
        assertEquals("Uptodown", account.preferredDistributionStore)
        assertFalse(account.isPreferredStoreAdMobSupported)
        assertTrue(account.recordedBlockers.contains(AdDiagnosticCode.LIMITED_AD_SERVING))
        assertTrue(account.recordedBlockers.contains(AdDiagnosticCode.PAYMENT_SETUP_INCOMPLETE))
        assertTrue(account.recordedBlockers.contains(AdDiagnosticCode.APP_NOT_APPROVED))
    }
}
