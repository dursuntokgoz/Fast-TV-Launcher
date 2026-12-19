package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Live 5-day Weather (Open-Meteo + automatic IP geolocation) and right-aligned
 * borderless floating Clock + Weather + 5-day Forecast widget with rich custom-drawn
 * multi-tone weather icons and dynamic font-size scaling.
 */
public final class WeatherWidgetHelper {

    public interface WeatherCallback {
        void onWeatherUpdated();
    }

    public static final class DayForecast {
        public final String dayShort;
        public final int code;
        public final int maxTemp;
        public final int minTemp;

        public DayForecast(String dayShort, int code, int maxTemp, int minTemp) {
            this.dayShort = dayShort;
            this.code = code;
            this.maxTemp = maxTemp;
            this.minTemp = minTemp;
        }
    }

    private static DecelerateInterpolator focusInterp;

    private static DecelerateInterpolator getFocusInterpolator() {
        if (focusInterp == null) {
            focusInterp = new DecelerateInterpolator(1.6f);
        }
        return focusInterp;
    }

    private static final String[][] PRESET_CITIES = {
            {"İstanbul", "41.0082", "28.9784"},
            {"Ankara", "39.9334", "32.8597"},
            {"İzmir", "38.4237", "27.1428"},
            {"Kırıkkale", "39.8468", "33.5153"},
            {"Antalya", "36.8969", "30.7133"},
            {"Bursa", "40.1885", "29.0610"},
            {"Adana", "37.0000", "35.3213"},
            {"Konya", "37.8746", "32.4932"},
            {"Gaziantep", "37.0662", "37.3833"},
            {"Kayseri", "38.7312", "35.4787"},
            {"Eskişehir", "39.7767", "30.5206"},
            {"Trabzon", "41.0027", "39.7168"},
            {"Samsun", "41.2867", "36.3300"},
            {"Mersin", "36.8121", "34.6415"}
    };

    private static volatile boolean fetchInFlight = false;

    private WeatherWidgetHelper() {}

    public static String formatLocalizedDate(UiPreferences uiPrefs, boolean shortForm) {
        Locale loc = L10n.getEffectiveLocale(uiPrefs);
        SimpleDateFormat sdf = new SimpleDateFormat(
                shortForm ? "d MMM EEE" : "EEEE, d MMMM", loc);
        return capitalizeFirst(sdf.format(new Date()), loc);
    }

    public static String formatTopBarWeekday() {
        return formatTopBarWeekday(null);
    }

    public static String formatTopBarWeekday(UiPreferences uiPrefs) {
        Locale loc = L10n.getEffectiveLocale(uiPrefs);
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE", loc);
        return sdf.format(new Date()).toUpperCase(loc);
    }

    public static String formatTopBarDateLine() {
        return formatTopBarDateLine(null);
    }

    public static String formatTopBarDateLine(UiPreferences uiPrefs) {
        Locale loc = L10n.getEffectiveLocale(uiPrefs);
        SimpleDateFormat sdf = new SimpleDateFormat("d MMMM yyyy", loc);
        return sdf.format(new Date()).toUpperCase(loc);
    }

