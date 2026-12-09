# Android TV & Google TV Launcher (ATV Tasarımı)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş, **ATV Launcher** tasarım dilinde ultra hafif, reklamsız ve kumandadaki **Sesli Asistan (Google Assistant)** tuşunu aktif tutan özel ana ekran başlatıcısı.

## Özellikler
- **Sesli Asistan Koruması:** `com.google.android.katniss` servisine dokunulmaz; kumandadaki Asistan/Arama tuşları (`KEYCODE_ASSIST`, `KEYCODE_VOICE_ASSIST`, `KEYCODE_SEARCH`) ve üst çubuktaki **Sesli Asistan** butonu doğrudan Google Asistan'ı başlatır.
- **ATV Launcher Tasarımı:**
  - Reklamsız, temiz gradyan duvar kağıdı (4 farklı tema)
  - Üst çubukta Sesli Asistan, Ayarlar, Ağ durumu (Wi-Fi/Ethernet) ve canlı Saat/Tarih
  - TV Banner (16:9) + Sideload (mobil/box) uygulama ikon desteği
  - **Favoriler** sırası ve **Tüm Uygulamalar** ızgarası (4 / 5 / 6 sütun seçimi)
  - Uzun basma (`OK` basılı tutma veya `Menu` tuşu) ile Favoriye ekleme, taşıma, gizleme, uygulama bilgisi ve kaldırma
- **Ultra Hafif:** Harici ağır kütüphane olmadan saf Android SDK ile derlenir (~15–25 MB RAM kullanımı).

## Derleme ve Kurulum
```bash
chmod +x build.sh install_and_activate.sh restore_stock_launcher.sh
./build.sh
./install_and_activate.sh 192.168.2.119:5555
```

## Fabrika Başlatıcısına Geri Dönme
```bash
./restore_stock_launcher.sh 192.168.2.119:5555
```
