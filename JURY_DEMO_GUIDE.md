# GözcüYol — 3 Dakikalık Jüri Demo Senaryosu & Teknik Soru-Cevap Kopya Kağıdı

> Bu rehber, ideathon / hackathon / Teknofest / TÜBİTAK jürilerinin önünde **3 dakikada sıfır aksaklıkla canlı demo yapmak** ve gelen en zorlu mühendislik sorularını **trade-off bilinciyle** yanıtlamak için hazırlanmıştır.

---

## 1. Sahneye Çıkmadan 2 Dakika Önce (Hazırlık Kontrol Listesi)
1. Telefonu **Uçak Moduna** al *(internetsiz Edge AI olduğunu kanıtlamak için!)*.
2. `scrcpy --always-on-top` ile telefon ekranını sunum ekranına/projektöre yansıt.
3. GözcüYol → **Ayarlar** → Acil Kişi kısmına demo numarası (ör. kendi ikinci numaran) kaydet; **Kara Kutu** ve **Gece 620nm** açık olsun.
4. Kokpit'te **Demo Overlay**'i açık bırak.
5. **B Planı:** Sahne ışığı çok tersse telefon ekranındaki **"Uyku"** ve **"Kaza 5G"** simülasyon butonları *gerçek* `DrowsinessDetector` ve `CrashDetector` motorlarına sentetik veri enjekte ederek tüm akışı canlı çalıştırır.

---

## 2. 3 Dakikalık Akış (Saniye Saniye)

### `0:00 – 0:30` | Problem & Hook (Dikkat Çekme)
* *"100 km/sa hızla giderken gözünüzün sadece **2 saniye** kapanması, aracın **55 metre boyunca sürücüsüz** gitmesi demektir."*
* *"Yeni lüks araçlarda ₺50.000+ maliyetli DMS ve eCall sistemleri var; ama Türkiye'deki araçların yaş ortalaması 14'ün üzerinde. **GözcüYol**, herkesin cebindeki standart bir Android telefonu **sıfır ek donanım ve sıfır internetle** gerçek zamanlı bir ADAS güvenlik ünitesine çeviriyor."*

### `0:30 – 1:30` | Canlı Demo 1: Uyku, Kalibrasyon & Gözlük Dayanıklılığı
1. **Uçak Modunu göster** → **"Sürüş Takibini Başlat"**a bas.
2. İlk 3 saniyede **kişiye özel kalibrasyon çubuğunu** göster (*"Her insanın göz açıklığı ve optik gözlüğü farklı; sabit eşik yerine dinamik `EAR_base` çıkarıyoruz"*).
3. Ekranda canlı **478 yüz noktası, EAR, PERCLOS, Pitch ve gecikme (`ms`)** değerlerini göster.
4. **Normal göz kırp** (*"450 ms altı göz kırpma ve gülümseme filtrelenir — yanlış alarm yok"*).
5. **Gözlerini 1,6 saniye kapat (veya "Uyku" butonuna bas)** → **Kırmızı yanıp sönen çerçeve + siren + Türkçe sesli uyarı** patlar!
   * *Bonus şov:* Arka planda müzik çalıyorsa `AudioFocus` sayesinde müziğin otomatik durduğunu vurgula!
6. **Gözlerini 1 sn aç** → Alarm otomatik susar.

### `1:30 – 2:15` | Canlı Demo 2: Spotify/Maps Üstünde PiP + Kaza Füzyonu & Kara Kutu
1. Üstteki **"Mini"** tuşuna bas (veya ana ekrana çık) → GözcüYol **PiP köşe penceresine** küçülür: *"Sürücü Google Maps veya Spotify kullanırken kamera ve uyku takibi kesintisiz devam eder."*
2. Uygulamaya dön → **"Kaza 5G"** butonuna bas → **15 saniyelik tam ekran SOS geri sayımı**, siren, tepe `5.2G` ve GPS koordinat linki görünür → **"İYİYİM — İPTAL ET"**e bas.
3. **"Bitir & Kaydet"**e bas → **Raporlar** sekmesine geç → Room veritabanına az önce kaydedilen **0–100 Sürüş Güvenlik Skoru** kartını göster.

### `2:15 – 3:00` | Mühendislik Farkı & İş Modeli
* *"B2C bireysel sürüm ücretsiz; gelir modelimiz **lojistik/servis filolarına B2B güvenlik paneli** ve **sigorta şirketlerine B2B2C kasko indirimi ortaklığı**."*
* *"29 otomatik birim testi, iki ayrı Build Flavor (`competition` & `playstore`) ve yeşil GitHub Actions CI ile bugün kurulup yola çıkılabilir durumda."*

---

## 3. Jürinin Soracağı En Zor 10 Teknik Soru & Hazır Cevaplar

