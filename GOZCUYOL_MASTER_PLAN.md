# GözcüYol — Mühendislik Master Planı & Mimari Tasarım Dokümanı

> **Proje Türü:** İnternetsiz, Sıfır Ek Donanımlı, Gerçek Zamanlı ADAS (Sürücü Yorgunluk, Dikkat Dağınıklığı & Kaza Kara Kutu) Android Uygulaması  
> **Durum:** Kararlar Kilitlendi — Faz 0 (Kurulum & GitHub) Başlamaya Hazır  
> **Hedef:** Hem ideathon/hackathon/Teknofest jürileri önünde **5 saniyede çalışan, ölçülebilir, yüksek mühendislik kalitesinde demo**, hem de gerçek araçta sahada çalışabilecek ölçeklenebilir bir Android ürünü.

---

## 1. Problem, Çözüm ve Stratejik Konumlandırma

### 1.1. Gerçek Problem
* Yeni nesil lüks araçlarda fabrika çıkışı **DMS (Driver Monitoring System)** ve **eCall (otomatik kaza bildirimi)** sistemleri bulunur. Ancak Türkiye'deki araç parkının yaş ortalaması **14+ yıl** civarındadır; bireysel araçların, ticari minibüslerin, servislerin ve nakliye filolarının büyük çoğunluğunda bu güvenlik sistemleri yoktur.
* Uzun yol ve gece sürüşlerinde **mikro-uyku (1,5–3 saniyelik göz kapanması)**, saatte 100 km hızda aracın **40–85 metre boyunca kontrolsüz gitmesi** demektir.
* Mevcut çözümler ya yüksek maliyetli donanım (OBD + IR kamera) ister ya da buluta bağımlı olduğu için şehirlerarası yollarda çekmeyen şebekede işe yaramaz.

### 1.2. Çözüm: GözcüYol
Standart/eski bir Android telefonu araç ön camına yerleştirip **tamamen cihaz içi (On-Device / Edge AI)** çalışan bir güvenlik ünitesine dönüştürür:
1. **Gerçek Zamanlı Uyku & Dikkat Tespiti:** Ön kameradan göz kapama süresi (EAR / Blendshapes), PERCLOS (zaman içi göz kapalılık oranı), esneme (MAR) ve baş düşmesi (Head Pitch/Yaw) analizi.
2. **Sensör Füzyonu ile Kaza Algılama & SOS:** İvmeölçer + jiroskop + GPS hız değişimi füzyonu ile çarpışma tespiti, yanlış alarmı kesen geri sayım ve acil kişiye konum paylaşımı.
3. **Sürüş Güvenlik Telemetrisi:** Her yolculuğun sonunda 0–100 güvenlik skoru, uyarı zaman çizelgesi ve (ilerleyen fazda) kaza anını kilitleyen döngüsel kara kutu.

### 1.3. Neden Web Uygulaması veya ChatGPT Wrapper Değil?
* **Gecikme (Latency):** 100 km/sa hızda 2 saniyelik bulut gidiş-dönüş gecikmesi ölümcüldür. Çıkarım (inference) cihazda **< 50 ms** içinde bitmelidir.
* **İnternetsiz Çalışma:** Tünellerde, dağ geçitlerinde ve kırsal otoyollarda şebeke yoktur.
* **Donanım & Sensör Erişimi:** 50–100 Hz ivmeölçer/jiroskop, düşük seviye CameraX `ImageAnalysis`, Foreground Service ve termal durum takibi doğrudan Android işletim sistemi yetenekleridir.

### 1.4. BM Sürdürülebilir Kalkınma Amaçları (SDG) & İş Modeli
* **SDG 3.6:** Karayolu trafik kazalarından kaynaklanan ölüm ve yaralanmaları azaltma.
* **SDG 11.2:** Güvenli ve erişilebilir ulaşım sistemleri.
* **Gelir Modeli:**
  * **B2C (Freemium):** Temel uyku uyarısı ücretsiz; kara kutu, çoklu acil kişi, detaylı sürüş analitiği abonelik.
  * **B2B (Filo / Lojistik / Servis):** Şirket şoförlerinin yorgunluk/güvenlik skorları için merkezi filo paneli.
  * **B2B2C (Sigorta / Kasko):** Güvenli sürüş skoru yüksek kullanıcılara poliçe indirimi ortaklığı.

---

## 2. Sistem Mimarisi & Veri Akışı

Uygulama **Clean Architecture + MVVM + Unidirectional Data Flow (UDF)** prensipleriyle, iki paralel gerçek zamanlı veri hattı (pipeline) üzerine kurulacaktır.

