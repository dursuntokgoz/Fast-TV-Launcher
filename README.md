# Fast TV Launcher (FTL) — v15.0

> **Lisans / License:** [PolyForm Noncommercial 1.0.0](LICENSE) + [Commercial License](COMMERCIAL_LICENSE.md) · **Copyright © 2026 Dursun Tokgöz**  
> Kişisel ve ticari olmayan kullanım **zorunlu atıf ([NOTICE](NOTICE))** ile ücretsizdir. **Her türlü ticari kullanım** (satış, TV Box / cihaza ön yükleme, reklamlı/ücretli dağıtım, kurumsal ürünleştirme) için yazar **Dursun Tokgöz**'den ücretli ticari lisans alınması zorunludur.

Hem **Android TV (Android 8–12)** hem de **Google TV (Android 14)** cihazları (Philips, Sony, TCL, Xiaomi, Onvo, Dijitsu, Vestel, Hisense, Skyworth ve MediaTek/Realtek/Amlogic/MStar/Qualcomm TV Box) için geliştirilmiş; **60 FPS GPU-optimize edilmiş Turbo motoru**, **evrensel çoklu-TV uyumluluk motoru (`IconQualityInspector`, `OemAppFilter`, `LabelNormalizer`, `app_meta_cache_v3.tsv`)**, ferah ışık buketi (bokeh) duvar kağıdı, **GPU-yerel OpenGL ES 2.0 (GLSL) canlı hareketli duvar kağıtları**, **günlük Bing & saatlik dinamik duvar kağıtları**, **görsel 2×2 mini-ikonlu klasör kartları**, **tek kullanımlık PIN'li Telefondan Wi-Fi Web Stüdyosu**, **yüzen medya kontrol çubuğu (`Now Playing`)**, **3 stilli Ambient ekran koruyucu**, çerçevesiz üst durum çubuğu, sağa hizalı yüzen saat + **5 günlük hava durumu**, tam dolu (`full-bleed`) 16:9 uygulama kartları, **çoklu dil (`Türkçe / English / Deutsch / Auto`)**, **HDMI giriş geçişi**, **Çocuk Modu** ve **Sesli Asistan** koruma özelliklerine sahip amiral gemisi 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri (`1920x1080` TV & `390x844 @2x` Mobil Web — GitHub Actions)
*(Tüm derlemeler, 778 JVM birim testi, 28 aşamalı arayüz/fonksiyonel/güvenlik/i18n/görsel/IPTV doğrulamaları ve ekran görüntüleri GitHub Actions üzerinde `tv_1080p` Android TV emülatörü + mobil tarayıcı motoruyla otomatik üretilir)*

### 1. Aşama — Ana Ekran (Örnek IPTV Kanalları Yüklü `OTT & TV Kanalları` Şeridi + Saat & 5 Günlük Hava Durumu + 5×2 Grid)
![Ana Ekran — IPTV Kanalları Yüklü](screenshots/stage28_home_iptv.png)

### v14.2 Mobil Web Studio Arayüzü (`:8787` — Telefon Tarayıcısı `390×844` Görünümü)
| PIN Girişi | IPTV Kurulumu (M3U8 / Xtream) | Uygulama Yönetimi | Hızlı Araçlar & Duvar Kağıdı |
| :---: | :---: | :---: | :---: |
| ![Mobil Web PIN](screenshots/stage28_mobile_web_pin.png) | ![Mobil Web IPTV](screenshots/stage28_mobile_web_iptv.png) | ![Mobil Web Uygulamalar](screenshots/stage28_mobile_web_apps.png) | ![Mobil Web Araçlar](screenshots/stage28_mobile_web_tools.png) |

### v14.1 Tüm Uygulamalar — Sanal `IPTV Kanalları` Uygulama Kartı & Dahili Oynatıcı (Stage 28)
![Tüm Uygulamalar — IPTV Kanalları Kartı](screenshots/stage28_allapps_iptv.png)
![v14.0 Dahili IPTV Oynatıcı](screenshots/stage28_iptv_player.png)

### 1. Aşama — Temiz Ana Ekran (Işık Buketi Bokeh + Çerçevesiz Üst Çubuk + 5×2 Tam Dolu Grid)
![Ana Ekran](screenshots/stage1_home.png)

