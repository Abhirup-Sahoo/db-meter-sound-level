package com.ninemoonsmusic.dbmeter.data.ads

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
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
import kotlinx.coroutines.flow.update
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
        return enableAdsFlag &&
            AdMobDiagnosticsClassifier.isWellFormedUnitId(bannerUnitId) &&
            AdMobDiagnosticsClassifier.isWellFormedUnitId(nativeUnitId)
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
 * Central lifecycle-safe Google Mobile Ads + UMP Consent coordinator with developer diagnostics.
 *
 * - Debug builds serve Google's official sample/test IDs with `"Test Ad"` indicators.
 * - Release builds serve configured production AdMob IDs from untracked `local.properties`,
 *   failing safely if any required ID is absent.
 * - Requests UMP consent before initializing SDK or loading ads; tracks privacy options state.
 * - Avoids continuous retry hammering on NO_FILL via explicit retry cooldown windows.
 * - Retains strictly `applicationContext` to eliminate `Activity` memory leaks.
 */
object AdsManager {

    private const val TAG = "AdMobDiag"
    private const val RETRY_COOLDOWN_MS = 60_000L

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

    private val initialBannerUnit = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
    private val initialNativeUnit = BuildConfig.ADMOB_NATIVE_AD_UNIT_ID
    private val initialEnabled = AdMobPolicy.isAdsEnabled()
    private val initialDiagCode = if (initialEnabled) AdDiagnosticCode.SDK_NOT_INITIALIZED else AdDiagnosticCode.ADS_DISABLED

    private val _diagnostics = MutableStateFlow(
        AdMobDiagnosticsSnapshot(
            buildTypeLabel = BuildConfig.BUILD_TYPE,
            isAdsEnabled = initialEnabled,
            isTestAdMode = AdMobPolicy.isTestAdMode(),
            isSdkInitialized = false,
            adapterStatusSummary = if (initialEnabled) "Awaiting UMP consent / MobileAds.initialize()" else "Ads disabled (no production IDs configured)",
            consentStatusLabel = "UNKNOWN",
            canRequestAds = false,
            privacyOptionsRequired = false,
            registeredTestDevicesCount = AdMobPolicy.parseTestDeviceIds().size,
            bannerDiagnostic = AdFormatDiagnostic(
                formatName = "Adaptive Banner (History)",
                requestStatus = if (initialEnabled) "Idle" else "Disabled",
                diagnosticCode = initialDiagCode,
                usingTestAdUnit = AdMobDiagnosticsClassifier.isGoogleDemoUnit(initialBannerUnit),
                adUnitSummary = AdMobDiagnosticsClassifier.redactUnitId(initialBannerUnit)
            ),
            nativeDiagnostic = AdFormatDiagnostic(
                formatName = "Native Advanced (Analytics)",
                requestStatus = if (initialEnabled) "Idle" else "Disabled",
                diagnosticCode = initialDiagCode,
                usingTestAdUnit = AdMobDiagnosticsClassifier.isGoogleDemoUnit(initialNativeUnit),
                adUnitSummary = AdMobDiagnosticsClassifier.redactUnitId(initialNativeUnit)
            ),
            accountEligibility = AccountEligibilityAssessment()
        )
    )
    val diagnostics: StateFlow<AdMobDiagnosticsSnapshot> = _diagnostics.asStateFlow()

    @Volatile
    private var cachedBannerAdView: AdView? = null

    @Volatile
    private var lastBannerWidthDp: Int = 0

    @Volatile
    private var lastBannerFailureMs: Long = 0L

