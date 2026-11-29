package com.deviceoptimizer.app.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.deviceoptimizer.app.security.model.AppScanFinding
import com.deviceoptimizer.app.security.model.ScanProgress
import com.deviceoptimizer.app.security.model.ScanReport
import com.deviceoptimizer.app.security.model.ScanType
import com.deviceoptimizer.app.security.model.ThreatLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.security.MessageDigest

/**
 * Cihaz üzerinde çalışan güvenlik tarama motoru.
 *
 * Dürüst mimari notu: Gerçek bir antivirüs motorunun imza veritabanı (bilinen
 * kötü amaçlı APK hash'leri) bulutta barındırılır ve sürekli güncellenir -
 * bu, cihaz içi statik bir liste olarak gerçekçi biçimde sürdürülemez.
 * Bu motor üç gerçek ve ölçülebilir katman sunar:
 *   1) APK imza/hash hesaplama (cihaz üzerinde %100 doğru yapılabilir, SHA-256).
 *   2) İzin kombinasyonu risk analizi (PermissionRiskAnalyzer - sezgisel, gerçek).
 *   3) Bilinmeyen kaynak / kurulum yolu analizi (PackageManager üzerinden gerçek veri).
 * "KnownMalwareHashProvider" arayüzü, gerçek bir bulut imza servisine bağlanmak
 * isterseniz (örn. VirusTotal benzeri bir API) tak-çıkar şekilde tasarlanmıştır.
 */
class SecurityScanEngine(
    private val context: Context,
    private val knownMalwareHashProvider: KnownMalwareHashProvider = LocalEmptyHashProvider()
) {
    private val packageManager: PackageManager = context.packageManager

    /** Bulut tabanlı/bilinen kötü amaçlı yazılım hash servisine bağlanmak için soyutlama katmanı. */
    interface KnownMalwareHashProvider {
        fun isKnownMalicious(sha256Hash: String): Boolean
    }

    /** Harici servis bağlanmadığında güvenli varsayılan: hiçbir şeyi "bilinen kötü amaçlı" saymaz. */
    private class LocalEmptyHashProvider : KnownMalwareHashProvider {
        override fun isKnownMalicious(sha256Hash: String): Boolean = false
    }

    /**
     * @param scanType QUICK: sadece son yüklenen/güncellenen ve bilinmeyen kaynaklı uygulamalar.
     *                 DEEP: cihazdaki tüm kullanıcı uygulamaları + imza doğrulaması.
     */
    fun scan(scanType: ScanType): Flow<Pair<ScanProgress, ScanReport?>> = flow {
        val startedAt = System.currentTimeMillis()
        val allPackages = packageManager.getInstalledPackages(PackageManager.GET_PERMISSIONS)

        val targets = when (scanType) {
            ScanType.DEEP -> allPackages
            ScanType.QUICK -> allPackages.filter { pkg ->
                isFromUnknownSource(pkg.applicationInfo) || isRecentlyInstalledOrUpdated(pkg)
            }
        }.filter { (it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0 } // sistem uygulamalarını tarama dışı bırak

        val findings = mutableListOf<AppScanFinding>()

        targets.forEachIndexed { index, pkg ->
            val label = packageManager.getApplicationLabel(pkg.applicationInfo).toString()
            emit(ScanProgress(label, index, targets.size) to null)

            val finding = analyzePackage(pkg)
            findings += finding
        }

        emit(ScanProgress("Tamamlandı", targets.size, targets.size) to null)

        val overallLevel = findings.maxOfOrNull { it.threatLevel.ordinal }
            ?.let { ThreatLevel.entries[it] } ?: ThreatLevel.CLEAN

        val report = ScanReport(
            scanType = scanType,
            startedAtMs = startedAt,
            finishedAtMs = System.currentTimeMillis(),
            scannedAppCount = targets.size,
            findings = findings.filter { it.threatLevel != ThreatLevel.CLEAN },
            overallThreatLevel = overallLevel
        )

        emit(ScanProgress("Tamamlandı", targets.size, targets.size) to report)
    }.flowOn(Dispatchers.Default)

    private fun analyzePackage(pkg: PackageInfo): AppScanFinding {
        val label = packageManager.getApplicationLabel(pkg.applicationInfo).toString()
        val unknownSource = isFromUnknownSource(pkg.applicationInfo)
        val signatureHash = computeSignatureSha256(pkg)
        val apkSizeMb = (java.io.File(pkg.applicationInfo.sourceDir).length()) / (1024 * 1024)

        val riskAssessment = PermissionRiskAnalyzer.assess(pkg, unknownSource)

        // Bilinen kötü amaçlı hash eşleşirse, sonucu doğrudan CRITICAL'a yükselt.
        val isKnownMalicious = knownMalwareHashProvider.isKnownMalicious(signatureHash)
        val finalLevel = if (isKnownMalicious) ThreatLevel.CRITICAL else riskAssessment.threatLevel
        val finalReasons = if (isKnownMalicious) {
            listOf("İmza bilinen kötü amaçlı yazılım veritabanıyla eşleşti") + riskAssessment.reasons
        } else riskAssessment.reasons

        return AppScanFinding(
            packageName = pkg.packageName,
            appLabel = label,
            threatLevel = finalLevel,
            reasons = finalReasons,
            riskyPermissions = riskAssessment.riskyPermissions,
            isFromUnknownSource = unknownSource,
            signatureHash = signatureHash,
            apkSizeMb = apkSizeMb
        )
    }

    private fun isFromUnknownSource(appInfo: ApplicationInfo): Boolean {
        val installerPackageName = try {
            packageManager.getInstallSourceInfo(appInfo.packageName).installingPackageName
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        val trustedInstallers = setOf(
            "com.android.vending",     // Google Play
            "com.sec.android.app.samsungapps"
        )
        return installerPackageName == null || installerPackageName !in trustedInstallers
    }

    private fun isRecentlyInstalledOrUpdated(pkg: PackageInfo): Boolean {
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000
        return (System.currentTimeMillis() - pkg.lastUpdateTime) < sevenDaysMs
    }

    @Suppress("DEPRECATION")
    private fun computeSignatureSha256(pkg: PackageInfo): String {
        return try {
            val signingInfo = packageManager.getPackageInfo(
                pkg.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            ).signingInfo
            val signature = signingInfo?.apkContentsSigners?.firstOrNull()
                ?: return "unknown"
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(signature.toByteArray())
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            "unavailable"
        }
    }

    /** Belirli bir paketi (kullanıcı onayıyla) kaldırmak için sistem Intent'i üretir. */
    fun buildUninstallIntent(packageName: String): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_DELETE).apply {
            data = android.net.Uri.parse("package:$packageName")
        }
}
