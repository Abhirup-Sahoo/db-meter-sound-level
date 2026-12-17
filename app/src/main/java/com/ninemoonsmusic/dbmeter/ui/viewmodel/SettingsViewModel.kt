package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = UserPreferencesRepository(application)

    val preferences: StateFlow<UserPreferences> = preferencesRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    fun setCalibrationOffset(offset: Float) {
        viewModelScope.launch {
            preferencesRepository.updateCalibrationOffset(offset)
        }
    }

    fun setResponseSpeed(speed: ResponseSpeed) {
        viewModelScope.launch {
            preferencesRepository.updateResponseSpeed(speed)
        }
    }

    fun setWeightingMode(mode: WeightingMode) {
        viewModelScope.launch {
            preferencesRepository.updateWeightingMode(mode)
        }
    }

    fun setHideWidgetMeasurements(hidden: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateHideWidgetMeasurements(hidden)
            SoundWidgetUpdater.updatePrivacyAndRefresh(getApplication(), hidden)
        }
    }

    fun setNewsNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNewsNotificationsEnabled(enabled)
        }
    }

    fun markNewsNotificationPermissionPrompted() {
        viewModelScope.launch {
            preferencesRepository.markNewsNotificationPermissionPrompted()
        }
    }

    fun setThemeMode(theme: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.updateThemeMode(theme)
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateKeepScreenOn(enabled)
        }
    }

    fun setShowGraphGrid(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateShowGraphGrid(enabled)
        }
    }

    fun setAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAlertEnabled(enabled)
        }
    }

    fun setAlertThresholdDb(threshold: Float) {
        viewModelScope.launch {
            preferencesRepository.updateAlertThresholdDb(threshold)
        }
    }

    fun setAlertVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAlertVibrationEnabled(enabled)
        }
    }

    fun setAlertCooldownSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.updateAlertCooldownSeconds(seconds)
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            preferencesRepository.resetToDefaults()
        }
    }
}
