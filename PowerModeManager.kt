package com.deviceoptimizer.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.deviceoptimizer.app.data.model.MemorySnapshot
import com.deviceoptimizer.app.data.model.PowerPerformanceStatus
import kotlin.math.roundToInt

/**
 * Cihazın "tam güçte" mi yoksa kısıtlı modda mı çalıştığını analiz eder.
 *
 * Önemli gerçek: Android, üçüncü parti bir uygulamanın pil optimizasyonunu/güç
 * tasarrufu modunu programatik olarak KAPATMASINA izin vermez. Yapılabilecek tek
 * şey: durumu okumak ve kullanıcıyı ilgili sistem ayarına yönlendirmek
 * (ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS / ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).
 * "Yüksek Performans Modu" burada bu gerçek sınırlar içinde, kullanıcı onaylı bir
 * yönlendirme akışı olarak kurgulanmıştır - sahte bir "zorla aç" düğmesi değildir.
 */
class PowerModeManager(private val context: Context) {

    private val powerManager: PowerManager =
        context.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun isPowerSaveMode(): Boolean = powerManager.isPowerSaveMode

    fun isIgnoringBatteryOptimizations(): Boolean =
        powerManager.isIgnoringBatteryOptimizations(context.packageName)

    fun isInteractive(): Boolean = powerManager.isInteractive

    /**
     * Kullanıcıyı sistemin pil optimizasyonu istisna ekranına yönlendirir.
     * Gerçek etkiyi yaratan tek yasal yol budur; Activity context'inden çağrılmalıdır.
     */
    fun buildIgnoreBatteryOptimizationIntent(): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    /** Kullanıcıyı genel pil/performans ayarlarına yönlendirir (cihaz üreticisine göre değişir). */
    fun buildBatterySettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /**
     * CPU yükünü doğrudan ölçmek için public, güvenilir bir API yoktur (root gerektirir).
     * Bunun yerine dolaylı bir tahmin üretiyoruz: bellek baskısı + güç modu + etkileşim durumu.
     * Bu değer "kesin CPU yüzdesi" değil, kompozit bir performans göstergesidir - öyle sunulmalı.
     */
    fun estimateCpuLoad(memorySnapshot: MemorySnapshot): Float {
        val memoryPressure = (memorySnapshot.usedPercent / 100f).coerceIn(0f, 1f)
        val lowMemPenalty = if (memorySnapshot.isLowMemory) 0.25f else 0f
        return (memoryPressure * 0.75f + lowMemPenalty).coerceIn(0f, 1f)
    }

    fun analyze(memorySnapshot: MemorySnapshot): PowerPerformanceStatus {
        val powerSave = isPowerSaveMode()
        val ignoringOptimizations = isIgnoringBatteryOptimizations()
        val interactive = isInteractive()
        val cpuLoad = estimateCpuLoad(memorySnapshot)

        // Skor: yüksek bellek kullanımı ve güç tasarrufu modu skoru düşürür.
        var score = 100
        score -= (cpuLoad * 40).roundToInt()
        if (powerSave) score -= 35
        if (!ignoringOptimizations) score -= 15
        if (memorySnapshot.isLowMemory) score -= 10
        score = score.coerceIn(0, 100)

        val fullPower = !powerSave && ignoringOptimizations && score >= 70

        return PowerPerformanceStatus(
            isPowerSaveMode = powerSave,
            isIgnoringBatteryOptimizations = ignoringOptimizations,
            isInteractive = interactive,
            cpuLoadEstimate = cpuLoad,
            performanceScore = score,
            isFullPowerMode = fullPower
        )
    }
}