    @Volatile
    private var lastNativeFailureMs: Long = 0L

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
        refreshNetworkState(appContext)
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
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    consentFlowStarted.set(false)
                    if (formError != null) {
                        Log.w(TAG, "UMP form result: ${formError.errorCode} ${formError.message}")
                    }
                    updateConsentFlags(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAdsIfConsented(appContext)
                    }
                }
            },
            { requestError ->
                consentFlowStarted.set(false)
                Log.w(TAG, "UMP consent update error: ${requestError.errorCode} ${requestError.message}")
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

    /**
     * Launches Google's on-device Ad Inspector strictly in Debug builds for request/mediation verification.
     */
    fun openAdInspector(context: Context, onClosed: (String) -> Unit = {}) {
        if (!BuildConfig.DEBUG) return
        val appContext = context.applicationContext
        refreshNetworkState(appContext)
        initializeMobileAdsIfConsented(appContext)
        _diagnostics.update { it.copy(adInspectorStatus = "Opening Ad Inspector…") }
        MobileAds.openAdInspector(appContext) { error ->
            val summary = if (error == null) {
                "Ad Inspector closed cleanly"
            } else {
                "Ad Inspector error (${error.code}): ${error.message}"
            }
            Log.i(TAG, summary)
            _diagnostics.update { it.copy(adInspectorStatus = summary) }
            onClosed(summary)
        }
    }

    private fun refreshNetworkState(appContext: Context) {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = if (active != null) cm.getNetworkCapabilities(active) else null
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        _diagnostics.update { it.copy(isNetworkConnected = online) }
    }

    private fun updateConsentFlags(consentInfo: ConsentInformation) {
        val canRequest = consentInfo.canRequestAds()
        val privacyRequired =
            consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        val consentLabel = when (consentInfo.consentStatus) {
            ConsentInformation.ConsentStatus.OBTAINED -> "OBTAINED"
            ConsentInformation.ConsentStatus.REQUIRED -> "REQUIRED"
            ConsentInformation.ConsentStatus.NOT_REQUIRED -> "NOT_REQUIRED"
            else -> "UNKNOWN"
        }
        _canRequestAds.value = canRequest
        _isPrivacyOptionsRequired.value = privacyRequired
        _diagnostics.update { snap ->
            snap.copy(
                consentStatusLabel = consentLabel,
                canRequestAds = canRequest,
                privacyOptionsRequired = privacyRequired
            )
        }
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
                MobileAds.initialize(appContext) { initStatus ->
                    sdkInitialized.set(true)
                    _isSdkReady.value = true
                    val adaptersSummary = initStatus.adapterStatusMap.entries.joinToString("; ") { (name, status) ->
                        val shortName = name.substringAfterLast('.')
                        "$shortName=${status.initializationState.name}"
                    }.ifBlank { "Initialized (no extra adapters)" }
                    Log.i(
                        TAG,
                        "MobileAds initialized. build=${BuildConfig.BUILD_TYPE} adapters=[$adaptersSummary]"
                    )
                    _diagnostics.update { snap ->
                        snap.copy(
                            isSdkInitialized = true,
                            adapterStatusSummary = adaptersSummary,
                            bannerDiagnostic = if (snap.bannerDiagnostic.diagnosticCode == AdDiagnosticCode.SDK_NOT_INITIALIZED) {
                                snap.bannerDiagnostic.copy(
                                    diagnosticCode = AdDiagnosticCode.READY,
                                    requestStatus = "Idle (SDK Ready)"
                                )
                            } else {
                                snap.bannerDiagnostic
                            },
                            nativeDiagnostic = if (snap.nativeDiagnostic.diagnosticCode == AdDiagnosticCode.SDK_NOT_INITIALIZED) {
                                snap.nativeDiagnostic.copy(
                                    diagnosticCode = AdDiagnosticCode.READY,
                                    requestStatus = "Idle (SDK Ready)"
                                )
                            } else {
                                snap.nativeDiagnostic
                            }
                        )
                    }
                }
            }.onFailure { err ->
                sdkInitializing.set(false)
                Log.e(TAG, "MobileAds.initialize failed: ${err.message}")
                _diagnostics.update { snap ->
                    snap.copy(
                        isSdkInitialized = false,
                        adapterStatusSummary = "Initialization error: ${err.message}"
                    )
                }
            }
        }
    }

    /**
     * Returns the shared cached [AdView] for the History screen without issuing duplicate requests
     * or tight retry loops when NO_FILL/account restrictions occur.
     */
    fun acquireBannerAdView(context: Context, widthDp: Int): AdView? {
        if (!isAdsEnabled() || !_canRequestAds.value) return null
        val appContext = context.applicationContext
        initializeMobileAdsIfConsented(appContext)
        val boundedWidth = widthDp.coerceIn(280, 720)

        val existing = cachedBannerAdView
        if (existing != null && lastBannerWidthDp == boundedWidth) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            val nowMs = System.currentTimeMillis()
            if (_bannerState.value is BannerAdState.Failed && (nowMs - lastBannerFailureMs) >= RETRY_COOLDOWN_MS) {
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
                    val respSummary = responseInfo?.toString()?.take(320)
                    _diagnostics.update { snap ->
                        snap.copy(
                            bannerDiagnostic = snap.bannerDiagnostic.copy(
                                requestStatus = "Loaded",
                                diagnosticCode = AdDiagnosticCode.READY,
                                loadAdErrorCode = null,
                                errorDomain = null,
                                errorMessage = null,
                                responseInfoSummary = respSummary,
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    lastBannerFailureMs = System.currentTimeMillis()
                    val code = AdMobDiagnosticsClassifier.classifyLoadAdError(
                        errorCode = error.code,
                        consentGranted = _canRequestAds.value,
                        sdkInitialized = sdkInitialized.get(),
                        errorMessage = error.message
                    )
                    Log.w(
                        TAG,
                        "Banner failed: code=${error.code} (${code.label}) domain=${error.domain} msg=${error.message}"
                    )
                    _bannerState.value = BannerAdState.Failed("Banner ad unavailable (${error.code})")
                    _diagnostics.update { snap ->
                        snap.copy(
                            bannerDiagnostic = snap.bannerDiagnostic.copy(
                                requestStatus = "Failed",
                                diagnosticCode = code,
                                loadAdErrorCode = error.code,
                                errorDomain = error.domain,
                                errorMessage = error.message,
                                responseInfoSummary = error.responseInfo?.toString()?.take(320),
                                updatedAtMs = lastBannerFailureMs
                            )
                        )
                    }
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
        _diagnostics.update { snap ->
            snap.copy(
                bannerDiagnostic = snap.bannerDiagnostic.copy(
                    requestStatus = "Loading",
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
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
        val nowMs = System.currentTimeMillis()
        when (_nativeState.value) {
            is NativeAdState.Loading, is NativeAdState.Loaded -> return
            is NativeAdState.Failed -> if ((nowMs - lastNativeFailureMs) < RETRY_COOLDOWN_MS) return
            else -> Unit
        }

        _nativeState.value = NativeAdState.Loading
        _diagnostics.update { snap ->
            snap.copy(
                nativeDiagnostic = snap.nativeDiagnostic.copy(
                    requestStatus = "Loading",
                    updatedAtMs = nowMs
                )
            )
        }

        scope.launch {
            val request = AdRequest.Builder().build()
            withContext(Dispatchers.Main) {
                val loader = AdLoader.Builder(appContext, BuildConfig.ADMOB_NATIVE_AD_UNIT_ID)
                    .forNativeAd { ad ->
                        val previous = activeNativeAd
                        activeNativeAd = ad
                        previous?.destroy()
                        _nativeState.value = NativeAdState.Loaded(ad)
                        _diagnostics.update { snap ->
                            snap.copy(
                                nativeDiagnostic = snap.nativeDiagnostic.copy(
                                    requestStatus = "Loaded",
                                    diagnosticCode = AdDiagnosticCode.READY,
                                    loadAdErrorCode = null,
                                    errorDomain = null,
                                    errorMessage = null,
                                    responseInfoSummary = ad.responseInfo?.toString()?.take(320),
                                    updatedAtMs = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                    .withAdListener(object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            lastNativeFailureMs = System.currentTimeMillis()
                            val code = AdMobDiagnosticsClassifier.classifyLoadAdError(
                                errorCode = error.code,
                                consentGranted = _canRequestAds.value,
                                sdkInitialized = sdkInitialized.get(),
                                errorMessage = error.message
                            )
                            Log.w(
                                TAG,
                                "Native failed: code=${error.code} (${code.label}) domain=${error.domain} msg=${error.message}."
                            )
                            _nativeState.value = NativeAdState.Failed("Native ad unavailable (${error.code})")
                            _diagnostics.update { snap ->
                                snap.copy(
                                    nativeDiagnostic = snap.nativeDiagnostic.copy(
                                        requestStatus = "Failed",
                                        diagnosticCode = code,
                                        loadAdErrorCode = error.code,
                                        errorDomain = error.domain,
                                        errorMessage = error.message,
                                        responseInfoSummary = error.responseInfo?.toString()?.take(320),
                                        updatedAtMs = lastNativeFailureMs
                                    )
                                )
                            }
                        }
                    })
                    .withNativeAdOptions(
                        NativeAdOptions.Builder()
                            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                            .build()
                    )
                    .build()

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
