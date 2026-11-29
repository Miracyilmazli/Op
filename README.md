# Device Optimizer — Kurulum ve Mimari Notları

Kotlin + Jetpack Compose (Android), MVVM mimarisi.

## Çalıştırma Adımları
1. Android Studio Koala veya üstü ile `DeviceOptimizer/` klasörünü aç.
2. Gradle senkronizasyonunu bekle (AGP 8.5+, Kotlin 1.9+ gerekir).
3. `minSdk 26` — fiziksel cihaz veya API 26+ emülatör ile çalıştır.
4. İlk açılışta uygulama hiçbir izni otomatik istemez; `PACKAGE_USAGE_STATS` gibi
   korumalı izinler için kullanıcıyı Ayarlar'a yönlendiren bir akış eklemen gerekir
   (bkz. aşağıdaki "Korumalı İzinler" bölümü).

## Dosya Yapısı
```
app/src/main/java/com/deviceoptimizer/app/
├── MainActivity.kt                 # Compose giriş noktası, alt navigasyon
├── OptimizerApplication.kt
├── data/
│   ├── MemoryMonitor.kt            # Gerçek zamanlı RAM ölçümü
│   ├── PowerModeManager.kt         # Güç modu / performans skoru analizi
│   ├── AppProcessManager.kt        # Arka plan uygulama listesi + optimizasyon
│   └── model/AppInfoModels.kt
├── security/
│   ├── SecurityScanEngine.kt       # Tarama motoru (hash + izin analizi)
│   ├── PermissionRiskAnalyzer.kt   # İzin kombinasyonu risk sezgiselleri
│   ├── ScanHistoryDatabase.kt      # Room: tarama geçmişi
│   └── model/ScanModels.kt
├── viewmodel/
│   ├── DashboardViewModel.kt
│   └── ScanViewModel.kt
└── ui/
    ├── theme/Theme.kt
    ├── DashboardScreen.kt
    └── ScanScreen.kt
```

## Korumalı İzinler — Elle Yapılması Gerekenler

Aşağıdaki izinler manifestte tanımlı olsa bile Android, kullanıcı elle onay
vermeden çalışmasına izin vermez. Uygulama bu gerçeği gizlemez; her biri için
kullanıcıyı doğru sistem ekranına yönlendiren bir Intent zaten kodda hazır:

| İzin / Özellik | Neden otomatik olmaz | Kodda karşılığı |
|---|---|---|
| `PACKAGE_USAGE_STATS` | "Özel izin" kategorisi, `ACTION_USAGE_ACCESS_SETTINGS` ile elle açılır | Dashboard'a `Settings.ACTION_USAGE_ACCESS_SETTINGS` yönlendirmesi eklenmeli |
| Pil optimizasyonu muafiyeti | Kullanıcı onayı zorunlu (Play Store politikası da bunu gerektirir) | `DashboardViewModel.buildFullPowerModeIntent()` |
| Başka bir uygulamayı durdurma | `killBackgroundProcesses` 3. parti paketlerde API 21'den beri etkisiz | `AppProcessManager.buildForceStopIntent()` → Ayarlar > Uygulama Bilgisi |
| Uygulama kaldırma | Sistem onay diyaloğu zorunlu | `SecurityScanEngine.buildUninstallIntent()` |

## Virüs Tarama Motoru — Kapsam ve Dürüst Sınırlar

`SecurityScanEngine`, gerçek ve cihaz üzerinde doğrulanabilir üç katman sunar:
1. **SHA-256 imza hash'i** — `PackageManager.GET_SIGNING_CERTIFICATES` ile %100 doğru hesaplanır.
2. **İzin kombinasyonu risk analizi** — `PermissionRiskAnalyzer`, bilinen riskli izin
   kombinasyonlarını (ör. `READ_SMS` + `INTERNET`) puanlar.
3. **Kaynak doğrulama** — `getInstallSourceInfo()` ile uygulamanın Play Store dışından
   yüklenip yüklenmediği tespit edilir.

Gerçek bir "bilinen kötü amaçlı yazılım" imza veritabanı bulutta barındırılmalıdır;
bu nedenle `SecurityScanEngine.KnownMalwareHashProvider` arayüzü tak-çıkar bırakılmıştır.
Gerçek bir tehdit istihbaratı servisine (kendi backend'iniz veya üçüncü parti bir
API) bağlanmak için bu arayüzü implemente edip `SecurityScanEngine` constructor'ına
geçirin. Bu olmadan motor "sıfır gün" imzalarını değil, yalnızca izin/davranış
sezgisellerini ve bilinen hash listesini (sağlarsanız) tespit eder — bu, endüstride
"heuristic + signature hybrid" olarak adlandırılan standart bir yaklaşımdır.

## Bilinen Platform Kısıtları
- Google Play, "cihazdaki diğer uygulamaları tarar/kaldırır" iddiası taşıyan
  uygulamalar için özel inceleme uygular (Device and Network Abuse politikası).
  Üretime almadan önce Play Console politika sayfasını gözden geçirin.
- `QUERY_ALL_PACKAGES` izni Play Console'da gerekçe beyanı ister.