### v13.0 Görsel Mükemmellik — Mücevher Tonlu Monogramlar, Kırpılmayan Dış Odak Halesi & Yüksek Kontrastlı Tüm Uygulamalar (Stage 27)
![v13.0 Görsel Mükemmellik](screenshots/stage27_visual_polish.png)

### v12.3 Uygulama İçi OTA Güncelleme & SHA-256 Doğrulama (Stage 26)
![v12.3 Uygulama İçi OTA Güncelleme](screenshots/stage26_ota_update.png)

### v12.0 Evrensel Çoklu-TV Uyumluluk & Çoklu-OEM İkon/İsim Düzeltme (Stage 23)
![v12.0 Evrensel TV Uyumluluk](screenshots/stage23_universal_tv.png)

### v11.0 GPU-Yerel Canlı Hareketli Duvar Kağıdı (OpenGL ES 2.0 / GLSL — `~2 MB RAM`, Sıfır WebView)
![GPU Canlı Duvar Kağıdı](screenshots/stage22_live_shader.png)

### v11.0 Görsel 2×2 Klasör Kartları & Buzlu Cam Klasör Penceresi
![Görsel Klasör Penceresi](screenshots/stage19_visual_folder.png)

### v11.0 Telefondan Yönetim — Yerel Wi-Fi Web Stüdyosu (`:8787` + 4 Haneli PIN)
![Telefondan Web Stüdyosu](screenshots/stage20_web_studio.png)

### v11.0 Sinema Bokeh & OLED Ambient Ekran Koruyucu Stilleri
![Sinema Bokeh Ekran Koruyucu](screenshots/stage21_cinema_ambient.png)
![OLED Ambient Ekran Koruyucu](screenshots/stage18_ambient.png)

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

## Sürüm Geçmişi (v7.0 → v15.0)

### v15.0 — Seçilebilir Google TV Düzeni (Material 3 TV) & Yuvarlak Uygulama Kartları
- **Ek Ana Ekran Düzeni: `Google TV` (`UiPreferences.HOME_LAYOUT_GOOGLE_TV`, `SettingsDrawer` → *Görünüm ve Grid → Ana Ekran Düzeni*):**
  - Varsayılan `Temiz Grid` düzenini bozmadan isteğe bağlı seçilebilen tam Google TV arayüzü: üst sekme çubuğu (`Ara · Ana Ekran · Canlı TV · Uygulamalar`), sağda hızlı asistan/HDMI/ayarlar ikonları ve koyu `#0E1014` sinematik degrade zemin geçişi.
  - **Reklamsız Hero Spotlight (`GoogleTvHeroBuilder`):** IPTV kanalları yüklüyken öne çıkan canlı yayın kartı (`● CANLI`, `▶ İzle`, `Kanallar`), aksi halde zamana göre selamlama + kompakt 5 günlük hava durumu özeti.
  - **Yatay Google TV Rafları (`MainActivity.buildGoogleTvHome`):** `Favoriler` (sonunda `Tümü` kartıyla yatay kaydırılabilir), tam 16:9 `OTT & TV Kanalları` rafı, isteğe bağlı 2. bölüm ve özel klasörler rafı.
- **Seçilebilir Kart Oranı: `Daire (Google TV)` (`UiPreferences.ASPECT_CIRCLE`, `PremiumTileView`, `CardViewFactory`):**
  - *Görünüm ve Grid → Kart Oranı* içinden `16:9 Geniş · 1:1 Kare · Daire (Google TV)` arasında tek tıkla geçiş; yuvarlak ikon kırpma, dairesel beyaz odak halkası ve `1.10×` odak büyütmesi hem Google TV hem klasik düzenlerde çalışır.

