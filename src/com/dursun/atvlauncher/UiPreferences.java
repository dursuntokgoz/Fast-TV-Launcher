package com.dursun.atvlauncher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Centralized appearance, typography scale, layout, wallpaper, hidden-apps, blur,
 * and weather/forecast preferences.
 */
public class UiPreferences {
    private static final String PREFS_NAME = "atv_launcher_prefs";

    public static final int CORNER_SHARP = 0;   // 4dp (crisp architectural default)
    public static final int CORNER_SOFT = 1;    // 12dp
    public static final int CORNER_ROUNDED = 2; // 22dp

    public static final int ASPECT_RECT = 0;    // 16:9 full-bleed
    public static final int ASPECT_SQUARE = 1;  // 1:1
    public static final int ASPECT_CIRCLE = 2;  // 1:1 circular (Google TV style)

    public static final int SURFACE_AUTO_PALETTE = 0;   // Canlı Kart (vibrant brand / pearl)
    public static final int SURFACE_FROSTED_GLASS = 1;  // Buzlu Cam
    public static final int SURFACE_TRANSPARENT = 2;    // Şeffaf

    public static final int LABEL_ALWAYS = 0;
    public static final int LABEL_FOCUS_ONLY = 1;
    public static final int LABEL_HIDDEN = 2;

    public static final int CLOCK_HERO = 0;
    public static final int CLOCK_COMPACT = 1;
    public static final int CLOCK_OFF = 2;

    public static final int FONT_COMPACT = 0;   // 0.88x
    public static final int FONT_NORMAL = 1;    // 1.00x
    public static final int FONT_LARGE = 2;     // 1.14x
    public static final int FONT_XLARGE = 3;    // 1.28x

    public static final int HOME_LAYOUT_CLEAN_GRID = 0; // Borderless clean grid (default)
    public static final int HOME_LAYOUT_GLASS_DOCK = 1; // Optional frosted dock frame
    public static final int HOME_LAYOUT_DUAL_CARDS = 2; // Clean grid + full OTT cards
    public static final int HOME_LAYOUT_GOOGLE_TV = 3;  // Google TV (Top tabs + Hero + Horizontal rails)

    public static final int CLOCK_STYLE_LIGHT = 0;
    public static final int CLOCK_STYLE_EDITORIAL = 1;

    public static final int PERF_AUTO = 0;
    public static final int PERF_STANDARD = 1;
    public static final int PERF_TURBO = 2;

    public static final int SORT_CUSTOM = 0;
    public static final int SORT_AZ = 1;
    public static final int SORT_MOST_USED = 2;
    public static final int SORT_RECENT = 3;

    public static final int KEY_ACTION_NONE = 0;
    public static final int KEY_ACTION_SEARCH = 1;
    public static final int KEY_ACTION_RAM_BOOST = 2;
    public static final int KEY_ACTION_HDMI = 3;
    public static final int KEY_ACTION_RECENT = 4;
    public static final int KEY_ACTION_FOLDERS = 5;
    public static final int KEY_ACTION_SCREENSAVER = 6;

    public static final int DIMMER_OFF = 0;
    public static final int DIMMER_NIGHT = 1;
    public static final int DIMMER_CINEMA = 2;

    public static final int SCREENSAVER_OFF = 0;
    public static final int SCREENSAVER_2M = 1;
    public static final int SCREENSAVER_5M = 2;
    public static final int SCREENSAVER_10M = 3;

    private static final String KEY_CORNER_STYLE = "ui_corner_style_v5";
    private static final String KEY_CARD_ASPECT = "ui_card_aspect";
    private static final String KEY_CARD_SURFACE = "ui_card_surface";
    private static final String KEY_FAV_COLUMNS = "ui_fav_columns_v5";
    private static final String KEY_DRAWER_COLUMNS = "grid_columns_v5";
    private static final String KEY_LABEL_MODE = "ui_label_mode_v5";
    private static final String KEY_ACCENT_INDEX = "ui_accent_index";
    private static final String KEY_SCRIM_LEVEL = "ui_scrim_level_v5";
    private static final String KEY_CUSTOM_WALLPAPER = "ui_custom_wallpaper_enabled";

    private static final String KEY_FONT_SIZE = "ui_font_size_index";
    private static final String KEY_HOME_LAYOUT = "ui_home_layout_v5";
    private static final String KEY_AMBIENT_AURA = "ui_ambient_aura_v5";
    private static final String KEY_DRAWER_BLUR = "ui_drawer_bokeh_enabled";
    private static final String KEY_CLOCK_STYLE = "ui_clock_typography_style";
    private static final String KEY_SHOW_HIDDEN_APPS = "ui_show_hidden_apps";
    static final String KEY_PIN_CODE = "ui_pin_lock_code_v6";
    private static final String PIN_HASH_PREFIX = "sha256:";
    private static final SecureRandom PIN_RANDOM = new SecureRandom();

