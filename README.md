# Android Tv Launcher (v3.0)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş, modern sinematik tasarımlı, tamamen özelleştirilebilir, **Sesli Asistan (Google Assistant)** tuşunu aktif tutan 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri (`1920x1080` — Android TV Emülatörü CI)
*(GitHub Actions Android TV emülatör iş akışı tarafından her sürümde otomatik üretilir)*

### 1. Aşama — Ana Ekran (Hero Saat + Türkçe Tarih + Sınırsız Hava Durumu + OTT & Favoriler)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Home x2 — Stüdyo Aydınlatmalı 2D Izgara)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### Yüzen Füme Cam Ayar Stüdyosu
![Ayar Stüdyosu](screenshots/stage3_settings.png)

### Canlı Kaydırarak Konum Değiştirme (Taşıma Modu)
![Taşıma Modu](screenshots/stage4_move_mode.png)

### Canlı Önizlemeli Görünüm ve Grid Kontrolleri
![Görünüm ve Grid](screenshots/stage5_appearance.png)

## Özellikler (v3.0)
- **Sesli Asistan Koruması:** `com.google.android.katniss` servisine dokunulmaz; kumandadaki Asistan/Arama tuşları ve üst kapsüldeki Mikrofon ikonu doğrudan Google Asistan'ı başlatır.
- **Sinematik Arayüz ve Çok Katmanlı Kart Motoru (`PremiumTileView`):** İkon paletinden üretilen koyu stüdyo gradyanı, ikon arkasında radyal ortam ışığı, iç yuvarlatılmış ikon çerçevesi (squircle), 1dp üst ayna parlama kenarı ve yaylı odak yükselmesi.
- **5 Duraklı Atmosferik Karartma & Sınırsız Widgetlar:** Üstte tam açık gökyüzü/manzara, altta zengin zemin kontrastı, Türkçe tarihli (`SimpleDateFormat("tr")`) Hero saat ve çerçevesiz yüzen canlı hava durumu (otomatik IP konum + manuel şehir arama).
- **Canlı Kaydırarak Konum Değiştirme (Taşıma Modu):** *Favoriler*, *Tüm Uygulamalar* (2D ızgara) ve *OTT Kanalları* üzerinde uzun basıp **Konumu Değiştir (Taşı)** seçerek ikonu kapatmayan ışıklı çerçeveyle yön tuşlarıyla kaydırabilir, OK ile sabitleyebilirsiniz.
- **Yüzen Füme Cam Ayar Stüdyosu:** Canlı önizlemeli köşe şekli (`Köşeli` / `Yumuşak` / `Yuvarlak`), kart biçimi (`Dikdörtgen` / `Kare`), kart yüzeyi (`Stüdyo Renk` / `Obsidyen Cam` / `Şeffaf`), ayrı `4–7` sütun sayısı, görsel odak renk seçici, açma/kapama anahtarları ve cihaz/USB duvar kağıdı seçici.

## Derleme ve Kurulum
```bash
chmod +x build.sh install_and_activate.sh restore_stock_launcher.sh
./build.sh
./install_and_activate.sh <TV_IP>:5555
```
