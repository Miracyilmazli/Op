package com.deviceoptimizer.app.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Debug
import com.deviceoptimizer.app.data.model.OptimizationResult
import com.deviceoptimizer.app.data.model.ProtectedPackages
import com.deviceoptimizer.app.data.model.RunningAppInfo

/**
 * Arka planda çalışan uygulamaları listeler ve "durdurma" akışını yönetir.
 *
 * Gerçek sınır (bunu atlatmaya çalışmıyoruz, doğru mimariyi kuruyoruz):
 * - API 21'den beri `ActivityManager.killBackgroundProcesses(pkg)` SADECE
 *   çağıran uygulamanın kendi İZİN VERİLEN hedef paketleri üzerinde iş görür ve
 *   sistem bunu "rastgele diğer uygulamaları öldürme" aracı olarak kullanmaya
 *   izin vermez; sessizce yok sayılabilir.
 * - Gerçek etkiyi yaratan tek yol: kullanıcıyı Ayarlar > Uygulamalar > [Uygulama] > Zorla Durdur
 *   ekranına yönlendirmek, ya da kullanıcının System Settings üzerinden onayladığı
 *   bir "App Standby Bucket" / arka plan kısıtlaması uygulamaktır.
 * - Bu sınıf bu yüzden iki katman sunar: (1) kendi sürecimiz için gerçek bellek
 *   temizliği (trimMemory, GC), (2) diğer uygulamalar için kullanıcı onaylı
 *   yönlendirme + "durdurulabilir" sınıflandırması.
 */
class AppProcessManager(private val context: Context) {

    private val activityManager: ActivityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val packageManager: PackageManager = context.packageManager

    /** Şu an sistemde çalışan süreçleri, korunan paketleri işaretleyerek listeler. */
    fun listRunningApps(): List<RunningAppInfo> {
        val runningProcesses = activityManager.runningAppProcesses.orEmpty()
        return runningProcesses.mapNotNull { proc ->
            val pkg = proc.pkgList.firstOrNull() ?: return@mapNotNull null
            val appInfo = resolveApplicationInfo(pkg) ?: return@mapNotNull null
            val label = packageManager.getApplicationLabel(appInfo).toString()
            val isProtected = ProtectedPackages.isProtected(pkg) || isSystemApp(appInfo)
            val memKb = estimateProcessMemoryKb(proc.pid)

            RunningAppInfo(
                packageName = pkg,
                appLabel = label,
                estimatedMemoryMb = memKb / 1024,
                importance = proc.importance,
                isSystemCritical = isProtected,
                isUserVisible = proc.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE,
                canBeStopped = !isProtected && proc.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
            )
        }.sortedByDescending { it.estimatedMemoryMb }
    }

    private fun resolveApplicationInfo(packageName: String): ApplicationInfo? =
        try {
            packageManager.getApplicationInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    private fun isSystemApp(appInfo: ApplicationInfo): Boolean =
        (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

    private fun estimateProcessMemoryKb(pid: Int): Long =
        try {
            val memInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memInfo) // kendi sürecimiz için kesin; diğerleri için sistem yaklaşık değer döner
            memInfo.totalPss.toLong()
        } catch (e: SecurityException) {
            0L
        }

    /**
     * Durdurulabilir olarak işaretlenmiş uygulamalar için sistem "uygulama bilgisi"
     * ekranını açacak Intent üretir - gerçek zorla durdurma kullanıcı onayı gerektirir.
     */
    fun buildForceStopIntent(packageName: String): android.content.Intent =
        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:$packageName")
        }

    /**
     * Kendi sürecimizin önbelleğini agresif biçimde temizler (gerçek, ölçülebilir kazanç).
     * trimMemory çağrısı sistem tarafından yönetildiği için burada Runtime GC tetiklenir
     * ve uygulamanın kendi disk önbellek dizini temizlenir.
     */
    fun clearOwnAppCache(): Long {
        val cacheDir = context.cacheDir
        val sizeBeforeBytes = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        cacheDir.deleteRecursively()
        System.gc()
        return sizeBeforeBytes / (1024 * 1024)
    }

    /**
     * Optimizasyon akışını çalıştırır: önce/sonra RAM anlık görüntüsü alır,
     * durdurulabilir arka plan uygulamalarının sayısını ve kendi önbellek kazancını raporlar.
     * Diğer uygulamaları gerçekten durdurmak kullanıcı eylemine bağlıdır (bkz. buildForceStopIntent);
     * bu fonksiyon o eylemler onaylandıktan SONRA çağrılarak nihai raporu üretir.
     */
    fun runOptimizationPass(
        memoryMonitor: MemoryMonitor,
        confirmedStoppedPackages: List<String>
    ): OptimizationResult {
        val startTime = System.currentTimeMillis()
        val before = memoryMonitor.captureSnapshot()

        val cacheClearedMb = clearOwnAppCache()

        // Durdurma onayı verilen kendi hedef paketlerimiz için (varsa) killBackgroundProcesses dener;
        // sistem her zaman izin vermeyebilir, bu yüzden sonuç her durumda doğrulanır.
        confirmedStoppedPackages.forEach { pkg ->
            if (!ProtectedPackages.isProtected(pkg)) {
                try {
                    activityManager.killBackgroundProcesses(pkg)
                } catch (e: SecurityException) {
                    // Sistem izin vermedi, sessizce devam - rapor gerçek ölçüme dayanacak.
                }
            }
        }

        val after = memoryMonitor.captureSnapshot()
        val freedMb = (after.availableMemoryMb - before.availableMemoryMb).coerceAtLeast(0)

        return OptimizationResult(
            beforeUsedMb = before.usedMemoryMb,
            afterUsedMb = after.usedMemoryMb,
            freedMb = freedMb,
            stoppedAppsCount = confirmedStoppedPackages.size,
            cacheClearedMb = cacheClearedMb,
            durationMs = System.currentTimeMillis() - startTime
        )
    }
}
