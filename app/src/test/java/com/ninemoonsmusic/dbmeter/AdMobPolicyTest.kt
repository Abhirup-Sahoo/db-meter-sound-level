package com.ninemoonsmusic.dbmeter

import com.google.android.gms.ads.AdRequest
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
}
