package com.deviceoptimizer.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deviceoptimizer.app.security.ScanHistoryDatabase
import com.deviceoptimizer.app.security.ScanHistoryEntity
import com.deviceoptimizer.app.security.SecurityScanEngine
import com.deviceoptimizer.app.security.model.ScanProgress
import com.deviceoptimizer.app.security.model.ScanReport
import com.deviceoptimizer.app.security.model.ScanType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Scanning(val progress: ScanProgress) : ScanUiState
    data class Completed(val report: ScanReport) : ScanUiState
}

class ScanViewModel(application: Application) : AndroidViewModel(application) {

    private val scanEngine = SecurityScanEngine(application)
    private val historyDao = ScanHistoryDatabase.getInstance(application).scanHistoryDao()

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    val scanHistory: StateFlow<List<ScanHistoryEntity>> =
        historyDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun startScan(scanType: ScanType) {
        viewModelScope.launch {
            _scanState.value = ScanUiState.Scanning(ScanProgress("Başlatılıyor", 0, 0))
            scanEngine.scan(scanType).collect { (progress, report) ->
                if (report != null) {
                    _scanState.value = ScanUiState.Completed(report)
                    persistReport(report)
                } else {
                    _scanState.value = ScanUiState.Scanning(progress)
                }
            }
        }
    }

    private suspend fun persistReport(report: ScanReport) {
        val summary = report.findings.joinToString("; ") {
            "${it.appLabel} (${it.threatLevel})"
        }.ifBlank { "Tehdit bulunamadı" }

        historyDao.insert(
            ScanHistoryEntity(
                scanType = report.scanType,
                startedAtMs = report.startedAtMs,
                finishedAtMs = report.finishedAtMs,
                scannedAppCount = report.scannedAppCount,
                threatsFound = report.threatsFound,
                overallThreatLevel = report.overallThreatLevel,
                findingsSummary = summary
            )
        )
    }

    /** Kullanıcı bir bulguyu "kaldır" seçtiğinde çağrılır; gerçek kaldırma sistem onayı ister. */
    fun buildUninstallIntentFor(packageName: String) = scanEngine.buildUninstallIntent(packageName)

    fun resetScanState() {
        _scanState.value = ScanUiState.Idle
    }
}
