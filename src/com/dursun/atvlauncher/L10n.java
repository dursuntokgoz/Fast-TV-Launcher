package com.dursun.atvlauncher;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Zero-reflection, compile-time static localization engine supporting
 * Turkish (default), English, German, and System Auto-Detection.
 */
public final class L10n {

    public static final int LANG_TR = 0;
    public static final int LANG_EN = 1;
    public static final int LANG_DE = 2;
    public static final int LANG_AUTO = 3;

    public static final Locale TR_LOCALE = new Locale("tr", "TR");
    public static final Locale EN_LOCALE = Locale.US;
    public static final Locale DE_LOCALE = Locale.GERMANY;

    private static final Map<String, String[]> TABLE = new HashMap<>();

    static {
        // Key -> { TR, EN, DE }
        put("apps", "Uygulamalar", "Applications", "Apps");
        put("home", "Ana Ekran", "Home", "Startseite");
        put("assistant", "Asistan", "Assistant", "Assistent");
        put("customize", "Özelleştir", "Customize", "Anpassen");
        put("inputs", "Girişler", "Inputs", "Eingänge");
        put("folders", "Klasörler", "Folders", "Ordner");
        put("favorites", "Favoriler", "Favorites", "Favoriten");
        put("search_hint", "Uygulama ara...", "Search apps...", "Apps suchen...");
        put("hidden_on", "Gizliler Açık", "Hidden Shown", "Versteckte an");
        put("hidden_badge", "GİZLİ", "HIDDEN", "VERSTECKT");
        put("filter_all", "Tümü", "All", "Alle");
        put("filter_media", "Medya & TV", "Media & TV", "Medien & TV");
        put("filter_games", "Oyunlar", "Games", "Spiele");
        put("filter_tools", "Araçlar", "Tools", "Werkzeuge");
        put("sort_custom", "Özel", "Custom", "Eigene");
        put("sort_az", "A–Z", "A–Z", "A–Z");
        put("sort_most_used", "Sık Kullanılan", "Most Used", "Meistgenutzt");
        put("sort_recent", "Son Açılan", "Recent", "Zuletzt");
        put("move_hud", "Taşıma Modu  ·  Yön tuşlarıyla taşıyın  ·  OK ile sabitleyin",
                "Move Mode  ·  Use D-Pad to reorder  ·  Press OK to place",
                "Verschieben  ·  Steuerkreuz bewegen  ·  OK zum Bestätigen");
        put("empty_favs", "Henüz favori eklenmedi. Uygulamalar'da bir ikona uzun basıp ekleyebilirsiniz.",
                "No favorites yet. Long-press any app in Applications to add.",
                "Noch keine Favoriten. In Apps lange drücken zum Hinzufügen.");
        put("empty_cat", "Bu kategoride uygulama bulunamadı",
                "No apps found in this category",
                "Keine Apps in dieser Kategorie gefunden");
        put("empty_search_suffix", "\" için eşleşen uygulama bulunamadı",
                "\" did not match any app",
                "\" ergab keine Treffer");
        put("show_all_apps", "Tüm Uygulamaları Göster", "Show All Apps", "Alle Apps anzeigen");
        put("clear_search", "Aramayı Temizle", "Clear Search", "Suche löschen");

        // Settings root & subpages
        put("settings_sub", "Değişiklikler ana ekranda anlık uygulanır",
                "Changes apply live on the home screen",
                "Änderungen werden sofort übernommen");
        put("appearance_grid", "Görünüm ve Grid", "Appearance & Grid", "Design & Raster");
        put("appearance_sub", "Canlı önizleme — her seçim anında uygulanır",
                "Live preview — every change applies immediately",
                "Live-Vorschau — jede Änderung wirkt sofort");
        put("wallpaper", "Duvar Kağıdı", "Wallpaper", "Hintergrund");
        put("wallpaper_sub", "Görsel seçin, karartma ve ortam ışığını ayarlayın",
                "Choose image, dimming, and ambient lighting",
                "Bild, Abdunklung und Umgebungslicht wählen");
        put("widgets", "Widget Yönetimi", "Widgets & Clock", "Widgets & Uhr");
        put("widgets_sub", "Saat stili, 5 günlük hava durumu ve OTT şeridi",
                "Clock style, 5-day weather, and OTT strip",
                "Uhrstil, 5-Tage-Wetter und OTT-Leiste");
        put("apps_system", "Uygulama & Sistem", "Apps & System", "Apps & System");
        put("apps_system_sub", "Performans, dil, RAM, yedekleme, PIN ve profiller",
                "Performance, language, RAM, backup, PIN & profiles",
                "Leistung, Sprache, RAM, Backup, PIN & Profile");
        put("close", "Kapat", "Close", "Schließen");
        put("return_home", "Ana ekrana dön", "Return to home screen", "Zur Startseite");
        put("back_main", "Ana Menüye Dön", "Back to Main Menu", "Zurück zum Hauptmenü");
        put("columns", "Sütun", "Columns", "Spalten");

        // Appearance items
        put("home_layout", "Ana Ekran Düzeni", "Home Layout", "Startbildschirm-Layout");
        put("font_size", "Yazı Boyutu", "Font Size", "Schriftgröße");
        put("corner_shape", "Köşe Şekli", "Corner Style", "Eckenstil");
        put("card_aspect", "Kart Biçimi", "Card Shape", "Kartenform");
        put("card_surface", "Kart Yüzeyi", "Card Surface", "Kartenoberfläche");
        put("fav_columns", "Favoriler Sütun", "Favorites Columns", "Favoriten-Spalten");
        put("apps_columns", "Uygulamalar Sütun", "All Apps Columns", "Apps-Spalten");
        put("app_labels", "Uygulama İsimleri", "App Labels", "App-Namen");
        put("focus_color", "Odak Rengi", "Focus Accent", "Fokusfarbe");
        put("primary_title", "Ana Bölüm Başlığı", "Primary Section Title", "Haupttitel");
        put("second_section", "2. Ana Ekran Bölümü", "2nd Home Section", "2. Startbereich");
        put("custom_group_apps", "Özel Grup Uygulamaları", "Custom Group Apps", "Eigene Gruppe");
        put("night_dimmer", "Gece / Sinema Filtresi", "Night / Cinema Dimmer", "Nacht- / Kinofilter");

        // Wallpaper items
        put("pick_gallery", "Cihazdan / Galeriden Seç", "Pick from Gallery", "Aus Galerie wählen");
        put("tv_usb_folders", "TV & USB Klasörleri", "TV & USB Folders", "TV- & USB-Ordner");
        put("bg_scrim", "Arka Plan Karartma", "Background Dimming", "Hintergrund-Dimmer");
        put("ambient_aura", "Dinamik Ortam Işığı", "Dynamic Ambient Glow", "Dynamisches Licht");
        put("drawer_bokeh", "Uygulamalar Bokeh", "All Apps Bokeh Blur", "Apps-Bokeh-Unschärfe");

        // Widgets items
        put("clock_widget", "Saat Widget'ı", "Clock Widget", "Uhr-Widget");
        put("clock_style", "Saat Stili", "Clock Style", "Uhrstil");
        put("weather_5d", "Hava Durumu (5 Günlük)", "Weather (5-Day)", "Wetter (5 Tage)");
        put("weather_location", "Hava Durumu Konumu", "Weather Location", "Wetter-Standort");
        put("ott_channels", "Canlı TV & Yayınlar", "Live TV & Streams", "Live-TV & Streams");
        put("edit_ott", "Canlı TV & Yayın Şeridini Düzenle", "Edit Live TV & Streams", "Live-TV-Leiste bearbeiten");
        put("sys_info_ram", "Sistem Bilgisi (RAM)", "System Info (RAM)", "Systeminfo (RAM)");
        put("add_android_widget", "Android Widget Ekle", "Add Android Widget", "Android-Widget hinzufügen");
        put("remove_android_widget", "Android Widget'ı Kaldır", "Remove Android Widget", "Android-Widget entfernen");
        put("temp_unit", "Sıcaklık Birimi", "Temperature Unit", "Temperatureinheit");
        put("clock_format", "Saat Biçimi", "Clock Format", "Zeitformat");
        put("screensaver", "Ambient Ekran Koruyucu", "Ambient Screensaver", "Ambient-Bildschirmschoner");
        put("launch_screensaver", "Ekran Koruyucuyu Başlat", "Start Screensaver Now", "Bildschirmschoner starten");

        // System items
        put("show_hidden", "Gizli Uygulamaları Göster", "Show Hidden Apps", "Versteckte Apps zeigen");
        put("hidden_apps", "Gizli Uygulamalar", "Hidden Apps", "Versteckte Apps");
        put("boost_ram", "Belleği Rahatlat (RAM Temizle)", "Boost Memory (Free RAM)", "Speicher bereinigen (RAM)");
        put("default_launcher", "Varsayılan Başlatıcı", "Default Launcher", "Standard-Launcher");
        put("backup_restore", "Ayarları Yedekle / Geri Yükle", "Backup / Restore Settings", "Einstellungen sichern");
        put("pin_lock", "Ayar & Gizli Uygulama PIN Kilidi", "Settings & Hidden PIN Lock", "PIN-Sperre");
        put("android_settings", "Android TV Sistem Ayarları", "Android TV System Settings", "Android TV-Einstellungen");
        put("language", "Dil", "Language", "Sprache");
        put("perf_mode", "Performans Modu", "Performance Mode", "Leistungsmodus");
        put("reset_order", "Sıralamayı Sıfırla", "Reset App Order", "Sortierung zurücksetzen");
        put("perf_standard", "Standart", "Standard", "Standard");
        put("perf_turbo", "Ultra Hızlı", "Ultra Fast", "Ultraschnell");
        put("dimmer_night", "Hafif Gece", "Warm Night", "Nachtlicht");
        put("dimmer_cinema", "Sinema", "Cinema Dark", "Kino");
        put("min_suffix", "dk", "min", "Min.");
        put("key_search", "Uygulama Arama", "App Search", "App-Suche");
        put("key_ram", "RAM Temizle", "Boost RAM", "RAM bereinigen");
        put("key_hdmi", "HDMI Girişleri", "HDMI Inputs", "HDMI-Eingänge");
        put("key_recent", "Son Açılanlar", "Recent Apps", "Zuletzt genutzt");
        put("key_folders", "Özel Klasörler", "Custom Folders", "Eigene Ordner");
        put("key_screensaver", "Ekran Koruyucu", "Screensaver", "Bildschirmschoner");
        put("tv_no_input", "HDMI 1 (Cihazda giriş algılanmadı)", "HDMI 1 (No input detected)", "HDMI 1 (Kein Eingang erkannt)");
        put("tv_live_tuner", "Canlı TV / Tuner", "Live TV / Tuner", "Live-TV / Tuner");
        put("tv_input_failed", "TV girişi açılamadı", "Could not open TV input", "TV-Eingang konnte nicht geöffnet werden");
        put("ott_add_channel", "+   Kanal Ekle", "+   Add Channel", "+   Kanal hinzufügen");
        put("live_broadcast", "Canlı Yayın", "Live TV", "Live-TV");
        put("custom_image", "Özel Görsel", "Custom Image", "Eigenes Bild");
        put("boot_app", "Açılış Uygulaması", "Boot Auto-Launch", "Autostart-App");
        put("tv_inputs", "HDMI / TV Girişleri", "HDMI / TV Inputs", "HDMI- / TV-Eingänge");
        put("manage_folders", "Özel Klasörler", "Custom Folders", "Eigene Ordner");
        put("kids_mode", "Çocuk Modu (Profil)", "Kids Mode (Profile)", "Kindermodus (Profil)");
        put("remote_shortcuts", "Kumanda Kısayol Tuşları", "Remote Shortcut Keys", "Fernbedienungs-Tasten");
        put("perf_diagnostics", "Performans & Tanılama", "Performance & Diagnostics", "Leistung & Diagnose");

        // Weather
        put("loc_detecting", "Konum Alınıyor...", "Detecting location...", "Standort wird ermittelt...");
        put("humidity", "Nem %", "Humidity ", "Feuchte ");
        put("live", "Canlı", "Live", "Live");
        put("updating", "Güncelleniyor...", "Updating...", "Aktualisiere...");
        put("w_clear", "Açık", "Clear", "Klar");
        put("w_mostly_clear", "Az Bulutlu", "Mostly Clear", "Meist klar");
        put("w_partly_cloudy", "Parçalı Bulutlu", "Partly Cloudy", "Teilweise bewölkt");
        put("w_overcast", "Çok Bulutlu", "Overcast", "Bedeckt");
        put("w_fog", "Sisli", "Foggy", "Neblig");
        put("w_drizzle", "Çisenti", "Drizzle", "Nieselregen");
        put("w_rain", "Yağmurlu", "Rainy", "Regen");
        put("w_snow", "Karlı", "Snowy", "Schnee");
        put("w_showers", "Sağanak", "Showers", "Schauer");
        put("w_storm", "Fırtınalı", "Stormy", "Gewitter");
        put("w_cloudy", "Bulutlu", "Cloudy", "Bewölkt");

        // App options
        put("opt_unhide", "Uygulamanın Gizliliğini Kaldır", "Unhide Application", "App einblenden");
        put("opt_move", "Konumu Değiştir (Taşı)", "Move Position", "Position ändern");
        put("opt_fav_remove", "Favorilerden Çıkar", "Remove from Favorites", "Aus Favoriten entfernen");
        put("opt_fav_add", "Favorilere Ekle", "Add to Favorites", "Zu Favoriten hinzufügen");
        put("opt_hide", "Uygulamayı Gizle", "Hide Application", "App ausblenden");
        put("opt_customize", "Kartı Özelleştir", "Customize Tile", "Kachel anpassen");
        put("opt_folder", "Klasöre Ekle / Çıkar", "Add / Remove Folder", "Zu Ordner hinzufügen");
        put("opt_info", "Uygulama Bilgisi", "App Info", "App-Info");
        put("opt_uninstall", "Kaldır", "Uninstall", "Deinstallieren");
        put("off", "Kapalı", "Off", "Aus");
        put("on", "Açık", "On", "An");
        put("auto", "Otomatik", "Auto", "Automatisch");
        put("select", "Seç", "Select", "Wählen");
        put("cancel_back", "İptal için GERİ", "Press BACK to cancel", "ZURÜCK zum Abbrechen");
        put("launching", "açılıyor...", "launching...", "wird gestartet...");

        // v11.0 Premium keys & 100% secondary dialog coverage
        put("apps_count_unit", "uygulama", "apps", "Apps");
        put("now_playing", "Çalıyor", "Now Playing", "Wiedergabe");
        put("media_bar", "Medya Kontrol Çubuğu", "Media Control Bar", "Mediensteuerung");
        put("focus_sound", "Kumanda Odak Sesi", "Remote Focus Sound", "Fokus-Klickton");
        put("dynamic_wp", "Dinamik Duvar Kağıdı", "Dynamic Wallpaper", "Dynamischer Hintergrund");
        put("dyn_wp_static", "Sabit", "Static", "Statisch");
        put("dyn_wp_bing", "Günlük Bing", "Daily Bing", "Bing Täglich");
        put("dyn_wp_time", "Günün Saati", "Time of Day", "Tageszeit");
        put("live_shader", "Canlı Duvar Kağıdı (GPU)", "Live Wallpaper (GPU)", "Live-Hintergrund (GPU)");
        put("shader_bokeh", "Canlı Işık Buketi", "Live Bokeh", "Live-Bokeh");
        put("shader_aurora", "Kuzey Işıkları", "Aurora Borealis", "Polarlichter");
        put("shader_waves", "Akışkan Dalgalar", "Silk Waves", "Seidenwellen");
        put("shader_nebula", "Kozmik Bulutsu", "Deep Nebula", "Kosmos-Nebel");
        put("screensaver_style", "Ekran Koruyucu Stili", "Screensaver Style", "Schoner-Stil");
        put("ss_oled", "OLED Minimal", "OLED Minimal", "OLED Minimal");
        put("ss_cinema", "Sinema Bokeh", "Cinema Bokeh", "Kino-Bokeh");
        put("ss_big_clock", "Büyük Duvar Saati", "Wall Clock", "Wanduhr");
        put("web_studio", "Telefondan Yönet (Web)", "Phone Web Studio", "Web-Studio (Handy)");
        put("web_studio_sub", "Aynı Wi-Fi'deki telefon tarayıcısından açın",
                "Open from your phone browser on the same Wi-Fi",
                "Im Smartphone-Browser im selben WLAN öffnen");
        put("web_studio_pin", "Oturum PIN Kodu", "Session PIN Code", "Sitzungs-PIN");
        put("web_studio_lan_badge", "●  Yerel Ağ HTTP Aktif", "●  Local LAN HTTP Active", "●  Lokales LAN-HTTP Aktiv");
        put("web_studio_stop", "Sunucuyu Durdur ve Kapat", "Stop Server & Close", "Server stoppen & schließen");
        put("web_studio_err", "Web sunucusu başlatılamadı", "Could not start Web Studio", "Web-Studio konnte nicht starten");
        put("folder_create", "+ Yeni Klasör Oluştur", "+ Create New Folder", "+ Neuen Ordner erstellen");
        put("folder_name_hint", "Klasör adı (örn. Sinema, Spor)...", "Folder name (e.g. Cinema, Sports)...", "Ordnername (z.B. Kino, Sport)...");
        put("folder_empty", "Bu klasörde henüz uygulama yok", "No apps in this folder yet", "Noch keine Apps in diesem Ordner");
        put("folder_manage_apps", "Uygulama Ekle / Çıkar", "Add / Remove Apps", "Apps hinzufügen / entfernen");
        put("folder_delete", "Klasörü Sil", "Delete Folder", "Ordner löschen");
        put("kids_mode_on", "Çocuk Modunu Aç", "Enable Kids Mode", "Kindermodus aktivieren");
        put("kids_mode_off", "Çocuk Modunu Kapat (Standart)", "Disable Kids Mode (Standard)", "Kindermodus deaktivieren");
        put("kids_edit_apps", "İzinli Uygulamaları Seç", "Choose Allowed Apps", "Erlaubte Apps wählen");
        put("diag_cold_start", "Soğuk Açılış", "Cold Start", "Kaltstart");
        put("diag_last_resume", "Son Dönüş", "Last Resume", "Letzte Rückkehr");
        put("diag_rebuild_cache", "Önbelleği Yenile (Cache Rebuild)", "Rebuild App Cache", "App-Cache neu aufbauen");
        put("cache_rebuilt", "Önbellek yenilendi", "Cache rebuilt", "Cache neu aufgebaut");

        // v12.0 Universal TV Compatibility
        put("show_oem_utilities", "Sistem Sihirbazlarını Göster", "Show OEM Wizards", "OEM-Assistenten zeigen");
        put("settings_open_failed", "Sistem ayarları açılamadı", "Could not open system settings", "Systemeinstellungen konnten nicht geöffnet werden");

        // v12.2 Security & Hardening
        put("web_studio_timeout", "Web Studio hareketsizlik nedeniyle otomatik kapatıldı",
                "Web Studio closed automatically due to inactivity",
                "Web Studio wurde wegen Inaktivität automatisch geschlossen");

        // v12.2 Update Checker & Release Support
        put("check_updates", "Güncellemeleri Denetle", "Check for Updates", "Nach Updates suchen");
        put("update_checking", "Güncellemeler denetleniyor...", "Checking for updates...", "Suche nach Updates...");
        put("update_available", "Yeni sürüm mevcut", "New version available", "Neue Version verfügbar");
        put("update_banner_prefix", "Yeni Sürüm", "Update", "Update");
        put("update_banner_cta", "Güncelle", "Update", "Aktualisieren");
        put("update_now", "Şimdi Güncelle", "Update Now", "Jetzt aktualisieren");
        put("update_later", "Daha Sonra", "Later", "Später");
        put("update_toast_ready", "Yeni sürüm mevcut: v", "New version available: v", "Neue Version verfügbar: v");
        put("update_up_to_date", "En güncel sürümü kullanıyorsunuz", "You are using the latest version", "Sie nutzen die neueste Version");
        put("update_no_release", "Henüz yayınlanmış GitHub sürümü bulunamadı",
                "No published GitHub release found yet",
                "Noch kein veröffentlichtes GitHub-Release gefunden");
        put("update_error", "Güncelleme sunucusuna ulaşılamadı",
                "Could not reach update server",
                "Update-Server nicht erreichbar");
        put("update_current_ver", "Mevcut Sürüm", "Current Version", "Aktuelle Version");
        put("update_latest_ver", "Son Sürüm", "Latest Version", "Neueste Version");
        put("update_open_page", "GitHub Sürüm Sayfasını Aç", "Open GitHub Releases Page", "GitHub-Release-Seite öffnen");
        put("update_recheck", "Tekrar Denetle", "Check Again", "Erneut prüfen");
        put("update_no_browser", "Tarayıcı bulunamadı — telefondan github.com/dursuntokgoz/Fast-TV-Launcher/releases adresini açın",
                "No browser found — open github.com/dursuntokgoz/Fast-TV-Launcher/releases on your phone",
                "Kein Browser gefunden — öffnen Sie github.com/dursuntokgoz/Fast-TV-Launcher/releases auf dem Handy");
        put("update_apk_asset", "APK Paketi", "APK Package", "APK-Paket");

        // v12.3 In-App OTA Downloader, SHA-256 Verifier & Package Installer
        put("update_download_install", "Güncellemeyi İndir ve Kur", "Download & Install Update", "Update herunterladen & installieren");
        put("ota_title", "Uygulama İçi Güncelleme (OTA)", "In-App Update (OTA)", "In-App-Update (OTA)");
        put("ota_phase_checksum", "SHA-256 doğrulama dosyası indiriliyor...",
                "Downloading SHA-256 checksums...",
                "SHA-256-Prüfsummen werden geladen...");
        put("ota_phase_downloading", "APK indiriliyor...", "Downloading APK...", "APK wird heruntergeladen...");
        put("ota_phase_verifying", "SHA-256 bütünlüğü doğrulanıyor...",
                "Verifying SHA-256 integrity...",
                "SHA-256-Integrität wird geprüft...");
        put("ota_phase_verified", "SHA-256 doğrulandı — kurulum hazır",
                "SHA-256 verified — ready to install",
                "SHA-256 bestätigt — bereit zur Installation");
        put("ota_installing", "Android paket yükleyici başlatıldı",
                "Android package installer launched",
                "Android-Paketinstaller gestartet");
        put("ota_unknown_sources_msg",
                "Kurulum için 'Bilinmeyen uygulamaları yükle' izni gerekli. Ayarları açıp Fast TV Launcher için izin verin, sonra geri dönüp 'Kurulumu Başlat'a basın.",
                "Permission 'Install unknown apps' is required. Open Settings, allow Fast TV Launcher, then return and press 'Install Now'.",
                "Berechtigung 'Unbekannte Apps installieren' erforderlich. Einstellungen öffnen, Fast TV Launcher erlauben, dann zurückkehren und 'Jetzt installieren' wählen.");
        put("ota_open_unknown_sources", "Bilinmeyen Kaynaklar Ayarını Aç",
                "Open Unknown Sources Settings",
                "Unbekannte Quellen öffnen");
        put("ota_install_now", "Kurulumu Başlat", "Install Now", "Jetzt installieren");
        put("ota_permission_granted", "Kurulum izni verildi — kurulumu başlatabilirsiniz",
                "Install permission granted — ready to install",
                "Installationsrecht erteilt — bereit zur Installation");
        put("ota_retry", "Tekrar Dene", "Retry", "Erneut versuchen");
        put("ota_cancelled", "İndirme iptal edildi ve geçici dosyalar temizlendi",
                "Download cancelled and temporary files cleaned",
                "Download abgebrochen und temporäre Dateien gelöscht");
        put("ota_err_network", "İndirme başarısız: ağ bağlantısını kontrol edin",
                "Download failed: check network connection",
                "Download fehlgeschlagen: Netzwerk prüfen");
        put("ota_err_redirect", "Güvenlik engeli: geçersiz yönlendirme adresi reddedildi",
                "Security block: untrusted redirect URL rejected",
                "Sicherheitsblock: nicht vertrauenswürdige Weiterleitung abgelehnt");
        put("ota_err_checksum_missing", "SHA256SUMS.txt doğrulanamadı — güvenlik nedeniyle kurulum iptal edildi",
                "SHA256SUMS.txt missing — installation aborted for safety",
                "SHA256SUMS.txt fehlt — Installation aus Sicherheitsgründen abgebrochen");
        put("ota_err_checksum_mismatch", "SHA-256 eşleşmedi — bozuk veya değiştirilmiş APK reddedildi",
                "SHA-256 mismatch — corrupted or tampered APK rejected",
                "SHA-256 stimmt nicht überein — beschädigte APK abgelehnt");
        put("ota_err_too_large", "APK boyutu güvenlik sınırını aşıyor",
                "APK exceeds maximum safety size limit",
                "APK überschreitet das Sicherheits-Größenlimit");
        put("ota_err_invalid_pkg", "İndirilen APK geçersiz veya farklı paket adına sahip",
                "Downloaded APK is invalid or has mismatched package ID",
                "Heruntergeladene APK ist ungültig oder hat falsche Paket-ID");
        put("ota_err_installer", "Paket yükleyici başlatılamadı",
                "Could not launch package installer",
                "Paketinstaller konnte nicht gestartet werden");

        // v12.3 Complete Legacy i18n Coverage (TR / EN / DE)
        put("save", "Kaydet", "Save", "Speichern");
        put("search_and_save", "Ara ve Kaydet", "Search & Save", "Suchen & Speichern");
        put("cancel", "İptal", "Cancel", "Abbrechen");
        put("pin_del", "Sil", "Del", "Lösch");
        put("hide_title", "Başlığı Gizle", "Hide Title", "Titel ausblenden");
        put("custom_group", "Özel Grup", "Custom Group", "Eigene Gruppe");

        // UiPreferences option labels
        put("font_small", "Küçük", "Small", "Klein");
        put("font_normal", "Normal", "Normal", "Normal");
        put("font_large", "Büyük", "Large", "Groß");
        put("font_xlarge", "Çok Büyük", "Extra Large", "Sehr groß");
        put("corner_soft", "Yumuşak", "Soft", "Weich");
        put("corner_rounded", "Yuvarlak", "Rounded", "Abgerundet");
        put("corner_sharp", "Köşeli", "Sharp", "Kantig");
        put("aspect_square", "Kare", "Square", "Quadrat");
        put("aspect_rect", "Dikdörtgen", "Widescreen", "Breitbild");
        put("surface_glass", "Buzlu Cam", "Frosted Glass", "Milchglas");
        put("surface_transparent", "Şeffaf", "Transparent", "Transparent");
        put("surface_vibrant", "Canlı Kart", "Vibrant Tile", "Farbkachel");
        put("label_focus", "Sadece Odakta", "On Focus Only", "Nur bei Fokus");
        put("label_hide", "Gizle", "Hide", "Ausblenden");
        put("label_always", "Her Zaman", "Always", "Immer");
        put("scrim_10", "%10 (Aydınlık)", "10% (Bright)", "10 % (Hell)");
        put("scrim_25", "%25 (Dengeli)", "25% (Balanced)", "25 % (Ausgewogen)");
        put("scrim_45", "%45 (Sinematik)", "45% (Cinematic)", "45 % (Kino)");
        put("scrim_70", "%70 (Koyu)", "70% (Dark)", "70 % (Dunkel)");
        put("layout_dock", "Cam Dock", "Glass Dock", "Glas-Dock");
        put("layout_dual", "Çift Kart", "Dual Cards", "Doppelkarten");
        put("layout_clean", "Temiz Düzen", "Clean Grid", "Klares Raster");
        put("clock_editorial", "Editoryal Orta", "Editorial Medium", "Editorial Mittel");
        put("clock_light", "Modern İnce", "Modern Light", "Modern Fein");
        put("clock_topbar", "Üst Çubuk", "Top Bar", "Obere Leiste");
        put("clock_hero", "Büyük Hero", "Large Hero", "Große Hero-Uhr");

        // Wallpapers & Media pickers
        put("wp_bokeh", "Işık Buketi", "Luminous Bokeh", "Licht-Bokeh");
        put("wp_mountains", "Dağ Manzarası", "Mountain Dusk", "Bergdämmerung");
        put("wp_ocean", "Okyanus Kıyısı", "Ocean Sunset", "Ozean-Abendrot");
        put("wp_forest", "Sisli Orman", "Misty Forest", "Nebelwald");
        put("wp_waves", "Koyu Dalgalar", "Dark Waves", "Dunkle Wellen");
        put("wp_obsidian", "Obsidyen", "Obsidian", "Obsidian");
        put("wp_midnight_slate", "Gece Arduvazı", "Midnight Slate", "Mitternachts-Schiefer");
        put("wp_oled", "Saf Siyah OLED", "Pure Black OLED", "Reinschwarz OLED");
        put("file_picker_missing", "Dosya seçici bulunamadı, TV & USB tarayıcıyı deneyin",
                "File picker not found, try TV & USB browser",
                "Dateiauswahl nicht gefunden, TV- & USB-Browser nutzen");
        put("wp_custom_applied", "Özel duvar kağıdı uygulandı",
                "Custom wallpaper applied",
                "Eigener Hintergrund angewendet");
        put("img_load_failed", "Görsel yüklenemedi", "Could not load image", "Bild konnte nicht geladen werden");
        put("no_local_images", "Download / Pictures / USB içinde görsel (.jpg/.png) bulunamadı",
                "No images (.jpg/.png) found in Download / Pictures / USB",
                "Keine Bilder (.jpg/.png) in Download / Pictures / USB gefunden");
        put("tv_usb_images", "TV & USB Görselleri", "TV & USB Images", "TV- & USB-Bilder");
        put("images_found_suffix", " görsel bulundu", " images found", " Bilder gefunden");
        put("wp_set_prefix", "Duvar kağıdı ayarlandı: ", "Wallpaper set: ", "Hintergrund gesetzt: ");
        put("img_read_failed", "Görsel okunamadı", "Could not read image", "Bild konnte nicht gelesen werden");

        // SettingsDrawer & SystemStatus
        put("hidden_shown_toast",
                "Gizli uygulamalar Tüm Uygulamalar'da gösteriliyor (uzun basıp gizliliği kaldırabilirsiniz)",
                "Hidden apps are shown in Applications (long-press to unhide)",
                "Versteckte Apps werden in Apps angezeigt (lange drücken zum Einblenden)");
        put("hidden_count_suffix", " gizli", " hidden", " versteckt");
        put("ram_free_prefix", "Boş: ", "Free: ", "Frei: ");
        put("pin_active_badge", "Aktif (4 Hane)", "Active (4-Digit)", "Aktiv (4-stellig)");
        put("order_reset_toast", "Uygulama sıralaması sıfırlandı", "App order reset", "App-Sortierung zurückgesetzt");
        put("ram_boosted_freed", "Bellek rahatlatıldı: +%d MB boş RAM (Toplam %d MB boş)",
                "Memory boosted: +%d MB free RAM (%d MB total free)",
                "Speicher bereinigt: +%d MB frei (Gesamt %d MB frei)");
        put("ram_boosted_total", "Bellek rahatlatıldı (Toplam %d MB boş RAM)",
                "Memory boosted (%d MB free RAM)",
                "Speicher bereinigt (Gesamt %d MB freier RAM)");

        // Backup & Restore
        put("saf_export_missing", "Sistem dosya seçici bulunamadı, yerel yedek kullanın",
                "System file picker not found, use local backup",
                "Dateiauswahl nicht gefunden, lokales Backup nutzen");
        put("saf_import_missing", "Sistem dosya seçici bulunamadı, yerel yedeği deneyin",
                "System file picker not found, try local backup",
                "Dateiauswahl nicht gefunden, lokales Backup versuchen");
        put("backup_file_saved", "Yedek dosyası kaydedildi", "Backup file saved", "Backup-Datei gespeichert");
        put("backup_save_failed", "Yedek kaydedilemedi", "Could not save backup", "Backup konnte nicht gespeichert werden");
        put("backup_restored_ok", "Yedek başarıyla geri yüklendi",
                "Backup restored successfully",
                "Backup erfolgreich wiederhergestellt");
        put("backup_invalid", "Geçersiz yedek dosyası", "Invalid backup file", "Ungültige Backup-Datei");
        put("backup_local_export", "Yedekle (Yerel JSON Dosyası)",
                "Backup (Local JSON File)",
                "Sichern (Lokale JSON-Datei)");
        put("backup_local_import", "Geri Yükle (Yerel JSON Yedeği)",
                "Restore (Local JSON Backup)",
                "Wiederherstellen (Lokales JSON-Backup)");
        put("backup_saf_export", "Farklı Konuma Dışa Aktar (USB / Dosya)",
                "Export to Location (USB / File)",
                "Exportieren (USB / Datei)");
        put("backup_saf_import", "Dosyadan İçe Aktar (JSON Seç)",
                "Import from File (Choose JSON)",
                "Aus Datei importieren (JSON)");
        put("backup_existing_prefix", "Mevcut yedek: ", "Existing backup: ", "Vorhandenes Backup: ");
        put("backup_subtitle", "Favoriler, gizliler, özel kartlar ve görünüm",
                "Favorites, hidden apps, custom tiles & appearance",
                "Favoriten, versteckte Apps, Kacheln & Design");
        put("backup_saved_prefix", "Yedek kaydedildi: ", "Backup saved: ", "Backup gespeichert: ");
        put("backup_local_missing", "Yerel yedek dosyası bulunamadı",
                "Local backup file not found",
                "Lokale Backup-Datei nicht gefunden");

        // Tile Customization & Color Presets
        put("preset_pearl", "Saf İnci (#ECEFF4)", "Pure Pearl (#ECEFF4)", "Reinperl (#ECEFF4)");
        put("preset_emerald", "Zümrüt (#2E7D32)", "Emerald (#2E7D32)", "Smaragd (#2E7D32)");
        put("preset_ruby", "Yakut (#C62828)", "Ruby (#C62828)", "Rubin (#C62828)");
        put("preset_ocean", "Okyanus (#0277BD)", "Ocean (#0277BD)", "Ozean (#0277BD)");
        put("preset_amber", "Kehribar (#EF6C00)", "Amber (#EF6C00)", "Bernstein (#EF6C00)");
        put("preset_purple", "Mor (#6A1B9A)", "Purple (#6A1B9A)", "Violett (#6A1B9A)");
        put("preset_anthracite", "Antrasit (#1E293B)", "Anthracite (#1E293B)", "Anthrazit (#1E293B)");
        put("preset_teal", "Petrol (#00695C)", "Teal (#00695C)", "Petrol (#00695C)");
        put("banner_applied", "Özel 16:9 banner uygulandı", "Custom 16:9 banner applied", "Eigenes 16:9-Banner angewendet");
        put("banner_load_failed", "Banner görseli yüklenemedi",
                "Could not load banner image",
                "Banner-Bild konnte nicht geladen werden");
        put("tile_rename", "Uygulama Adını Değiştir", "Rename Application", "App umbenennen");
        put("tile_rename_hint", "Yeni kart adını yazın...", "Enter new tile name...", "Neuen Kachelnamen eingeben...");
        put("tile_renamed_prefix", "Kart adı güncellendi: ", "Tile renamed: ", "Kachel umbenannt: ");
        put("tile_pick_color", "Kart Rengini Seç", "Choose Tile Color", "Kachelfarbe wählen");
        put("tile_color_auto", "Otomatik (Uygulama Rengi)", "Auto (App Palette)", "Automatisch (App-Farbe)");
        put("tile_color_title", "Kart Rengi", "Tile Color", "Kachelfarbe");
        put("tile_color_updated", "Kart rengi güncellendi", "Tile color updated", "Kachelfarbe aktualisiert");
        put("tile_banner_gallery", "Özel 16:9 Banner Seç (Galeri)",
                "Choose Custom 16:9 Banner (Gallery)",
                "16:9-Banner wählen (Galerie)");
        put("tile_banner_usb", "Özel 16:9 Banner Seç (TV & USB)",
                "Choose Custom 16:9 Banner (TV & USB)",
                "16:9-Banner wählen (TV & USB)");
        put("tile_banner_title", "Özel 16:9 Banner Seç",
                "Select Custom 16:9 Banner",
                "Eigenes 16:9-Banner wählen");
        put("tile_reset", "Kart Görünümünü Sıfırla", "Reset Tile Appearance", "Kachel-Design zurücksetzen");
        put("tile_reset_done", "Kart görünümü sıfırlandı", "Tile appearance reset", "Kachel-Design zurückgesetzt");

        // App Options, OTT, Widgets, Assistant & Channels
        put("open_failed_suffix", " açılamadı", " could not be opened", " konnte nicht geöffnet werden");
        put("app_unhidden_suffix", " gizliliği kaldırıldı", " unhidden", " wieder eingeblendet");
        put("app_hidden_suffix", " gizlendi (Ayarlar → Gizli Uygulamaları Göster)",
                " hidden (Settings → Show Hidden Apps)",
                " ausgeblendet (Einstellungen → Versteckte Apps zeigen)");
        put("app_info_failed", "Uygulama bilgisi açılamadı", "Could not open app info", "App-Info konnte nicht geöffnet werden");
        put("uninstall_failed", "Kaldırma ekranı açılamadı",
                "Could not open uninstall screen",
                "Deinstallation konnte nicht geöffnet werden");
        put("hidden_app_prefix", "Gizli Uygulama · ", "Hidden App · ", "Versteckte App · ");
        put("ott_remove_strip", "OTT Şeridinden Kaldır", "Remove from OTT Strip", "Aus OTT-Leiste entfernen");
        put("ott_manage_title", "OTT Kanal Yönetimi", "OTT Channel Management", "OTT-Kanalverwaltung");
        put("add_channel_short", "Kanal Ekle", "Add Channel", "Kanal +");
        put("ott_cat_live", "Canlı TV", "Live TV", "Live-TV");
        put("ott_cat_video", "Video", "Video", "Video");
        put("ott_cat_movies", "Film & Dizi", "Movies & TV", "Filme & Serien");
        put("ott_cat_music", "Müzik", "Music", "Musik");
        put("ott_cat_stream", "Yayın", "Stream", "Stream");
        put("live_channels", "Canlı Kanallar", "Live Channels", "Live-Kanäle");
        put("sys_ram_label", "Bellek", "RAM", "RAM");
        put("sys_storage_label", "Depolama", "Storage", "Speicher");
        put("sys_free_suffix", " boş", " free", " frei");
        put("no_android_widgets", "TV'de yüklü Android widget bulunamadı",
                "No installed Android widgets found on TV",
                "Keine Android-Widgets auf dem TV gefunden");
        put("pick_android_widget", "Android Widget Seç", "Select Android Widget", "Android-Widget auswählen");
        put("widgets_found_suffix", " widget bulundu", " widgets found", " Widgets gefunden");
        put("widget_bind_failed", "Widget bağlama izni açılamadı",
                "Could not open widget permission",
                "Widget-Berechtigung konnte nicht geöffnet werden");
        put("assistant_not_found", "Sesli Asistan uygulaması bulunamadı",
                "Voice Assistant app not found",
                "Sprachassistent nicht gefunden");

        // Weather Location Picker
        put("weather_auto_ip", "Otomatik Konum (IP ile Tespit Et)",
                "Auto Location (Detect via IP)",
                "Automatischer Standort (per IP)");
        put("weather_search_city_opt", "Şehir Ara (Adını Yaz)...",
                "Search City (Type Name)...",
                "Stadt suchen (Namen eingeben)...");
        put("weather_select_loc", "Konum seçin", "Select location", "Standort wählen");
        put("weather_current_prefix", "Mevcut: ", "Current: ", "Aktuell: ");
        put("weather_auto_detecting_toast", "Konum otomatik algılanıyor...",
                "Detecting location automatically...",
                "Standort wird automatisch ermittelt...");
        put("weather_search_city", "Şehir Ara", "Search City", "Stadt suchen");
        put("weather_search_hint", "Örn: Kırıkkale, Antalya, Berlin...",
                "e.g. London, New York, Berlin...",
                "z.B. Berlin, München, Wien...");
        put("weather_location_set", "Konum: ", "Location: ", "Standort: ");
        put("weather_city_not_found", "Şehir bulunamadı: ", "City not found: ", "Stadt nicht gefunden: ");

        // Diagnostics, Kids Mode, Folders, Remote Shortcuts, PIN, Pickers
        put("diag_engine_subtitle", "Güvenli TV Motoru", "Hardened TV Engine", "Gehärtete TV-Engine");
        put("diag_version", "Sürüm", "Version", "Version");
        put("diag_turbo_engine", "Turbo Motor", "Turbo Engine", "Turbo-Engine");
        put("diag_active_tag", "[Aktif]", "[Active]", "[Aktiv]");
        put("diag_standard_tag", "[Standart]", "[Standard]", "[Standard]");
        put("diag_ram_free_mid", " MB boş / ", " MB free / ", " MB frei / ");
        put("diag_ram_total_suffix", " MB toplam", " MB total", " MB gesamt");
        put("diag_installed_apps", "Yüklü Uygulamalar", "Installed Apps", "Installierte Apps");
        put("diag_profile", "Profil", "Profile", "Profil");
        put("kids_mode_active_toast", "Çocuk Modu aktif", "Kids Mode enabled", "Kindermodus aktiv");
        put("standard_profile_toast", "Standart Profil aktif", "Standard Profile active", "Standardprofil aktiv");
        put("kids_mode_apps_title", "Çocuk Modu Uygulamaları", "Kids Mode Apps", "Kindermodus-Apps");
        put("folder_create_title", "Yeni Klasör Oluştur", "Create New Folder", "Neuen Ordner erstellen");
        put("folder_create_hint", "Örn: Sinema, Spor, IPTV...",
                "e.g. Cinema, Sports, IPTV...",
                "z.B. Kino, Sport, IPTV...");
        put("folder_added_mid", " eklendi: ", " added to: ", " hinzugefügt zu: ");
        put("folder_removed_mid", " çıkarıldı: ", " removed from: ", " entfernt aus: ");
        put("key_red", "Kırmızı Tuş (RED)", "Red Key (RED)", "Rote Taste (RED)");
        put("key_green", "Yeşil Tuş (GREEN)", "Green Key (GREEN)", "Grüne Taste (GREEN)");
        put("key_yellow", "Sarı Tuş (YELLOW)", "Yellow Key (YELLOW)", "Gelbe Taste (YELLOW)");
        put("key_blue", "Mavi Tuş (BLUE)", "Blue Key (BLUE)", "Blaue Taste (BLUE)");
        put("remote_shortcuts_sub", "Değiştirmek için bir tuş seçin",
                "Select a key to change its action",
                "Taste zum Ändern auswählen");
        put("pin_enter_current", "Mevcut PIN'i Girin", "Enter Current PIN", "Aktuelle PIN eingeben");
        put("pin_disable_sub", "PIN kilidini kapatmak için", "To disable PIN lock", "Zum Deaktivieren der PIN-Sperre");
        put("pin_disabled_toast", "PIN kilidi kapatıldı", "PIN lock disabled", "PIN-Sperre deaktiviert");
        put("pin_wrong", "Hatalı PIN", "Invalid PIN", "Falsche PIN");
        put("pin_set_title", "4 Haneli PIN Belirle", "Set 4-Digit PIN", "4-stellige PIN festlegen");
        put("pin_set_sub", "Ayarlar ve gizli uygulamalar için kilit",
                "Lock for settings and hidden apps",
                "Sperre für Einstellungen & versteckte Apps");
        put("pin_enabled_toast", "4 haneli PIN kilidi etkinleştirildi",
                "4-digit PIN lock enabled",
                "4-stellige PIN-Sperre aktiviert");
        put("pin_lock_title", "PIN Kilidi", "PIN Lock", "PIN-Sperre");
        put("pin_unlock_sub", "Özelleştir menüsünü açmak için 4 haneli PIN girin",
                "Enter 4-digit PIN to open Customize",
                "4-stellige PIN zum Öffnen eingeben");
        put("custom_group_sub", "2. Ana Ekran Bölümüne uygulama ekleyin veya çıkarın",
                "Add or remove apps in the 2nd Home section",
                "Apps zum 2. Startbereich hinzufügen/entfernen");
        put("ott_picker_sub", "Ana sayfadaki şeride uygulama ekleyin veya çıkarın",
                "Add or remove apps in the home OTT strip",
                "Apps zur OTT-Leiste hinzufügen/entfernen");
        put("no_hidden_apps", "Gizlenmiş uygulama yok", "No hidden apps", "Keine versteckten Apps");
        put("no_hidden_apps_short", "Yok", "None", "Keine");
        put("unhide_suffix", " (Gizliliği Kaldır)", " (Unhide)", " (Einblenden)");
        put("unhide_all", "Tümünün Gizliliğini Kaldır", "Unhide All", "Alle einblenden");
        put("apps_hidden_suffix", " uygulama gizli", " apps hidden", " Apps versteckt");

        // Companion Web Studio HTML/JS localization
        put("web_local_mgmt", "Yerel TV Yönetimi", "Local TV Control", "Lokale TV-Steuerung");
        put("web_enter_pin", "TV ekranındaki 4 haneli PIN kodunu girin",
                "Enter the 4-digit PIN shown on your TV",
                "4-stellige PIN vom TV-Bildschirm eingeben");
        put("web_pin_placeholder", "4 Haneli PIN", "4-Digit PIN", "4-stellige PIN");
        put("web_connect", "Bağlan", "Connect", "Verbinden");
        put("web_quick_actions", "Araçlar", "Tools", "Werkzeuge");
        put("web_download_backup", "JSON Yedek İndir", "Download JSON Backup", "JSON-Backup laden");
        put("web_upload_wp", "Duvar Kağıdı Yükle", "Upload Wallpaper", "Hintergrund hochladen");
        put("web_too_many_pins", "Çok fazla hatalı PIN. 60 saniye bekleyin.",
                "Too many invalid PIN attempts. Wait 60 seconds.",
                "Zu viele falsche PINs. Bitte 60 Sekunden warten.");
        put("web_free_ram", "Boş RAM", "Free RAM", "Freier RAM");
        put("web_fav_short", "Favori", "Favorites", "Favoriten");
        put("web_rename_btn", "Adlandır", "Rename", "Umbenennen");
        put("web_show_btn", "Göster", "Show", "Zeigen");
        put("web_hide_btn", "Gizle", "Hide", "Verstecken");
        put("web_status_fav", "Favori", "Favorite", "Favorit");
        put("web_status_hidden", "Gizli", "Hidden", "Versteckt");
        put("web_status_installed", "Yüklü", "Installed", "Installiert");
        put("web_new_name_prompt", "Yeni ad:", "New name:", "Neuer Name:");
        put("web_wp_updated", "Duvar kağıdı güncellendi!", "Wallpaper updated!", "Hintergrund aktualisiert!");
        put("web_invalid_img", "Geçersiz görsel", "Invalid image", "Ungültiges Bild");
        put("web_iptv_tab", "IPTV", "IPTV", "IPTV");

        // v14.0 Built-in IPTV (M3U8 / Xtream) & Player
        put("iptv_title", "IPTV Kurulumu", "IPTV Setup", "IPTV-Einrichtung");
        put("iptv_channels_suffix", " kanal", " channels", " Kanäle");
        put("iptv_enter_m3u", "M3U / M3U8 URL Gir", "Enter M3U / M3U8 URL", "M3U / M3U8-URL eingeben");
        put("iptv_m3u_hint", "http://... veya get.php?username=...",
                "http://... or get.php?username=...",
                "http://... oder get.php?username=...");
        put("iptv_enter_xtream", "Xtream Codes Gir", "Enter Xtream Codes", "Xtream Codes eingeben");
        put("iptv_xtream_server", "Xtream Sunucu URL", "Xtream Server URL", "Xtream-Server-URL");
        put("iptv_xtream_server_hint", "Örn: http://panel.ornek.com:8080",
                "e.g. http://panel.example.com:8080",
                "z.B. http://panel.beispiel.de:8080");
        put("iptv_xtream_user", "Kullanıcı Adı", "Username", "Benutzername");
        put("iptv_xtream_pass", "Şifre", "Password", "Passwort");
        put("iptv_open_player", "Canlı TV / IPTV Oynatıcıyı Aç",
                "Open Live TV / IPTV Player",
                "Live-TV / IPTV-Player öffnen");
        put("iptv_sync_now", "Kanalları Güncelle (Senkronize Et)",
                "Sync Channels Now",
                "Kanäle jetzt synchronisieren");
        put("iptv_format_prefix", "Yayın Formatı: ", "Stream Format: ", "Stream-Format: ");
        put("iptv_via_web", "Telefondan Gir (Web Studio :8787)",
                "Setup from Phone (Web Studio :8787)",
                "Per Handy einrichten (Web Studio :8787)");
        put("iptv_clear", "IPTV Kaynağını Temizle", "Clear IPTV Source", "IPTV-Quelle löschen");
        put("iptv_syncing", "IPTV kanalları yükleniyor...",
                "Syncing IPTV channels...",
                "IPTV-Kanäle werden geladen...");
        put("iptv_sync_ok", " kanal yüklendi", " channels loaded", " Kanäle geladen");
        put("iptv_sync_err", "IPTV senkronizasyon hatası: ",
                "IPTV sync error: ",
                "IPTV-Synchronisierungsfehler: ");
        put("iptv_invalid_url", "Geçersiz URL (yalnızca http:// veya https://)",
                "Invalid URL (http:// or https:// only)",
                "Ungültige URL (nur http:// oder https://)");
        put("iptv_cleared", "IPTV kaynağı temizlendi", "IPTV source cleared", "IPTV-Quelle gelöscht");
        put("iptv_no_channels", "Henüz IPTV kanalı yok", "No IPTV channels loaded", "Keine IPTV-Kanäle geladen");
        put("iptv_player_hints", "OK: Kanallar  ·  ▲▼: Değiştir  ·  MENU: Seçenekler",
                "OK: Channels  ·  ▲▼: Zap  ·  MENU: Options",
                "OK: Kanäle  ·  ▲▼: Wechseln  ·  MENU: Optionen");
        put("iptv_channel_list", "Kanallar", "Channels", "Kanäle");
        put("iptv_options", "Oynatıcı Seçenekleri", "Player Options", "Player-Optionen");
        put("iptv_fav_add", "Favorilere Ekle", "Add to Favorites", "Zu Favoriten hinzufügen");
        put("iptv_fav_remove", "Favorilerden Çıkar", "Remove from Favorites", "Aus Favoriten entfernen");
        put("iptv_aspect_prefix", "En-Boy Oranı: ", "Aspect Ratio: ", "Seitenverhältnis: ");
        put("iptv_aspect_fit", "Sığdır", "Fit", "Anpassen");
        put("iptv_aspect_fill", "Doldur", "Fill", "Füllen");
        put("iptv_external_player", "Harici Oynatıcıda Aç", "Open in External Player", "Im externen Player öffnen");
        put("iptv_external_missing", "Uygun harici video oynatıcı bulunamadı",
                "No external video player found",
                "Kein externer Videoplayer gefunden");
        put("iptv_retry", "Tekrar Dene", "Retry", "Erneut versuchen");
        put("iptv_stream_error", "Yayın açılamadı veya codec desteklenmiyor",
                "Stream failed or codec unsupported",
                "Stream fehlgeschlagen oder Codec nicht unterstützt");
        put("iptv_buffering", "Yayın bağlanıyor...", "Connecting to stream...", "Verbinde mit Stream...");
        put("web_iptv_save", "Kaydet & Senkronize Et", "Save & Sync", "Speichern & Synchronisieren");
        put("web_iptv_saved", "IPTV kaydedildi", "IPTV saved", "IPTV gespeichert");
        put("iptv_virtual_app_name", "IPTV Kanalları", "IPTV Channels", "IPTV-Kanäle");

        // v14.3 Media3 ExoPlayer IPTV Engine, Diagnostics & External Fallback
        put("iptv_engine_prefix", "Oynatıcı Motoru: ", "Player Engine: ", "Player-Engine: ");
        put("iptv_engine_exo", "ExoPlayer (Önerilen)", "ExoPlayer (Recommended)", "ExoPlayer (Empfohlen)");
        put("iptv_engine_platform", "Android MediaPlayer", "Android MediaPlayer", "Android MediaPlayer");
        put("iptv_engine_external", "Harici Oynatıcı", "External Player", "Externer Player");
        put("iptv_ua_prefix", "User-Agent: ", "User-Agent: ", "User-Agent: ");
        put("iptv_trying_fallback", "Alternatif format deneniyor...",
                "Trying alternate format...",
                "Alternatives Format wird getestet...");
        put("iptv_reconnecting", "Yeniden bağlanıyor...",
                "Reconnecting...",
                "Verbindung wird wiederhergestellt...");
        put("iptv_switch_format", "Format Değiştir", "Switch Format", "Format wechseln");
        put("iptv_err_auth", "Sunucu erişimi reddetti (User-Agent veya abonelik)",
                "Access denied by server (User-Agent or credentials)",
                "Zugriff vom Server verweigert (User-Agent oder Zugangsdaten)");
        put("iptv_err_not_found", "Kanal çevrimdışı veya format uyumsuz",
                "Channel offline or unsupported format",
                "Kanal offline oder Format nicht unterstützt");
        put("iptv_err_server", "IPTV sunucu hatası", "IPTV server error", "IPTV-Serverfehler");
        put("iptv_err_timeout", "Bağlantı zaman aşımına uğradı",
                "Connection timed out",
                "Zeitüberschreitung bei der Verbindung");
        put("iptv_err_tls", "SSL/TLS sertifika hatası",
                "SSL/TLS certificate error",
                "SSL/TLS-Zertifikatsfehler");
        put("iptv_err_codec", "Video veya ses codec'i bu cihazda desteklenmiyor",
                "Video or audio codec unsupported on this device",
                "Video- oder Audio-Codec auf diesem Gerät nicht unterstützt");
        put("iptv_err_source", "Yayın akışı okunamadı",
                "Could not read stream",
                "Stream konnte nicht gelesen werden");

        // v15.0 Google TV Layout Mode & Circular Card Aspect
        put("layout_google_tv", "Google TV", "Google TV", "Google TV");
        put("aspect_circle", "Daire (Google TV)", "Circle (Google TV)", "Kreis (Google TV)");
        put("nav_home", "Ana Ekran", "Home", "Startseite");
        put("nav_live_tv", "Canlı TV", "Live", "Live-TV");
        put("nav_apps", "Uygulamalar", "Apps", "Apps");
        put("nav_search", "Ara", "Search", "Suche");
        put("gtv_live_now", "CANLI", "LIVE", "LIVE");
        put("gtv_watch_now", "İzle", "Watch now", "Jetzt ansehen");
        put("gtv_channel_guide", "Kanallar", "Channel list", "Senderliste");
        put("gtv_see_all", "Tümü", "See all", "Alle");
        put("gtv_open_iptv_setup", "IPTV Kur", "Setup IPTV", "IPTV einrichten");
        put("gtv_greeting_morning", "Günaydın", "Good morning", "Guten Morgen");
        put("gtv_greeting_afternoon", "İyi Günler", "Good afternoon", "Guten Tag");
        put("gtv_greeting_evening", "İyi Akşamlar", "Good evening", "Guten Abend");
        put("gtv_greeting_night", "İyi Geceler", "Good night", "Gute Nacht");
        put("gtv_hero_sub_empty", "Favori uygulamalarınız ve canlı TV kanallarınız bir arada",
                "Your favorite apps and live TV channels in one place",
                "Deine Lieblings-Apps und Live-TV-Sender an einem Ort");
    }