    private static final String KEY_LANG_MODE = "ui_lang_mode_v7";
    private static final String KEY_TEMP_FAHRENHEIT = "ui_temp_fahrenheit_v7";
    private static final String KEY_CLOCK_12H = "ui_clock_12h_v7";
    private static final String KEY_PERF_MODE = "ui_perf_mode_v7";
    private static final String KEY_BOOT_AUTO_APP = "ui_boot_auto_app_v7";
    private static final String KEY_ALL_APPS_SORT = "ui_all_apps_sort_v7";

    private static final String KEY_SHORTCUT_RED = "ui_shortcut_red_v8";
    private static final String KEY_SHORTCUT_GREEN = "ui_shortcut_green_v8";
    private static final String KEY_SHORTCUT_YELLOW = "ui_shortcut_yellow_v8";
    private static final String KEY_SHORTCUT_BLUE = "ui_shortcut_blue_v8";

    private static final String KEY_NIGHT_DIMMER = "ui_night_dimmer_v9";
    private static final String KEY_SCREENSAVER_TIMEOUT = "ui_screensaver_timeout_v9";

    private static final String KEY_CLOCK_MODE = "ui_clock_mode";
    private static final String KEY_WEATHER_ENABLED = "ui_weather_enabled";
    private static final String KEY_WEATHER_AUTO = "ui_weather_auto_location";
    private static final String KEY_WEATHER_CITY = "ui_weather_city";
    private static final String KEY_WEATHER_LAT = "ui_weather_lat";
    private static final String KEY_WEATHER_LON = "ui_weather_lon";
    private static final String KEY_WEATHER_TEMP = "ui_weather_temp";
    private static final String KEY_WEATHER_MIN = "ui_weather_min";
    private static final String KEY_WEATHER_MAX = "ui_weather_max";
    private static final String KEY_WEATHER_CODE = "ui_weather_code";
    private static final String KEY_WEATHER_HUMIDITY = "ui_weather_humidity";
    private static final String KEY_WEATHER_FORECAST_CSV = "ui_weather_forecast_5d";
    private static final String KEY_WEATHER_IS_DAY = "ui_weather_is_day";
    private static final String KEY_WEATHER_FORECAST_DATE = "ui_weather_forecast_date";
    private static final String KEY_WEATHER_TS = "ui_weather_ts";
    private static final String KEY_LAST_UPDATE_CHECK_MS = "ui_last_update_check_ms";
    private static final String KEY_DISMISSED_UPDATE_VER = "ui_dismissed_update_ver";

    private static final int[] ACCENT_COLORS = {
            0xFFFFFFFF, // Saf Beyaz
            0xFFF5C563, // Sıcak Altın
            0xFF7DD3FC, // Buz Mavisi
            0xFF34D399  // Zümrüt
    };

    private static final float[] FONT_SCALES = {
            0.88f,
            1.00f,
            1.14f,
            1.28f
    };

    private static final String[] FONT_KEYS = {
            "font_small",
            "font_normal",
            "font_large",
            "font_xlarge"
    };

    private final Context context;
    private final SharedPreferences prefs;

