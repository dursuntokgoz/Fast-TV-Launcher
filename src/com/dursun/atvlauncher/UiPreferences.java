package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/**
 * Centralized appearance, typography scale, layout, wallpaper, blur, and widget preferences.
 */
public class UiPreferences {
    private static final String PREFS_NAME = "atv_launcher_prefs";

    public static final int CORNER_SHARP = 0;   // 4dp
    public static final int CORNER_SOFT = 1;    // 12dp
    public static final int CORNER_ROUNDED = 2; // 24dp

    public static final int ASPECT_RECT = 0;    // 16:10
    public static final int ASPECT_SQUARE = 1;  // 1:1

    public static final int SURFACE_AUTO_PALETTE = 0;
    public static final int SURFACE_FROSTED_GLASS = 1;
    public static final int SURFACE_TRANSPARENT = 2;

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

    public static final int HOME_LAYOUT_GLASS_DOCK = 0;
    public static final int HOME_LAYOUT_MINIMAL = 1;
    public static final int HOME_LAYOUT_DUAL_CARDS = 2;

    public static final int CLOCK_STYLE_LIGHT = 0;
    public static final int CLOCK_STYLE_EDITORIAL = 1;

    private static final String KEY_CORNER_STYLE = "ui_corner_style";
    private static final String KEY_CARD_ASPECT = "ui_card_aspect";
    private static final String KEY_CARD_SURFACE = "ui_card_surface";
    private static final String KEY_FAV_COLUMNS = "ui_fav_columns";
    private static final String KEY_DRAWER_COLUMNS = "grid_columns";
    private static final String KEY_LABEL_MODE = "ui_label_mode";
    private static final String KEY_ACCENT_INDEX = "ui_accent_index";
    private static final String KEY_SCRIM_LEVEL = "ui_scrim_level";
    private static final String KEY_CUSTOM_WALLPAPER = "ui_custom_wallpaper_enabled";

    private static final String KEY_FONT_SIZE = "ui_font_size_index";
    private static final String KEY_HOME_LAYOUT = "ui_home_layout_mode";
    private static final String KEY_AMBIENT_AURA = "ui_ambient_aura_enabled";
    private static final String KEY_DRAWER_BLUR = "ui_drawer_bokeh_enabled";
    private static final String KEY_CLOCK_STYLE = "ui_clock_typography_style";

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
    private static final String KEY_WEATHER_TS = "ui_weather_ts";

    private static final int[] ACCENT_COLORS = {
            0xFFFFFFFF, // Saf Beyaz
            0xFFF5C563, // Sıcak Altın
            0xFF7DD3FC, // Buz Mavisi
            0xFF34D399  // Zümrüt
    };

    private static final String[] ACCENT_NAMES = {
            "Saf Beyaz",
            "Sıcak Altın",
            "Buz Mavisi",
            "Zümrüt"
    };

    private static final float[] FONT_SCALES = {
            0.88f,
            1.00f,
            1.14f,
            1.28f
    };

    private static final String[] FONT_NAMES = {
            "Küçük",
            "Normal",
            "Büyük",
            "Çok Büyük"
    };

    private final Context context;
    private final SharedPreferences prefs;

