package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.update.ApkDownloadAndVerifier
import com.ninemoonsmusic.dbmeter.data.update.ApkPrepareResult
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateService
import com.ninemoonsmusic.dbmeter.data.update.DownloadPhase
import com.ninemoonsmusic.dbmeter.data.update.PackageMetadataReader
import com.ninemoonsmusic.dbmeter.data.update.UpdateCheckResult
import com.ninemoonsmusic.dbmeter.data.update.UpdateEligibility
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure JVM-testable guard ensuring only one active download runs per release
 * and preventing stale or out-of-order emissions from decreasing UI progress.
 */
class DownloadSessionCoordinator {
    private val active = AtomicBoolean(false)
    private val sessionSeq = AtomicLong(0L)
    @Volatile
    private var activeReleaseKey: String? = null
    @Volatile
    private var highestProgressInSession: Int = 0

    fun tryStart(releaseKey: String): Long? {
        if (!active.compareAndSet(false, true)) return null
        val id = sessionSeq.incrementAndGet()
        activeReleaseKey = releaseKey
        highestProgressInSession = 0
        return id
    }

    fun acceptProgress(sessionId: Long, candidatePercent: Int): Int? {
        if (!active.get() || sessionId != sessionSeq.get()) return null
        val clamped = maxOf(highestProgressInSession, candidatePercent.coerceIn(0, 100))
        highestProgressInSession = clamped
        return clamped
    }

    fun finish(sessionId: Long) {
        if (sessionId == sessionSeq.get()) {
            activeReleaseKey = null
            active.set(false)
        }
    }

    fun isDownloading(): Boolean = active.get()
    fun currentReleaseKey(): String? = activeReleaseKey
}

