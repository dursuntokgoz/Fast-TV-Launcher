# Android Tv Launcher (v4.0 — Liquid Cinema)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş; donanımdan bağımsız gerçek bulanık cam (`WallpaperBlurEngine`), odak rengine göre tepki veren dinamik ortam ışığı, yüzen buzlu cam dock, özelleştirilebilir yazı boyutu ve **Sesli Asistan (Google Assistant)** koruma özelliklerine sahip modern 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri (`1920x1080` — GitHub Actions Android TV Emülatörü)
*(Tüm testler ve `1920x1080` ekran görüntüleri GitHub Actions üzerinde `tv_1080p` emülatör profiliyle otomatik üretilir)*

### 1. Aşama — Ana Ekran (Hero Saat + Türkçe Tarih + İnce OTT Medya Hapları + Yüzen Cam Favoriler Dock)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Bokeh Arka Plan + Hızlı Kategori Filtreleri + 3D Parallax Kartlar)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### Gerçek Bulanık Cam Ayar Stüdyosu (`Özelleştir`)
![Ayar Stüdyosu](screenshots/stage3_settings.png)

### Canlı Kaydırarak Konum Değiştirme (Taşıma Modu)
![Taşıma Modu](screenshots/stage4_move_mode.png)

### Görünüm, Ana Ekran Düzeni ve Yazı Boyutu Özelleştirme
![Görünüm ve Grid](screenshots/stage5_appearance.png)

### Görsel Duvar Kağıdı Galerisi & Atmosfer Efektleri
![Duvar Kağıdı Galerisi](screenshots/stage6_wallpaper.png)

---

## v4.0 Özellikleri
- **Gerçek Bulanık Cam Motoru (`WallpaperBlurEngine`):** Harici kütüphane olmadan `240x135` ölçeğinde tek seferlik 3 geçişli StackBlur önbelleğiyle API 26–34 arası tüm TV'lerde 60 fps sabit performansla gerçek buzlu cam paneller (Dock, İnce OTT Hapları, Üst Kapsül, Ayar Stüdyosu) üretir.
- **Yazı Boyutu Özelleştirme:** *Küçük (`0.88x`)*, *Normal (`1.00x`)*, *Büyük (`1.14x`)* ve *Çok Büyük (`1.28x`)* seçenekleriyle ana ekran saati, hava durumu, bölüm başlıkları, kart etiketleri ve ayar stüdyosu ölçeğini 3 metre (`10-foot UI`) izleme mesafesine göre anlık ölçekler.
- **3 Farklı Ana Ekran Düzeni:** *Cam Dock* (yüzen buzlu cam Favoriler Dock + ince OTT medya hapları), *Minimal Dock* (sadece alt dock + tam açık manzara) ve *Çift Kart*.
- **Dinamik Ortam Işığı & 2. Aşama Bokeh:** Kumanda odaklandığında arka plana yumuşak marka rengi ortam ışığı yayılır; *Tüm Uygulamalar* açıldığında arka plan okunabilirliği artırmak için yumuşak bokeh bulanıklığına geçer ve üstte `Tümü | Favoriler | Medya & TV` filtreleri sunar.
- **Kartlarda 3D Parallax Yükselme & Parlaklık Dengeleme:** Odakta ikon çerçevesi arka yüzeyden bağımsız yükselir, köşegensel cam ışık süpürmesi geçer ve aşırı parlak sistem banner'ları koyu stüdyo paletiyle otomatik dengelenir.
- **Görsel Duvar Kağıdı Galerisi & Kullanıcı Seçici:** 2 sütunlu dahili önizleme galerisine ek olarak sistem dosya seçici (`ACTION_OPEN_DOCUMENT`) ve TV/USB tarayıcısı (`Download`, `Pictures`, `DCIM`, `/storage/*`) ile kendi görsellerinizi ekleyebilirsiniz.
- **Sesli Asistan Koruması:** `com.google.android.katniss` ve kumanda Asistan/Arama tuşları (`219`, `231`, `84`) kesintisiz aktif tutulur.
- **Canlı Taşıma Modu:** Favoriler, Tüm Uygulamalar ve OTT şeridinde ikona uzun basıp *Konumu Değiştir (Taşı)* seçerek yön tuşlarıyla yer değiştirebilirsiniz.

## Derleme ve Test
```bash
chmod +x build.sh
./build.sh
```
> APK derlemesi ve `tv_1080p` emülatör görsel doğrulamaları [`.github/workflows/build-and-screenshot.yml`](.github/workflows/build-and-screenshot.yml) iş akışı üzerinden otomatik çalıştırılır.