### v14.3 — Google AndroidX Media3 ExoPlayer 1.5.1 IPTV Motoru, Otomatik HLS↔TS Geçişi & Hata Teşhisi
- **Media3 ExoPlayer 1.5.1 Entegrasyonu (`scripts/fetch_media3_deps.sh`, `build.sh`, `IptvPlayerActivity`):**
  - Gradle gerektirmeden SHA-256 doğrulamalı minimal Media3 (`exoplayer`, `exoplayer-hls`, `exoplayer-dash`, `datasource`, `extractor`) kütüphaneleri ön-dex önbelleğiyle `build.sh` içine entegre edildi.
  - **Canlı IPTV Uyumluluğu:** HTTP ↔ HTTPS yönlendirmeleri (`allowCrossProtocolRedirects`), canlı MPEG-TS için `FLAG_ALLOW_NON_IDR_KEYFRAMES | FLAG_DETECT_ACCESS_UNITS | FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS`, HLS chunkless hazırlama, donanımdan yazılıma otomatik codec geri dönüşü (`setEnableDecoderFallback(true)`), canlı yayın penceresi / kopma otomatik yeniden bağlanması.
- **Akıllı Fallback, User-Agent Profilleri & Teşhis (`IptvStreamHelper`):**
  - Panel 403 engellerini aşmak için varsayılan `VLC/3.0.20` User-Agent + seçilebilir profiller (`VLC`, `IPTV Smarters`, `Chrome TV`, `FFmpeg / Lavf`); kanal içi `#EXTVLCOPT`/`#KODIPROP` başlıkları her zaman öncelikli.
  - `.m3u8` ↔ `.ts` ve uzantısız Xtream URL'lerinde otomatik alternatif format denemesi, hata kartında gerçek HTTP/TLS/Timeout/Codec teşhisi, tek tuşla **Format Değiştir** ve `User-Agent`/`Referer` aktarımlı gelişmiş **Harici Oynatıcı (VLC / MX / Nova / Kodi)** desteği.

### v14.2 — Mobil-Öncelikli Fırçalanmış Obsidyen Web Studio (`:8787`)
- **Yenilenen Mobil Web Arayüzü (`CompanionWebServer`):** FTL `>>` SVG logosu, büyük rakam klavyeli (`inputmode="numeric"`) PIN kartı, `IPTV · Uygulamalar · Araçlar` sekmeli gezinme, dokunmatik `M3U8 / Xtream` ve `HLS / TS` geçiş hapları, anlık mobil uygulama arama, şık duvar kağıdı yükleme alanı ve tarayıcı `alert()` yerine modern yüzen Toast bildirimleri (XSS-güvenli DOM koruması tam).

### v14.1 — Sanal "IPTV Kanalları" Uygulama Kartı & Tek Tıkla Kanal Listesi
- **Tüm Uygulamalarda Sanal `IPTV Kanalları` Kartı (`AppRepository.VIRTUAL_IPTV_PKG`):** En az 1 IPTV kanalı yüklüyken *Tüm Uygulamalar* ve *Medya & TV* kategorisinde okyanus mavisi stüdyo zeminli beyaz TV ikonuyla otomatik belirir; kanal yokken tamamen gizlidir.
- **Doğrudan Kanal Listesi Açılışı (`IptvPlayerActivity.EXTRA_OPEN_CHANNEL_LIST`):** Kart tıklandığında oynatıcı sol kategori/kanal listesi açık başlar; uzun basarak Favorilere ekleme, taşıma, gizleme, kart özelleştirme ve doğrudan *IPTV Ayarları*'na gitme desteklenir.

### v14.0 — "Built-in IPTV (M3U/M3U8 & Xtream Codes)" (Sıfır Bağımlılıklı Dahili Canlı TV Motoru, Web Studio IPTV & Tam Ekran Oynatıcı)
- **Saf Java 8 IPTV Çekirdeği (`IptvChannel`, `IptvM3uParser`, `IptvXtreamClient`, `IptvRepository`):**
  - Sıfır harici kütüphane ve Gradle olmadan satır-satır bellek-dostu M3U/M3U8 ayrıştırıcısı (UTF-8 BOM temizliği, `#EXTINF` `tvg-id`/`tvg-logo`/`group-title`/`tvg-chno`, `#EXTGRP`, `#EXTVLCOPT`, `#KODIPROP`, `15 MB` / `5.000` kanal güvenlik sınırı, katı `http://`/`https://` şema doğrulaması).
  - Saf Java 8 Xtream Codes istemcisi (`normalizeServer`, yapıştırılan `get.php` / `player_api.php` bağlantılarından otomatik kimlik ayrıştırma `fromUrl`, HLS `.m3u8` / MPEG-TS `.ts` desteği).
  - IPTV kimlik bilgileri ve favoriler ayrı özel `ftl_iptv_prefs_v1` dosyasında tutulur (`BackupRestoreManager` JSON yedeğine asla sızmaz); kanallar atomik `channels_v1.tsv` + bellek içi önbellekle UI thread'i kilitlemeden sunulur.
