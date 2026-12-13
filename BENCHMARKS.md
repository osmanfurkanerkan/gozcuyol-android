# GözcüYol — Faz 3 Performans, Saha Test Matrisi & Benchmark Raporu

Bu doküman, Faz 3 kapsamında uygulanan **pil/ısınma (thermal throttling) optimizasyonlarını**, **düşük ışık & güneş gözlüğü mühendislik çözümlerini** ve **gerçek cihaz benchmark toplama protokolünü** belgeler.

---

## 1. Adaptif FPS & Termal Bütçe Matrisi (`AdaptiveFrameGovernor`)

Sürekli 24–30 FPS MediaPipe çıkarımı yapmak orta segment telefonları 10–15 dakikada `THERMAL_STATUS_MODERATE` seviyesine çıkarır. GözcüYol, durum makinesine ve cihaz sıcaklığına göre kare işleme bütçesini `toBitmap()` ve ML çıkarımından **önce** dinamik yönetir:

| Sürüş Durumu | Termal: Normal (`<42°C`) | Termal: Ilık (`42–45°C`) | Termal: Sıcak (`45–48°C`) | Termal: Kritik (`≥48°C`) |
|---|---|---|---|---|
| `ATTENTIVE` (Dikkatli) | **10 FPS** (`100 ms`) | 8 FPS (`125 ms`) | 5 FPS (`200 ms`) | 5 FPS (`200 ms`) |
| `CALIBRATING` (İlk 3 sn) | **24 FPS** (`41 ms`) | 15 FPS (`66 ms`) | 10 FPS (`100 ms`) | 6 FPS (`166 ms`) |
| `WARNING_L1` / `CRITICAL_ALARM` | **24 FPS** (`41 ms`) | 15 FPS (`66 ms`) | 10 FPS (`100 ms`) | 6 FPS (`166 ms`) |
| `NO_FACE_LOW_LIGHT` | **6 FPS** (`166 ms`) | 6 FPS (`166 ms`) | 6 FPS (`166 ms`) | 6 FPS (`166 ms`) |

> **Beklenen Kazanç:** Normal otoyol sürüşünün ~%95'i `ATTENTIVE` durumunda geçtiğinden, sabit 24 FPS yerine adaptif 10 FPS kullanımı kamera + ML CPU/GPU yükünü **~%55 azaltır**, ancak uyuklama belirtisi başladığı milisaniyede tekrar 24 FPS'e çıkarak tepki süresinden ödün vermez.

---

## 2. Mühendislik Trade-Off'ları (Faz 3 Kararları)

### 2.1. Crash-Safe Ring Buffer (`BlackboxRingBuffer`) vs. Ham MP4 `VideoCapture`
* **MP4 `VideoCapture` riski:** Birçok Android cihazda (`LEGACY`/`LIMITED` Camera2) aynı anda `Preview + ImageAnalysis + VideoCapture` bağlamak 3-surface donanım limitini aşar; ayrıca ani kaza / batarya kopmasında kapanmayan MP4 dosyasının `moov` atomu yazılamadığı için video bozulur.
* **Seçilen çözüm:** 1 Hz zaman damgalı 30 karelik düşük boyutlu JPEG tamponu (`< 1,5 MB` toplam disk) + kaza anında `locked_incidents/incident_<ts>/` klasörüne `telemetry.json` ile atomik kilitleme.

### 2.2. Gece / Düşük Işık & Güneş Gözlüğü
* **Gece 620–660 nm Kırmızı Çerçeve Işığı:** Kare parlaklığı (`luma`) `< 55` altına indiğinde histerezisli (`<55` aç, `>72` kapat) yumuşak koyu kırmızı çerçeve + CameraX `+2 EV` exposure compensation devreye girer. Beyaz ekran gibi sürücünün gece görüşünü bozmaz.
* **Güneş Gözlüğü Fallback:** Standart ön kamerada kızılötesi (IR) olmadığı için koyu cam arkasından göz tespiti fiziksel olarak güvenilmezdir. Kullanıcı tek dokunuşla **Gözlük Modu**'nu açtığında sistem yanlış göz alarmını kapatır ve **hassas Baş Düşmesi (`14° / 900 ms`) + Esneme (MAR)** moduna geçer.

---

## 3. Gerçek Cihaz Saha Test Matrisi (CSV Toplama Protokolü)

Kokpit → **Demo Overlay → `CSV`** butonu ile cihaz içi `files/benchmarks/gozcuyol_benchmark_*.csv` çıktısı alınır ve aşağıdaki tabloya işlenir:

| Test Senaryosu | Beklenen Davranış | Hedef Gecikme | Durum (Birim Test / Saha) |
|---|---|---|---|
| Gündüz normal göz kırpma (`<450 ms`) | Alarm çalmamalı | `< 60 ms` | ✅ Birim test geçti (`DrowsinessDetectorTest`) |
| 1,5 sn+ mikro-uyku | `CRITICAL_ALARM` + siren + Türkçe TTS | `< 80 ms` | ✅ Birim test geçti |
| Gülümseme / konuşma | Yanlış uyku alarmı vermemeli | `< 60 ms` | ✅ Birim test geçti |
| 1,5 sn yan ayna bakışı vs 2,6 sn dalgınlık | Ayna yok sayılmalı; 2,6 sn `WARNING_L1` | `< 60 ms` | ✅ Birim test geçti |
| Güneş gözlüğü + 15° baş düşmesi | Göz alarmı kapalı; baş düşmesi 900 ms'de alarm | `< 60 ms` | ✅ Birim test geçti |
| Dururken 4,6G telefon düşmesi | Kaza alarmı tetiklenmemeli | 50 Hz | ✅ Birim test geçti (`CrashDetectorTest`) |
| 55 km/sa hızda kasis/çukur (hız düşmez) | 2,5 sn sonunda elenmeli | 50 Hz | ✅ Birim test geçti |
| 75→4 km/sa çarpışma + tünel 6,8G fallback | 15 sn SOS geri sayımı + Kara Kutu kilit | 50 Hz | ✅ Birim test geçti (`BlackboxRingBufferTest`) |
| 30 dk kesintisiz fiziksel telefon saha sürüşü | Çökmeden `<45°C`, ort `<80 ms`, CSV kayıt | `< 80 ms` | ⏳ Fiziksel cihaz testi (Faz 4 sunumu öncesi doldurulacak) |

### CSV'yi Bilgisayara Çekme (`adb`)
```bash
adb exec-out run-as com.gozcuyol.app.competition ls files/benchmarks
```