1. **"Gece zifiri karanlıkta telefon kamerası sürücüyü nasıl görecek? IR sensör yok."**
   * *Cevap:* Donanım sınırının farkındayız. Kabin ışığı (`luma < 55`) düştüğünde sürücünün gece görüşünü bozan beyaz ışık yerine **uçak kokpit standardı 620 nm kırmızı çerçeve ışığı** + CameraX `+2 EV` exposure desteği devreye girer. Zifiri karanlıkta ise kullanıcıya dürüstçe sesli uyarı verir; B2B filo v2.0 sürümünde harici ₺300'lük USB-C IR kamera (UVC) desteği planlıyoruz.
2. **"Güneş gözlüğü veya optik gözlük takanlarda ne oluyor?"**
   * *Cevap:* Şeffaf optik gözlükte 3 sn kişiye özel kalibrasyon + tek karelik far parlamalarını söndüren **EMA spike filtresi** ile normal çalışır. Koyu güneş gözlüğünde ise göz/yanak parlaklık kontrastından (`eyeToCheekLumaRatio < 0.48`) bunu **otomatik algılayıp** yanlış göz alarmını kapatır ve hassas **Baş Düşmesi (14° / 900 ms) + Esneme** moduna geçer.
3. **"Telefon tutucudan düşerse veya kasise girerse yanlışlıkla 112/aileye kaza SMS'i atmaz mı?"**
   * *Cevap:* Hayır. 3 aşamalı sensör füzyonu kullanıyoruz (`CrashDetector`): (1) G-kuvveti + jiroskop darbesi, (2) GPS hızının gerçekten `≥25 km/sa`'ten ani düşmesi (dururken düşme ve hızın sabit kaldığı kasisler otomatik elenir!), (3) 15 saniyelik sesli iptal geri sayımı.
4. **"Google Play Store `SEND_SMS` iznine izin vermiyor, mağazaya nasıl çıkacaksınız?"**
   * *Cevap:* Bunu mimari seviyede **Gradle Build Flavors** ile çözdük: `competition` flavor'ı yarışma/filo APK'sı için doğrudan `SmsManager` içerirken, `playstore` flavor'ı manifestinde `SEND_SMS` iznini dahi barındırmaz ve Play Store uyumlu `ACTION_SENDTO` + bulut bildirim akışını kullanır.
5. **"Uzun yolda telefon aşırı ısınıp pilini bitirmez mi?"**
   * *Cevap:* 4 katmanlı güç mühendisliği yaptık: (1) `480×360` analiz (%44 daha az piksel, %0 doğruluk kaybı), (2) **Adaptif 10–24 FPS** (uyanıkken 10 FPS → ~%55 daha az yük, uyarıda anında 24 FPS), (3) `PowerManager` + pil °C termal kısıcı ve ≤%20 şarjda değilken **6 FPS Eko Pil Modu**, (4) AMOLED siyah + Sürüş Modunda **%10 otomatik ekran karartma (Auto-Dim)**.
6. **"Yolda sürücü Google Maps veya Spotify açarsa uygulama kapanmıyor mu?"**
   * *Cevap:* Android 11+ kamera gizlilik kısıtını resmi **Picture-in-Picture (PiP)** ile aştık: Kullanıcı başka uygulamaya geçince GözcüYol otomatik mini köşe penceresine küçülüp ön kamerayla izlemeye devam eder; kritik uyku anında **Android AudioFocus** ile Spotify/YouTube'u otomatik durdurup sireni çalar.
7. **"Kara Kutu neden ham MP4 video değil de 1 Hz JPEG tamponu?"**
   * *Cevap:* Hem `Preview + ImageAnalysis + VideoCapture` kombinasyonu orta segment telefonlarda Camera2 3-surface donanım limitine takılır hem de ani çarpışmada güç kesilirse kapanmamış MP4'ün `moov` atomu bozulur. 30 karelik zaman damgalı JPEG + `telemetry.json` **crash-safe**'tir ve diskte `<1,5 MB` yer kaplar.
8. **"Yüz verilerinin KVKK / gizlilik riski nedir?"**
   * *Cevap:* **Privacy-by-Design**: Kamera kareleri asla sunucuya gitmez ve varsayılan olarak diske yazılmaz; yalnızca RAM'de anlık landmark sayılarına dönüştürülüp çöp toplayıcıya bırakılır.
9. **"Neden Flutter veya React Native değil de Native Kotlin + Jetpack Compose?"**
   * *Cevap:* Gerçek zamanlı CameraX `ImageAnalysis` karelerini, MediaPipe JNI çıkarımını, 50 Hz `SensorManager`'ı, `AudioFocus`'u ve PiP'i köprü (bridge) gecikmesi olmadan en düşük bellek/ısı maliyetiyle yönetmek için Native Kotlin + Jetpack Compose seçtik.
10. **"Sürücü benzinlikte mola verirse veya kırmızı ışıkta durursa sürekli öter mi?"**
    * *Cevap:* Hayır — 3 katmanlı Mola & Park sistemimiz var: Gerçek GPS ile 10+ sn `<3 km/sa` duruşta otomatik **Park Bekleme** moduna geçer; ayrıca tek tıkla oturumu kapatmadan **Mola Ver** (15 dk kronometre + kamera/alarm durdurma) ve 2 saat kesintisiz sürüşte otomatik mola önerisi sunar.
