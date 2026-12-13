# GözcüYol — İnternetsiz, Sıfır Donanımlı On-Device Edge AI ADAS (v1.0.0)

[![Android CI](https://github.com/osmanfurkanerkan/gozcuyol-android/actions/workflows/android-ci.yml/badge.svg)](https://github.com/osmanfurkanerkan/gozcuyol-android/actions/workflows/android-ci.yml)

**GözcüYol**, standart bir Android telefonu araç ön camında **%100 cihaz içi (On-Device / Edge AI)** ve **internetsiz** çalışan bir **sürücü yorgunluk, dikkat dağınıklığı ve kaza algılama (ADAS)** güvenlik ünitesine dönüştüren açık kaynaklı Android mühendislik projesidir.

> **Dokümantasyon:**
> * Mimari & Trade-Off Master Planı: [`GOZCUYOL_MASTER_PLAN.md`](./GOZCUYOL_MASTER_PLAN.md)
> * Performans, Adaptif FPS & Saha Test Matrisi: [`BENCHMARKS.md`](./BENCHMARKS.md)
> * 3 Dakikalık Jüri Demo Senaryosu & 10 Teknik Soru-Cevap: [`JURY_DEMO_GUIDE.md`](./JURY_DEMO_GUIDE.md)

---

## Öne Çıkan Mühendislik Özellikleri (v1.0.0)

### 1. Gerçek Zamanlı Edge AI Uyku & Dikkat Motoru
* **CameraX (`480×360`) + MediaPipe Face Landmarker (`LIVE_STREAM`):** 478 adet 3D yüz noktası, 52 Blendshape (`eyeBlinkLeft/Right`, `jawOpen`, `mouthSmile`) ve 4×4 kafa dönüş matrisi (`Pitch` / `Yaw`). GPU desteklemeyen cihazlarda otomatik CPU (XNNPACK) fallback.
* **3 Saniyelik Kişiye Özel Kalibrasyon:** Her sürücünün kendi göz açıklığına (`EAR_base`) ve kafa açısına göre dinamik eşik hesaplar.
* **Yanlış Alarm Filtreleri:** Normal göz kırpma (`<450 ms`), gülümseme, kısa ayna kontrolü (`<2,5 sn`) ve optik gözlük cam parlaması (**EMA + spike sönümleyici**) filtrelenir.
* **Otomatik Güneş Gözlüğü Algılama:** Gündüz göz/yanak parlaklık kontrastından (`eyeToCheekLumaRatio < 0.48`) koyu camı otomatik tespit edip hassas **Baş Düşmesi (14° / 900 ms) + Esneme (MAR)** moduna geçer.

### 2. 50 Hz Sensör Füzyonu ile Kaza Algılama & Çift Flavor SOS
* **3 Aşamalı Kaza Sınıflandırıcı (`CrashDetector`):** İvmeölçer G-kuvveti + jiroskop açısal şoku + GPS ani hız düşüşü füzyonu (dururken telefon düşmesini ve hız düşmeyen kasis/çukurları eler; GPS'siz tünellerde yüksek G + hareketsizlik fallback'i devreye girer).
* **15 Saniyelik Tam Ekran İptal Geri Sayımı + Google Maps Konum Linki.**
* **Gradle Build Flavors:**
  * `competition`: Yarışma / filo APK sürümü (internetsiz doğrudan `SmsManager`).
  * `playstore`: Google Play Store uyumlu SOS akışı (`SEND_SMS` izni manifestte dahi bulunmaz).

### 3. Gerçek Yol Hayatı: PiP Mini Mod, Spotify AudioFocus, Mola & Pil Mühendisliği
* **Picture-in-Picture (PiP) Mini Mod:** Kullanıcı Google Maps, Spotify veya YouTube'a geçtiğinde GözcüYol otomatik köşe penceresine küçülüp Android 11+ kamera kısıtına takılmadan göz takibine devam eder.
* **Spotify / YouTube AudioFocus:** Uyarıda müziği geçici kısar (`MAY_DUCK`), kritik uyku/kaza alarmında müziği duraklatıp sireni + Türkçe TTS'i en net şekilde duyurur.
* **3 Katmanlı Mola & Park Sistemi:** Tek tıkla oturumu kapatmadan **Mola Ver / Devam Et** (15 dk kronometre), 2 saat sürüş / çoklu uyku sonrası akıllı mola önerisi, GPS `<3 km/sa` duruşta otomatik **Park Bekleme**.
* **4 Katmanlı Pil & Termal Koruma:** `480×360` analiz, **Adaptif 10–24 FPS** + termal kısıcı, ≤%20 şarjda değilken **6 FPS Eko Pil Modu**, AMOLED siyah + Sürüş Modunda **%10 otomatik ekran karartma (Auto-Dim)** ve karanlıkta gece görüşünü bozmayan **620 nm kırmızı çerçeve ışığı**.
* **Crash-Safe 30 sn Kara Kutu & Room DB Raporlar:** Ani güç kesintisinde bozulmayan 1 Hz JPEG tamponu (`<1,5 MB`) + `telemetry.json` olay kilitleme, yerel Room veritabanında 0–100 Sürüş Güvenlik Skoru ve tek tıkla CSV Benchmark dışa aktarım.

---

## Sistem Mimarisi

```text
app/src/main/java/com/gozcuyol/app/
├── core/
│   ├── audio/          # AlertManager (Türkçe TTS, siren, titreşim, AudioFocus ducking/pause)
│   ├── benchmark/      # BenchmarkLogger (Avg/P95 ms + CSV dışa aktarım)
│   ├── blackbox/       # BlackboxRingBuffer (Crash-safe 30 sn JPEG + telemetry.json)
│   ├── camera/         # DriverCameraView (CameraX 480x360 + düşük ışık +2 EV exposure)
│   ├── ml/             # FaceLandmarkerHelper (MediaPipe 478-landmark + GPU->CPU + göz/yanak luma)
│   ├── sensor/         # VehicleMotionMonitor (50 Hz ivmeölçer/jiroskop/GPS) & ThermalMonitor
│   └── sms/            # SosDispatcher arayüzü (competition: SmsManager / playstore: ACTION_SENDTO)
├── domain/             # Saf Kotlin (%100 Android bağımsız, 29 JUnit birim testi)
│   ├── detector/       # DrowsinessDetector, CrashDetector, BreakAdvisor
│   ├── performance/    # AdaptiveFrameGovernor (10-24 FPS, termal & Eko Pil bütçesi)
│   └── scoring/        # DriverScoreCalculator (0-100 güvenlik skoru)
├── data/local/         # Room DB (GozcuYolDatabase), EmergencyContactStore, DrivingPreferencesStore
├── service/            # DrivingMonitorService (Foreground Service)
└── ui/                 # Jetpack Compose (AMOLED Kokpit, PiP Mini, 15sn SOS, Raporlar, Ayarlar, Onboarding)
```

---

## Kurulum & Derleme

### Gereksinimler
* Android Studio (JDK 17) ve Android SDK 35 (`minSdk = 26`)

### Komut Satırından Derleme & Test
```bash
# Tüm 29 birim testi (her iki build flavor)
./gradlew testCompetitionDebugUnitTest testPlaystoreDebugUnitTest

# Yarışma/Demo R8 Optimize Release APK üretimi
./gradlew assembleCompetitionRelease

# Bağlı Android telefona / emülatöre doğrudan yükleme
./gradlew installCompetitionDebug

# Gerçek Android telefon ekranını 60 FPS bilgisayara yansıtma (sunum/geliştirme)
scrcpy --always-on-top
```

---

## Sürüm Geçmişi (Fazlar)
* `v0.0.1-foundation` — Faz 0: Kotlin/Compose iskeleti, Build Flavors ve GitHub Actions CI
* `v0.1.0-drowsiness-mvp` — Faz 1: CameraX + MediaPipe 478-landmark, kalibrasyon, EAR/PERCLOS/Pitch, TTS & siren
* `v0.2.0-crash-sos` — Faz 2: 50 Hz kaza sensör füzyonu, 15 sn SOS, Flavor `SosDispatcher`, Foreground Service & Room DB
* `v0.3.0-hardened` — Faz 3: Adaptif 10–24 FPS, termal koruma, gece 620 nm ışık, Crash-Safe Kara Kutu & CSV Benchmark
* `v0.3.5-field-smart` — Faz 3.5: Optik gözlük EMA filtresi, otomatik güneş gözlüğü, 3 katmanlı Mola/Park, PiP Mini Mod & AudioFocus
* **`v1.0.0-ideathon`** — Faz 4: Özel vektör ikon, KVKK/Güvenlik onboarding, 3 katmanlı pil optimizasyonu (`480×360`, Eko Pil, Auto-Dim), R8 Release APK & Jüri Demo Paketi
