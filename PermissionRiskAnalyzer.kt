package com.deviceoptimizer.app.security

import android.content.pm.PackageInfo
import com.deviceoptimizer.app.security.model.ThreatLevel

/**
 * Yüklü bir uygulamanın istediği izin KOMBİNASYONLARINI değerlendirir.
 * Gerçekçi sınır: bu statik izin analizi gerçek bir imza tabanlı AV motoru DEĞİLDİR;
 * disk üzerindeki bilinen kötü amaçlı yazılım imza veritabanına erişim bulut
 * servisi gerektirir (bkz. SecurityScanEngine üstündeki not). Burada sunulan,
 * endüstri standardı "riskli izin kombinasyonu" sezgisel modelidir (ör. Lookout,
 * MobSF açık kaynak taramalarının temel mantığı).
 */
object PermissionRiskAnalyzer {

    // Tek başına değil, BİRLİKTE istendiğinde yüksek risk taşıyan izin grupları.
    private val HIGH_RISK_COMBOS: List<Set<String>> = listOf(
        setOf("android.permission.READ_SMS", "android.permission.INTERNET"),
        setOf("android.permission.RECORD_AUDIO", "android.permission.INTERNET", "android.permission.ACCESS_BACKGROUND_LOCATION"),
        setOf("android.permission.READ_CONTACTS", "android.permission.SEND_SMS"),
        setOf("android.permission.SYSTEM_ALERT_WINDOW", "android.permission.PACKAGE_USAGE_STATS"),
        setOf("android.permission.BIND_ACCESSIBILITY_SERVICE", "android.permission.INTERNET"),
        setOf("android.permission.READ_CALL_LOG", "android.permission.INTERNET")
    )

    private val SENSITIVE_SOLO_PERMISSIONS = setOf(
        "android.permission.BIND_DEVICE_ADMIN",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.WRITE_SECURE_SETTINGS"
    )

    data class RiskAssessment(
        val threatLevel: ThreatLevel,
        val reasons: List<String>,
        val riskyPermissions: List<String>
    )

    fun assess(packageInfo: PackageInfo, isFromUnknownSource: Boolean): RiskAssessment {
        val requestedPermissions = packageInfo.requestedPermissions?.toSet() ?: emptySet()
        val reasons = mutableListOf<String>()
        val riskyPermissions = mutableListOf<String>()
        var score = 0

        HIGH_RISK_COMBOS.forEach { combo ->
            if (requestedPermissions.containsAll(combo)) {
                score += 30
                riskyPermissions += combo
                reasons += "Riskli izin kombinasyonu: ${combo.joinToString { it.substringAfterLast('.') }}"
            }
        }

        SENSITIVE_SOLO_PERMISSIONS.forEach { perm ->
            if (perm in requestedPermissions) {
                score += 12
                riskyPermissions += perm
                reasons += "Hassas izin: ${perm.substringAfterLast('.')}"
            }
        }

        if (isFromUnknownSource) {
            score += 20
            reasons += "Uygulama Play Store dışında bilinmeyen bir kaynaktan yüklenmiş"
        }

        val requestedCount = requestedPermissions.size
        if (requestedCount > 25) {
            score += 10
            reasons += "Olağandışı yüksek sayıda izin isteniyor ($requestedCount)"
        }

        val threatLevel = when {
            score >= 70 -> ThreatLevel.CRITICAL
            score >= 45 -> ThreatLevel.HIGH
            score >= 25 -> ThreatLevel.MEDIUM
            score >= 10 -> ThreatLevel.LOW
            else -> ThreatLevel.CLEAN
        }

        return RiskAssessment(
            threatLevel = threatLevel,
            reasons = reasons,
            riskyPermissions = riskyPermissions.distinct()
        )
    }
}