    public UiPreferences(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getCornerStyle() {
        return prefs.getInt(KEY_CORNER_STYLE, CORNER_SHARP);
    }

    public void setCornerStyle(int style) {
        prefs.edit().putInt(KEY_CORNER_STYLE, Math.max(0, Math.min(2, style))).apply();
    }

    public int getCornerRadiusPx(float density) {
        switch (getCornerStyle()) {
            case CORNER_SOFT:
                return Math.round(12 * density);
            case CORNER_ROUNDED:
                return Math.round(22 * density);
            case CORNER_SHARP:
            default:
                return Math.round(4 * density);
        }
    }

    public String getCornerStyleName() {
        switch (getCornerStyle()) {
            case CORNER_SOFT: return L10n.t(this, "corner_soft");
            case CORNER_ROUNDED: return L10n.t(this, "corner_rounded");
            case CORNER_SHARP:
            default: return L10n.t(this, "corner_sharp");
        }
    }

    public int getCardAspect() {
        int val = prefs.getInt(KEY_CARD_ASPECT, ASPECT_RECT);
        return Math.max(ASPECT_RECT, Math.min(ASPECT_CIRCLE, val));
    }

    public void setCardAspect(int aspect) {
        prefs.edit().putInt(KEY_CARD_ASPECT, Math.max(ASPECT_RECT, Math.min(ASPECT_CIRCLE, aspect))).apply();
    }

    public boolean isSquareOrCircleAspect() {
        int a = getCardAspect();
        return a == ASPECT_SQUARE || a == ASPECT_CIRCLE;
    }

    public float getAspectRatio() {
        int a = getCardAspect();
        if (a == ASPECT_CIRCLE) return 1.0f;
        if (a == ASPECT_SQUARE) return 0.96f;
        return 0.5625f;
    }

    public String getCardAspectName() {
        int a = getCardAspect();
        if (a == ASPECT_CIRCLE) return L10n.t(this, "aspect_circle");
        if (a == ASPECT_SQUARE) return L10n.t(this, "aspect_square");
        return L10n.t(this, "aspect_rect");
    }

    public int getCardSurface() {
        return prefs.getInt(KEY_CARD_SURFACE, SURFACE_AUTO_PALETTE);
    }

    public void setCardSurface(int surface) {
        prefs.edit().putInt(KEY_CARD_SURFACE, Math.max(0, Math.min(2, surface))).apply();
    }

    public String getCardSurfaceName() {
        switch (getCardSurface()) {
            case SURFACE_FROSTED_GLASS: return L10n.t(this, "surface_glass");
            case SURFACE_TRANSPARENT: return L10n.t(this, "surface_transparent");
            default: return L10n.t(this, "surface_vibrant");
        }
    }

    public int getFavColumns() {
        return prefs.getInt(KEY_FAV_COLUMNS, 5);
    }

    public void setFavColumns(int cols) {
        prefs.edit().putInt(KEY_FAV_COLUMNS, Math.max(4, Math.min(7, cols))).apply();
    }

    public int getDrawerColumns() {
        return prefs.getInt(KEY_DRAWER_COLUMNS, 5);
    }

    public void setDrawerColumns(int cols) {
        prefs.edit().putInt(KEY_DRAWER_COLUMNS, Math.max(4, Math.min(7, cols))).apply();
    }

    public int getLabelMode() {
        return prefs.getInt(KEY_LABEL_MODE, LABEL_HIDDEN);
    }

    public void setLabelMode(int mode) {
        prefs.edit().putInt(KEY_LABEL_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getLabelModeName() {
        switch (getLabelMode()) {
            case LABEL_FOCUS_ONLY: return L10n.t(this, "label_focus");
            case LABEL_HIDDEN: return L10n.t(this, "label_hide");
            default: return L10n.t(this, "label_always");
        }
    }

    public int getAccentIndex() {
        return prefs.getInt(KEY_ACCENT_INDEX, 0);
    }

    public void setAccentIndex(int idx) {
        prefs.edit().putInt(KEY_ACCENT_INDEX, Math.max(0, Math.min(ACCENT_COLORS.length - 1, idx))).apply();
    }

    public int getAccentColor() {
        return ACCENT_COLORS[getAccentIndex() % ACCENT_COLORS.length];
    }

    public int[] getAccentColors() {
        return ACCENT_COLORS;
    }

    public float getScrimAlphaMultiplier() {
        switch (getScrimLevel()) {
            case 0: return 0.25f;
            case 2: return 1.15f;
            case 3: return 1.65f;
            default: return 0.65f;
        }
    }

    public int getScrimLevel() {
        return prefs.getInt(KEY_SCRIM_LEVEL, 0);
    }

    public void setScrimLevel(int level) {
        prefs.edit().putInt(KEY_SCRIM_LEVEL, Math.max(0, Math.min(3, level))).apply();
    }

    public String getScrimLabel() {
        switch (getScrimLevel()) {
            case 0: return L10n.t(this, "scrim_10");
            case 2: return L10n.t(this, "scrim_45");
            case 3: return L10n.t(this, "scrim_70");
            default: return L10n.t(this, "scrim_25");
        }
    }

    public boolean isCustomWallpaperEnabled() {
        return prefs.getBoolean(KEY_CUSTOM_WALLPAPER, false);
    }

    public void setCustomWallpaperEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CUSTOM_WALLPAPER, enabled).apply();
    }

    public File getCustomWallpaperFile() {
        return new File(context.getFilesDir(), "user_wallpaper.jpg");
    }

    // Typography scaling
    public int getFontSizeIndex() {
        return prefs.getInt(KEY_FONT_SIZE, FONT_NORMAL);
    }

    public void setFontSizeIndex(int idx) {
        prefs.edit().putInt(KEY_FONT_SIZE, Math.max(0, Math.min(FONT_SCALES.length - 1, idx))).apply();
    }

    public float getFontScale() {
        return FONT_SCALES[getFontSizeIndex() % FONT_SCALES.length];
    }

    public float sp(float baseSp) {
        return baseSp * getFontScale();
    }

    public float spClamped(float baseSp, float maxScale) {
        return baseSp * Math.min(maxScale, getFontScale());
    }

    public String getFontSizeName() {
        return L10n.t(this, FONT_KEYS[getFontSizeIndex() % FONT_KEYS.length]);
    }

    // Home layout mode
    public int getHomeLayout() {
        int val = prefs.getInt(KEY_HOME_LAYOUT, HOME_LAYOUT_CLEAN_GRID);
        return Math.max(HOME_LAYOUT_CLEAN_GRID, Math.min(HOME_LAYOUT_GOOGLE_TV, val));
    }

    public void setHomeLayout(int mode) {
        prefs.edit().putInt(KEY_HOME_LAYOUT, Math.max(HOME_LAYOUT_CLEAN_GRID, Math.min(HOME_LAYOUT_GOOGLE_TV, mode))).apply();
    }

    public boolean isGoogleTvLayout() {
        return getHomeLayout() == HOME_LAYOUT_GOOGLE_TV;
    }

    public String getHomeLayoutName() {
        switch (getHomeLayout()) {
            case HOME_LAYOUT_GLASS_DOCK: return L10n.t(this, "layout_dock");
            case HOME_LAYOUT_DUAL_CARDS: return L10n.t(this, "layout_dual");
            case HOME_LAYOUT_GOOGLE_TV: return L10n.t(this, "layout_google_tv");
            case HOME_LAYOUT_CLEAN_GRID:
            default: return L10n.t(this, "layout_clean");
        }
    }

    // Show hidden apps toggle in All Apps
    public boolean isShowHiddenApps() {
        return prefs.getBoolean(KEY_SHOW_HIDDEN_APPS, false);
    }

    public void setShowHiddenApps(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_HIDDEN_APPS, show).apply();
    }