- **Tam Ekran Kumanda-Dostu IPTV Oynatıcı (`IptvPlayerActivity`):**
  - Android yerleşik `MediaPlayer` + `SurfaceView` motoru (`User-Agent` / `Referer` aktarımı, `Sığdır / Doldur / 16:9` en-boy oranı), 3.5 sn otomatik gizlenen fırçalanmış obsidyen Bilgi Çubuğu, `OK` ile kategori/favori filtreli sol kanal listesi, `CH+/CH-`/`▲▼` hızlı zapping, `MENU`/`INFO` seçenekleri ve egzotik codec'ler için tek tıkla **Harici Oynatıcıda Aç (`ACTION_VIEW`)** geri dönüşü.
- **Ana Ekran, Ayarlar, Web Studio & Ağ Güvenliği Entegrasyonu:**
  - *Ayarlar → Widget Yönetimi → IPTV (M3U8 / Xtream)* ve **Telefondan Yönet (Web Studio `:8787`)** üzerinden kopyala-yapıştırla M3U8/Xtream kurulumu (`GET /api/iptv/status`, `POST /api/iptv/config` — PIN korumalı, şifre maskeli).
  - Favori/canlı IPTV kanalları doğrudan Ana Ekran `OTT & TV Kanalları` şeridinde tek tıkla açılır; `res/xml/network_security_config.xml` yalnızca kullanıcı IPTV yayınları için HTTP'ye izin verirken tüm sistem uçlarını HTTPS-only kilitler.
- **Genişletilmiş Doğrulama:** **700 JVM birim testi** (`scripts/run_tests.sh`) ve mock M3U8/Xtream + Web Studio + `IptvPlayerActivity` doğrulaması yapan **28 aşamalı** `tv_1080p` emülatör CI (`Stage 28`).

### v13.0 — "Visual Excellence" (Mücevher Tonlu Monogramlar, Sıfır-Tahsis Dış Odak Halesi & Stüdyo Kalitesinde Diyaloglar)
- **8 Mücevher Tonlu Mimari Monogram Paleti & Katmanlı Cam Amblem (`ColorExtractor` v4 + `IconQualityInspector` + `PremiumTileView` + `OttWidgetFactory`):**
  - Renk önbellek şeması `STYLE_SCHEMA_VERSION = 4` sürümüne yükseltildi; nötr gri monogram kartı kaldırılarak *Deep Sapphire, Royal Indigo, Ocean Teal, Amethyst Plum, Deep Teal-Pine, Midnight Cobalt, Crimson Wine, Warm Bronze-Slate* olmak üzere 8 zengin koyu mücevher tonlu palet eklendi (`g <= 95` ile yeşil robot koruması tam).
  - Ortak `IconQualityInspector.extractMonogramText()` yardımcı metoduyla tek ve çift kelimeli baş harfler hem 16:9 kartlarda hem de OTT haplarında tutarlı, 2 duraklı dikey cam degrade amblem (`0x42FFFFFF → 0x18FFFFFF`) içinde sunulur.
- **Sıfır-Tahsis Kırpılmayan Dış Odak Halesi (`PremiumTileView.RimOverlayView`):**
  - `RimOverlayView` artık kırpılan `surface` yerine doğrudan `PremiumTileView` köküne `-6dp` dış taşma marjıyla bağlanır ve odak animasyonundaki gereksiz `.withLayer()` FBO kırpması kaldırılarak hem yumuşak dış ışık halesi hem de düşük RAM'li TV'lerde VRAM tasarrufu sağlanır; `onDraw` içinde odak değişiminde sıfır bellek tahsisi yapılır.
