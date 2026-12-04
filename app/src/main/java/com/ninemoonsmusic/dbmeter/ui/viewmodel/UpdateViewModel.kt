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
import com.ninemoonsmusic.dbmeter.data.update.UpdateCheckResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UpdateUiState(
    val isPrefsLoaded: Boolean = false,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgressPercent: Int = 0,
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
    private val downloadMutex = Mutex()

    private val _uiState = MutableStateFlow(UpdateUiState())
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
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                val isNewVersion = prefs.lastAcknowledgedVersionCode < BuildConfig.VERSION_CODE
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
     * Checks the fixed authoritative GitHub Releases API for newer compatible releases.
     */
    fun checkForUpdates(manual: Boolean = true) {
        if (_uiState.value.isChecking || _uiState.value.isDownloading) return

        viewModelScope.launch {
            if (!checkMutex.tryLock()) return@launch
            try {
                _uiState.update {
                    it.copy(
                        isChecking = true,
                        statusMessage = if (manual) "Checking GitHub releases..." else it.statusMessage
                    )
                }

                val result = updateService.checkForUpdates(
                    urlStr = AppUpdateService.AUTHORITATIVE_RELEASES_URL,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    releaseChannel = BuildConfig.RELEASE_CHANNEL
                )

                val now = System.currentTimeMillis()
                val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                val dateStr = dateFormat.format(Date(now))

                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val statusText = "Update available: v${result.updateInfo.versionName} ($dateStr)"
                        preferencesRepository.updateLastUpdateCheck(now, statusText)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = result.updateInfo,
                                showUpdateDialog = true,
                                statusMessage = statusText
                            )
                        }
                    }
                    is UpdateCheckResult.UpToDate -> {
                        val statusText = "Up to date • v${BuildConfig.VERSION_NAME} ($dateStr)"
                        preferencesRepository.updateLastUpdateCheck(now, statusText)
                        _uiState.update {
                            it.copy(
                                isChecking = false,
                                updateAvailable = null,
                                showUpdateDialog = false,
                                statusMessage = if (manual) "You're up to date (v${BuildConfig.VERSION_NAME})." else statusText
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
     * Downloads the release APK from approved HTTPS storage, verifies package name,
     * upgrade versionCode, signing certificate match, and checksum, and opens the
     * system package installer via FileProvider.
     */
    fun downloadAndInstallUpdate(context: Context, updateInfo: AppUpdateInfo) {
        if (_uiState.value.isDownloading) return
        if (updateInfo.downloadUrl.isBlank()) {
            _uiState.update { it.copy(statusMessage = "No valid APK download available for this release.") }
            return
        }

        viewModelScope.launch {
            if (!downloadMutex.tryLock()) return@launch
            try {
                _uiState.update {
                    it.copy(
                        isDownloading = true,
                        downloadProgressPercent = 0,
                        statusMessage = "Downloading verified update..."
                    )
                }

                when (
                    val result = apkVerifier.downloadAndPrepareInstall(
                        context = context,
                        updateInfo = updateInfo,
                        onProgress = { pct ->
                            _uiState.update { it.copy(downloadProgressPercent = pct) }
                        }
                    )
                ) {
                    is ApkPrepareResult.ReadyToInstall -> {
                        _uiState.update {
                            it.copy(
                                isDownloading = false,
                                downloadProgressPercent = 100,
                                statusMessage = "Update verified. Launching installer..."
                            )
                        }
                        runCatching {
                            context.startActivity(result.installIntent)
                        }.onFailure { err ->
                            _uiState.update {
                                it.copy(statusMessage = "Unable to launch installer: ${err.localizedMessage ?: "Error"}")
                            }
                        }
                    }
                    is ApkPrepareResult.NeedsInstallPermission -> {
                        _uiState.update {
                            it.copy(
                                isDownloading = false,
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
                                statusMessage = result.reason
                            )
                        }
                    }
                }
            } finally {
                downloadMutex.unlock()
            }
        }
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
            preferencesRepository.updateLastAcknowledgedVersionCode(BuildConfig.VERSION_CODE)
            _uiState.update { it.copy(shouldShowWhatsNew = false) }
        }
    }

    fun openWhatsNewManually() {
        _uiState.update { it.copy(shouldShowWhatsNew = true) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAutoCheckUpdates(enabled)
        }
    }
}
