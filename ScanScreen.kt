package com.deviceoptimizer.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deviceoptimizer.app.security.model.AppScanFinding
import com.deviceoptimizer.app.security.model.ScanType
import com.deviceoptimizer.app.security.model.ThreatLevel
import com.deviceoptimizer.app.viewmodel.ScanUiState
import com.deviceoptimizer.app.viewmodel.ScanViewModel

@Composable
fun ScanScreen(
    viewModel: ScanViewModel,
    onRequestUninstall: (String) -> Unit
) {
    val scanState by viewModel.scanState.collectAsState()
    val history by viewModel.scanHistory.collectAsState()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Güvenlik Taraması", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { viewModel.startScan(ScanType.QUICK) }, modifier = Modifier.weight(1f)) {
                Text("Hızlı Tarama")
            }
            Button(onClick = { viewModel.startScan(ScanType.DEEP) }, modifier = Modifier.weight(1f)) {
                Text("Derin Tarama")
            }
        }

        Spacer(Modifier.height(16.dp))

        when (val state = scanState) {
            is ScanUiState.Idle -> {
                Text("Son taramalar aşağıda listelenir.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(history) { entry ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${entry.scanType} - ${entry.threatsFound} tehdit bulundu")
                                Text(entry.findingsSummary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            is ScanUiState.Scanning -> {
                Column {
                    LinearProgressIndicator(
                        progress = { state.progress.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${state.progress.currentPackageLabel} (${state.progress.scannedCount}/${state.progress.totalCount})")
                }
            }

            is ScanUiState.Completed -> {
                val report = state.report
                Column {
                    Text(
                        "Tarama tamamlandı: ${report.scannedAppCount} uygulama, ${report.threatsFound} bulgu",
                        fontWeight = FontWeight.Bold
                    )
                    Text("Genel tehdit seviyesi: ${report.overallThreatLevel}")
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(report.findings, key = { it.packageName }) { finding ->
                            FindingCard(finding, onRequestUninstall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FindingCard(finding: AppScanFinding, onRequestUninstall: (String) -> Unit) {
    val levelColor = when (finding.threatLevel) {
        ThreatLevel.CRITICAL, ThreatLevel.HIGH -> MaterialTheme.colorScheme.error
        ThreatLevel.MEDIUM -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row {
                Text(finding.appLabel, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(finding.threatLevel.name, color = levelColor, fontWeight = FontWeight.Bold)
            }
            Text(finding.packageName, style = MaterialTheme.typography.bodySmall)
            Text("Hash: ${finding.signatureHash.take(16)}...", style = MaterialTheme.typography.labelSmall)
            if (finding.isFromUnknownSource) {
                Text("Bilinmeyen kaynaktan yüklendi", style = MaterialTheme.typography.labelSmall, color = levelColor)
            }
            finding.reasons.forEach { reason ->
                Text("- $reason", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { onRequestUninstall(finding.packageName) }) {
                Text("Kaldırmayı Öner")
            }
        }
    }
}
