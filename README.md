# Android Tv Launcher (v2.0)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş, modern, tamamen özelleştirilebilir, **Sesli Asistan (Google Assistant)** tuşunu aktif tutan 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri
*(GitHub Actions Android TV emülatör iş akışı tarafından otomatik üretilir)*

### 1. Aşama — Ana Ekran (Saat + Canlı Hava Durumu + OTT & TV Kanalları + 6 Sütun Favoriler)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Home x2 — Özel 2D Sıralama)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### Canlı Önizlemeli Sağ Ayar Çekmecesi
![Ayar Çekmecesi](screenshots/stage3_settings.png)

### Canlı Kaydırarak Konum Değiştirme (Taşıma Modu)
![Taşıma Modu](screenshots/stage4_move_mode.png)

## Özellikler (v2.0)
- **Sesli Asistan Koruması:** `com.google.android.katniss` servisine dokunulmaz; kumandadaki Asistan/Arama tuşları ve üst çubuktaki Mikrofon ikonu doğrudan Google Asistan'ı başlatır.
- **Canlı Kaydırarak Konum Değiştirme (Taşıma Modu):** Hem *Favoriler*, hem *Tüm Uygulamalar* (2D ızgara) hem de *OTT Kanalları* üzerinde uzun basıp **Konumu Değiştir (Taşı)** seçerek yön tuşlarıyla istediğiniz konuma kaydırabilir, OK ile sabitleyebilirsiniz.
- **Canlı Önizlemeli Görünüm Stüdyosu (Sağ Çekmece):**
  - **Köşe Şekli:** Köşeli (`4dp`) / Yumuşak (`12dp`) / Yuvarlak (`24dp`)
  - **Kart Biçimi & Yüzeyi:** Dikdörtgen / Kare, ikondan otomatik çıkarılan olgun koyu marka rengi / Koyu Cam / Şeffaf
  - **Sütun & Etiket & Odak Rengi:** Favoriler ve Uygulamalar için ayrı `4–7` sütun seçimi, etiket görünürlüğü ve odak rengi
- **Saat & Otomatik Konumlu Canlı Hava Durumu:** Open-Meteo ve otomatik IP konum tespiti (+ ayarlardan manuel şehir seçimi / arama) ile çalışan Hero Saat & Hava Durumu widget'ı.
- **Kullanıcı Duvar Kağıdı Seçici:** Android sistem dosya seçici (`ACTION_OPEN_DOCUMENT`) veya dahili TV/USB görsel tarayıcı ile kendi fotoğrafınızı arka plan yapma + ayarlanabilir karartma seviyesi.
- **Widget Desteği:** Kaydırılabilir **OTT & TV Kanalları** şeridi, **Sistem Bilgisi** ve standart **Android AppWidgetHost** desteği.

## Derleme ve Kurulum
```bash
chmod +x build.sh install_and_activate.sh restore_stock_launcher.sh
./build.sh
./install_and_activate.sh <TV_IP>:5555
```