- **Yüksek Kontrastlı Tüm Uygulamalar Başlığı & Bölüm Vurgu Çubukları (`MainActivity` + `OttWidgetFactory`):**
  - Arama kapsülü, Akıllı Sıralama hapı ve 3 durumlu kategori filtre çipleri (etkin vurgu çerçeveli, odaklı parlak kapsül, pasif koyu cam) aktif vurgu rengiyle canlı güncellenir; Ana Ekran ve OTT bölüm başlıklarına sıfır dikey yükseklik maliyetli dikey vurgu çubuğu eklendi.
- **Stüdyo Kalitesinde Buzlu Cam Modallar, Ayar Çekmecesi, Klasörler & Web Stüdyosu PIN Tuşları (`TvDialogHelper`, `SettingsDrawer`, `FolderTileView`, `MainActivity`, `L10n`):**
  - Tüm diyaloglar derin gece mavisi buzlu cam yüzey (`#161F30 → #0B101A`) ve vurgu çerçeveli odak satırlarına yükseltildi; Ayarlar çekmecesi ikon rozetleri cam plakayla, klasör sayaçları hap rozetiyle ve klasör grid kaydırması kırpılmayan odak halesiyle güçlendirildi.
  - Telefondan Wi-Fi Web Stüdyosu penceresine TR/EN/DE çevirili canlı **`● Yerel Ağ HTTP Aktif · :8787`** durum rozeti, cam URL kapsülü ve 4 amber cam PIN tuş kutucuğu eklendi.
- **Genişletilmiş Doğrulama:** **622 JVM birim testi** (`scripts/run_tests.sh`) ve mücevher tonlu piksel kromasını + Web Stüdyosu PIN tuşlarını doğrulayan **27 aşamalı** `tv_1080p` emülatör CI (`Stage 27`) eklendi.

### v12.3 — "In-App OTA & Complete Global i18n" (Uygulama İçi SHA-256 Doğrulamalı OTA Güncelleyici & Tam TR/EN/DE Çeviri)
- **Bağımlılıksız Uygulama İçi OTA APK İndirici, SHA-256 Doğrulayıcı & Paket Yükleyici (`OtaUpdateManager` + `OtaApkFileProvider`):**
  - *Ayarlar → Uygulama & Sistem → Güncellemeleri Denetle* ekranında yeni sürüm bulunduğunda doğrudan TV içinden **`Güncellemeyi İndir ve Kur`** akışı başlatılır.
  - Başlangıç bağlantısı ve her yönlendirme adımı (en fazla 5 adım) katı `HTTPS/443` ve izinli alan adı listesi (`github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`) ile doğrulanır; `SHA256SUMS.txt` (`64 KB` sınır) ve APK (`64 MB` sınır) geçici `.tmp` dosyasına indirilip `fsync` sonrası diskten SHA-256 sabit-zamanlı karşılaştırma (`MessageDigest.isEqual`) ve paket adı (`PackageManager.getPackageArchiveInfo`) doğrulamasından geçirilmeden **asla** kurulmaz.
  - Sıfır dış kütüphaneyle yazılan salt-okunur `OtaApkFileProvider` (`exported="false"`, `grantUriPermissions="true"`, sabit tek yol `/apk/ftl-update.apk`) ve `REQUEST_INSTALL_PACKAGES` ile Android paket yükleyicisi başlatılır; API 26+ cihazlarda `canRequestPackageInstalls()` kapalıysa kullanıcıyı doğrudan *Bilinmeyen Kaynaklar* ayarına yönlendirir ve dönüşte kurulumu tek tıkla tamamlar.
  - TV'de canlı yüzde/MB ilerleme çubuğu, `GERİ` veya `İptal` ile anında iptal + geçici dosya temizliği ve soğuk açılışta eski OTA önbellek temizliği eklendi.
- **Tam Çoklu Dil Kapsamı (`L10n` — 373 Anahtar · `Türkçe / English / Deutsch`):** Uygulamadaki tüm kalan sabit Türkçe diyaloglar, seçenek değerleri (`UiPreferences`, `CategoryManager`, `WallpaperManagerHelper`, `TileCustomizationStore`), `Toast` uyarıları, hava durumu konum seçici (`geocoding` dil parametresi dahil), PIN klavyesi ve Telefondan Wi-Fi Web Stüdyosu HTML/JS arayüzü `TR / EN / DE` dillerine %100 taşındı.
- **CI/CD Modernizasyonu, Kod Temizliği & Genişletilmiş Test Paketi:** GitHub Actions iş akışları Node.js 24 uyumlu sürümlere (`actions/checkout@v6`, `actions/setup-java@v5`, `actions/upload-artifact@v6`) yükseltildi; güvenli ölü kodlar ve derleyici uyarıları temizlendi; yerel soketli uçtan uca OTA testleri dahil **556 JVM birim testi** (`scripts/run_tests.sh`) ve OTA / `OtaApkFileProvider` / `EN+DE` i18n doğrulamasını içeren **26 aşamalı** TV emülatörü E2E CI eklendi.