    // Optional 4-digit PIN lock for Settings & Hidden Apps (stored as salted SHA-256)
    public String getPinCode() {
        return prefs.getString(KEY_PIN_CODE, "");
    }

    public boolean isPinEnabled() {
        return isValidStoredPin(getPinCode());
    }

    static boolean isValidStoredPin(String stored) {
        if (stored == null || stored.isEmpty()) return false;
        if (stored.length() == 4) return true;
        if (stored.startsWith(PIN_HASH_PREFIX)) {
            String rest = stored.substring(PIN_HASH_PREFIX.length());
            int sep = rest.indexOf(':');
            return sep > 0 && sep < rest.length() - 1;
        }
        return false;
    }

    public void setPinCode(String pin) {
        if (pin == null || pin.trim().length() != 4) {
            prefs.edit().remove(KEY_PIN_CODE).apply();
        } else {
            String hashed = hashPinForStorage(pin.trim());
            if (!hashed.isEmpty()) {
                prefs.edit().putString(KEY_PIN_CODE, hashed).apply();
            }
        }
    }

    public boolean verifyPin(String entered) {
        String stored = getPinCode();
        boolean ok = verifyPinAgainstStored(entered, stored);
        // Transparently migrate legacy plaintext 4-digit PIN to salted SHA-256 on first match
        if (ok && stored != null && stored.length() == 4) {
            setPinCode(entered);
        }
        return ok;
    }

    static String hashPinForStorage(String pin) {
        if (pin == null || pin.length() != 4) return "";
        try {
            byte[] salt = new byte[16];
            PIN_RANDOM.nextBytes(salt);
            String saltHex = toHex(salt);
            String hashHex = sha256Hex(saltHex + ":" + pin);
            return PIN_HASH_PREFIX + saltHex + ":" + hashHex;
        } catch (Exception ignored) {
            return "";
        }
    }

