package com.ninemoonsmusic.dbmeter.data.ads

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.ninemoonsmusic.dbmeter.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

sealed interface BannerAdState {
    data object Disabled : BannerAdState
    data object Idle : BannerAdState
    data object Loading : BannerAdState
    data object Loaded : BannerAdState
    data class Failed(val message: String) : BannerAdState
}

sealed interface NativeAdState {
    data object Disabled : NativeAdState
    data object Idle : NativeAdState
    data object Loading : NativeAdState
    data class Loaded(val nativeAd: NativeAd) : NativeAdState
    data class Failed(val message: String) : NativeAdState
}

/**
 * Pure policy helper testable on JVM without Android runtime dependencies.
 *
 * Guarantees strict separation between Debug (Google demo/test IDs only)
 * and Release (supplied production IDs only), plus AdMob test-device resolution.
 */
object AdMobPolicy {
    fun isAdsEnabled(
        enableAdsFlag: Boolean = BuildConfig.ENABLE_ADS,
        bannerUnitId: String = BuildConfig.ADMOB_BANNER_AD_UNIT_ID,
        nativeUnitId: String = BuildConfig.ADMOB_NATIVE_AD_UNIT_ID
    ): Boolean {
        return enableAdsFlag && bannerUnitId.isNotBlank() && nativeUnitId.isNotBlank()
    }

    fun isTestAdMode(
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        isTestModeFlag: Boolean = BuildConfig.IS_TEST_AD_MODE
    ): Boolean {
        return isDebugBuild && isTestModeFlag
    }

    fun parseTestDeviceIds(
        configuredCsv: String = BuildConfig.ADMOB_TEST_DEVICE_IDS,
        includeEmulatorDevice: Boolean = isTestAdMode()
    ): List<String> {
        val result = linkedSetOf<String>()
        if (includeEmulatorDevice) {
            result += AdRequest.DEVICE_ID_EMULATOR
        }
        configuredCsv.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { result += it }
        return result.toList()
    }
}

/**
 * Central lifecycle-safe Google Mobile Ads + UMP Consent coordinator.
 *
 * - Debug builds serve Google's official sample/test IDs with `"Test Ad"` indicators.
 * - Release builds serve configured production AdMob IDs without test badges, while still honoring
 *   registered physical test device hashes (`RequestConfiguration.setTestDeviceIds`).
 * - Requests UMP consent before initializing SDK or loading ads; tracks privacy options requirement.
 * - Retains strictly `applicationContext` to eliminate `Activity` memory leaks.
 */
object AdsManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sdkInitialized = AtomicBoolean(false)
    private val sdkInitializing = AtomicBoolean(false)
    private val consentFlowStarted = AtomicBoolean(false)

    private val _isSdkReady = MutableStateFlow(false)
    val isSdkReady: StateFlow<Boolean> = _isSdkReady.asStateFlow()

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    private val _bannerState = MutableStateFlow<BannerAdState>(
        if (AdMobPolicy.isAdsEnabled()) BannerAdState.Idle else BannerAdState.Disabled
    )
    val bannerState: StateFlow<BannerAdState> = _bannerState.asStateFlow()

    private val _nativeState = MutableStateFlow<NativeAdState>(
        if (AdMobPolicy.isAdsEnabled()) NativeAdState.Idle else NativeAdState.Disabled
    )
    val nativeState: StateFlow<NativeAdState> = _nativeState.asStateFlow()

    @Volatile
    private var cachedBannerAdView: AdView? = null

    @Volatile
    private var lastBannerWidthDp: Int = 0

    @Volatile
    private var activeNativeAd: NativeAd? = null

    fun isAdsEnabled(): Boolean = AdMobPolicy.isAdsEnabled()

    fun isTestAdMode(): Boolean = AdMobPolicy.isTestAdMode()

    /**
     * Runs Google UMP consent verification with [activity] (never retains the Activity reference),
     * then initializes MobileAds off the main thread once `canRequestAds` becomes true.
     */
    fun requestConsentAndInitialize(activity: Activity) {
        if (!isAdsEnabled()) return
        val appContext = activity.applicationContext
        val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
        updateConsentFlags(consentInfo)

        if (consentInfo.canRequestAds()) {
            initializeMobileAdsIfConsented(appContext)
        }

        if (!consentFlowStarted.compareAndSet(false, true)) return

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (activity.isFinishing || activity.isDestroyed) {
                    consentFlowStarted.set(false)
                    return@requestConsentInfoUpdate
                }
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    consentFlowStarted.set(false)
                    updateConsentFlags(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAdsIfConsented(appContext)
                    }
                }
            },
            {
                consentFlowStarted.set(false)
                updateConsentFlags(consentInfo)
                if (consentInfo.canRequestAds()) {
                    initializeMobileAdsIfConsented(appContext)
                }
            }
        )
    }

    /** Presents the UMP Privacy Options form when triggered by user action in Privacy/Settings. */
    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit = {}) {
        val appContext = activity.applicationContext
        val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            updateConsentFlags(consentInfo)
            if (consentInfo.canRequestAds()) {
                initializeMobileAdsIfConsented(appContext)
            }
            onDismissed()
        }
    }

    private fun updateConsentFlags(consentInfo: ConsentInformation) {
        _canRequestAds.value = consentInfo.canRequestAds()
        _isPrivacyOptionsRequired.value =
            consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun initializeMobileAdsIfConsented(appContext: Context) {
        if (!isAdsEnabled() || !_canRequestAds.value) return
        if (sdkInitialized.get() || !sdkInitializing.compareAndSet(false, true)) return

        scope.launch {
            runCatching {
                val testIds = AdMobPolicy.parseTestDeviceIds()
                if (testIds.isNotEmpty()) {
                    val requestConfig = RequestConfiguration.Builder()
                        .setTestDeviceIds(testIds)
                        .build()
                    MobileAds.setRequestConfiguration(requestConfig)
                }
                MobileAds.initialize(appContext) {
                    sdkInitialized.set(true)
                    _isSdkReady.value = true
                }
            }.onFailure {
                sdkInitializing.set(false)
            }
        }
    }

    /**
     * Returns the shared cached [AdView] for the History screen without issuing duplicate requests
     * when UMP consent permits requesting ads; returns null when disabled or consent not yet granted.
     */
    fun acquireBannerAdView(context: Context, widthDp: Int): AdView? {
        if (!isAdsEnabled() || !_canRequestAds.value) return null
        val appContext = context.applicationContext
        initializeMobileAdsIfConsented(appContext)
        val boundedWidth = widthDp.coerceIn(280, 720)

        val existing = cachedBannerAdView
        if (existing != null && lastBannerWidthDp == boundedWidth) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            if (_bannerState.value is BannerAdState.Failed) {
                requestBannerLoad(existing)
            }
            return existing
        }

        existing?.let { old ->
            (old.parent as? ViewGroup)?.removeView(old)
            old.destroy()
        }

        val adView = AdView(appContext).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(appContext, boundedWidth))
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    _bannerState.value = BannerAdState.Loaded
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    _bannerState.value = BannerAdState.Failed("Banner ad unavailable (${error.code})")
                }
            }
        }

        cachedBannerAdView = adView
        lastBannerWidthDp = boundedWidth
        requestBannerLoad(adView)
        return adView
    }

    private fun requestBannerLoad(adView: AdView) {
        if (_bannerState.value is BannerAdState.Loading || !_canRequestAds.value) return
        _bannerState.value = BannerAdState.Loading
        scope.launch {
            val request = AdRequest.Builder().build()
            withContext(Dispatchers.Main) {
                if (cachedBannerAdView === adView) {
                    adView.loadAd(request)
                }
            }
        }
    }

    fun loadNativeAdIfNeeded(context: Context) {
        if (!isAdsEnabled() || !_canRequestAds.value) return
        val appContext = context.applicationContext
        initializeMobileAdsIfConsented(appContext)
        when (_nativeState.value) {
            is NativeAdState.Loading, is NativeAdState.Loaded -> return
            else -> Unit
        }

        _nativeState.value = NativeAdState.Loading
        scope.launch {
            val request = AdRequest.Builder().build()
            val loader = AdLoader.Builder(appContext, BuildConfig.ADMOB_NATIVE_AD_UNIT_ID)
                .forNativeAd { ad ->
                    val previous = activeNativeAd
                    activeNativeAd = ad
                    previous?.destroy()
                    _nativeState.value = NativeAdState.Loaded(ad)
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        _nativeState.value = NativeAdState.Failed("Native ad unavailable (${error.code})")
                    }
                })
                .withNativeAdOptions(
                    NativeAdOptions.Builder()
                        .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                        .build()
                )
                .build()

            withContext(Dispatchers.Main) {
                loader.loadAd(request)
            }
        }
    }

    fun pauseBanner() {
        cachedBannerAdView?.pause()
    }

    fun resumeBanner() {
        cachedBannerAdView?.resume()
    }

    fun releaseAll() {
        cachedBannerAdView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
        }
        cachedBannerAdView = null
        lastBannerWidthDp = 0
        if (isAdsEnabled()) {
            _bannerState.value = BannerAdState.Idle
        }

        activeNativeAd?.destroy()
        activeNativeAd = null
        if (isAdsEnabled()) {
            _nativeState.value = NativeAdState.Idle
        }
    }
}