### v12.2 — "Hardening & Stability" (Sıfır-Tahsis Render, Web Studio Güvenliği, Kararlılık & Android 8–14)
- **Sıfır-Tahsis Render & Akıcı Odaklanma:** `RimOverlayView.onDraw()` artık odak geçişinde yeni `LinearGradient` üretmez; `AmbientAuraDrawable` animasyon karelerinde `RadialGradient` tahsisi yerine tek seferlik maskeler + alfa çapraz geçişi kullanır; tüm 27 kalan `Typeface.create()` çağrısı `UiFonts` önbelleğine alındı.
- **OpenGL ES 2.0 Yaşam Döngüsü & Ekran Koruyucu Duraklatma:** `LiveShaderWallpaperView` artık yok edilen EGL bağlamına ait eski program tutamacını silmez, kısmi shader hatalarında kaynak sızdırmaz, monotonik `SystemClock.elapsedRealtime()` saati kullanır ve OLED/Sinema ekran koruyucu açıldığında GPU çizimini otomatik duraklatır.
- **`CompanionWebServer` (`:8787`) Güvenlik Sertleştirmesi & Stage 24 CI:** `SecureRandom` PIN, sabit-zamanlı `MessageDigest.isEqual()`, IP başına 5 hatalı denemede 60 sn `429` kilidi, 15 dk hareketsizlikte otomatik kapanma, `?pin=` sorgusunun kaldırılması (yalnızca `X-Pin` başlığı + `Blob` yedek indirme), DOM API (`createElement`/`textContent`) ile Stored DOM XSS koruması, RFC1918/loopback IP + `Host` (DNS rebinding) filtresi, `>8 MB` için `413`, JPEG/PNG/WebP magic-bytes + `4096×4096` sınırı ve `TileCustomizationStore` yol geçişi (`..` + `getCanonicalPath`) koruması.
- **Dışa Açık Intent PIN Koruması & Bing HTTPS Kilidi:** PIN kilidi aktifken dışa açık `open_settings`/`open_system`/`open_wallpaper`/`open_appearance` intent'leri PIN doğrulamasından geçer ve `demo_web_studio`/`demo_reset_hidden` engellenir; `DynamicWallpaperEngine` yalnızca `https://*.bing.com` adreslerini (yönlendirmesiz, 256 KB JSON / 8 MB görsel sınırıyla) kabul eder.
- **Kararlılık & Ana İş Parçacığı I/O Temizliği:** `app_meta_cache_v3.tsv`, özel duvar kağıdı/banner ve yedek dosyaları `.tmp` + `fsync` + atomik `renameTo` ile yazılır; `ColorExtractor` & `IconQualityInspector` paylaşılan `Drawable` yarışı için kopya/senkronizasyon kullanır; `BackupRestoreManager` bozuk/boş JSON'da mevcut ayarları silmeden önce bellekte tam doğrulama ve 2 MB sınır uygular; `onResume` USB/Bluetooth/stat ve `boostMemory()` arka plan iş parçacığına taşındı; `FolderManager` bellek içi önbellek ve `AppUsageTracker` sıralama snapshot'ı eklendi; 5 günlük hava durumu günleri artık aktif dile (`L10n`) uyarlanır.
- **Android 8–14 Uyumluluk & İzin Temizliği:** `BLUETOOTH` (`maxSdkVersion="30"`), `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), `android:allowBackup="false"`, `restore_stock_launcher.sh` Google TV `pm enable` adımı ve tüm `L10n` anahtarlarının bağlanması.
- **Uygulama İçi Güncelleme Denetleyicisi (`UpdateChecker`) & Otomatik GitHub Release (`release.yml`):** *Ayarlar → Uygulama & Sistem → Güncellemeleri Denetle* üzerinden `api.github.com/repos/dursuntokgoz/Fast-TV-Launcher/releases/latest` (katı HTTPS port `443`, yönlendirmesiz, `256 KB` yanıt sınırı) ile yeni sürüm denetimi, semantik sürüm karşılaştırması (`TR / EN / DE`), dinamik sürüm etiketi (`v12.2`) ve `v*` etiketinde imzalı APK + `SHA256SUMS.txt` yayınlayan [`.github/workflows/release.yml`](.github/workflows/release.yml) iş akışı.
- **Tuzlu SHA-256 PIN, Yedek PIN Koruması, Katı HTTPS/443 & Güvenli İmzalama:** PIN'ler rastgele tuzlu (`salted`) SHA-256 + sabit-zamanlı karşılaştırma ile saklanır (`UiPreferences`); yedek geri yükleme (`BackupRestoreManager`) mevcut PIN kilidini korur; `WeatherWidgetHelper`, `DynamicWallpaperEngine` ve `UpdateChecker` yalnızca izin verilen alan adları ve HTTPS port `443` bağlantısına izin verir; `build.sh` `apksigner` parolalarını komut satırı argümanı yerine `env:` üzerinden aktarır.
- **283 JVM Birim Testi (`scripts/run_tests.sh`) & 25 Aşamalı E2E CI (`Stage 25`):** Güvenlik, sürüm karşılaştırma, PIN hash, yedekleme ve yardımcı bileşenler için 283 JVM birim testi ve `tv_1080p` emülatöründe güncelleme arayüzü ile dinamik sürüm etiketini doğrulayan 25. aşama CI.

### v12.1 — "60 FPS GPU Optimizasyonları"
- **Boşta Gölge Kaldırma & Katman Önbellekleme:** Odaksız kartların elevation gölgeleri kaldırıldı, statik scrim/hava durumu katmanları önbelleklendi ve Turbo modunda ortam ışığı kapatılarak düşük donanımlı TV'lerde 60 FPS akıcılık sağlandı.
- **Marka & Lisans Güncellemesi:** Proje adı **Fast TV Launcher (FTL)** olarak güncellendi ve PolyForm Noncommercial 1.0.0 + Commercial çift lisans eklendi.

### v12.0 — "Universal TV Compatibility" (Tüm Android TV & Google TV Markaları İçin Evrensel Uyumluluk)
- **Marka-Bağımsız İkon Kalite Denetçisi (`IconQualityInspector`):** `pm.getDefaultActivityIcon()` ile `20×20` normalize piksel karşılaştırması yaparak OEM'lerin kendi APK'larına gömdüğü yeşil Android robot kopyalarını (`resId != 0` olsa bile), boş/şeffaf/tek-renk veya mikro (`<16px`) bozuk ikonları tespit eder; sistem uygulamalarına anlamsal beyaz vektör ikonlar (Ayarlar → Koyu Arduvaz üzerinde beyaz dişli, Canlı TV/Tuner → beyaz TV ikonu, Dosya/Medya → beyaz klasör ikonu, diğer bozuk ikonlar → tipografik Monogram rozeti) atar.
- **Evrensel OEM Sihirbaz & Fabrika Test Filtresi (`OemAppFilter`):** Philips, Sony, TCL, Xiaomi, Onvo, Dijitsu, Vestel, Hisense, Skyworth ve MediaTek/Realtek/Amlogic/MStar/Qualcomm cihazlarda yalnızca `FLAG_SYSTEM && !isLeanback` kurulum/kayıt/fabrika/mühendislik paketlerini gizler; kullanıcının kurduğu sideload/Play Store APK'larına **asla** dokunmaz. *Ayarlar → Uygulama & Sistem* altına eklenen **`Sistem Sihirbazlarını Göster`** anahtarıyla (varsayılan `Kapalı`) isteğe bağlı geri açılabilir.
- **İkon Parmak İzli Kendini Yenileyen Renk Önbelleği (`app_meta_cache_v3.tsv`):** Her kayıt `iconFingerprint` (`resId:semanticTag:schemaVersion`) ile atomik olarak saklanır; ikon veya kural güncellendiğinde eski renk önbelleği (yeşil zemin/plaka gibi) asla takılı kalmaz.
- **Dil Duyarlı Uygulama Adı Normalleştirici (`LabelNormalizer`):** Aktif başlatıcı diline (`TR / EN / DE`) göre çevrilmemiş OEM/sistem isimlerini (`Settings` → `TV Ayarları` / `Sistem Ayarları`, `LiveTV` → `Canlı TV`, `FileManager` → `Dosya Yöneticisi`, `MediaCenter` → `Medya Merkezi`) ve `CamelCase`/`snake_case` teknik adları temizler; kullanıcının *Kartı Özelleştir* ile verdiği özel isimlere her zaman öncelik verir.
- **Çoklu-Marka Güvenli Sistem Ayarları Açıcı (`SystemStatusHelper.openSystemSettingsSafely`):** `ACTION_SETTINGS` → `com.android.tv.settings` → `org.droidtv.settings` → `com.android.settings` geri dönüş zinciriyle tüm OEM ROM'larda çökmeden sistem ayarlarını açar; 720p/1080p/4K dar kart taşma koruması ve **Stage 23 Çoklu-OEM Regresyon CI Paketi** eklendi.

### v11.0 — "Flagship Premium" (Canlı GPU Shader, Görsel Klasörler, Telefon Web Stüdyosu & Dinamik Duvar Kağıdı)
- **GPU-Yerel Canlı Hareketli Duvar Kağıtları (`LiveShaderWallpaperView` — OpenGL ES 2.0 / GLSL):** `WebView + Three.js` yükü olmadan yalnızca `~2 MB RAM`, `<15 ms` açılış, `0.5×` donanım ölçekleme (`-%75` GPU yükü) ve `30 fps` akıllı sınırlama ile 4 canlı sahne: *Canlı Işık Buketi*, *Kuzey Işıkları*, *Akışkan İpek Dalgalar*, *Kozmik Bulutsu*. Kapalıyken `0 KB RAM`, arka planda `%0 CPU/GPU`.
- **Dinamik Duvar Kağıdı Motoru (`DynamicWallpaperEngine`):** Günde 1 kez arka planda `RGB_565` olarak önbelleklenen **Günlük Bing 1080p** duvar kağıdı, **Günün Saatine Göre** otomatik tema geçişi ve `380 ms` yumuşak crossfade.
- **Görsel 2×2 Klasör Kartları (`FolderTileView`):** *Tüm Uygulamalar* üstünde 4 mini ikonlu buzlu cam klasör kartları ve tıklandığında açılan gerçek kart grid'li görsel klasör penceresi.
- **Telefondan Yönetim — Yerel Wi-Fi Web Stüdyosu (`CompanionWebServer`):** Yalnızca açıldığında `:8787` portunda çalışan, her oturumda rastgele 4 haneli PIN üreten yerel web arayüzüyle telefon tarayıcısından duvar kağıdı / 16:9 banner yükleme, yeniden adlandırma, favori/gizleme, RAM temizleme ve JSON yedek indirme.
- **Yüzen Medya Kontrol Çubuğu (`MediaControlBarHelper`) & 3 Stilli Ekran Koruyucu:** Arka planda medya çalarken izinsiz `⏮ · ⏯ · ⏭` kontrolü; *OLED Minimal / Sinema Bokeh / Büyük Duvar Saati* ekran koruyucu stilleri ve isteğe bağlı kumanda odak sesi.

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
chmod +x build.sh scripts/run_tests.sh
./scripts/run_tests.sh
./build.sh
```
> APK derlemesi, 778 JVM birim testi, 28 aşamalı otomatik arayüz/fonksiyonel/güvenlik/i18n/IPTV doğrulamaları, mobil Web Studio (`390×844`) ve `tv_1080p` emülatör ekran görüntüleri [`.github/workflows/build-and-screenshot.yml`](.github/workflows/build-and-screenshot.yml) iş akışı üzerinden otomatik çalıştırılır. Etiketli (`v*`) sürümler için imzalı APK ve `SHA256SUMS.txt` varlıkları [`.github/workflows/release.yml`](.github/workflows/release.yml) ile otomatik olarak GitHub Releases üzerinde yayınlanır.