    private static void put(String key, String tr, String en, String de) {
        TABLE.put(key, new String[]{tr, en, de});
    }

    private L10n() {}

    public static int resolveEffectiveLang(UiPreferences prefs) {
        int mode = (prefs != null) ? prefs.getLanguageMode() : LANG_TR;
        if (mode == LANG_TR || mode == LANG_EN || mode == LANG_DE) {
            return mode;
        }
        String sys = Locale.getDefault().getLanguage();
        if ("de".equalsIgnoreCase(sys)) return LANG_DE;
        if ("tr".equalsIgnoreCase(sys)) return LANG_TR;
        return LANG_EN;
    }

    public static Locale getEffectiveLocale(UiPreferences prefs) {
        int lang = resolveEffectiveLang(prefs);
        if (lang == LANG_EN) return EN_LOCALE;
        if (lang == LANG_DE) return DE_LOCALE;
        return TR_LOCALE;
    }

    public static String t(UiPreferences prefs, String key) {
        return tForLang(resolveEffectiveLang(prefs), key);
    }

    public static String tForLang(int lang, String key) {
        String[] vals = TABLE.get(key);
        if (vals == null) return key;
        if (lang < 0 || lang >= vals.length) lang = LANG_TR;
        return vals[lang];
    }

    public static String getLanguageModeName(int mode) {
        switch (mode) {
            case LANG_EN: return "English";
            case LANG_DE: return "Deutsch";
            case LANG_AUTO: return "Otomatik / Auto";
            case LANG_TR:
            default: return "Türkçe";
        }
    }

    static Map<String, String[]> getTableSnapshotForTest() {
        return TABLE;
    }
}