```mermaid
flowchart LR
    subgraph Vision["Görüntü İşleme Hattı (10-24 FPS Adaptif)"]
        CAM["CameraX ImageAnalysis (YUV/RGBA)"] --> MP["MediaPipe Face Landmarker (On-Device GPU/CPU)"]
        MP --> FEAT["Özellik Çıkarıcı: Blendshapes + EAR + MAR + Head Pose"]
        FEAT --> DROWSY["Yorgunluk Durum Makinesi (PERCLOS + Süre Filtresi)"]
    end

    subgraph Sensor["Sensör Füzyonu Hattı (50 Hz)"]
        ACC["İvmeölçer + Jiroskop"] --> FUSION["Kaza Sınıflandırıcı (G-Pik + Açı + Hız Düşüşü)"]
        GPS["Fused Location (Hız & Konum)"] --> FUSION
    end

    DROWSY --> ALERT["Kademeli Uyarı Motoru (Ses + TTS + Flaş)"]
    FUSION --> SOS["15 sn Geri Sayım -> Acil Durum SOS"]
    DROWSY --> DB["Room DB (Sürüş Oturumu & Olay Kaydı)"]
    FUSION --> DB
    DB --> UI["Jetpack Compose UI (Kokpit + Debug + Rapor)"]
```

### Yorgunluk Durum Makinesi (State Machine)

```mermaid
stateDiagram-v2
    [*] --> CALIBRATING: Sürüş Başladı (3 sn kalibrasyon)
    CALIBRATING --> ATTENTIVE: Taban EAR ve Baş Açısı Alındı
    ATTENTIVE --> WARNING_L1: Esneme sıklığı veya 1.0 sn göz/bakış sapması
    WARNING_L1 --> ATTENTIVE: 3 sn normal sürüş
    WARNING_L1 --> CRITICAL_ALARM: Göz >= 1.5 sn kapalı veya PERCLOS >= %40 veya baş düşmesi
    ATTENTIVE --> CRITICAL_ALARM: Ani 1.5 sn+ mikro-uyku
    CRITICAL_ALARM --> ATTENTIVE: Göz >= 1.0 sn açık + kullanıcı onayı/toparlanma
    ATTENTIVE --> NO_FACE_LOW_LIGHT: 3 sn yüz bulunamadı
    NO_FACE_LOW_LIGHT --> ATTENTIVE: Yüz tekrar yakalandı
```

---

## 3. Kritik Mühendislik Kararları: Avantaj / Dezavantaj / Trade-Off Analizi

Bu bölüm projedeki **en önemli mühendislik kararlarını** ve neden bir seçeneğin diğerine tercih edildiğini (veya nerede risk taşıdığını) belgeler. Jüride *"Neden X yerine Y seçtiniz?"* sorusuna doğrudan cevap kaynağıdır.

### Karar 1: Platform & Teknoloji Stack'i

| Seçenek | Avantajları | Dezavantajları | Trade-Off Yorumu |
|---|---|---|---|
| **Native Kotlin + Jetpack Compose** *(Önerilen)* | CameraX, MediaPipe Android SDK, `SensorManager`, `ForegroundService`, `PowerManager` termal API'lere sıfır köprüyle doğrudan erişim; en düşük gecikme ve RAM kullanımı. | Sadece Android (iOS çıktısı yok). | Donanım + Edge AI ağırlıklı bir uygulamada köprü (bridge) gecikmesi ve plugin uyumsuzluğu yaşamak istemiyoruz. **Performans ve kararlılık uğruna iOS'tan bilinçli vazgeçiş.** |
| **Flutter** | Tek kod tabanıyla iOS + Android; hızlı UI geliştirme. | Canlı kamera frame'ini Dart'a geçirip ML çalıştırmak ek serileştirme/bellek kopyası maliyeti yaratır; arka plan sensör ve MediaPipe plugin'leri native kadar güncel/stabil değil. | UI basit, sistem motoru ağır olan bir uygulamada Flutter'ın avantajı zayıflar, native köprü yazma yükü artar. |

---

### Karar 2: Yüz & Göz Algılama Motoru

| Seçenek | Avantajları | Dezavantajları | Trade-Off Yorumu |
|---|---|---|---|
| **MediaPipe Face Landmarker (`LIVE_STREAM`)** *(Önerilen)* | 478 adet 3D yüz noktası + **52 hazır Blendshape skoru** (`eyeBlinkLeft/Right`, `jawOpen`, `eyeLookDown`) + **4×4 kafa dönüş matrisi** (Pitch/Yaw/Roll) tek pakette, ücretsiz, offline, ~3.7 MB model. | Çok eski Android cihazlarda (Android 7 altı / çok zayıf GPU) FPS düşebilir; karanlıkta IR olmadığı için başarımı düşer. | Tek modelle hem göz kapanması hem esneme hem baş düşmesi alınır. **İkinci bir model çalıştırma maliyetini sıfırlar.** |
| **Google ML Kit Face Detection** | Kurulumu çok kolay; göz açıklık olasılığı (`leftEyeOpenProbability`) doğrudan gelir. | Esneme (ağız açıklığı) için yeterince hassas landmark vermez; kafa açısı (Euler X/Y/Z) MediaPipe kadar stabil değildir; gözlükte daha erken kararsızlaşabilir. | Çok hızlı prototip için iyidir ama mühendislik derinliği ve esneme/bakış genişletmesi için MediaPipe daha güçlüdür. |
| **Özel Eğitilmiş TFLite / YOLO-Eye Modeli** | Tam kontrol, akademik makale/bildiri değeri yüksek. | Veri seti toplama/etiketleme (farklı ışık, gözlük, yüz açısı) haftalar sürer; genelleme (generalization) riski yüksek. | Faz 1–2 için aşırı mühendislik (over-engineering). Faz 4+ veya akademik yayın aşamasında opsiyonel iyileştirme olarak tutulmalı. |