    static boolean verifyPinAgainstStored(String entered, String stored) {
        if (entered == null || stored == null || stored.isEmpty()) return false;
        String clean = entered.trim();
        if (clean.length() != 4) return false;
        try {
            if (stored.startsWith(PIN_HASH_PREFIX)) {
                String rest = stored.substring(PIN_HASH_PREFIX.length());
                int sep = rest.indexOf(':');
                if (sep <= 0 || sep >= rest.length() - 1) return false;
                String saltHex = rest.substring(0, sep);
                String expectedHashHex = rest.substring(sep + 1);
                String actualHashHex = sha256Hex(saltHex + ":" + clean);
                return MessageDigest.isEqual(
                        expectedHashHex.getBytes("UTF-8"),
                        actualHashHex.getBytes("UTF-8"));
            }
            // Legacy plaintext 4-digit PIN backward compatibility
            if (stored.length() == 4) {
                return MessageDigest.isEqual(
                        stored.getBytes("UTF-8"),
                        clean.getBytes("UTF-8"));
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static String sha256Hex(String input) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(input.getBytes("UTF-8"));
        return toHex(digest);
    }

    private static String toHex(byte[] bytes) {
        char[] hexChars = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = hexChars[v >>> 4];
            out[i * 2 + 1] = hexChars[v & 0x0F];
        }
        return new String(out);
    }

    // Dynamic ambient aura & Stage 2 bokeh blur
    public boolean isAmbientAuraEnabled() {
        return prefs.getBoolean(KEY_AMBIENT_AURA, false);
    }

    public void setAmbientAuraEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AMBIENT_AURA, enabled).apply();
    }

    public boolean isDrawerBlurEnabled() {
        return prefs.getBoolean(KEY_DRAWER_BLUR, true);
    }

    public void setDrawerBlurEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DRAWER_BLUR, enabled).apply();
    }

    public int getClockStyle() {
        return prefs.getInt(KEY_CLOCK_STYLE, CLOCK_STYLE_LIGHT);
    }

    public void setClockStyle(int style) {
        prefs.edit().putInt(KEY_CLOCK_STYLE, style == CLOCK_STYLE_EDITORIAL ? CLOCK_STYLE_EDITORIAL : CLOCK_STYLE_LIGHT).apply();
    }

    public String getClockStyleName() {
        return getClockStyle() == CLOCK_STYLE_EDITORIAL
                ? L10n.t(this, "clock_editorial")
                : L10n.t(this, "clock_light");
    }

    public int getClockMode() {
        return prefs.getInt(KEY_CLOCK_MODE, CLOCK_HERO);
    }

    public void setClockMode(int mode) {
        prefs.edit().putInt(KEY_CLOCK_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getClockModeName() {
        switch (getClockMode()) {
            case CLOCK_COMPACT: return L10n.t(this, "clock_topbar");
            case CLOCK_OFF: return L10n.t(this, "off");
            default: return L10n.t(this, "clock_hero");
        }
    }

    public boolean isWeatherEnabled() {
        return prefs.getBoolean(KEY_WEATHER_ENABLED, true);
    }

    public void setWeatherEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_WEATHER_ENABLED, enabled).apply();
    }

    public boolean isWeatherAutoLocation() {
        return prefs.getBoolean(KEY_WEATHER_AUTO, true);
    }

    public String getWeatherCity() {
        return prefs.getString(KEY_WEATHER_CITY, "");
    }

    public double getWeatherLat() {
        return Double.longBitsToDouble(prefs.getLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(39.9334d)));
    }

    public double getWeatherLon() {
        return Double.longBitsToDouble(prefs.getLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(32.8597d)));
    }

    public boolean hasResolvedCoordinates() {
        return prefs.contains(KEY_WEATHER_LAT) && prefs.contains(KEY_WEATHER_LON)
                && !getWeatherCity().isEmpty();
    }

    public void setWeatherAutoDetected(String city, double lat, double lon) {
        prefs.edit()
                .putBoolean(KEY_WEATHER_AUTO, true)
                .putString(KEY_WEATHER_CITY, city)
                .putLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(lat))
                .putLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(lon))
                .apply();
    }

    public void enableAutoLocationResetCache() {
        prefs.edit()
                .putBoolean(KEY_WEATHER_AUTO, true)
                .remove(KEY_WEATHER_CITY)
                .remove(KEY_WEATHER_LAT)
                .remove(KEY_WEATHER_LON)
                .remove(KEY_WEATHER_TS)
                .remove(KEY_WEATHER_FORECAST_CSV)
                .apply();
    }

    public void setWeatherManualCity(String city, double lat, double lon) {
        prefs.edit()
                .putBoolean(KEY_WEATHER_AUTO, false)
                .putString(KEY_WEATHER_CITY, city)
                .putLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(lat))
                .putLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(lon))
                .remove(KEY_WEATHER_TS)
                .remove(KEY_WEATHER_FORECAST_CSV)
                .apply();
    }

    public void cacheWeatherFull(float temp, float min, float max, int code, int humidity, String forecastCsv) {
        cacheWeatherFull(temp, min, max, code, humidity, forecastCsv, true, "");
    }

    public void cacheWeatherFull(
            float temp,
            float min,
            float max,
            int code,
            int humidity,
            String forecastCsv,
            boolean isDay,
            String forecastDateIso) {
        SharedPreferences.Editor ed = prefs.edit()
                .putFloat(KEY_WEATHER_TEMP, temp)
                .putFloat(KEY_WEATHER_MIN, min)
                .putFloat(KEY_WEATHER_MAX, max)
                .putInt(KEY_WEATHER_CODE, code)
                .putBoolean(KEY_WEATHER_IS_DAY, isDay)
                .putLong(KEY_WEATHER_TS, System.currentTimeMillis());
        if (humidity >= 0) {
            ed.putInt(KEY_WEATHER_HUMIDITY, humidity);
        }
        if (forecastCsv != null) {
            ed.putString(KEY_WEATHER_FORECAST_CSV, forecastCsv);
        }
        if (forecastDateIso != null) {
            ed.putString(KEY_WEATHER_FORECAST_DATE, forecastDateIso);
        }
        ed.apply();
    }

    public boolean hasValidWeatherCache() {
        long ts = prefs.getLong(KEY_WEATHER_TS, 0L);
        return ts > 0 && (System.currentTimeMillis() - ts) < 30L * 60L * 1000L
                && !getCachedForecastCsv().isEmpty();
    }

    public boolean hasAnyWeatherCache() {
        return prefs.getLong(KEY_WEATHER_TS, 0L) > 0L;
    }

    public float getCachedTemp() { return prefs.getFloat(KEY_WEATHER_TEMP, 0f); }
    public float getCachedMin() { return prefs.getFloat(KEY_WEATHER_MIN, 0f); }
    public float getCachedMax() { return prefs.getFloat(KEY_WEATHER_MAX, 0f); }
    public int getCachedWeatherCode() { return prefs.getInt(KEY_WEATHER_CODE, 0); }
    public int getCachedHumidity() { return prefs.getInt(KEY_WEATHER_HUMIDITY, -1); }
    public String getCachedForecastCsv() { return prefs.getString(KEY_WEATHER_FORECAST_CSV, ""); }
    public boolean isCachedWeatherDay() { return prefs.getBoolean(KEY_WEATHER_IS_DAY, true); }
    public String getCachedForecastDate() { return prefs.getString(KEY_WEATHER_FORECAST_DATE, ""); }
    public long getWeatherTimestamp() { return prefs.getLong(KEY_WEATHER_TS, 0L); }

    public long getLastUpdateCheckMs() {
        return prefs.getLong(KEY_LAST_UPDATE_CHECK_MS, 0L);
    }

    public void setLastUpdateCheckMs(long tsMs) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MS, Math.max(0L, tsMs)).apply();
    }

    public String getDismissedUpdateVersion() {
        return prefs.getString(KEY_DISMISSED_UPDATE_VER, "");
    }

    public void setDismissedUpdateVersion(String version) {
        prefs.edit().putString(KEY_DISMISSED_UPDATE_VER, version != null ? version.trim() : "").apply();
    }

    // v7.0 Global i18n, Units, Clock Format, Turbo Performance, Boot Auto-Launch & Sort
    public int getLanguageMode() {
        return prefs.getInt(KEY_LANG_MODE, L10n.LANG_TR);
    }

    public void setLanguageMode(int mode) {
        prefs.edit().putInt(KEY_LANG_MODE, Math.max(0, Math.min(3, mode))).apply();
    }

    public boolean isFahrenheit() {
        return prefs.getBoolean(KEY_TEMP_FAHRENHEIT, false);
    }

    public void setFahrenheit(boolean f) {
        prefs.edit().putBoolean(KEY_TEMP_FAHRENHEIT, f).apply();
    }

    public int formatTempValue(float celsius) {
        if (isFahrenheit()) {
            return Math.round(celsius * 9f / 5f + 32f);
        }
        return Math.round(celsius);
    }

    public String getTempUnitLabel() {
        return isFahrenheit() ? "°F" : "°C";
    }

    public boolean isClock12Hour() {
        return prefs.getBoolean(KEY_CLOCK_12H, false);
    }

    public void setClock12Hour(boolean is12h) {
        prefs.edit().putBoolean(KEY_CLOCK_12H, is12h).apply();
    }

    public String getClockFormatPattern() {
        return isClock12Hour() ? "h:mm a" : "HH:mm";
    }

    public String getClockFormatLabel() {
        return isClock12Hour() ? "12h (AM/PM)" : "24h";
    }

    public int getPerfMode() {
        return prefs.getInt(KEY_PERF_MODE, PERF_AUTO);
    }

    public void setPerfMode(int mode) {
        prefs.edit().putInt(KEY_PERF_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getPerfModeName() {
        int m = getPerfMode();
        if (m == PERF_TURBO) {
            return L10n.t(this, "perf_turbo");
        }
        if (m == PERF_STANDARD) {
            return L10n.t(this, "perf_standard");
        }
        return L10n.t(this, "auto") + (isLowRamHardware() ? " (Turbo)" : "");
    }

    private Boolean cachedLowRamHardware = null;

    public boolean isLowRamHardware() {
        if (cachedLowRamHardware != null) return cachedLowRamHardware;
        boolean low = false;
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                if (am.isLowRamDevice()) {
                    low = true;
                } else {
                    ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    long totalMb = mi.totalMem / (1024L * 1024L);
                    if (totalMb > 0 && totalMb <= 2200L) {
                        low = true;
                    }
                }
            }
        } catch (Exception ignored) {}
        cachedLowRamHardware = low;
        return low;
    }

    public boolean isTurboActive() {
        int m = getPerfMode();
        if (m == PERF_TURBO) return true;
        if (m == PERF_STANDARD) return false;
        return isLowRamHardware();
    }

    public String getBootAutoApp() {
        return prefs.getString(KEY_BOOT_AUTO_APP, "");
    }

    public void setBootAutoApp(String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) {
            prefs.edit().remove(KEY_BOOT_AUTO_APP).apply();
        } else {
            prefs.edit().putString(KEY_BOOT_AUTO_APP, pkg.trim()).apply();
        }
    }

    public int getAllAppsSortMode() {
        return prefs.getInt(KEY_ALL_APPS_SORT, SORT_CUSTOM);
    }

    public void setAllAppsSortMode(int mode) {
        prefs.edit().putInt(KEY_ALL_APPS_SORT, Math.max(0, Math.min(3, mode))).apply();
    }

    public String getAllAppsSortName() {
        switch (getAllAppsSortMode()) {
            case SORT_AZ: return L10n.t(this, "sort_az");
            case SORT_MOST_USED: return L10n.t(this, "sort_most_used");
            case SORT_RECENT: return L10n.t(this, "sort_recent");
            case SORT_CUSTOM:
            default: return L10n.t(this, "sort_custom");
        }
    }

    // v8.0 Remote Color Key Shortcuts
    public int getColorKeyAction(int slot) {
        switch (slot) {
            case 0: return prefs.getInt(KEY_SHORTCUT_RED, KEY_ACTION_RAM_BOOST);
            case 1: return prefs.getInt(KEY_SHORTCUT_GREEN, KEY_ACTION_HDMI);
            case 2: return prefs.getInt(KEY_SHORTCUT_YELLOW, KEY_ACTION_RECENT);
            case 3:
            default: return prefs.getInt(KEY_SHORTCUT_BLUE, KEY_ACTION_SEARCH);
        }
    }

    public void setColorKeyAction(int slot, int action) {
        int clamped = Math.max(0, Math.min(6, action));
        String k = (slot == 0) ? KEY_SHORTCUT_RED
                : (slot == 1 ? KEY_SHORTCUT_GREEN
                : (slot == 2 ? KEY_SHORTCUT_YELLOW : KEY_SHORTCUT_BLUE));
        prefs.edit().putInt(k, clamped).apply();
    }

    public String getKeyActionName(int action) {
        switch (action) {
            case KEY_ACTION_SEARCH: return L10n.t(this, "key_search");
            case KEY_ACTION_RAM_BOOST: return L10n.t(this, "key_ram");
            case KEY_ACTION_HDMI: return L10n.t(this, "key_hdmi");
            case KEY_ACTION_RECENT: return L10n.t(this, "key_recent");
            case KEY_ACTION_FOLDERS: return L10n.t(this, "key_folders");
            case KEY_ACTION_SCREENSAVER: return L10n.t(this, "key_screensaver");
            case KEY_ACTION_NONE:
            default: return L10n.t(this, "off");
        }
    }

    // v9.0 Night / Cinema Dimmer & OLED Ambient Screensaver
    public int getNightDimmerMode() {
        return prefs.getInt(KEY_NIGHT_DIMMER, DIMMER_OFF);
    }

    public void setNightDimmerMode(int mode) {
        prefs.edit().putInt(KEY_NIGHT_DIMMER, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getNightDimmerName() {
        switch (getNightDimmerMode()) {
            case DIMMER_NIGHT: return L10n.t(this, "dimmer_night");
            case DIMMER_CINEMA: return L10n.t(this, "dimmer_cinema");
            case DIMMER_OFF:
            default: return L10n.t(this, "off");
        }
    }

    public int getScreensaverTimeoutMode() {
        return prefs.getInt(KEY_SCREENSAVER_TIMEOUT, SCREENSAVER_OFF);
    }

    public void setScreensaverTimeoutMode(int mode) {
        prefs.edit().putInt(KEY_SCREENSAVER_TIMEOUT, Math.max(0, Math.min(3, mode))).apply();
    }

    public long getScreensaverTimeoutMs() {
        switch (getScreensaverTimeoutMode()) {
            case SCREENSAVER_2M: return 2L * 60L * 1000L;
            case SCREENSAVER_5M: return 5L * 60L * 1000L;
            case SCREENSAVER_10M: return 10L * 60L * 1000L;
            case SCREENSAVER_OFF:
            default: return 0L;
        }
    }

    // v11.0 Premium features: Dynamic Wallpaper, Live GPU Shaders, Screensaver Style, Focus Sound & Media Bar
    public static final int SCREENSAVER_STYLE_OLED = 0;
    public static final int SCREENSAVER_STYLE_CINEMA = 1;
    public static final int SCREENSAVER_STYLE_BIG_CLOCK = 2;

    private static final String KEY_DYNAMIC_WP_MODE = "ui_dynamic_wp_mode_v11";
    private static final String KEY_BING_TITLE = "ui_bing_wp_title_v11";
    private static final String KEY_BING_FETCH_MS = "ui_bing_wp_fetch_ms_v11";
    private static final String KEY_LIVE_SHADER_MODE = "ui_live_shader_mode_v11";
    private static final String KEY_SCREENSAVER_STYLE = "ui_screensaver_style_v11";
    private static final String KEY_FOCUS_SOUND = "ui_focus_sound_v11";
    private static final String KEY_MEDIA_BAR = "ui_media_bar_v11";
    private static final String KEY_SHOW_OEM_UTILITIES = "ui_show_oem_utilities_v12";

    public int getDynamicWallpaperMode() {
        return prefs.getInt(KEY_DYNAMIC_WP_MODE, DynamicWallpaperEngine.MODE_STATIC);
    }

    public void setDynamicWallpaperMode(int mode) {
        prefs.edit().putInt(KEY_DYNAMIC_WP_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getDynamicWallpaperModeName() {
        switch (getDynamicWallpaperMode()) {
            case DynamicWallpaperEngine.MODE_BING_DAILY: return L10n.t(this, "dyn_wp_bing");
            case DynamicWallpaperEngine.MODE_TIME_OF_DAY: return L10n.t(this, "dyn_wp_time");
            case DynamicWallpaperEngine.MODE_STATIC:
            default: return L10n.t(this, "dyn_wp_static");
        }
    }

    public long getBingLastFetchMs() {
        return prefs.getLong(KEY_BING_FETCH_MS, 0L);
    }

    public void setBingWallpaperMeta(String title, long fetchMs) {
        prefs.edit()
                .putString(KEY_BING_TITLE, title != null ? title : "")
                .putLong(KEY_BING_FETCH_MS, fetchMs)
                .apply();
    }

    public int getLiveShaderMode() {
        return prefs.getInt(KEY_LIVE_SHADER_MODE, LiveShaderWallpaperView.SHADER_OFF);
    }

    public void setLiveShaderMode(int mode) {
        prefs.edit().putInt(KEY_LIVE_SHADER_MODE, Math.max(0, Math.min(4, mode))).apply();
    }

    public String getLiveShaderModeName() {
        switch (getLiveShaderMode()) {
            case LiveShaderWallpaperView.SHADER_BOKEH: return L10n.t(this, "shader_bokeh");
            case LiveShaderWallpaperView.SHADER_AURORA: return L10n.t(this, "shader_aurora");
            case LiveShaderWallpaperView.SHADER_WAVES: return L10n.t(this, "shader_waves");
            case LiveShaderWallpaperView.SHADER_NEBULA: return L10n.t(this, "shader_nebula");
            case LiveShaderWallpaperView.SHADER_OFF:
            default: return L10n.t(this, "off");
        }
    }

    public int getScreensaverStyle() {
        return prefs.getInt(KEY_SCREENSAVER_STYLE, SCREENSAVER_STYLE_OLED);
    }

    public void setScreensaverStyle(int style) {
        prefs.edit().putInt(KEY_SCREENSAVER_STYLE, Math.max(0, Math.min(2, style))).apply();
    }

    public String getScreensaverStyleName() {
        switch (getScreensaverStyle()) {
            case SCREENSAVER_STYLE_CINEMA: return L10n.t(this, "ss_cinema");
            case SCREENSAVER_STYLE_BIG_CLOCK: return L10n.t(this, "ss_big_clock");
            case SCREENSAVER_STYLE_OLED:
            default: return L10n.t(this, "ss_oled");
        }
    }

    public boolean isFocusSoundEnabled() {
        return prefs.getBoolean(KEY_FOCUS_SOUND, false);
    }

    public void setFocusSoundEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FOCUS_SOUND, enabled).apply();
    }

    public boolean isMediaBarEnabled() {
        return prefs.getBoolean(KEY_MEDIA_BAR, true);
    }

    public void setMediaBarEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MEDIA_BAR, enabled).apply();
    }

    public boolean isShowOemUtilities() {
        return prefs.getBoolean(KEY_SHOW_OEM_UTILITIES, false);
    }

    public void setShowOemUtilities(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_OEM_UTILITIES, show).apply();
    }

    public String getScreensaverTimeoutName() {
        String unit = L10n.t(this, "min_suffix");
        switch (getScreensaverTimeoutMode()) {
            case SCREENSAVER_2M: return "2 " + unit;
            case SCREENSAVER_5M: return "5 " + unit;
            case SCREENSAVER_10M: return "10 " + unit;
            case SCREENSAVER_OFF:
            default: return L10n.t(this, "off");
        }
    }
}