    private static String capitalizeFirst(String s, Locale loc) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(loc) + s.substring(1);
    }

    private static String cleanShortDay(String raw, Locale loc) {
        if (raw == null) return "";
        String trimmed = raw.trim().replace(".", "");
        if (trimmed.length() > 3) {
            trimmed = trimmed.substring(0, 3);
        }
        return capitalizeFirst(trimmed, loc);
    }

    public static void ensureWeatherFresh(
            final Context ctx,
            final UiPreferences uiPrefs,
            final boolean force,
            final WeatherCallback callback) {

        if (!uiPrefs.isWeatherEnabled()) return;
        if (!force && uiPrefs.hasValidWeatherCache() && uiPrefs.hasResolvedCoordinates()) {
            return;
        }
        if (fetchInFlight) return;
        fetchInFlight = true;

        final Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (uiPrefs.isWeatherAutoLocation() && (force || !uiPrefs.hasResolvedCoordinates())) {
                        resolveLocationByIp(uiPrefs);
                    }
                    boolean hasResolved = uiPrefs.hasResolvedCoordinates();
                    double lat = hasResolved ? uiPrefs.getWeatherLat() : 39.9334;
                    double lon = hasResolved ? uiPrefs.getWeatherLon() : 32.8597;

                    String url = String.format(
                            Locale.US,
                            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                                    + "&current=temperature_2m,relative_humidity_2m,weather_code"
                                    + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                                    + "&timezone=auto&forecast_days=5",
                            lat, lon);
                    String body = httpGet(url, 4500);
                    if (body != null) {
                        JSONObject root = new JSONObject(body);
                        JSONObject current = root.getJSONObject("current");
                        float temp = (float) current.getDouble("temperature_2m");
                        int code = current.getInt("weather_code");
                        int humidity = current.optInt("relative_humidity_2m", -1);

                        float min = temp;
                        float max = temp;
                        StringBuilder forecastCsv = new StringBuilder();
                        if (root.has("daily")) {
                            JSONObject daily = root.getJSONObject("daily");
                            JSONArray timeArr = daily.optJSONArray("time");
                            JSONArray codeArr = daily.optJSONArray("weather_code");
                            JSONArray maxArr = daily.optJSONArray("temperature_2m_max");
                            JSONArray minArr = daily.optJSONArray("temperature_2m_min");
                            if (maxArr != null && maxArr.length() > 0) {
                                max = (float) maxArr.getDouble(0);
                            }
                            if (minArr != null && minArr.length() > 0) {
                                min = (float) minArr.getDouble(0);
                            }
                            int days = Math.min(5, timeArr != null ? timeArr.length() : 0);
                            Locale activeLocale = L10n.getEffectiveLocale(uiPrefs);
                            SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                            SimpleDateFormat dayFmt = new SimpleDateFormat("EEE", activeLocale);
                            for (int i = 0; i < days; i++) {
                                String dStr = timeArr.optString(i, "");
                                String shortDay = "";
                                try {
                                    Date parsed = isoFmt.parse(dStr);
                                    if (parsed != null) {
                                        shortDay = cleanShortDay(dayFmt.format(parsed), activeLocale);
                                    }
                                } catch (Exception ignored) {}
                                if (shortDay.isEmpty()) {
                                    Calendar cal = Calendar.getInstance();
                                    cal.add(Calendar.DAY_OF_YEAR, i);
                                    shortDay = cleanShortDay(dayFmt.format(cal.getTime()), activeLocale);
                                }
                                int dCode = (codeArr != null && i < codeArr.length()) ? codeArr.optInt(i, code) : code;
                                int dMax = (maxArr != null && i < maxArr.length()) ? (int) Math.round(maxArr.optDouble(i, max)) : Math.round(max);
                                int dMin = (minArr != null && i < minArr.length()) ? (int) Math.round(minArr.optDouble(i, min)) : Math.round(min);
                                if (i > 0) forecastCsv.append(";");
                                forecastCsv.append(shortDay).append("|").append(dCode)
                                        .append("|").append(dMax).append("|").append(dMin);
                            }
                        }

                        uiPrefs.cacheWeatherFull(temp, min, max, code, humidity, forecastCsv.toString());
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (callback != null) callback.onWeatherUpdated();
                            }
                        });
                    }
                } catch (Exception ignored) {
                } finally {
                    fetchInFlight = false;
                }
            }
        }).start();
    }

    private static List<DayForecast> parseCachedForecast(UiPreferences uiPrefs) {
        List<DayForecast> list = new ArrayList<>();
        Locale loc = L10n.getEffectiveLocale(uiPrefs);
        SimpleDateFormat locDayFmt = new SimpleDateFormat("EEE", loc);
        String csv = uiPrefs.getCachedForecastCsv();
        if (csv != null && !csv.isEmpty()) {
            String[] entries = csv.split(";");
            for (int idx = 0; idx < entries.length; idx++) {
                String e = entries[idx];
                String[] parts = e.split("\\|");
                if (parts.length == 4) {
                    try {
                        Calendar cal = Calendar.getInstance();
                        cal.add(Calendar.DAY_OF_YEAR, idx);
                        String dayLabel = (L10n.resolveEffectiveLang(uiPrefs) == L10n.LANG_TR)
                                ? parts[0]
                                : cleanShortDay(locDayFmt.format(cal.getTime()), loc);
                        list.add(new DayForecast(
                                dayLabel,
                                Integer.parseInt(parts[1]),
                                Integer.parseInt(parts[2]),
                                Integer.parseInt(parts[3])));
                    } catch (Exception ignored) {}
                }
            }
        }
        // Fallback 5-day placeholders if network hasn't responded yet
        if (list.size() < 5) {
            list.clear();
            int baseCode = uiPrefs.hasAnyWeatherCache() ? uiPrefs.getCachedWeatherCode() : 2;
            int baseMax = uiPrefs.hasAnyWeatherCache() ? Math.round(uiPrefs.getCachedMax()) : -999;
            int baseMin = uiPrefs.hasAnyWeatherCache() ? Math.round(uiPrefs.getCachedMin()) : -999;
            for (int i = 0; i < 5; i++) {
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DAY_OF_YEAR, i);
                list.add(new DayForecast(
                        cleanShortDay(locDayFmt.format(cal.getTime()), loc),
                        baseCode,
                        baseMax,
                        baseMin));
            }
        }
        return list;
    }

    private static void resolveLocationByIp(UiPreferences uiPrefs) {
        try {
            String resp = httpGet("https://ipwho.is/", 3000);
            if (resp != null) {
                JSONObject obj = new JSONObject(resp);
                if (obj.optBoolean("success", false)) {
                    String city = obj.optString("city", "");
                    double lat = obj.optDouble("latitude", Double.NaN);
                    double lon = obj.optDouble("longitude", Double.NaN);
                    if (!city.isEmpty() && !Double.isNaN(lat) && !Double.isNaN(lon)) {
                        uiPrefs.setWeatherAutoDetected(city, lat, lon);
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}

        try {
            String resp = httpGet("https://get.geojs.io/v1/ip/geo.json", 3000);
            if (resp != null) {
                JSONObject obj = new JSONObject(resp);
                String city = obj.optString("city", "");
                double lat = Double.parseDouble(obj.optString("latitude", "NaN"));
                double lon = Double.parseDouble(obj.optString("longitude", "NaN"));
                if (!city.isEmpty() && !Double.isNaN(lat) && !Double.isNaN(lon)) {
                    uiPrefs.setWeatherAutoDetected(city, lat, lon);
                }
            }
        } catch (Exception ignored) {}
    }

    public static void showLocationPicker(
            final Context ctx,
            final UiPreferences uiPrefs,
            final WeatherCallback callback) {

        List<String> items = new ArrayList<>();
        items.add((uiPrefs.isWeatherAutoLocation() ? "✓  " : "") + L10n.t(uiPrefs, "weather_auto_ip"));
        items.add(L10n.t(uiPrefs, "weather_search_city_opt"));
        String currentCity = uiPrefs.getWeatherCity();
        for (String[] c : PRESET_CITIES) {
            boolean active = !uiPrefs.isWeatherAutoLocation() && c[0].equalsIgnoreCase(currentCity);
            items.add((active ? "✓  " : "") + c[0]);
        }

        TvDialogHelper.showListDialog(
                ctx,
                L10n.t(uiPrefs, "weather_location"),
                currentCity.isEmpty()
                        ? L10n.t(uiPrefs, "weather_select_loc")
                        : L10n.t(uiPrefs, "weather_current_prefix") + currentCity,
                items,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            uiPrefs.enableAutoLocationResetCache();
                            Toast.makeText(ctx, L10n.t(uiPrefs, "weather_auto_detecting_toast"), Toast.LENGTH_SHORT).show();
                            ensureWeatherFresh(ctx, uiPrefs, true, callback);
                        } else if (which == 1) {
                            TvDialogHelper.showInputDialog(
                                    ctx,
                                    L10n.t(uiPrefs, "weather_search_city"),
                                    L10n.t(uiPrefs, "weather_search_hint"),
                                    new TvDialogHelper.OnTextSubmitted() {
                                        @Override
                                        public void onSubmit(String query) {
                                            searchCityAsync(ctx, query, uiPrefs, callback);
                                        }
                                    });
                        } else {
                            String[] c = PRESET_CITIES[which - 2];
                            uiPrefs.setWeatherManualCity(c[0], Double.parseDouble(c[1]), Double.parseDouble(c[2]));
                            if (callback != null) callback.onWeatherUpdated();
                            ensureWeatherFresh(ctx, uiPrefs, true, callback);
                        }
                    }
                });
    }

    private static void searchCityAsync(
            final Context ctx,
            final String query,
            final UiPreferences uiPrefs,
            final WeatherCallback callback) {

        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String langCode = L10n.getEffectiveLocale(uiPrefs).getLanguage();
                    String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                            + URLEncoder.encode(query, "UTF-8")
                            + "&count=1&language=" + langCode + "&format=json";
                    String body = httpGet(url, 4000);
                    if (body != null) {
                        JSONObject root = new JSONObject(body);
                        JSONArray results = root.optJSONArray("results");
                        if (results != null && results.length() > 0) {
                            JSONObject r = results.getJSONObject(0);
                            final String name = r.getString("name");
                            double lat = r.getDouble("latitude");
                            double lon = r.getDouble("longitude");
                            uiPrefs.setWeatherManualCity(name, lat, lon);
                            h.post(new Runnable() {
                                @Override
                                public void run() {
                                    Toast.makeText(ctx,
                                            L10n.t(uiPrefs, "weather_location_set") + name,
                                            Toast.LENGTH_SHORT).show();
                                    ensureWeatherFresh(ctx, uiPrefs, true, callback);
                                }
                            });
                            return;
                        }
                    }
                } catch (Exception ignored) {}
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ctx,
                                L10n.t(uiPrefs, "weather_city_not_found") + query,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    /**
     * Right-aligned borderless floating Hero Clock + Live Weather + 5-Day Forecast widget
     * matching the clean spacious layout of the reference design.
     */
    public static View buildHeroWidget(
            final Context ctx,
            final UiPreferences uiPrefs,
            final float density,
            final WeatherCallback callback) {
        return buildHeroWidget(ctx, uiPrefs, density, false, callback);
    }

    public static View buildHeroWidget(
            final Context ctx,
            final UiPreferences uiPrefs,
            final float density,
            final boolean compact,
            final WeatherCallback callback) {

        int clockMode = uiPrefs.getClockMode();
        boolean showHeroClock = (clockMode == UiPreferences.CLOCK_HERO);
        boolean showWeather = uiPrefs.isWeatherEnabled();
        if (!showHeroClock && !showWeather) {
            return null;
        }

        float fontScale = uiPrefs.getFontScale();
        boolean editorialClock = (uiPrefs.getClockStyle() == UiPreferences.CLOCK_STYLE_EDITORIAL);

        LinearLayout outerRow = new LinearLayout(ctx);
        outerRow.setOrientation(LinearLayout.HORIZONTAL);
        outerRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        outerRow.setClipChildren(false);
        outerRow.setClipToPadding(false);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.topMargin = Math.round((compact ? 2 : 6) * density);
        op.bottomMargin = Math.round((compact ? 2 : 6) * density);
        outerRow.setLayoutParams(op);

        // Open left spacer keeps the luminous bokeh wallpaper spacious and clear
        View openCanvasSpacer = new View(ctx);
        openCanvasSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        outerRow.addView(openCanvasSpacer);

        // Borderless right-aligned floating widget block
        int blockWidth = Math.round(334 * density * Math.min(1.18f, Math.max(0.95f, fontScale)));
        final LinearLayout widgetBlock = new LinearLayout(ctx);
        widgetBlock.setOrientation(LinearLayout.VERTICAL);
        widgetBlock.setClipChildren(false);
        widgetBlock.setClipToPadding(false);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                blockWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.rightMargin = Math.round(6 * density);
        widgetBlock.setLayoutParams(bp);
        widgetBlock.setPadding(
                Math.round(14 * density), Math.round((compact ? 5 : 10) * density),
                Math.round(14 * density), Math.round((compact ? 5 : 10) * density));
        widgetBlock.setBackgroundColor(Color.TRANSPARENT);

        if (showWeather) {
            widgetBlock.setFocusable(true);
            widgetBlock.setFocusableInTouchMode(false);
            widgetBlock.setClickable(true);
            widgetBlock.setDefaultFocusHighlightEnabled(false);

            final GradientDrawable focusBg = new GradientDrawable();
            focusBg.setColor(0x360C1622);
            focusBg.setCornerRadius(Math.round(10 * density));
            focusBg.setStroke(Math.round(1.8f * density), uiPrefs.getAccentColor());

            widgetBlock.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        widgetBlock.setBackground(focusBg);
                    } else {
                        widgetBlock.setBackgroundColor(Color.TRANSPARENT);
                    }
                    v.animate()
                            .scaleX(hasFocus ? 1.03f : 1f)
                            .scaleY(hasFocus ? 1.03f : 1f)
                            .setDuration(140)
                            .setInterpolator(getFocusInterpolator())
                            .start();
                }
            });
            widgetBlock.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showLocationPicker(ctx, uiPrefs, callback);
                }
            });
        }

        int code = uiPrefs.hasAnyWeatherCache() ? uiPrefs.getCachedWeatherCode() : 2;

        // Row 1: Subtle status bar above clock (location pin + city on left, humidity/status on right)
        if (showWeather) {
            LinearLayout metaTop = new LinearLayout(ctx);
            metaTop.setOrientation(LinearLayout.HORIZONTAL);
            metaTop.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams mtp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mtp.bottomMargin = Math.round((compact ? 3 : 6) * density);
            metaTop.setLayoutParams(mtp);

            ImageView pinIv = new ImageView(ctx);
            int pinSz = Math.round(12 * density);
            LinearLayout.LayoutParams pip = new LinearLayout.LayoutParams(pinSz, pinSz);
            pip.rightMargin = Math.round(5 * density);
            pinIv.setLayoutParams(pip);
            pinIv.setImageResource(R.drawable.ic_location);
            pinIv.setColorFilter(0xE0FFFFFF);
            metaTop.addView(pinIv);

            String city = uiPrefs.getWeatherCity();
            if (city.isEmpty()) {
                city = uiPrefs.hasAnyWeatherCache() ? "Ankara" : L10n.t(uiPrefs, "loc_detecting");
            }
            TextView cityTv = new TextView(ctx);
            cityTv.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            cityTv.setText(city);
            cityTv.setTextColor(0xE8FFFFFF);
            cityTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11f, 1.14f));
            cityTv.setTypeface(UiFonts.MEDIUM);
            cityTv.setMaxLines(1);
            cityTv.setEllipsize(TextUtils.TruncateAt.END);
            cityTv.setShadowLayer(5f, 0f, 1.2f, 0x7A000000);
            metaTop.addView(cityTv);

            int humidity = uiPrefs.getCachedHumidity();
            TextView rightMetaTv = new TextView(ctx);
            String humStr = (humidity >= 0)
                    ? (L10n.resolveEffectiveLang(uiPrefs) == L10n.LANG_TR
                            ? (L10n.t(uiPrefs, "humidity") + humidity)
                            : (L10n.t(uiPrefs, "humidity") + humidity + "%"))
                    : L10n.t(uiPrefs, "live");
            rightMetaTv.setText(humStr);
            rightMetaTv.setTextColor(0xD8FFFFFF);
            rightMetaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(10.5f, 1.14f));
            rightMetaTv.setShadowLayer(5f, 0f, 1.2f, 0x7A000000);
            metaTop.addView(rightMetaTv);

            widgetBlock.addView(metaTop);
        }

        // Row 2: Main Hero Clock + Current Temp + Hi/Lo + Dimensional Multi-Tone Weather Icon
        LinearLayout mainRow = new LinearLayout(ctx);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);
        mainRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (showHeroClock) {
            TextClock timeClock = new TextClock(ctx);
            timeClock.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            timeClock.setSingleLine(true);
            String clockFmt = uiPrefs.getClockFormatPattern();
            timeClock.setFormat12Hour(clockFmt);
            timeClock.setFormat24Hour(clockFmt);
            timeClock.setTextColor(0xFFFFFFFF);
            timeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                    uiPrefs.spClamped(compact ? (uiPrefs.isClock12Hour() ? 30f : 36f)
                            : (uiPrefs.isClock12Hour() ? 36f : 44f), 1.15f));
            timeClock.setTypeface(editorialClock ? UiFonts.MEDIUM : UiFonts.LIGHT);
            timeClock.setIncludeFontPadding(false);
            timeClock.setMinWidth(Math.round((compact ? 94 : 114) * density * Math.min(1.16f, fontScale)));
            timeClock.setShadowLayer(10f, 0f, 2f, 0x6E000000);
            mainRow.addView(timeClock);
        }

        if (showWeather) {
            View midGap = new View(ctx);
            LinearLayout.LayoutParams mgp = new LinearLayout.LayoutParams(0, 1, 1f);
            midGap.setLayoutParams(mgp);
            mainRow.addView(midGap);

            String unitSuffix = uiPrefs.isFahrenheit() ? "°F" : "°";
            TextView tempTv = new TextView(ctx);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.leftMargin = Math.round(10 * density);
            tempTv.setLayoutParams(tp);
            tempTv.setSingleLine(true);
            tempTv.setText(uiPrefs.hasAnyWeatherCache()
                    ? (uiPrefs.formatTempValue(uiPrefs.getCachedTemp()) + unitSuffix)
                    : ("--" + unitSuffix));
            tempTv.setTextColor(0xFFFFFFFF);
            tempTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(compact ? 24f : 28f, 1.14f));
            tempTv.setTypeface(editorialClock ? UiFonts.MEDIUM : UiFonts.LIGHT);
            tempTv.setIncludeFontPadding(false);
            tempTv.setShadowLayer(8f, 0f, 2f, 0x6E000000);
            mainRow.addView(tempTv);

            LinearLayout hiLoCol = new LinearLayout(ctx);
            hiLoCol.setOrientation(LinearLayout.VERTICAL);
            hiLoCol.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.leftMargin = Math.round(6 * density);
            hiLoCol.setLayoutParams(hlp);

            TextView hiTv = new TextView(ctx);
            hiTv.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            hiTv.setSingleLine(true);
            hiTv.setText(uiPrefs.hasAnyWeatherCache() ? uiPrefs.formatTempValue(uiPrefs.getCachedMax()) + "°" : "--°");
            hiTv.setTextColor(0xF0FFFFFF);
            hiTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(10.5f, 1.12f));
            hiTv.setIncludeFontPadding(false);
            hiTv.setShadowLayer(4f, 0f, 1f, 0x7A000000);
            hiLoCol.addView(hiTv);

            TextView loTv = new TextView(ctx);
            loTv.setSingleLine(true);
            loTv.setText(uiPrefs.hasAnyWeatherCache() ? uiPrefs.formatTempValue(uiPrefs.getCachedMin()) + "°" : "--°");
            loTv.setTextColor(0xB8FFFFFF);
            loTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(10.5f, 1.12f));
            loTv.setIncludeFontPadding(false);
            loTv.setShadowLayer(4f, 0f, 1f, 0x7A000000);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp2.topMargin = Math.round(2 * density);
            loTv.setLayoutParams(lp2);
            hiLoCol.addView(loTv);

            mainRow.addView(hiLoCol);

            int iconSz = Math.round((compact ? 34 : 40) * density);
            WeatherIconView mainIcon = new WeatherIconView(ctx, code);
            LinearLayout.LayoutParams icp = new LinearLayout.LayoutParams(iconSz, iconSz);
            icp.leftMargin = Math.round(10 * density);
            mainIcon.setLayoutParams(icp);
            mainRow.addView(mainIcon);
        }

        widgetBlock.addView(mainRow);

        // Row 3: Date on left, Weather condition on right
        LinearLayout infoRow = new LinearLayout(ctx);
        infoRow.setOrientation(LinearLayout.HORIZONTAL);
        infoRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irp.topMargin = Math.round((compact ? 4 : 8) * density);
        infoRow.setLayoutParams(irp);

        TextView dateTv = new TextView(ctx);
        LinearLayout.LayoutParams dtvP = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dtvP.rightMargin = Math.round(8 * density);
        dateTv.setLayoutParams(dtvP);
        dateTv.setText(formatLocalizedDate(uiPrefs, false));
        dateTv.setTextColor(0xF0FFFFFF);
        dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        dateTv.setTypeface(UiFonts.MEDIUM);
        dateTv.setMaxLines(1);
        dateTv.setEllipsize(TextUtils.TruncateAt.END);
        dateTv.setShadowLayer(5f, 0f, 1.2f, 0x80000000);
        infoRow.addView(dateTv);

        if (showWeather) {
            TextView condTv = new TextView(ctx);
            condTv.setSingleLine(true);
            condTv.setText(uiPrefs.hasAnyWeatherCache()
                    ? resolveWeatherLabel(uiPrefs, code)
                    : L10n.t(uiPrefs, "updating"));
            condTv.setTextColor(0xF0FFFFFF);
            condTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
            condTv.setTypeface(UiFonts.MEDIUM);
            condTv.setShadowLayer(5f, 0f, 1.2f, 0x80000000);
            infoRow.addView(condTv);
        }
        widgetBlock.addView(infoRow);

        // Row 4: 5-Day Forecast Strip (matching Thu / Fri / Sat / Sun / Mon reference design!)
        if (showWeather) {
            List<DayForecast> forecast = parseCachedForecast(uiPrefs);
            LinearLayout strip = new LinearLayout(ctx);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            strip.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = Math.round((compact ? 4 : 8) * density);
            strip.setLayoutParams(sp);

            int smallIconSz = Math.round((compact ? 20 : 24) * density);
            for (int i = 0; i < Math.min(5, forecast.size()); i++) {
                DayForecast df = forecast.get(i);
                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView dayTv = new TextView(ctx);
                dayTv.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                dayTv.setGravity(Gravity.CENTER);
                dayTv.setText(df.dayShort);
                dayTv.setTextColor(0xF2FFFFFF);
                dayTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11f, 1.12f));
                dayTv.setTypeface(UiFonts.MEDIUM);
                dayTv.setShadowLayer(4f, 0f, 1f, 0x80000000);
                col.addView(dayTv);

                WeatherIconView dayIcon = new WeatherIconView(ctx, df.code);
                LinearLayout.LayoutParams dip = new LinearLayout.LayoutParams(smallIconSz, smallIconSz);
                dip.topMargin = Math.round(3 * density);
                dip.bottomMargin = Math.round(3 * density);
                dayIcon.setLayoutParams(dip);
                col.addView(dayIcon);

                TextView rangeTv = new TextView(ctx);
                rangeTv.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                rangeTv.setGravity(Gravity.CENTER);
                String rangeStr = (df.maxTemp > -200 && df.minTemp > -200)
                        ? (uiPrefs.formatTempValue(df.maxTemp) + "°/" + uiPrefs.formatTempValue(df.minTemp) + "°")
                        : "--°/--°";
                rangeTv.setText(rangeStr);
                rangeTv.setTextColor(0xE0FFFFFF);
                rangeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(10f, 1.12f));
                rangeTv.setSingleLine(true);
                rangeTv.setShadowLayer(4f, 0f, 1f, 0x80000000);
                col.addView(rangeTv);

                strip.addView(col);
            }
            widgetBlock.addView(strip);
        }

        outerRow.addView(widgetBlock);
        return outerRow;
    }

    public static String resolveWeatherLabel(UiPreferences uiPrefs, int wmo) {
        if (wmo == 0) return L10n.t(uiPrefs, "w_clear");
        if (wmo == 1) return L10n.t(uiPrefs, "w_mostly_clear");
        if (wmo == 2) return L10n.t(uiPrefs, "w_partly_cloudy");
        if (wmo == 3) return L10n.t(uiPrefs, "w_overcast");
        if (wmo == 45 || wmo == 48) return L10n.t(uiPrefs, "w_fog");
        if (wmo >= 51 && wmo <= 57) return L10n.t(uiPrefs, "w_drizzle");
        if (wmo >= 61 && wmo <= 67) return L10n.t(uiPrefs, "w_rain");
        if ((wmo >= 71 && wmo <= 77) || wmo == 85 || wmo == 86) return L10n.t(uiPrefs, "w_snow");
        if (wmo >= 80 && wmo <= 82) return L10n.t(uiPrefs, "w_showers");
        if (wmo >= 95) return L10n.t(uiPrefs, "w_storm");
        return L10n.t(uiPrefs, "w_cloudy");
    }

    private static final int MAX_HTTP_RESPONSE_BYTES = 256 * 1024;

    static boolean isAllowedWeatherUrl(String urlStr) {
        if (urlStr == null || urlStr.trim().isEmpty()) return false;
        try {
            URI uri = URI.create(urlStr.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            if (uri.getRawUserInfo() != null) return false;
            int port = uri.getPort();
            if (port != -1 && port != 443) return false;
            String host = uri.getHost();
            if (host == null) return false;
            String h = host.toLowerCase(Locale.US);
            return "api.open-meteo.com".equals(h)
                    || "geocoding-api.open-meteo.com".equals(h)
                    || "ipwho.is".equals(h)
                    || "get.geojs.io".equals(h);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String httpGet(String urlStr, int timeoutMs) throws Exception {
        if (!isAllowedWeatherUrl(urlStr)) return null;
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            URL u = new URL(urlStr);
            conn = (HttpURLConnection) u.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", "FastTVLauncher/12.3");
            if (conn.getResponseCode() != 200) return null;
            in = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > MAX_HTTP_RESPONSE_BYTES) {
                    return null;
                }
                baos.write(buf, 0, n);
            }
            return new String(baos.toByteArray(), "UTF-8");
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
            if (conn != null) conn.disconnect();
        }
    }

    /**
     * Custom anti-aliased multi-tone dimensional weather icon rendered on Canvas
     * (golden glowing sun, layered soft white/silver shaded clouds, sky-blue rain, snow, storm).
     */
    private static final class WeatherIconView extends View {
        private final int wmo;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();
        private final Path boltPath = new Path();

        // Cached shaders allocated only in onSizeChanged (zero-allocation onDraw)
        private Shader sunHaloShader;
        private Shader sunDiskShader;
        private Shader mainCloudShader;
        private Shader backCloudShader;
        private float cachedS = 0f;
        private float cachedOx = 0f;
        private float cachedOy = 0f;

        WeatherIconView(Context ctx, int wmo) {
            super(ctx);
            this.wmo = wmo;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            rebuildShaders(w, h);
        }

        private void rebuildShaders(int w, int h) {
            if (w <= 0 || h <= 0) {
                cachedS = 0f;
                return;
            }
            float s = Math.min(w, h);
            float ox = (w - s) * 0.5f;
            float oy = (h - s) * 0.5f;
            cachedS = s;
            cachedOx = ox;
            cachedOy = oy;

            boolean isClear = (wmo == 0);
            boolean isPartly = (wmo == 1 || wmo == 2);
            boolean isStorm = (wmo >= 95);

            if (isClear || isPartly) {
                float cx = isClear ? (ox + s * 0.50f) : (ox + s * 0.36f);
                float cy = isClear ? (oy + s * 0.50f) : (oy + s * 0.38f);
                float r = isClear ? (s * 0.27f) : (s * 0.22f);
                sunHaloShader = new RadialGradient(
                        cx, cy, Math.max(1f, r * 1.85f),
                        new int[]{0x99FDE047, 0x3CF59E0B, 0x00F59E0B},
                        new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP);
                sunDiskShader = new LinearGradient(
                        cx - r, cy - r, cx + r, cy + r,
                        0xFFFFEE77, 0xFFF59E0B, Shader.TileMode.CLAMP);
            } else {
                sunHaloShader = null;
                sunDiskShader = null;
            }

            if (isPartly) {
                float cx = ox + s * 0.54f;
                float cy = oy + s * 0.62f;
                float halfW = s * 0.42f;
                mainCloudShader = new LinearGradient(
                        cx, cy - halfW * 0.68f, cx, cy + halfW * 0.36f,
                        0xFFFFFFFF, 0xFFD0DCEB, Shader.TileMode.CLAMP);
                backCloudShader = null;
            } else if (!isClear) {
                float bcx = ox + s * 0.38f;
                float bcy = oy + s * 0.44f;
                float bHalfW = s * 0.30f;
                backCloudShader = new LinearGradient(
                        bcx, bcy - bHalfW * 0.68f, bcx, bcy + bHalfW * 0.36f,
                        0xFFDCE4EE, 0xFF94A3B8, Shader.TileMode.CLAMP);

                float mcx = ox + s * 0.53f;
                float mcy = oy + s * 0.54f;
                float mHalfW = s * 0.42f;
                int cTop = isStorm ? 0xFFDCE4EE : 0xFFFFFFFF;
                int cBot = isStorm ? 0xFF94A3B8 : 0xFFD0DCEB;
                mainCloudShader = new LinearGradient(
                        mcx, mcy - mHalfW * 0.68f, mcx, mcy + mHalfW * 0.36f,
                        cTop, cBot, Shader.TileMode.CLAMP);
            } else {
                mainCloudShader = null;
                backCloudShader = null;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (cachedS <= 0f) {
                rebuildShaders(getWidth(), getHeight());
                if (cachedS <= 0f) return;
            }
            float s = cachedS;
            float ox = cachedOx;
            float oy = cachedOy;

            boolean isClear = (wmo == 0);
            boolean isPartly = (wmo == 1 || wmo == 2);
            boolean isSnow = ((wmo >= 71 && wmo <= 77) || wmo == 85 || wmo == 86);
            boolean isStorm = (wmo >= 95);
            boolean isRain = ((wmo >= 51 && wmo <= 67) || (wmo >= 80 && wmo <= 82));

            if (isClear) {
                drawSun(canvas, ox + s * 0.50f, oy + s * 0.50f, s * 0.27f, true);
                return;
            }

            if (isPartly) {
                drawSun(canvas, ox + s * 0.36f, oy + s * 0.38f, s * 0.22f, false);
                drawCloud(canvas, ox + s * 0.54f, oy + s * 0.62f, s * 0.42f, mainCloudShader);
                return;
            }

            drawCloud(canvas, ox + s * 0.38f, oy + s * 0.44f, s * 0.30f, backCloudShader);
            drawCloud(canvas, ox + s * 0.53f, oy + s * 0.54f, s * 0.42f, mainCloudShader);

            if (isRain) {
                strokePaint.setColor(0xFF7DD3FC);
                strokePaint.setStrokeWidth(Math.max(1.6f, s * 0.065f));
                float y1 = oy + s * 0.76f;
                float y2 = oy + s * 0.90f;
                canvas.drawLine(ox + s * 0.35f, y1, ox + s * 0.30f, y2, strokePaint);
                canvas.drawLine(ox + s * 0.52f, y1, ox + s * 0.47f, y2, strokePaint);
                canvas.drawLine(ox + s * 0.69f, y1, ox + s * 0.64f, y2, strokePaint);
            } else if (isSnow) {
                paint.setShader(null);
                paint.setColor(0xFFF1F5F9);
                float r = Math.max(1.5f, s * 0.055f);
                canvas.drawCircle(ox + s * 0.34f, oy + s * 0.82f, r, paint);
                canvas.drawCircle(ox + s * 0.52f, oy + s * 0.86f, r, paint);
                canvas.drawCircle(ox + s * 0.70f, oy + s * 0.82f, r, paint);
            } else if (isStorm) {
                paint.setShader(null);
                paint.setColor(0xFFFACC15);
                boltPath.reset();
                boltPath.moveTo(ox + s * 0.54f, oy + s * 0.66f);
                boltPath.lineTo(ox + s * 0.42f, oy + s * 0.82f);
                boltPath.lineTo(ox + s * 0.52f, oy + s * 0.82f);
                boltPath.lineTo(ox + s * 0.46f, oy + s * 0.95f);
                boltPath.lineTo(ox + s * 0.63f, oy + s * 0.77f);
                boltPath.lineTo(ox + s * 0.53f, oy + s * 0.77f);
                boltPath.close();
                canvas.drawPath(boltPath, paint);
            }
        }

        private void drawSun(Canvas canvas, float cx, float cy, float r, boolean drawRays) {
            paint.setAlpha(255);
            paint.setShader(sunHaloShader);
            canvas.drawCircle(cx, cy, r * 1.85f, paint);

            if (drawRays) {
                strokePaint.setColor(0xDCFDE047);
                strokePaint.setStrokeWidth(Math.max(1.5f, r * 0.22f));
                for (int i = 0; i < 8; i++) {
                    double ang = i * Math.PI / 4.0;
                    float cos = (float) Math.cos(ang);
                    float sin = (float) Math.sin(ang);
                    canvas.drawLine(cx + cos * r * 1.25f, cy + sin * r * 1.25f,
                            cx + cos * r * 1.62f, cy + sin * r * 1.62f, strokePaint);
                }
            }

            paint.setAlpha(255);
            paint.setShader(sunDiskShader);
            canvas.drawCircle(cx, cy, r, paint);
        }

        private void drawCloud(Canvas canvas, float cx, float cy, float halfW, Shader cloudShader) {
            float bot = cy + halfW * 0.36f;

            paint.setShader(null);
            paint.setColor(0x36000000);
            oval.set(cx - halfW * 0.90f, bot - halfW * 0.10f, cx + halfW * 0.90f, bot + halfW * 0.20f);
            canvas.drawOval(oval, paint);

            paint.setAlpha(255);
            paint.setShader(cloudShader);
            oval.set(cx - halfW, cy - halfW * 0.16f, cx + halfW, bot);
            canvas.drawRoundRect(oval, halfW * 0.28f, halfW * 0.28f, paint);
            canvas.drawCircle(cx - halfW * 0.18f, cy - halfW * 0.22f, halfW * 0.48f, paint);
            canvas.drawCircle(cx + halfW * 0.36f, cy - halfW * 0.04f, halfW * 0.38f, paint);
            canvas.drawCircle(cx - halfW * 0.56f, cy + halfW * 0.04f, halfW * 0.32f, paint);
        }
    }
}