data class UpdateUiState(
    val isPrefsLoaded: Boolean = false,
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgressPercent: Int = 0,
    val downloadPhase: DownloadPhase = DownloadPhase.IDLE,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val isDownloadIndeterminate: Boolean = false,
    val downloadSpeedBytesPerSec: Long = 0L,
    val verificationStatus: String? = null,
    val updateAvailable: AppUpdateInfo? = null,
    val showUpdateDialog: Boolean = false,
    val statusMessage: String? = null,
    val shouldShowWhatsNew: Boolean = false
)

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = UserPreferencesRepository(application)
    private val updateService = AppUpdateService(allowLocalhostHttp = false)
    private val apkVerifier = ApkDownloadAndVerifier(allowLocalhostHttp = false)
    private val checkMutex = Mutex()
    private val downloadCoordinator = DownloadSessionCoordinator()
    private var activeDownloadJob: Job? = null

    private val installedMetadata = PackageMetadataReader.readInstalledMetadata(application)

    private val _uiState = MutableStateFlow(
        UpdateUiState(
            installedVersionName = installedMetadata.versionName,
            installedVersionCode = installedMetadata.versionCode
        )
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    val preferences = preferencesRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var hasAutoChecked = false
    private var hasMigratedLegacyUrl = false

    init {
        viewModelScope.launch {
            if (!hasMigratedLegacyUrl) {
                hasMigratedLegacyUrl = true
                preferencesRepository.clearLegacyUpdateSourceUrl()
            }
            val currentBuildCode = installedMetadata.versionCode.toInt()
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                val isNewVersion = prefs.lastAcknowledgedVersionCode < currentBuildCode
                _uiState.update { state ->
                    state.copy(
                        isPrefsLoaded = true,
                        shouldShowWhatsNew = if (!state.isPrefsLoaded) isNewVersion else (state.shouldShowWhatsNew || isNewVersion)
                    )
                }

                if (prefs.autoCheckUpdates && !hasAutoChecked) {
                    hasAutoChecked = true
                    checkForUpdates(manual = false)
                }
            }
        }
    }

    /**
     * Checks the fixed authoritative GitHub Releases API against the live PackageManager build.
     */
    fun checkForUpdates(manual: Boolean = true) {
        if (_uiState.value.isChecking || downloadCoordinator.isDownloading()) return

        viewModelScope.launch {
            if (!checkMutex.tryLock()) return@launch
            try {
                val installed = PackageMetadataReader.readInstalledMetadata(getApplication())
                _uiState.update {
                    it.copy(
                        installedVersionName = installed.versionName,
                        installedVersionCode = installed.versionCode,
                        isChecking = true,
                        statusMessage = if (manual) "Checking GitHub releases..." else it.statusMessage
                    )
                }

                val result = updateService.checkForUpdates(
                    urlStr = AppUpdateService.AUTHORITATIVE_RELEASES_URL,
                    currentVersionCode = installed.versionCode.toInt(),
                    currentVersionName = installed.versionName,
                    releaseChannel = BuildConfig.RELEASE_CHANNEL
                )

                val now = System.currentTimeMillis()
                val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                val dateStr = dateFormat.format(Date(now))

                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val eligibility = AppUpdateInfo.evaluateEligibility(
                            installed.versionCode,
                            result.updateInfo.versionCode.toLong()
                        )
                        if (eligibility == UpdateEligibility.UPDATE_AVAILABLE) {
                            val statusText = "Update available: v${result.updateInfo.versionName} ($dateStr)"
                            preferencesRepository.updateLastUpdateCheck(now, statusText)
                            _uiState.update {
                                it.copy(
                                    isChecking = false,
                                    updateAvailable = result.updateInfo,
                                    showUpdateDialog = true,
                                    verificationStatus = null,
                                    downloadPhase = DownloadPhase.IDLE,
                                    downloadProgressPercent = 0,
                                    statusMessage = statusText
                                )
                            }
                        } else {
                            val statusText = "Up to date • v${installed.versionName} ($dateStr)"
                            preferencesRepository.updateLastUpdateCheck(now, statusText)
                            _uiState.update {
                                it.copy(
                                    isChecking = false,
                                    updateAvailable = null,
                                    showUpdateDialog = false,
                                    statusMessage = if (manual) "You're up to date (v${installed.versionName})." else statusText
                                )
                            }
                        }
                    }
                    is UpdateCheckResult.UpToDate -> {
                        val statusText = "Up to date • v${installed.versionName} ($dateStr)"
                        preferencesRepository.updateLastUpdateCheck(now, statusText)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = null,
                                showUpdateDialog = false,
                                statusMessage = if (manual) "You're up to date (v${installed.versionName})." else statusText
                            )
                        }
                    }
                    is UpdateCheckResult.NoUpdateAvailable -> {
                        val statusText = "No update available ($dateStr)"
                        preferencesRepository.updateLastUpdateCheck(now, statusText)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = null,
                                showUpdateDialog = false,
                                statusMessage = if (manual) "No update available right now." else statusText
                            )
                        }
                    }
                    is UpdateCheckResult.Error -> {
                        val statusText = "Update check: ${result.message} ($dateStr)"
                        preferencesRepository.updateLastUpdateCheck(now, statusText)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                statusMessage = if (manual) result.message else statusText
                            )
                        }
                    }
                }
            } finally {
                checkMutex.unlock()
            }
        }
    }

    /**
     * Downloads the release APK with a single-flight session coordinator and monotonic progress,
     * validates PackageManager identity/versionCode/certificate/checksum, and hands off to PackageInstaller.
     */
    fun downloadAndInstallUpdate(context: Context, updateInfo: AppUpdateInfo) {
        val installed = PackageMetadataReader.readInstalledMetadata(context)
        val eligibility = AppUpdateInfo.evaluateEligibility(installed.versionCode, updateInfo.versionCode.toLong())
        if (eligibility != UpdateEligibility.UPDATE_AVAILABLE) {
            _uiState.update {
                it.copy(
                    installedVersionName = installed.versionName,
                    installedVersionCode = installed.versionCode,
                    isDownloading = false,
                    downloadPhase = DownloadPhase.FAILED,
                    verificationStatus = if (eligibility == UpdateEligibility.ALREADY_UP_TO_DATE) {
                        "Already installed: Build ${installed.versionCode} matches target build ${updateInfo.versionCode}."
                    } else {
                        "Downgrade blocked: target build ${updateInfo.versionCode} is older than installed build ${installed.versionCode}."
                    },
                    statusMessage = "Already up to date (Build ${installed.versionCode} installed)."
                )
            }
            return
        }

        if (updateInfo.downloadUrl.isBlank()) {
            _uiState.update { it.copy(statusMessage = "No valid APK download available for this release.") }
            return
        }

        val releaseKey = "${updateInfo.versionCode}:${updateInfo.downloadUrl}"
        val sessionId = downloadCoordinator.tryStart(releaseKey) ?: return

        activeDownloadJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        installedVersionName = installed.versionName,
                        installedVersionCode = installed.versionCode,
                        isDownloading = true,
                        downloadProgressPercent = 0,
                        downloadPhase = DownloadPhase.CONNECTING,
                        downloadedBytes = 0L,
                        totalBytes = -1L,
                        isDownloadIndeterminate = true,
                        downloadSpeedBytesPerSec = 0L,
                        verificationStatus = null,
                        statusMessage = "Connecting to GitHub release asset..."
                    )
                }

                when (
                    val result = apkVerifier.downloadAndPrepareInstall(
                        context = context,
                        updateInfo = updateInfo,
                        onProgress = { snapshot ->
                            val acceptedPct = downloadCoordinator.acceptProgress(sessionId, snapshot.percent)
                                ?: return@downloadAndPrepareInstall
                            _uiState.update { state ->
                                state.copy(
                                    downloadProgressPercent = acceptedPct,
                                    downloadPhase = snapshot.phase,
                                    downloadedBytes = snapshot.bytesDownloaded,
                                    totalBytes = snapshot.totalBytes,
                                    isDownloadIndeterminate = snapshot.isIndeterminate,
                                    downloadSpeedBytesPerSec = snapshot.bytesPerSecond,
                                    verificationStatus = when (snapshot.phase) {
                                        DownloadPhase.VERIFYING -> "Verifying APK package, build & signing certificate..."
                                        DownloadPhase.READY -> "Signature & package verified"
                                        else -> state.verificationStatus
                                    }
                                )
                            }
                        }
                    )
                ) {
                    is ApkPrepareResult.ReadyToInstall -> {
                        _uiState.update {
                            it.copy(
                                isDownloading = false,
                                downloadProgressPercent = 100,
                                downloadPhase = DownloadPhase.READY,
                                isDownloadIndeterminate = false,
                                downloadSpeedBytesPerSec = 0L,
                                verificationStatus = "Verified v${result.verifiedVersionName ?: updateInfo.versionName} (Build ${result.verifiedVersionCode}) • Signature matched",
                                statusMessage = "Update verified. Launching installer..."
                            )
                        }
                        runCatching {
                            context.startActivity(result.installIntent)
                        }.onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    downloadPhase = DownloadPhase.FAILED,
                                    statusMessage = "Unable to launch installer: ${err.localizedMessage ?: "Error"}"
                                )
                            }
                        }
                    }
                    is ApkPrepareResult.NeedsInstallPermission -> {
                        _uiState.update {
                            it.copy(
                                isDownloading = false,
                                downloadPhase = DownloadPhase.READY,
                                downloadSpeedBytesPerSec = 0L,
                                verificationStatus = "APK verified • Unknown apps permission needed",
                                statusMessage = "Enable 'Install unknown apps' in Settings, then tap UPDATE NOW again."
                            )
                        }
                        runCatching {
                            context.startActivity(result.settingsIntent)
                        }
                    }
                    is ApkPrepareResult.Failed -> {
                        _uiState.update {
                            it.copy(
                                isDownloading = false,
                                downloadProgressPercent = 0,
                                downloadPhase = DownloadPhase.FAILED,
                                isDownloadIndeterminate = false,
                                downloadSpeedBytesPerSec = 0L,
                                verificationStatus = result.reason,
                                statusMessage = result.reason
                            )
                        }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgressPercent = 0,
                        downloadPhase = DownloadPhase.IDLE,
                        downloadedBytes = 0L,
                        isDownloadIndeterminate = false,
                        downloadSpeedBytesPerSec = 0L,
                        verificationStatus = "Download cancelled",
                        statusMessage = "Update download cancelled."
                    )
                }
            } finally {
                activeDownloadJob = null
                downloadCoordinator.finish(sessionId)
            }
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
    }

    fun dismissUpdateDialog() {
        if (_uiState.value.isDownloading) return
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun acknowledgeCurrentVersion() {
        viewModelScope.launch {
            val installed = PackageMetadataReader.readInstalledMetadata(getApplication())
            preferencesRepository.updateLastAcknowledgedVersionCode(installed.versionCode.toInt())
            _uiState.update {
                it.copy(
                    installedVersionName = installed.versionName,
                    installedVersionCode = installed.versionCode,
                    shouldShowWhatsNew = false
                )
            }
        }
    }

    fun openWhatsNewManually() {
        _uiState.update { it.copy(shouldShowWhatsNew = true) }
    }
}
