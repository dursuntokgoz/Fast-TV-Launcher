# Android Tv Launcher

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş, **ATV Launcher** tasarım dilinde ultra hafif, reklamsız ve kumandadaki **Sesli Asistan (Google Assistant)** tuşunu aktif tutan 2 aşamalı özel ana ekran başlatıcısı.

## Ekran Görüntüleri
*(GitHub Actions Android TV emülatör iş akışı tarafından otomatik üretilir)*

### 1. Aşama — Ana Ekran (Duvar Kağıdı + TV Kanalları + 6 Sütun Favoriler)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Home x2)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### Özel Koyu TV Bağlam Menüsü
![Bağlam Menüsü](screenshots/stage3_menu.png)

## Özellikler
- **Sesli Asistan Koruması:** `com.google.android.katniss` servisine dokunulmaz; kumandadaki Asistan/Arama tuşları ve üst çubuktaki Mikrofon ikonu doğrudan Google Asistan'ı başlatır.
- **2 Aşamalı Tasarım:**
  - **1. Aşama (Ana Ekran):** 4 dahili 1080p sinematik duvar kağıdı (+ `/sdcard/Download/wallpaper.jpg`), TV Kanalları & Android AppWidget alanı ve en altta **6 sütunlu Favoriler**.
  - **2. Aşama (Tüm Uygulamalar):** Home tuşuna 2 kez basınca tüm uygulamalar yan yana ve alt alta ızgara halinde açılır.
- **Büyük Dikdörtgen Kartlar & Köşe Fade:** Büyük dikdörtgen ikon/banner kartları, yumuşak köşe fade efekti ve kartın hemen altında uygulama ismi.
- **Widget Desteği:** Dahili **TV Kanalları** şeridi, **Sistem Bilgisi (RAM/Depolama)** ve standart **Android AppWidgetHost** desteği.

## Derleme ve Kurulum
```bash
chmod +x build.sh install_and_activate.sh restore_stock_launcher.sh
./build.sh
./install_and_activate.sh <TV_IP>:5555
```
