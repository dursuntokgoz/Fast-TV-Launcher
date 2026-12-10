# Android Tv Launcher (v5.0)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş; ferah ışık buketi (bokeh) duvar kağıdı, çerçevesiz üst durum çubuğu, sağa hizalı yüzen saat + **5 günlük hava durumu**, tam dolu (`full-bleed`) 16:9 uygulama kartları, **canlı uygulama arama**, **uzun basarak gizleme / gizliliği kaldırma** ve **Sesli Asistan (Google Assistant)** koruma özelliklerine sahip modern 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri (`1920x1080` — GitHub Actions Android TV Emülatörü)
*(Tüm derlemeler, arayüz doğrulamaları ve `1920x1080` ekran görüntüleri GitHub Actions üzerinde `tv_1080p` emülatör profiliyle otomatik üretilir)*

### 1. Aşama — Ana Ekran (Işık Buketi Bokeh + Çerçevesiz Üst Çubuk + Sağa Hizalı Saat & 5 Günlük Hava Durumu + 5×2 Tam Dolu Grid)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Canlı Arama Kutusu + Hızlı Filtreler + Tam Dolu Canlı Kartlar)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### Canlı Uygulama Arama (`Tüm Uygulamalar`)
![Canlı Uygulama Arama](screenshots/stage7_search.png)

### Uygulama Gizleme, Gizli Uygulamaları Gösterme (`GİZLİ`) & Gizliliği Kaldırma
![Gizli Uygulama Yönetimi](screenshots/stage8_hidden_apps.png)

### Buzlu Cam Ayar Stüdyosu (`Özelleştir`)
![Ayar Stüdyosu](screenshots/stage3_settings.png)

### Canlı Kaydırarak Konum Değiştirme (Taşıma Modu)
![Taşıma Modu](screenshots/stage4_move_mode.png)

### Görünüm, Ana Ekran Düzeni, Köşe Şekli ve Yazı Boyutu Özelleştirme
![Görünüm ve Grid](screenshots/stage5_appearance.png)

### Görsel Duvar Kağıdı Galerisi (`Işık Buketi` + Manzara & Özel Görsel Seçici)
![Duvar Kağıdı Galerisi](screenshots/stage6_wallpaper.png)

---

## v5.0 Özellikleri
- **Ferah & Çerçevesiz Ana Ekran Tasarımı:** Koyu dock çerçevesi ve karanlık ikon kutuları olmadan, ışıklı bokeh arka plan üzerinde doğrudan süzülen keskin köşeli (`4dp`) tam dolu 16:9 uygulama kartları (varsayılan 5×2 düzeni; 4–7 sütun, köşe şekli ve isteğe bağlı Cam Dock özelleştirilebilir).
- **Sağa Hizalı Saat + 5 Günlük Canlı Hava Durumu:** Open-Meteo API ve otomatik IP konum tespiti (veya manuel şehir arama) ile güncel sıcaklık, en yüksek/düşük, nem oranı, çok katmanlı özel çizim hava durumu ikonları ve 5 günlük Türkçe tahmin şeridi.
- **Tam Dolu (`Full-Bleed`) Uygulama Kartları:** Android TV banner desteği olan uygulamalar kartı kenardan kenara tam doldurur; yalnızca kare simgesi bulunan standart Android uygulamaları ise markasına uygun canlı renk veya inci-gümüş zemin üzerinde yatay TV kartına dönüştürülür.
- **Tüm Uygulamalar'da Canlı Arama Kutusu:** Uygulama adı veya paket adına göre Türkçe büyük/küçük harf duyarlı anlık filtreleme, tek tuşla temizleme (`✕`) ve kumanda D-Pad uyumlu gezinme.
- **Uygulama Gizleme ve Gizliliği Kaldırma Akışı:**
  1. Herhangi bir uygulamaya uzun basıp **Uygulamayı Gizle** seçeneğiyle uygulamayı Tüm Uygulamalar ve Ana Ekran'dan gizleyin.
  2. **Özelleştir → Uygulama & Sistem → Gizli Uygulamaları Göster** anahtarını açarak gizli uygulamaları `GİZLİ` etiketiyle görüntüleyin.
  3. Gizli uygulamanın üzerine uzun basıp **Uygulamanın Gizliliğini Kaldır** seçeneğiyle tek adımda geri alın.
- **Yazı Boyutu & Kapsamlı Özelleştirme:** *Küçük (`0.88x`)*, *Normal (`1.00x`)*, *Büyük (`1.14x`)* ve *Çok Büyük (`1.28x`)* yazı ölçeği; köşe şekli (*Köşeli / Yumuşak / Yuvarlak*), kart biçimi (*Dikdörtgen / Kare*), kart yüzeyi (*Canlı Kart / Buzlu Cam / Şeffaf*), etiket modu, odak rengi, isteğe bağlı OTT & TV Kanalları şeridi ve Android AppWidget desteği.
- **Duvar Kağıdı Galerisi & Kullanıcı Seçici:** Varsayılan **Işık Buketi (Bokeh)** duvar kağıdına ek olarak 6 dahili tema, sistem dosya seçici (`ACTION_OPEN_DOCUMENT`) ve TV/USB klasör tarayıcısı (`Download`, `Pictures`, `DCIM`, `/storage/*`).
- **Sesli Asistan Koruması & Canlı Taşıma Modu:** `com.google.android.katniss` ve kumanda Asistan/Arama tuşları (`219`, `231`, `84`) kesintisiz aktif kalır; Favoriler, Tüm Uygulamalar ve OTT şeridinde uzun basıp *Konumu Değiştir (Taşı)* ile yön tuşlarıyla yer değiştirilebilir.

## Derleme ve Test
```bash
chmod +x build.sh
./build.sh
```
> APK derlemesi, otomatik arayüz doğrulamaları ve `tv_1080p` emülatör ekran görüntüleri [`.github/workflows/build-and-screenshot.yml`](.github/workflows/build-and-screenshot.yml) iş akışı üzerinden otomatik çalıştırılır.
