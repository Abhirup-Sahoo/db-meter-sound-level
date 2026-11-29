package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateService
import com.ninemoonsmusic.dbmeter.data.update.UpdateCheckResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UpdateUiState(
    val isChecking: Boolean = false,
    val updateAvailable: AppUpdateInfo? = null,
    val showUpdateDialog: Boolean = false,
    val statusMessage: String? = null,
    val shouldShowWhatsNew: Boolean = false
)

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = UserPreferencesRepository(application)
    private val updateService = AppUpdateService(allowLocalhostHttp = BuildConfig.DEBUG)

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    val preferences = preferencesRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var hasAutoChecked = false

    init {
        viewModelScope.launch {
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                // First-launch after update detection
                val isNewVersion = prefs.lastAcknowledgedVersionCode < BuildConfig.VERSION_CODE
                if (isNewVersion && !_uiState.value.shouldShowWhatsNew) {
                    _uiState.update { it.copy(shouldShowWhatsNew = true) }
                }

                // Automatic background update check on app launch if enabled
                if (prefs.autoCheckUpdates && !hasAutoChecked) {
                    hasAutoChecked = true
                    checkForUpdates(manual = false, customUrl = prefs.updateSourceUrl)
                }
            }
        }
    }

    /**
     * Checks remote release source for updates.
     */
    fun checkForUpdates(manual: Boolean = true, customUrl: String? = null) {
        val url = if (!customUrl.isNullOrBlank()) {
            customUrl
        } else {
            preferences.value?.updateSourceUrl?.ifBlank { BuildConfig.DEFAULT_UPDATE_METADATA_URL }
                ?: BuildConfig.DEFAULT_UPDATE_METADATA_URL
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true, statusMessage = if (manual) "Checking for updates..." else null) }

            val result = updateService.checkForUpdates(
                urlStr = url,
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME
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
                            statusMessage = if (manual) "New version available: v${result.updateInfo.versionName}" else null
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    val statusText = "Up to date (Checked: $dateStr)"
                    preferencesRepository.updateLastUpdateCheck(now, statusText)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            updateAvailable = null,
                            showUpdateDialog = false,
                            statusMessage = if (manual) "You're up to date! Version ${BuildConfig.VERSION_NAME} is the latest version." else null
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    val statusText = "Check failed: ${result.message} ($dateStr)"
                    preferencesRepository.updateLastUpdateCheck(now, statusText)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = if (manual) result.message else null
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    /**
     * User acknowledged the current version (tapped Continue on What's New screen).
     */
    fun acknowledgeCurrentVersion() {
        viewModelScope.launch {
            preferencesRepository.updateLastAcknowledgedVersionCode(BuildConfig.VERSION_CODE)
            _uiState.update { it.copy(shouldShowWhatsNew = false) }
        }
    }

    /**
     * Opens What's New screen manually (e.g., from Settings or About).
     */
    fun openWhatsNewManually() {
        _uiState.update { it.copy(shouldShowWhatsNew = true) }
    }

    /**
     * Launches browser / installer intent for the given update URL.
     */
    fun openDownloadUrl(context: Context, urlStr: String) {
        val targetUrl = urlStr.ifBlank {
            _uiState.value.updateAvailable?.let {
                if (it.downloadUrl.isNotBlank()) it.downloadUrl else it.releasePageUrl
            } ?: ""
        }

        if (targetUrl.isBlank()) return
        if (!AppUpdateService.isAllowedUrl(targetUrl, allowLocalhostHttp = BuildConfig.DEBUG)) {
            _uiState.update { it.copy(statusMessage = "Blocked unsafe download URL (HTTPS required).") }
            return
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            _uiState.update { it.copy(statusMessage = "Unable to open browser for URL: $targetUrl") }
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAutoCheckUpdates(enabled)
        }
    }
}
