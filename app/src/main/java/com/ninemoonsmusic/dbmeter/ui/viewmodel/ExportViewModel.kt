package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.export.CsvExportManager
import com.ninemoonsmusic.dbmeter.data.export.PdfReportGenerator
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.repository.NoiseAnalyticsRepository
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.domain.export.ExportDataMapper
import com.ninemoonsmusic.dbmeter.domain.export.SessionExportPayload
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExportTargetKind {
    PDF_SESSION,
    CSV_SESSION,
    CSV_SUMMARY
}

data class ExportUiState(
    val selectedSessionId: String? = null, // null = Current Live Session
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class ExportViewModel(application: Application) : AndroidViewModel(application) {

    private val savedSessionRepository = SavedSessionRepository(application)
    private val analyticsRepository = NoiseAnalyticsRepository.getInstance()
    private val preferencesRepository = UserPreferencesRepository(application)

    val savedSessions: StateFlow<List<SavedSession>> = savedSessionRepository.savedSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val liveSummary = analyticsRepository.liveSummary

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private var pendingTargetKind: ExportTargetKind = ExportTargetKind.PDF_SESSION

    fun selectSessionForExport(sessionId: String?) {
        _uiState.update { it.copy(selectedSessionId = sessionId, statusMessage = null, isError = false) }
    }

    fun prepareExport(kind: ExportTargetKind): String {
        pendingTargetKind = kind
        val selected = savedSessions.value.firstOrNull { it.id == _uiState.value.selectedSessionId }
        val baseName = when (kind) {
            ExportTargetKind.CSV_SUMMARY -> "dB_Meter_Sessions_Summary"
            ExportTargetKind.PDF_SESSION -> selected?.name ?: "dB_Meter_Live_Report"
            ExportTargetKind.CSV_SESSION -> selected?.name ?: "dB_Meter_Live_Data"
        }
        val ext = if (kind == ExportTargetKind.PDF_SESSION) "pdf" else "csv"
        return PdfReportGenerator.sanitizeSuggestedFileName(baseName, ext)
    }

    fun handleSafDestination(uri: Uri?) {
        if (uri == null) {
            _uiState.update {
                it.copy(
                    isExporting = false,
                    statusMessage = "Export cancelled — no file selected.",
                    isError = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, statusMessage = null, isError = false) }
            val context = getApplication<Application>()
            val result: Result<String> = when (pendingTargetKind) {
                ExportTargetKind.CSV_SUMMARY -> {
                    val sessions = savedSessions.value
                    if (sessions.isEmpty()) {
                        Result.failure(IllegalStateException("No saved sessions available for summary export."))
                    } else {
                        CsvExportManager.exportSummaryToUri(context, uri, sessions)
                            .map { count -> "Exported summary CSV ($count sessions)." }
                    }
                }
                ExportTargetKind.CSV_SESSION -> {
                    val payload = buildActivePayload()
                    CsvExportManager.exportDetailedSessionToUri(context, uri, payload)
                        .map { rows -> "Exported CSV report ($rows sample rows)." }
                }
                ExportTargetKind.PDF_SESSION -> {
                    val payload = buildActivePayload()
                    PdfReportGenerator.exportPdfToUri(context, uri, payload)
                        .map { pages -> "Exported PDF report ($pages page${if (pages == 1) "" else "s"})." }
                }
            }

            result.fold(
                onSuccess = { msg ->
                    _uiState.update { it.copy(isExporting = false, statusMessage = msg, isError = false) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage = "Export failed: ${err.localizedMessage ?: "Unknown error"}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, isError = false) }
    }

    private suspend fun buildActivePayload(): SessionExportPayload {
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        val selectedId = _uiState.value.selectedSessionId
        val saved = if (selectedId != null) {
            savedSessions.value.firstOrNull { it.id == selectedId }
        } else null

        return if (saved != null) {
            val samples = savedSessionRepository.readSessionSamples(saved.id)
            ExportDataMapper.fromSavedSession(
                session = saved,
                samples = samples,
                deviceModel = deviceModel,
                androidVersion = androidVersion
            )
        } else {
            val prefs: UserPreferences = preferencesRepository.userPreferencesFlow.first()
            val samples = analyticsRepository.getCurrentSamplesSnapshot()
            val summary = analyticsRepository.getCurrentSummary()
            ExportDataMapper.fromCurrentSession(
                sessionName = "Current Measurement Session",
                samples = samples,
                summary = summary,
                elapsedSeconds = summary.durationMs / 1000L,
                preferences = prefs,
                deviceModel = deviceModel,
                androidVersion = androidVersion
            )
        }
    }
}
