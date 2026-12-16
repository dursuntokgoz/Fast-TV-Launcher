# Android Tv Launcher (v6.1)

Hem **Android TV (Android 12)** hem de **Google TV (Android 14)** cihazları için geliştirilmiş; ferah ışık buketi (bokeh) duvar kağıdı, çerçevesiz üst durum çubuğu, sağa hizalı yüzen saat + **5 günlük hava durumu**, tam dolu (`full-bleed`) 16:9 uygulama kartları, **asenkron düşük-RAM performans motoru**, **beyaz/monokrom ikon yüksek kontrast koruması**, **çoklu-aktiviteli uygulama ad/ikon çözümleyicisi**, **kaldırılan uygulamaların anında otomatik kaybolması**, **uygulama bazlı Kartı Özelleştir stüdyosu**, **tek tıkla RAM rahatlatma**, **JSON yedekleme/geri yükleme**, **isteğe bağlı 4 haneli PIN kilidi** ve **Sesli Asistan (Google Assistant)** koruma özelliklerine sahip modern 2 aşamalı televizyon başlatıcısı.

## Ekran Görüntüleri (`1920x1080` — GitHub Actions Android TV Emülatörü)
*(Tüm derlemeler, 14 aşamalı arayüz/fonksiyonel doğrulamalar ve `1920x1080` ekran görüntüleri GitHub Actions üzerinde `tv_1080p` emülatör profiliyle otomatik üretilir)*

### 1. Aşama — Ana Ekran (Işık Buketi Bokeh + Çerçevesiz Üst Çubuk + Sağa Hizalı Saat & 5 Günlük Hava Durumu + 5×2 Tam Dolu Grid)
![Ana Ekran](screenshots/stage1_home.png)

### 2. Aşama — Tüm Uygulamalar (Canlı Arama Kutusu + Akıllı Kategori Filtreleri: Tümü / Favoriler / Medya & TV / Oyunlar / Araçlar)
![Tüm Uygulamalar](screenshots/stage2_allapps.png)

### Uygulama Bazlı "Kartı Özelleştir" Stüdyosu (Özel İsim, Renk Paleti & 16:9 Banner)
![Kartı Özelleştir Stüdyosu](screenshots/stage10_tile_custom.png)

### v6.0 Uygulama & Sistem Paneli (RAM Rahatlatma, Varsayılan Başlatıcı, JSON Yedekle/Geri Yükle & PIN Kilidi)
![Uygulama ve Sistem](screenshots/stage12_system_v6.png)

### Canlı Uygulama Arama (`Tüm Uygulamalar`)
![Canlı Uygulama Arama](screenshots/stage7_search.png)

### Uygulama Gizleme, Gizli Uygulamaları Gösterme (`GİZLİ`) & Gizliliği Kaldırma
![Gizli Uygulama Yönetimi](screenshots/stage8_hidden_apps.png)

### Buzlu Cam Ayar Stüdyosu (`Özelleştir`)
![Ayar Stüdyosu](screenshots/stage3_settings.png)

### Canlı Kaydırarak Konum Değiştirme (Taşıma Modu)
![Taşıma Modu](screenshots/stage4_move_mode.png)

### Görünüm, Ana Ekran Düzeni, Köşe Şekli, Yazı Boyutu & Özel Bölümler
![Görünüm ve Grid](screenshots/stage5_appearance.png)

### Görsel Duvar Kağıdı Galerisi (`Işık Buketi` + Manzara & Özel Görsel Seçici)
![Duvar Kağıdı Galerisi](screenshots/stage6_wallpaper.png)

### v6.1 Beyaz İkon Kontrastı (`TV Ayarlar`) & Çoklu Aktivite İsim/İkon Çözümleme
![v6.1 İkon ve İsim Doğrulaması](screenshots/stage14_v61_icons_labels.png)

### v6.1 Uygulama Kaldırma Sonrası Otomatik Güncellenen Ana Ekran
![v6.1 Otomatik Kaldırma](screenshots/stage14_after_uninstall.png)

---

