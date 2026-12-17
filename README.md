# Android Tv Launcher (v10.0)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş; ferah ışık buketi (bokeh) duvar kağıdı, çerçevesiz üst durum çubuğu, sağa hizalı yüzen saat + **5 günlük hava durumu**, tam dolu (`full-bleed`) 16:9 uygulama kartları, **v10.0 Zero-Lag & Turbo performans motoru** (`RGB_565` asenkron duvar kağıdı, tembel Stage 2 yüklemesi, `<12 ms` hızlı dönüş, sıfır bellek tahsisli efektler ve önbellekli yazı tipleri), **çoklu dil (`Türkçe / English / Deutsch / Auto`) + `°C/°F` + `24h/12h`**, **HDMI / TV Girişleri hızlı geçişi**, **açılışta otomatik uygulama başlatma**, **akıllı sıralama**, **özel uygulama klasörleri**, **kumanda renkli tuş kısayolları**, **OLED yanma korumalı Ambient ekran koruyucu**, **gece/sinema göz konforu filtresi**, **Çocuk Modu (profil)** ve **Sesli Asistan (Google Assistant)** koruma özelliklerine sahip modern 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri (`1920x1080` — GitHub Actions Android TV Emülatörü)
*(Tüm derlemeler, 18 aşamalı arayüz/fonksiyonel doğrulamalar ve `1920x1080` ekran görüntüleri GitHub Actions üzerinde `tv_1080p` emülatör profiliyle otomatik üretilir)*

### 1. Aşama — Ana Ekran (Işık Buketi Bokeh + Çerçevesiz Üst Çubuk + Sağa Hizalı Saat & 5 Günlük Hava Durumu + 5×2 Tam Dolu Grid)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Canlı Arama + Akıllı Sıralama `↕ Özel/A–Z/Sık Kullanılan/Son Açılan` + Kategori Filtreleri)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### v7.0 Global Çoklu Dil (`English`), `°F` Sıcaklık & `12h` Saat Modu
![Global İngilizce Modu](screenshots/stage15_global_en.png)

### v8.0–v10.0 Sistem & Güç Özellikleri (Dil, Turbo Modu, Açılış Uygulaması, HDMI Girişleri, Klasörler, Kumanda Kısayolları, Çocuk Modu & Tanılama)
![v10.0 Sistem Paneli](screenshots/stage17_v10_system.png)

### v9.0 OLED Yanma Korumalı Ambient Ekran Koruyucu
![Ambient Ekran Koruyucu](screenshots/stage18_ambient.png)

### Uygulama Bazlı "Kartı Özelleştir" Stüdyosu (Özel İsim, Renk Paleti & 16:9 Banner)
![Kartı Özelleştir Stüdyosu](screenshots/stage10_tile_custom.png)

### Buzlu Cam Ayar Stüdyosu (`Özelleştir`)
![Ayar Stüdyosu](screenshots/stage3_settings.png)

### Canlı Kaydırarak Konum Değiştirme (Taşıma Modu)
![Taşıma Modu](screenshots/stage4_move_mode.png)

### Görünüm, Ana Ekran Düzeni, Köşe Şekli, Yazı Boyutu, Gece Filtresi & Özel Bölümler
![Görünüm ve Grid](screenshots/stage5_appearance.png)

### Görsel Duvar Kağıdı Galerisi (`Işık Buketi` + Manzara & Özel Görsel Seçici)
![Duvar Kağıdı Galerisi](screenshots/stage6_wallpaper.png)

### Canlı Uygulama Arama & Gizli Uygulama Yönetimi
![Canlı Uygulama Arama](screenshots/stage7_search.png)
![Gizli Uygulama Yönetimi](screenshots/stage8_hidden_apps.png)

### Beyaz İkon Kontrastı (`TV Ayarlar`), Çoklu Aktivite Çözümleme & Otomatik Kaldırma
![v6.1 İkon ve İsim Doğrulaması](screenshots/stage14_v61_icons_labels.png)
![v6.1 Otomatik Kaldırma](screenshots/stage14_after_uninstall.png)

---

## Sürüm Geçmişi (v7.0 → v10.0)

### v10.0 — Zero-Lag Engine, Performans Tanılama & v10 Yedekleme
- **Önbellekli Yazı Tipi Motoru (`UiFonts`):** Kart oluşturma ve D-Pad odak değişimlerinde tekrarlanan yerel `Typeface.create()` çağrıları kaldırılarak GC baskısı ve odak gecikmesi azaltıldı.
- **Performans & Tanılama Paneli:** *Ayarlar → Uygulama & Sistem → Performans & Tanılama* altında canlı Soğuk Açılış süresi (`ms`), Son Dönüş süresi (`ms`), aktif Turbo Motor durumu, Boş/Toplam RAM, klasör/profil özeti ve tek tıkla **Önbelleği Yenile (Cache Rebuild)**.
- **JSON Yedekleme v10:** Tüm v7–v10 ayarları (dil, birimler, Turbo modu, açılış uygulaması, klasörler, çocuk modu, kumanda kısayolları, gece filtresi, ekran koruyucu) tek JSON dosyasında yedeklenir ve geri yüklenir (v6 yedekleriyle geriye dönük uyumlu).
- **18 Aşamalı Otomatik CI Doğrulama:** Tüm 14 mevcut test korunarak 4 yeni v7–v10 doğrulama aşaması eklendi; sıfır derleyici uyarısı ve sıfır Logcat çökmesi.

