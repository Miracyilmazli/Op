package com.deviceoptimizer.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deviceoptimizer.app.data.model.RunningAppInfo
import com.deviceoptimizer.app.ui.theme.colorForScore
import com.deviceoptimizer.app.viewmodel.DashboardViewModel

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onRequestFullPowerMode: () -> Unit,
    onForceStopApp: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var selectedForStop by remember { mutableStateOf(setOf<String>()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Cihaz Durumu", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        item {
            state.memory?.let { mem ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("RAM Kullanımı", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { mem.usedPercent / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = colorForScore(100 - mem.usedPercent.toInt())
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatColumn("Toplam", "${mem.totalMemoryMb} MB")
                            StatColumn("Kullanılan", "${mem.usedMemoryMb} MB")
                            StatColumn("Boşta", "${mem.availableMemoryMb} MB")
                        }
                        if (mem.isLowMemory) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Sistem düşük bellek uyarısı veriyor (eşik: ${mem.memoryThresholdMb} MB)",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        item {
            state.powerStatus?.let { power ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Performans Skoru", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${power.performanceScore}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colorForScore(power.performanceScore)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (power.isFullPowerMode) "Tam Güç Modu: Aktif" else "Tam Güç Modu: Kısıtlı",
                            color = if (power.isFullPowerMode) colorForScore(100) else colorForScore(30)
                        )
                        Text("Güç tasarrufu modu: ${if (power.isPowerSaveMode) "Açık" else "Kapalı"}", style = MaterialTheme.typography.bodySmall)
                        Text("Pil optimizasyonundan muaf: ${if (power.isIgnoringBatteryOptimizations) "Evet" else "Hayır"}", style = MaterialTheme.typography.bodySmall)
                        Text("Tahmini CPU yükü: %${(power.cpuLoadEstimate * 100).toInt()}", style = MaterialTheme.typography.bodySmall)

                        if (!power.isIgnoringBatteryOptimizations) {
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = onRequestFullPowerMode, modifier = Modifier.fillMaxWidth()) {
                                Text("Tam Güç Modunu Etkinleştir")
                            }
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { viewModel.runOptimization(selectedForStop.toList()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isOptimizing
            ) {
                Text(if (state.isOptimizing) "Optimize ediliyor..." else "RAM'i Optimize Et")
            }
        }

        state.lastOptimizationResult?.let { result ->
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Son Optimizasyon Raporu", style = MaterialTheme.typography.titleMedium)
                        Text("Kazanılan RAM: ${result.freedMb} MB")
                        Text("Temizlenen önbellek: ${result.cacheClearedMb} MB")
                        Text("Durdurulan uygulama: ${result.stoppedAppsCount}")
                        Text("Süre: ${result.durationMs} ms")
                    }
                }
            }
        }

        item {
            Text("Arka Plan Uygulamaları", style = MaterialTheme.typography.titleMedium)
        }

        items(state.runningApps, key = { it.packageName }) { app ->
            RunningAppRow(
                app = app,
                isSelected = app.packageName in selectedForStop,
                onToggleSelect = {
                    selectedForStop = if (app.packageName in selectedForStop)
                        selectedForStop - app.packageName
                    else selectedForStop + app.packageName
                },
                onForceStop = { onForceStopApp(app.packageName) }
            )
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RunningAppRow(
    app: RunningAppInfo,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onForceStop: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(app.appLabel, fontWeight = FontWeight.Bold)
                Text("${app.estimatedMemoryMb} MB", style = MaterialTheme.typography.bodySmall)
                if (app.isSystemCritical) {
                    Text("Sistem kritik - korunuyor", style = MaterialTheme.typography.labelSmall)
                }
            }
            if (app.canBeStopped) {
                Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
                TextButton(onClick = onForceStop) { Text("Durdur") }
            }
        }
    }
}