## v6.1 Yenilikleri & Düzeltmeleri
- **Beyaz / Açık Tek Renkli İkon Kontrast Koruması (`TV Ayarlar` vb.):** `ColorExtractor` artık saf beyaz ve açık monokrom ikonları inci-gümüş yerine yüksek kontrastlı **Koyu Arduvaz (`#2B3B4E → #1A2533`)** kart yüzeyine yerleştirir; koyu monokrom ikonlar ise temiz inci-gümüş üzerinde keskin görünmeye devam eder. Önbellek `app_meta_cache_v2.tsv` olarak yenilenir.
- **Doğru Ana Aktivite, Çok Katmanlı İkon & Uygulama Adı Çözümleme:** Çoklu aktiviteli TV paketlerinde son alt aktivitenin ana başlatıcıyı ezmesi engellendi; `resolveBestLabel()` ham sınıf/paket adlarına karşı `ApplicationLabel` ve okunabilir ad geri dönüşü sağlar; `resolveBestIcon()` çok katmanlı ikon taraması yapar; ikonu tamamen olmayan bozuk paketler için zarif **Monogram Rozeti** çizilir.
- **Paylaşılan `Drawable` İzolasyonu:** `AsyncAppLoader.cloneDrawable()` ile her kart kendi bağımsız `Drawable` durumuna sahip olur; gizli mod (`alpha`) veya ekranlar arası geçişte ikon kaybolması yaşanmaz.
- **Uygulama Kaldırılınca Otomatik Kaybolma:** Paket izleyici (`ACTION_PACKAGE_REMOVED` / `ACTION_PACKAGE_FULLY_REMOVED` / `ACTION_PACKAGE_ADDED` / `ACTION_PACKAGE_REPLACED` / `ACTION_PACKAGE_CHANGED`) artık yaşam döngüsü boyunca (`onCreate`–`onDestroy`) aktiftir ve `onResume` senkronizasyonuyla desteklenir. Bir uygulama ister Launcher içinden ("Kaldır"), ister TV Ayarlar'dan, ister arka planda kaldırılsın; Favoriler, Tüm Uygulamalar, OTT şeridi, 2. bölüm ve tüm önbelleklerden yeniden başlatma gerekmeden anında kaybolur.

## v6.0 Özellikleri
- **Sıfır Takılma & Asenkron Düşük-RAM Performans Motoru:** `AsyncAppLoader` ile `PackageManager` ikon/banner yükleme ve `ColorExtractor` renk analizi arka plan iş parçacığında yürütülür; paket meta/renk önbelleği (`app_meta_cache.tsv`) ve `LruCache` (`onTrimMemory` destekli) sayesinde 1 GB–2 GB RAM'li TV'lerde anında açılış sağlanır. Duvar kağıdı bokeh bulanıklaştırması asenkron hesaplanır; hava durumu ikonları `onDraw` içinde sıfır bellek tahsisiyle (`zero-allocation`) çizilir.
- **Uygulama Bazlı "Kartı Özelleştir" Stüdyosu:** Herhangi bir uygulamaya uzun basıp **Kartı Özelleştir** üzerinden özel uygulama adı, 8 adet özenle seçilmiş ATV kart rengi paleti veya galeriden / TV & USB klasörlerinden özel `16:9` banner görseli (`640×360` optimize) atanabilir ve tek tıkla sıfırlanabilir.
- **Akıllı Kategori Filtreleri & İsteğe Bağlı 2. Ana Ekran Bölümü:** *Tüm Uygulamalar* ekranında `Tümü`, `Favoriler`, `Medya & TV`, `Oyunlar` ve `Araçlar` filtreleri; ana ekranda `Favoriler` başlığını özelleştirme (`Favoriler` / `Uygulamalar` / `Başlığı Gizle`) ve isteğe bağlı 2. özel bölüm satırı (`Kapalı [Varsayılan]` / `Oyunlar` / `Medya & TV` / `Özel Grup`). Harici klavye harf tuşlarıyla anında arama ve `SETTINGS`/`MENU` tuşuyla doğrudan `Özelleştir` erişimi.
- **Canlı Donanım İkonları, Tek Tıkla RAM Rahatlatma & Varsayılan Başlatıcı Yardımcısı:** Sağ üst durum çubuğunda aktif **Bluetooth** ve takılı **USB Bellek** göstergeleri; *Uygulama & Sistem* altında boş RAM miktarını gösteren tek tıkla **Belleği Rahatlat (RAM Temizle)** aracı ve **Varsayılan Başlatıcı** kısayolu.
- **Ayarları Yedekle / Geri Yükle (JSON) & İsteğe Bağlı 4 Haneli PIN Kilidi:** Tüm favoriler, gizli uygulamalar, özel kart adları/renkleri ve görünüm ayarları tek `JSON` dosyasına dışa aktarılıp başka TV'lerde geri yüklenebilir; kumanda uyumlu 4 haneli PIN kilidi ile *Özelleştir* menüsü ve gizli uygulamalar korunabilir.
- **Ferah & Çerçevesiz ATV Launcher Pro Tasarımı (Korunan v5.0 Mirası):** Varsayılan ışık buketi (bokeh) duvar kağıdı, çerçevesiz üst durum çubuğu, sağa hizalı yüzen saat + 5 günlük canlı hava durumu (Open-Meteo + otomatik IP konum), tam dolu `16:9` keskin kartlar, 2 aşamalı Home×2 geçişi, canlı taşıma modu, canlı arama, gizleme/gizliliği kaldırma ve Sesli Asistan tuşu desteği (`219`, `231`, `84`).

## Derleme ve Test
```bash
chmod +x build.sh
./build.sh
```
> APK derlemesi, 14 aşamalı otomatik arayüz/fonksiyonel doğrulamalar ve `tv_1080p` emülatör ekran görüntüleri [`.github/workflows/build-and-screenshot.yml`](.github/workflows/build-and-screenshot.yml) iş akışı üzerinden otomatik çalıştırılır.
