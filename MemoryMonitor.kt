package com.deviceoptimizer.app.data

import android.app.ActivityManager
import android.content.Context
import com.deviceoptimizer.app.data.model.MemorySnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Cihazın toplam/kullanılan/boşta RAM değerlerini ActivityManager.getMemoryInfo() üzerinden okur.
 * Not: Android, güvenlik nedeniyle tek tek uygulamaların kesin bellek kullanımını
 * (PSS/RSS) API 23'ten beri üçüncü parti uygulamalara tam olarak vermez; bu yüzden
 * burada sistem genelindeki toplam/boş bellek kullanılıyor, bu %100 doğru ve genel API'dir.
 */
class MemoryMonitor(private val context: Context) {

    private val activityManager: ActivityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    fun captureSnapshot(): MemorySnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalMb = memInfo.totalMem / (1024 * 1024)
        val availableMb = memInfo.availMem / (1024 * 1024)
        val usedMb = totalMb - availableMb
        val usedPercent = if (totalMb > 0) (usedMb.toFloat() / totalMb.toFloat()) * 100f else 0f
        val thresholdMb = memInfo.threshold / (1024 * 1024)

        return MemorySnapshot(
            totalMemoryMb = totalMb,
            availableMemoryMb = availableMb,
            usedMemoryMb = usedMb,
            usedPercent = usedPercent,
            isLowMemory = memInfo.lowMemory,
            memoryThresholdMb = thresholdMb
        )
    }

    /**
     * Belirtilen aralıkla sürekli bellek örneklemesi yayınlayan akış.
     * Dashboard ekranı bu akışı collect ederek canlı RAM grafiğini besler.
     */
    fun observeMemory(intervalMs: Long = 1500L): Flow<MemorySnapshot> = flow {
        while (true) {
            emit(captureSnapshot())
            delay(intervalMs)
        }
    }

    /** Sistemin kritik eşik olarak kabul ettiği düşük bellek sınırının altında mıyız? */
    fun isBelowCriticalThreshold(snapshot: MemorySnapshot): Boolean =
        snapshot.availableMemoryMb <= snapshot.memoryThresholdMb
}
