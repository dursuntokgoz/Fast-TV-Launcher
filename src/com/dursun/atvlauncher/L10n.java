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
        put("ott_channels", "OTT & TV Kanalları", "OTT & TV Channels", "OTT- & TV-Kanäle");
        put("edit_ott", "OTT Kanallarını Düzenle", "Edit OTT Channels", "OTT-Kanäle bearbeiten");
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
        put("language", "Dil / Language", "Language / Dil", "Sprache / Language");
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
        String[] vals = TABLE.get(key);
        if (vals == null) return key;
        int lang = resolveEffectiveLang(prefs);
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
