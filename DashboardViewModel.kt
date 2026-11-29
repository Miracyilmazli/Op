package com.deviceoptimizer.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deviceoptimizer.app.data.AppProcessManager
import com.deviceoptimizer.app.data.MemoryMonitor
import com.deviceoptimizer.app.data.PowerModeManager
import com.deviceoptimizer.app.data.model.MemorySnapshot
import com.deviceoptimizer.app.data.model.OptimizationResult
import com.deviceoptimizer.app.data.model.PowerPerformanceStatus
import com.deviceoptimizer.app.data.model.RunningAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class DashboardUiState(
    val memory: MemorySnapshot? = null,
    val powerStatus: PowerPerformanceStatus? = null,
    val runningApps: List<RunningAppInfo> = emptyList(),
    val isOptimizing: Boolean = false,
    val lastOptimizationResult: OptimizationResult? = null
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val memoryMonitor = MemoryMonitor(application)
    private val powerModeManager = PowerModeManager(application)
    private val appProcessManager = AppProcessManager(application)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        startMemoryObservation()
        refreshRunningApps()
    }

    private fun startMemoryObservation() {
        viewModelScope.launch {
            memoryMonitor.observeMemory(intervalMs = 1500L).collectLatest { snapshot ->
                val powerStatus = powerModeManager.analyze(snapshot)
                _uiState.value = _uiState.value.copy(
                    memory = snapshot,
                    powerStatus = powerStatus
                )
            }
        }
    }

    fun refreshRunningApps() {
        viewModelScope.launch {
            val apps = appProcessManager.listRunningApps()
            _uiState.value = _uiState.value.copy(runningApps = apps)
        }
    }

    /** Kullanıcı onayladığı paketler için tek dokunuşla optimizasyon akışını başlatır. */
    fun runOptimization(confirmedPackagesToStop: List<String>) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOptimizing = true)
            val result = appProcessManager.runOptimizationPass(memoryMonitor, confirmedPackagesToStop)
            _uiState.value = _uiState.value.copy(
                isOptimizing = false,
                lastOptimizationResult = result
            )
            refreshRunningApps()
        }
    }

    /** Activity, bu Intent'i startActivity() ile açarak kullanıcıyı pil optimizasyonu izin ekranına götürür. */
    fun buildFullPowerModeIntent() = powerModeManager.buildIgnoreBatteryOptimizationIntent()

    /** Activity, bu Intent'i kullanıcı "zorla durdur" isteğini onayladığında açar. */
    fun buildForceStopIntentFor(packageName: String) =
        appProcessManager.buildForceStopIntent(packageName)
}