### v9.0 — OLED Ambient Ekran Koruyucu, Gece/Sinema Filtresi & Çocuk Modu
- **OLED Yanma Korumalı Ambient Ekran Koruyucu (`AmbientScreensaverOverlay`):** Saf siyah zemin üzerinde her 20 saniyede nazikçe yer değiştiren minimalist saat, tarih ve hava durumu. İsteğe bağlı hareketsizlik süresi (`Kapalı / 2 dk / 5 dk / 10 dk`) veya tek tıkla anında başlatma; herhangi bir kumanda tuşuyla anında uyanır.
- **Gece / Sinema Göz Konforu Filtresi:** Sıfır GPU shader maliyetli hafif gece (`Hafif Gece`) ve karanlık (`Sinema`) ekran karartma katmanı.
- **Çoklu Profil — Çocuk Modu (`ProfileManager`):** Sadece seçilen çocuk dostu uygulamaların göründüğü güvenli profil; tek tıkla Standart/Çocuk profili geçişi.

### v8.0 — Özel Klasörler, Son Açılanlar & Kumanda Kısayol Tuşları
- **Özel Uygulama Klasörleri (`FolderManager`):** *Sinema*, *Spor*, *IPTV* gibi özel klasörler oluşturma, uzun basma menüsünden uygulamaları klasöre ekleme/çıkarma ve tek tıkla başlatma.
- **Kumanda Renkli Tuş Kısayolları:** TV kumandasındaki `Kırmızı / Yeşil / Sarı / Mavi` tuşlarını `RAM Temizle`, `HDMI Girişleri`, `Son Açılanlar`, `Uygulama Arama`, `Özel Klasörler` veya `Ekran Koruyucu` eylemlerine atama.
- **Hızlı Son Açılanlar Listesi:** En son kullanılan uygulamalara tek tuşla erişim.

### v7.0 — Global Yetenekler & Turbo Performans Motoru
- **Turbo Performans Motoru:**
  - **Tembel (`Lazy`) 2. Aşama:** Soğuk açılışta gizli *Tüm Uygulamalar* kartları (25–120 adet) gereksiz yere üretilmez; ilk geçişte tek seferde oluşturulup önbelleklenir.
  - **İmza Tabanlı Hızlı `onResume()`:** Uygulamadan dönüşte değişmeyen duvar kağıdı ve widget katmanları yeniden çizilmez.
  - **Asenkron `RGB_565` Duvar Kağıdı:** `1920×1080` duvar kağıdı bellek tüketimi ~8.3 MB'dan ~4.1 MB'a yarı yarıya düşürüldü.
  - **Sıfır Bellek Tahsisli Odak Parlaması (`RimOverlayView`):** Her karede `new LinearGradient` yerine önceden ayrılmış shader + `Matrix.setTranslate`.
  - **Otomatik Düşük-RAM Turbo Modu:** `<= 2 GB` RAM'li TV'lerde otomatik devreye giren `Otomatik / Standart / Ultra Hızlı` performans profilleri.
- **Global Çoklu Dil (`L10n`: Türkçe / English / Deutsch / Auto) + `°C/°F` + `24h/12h` Saat:** Sıfır reflection ile anında canlı dil ve birim geçişi.
- **HDMI / TV Girişleri Hızlı Geçişi (`TvInputHelper`):** Android TV `TvInputManager` ile HDMI 1/2/3, AV ve Canlı TV girişlerine hızlı geçiş.
- **Açılışta Otomatik Uygulama Başlatma (Boot Auto-Launch):** 2 saniyelik `GERİ` ile iptal edilebilir soğuk açılış uygulaması.
- **Akıllı Sıralama (`AppUsageTracker`):** *Tüm Uygulamalar* ekranında `Özel`, `A–Z`, `Sık Kullanılan` ve `Son Açılan` sıralama modları.

---

## Derleme ve Test
```bash
chmod +x build.sh
./build.sh
```
> APK derlemesi, 18 aşamalı otomatik arayüz/fonksiyonel doğrulamalar ve `tv_1080p` emülatör ekran görüntüleri [`.github/workflows/build-and-screenshot.yml`](.github/workflows/build-and-screenshot.yml) iş akışı üzerinden otomatik çalıştırılır.