> **Mühendislik İnceliği — Blendshapes vs. Geometrik EAR:**  
> Sadece `eyeBlinkLeft/Right` (Blendshape) kullanmak yerine bunu geometrik **EAR (Eye Aspect Ratio)** ile çapraz doğrulayabiliriz. Ayrıca her insanın doğal göz açıklığı farklıdır (kısık gözlü bir kullanıcıda sabit eşik sürekli yanlış alarm verir!). Bu yüzden sürüş başlangıcında **3 saniyelik kişiye özel kalibrasyon** ile kullanıcının açık göz taban değeri ($\text{EAR}_{\text{base}}$) ölçülür ve eşik dinamik hesaplanır ($\text{eşik} = 0.65 \times \text{EAR}_{\text{base}}$).

---

### Karar 3: Yorgunluk Metriği & Yanlış Alarm (False Positive) Önleme

* **Sorun:** Sürücü sadece göz kırptığında (150–300 ms), sağ aynaya baktığında (Yaw değişimi) veya güldüğünde (gözler kısılır) alarm çalarsa kullanıcı uygulamayı **5 dakika içinde siler**.
* **Çözüm (Çoklu Sinyal + Zaman Penceresi):**
  1. **Normal Göz Kırpma Filtresi:** `< 450 ms` kapanmalar tamamen yok sayılır.
  2. **Mikro-Uyku Kuralı:** Kesintisiz `>= 1.5 sn` göz kapalılığı → Anında `CRITICAL_ALARM`.
  3. **PERCLOS (NHTSA Standardı):** Son 60 saniyelik kayan pencerede (sliding window) gözün %80+ kapalı olduğu karelerin oranı `>= %35–40` ise → Yorgunluk alarmı.
  4. **Esneme (MAR / `jawOpen`):** Ağız `> 1.5 sn` boyunca açık kalırsa esneme sayılır; son 3 dakikada `>= 3 esneme` → `WARNING_L1` (*"Mola vermeyi düşün"*).
  5. **Ayna / Konuşma Filtresi:** `mouthSmile` yüksekse (gülümseme) göz eşiği geçici esnetilir; kısa süreli (`< 2.5 sn`) sağa/sola bakış (Yaw) ayna kontrolü kabul edilir.
* **Trade-Off:** Filtreleri çok sıkı tutarsak *False Negative* (gerçek uykuyu kaçırma — ölümcül!), çok gevşek tutarsak *False Positive* (rahatsız edici yanlış alarm — kullanıcı kaybı!). Güvenlik sistemlerinde **Recall (gerçek uykuyu yakalama) her zaman Precision'dan bir tık önceliklidir**, bu yüzden `WARNING_L1` (yumuşak uyarı) ve `CRITICAL_ALARM` (sert siren) iki kademeli tasarlanır.

---

### Karar 4: Tek Ön Kamera vs. Çift Kamera (Ön + Arka Aynı Anda)

| Seçenek | Avantajları | Dezavantajları | Trade-Off Yorumu |
|---|---|---|---|
| **Tek Ön Kamera (Sürücü Takibi) + Sensör Kaza Algılama** *(Önerilen — Faz 1-3)* | Tüm Android cihazlarda çalışır; düşük ısı ve pil tüketimi; stabil FPS. | Yolun videosunu (arka kamera dashcam) eş zamanlı kaydetmez. | Android'de eş zamanlı ön+arka kamera (`concurrentCameraIds`) donanım desteklidir ve orta/alt segment cihazların çoğunda **desteklenmez**. |
| **Çift Kamera (Ön Yüz + Arka Yol Dashcam)** | Hem sürücüyü izler hem yolu kara kutuya kaydeder. | Cihazların ciddi kısmında donanım desteklemez; aşırı ısınma (thermal throttling) → 10 dk sonra kamera/ML çöker; yüksek pil tüketimi. | Faz 1–2'de kesinlikle **elenmeli**. Faz 3/4'te sadece `concurrentCameraIds` destekleyen cihazlarda opsiyonel açılabilir mod olarak değerlendirilebilir. |

---

### Karar 5: Kaza Algılama (Crash Detection) — "Telefon Düştü" Problemi

