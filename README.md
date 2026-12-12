# GözcüYol — İnternetsiz, Sıfır Donanımlı ADAS & Sürücü Güvenlik Sistemi

**GözcüYol**, standart bir Android telefonu araç ön camında tamamen **cihaz içi (On-Device / Edge AI)** çalışan bir **sürücü yorgunluk, dikkat dağınıklığı ve kaza algılama (ADAS)** ünitesine dönüştüren açık kaynaklı bir Android mühendislik projesidir.

> Detaylı mimari tasarım, mühendislik trade-off analizleri ve faz yol haritası için: [`GOZCUYOL_MASTER_PLAN.md`](./GOZCUYOL_MASTER_PLAN.md)

## Temel Özellikler (Planlanan Fazlar)
- **Faz 0 — Altyapı & CI/CD:** Native Kotlin + Jetpack Compose iskeleti, Build Flavors (`competition` / `playstore`), GitHub Actions CI.
- **Faz 1 — Uyku & Dikkat MVP:** CameraX + MediaPipe Face Landmarker (`LIVE_STREAM`), kişiye özel göz kalibrasyonu, EAR/Blendshapes/PERCLOS + Head Pose (Pitch/Yaw), kademeli sesli & görsel alarm, açılabilir Mühendis/Demo Overlay.
- **Faz 2 — Kaza Algılama & SOS:** 50 Hz ivmeölçer + jiroskop + GPS hız füzyonu, 15 sn geri sayımlı kaza ekranı, Room DB ile 0–100 Sürüş Güvenlik Skoru.
- **Faz 3 — Performans & Saha Dayanıklılığı:** Adaptif 10–24 FPS, termal izleme, gece görüşü dostu kırmızı kenar ışığı, opsiyonel döngüsel 30 sn kara kutu klip kilitleme, benchmark ölçümleri.
- **Faz 4 — Yarışma & Ürünleşme:** Release APK, demo senaryosu ve saha doğrulama raporu.

## Teknoloji Stack'i
- **Dil & UI:** Kotlin, Jetpack Compose (Material 3, AMOLED Dark Kokpit)
- **Görüntü İşleme & Edge AI:** Android CameraX + Google MediaPipe Face Landmarker
- **Sensörler & Arka Plan:** Android `SensorManager`, `FusedLocationProviderClient`, `ForegroundService`
- **Yerel Veri:** Room Database, DataStore
- **Derleme Modları (Build Flavors):**
  - `competition`: Yarışma/APK sürümü (internetsiz doğrudan `SmsManager` desteği)
  - `playstore`: Google Play Store uyumlu SOS akışı

## PC Ekranında Canlı Önizleme (Geliştirme Akışı)
- **Jetpack Compose `@Preview` & Live Edit:** UI değişikliklerini telefona yeniden yüklemeden anında Android Studio'da görme.
- **Android Emülatör + Mac Webcam (`webcam0`):** Bilgisayar kamerasıyla sanal telefonda canlı yüz/uyku testi.
- **`scrcpy`:** Gerçek Android telefon ekranını 60 FPS gecikmesiz Mac ekranına yansıtma ve kontrol etme.
