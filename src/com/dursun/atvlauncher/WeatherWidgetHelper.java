package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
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

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Live Weather (Open-Meteo + automatic IP geolocation) and editorial floating Hero Clock
 * with dynamic font-size scaling and clock style presets.
 */
public final class WeatherWidgetHelper {

    public interface WeatherCallback {
        void onWeatherUpdated();
    }

    private static final DecelerateInterpolator FOCUS_INTERP = new DecelerateInterpolator(1.6f);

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

    public static String formatTurkishDate(boolean shortForm) {
        Locale tr = new Locale("tr", "TR");
        SimpleDateFormat sdf = new SimpleDateFormat(
                shortForm ? "d MMM EEE" : "d MMMM EEEE", tr);
        return sdf.format(new Date());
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
                    double lat = uiPrefs.getWeatherLat();
                    double lon = uiPrefs.getWeatherLon();
                    if (uiPrefs.getWeatherCity().isEmpty()) {
                        uiPrefs.setWeatherAutoDetected("Ankara", 39.9334, 32.8597);
                        lat = 39.9334;
                        lon = 32.8597;
                    }

                    String url = String.format(
                            Locale.US,
                            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                                    + "&current=temperature_2m,weather_code"
                                    + "&daily=temperature_2m_max,temperature_2m_min"
                                    + "&timezone=auto&forecast_days=1",
                            lat, lon);
                    String body = httpGet(url, 4000);
                    if (body != null) {
                        JSONObject root = new JSONObject(body);
                        JSONObject current = root.getJSONObject("current");
                        float temp = (float) current.getDouble("temperature_2m");
                        int code = current.getInt("weather_code");

                        float min = temp;
                        float max = temp;
                        if (root.has("daily")) {
                            JSONObject daily = root.getJSONObject("daily");
                            JSONArray maxArr = daily.optJSONArray("temperature_2m_max");
                            JSONArray minArr = daily.optJSONArray("temperature_2m_min");
                            if (maxArr != null && maxArr.length() > 0) {
                                max = (float) maxArr.getDouble(0);
                            }
                            if (minArr != null && minArr.length() > 0) {
                                min = (float) minArr.getDouble(0);
                            }
                        }

                        uiPrefs.cacheWeather(temp, min, max, code);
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
        items.add((uiPrefs.isWeatherAutoLocation() ? "✓  " : "") + "Otomatik Konum (IP ile Tespit Et)");
        items.add("Şehir Ara (Adını Yaz)...");
        String currentCity = uiPrefs.getWeatherCity();
        for (String[] c : PRESET_CITIES) {
            boolean active = !uiPrefs.isWeatherAutoLocation() && c[0].equalsIgnoreCase(currentCity);
            items.add((active ? "✓  " : "") + c[0]);
        }

        TvDialogHelper.showListDialog(
                ctx,
                "Hava Durumu Konumu",
                currentCity.isEmpty() ? "Konum seçin" : "Mevcut: " + currentCity,
                items,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            uiPrefs.enableAutoLocationResetCache();
                            Toast.makeText(ctx, "Konum otomatik algılanıyor...", Toast.LENGTH_SHORT).show();
                            ensureWeatherFresh(ctx, uiPrefs, true, callback);
                        } else if (which == 1) {
                            TvDialogHelper.showInputDialog(
                                    ctx,
                                    "Şehir Ara",
                                    "Örn: Kırıkkale, Antalya, Berlin...",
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
                    String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                            + URLEncoder.encode(query, "UTF-8")
                            + "&count=1&language=tr&format=json";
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
                                    Toast.makeText(ctx, "Konum: " + name, Toast.LENGTH_SHORT).show();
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
                        Toast.makeText(ctx, "Şehir bulunamadı: " + query, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    public static View buildHeroWidget(
            final Context ctx,
            final UiPreferences uiPrefs,
            final float density,
            final WeatherCallback callback) {

        int clockMode = uiPrefs.getClockMode();
        boolean showWeather = uiPrefs.isWeatherEnabled();
        if (clockMode != UiPreferences.CLOCK_HERO && !showWeather) {
            return null;
        }

        float fontScale = uiPrefs.getFontScale();
        boolean editorialClock = (uiPrefs.getClockStyle() == UiPreferences.CLOCK_STYLE_EDITORIAL);

        LinearLayout hero = new LinearLayout(ctx);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.BOTTOM);
        hero.setClipChildren(false);
        hero.setClipToPadding(false);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.leftMargin = Math.round(7 * density);
        hp.rightMargin = Math.round(7 * density);
        hp.bottomMargin = Math.round(14 * density);
        hero.setLayoutParams(hp);

        if (clockMode == UiPreferences.CLOCK_HERO) {
            LinearLayout clockCol = new LinearLayout(ctx);
            clockCol.setOrientation(LinearLayout.VERTICAL);

            TextClock timeClock = new TextClock(ctx);
            timeClock.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            timeClock.setSingleLine(true);
            timeClock.setFormat12Hour("HH:mm");
            timeClock.setFormat24Hour("HH:mm");
            timeClock.setTextColor(0xFFFCFDFF);
            timeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(52f, 1.18f));
            timeClock.setTypeface(Typeface.create(
                    editorialClock ? "sans-serif-medium" : "sans-serif-light", Typeface.NORMAL));
            timeClock.setIncludeFontPadding(false);
            timeClock.setMinWidth(Math.round(182 * density * Math.min(1.22f, fontScale)));
            timeClock.setShadowLayer(12f, 0f, 3f, 0x80000000);
            clockCol.addView(timeClock);

            TextView dateTv = new TextView(ctx);
            dateTv.setText(formatTurkishDate(false));
            dateTv.setTextColor(0xFFD6E0EE);
            dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(13.5f));
            dateTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            dateTv.setLetterSpacing(0.02f);
            dateTv.setShadowLayer(6f, 0f, 1.5f, 0x99000000);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dp.topMargin = Math.round(2 * density);
            dateTv.setLayoutParams(dp);
            clockCol.addView(dateTv);

            hero.addView(clockCol);
        }

        if (showWeather) {
            if (clockMode == UiPreferences.CLOCK_HERO) {
                View middleSpacer = new View(ctx);
                middleSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                hero.addView(middleSpacer);
            }

            final LinearLayout weatherBox = new LinearLayout(ctx);
            weatherBox.setOrientation(LinearLayout.HORIZONTAL);
            weatherBox.setGravity(Gravity.CENTER_VERTICAL);
            weatherBox.setPadding(
                    Math.round(14 * density), Math.round(8 * density),
                    Math.round(12 * density), Math.round(8 * density));
            weatherBox.setFocusable(true);
            weatherBox.setFocusableInTouchMode(false);
            weatherBox.setClickable(true);
            weatherBox.setDefaultFocusHighlightEnabled(false);

            final WallpaperBlurEngine.FrostedGlassDrawable focusGlass =
                    new WallpaperBlurEngine.FrostedGlassDrawable(
                            weatherBox, 0x62151B2B, 0x7A0C101A, Math.round(16 * density), density, true);
            focusGlass.setFocusBorder(uiPrefs.getAccentColor(), 1.8f);

            weatherBox.setBackgroundColor(Color.TRANSPARENT);
            weatherBox.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        weatherBox.setBackground(focusGlass);
                    } else {
                        weatherBox.setBackgroundColor(Color.TRANSPARENT);
                    }
                    v.animate()
                            .scaleX(hasFocus ? 1.04f : 1f)
                            .scaleY(hasFocus ? 1.04f : 1f)
                            .setDuration(140)
                            .setInterpolator(FOCUS_INTERP)
                            .start();
                }
            });
            weatherBox.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showLocationPicker(ctx, uiPrefs, callback);
                }
            });

            int code = uiPrefs.hasAnyWeatherCache() ? uiPrefs.getCachedWeatherCode() : 2;
            ImageView icon = new ImageView(ctx);
            int iconSize = Math.round(30 * density);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(iconSize, iconSize);
            ip.rightMargin = Math.round(10 * density);
            icon.setLayoutParams(ip);
            icon.setImageResource(resolveWeatherIcon(code));
            icon.setColorFilter(resolveWeatherTint(code));
            weatherBox.addView(icon);

            TextView tempTv = new TextView(ctx);
            tempTv.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            tempTv.setSingleLine(true);
            tempTv.setText(uiPrefs.hasAnyWeatherCache()
                    ? Math.round(uiPrefs.getCachedTemp()) + "°"
                    : "--°");
            tempTv.setTextColor(0xFFFCFDFF);
            tempTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(34f, 1.18f));
            tempTv.setTypeface(Typeface.create(
                    editorialClock ? "sans-serif-medium" : "sans-serif-light", Typeface.NORMAL));
            tempTv.setIncludeFontPadding(false);
            tempTv.setMinWidth(Math.round(56 * density * Math.min(1.22f, fontScale)));
            tempTv.setShadowLayer(10f, 0f, 2.5f, 0x99000000);
            LinearLayout.LayoutParams tp = (LinearLayout.LayoutParams) tempTv.getLayoutParams();
            tp.rightMargin = Math.round(12 * density);
            weatherBox.addView(tempTv);

            LinearLayout metaCol = new LinearLayout(ctx);
            metaCol.setOrientation(LinearLayout.VERTICAL);

            String city = uiPrefs.getWeatherCity();
            if (city.isEmpty()) city = "Konum Alınıyor...";
            TextView cityTv = new TextView(ctx);
            cityTv.setText(city);
            cityTv.setTextColor(0xFFF8FAFC);
            cityTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(14f));
            cityTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            cityTv.setShadowLayer(6f, 0f, 1.5f, 0x99000000);
            metaCol.addView(cityTv);

            String condText = uiPrefs.hasAnyWeatherCache()
                    ? resolveWeatherLabel(code) + "  ·  "
                            + Math.round(uiPrefs.getCachedMax()) + "° / "
                            + Math.round(uiPrefs.getCachedMin()) + "°"
                    : "Güncelleniyor...";
            TextView condTv = new TextView(ctx);
            condTv.setText(condText);
            condTv.setTextColor(0xFFD6E0EE);
            condTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12f));
            condTv.setShadowLayer(6f, 0f, 1.5f, 0xB8000000);
            metaCol.addView(condTv);

            weatherBox.addView(metaCol);
            hero.addView(weatherBox);
        }

        return hero;
    }

    private static int resolveWeatherIcon(int wmo) {
        if (wmo == 0 || wmo == 1) return R.drawable.ic_weather_sun;
        if (wmo == 2) return R.drawable.ic_weather_partly;
        if (wmo == 3 || wmo == 45 || wmo == 48) return R.drawable.ic_weather_cloud;
        if ((wmo >= 71 && wmo <= 77) || wmo == 85 || wmo == 86) return R.drawable.ic_weather_snow;
        return R.drawable.ic_weather_rain;
    }

    private static int resolveWeatherTint(int wmo) {
        if (wmo == 0 || wmo == 1) return 0xFFFDE68A;
        if (wmo == 2) return 0xFFF1F5F9;
        if ((wmo >= 51 && wmo <= 99)) return 0xFFBAE6FD;
        return 0xFFE2E8F0;
    }

    private static String resolveWeatherLabel(int wmo) {
        if (wmo == 0) return "Açık";
        if (wmo == 1 || wmo == 2) return "Parçalı Bulutlu";
        if (wmo == 3) return "Çok Bulutlu";
        if (wmo == 45 || wmo == 48) return "Sisli";
        if (wmo >= 51 && wmo <= 57) return "Çisenti";
        if (wmo >= 61 && wmo <= 67) return "Yağmurlu";
        if ((wmo >= 71 && wmo <= 77) || wmo == 85 || wmo == 86) return "Karlı";
        if (wmo >= 80 && wmo <= 82) return "Sağanak";
        if (wmo >= 95) return "Fırtınalı";
        return "Bulutlu";
    }

    private static String httpGet(String urlStr, int timeoutMs) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL u = new URL(urlStr);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", "AndroidTvLauncher/4.0");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