* **Sorun:** Sadece ivmeölçer büyüklüğüne ($|a| = \sqrt{a_x^2 + a_y^2 + a_z^2} > 4G$) bakarsan telefon tutucudan düştüğünde veya sert bir kasise girildiğinde uygulama 112'yi / aileyi ayağa kaldırır!
* **Çözüm — 3 Aşamalı Sensör Füzyonu:**
  1. **Aşama 1 (Şok Tespiti):** İvmeölçerde `> 3.5G – 4.5G` ani darbe + jiroskopta yüksek açısal hız değişimi.
  2. **Aşama 2 (Bağlam Doğrulama — 3 sn pencere):** GPS hızı darbe öncesi `> 25 km/sa` iken darbe sonrası hızla sıfıra yakın değere düştü mü? (Telefon araç dururken elden düştüyse hız 0'dır → elenir!) *(Not: Masaüstü demo için "Simülasyon/Test Modu"nda hız şartı bypass edilebilir.)*
  3. **Aşama 3 (İnsan Doğrulaması):** Yüksek sesli + titreşimli **15 saniyelik tam ekran geri sayım** (*"Kaza algılandı! İyiyim, iptal et"*). Kullanıcı dokunmazsa SOS tetiklenir.
* **Trade-Off:** GPS tünelde geçici kopabilir. Bu nedenle GPS hızı geçersizse (`accuracy > 30m` veya sinyal yoksa) daha yüksek G eşiği (`> 6G`) + uzun hareketsizlik kontrolüne düşen bir fallback kuralı yazılır.

---

### Karar 6: Acil Durum (SOS) Bildirimi & Google Play Store Politikası

| Seçenek | Avantajları | Dezavantajları | Trade-Off Yorumu |
|---|---|---|---|
| **Doğrudan `SmsManager` (`SEND_SMS` izni)** | İnternet olmadan, kullanıcı bilinci kapalıyken tamamen otomatik SMS + Google Maps koordinat linki yollar. | **Google Play Store `SEND_SMS` iznini yalnızca varsayılan SMS uygulamalarına veya çok sıkı onaylanan acil durum uygulamalarına verir; ret riski yüksektir!** | İdeathon / Teknofest / APK demosu için **mükemmeldir** (gerçek offline hayat kurtarma). Play Store'a çıkarken ikincil mekanizma şarttır. |
| **İnternet Webhook / Backend Push / Twilio + SMS Intent Fallback** | Play Store politikasına %100 uyumludur. | İnternet çekmeyen yerde çalışmaz; SMS Intent kullanıcı dokunuşu ister (baygın sürücü basamaz). | **Hibrit Strateji:** APK/Yarışma sürümünde `SmsManager` (opsiyonel izinle) + internet varsa otomatik Push/WhatsApp/Webhook; Play Store sürümünde bulut eCall/bildirim + izin istisnası başvurusu. |

---

### Karar 7: Gece / Düşük Işık Koşulları

* **Sorun:** Telefonlarda kızılötesi (IR) gece görüş kamerası yoktur. Zifiri karanlık şehirlerarası yolda ön kamera sürücünün yüzünü göremez.
* **Mühendislik Çözümleri ve Trade-Off:**
  * *Kötü Çözüm:* Ekranı tam parlak beyaz yapmak → Sürücünün gece görüşünü (dark adaptation) bozar, ciddi güvenlik riski yaratır!
  * *Akıllı Çözüm:*
    1. **Karanlıkta Yumuşak Kırmızı/Amber Çerçeve Işığı:** Kırmızı dalga boyu (~620–660 nm) insan gözünün gece görüşünü en az bozan renktir (uçak kokpitleri ve denizaltı standardı).
    2. **CameraX Exposure Compensation + Düşük Işık Skoru:** Ortalama kare parlaklığı (luma) eşik altına düştüğünde kullanıcıya sesli/görsel dürüst geri bildirim: *"Işık çok düşük, yüz takibi zayıfladı — gece destek ışığını açın veya kabin içi düşük ışık sağlayın."*
    3. **Jüriye Dürüstlük Avantajı:** Bir mühendislik öğrencisinin donanım limitini saklamak yerine *"IR sensör kısıtını bildiğimiz için luma tespiti + kırmızı kokpit kenar ışığı tasarladık; B2B filo sürümünde harici ₺300'lük USB-C IR kamera (UVC) desteği planlıyoruz"* demesi jüride muazzam güven yaratır.

---

### Karar 8: Pil, Isınma (Thermal Throttling) & Performans Yönetimi

* **Sorun:** Uzun yolda (3–5 saat) sürekli kamera + ML çalıştırmak telefonu ısıtır, Android işlemciyi kısıtlar (thermal throttling) ve uygulama kilitlenebilir.
* **Optimizasyonlar:**
  1. **Düşük Giriş Çözünürlüğü:** MediaPipe için `480×360` veya `640×480` çözünürlük yeterlidir; 1080p işlemek 4 kat fazla CPU/GPU yakar ama doğruluk kazandırmaz.
  2. **Adaptif FPS (Frame Skipping):** Sürücü tamamen uyanıkken saniyede **10 FPS** işle (100 ms/kare). Göz kapanmaya başladığı veya `WARNING_L1` durumuna geçildiği anda **20–24 FPS**'ye çık! (~%50 daha az ısınma ve pil tüketimi.)
  3. **Termal İzleme:** `PowerManager.currentThermalStatus` `THERMAL_STATUS_MODERATE` üstüne çıkarsa otomatik FPS düşür ve GPU/CPU delegate geçişi yap.
  4. **AMOLED Siyah Kokpit UI:** Sürüş sırasında ekranın %85'i saf siyah (`#000000`) olur; hem AMOLED ekranlarda pil tasarrufu sağlar hem sürücünün dikkatini dağıtmaz.

---

### Karar 9: Kara Kutu Video Kaydı (Opsiyonel — Faz 3)

* **Trade-Off:** Sürekli yüksek kaliteli video kaydı hem depolama alanını/flash ömrünü yer hem kamera oturumunu ağırlaştırır.
* **Çözüm:** **Döngüsel Dosya Tamponu (Segmented Ring Buffer):** Son 3 dakikayı 30 saniyelik 6 parça (720p/480p düşük bitrate) halinde sakla; en eski dosya sürekli silinsin. Sadece kaza tetiklendiğinde o anki + önceki 1 klip `locked_incidents/` klasörüne taşınsın. *(Faz 1–2'de bilinçli olarak dışarıda bırakılır.)*

---

### Karar 10: Gizlilik & KVKK (Privacy-by-Design)
* Kamera kareleri **asla diske kaydedilmez** ve **asla sunucuya gönderilmez**; yalnızca RAM içinde anlık landmark/blendshape sayılarına dönüştürülüp çöp toplayıcıya (GC) bırakılır.
* Sürüş raporunda sadece anonim sayısal metrikler (tarih, süre, uyarı sayısı, skor) yerel **Room DB**'de saklanır.

---

## 4. Fazlara Bölünmüş Geliştirme Yol Haritası

Her fazın sonunda **çalışan, test edilebilir, GitHub'a tag'lenmiş bir çıktı** olacaktır.

---

### Faz 0 — Proje Altyapısı, GitHub & CI/CD Kurulumu *(Tahmini: 1–2 Gün)*
**Hedef:** Temiz kod tabanı, otomatik derleme boru hattı ve anlık GitHub akışının kurulması.

* **Teknik Çıktılar:**
  * GitHub reposunun oluşturulması (`main`, `dev` dalları, branch kuralları).
  * Android Studio + Kotlin + Jetpack Compose + Gradle Version Catalog (`libs.versions.toml`) kurulumu.
  * `.gitignore`, `README.md`, `CONTRIBUTING / Git Kuralları` ve bu dokümanın repoya eklenmesi.
  * GitHub Actions CI (`android-ci.yml`): Her push/PR'da `./gradlew assembleDebug testDebugUnitTest`.
  * Temel navigasyon iskeleti (Kokpit, Raporlar, Ayarlar ekranları boş şablon).
* **Neyi Daha İyi Yapabiliriz?**
  * Kod kalitesi için `ktlint` veya `detekt` ekleyip CI'da stil kontrolünü otomatikleştirmek.
  * Dependency Injection için **Hilt**'i baştan temiz kurmak (ileride sensör ve ML testlerini mock'lamayı çok kolaylaştırır).
* **Neyi Eleyebiliriz?**
  * Login/Kayıt ekranı, Firebase Auth, backend sunucusu, splash animasyonları → **Tamamen elenir** (internetsiz 5 saniyede değer kuralı!).
* **Faz Trade-Off'u:** Hilt + CI kurulumu ilk gün 2-3 saat ekstra harcatır ama Faz 2 ve 3'te bozuk commit ve spagetti kod yüzünden günlerce zaman kaybetmeni önler.
* **Definition of Done (DoD):** GitHub'da yeşil CI tick'i + emülatörde/gerçek telefonda açılan 3 sekmeli boş Compose uygulaması. Tag: `v0.0.1-foundation`.

---

### Faz 1 — Çekirdek Motor MVP: Canlı Uyku & Dikkat Algılama *(Tahmini: 4–5 Gün)*
**Hedef:** **İdeathona çıkıp masada gösterebileceğin ilk çalışan "Vay Be" demosu!**

* **Teknik Çıktılar:**
  * CameraX `ImageAnalysis` (düşük gecikmeli `STRATEGY_KEEP_ONLY_LATEST`).
  * MediaPipe Face Landmarker (`face_landmarker.task`) entegrasyonu (`LIVE_STREAM`).
  * 3 saniyelik kişiye özel göz kalibrasyonu.
  * EAR + Blendshapes (`eyeBlinkLeft/Right`, `jawOpen`) + 4×4 matristen Head Pitch/Yaw hesabı.
  * Yorgunluk Durum Makinesi (`ATTENTIVE` → `WARNING_L1` → `CRITICAL_ALARM`).
  * Kademeli alarm motoru: Yumuşak sesli uyarı (`TextToSpeech` Türkçe: *"Gözleriniz kapanıyor, mola verin"*) + kritik alarm (yüksek frekanslı siren + ekran kırmızı flaş + telefon titreşimi).
  * **Jüri Demo Overlay (Açılıp Kapanabilir):** Ekranda canlı 478 yüz noktası/göz çerçevesi, anlık EAR grafiği, kafa eğim açısı, FPS ve çıkarım gecikmesi (`ms`) göstergesi.
* **Neyi Daha İyi Yapabiliriz?**
  * `MediaPipe` işlemini arka plan thread pool'unda tutup UI thread'ini %100 60 FPS akıcı bırakmak.
  * Durum makinesinin tüm karar mantığını saf Kotlin sınıfına (`DrowsinessDetector`) ayırıp **JUnit birim testleri** yazmak (ör. "300 ms göz kırpmada alarm çalmamalı, 1600 ms kapanmada çalmalı").
* **Neyi Eleyebiliriz?**
  * Çift kamera, video kaydı, bulut senkronizasyonu, gelişmiş grafik tasarımlar, kullanıcı profili ayarları.
* **Faz Trade-Off'u:** Demo sırasında kameranın açık önizlemesi + yüz ağı çizimi jüride harika görünür ama gerçek sürüşte dikkat dağıtır ve pil yer → Tek butonla **"Sürüş Modu (Minimal Siyah)"** ve **"Mühendis/Demo Modu (Canlı Yüz Ağı + Telemetri)"** geçişi yapacağız!
* **Definition of Done (DoD):** Gerçek Android telefonda uçak modunda (internetsiz), gözünü 1,5 sn kapatınca veya başını öne eğince < 100 ms gecikmeyle alarm çalması + birim testlerin yeşil geçmesi. Tag: `v0.1.0-drowsiness-mvp`.

---

### Faz 2 — Sensör Füzyonu: Kaza Algılama, SOS & Sürüş Skoru *(Tahmini: 4–5 Gün)*
**Hedef:** Uygulamayı sadece "uyku alarmı" olmaktan çıkarıp eksiksiz bir **"Akıllı Sürüş Güvenlik Sistemi"** haline getirmek.

* **Teknik Çıktılar:**
  * `SensorManager` ile 50 Hz ivmeölçer + jiroskop dinleme + `FusedLocationProviderClient` GPS hızı.
  * Çok aşamalı Kaza Sınıflandırıcı (`CrashDetector`): Yüksek G-pik + açısal şok + hız düşüşü filtresi + birim testler.
  * 15 saniyelik tam ekran sesli **Kaza Geri Sayım & İptal Ekranı**.
  * Acil Kişi (ICE) ekleme + otomatik SMS/konum linki gönderimi (`https://maps.google.com/?q=lat,lng`) + test/simülasyon modu.
  * **Room DB** entegrasyonu: Her sürüşün süresi, ortalama hızı, uyarı sayıları (mikro-uyku, esneme, baş düşmesi) ve **0–100 Sürüş Güvenlik Skoru**.
  * Sürüş Geçmişi & Özet Rapor ekranı.
* **Neyi Daha İyi Yapabiliriz?**
  * Sürüş başlar başlamaz ekran kapanmasın diye `FLAG_KEEP_SCREEN_ON` + uygulama arka plana alınsa bile sensör/alarmın ölmemesi için **Foreground Service** (bildirim çubuğunda *"GözcüYol Aktif"*).
  * Jüri masasında telefonu duvara çarpmadan kaza akışını gösterebilmek için **Demo Kaza Simülasyon Butonu** (gerçek 5G sensör verisini enjekte eden test akışı).
* **Neyi Eleyebiliriz?**
  * Harita üzerinde rota çizdirme (Google Maps SDK API key + faturalandırma yükü yaratır; koordinat linki yeterli!), bulut filo paneli, sigorta entegrasyonu.
* **Faz Trade-Off'u:** Foreground Service + sürekli GPS kullanımı pil tüketimini artırır → GPS güncelleme aralığını `2000 ms` (`PRIORITY_BALANCED_POWER_ACCURACY` veya sürüşte `HIGH_ACCURACY`) seçerek hassasiyet ve pil arasında denge kurulur.
* **Definition of Done (DoD):** Telefonu sert sallama/test verisi enjeksiyonunda 15 sn geri sayım başlaması, iptal edilmezse tanımlı numaraya koordinatlı SMS gitmesi ve sürüş bitince Room DB'de rapor kartının oluşması. Tag: `v0.2.0-crash-sos`.

---

### Faz 3 — Saha Dayanıklılığı, Performans & Gece Optimizasyonu *(Tahmini: 4–5 Gün)*
**Hedef:** Uygulamayı "laboratuvar demosu"ndan çıkarıp gerçek araçta 1 saat kesintisiz çalışabilen mühendislik ürününe dönüştürmek.

* **Teknik Çıktılar:**
  * **Adaptif FPS Motoru:** Uyanıkken 10 FPS, uyarı/göz kapanmasında 20–24 FPS.
  * **Termal İzleme:** `PowerManager.currentThermalStatus` ile aşırı ısınmada otomatik yük kısma.
  * **Gece / Düşük Işık Modu:** Kare parlaklık (luma) ölçümü + gece görüşünü bozmayan **yumuşak kırmızı/amber çerçeve ışığı** + yetersiz ışık sesli bildirimi.
  * **Kapsamlı Test & Benchmark Matrisi:** Farklı senaryolarda (gözlüklü, güneş gözlüklü, gündüz, loş ışık, yan profil, şapkalı) doğruluk, ortalama çıkarım gecikmesi (ms), RAM (MB) ve 30 dk pil tüketimi (%) ölçümü.
  * *(Opsiyonel)* Döngüsel 30 sn'lik kara kutu klip kilitleme.
* **Neyi Daha İyi Yapabiliriz?**
  * Uygulama içine gizli bir **Benchmark Kaydedici** koyup CSV olarak FPS/Latency/Sıcaklık verisi almak → Sunum slaytına kendi ölçtüğün gerçek grafiği koymak jüride dev fark yaratır!
* **Neyi Eleyebiliriz?**
  * Güneş gözlüğü altında IR olmadan göz bebeği görmeye çalışmak (fiziksel olarak imkânsız! Bunun yerine güneş gözlüğü takılıyken sistemin otomatik olarak **baş düşmesi (Pitch) + esneme (MAR) ağırlıklı moda** geçmesi hem çok akıllıca hem dürüst bir mühendislik çözümüdür!).
* **Faz Trade-Off'u:** GPU Delegate bazı Android çipsetlerde (eski MediaTek/Exynos) başlatma hatası verebilir → Uygulama açılışında GPU delegate'i deneyip hata alırsa sessizce **CPU (XNNPACK 4-thread)**'e düşen güvenli fallback mekanizması eklenir.
* **Definition of Done (DoD):** 30 dakikalık kesintisiz çalışmada çökmeme, termal throttling olmadan < 80 ms ortalama çıkarım süresi ve ölçüm tablosunun `BENCHMARKS.md` dosyasına işlenmesi. Tag: `v0.3.0-hardened`.

---

### Faz 4 — Yarışma, Jüri Sunumu & Ürünleşme Paketi *(Tahmini: 3–4 Gün)*
**Hedef:** İdeathon / Hackathon / Teknofest sahnesine kusursuz çıkmak ve repoyu vitrin seviyesine getirmek.

* **Teknik Çıktılar:**
  * Release APK oluşturma (R8/ProGuard optimizasyonu — küçük APK boyutu ve hızlı açılış).
  * Profesyonel GitHub `README.md`: Mimari diyagram, demo GIF/videosu, benchmark sonuçları, kurulum adımları, APK indirme linki (GitHub Releases).
  * 3 Dakikalık Jüri Demo Senaryosu + teknik trade-off soru-cevap kopya kağıdı.
* **Neyi Daha İyi Yapabiliriz?**
  * 60 saniyelik gerçek araç içi (park halinde veya yolcu koltuğundan güvenli çekim!) tanıtım videosu çekip sunuma yedek olarak koymak (sahne ışığı ters gelirse B planı!).
* **Neyi Eleyebiliriz?**
  * Bu aşamada **yeni özellik eklemek kesinlikle yasak** (Feature Freeze) — sadece bug-fix, UX cilası ve demo kararlılığı!
* **Definition of Done (DoD):** `v1.0.0-ideathon` GitHub Release (imzalı APK ekli), demo senaryosunun 5 kez üst üste hatasız prova edilmesi.

---

## 5. Git & GitHub Çalışma Disiplini (Anlık Yükleme Stratejisi)

Projeyi en başından profesyonel bir yazılım mühendisliği reposu gibi yöneteceğiz. Bu aynı zamanda CV'n ve jüri incelemesi için büyük artıdır.

### 5.1. Branch (Dal) Stratejisi
* `main`: **Her zaman derlenen ve çalışan stabil sürüm.** Doğrudan buraya deneysel kod atılmaz; her faz sonunda `dev`'den merge edilir ve tag basılır.
* `dev`: Aktif geliştirme entegrasyon dalı.
* `feat/faz1-camerax-setup`, `feat/faz1-mediapipe-ear`, `fix/low-light-crash`, `perf/adaptive-fps`: Her küçük görev kendi dalında açılır, çalışınca `dev`'e merge edilir ve **anında GitHub'a push'lanır**.

### 5.2. Commit Standardı (Conventional Commits)
Her commit tek bir mantıksal işi yapmalı (günde 1 dev commit yerine 4–6 küçük, anlaşılır push):
* `feat(vision): add MediaPipe Face Landmarker LIVE_STREAM pipeline`
* `feat(drowsiness): implement PERCLOS and dynamic EAR calibration`
* `perf(vision): add adaptive 10-24 FPS frame throttling`
* `test(drowsiness): add unit tests for blink vs micro-sleep filtering`
* `docs(arch): add master plan and trade-off analysis`
* `fix(sensor): filter pocket drop false positives with GPS speed check`

### 5.3. `.gitignore` ve Büyük Dosya Politikası
* Kesinlikle repoya **atılmayacaklar:** `local.properties`, `*.jks` / `*.keystore`, `google-services.json`, `build/`, `.gradle/`, `.idea/` (kişisel ayarlar).
* **ML Modeli (`face_landmarker.task` ~3.7 MB):** Boyutu 5 MB altı olduğu için doğrudan `app/src/main/assets/` içinde Git'te tutulabilir (Git LFS karmaşasına gerek yok) veya Gradle build aşamasında otomatik indirilebilir.

### 5.4. GitHub Organizasyonu
* **Milestones:** `Faz 0`, `Faz 1 - Uyku MVP`, `Faz 2 - Kaza & SOS`, `Faz 3 - Performans`, `Faz 4 - Demo Release`.
* **Labels:** `feature`, `bug`, `perf`, `trade-off`, `demo-critical`, `test`.
* **GitHub Actions CI:** Her push'ta otomatik `assembleDebug` + `testDebugUnitTest` çalışır; bozuk kod anında yakalanır.

---

## 6. Önerilen Android Proje Klasör Yapısı

```text
app/src/main/java/com/gozcuyol/app/
├── core/
│   ├── audio/          # TTS, siren alarm, ses odağı (AudioFocus) yönetimi
│   ├── camera/         # CameraX kurulumu, luma ölçümü, adaptif FPS kontrolü
│   ├── ml/             # MediaPipe Face Landmarker sarmalayıcı (GPU -> CPU fallback)
│   ├── sensor/         # İvmeölçer, jiroskop, GPS ve termal izleyici
│   └── sms/            # SmsManager / SOS gönderici ve simülasyon modu
├── domain/
│   ├── model/          # FaceMetrics, DrowsinessState, CrashEvent, DriveSession
│   ├── detector/       # DrowsinessDetector (saf Kotlin - %100 unit test edilebilir)
│   │                   # CrashDetector (sensör füzyonu - %100 unit test edilebilir)
│   └── scoring/        # 0-100 Sürüş Güvenlik Skoru hesaplayıcı
├── data/
│   ├── local/          # Room Database, DAO, Entity, DataStore (ayarlar/acil kişi)
│   └── repository/     # DriveSessionRepository
├── service/
│   └── DrivingMonitorService.kt  # Foreground Service (arka plan güvenliği)
└── ui/
    ├── cockpit/        # Ana sürüş ekranı (Sürüş Modu + Mühendis/Demo Overlay)
    ├── sos/            # 15 sn Kaza Geri Sayım ekranı
    ├── history/        # Sürüş geçmişi & skor grafikleri
    ├── settings/       # Acil kişi, eşik hassasiyeti, demo simülasyon ayarları
    └── theme/          # AMOLED siyah odaklı Compose teması
```

---

## 7. Kilitlenen Mimari & Proje Kararları (Onaylandı)

| # | Konu | Kilitlenen Karar | Gerekçe |
|---|---|---|---|
| 1 | **Teknoloji Stack'i** | **Native Kotlin + Jetpack Compose** | Kamera, MediaPipe Edge AI, 50 Hz sensör ve Foreground Service'e sıfır köprü gecikmesiyle doğrudan erişim; Google'ın güncel resmi Android standardı. |
| 2 | **Test Cihazı & Ortam** | Fiziksel Android telefon + macOS (`git`, `gh`, `brew` kurulu; **JDK 17 + Android Studio + Android SDK/ADB** kurulacak) | Kamera, ivmeölçer ve ML gecikmesi gerçek cihazda doğrulanacak. |
| 3 | **Minimum Android Sürümü** | `minSdk = 26` (Android 8.0+), `targetSdk = 35` | Aktif Android cihazların %95+'ını kapsar; modern bildirim kanalları ve CameraX desteği temizdir. |
| 4 | **SOS (Acil Bildirim) Mimarisi** | **Build Flavors Hibrit Modeli:** `competition` (APK/Yarışma: doğrudan internetsiz `SmsManager`) + `playstore` (Play Store uyumlu SMS ekranı / çevrimiçi bildirim fallback) | Hem ideathonda %100 internetsiz gerçek hayat senaryosu çalışır hem ileride Play Store reddi yenmez; tek bir `SosDispatcher` arayüzüyle temiz ayrılır. |
| 5 | **Kara Kutu Video Kaydı** | **Faz 3'te opsiyonel özellik** olarak tutulacak (30 sn döngüsel tampon, kaza anında kilitleme) | Faz 1–2'yi sade ve hızlı tutar; Faz 3'te isteğe bağlı açılıp kapanabilen güçlü bir artı değer ekler. |
| 6 | **Takvim / Yarışma Baskısı** | Sabit yakın tarih yok — Faz 0 → Faz 4 arası temiz mühendislik temposu | Acele spagetti kod yerine sürdürülebilir, testli, CV/jüri vitrinlik mimari. |
| 7 | **GitHub Repo** | `gozcuyol-android` (**Public**) | Portföy, jüri incelemesi ve açık mühendislik geçmişi için public. |