    public UiPreferences(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getCornerStyle() {
        return prefs.getInt(KEY_CORNER_STYLE, CORNER_SOFT);
    }

    public void setCornerStyle(int style) {
        prefs.edit().putInt(KEY_CORNER_STYLE, Math.max(0, Math.min(2, style))).apply();
    }

    public int getCornerRadiusPx(float density) {
        switch (getCornerStyle()) {
            case CORNER_SHARP:
                return Math.round(4 * density);
            case CORNER_ROUNDED:
                return Math.round(24 * density);
            case CORNER_SOFT:
            default:
                return Math.round(12 * density);
        }
    }

    public String getCornerStyleName() {
        switch (getCornerStyle()) {
            case CORNER_SHARP: return "Köşeli";
            case CORNER_ROUNDED: return "Yuvarlak";
            default: return "Yumuşak";
        }
    }

    public int getCardAspect() {
        return prefs.getInt(KEY_CARD_ASPECT, ASPECT_RECT);
    }

    public void setCardAspect(int aspect) {
        prefs.edit().putInt(KEY_CARD_ASPECT, aspect == ASPECT_SQUARE ? ASPECT_SQUARE : ASPECT_RECT).apply();
    }

    public float getAspectRatio() {
        return getCardAspect() == ASPECT_SQUARE ? 0.96f : 0.60f;
    }

    public String getCardAspectName() {
        return getCardAspect() == ASPECT_SQUARE ? "Kare" : "Dikdörtgen";
    }

    public int getCardSurface() {
        return prefs.getInt(KEY_CARD_SURFACE, SURFACE_AUTO_PALETTE);
    }

    public void setCardSurface(int surface) {
        prefs.edit().putInt(KEY_CARD_SURFACE, Math.max(0, Math.min(2, surface))).apply();
    }

    public String getCardSurfaceName() {
        switch (getCardSurface()) {
            case SURFACE_FROSTED_GLASS: return "Obsidyen Cam";
            case SURFACE_TRANSPARENT: return "Şeffaf";
            default: return "Stüdyo Renk";
        }
    }

    public int getFavColumns() {
        return prefs.getInt(KEY_FAV_COLUMNS, 6);
    }

    public void setFavColumns(int cols) {
        prefs.edit().putInt(KEY_FAV_COLUMNS, Math.max(4, Math.min(7, cols))).apply();
    }

    public int getDrawerColumns() {
        return prefs.getInt(KEY_DRAWER_COLUMNS, 6);
    }

    public void setDrawerColumns(int cols) {
        prefs.edit().putInt(KEY_DRAWER_COLUMNS, Math.max(4, Math.min(7, cols))).apply();
    }

    public int getLabelMode() {
        return prefs.getInt(KEY_LABEL_MODE, LABEL_ALWAYS);
    }

    public void setLabelMode(int mode) {
        prefs.edit().putInt(KEY_LABEL_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getLabelModeName() {
        switch (getLabelMode()) {
            case LABEL_FOCUS_ONLY: return "Sadece Odakta";
            case LABEL_HIDDEN: return "Gizle";
            default: return "Her Zaman";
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

    public String getAccentName() {
        return ACCENT_NAMES[getAccentIndex() % ACCENT_NAMES.length];
    }

    public float getScrimAlphaMultiplier() {
        switch (getScrimLevel()) {
            case 0: return 0.55f;
            case 2: return 1.32f;
            case 3: return 1.65f;
            default: return 1.0f;
        }
    }

    public int getScrimLevel() {
        return prefs.getInt(KEY_SCRIM_LEVEL, 1);
    }

    public void setScrimLevel(int level) {
        prefs.edit().putInt(KEY_SCRIM_LEVEL, Math.max(0, Math.min(3, level))).apply();
    }

    public String getScrimLabel() {
        switch (getScrimLevel()) {
            case 0: return "%15 (Açık)";
            case 2: return "%55 (Sinematik)";
            case 3: return "%75 (Koyu)";
            default: return "%35 (Dengeli)";
        }
    }

    public int[] getScrimColors() {
        switch (getScrimLevel()) {
            case 0:
                return new int[]{0x26000000, 0x0A000000, 0x55000000};
            case 2:
                return new int[]{0x8C000000, 0x44000000, 0xCC000000};
            case 3:
                return new int[]{0xBF000000, 0x80000000, 0xE6000000};
            case 1:
            default:
                return new int[]{0x59000000, 0x20000000, 0x99000000};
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
        return FONT_NAMES[getFontSizeIndex() % FONT_NAMES.length];
    }

    // Home layout mode
    public int getHomeLayout() {
        return prefs.getInt(KEY_HOME_LAYOUT, HOME_LAYOUT_GLASS_DOCK);
    }

    public void setHomeLayout(int mode) {
        prefs.edit().putInt(KEY_HOME_LAYOUT, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getHomeLayoutName() {
        switch (getHomeLayout()) {
            case HOME_LAYOUT_MINIMAL: return "Minimal Dock";
            case HOME_LAYOUT_DUAL_CARDS: return "Çift Kart";
            default: return "Cam Dock";
        }
    }

    // Dynamic ambient aura & Stage 2 bokeh blur
    public boolean isAmbientAuraEnabled() {
        return prefs.getBoolean(KEY_AMBIENT_AURA, true);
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
        return getClockStyle() == CLOCK_STYLE_EDITORIAL ? "Editoryal Orta" : "Modern İnce";
    }

    public int getClockMode() {
        return prefs.getInt(KEY_CLOCK_MODE, CLOCK_HERO);
    }

    public void setClockMode(int mode) {
        prefs.edit().putInt(KEY_CLOCK_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getClockModeName() {
        switch (getClockMode()) {
            case CLOCK_COMPACT: return "Üst Çubuk";
            case CLOCK_OFF: return "Kapalı";
            default: return "Büyük Hero";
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
                .apply();
    }

    public void setWeatherManualCity(String city, double lat, double lon) {
        prefs.edit()
                .putBoolean(KEY_WEATHER_AUTO, false)
                .putString(KEY_WEATHER_CITY, city)
                .putLong(KEY_WEATHER_LAT, Double.doubleToRawLongBits(lat))
                .putLong(KEY_WEATHER_LON, Double.doubleToRawLongBits(lon))
                .remove(KEY_WEATHER_TS)
                .apply();
    }

    public void cacheWeather(float temp, float min, float max, int code) {
        prefs.edit()
                .putFloat(KEY_WEATHER_TEMP, temp)
                .putFloat(KEY_WEATHER_MIN, min)
                .putFloat(KEY_WEATHER_MAX, max)
                .putInt(KEY_WEATHER_CODE, code)
                .putLong(KEY_WEATHER_TS, System.currentTimeMillis())
                .apply();
    }

    public boolean hasValidWeatherCache() {
        long ts = prefs.getLong(KEY_WEATHER_TS, 0L);
        return ts > 0 && (System.currentTimeMillis() - ts) < 30L * 60L * 1000L;
    }

    public boolean hasAnyWeatherCache() {
        return prefs.getLong(KEY_WEATHER_TS, 0L) > 0L;
    }

    public float getCachedTemp() { return prefs.getFloat(KEY_WEATHER_TEMP, 0f); }
    public float getCachedMin() { return prefs.getFloat(KEY_WEATHER_MIN, 0f); }
    public float getCachedMax() { return prefs.getFloat(KEY_WEATHER_MAX, 0f); }
    public int getCachedWeatherCode() { return prefs.getInt(KEY_WEATHER_CODE, 0); }
}
