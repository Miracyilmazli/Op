package com.deviceoptimizer.app.security.model

enum class ThreatLevel { CLEAN, LOW, MEDIUM, HIGH, CRITICAL }

enum class ScanType { QUICK, DEEP }

/** Bir uygulamanın risk analizinin sonucu. */
data class AppScanFinding(
    val packageName: String,
    val appLabel: String,
    val threatLevel: ThreatLevel,
    val reasons: List<String>,
    val riskyPermissions: List<String>,
    val isFromUnknownSource: Boolean,
    val signatureHash: String,
    val apkSizeMb: Long
)

/** Bir tarama oturumunun tam sonucu. */
data class ScanReport(
    val scanType: ScanType,
    val startedAtMs: Long,
    val finishedAtMs: Long,
    val scannedAppCount: Int,
    val findings: List<AppScanFinding>,
    val overallThreatLevel: ThreatLevel
) {
    val durationMs: Long get() = finishedAtMs - startedAtMs
    val threatsFound: Int get() = findings.count { it.threatLevel != ThreatLevel.CLEAN }
}

/** Taranan uygulama sayısını ve ilerleme yüzdesini taşıyan canlı ilerleme bildirimi. */
data class ScanProgress(
    val currentPackageLabel: String,
    val scannedCount: Int,
    val totalCount: Int
) {
    val percent: Int get() = if (totalCount == 0) 0 else (scannedCount * 100) / totalCount
}
