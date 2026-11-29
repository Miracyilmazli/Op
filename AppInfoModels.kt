package com.deviceoptimizer.app.data.model

/** Cihazın anlık bellek durumunu temsil eder. Tüm değerler MB cinsindendir. */
data class MemorySnapshot(
    val totalMemoryMb: Long,
    val availableMemoryMb: Long,
    val usedMemoryMb: Long,
    val usedPercent: Float,
    val isLowMemory: Boolean,
    val memoryThresholdMb: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

/** "Tam güç" analiz sonucu: cihazın performans kısıtlaması altında olup olmadığı. */
data class PowerPerformanceStatus(
    val isPowerSaveMode: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val isInteractive: Boolean,
    val cpuLoadEstimate: Float,       // 0f..1f arası, ActivityManager yük tahminine dayalı
    val performanceScore: Int,        // 0..100, hesaplanmış kompozit skor
    val isFullPowerMode: Boolean      // performanceScore ve kısıtlama bayraklarından türetilir
)

/** Çalışan/arka plandaki bir uygulamaya dair bilgi. */
data class RunningAppInfo(
    val packageName: String,
    val appLabel: String,
    val estimatedMemoryMb: Long,
    val importance: Int,              // ActivityManager.RunningAppProcessInfo.importance
    val isSystemCritical: Boolean,
    val isUserVisible: Boolean,
    val canBeStopped: Boolean
)

/** RAM optimizasyon işleminin öncesi/sonrası raporu. */
data class OptimizationResult(
    val beforeUsedMb: Long,
    val afterUsedMb: Long,
    val freedMb: Long,
    val stoppedAppsCount: Int,
    val cacheClearedMb: Long,
    val durationMs: Long
)

/** Korunan sistem paketleri - bunlar asla durdurma listesine alınmaz. */
object ProtectedPackages {
    val CRITICAL_PREFIXES = listOf(
        "com.android.",
        "com.google.android.gms",
        "com.google.android.gsf",
        "android",
        "com.deviceoptimizer.app" // kendi uygulamamız
    )

    fun isProtected(packageName: String): Boolean =
        CRITICAL_PREFIXES.any { packageName.startsWith(it) }
}
