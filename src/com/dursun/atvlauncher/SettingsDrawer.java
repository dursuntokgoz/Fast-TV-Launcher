package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Right-side live-preview settings studio (Projectivy / tvOS style).
 * Every toggle/cycle immediately updates the home screen behind/left of the drawer.
 */
public class SettingsDrawer {

    public interface DrawerCallbacks {
        void onAppearanceChanged();
        void onBackgroundChanged();
        void onWidgetsChanged();
        void onOpenOttPicker();
        void onOpenHiddenApps();
        void onDrawerClosed();
    }

    private static final int PAGE_ROOT = 0;
    private static final int PAGE_APPEARANCE = 1;
    private static final int PAGE_WALLPAPER = 2;
    private static final int PAGE_WIDGETS = 3;
    private static final int PAGE_SYSTEM = 4;

    private static final DecelerateInterpolator SLIDE_INTERP = new DecelerateInterpolator(1.8f);

    private final Activity activity;
    private final AppRepository repository;
    private final UiPreferences uiPrefs;
    private final AppWidgetContainer widgetContainer;
    private final WeatherWidgetHelper.WeatherCallback weatherCallback;
    private final DrawerCallbacks callbacks;

    private final FrameLayout drawerRoot;
    private final TextView headerTitle;
    private final TextView headerSub;
    private final LinearLayout listContainer;
    private final int drawerWidthPx;
    private int currentPage = PAGE_ROOT;
    private boolean isOpen = false;

    public SettingsDrawer(
            Activity activity,
            FrameLayout parentOverlayContainer,
            AppRepository repository,
            UiPreferences uiPrefs,
            AppWidgetContainer widgetContainer,
            WeatherWidgetHelper.WeatherCallback weatherCallback,
            DrawerCallbacks callbacks) {

        this.activity = activity;
        this.repository = repository;
        this.uiPrefs = uiPrefs;
        this.widgetContainer = widgetContainer;
        this.weatherCallback = weatherCallback;
        this.callbacks = callbacks;

        float density = activity.getResources().getDisplayMetrics().density;
        this.drawerWidthPx = Math.round(356 * density);

        drawerRoot = new FrameLayout(activity);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(
                drawerWidthPx,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.END);
        drawerRoot.setLayoutParams(rp);
        drawerRoot.setVisibility(View.GONE);
        drawerRoot.setTranslationX(drawerWidthPx);
        drawerRoot.setElevation(Math.round(28 * density));

        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xEE111318);
        drawerRoot.setBackground(panelBg);

        // 1dp crisp left hairline divider
        View leftDivider = new View(activity);
        leftDivider.setLayoutParams(new FrameLayout.LayoutParams(
                Math.max(1, Math.round(1 * density)),
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START));
        leftDivider.setBackgroundColor(0x2AFFFFFF);
        drawerRoot.addView(leftDivider);

        LinearLayout inner = new LinearLayout(activity);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        inner.setPadding(
                Math.round(24 * density), Math.round(26 * density),
                Math.round(24 * density), Math.round(24 * density));

        headerTitle = new TextView(activity);
        headerTitle.setTextColor(0xFFF8FAFC);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        headerTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        inner.addView(headerTitle);

        headerSub = new TextView(activity);
        headerSub.setTextColor(0xFF94A3B8);
        headerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(3 * density);
        headerSub.setLayoutParams(sp);
        inner.addView(headerSub);

        View topSep = new View(activity);
        LinearLayout.LayoutParams sepP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, Math.round(1 * density)));
        sepP.topMargin = Math.round(14 * density);
        sepP.bottomMargin = Math.round(12 * density);
        topSep.setLayoutParams(sepP);
        topSep.setBackgroundColor(0x20FFFFFF);
        inner.addView(topSep);

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        inner.addView(scroll);

        drawerRoot.addView(inner);
        parentOverlayContainer.addView(drawerRoot);
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void open(boolean animate) {
        isOpen = true;
        currentPage = PAGE_ROOT;
        renderPage(0);
        drawerRoot.setVisibility(View.VISIBLE);
        if (animate) {
            drawerRoot.setTranslationX(drawerWidthPx);
            drawerRoot.animate()
                    .translationX(0f)
                    .setDuration(200)
                    .setInterpolator(SLIDE_INTERP)
                    .start();
        } else {
            drawerRoot.setTranslationX(0f);
        }
    }

    public boolean handleBack() {
        if (!isOpen) return false;
        if (currentPage != PAGE_ROOT) {
            currentPage = PAGE_ROOT;
            renderPage(0);
            return true;
        }
        close();
        return true;
    }

    public void close() {
        if (!isOpen) return;
        isOpen = false;
        drawerRoot.animate()
                .translationX(drawerWidthPx)
                .setDuration(170)
                .setInterpolator(SLIDE_INTERP)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        drawerRoot.setVisibility(View.GONE);
                        callbacks.onDrawerClosed();
                    }
                })
                .start();
    }

    private static class RowSpec {
        final String title;
        final String value;
        final Runnable action;

        RowSpec(String title, String value, Runnable action) {
            this.title = title;
            this.value = value;
            this.action = action;
        }
    }

    private void renderPage(int focusIndex) {
        listContainer.removeAllViews();
        final List<RowSpec> rows = new ArrayList<>();

        if (currentPage == PAGE_ROOT) {
            headerTitle.setText("Görünüm & Ayarlar");
            headerSub.setText("Değişiklikler ana ekranda anlık güncellenir");

            rows.add(new RowSpec("Görünüm ve Grid", "Köşe, şekil, sütun, renk", new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_APPEARANCE;
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Duvar Kağıdı", "Özel görsel, tema, karartma", new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_WALLPAPER;
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Widget Yönetimi", "Saat, hava durumu, OTT, widget", new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_WIDGETS;
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Uygulamalar & Sistem", "Gizli uygulamalar, sıralama", new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_SYSTEM;
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Kapat", "Ana ekrana dön", new Runnable() {
                @Override
                public void run() {
                    close();
                }
            }));
        } else if (currentPage == PAGE_APPEARANCE) {
            headerTitle.setText("Görünüm ve Grid");
            headerSub.setText("Canlı önizleme — her seçim anında uygulanır");

            rows.add(new RowSpec("← Geri", null, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(0);
                }
            }));
            rows.add(new RowSpec("Köşe Şekli", uiPrefs.getCornerStyleName(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCornerStyle((uiPrefs.getCornerStyle() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Kart Biçimi", uiPrefs.getCardAspectName(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCardAspect(uiPrefs.getCardAspect() == UiPreferences.ASPECT_RECT
                            ? UiPreferences.ASPECT_SQUARE : UiPreferences.ASPECT_RECT);
                    callbacks.onAppearanceChanged();
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec("Kart Yüzeyi", uiPrefs.getCardSurfaceName(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCardSurface((uiPrefs.getCardSurface() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec("Favoriler Sütun Sayısı", uiPrefs.getFavColumns() + " Sütun", new Runnable() {
                @Override
                public void run() {
                    int next = uiPrefs.getFavColumns() + 1;
                    if (next > 7) next = 4;
                    uiPrefs.setFavColumns(next);
                    callbacks.onAppearanceChanged();
                    renderPage(4);
                }
            }));
            rows.add(new RowSpec("Uygulamalar Sütun Sayısı", uiPrefs.getDrawerColumns() + " Sütun", new Runnable() {
                @Override
                public void run() {
                    int next = uiPrefs.getDrawerColumns() + 1;
                    if (next > 7) next = 4;
                    uiPrefs.setDrawerColumns(next);
                    callbacks.onAppearanceChanged();
                    renderPage(5);
                }
            }));
            rows.add(new RowSpec("Uygulama İsimleri", uiPrefs.getLabelModeName(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setLabelMode((uiPrefs.getLabelMode() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(6);
                }
            }));
            rows.add(new RowSpec("Odak Çerçeve Rengi", uiPrefs.getAccentName(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setAccentIndex((uiPrefs.getAccentIndex() + 1) % 4);
                    callbacks.onAppearanceChanged();
                    renderPage(7);
                }
            }));
        } else if (currentPage == PAGE_WALLPAPER) {
            headerTitle.setText("Duvar Kağıdı");
            headerSub.setText("Kendi görselinizi veya dahili temaları seçin");

            rows.add(new RowSpec("← Geri", null, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Cihazdan / Galeriden Seç", "Sistem Seçici", new Runnable() {
                @Override
                public void run() {
                    WallpaperManagerHelper.openSystemImagePicker(activity);
                }
            }));
            rows.add(new RowSpec("TV & USB Klasörlerinden Seç", "Download / USB", new Runnable() {
                @Override
                public void run() {
                    WallpaperManagerHelper.showLocalImageBrowser(activity, uiPrefs, new Runnable() {
                        @Override
                        public void run() {
                            callbacks.onBackgroundChanged();
                            renderPage(2);
                        }
                    });
                }
            }));
            String curTheme = uiPrefs.isCustomWallpaperEnabled()
                    ? "Özel Görsel Aktif"
                    : WallpaperManagerHelper.THEME_NAMES[repository.getThemeIndex() % WallpaperManagerHelper.THEME_NAMES.length];
            rows.add(new RowSpec("Dahili Duvar Kağıdı Değiştir", curTheme, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCustomWallpaperEnabled(false);
                    int next = (repository.getThemeIndex() + 1) % WallpaperManagerHelper.THEME_NAMES.length;
                    repository.setThemeIndex(next);
                    callbacks.onBackgroundChanged();
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec("Arka Plan Karartma", uiPrefs.getScrimLabel(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setScrimLevel((uiPrefs.getScrimLevel() + 1) % 4);
                    callbacks.onBackgroundChanged();
                    renderPage(4);
                }
            }));
        } else if (currentPage == PAGE_WIDGETS) {
            headerTitle.setText("Widget Yönetimi");
            headerSub.setText("Saat, canlı hava durumu ve OTT şeridi");

            rows.add(new RowSpec("← Geri", null, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec("Saat Widget'ı", uiPrefs.getClockModeName(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setClockMode((uiPrefs.getClockMode() + 1) % 3);
                    callbacks.onWidgetsChanged();
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec("Hava Durumu", uiPrefs.isWeatherEnabled() ? "Açık" : "Kapalı", new Runnable() {
                @Override
                public void run() {
                    boolean next = !uiPrefs.isWeatherEnabled();
                    uiPrefs.setWeatherEnabled(next);
                    if (next) {
                        WeatherWidgetHelper.ensureWeatherFresh(activity, uiPrefs, false, weatherCallback);
                    }
                    callbacks.onWidgetsChanged();
                    renderPage(2);
                }
            }));
            String locVal = uiPrefs.getWeatherCity().isEmpty()
                    ? "Otomatik (IP)"
                    : (uiPrefs.isWeatherAutoLocation() ? "Oto: " : "") + uiPrefs.getWeatherCity();
            rows.add(new RowSpec("Hava Durumu Konumu", locVal, new Runnable() {
                @Override
                public void run() {
                    WeatherWidgetHelper.showLocationPicker(activity, uiPrefs, weatherCallback);
                }
            }));
            rows.add(new RowSpec("OTT & TV Kanalları", repository.isOttWidgetEnabled() ? "Açık" : "Kapalı", new Runnable() {
                @Override
                public void run() {
                    repository.setOttWidgetEnabled(!repository.isOttWidgetEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(4);
                }
            }));
            rows.add(new RowSpec("OTT Kanallarını Düzenle", "Ekle / Çıkar", new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenOttPicker();
                }
            }));
            rows.add(new RowSpec("Sistem Bilgisi (RAM)", repository.isSysInfoWidgetEnabled() ? "Açık" : "Kapalı", new Runnable() {
                @Override
                public void run() {
                    repository.setSysInfoWidgetEnabled(!repository.isSysInfoWidgetEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(6);
                }
            }));
            boolean hasAppWidget = repository.getSavedAppWidgetId() != -1;
            rows.add(new RowSpec(
                    hasAppWidget ? "Android Widget'ı Kaldır" : "Android Widget Ekle",
                    hasAppWidget ? "Bağlı" : "AppWidget",
                    new Runnable() {
                        @Override
                        public void run() {
                            if (repository.getSavedAppWidgetId() != -1) {
                                widgetContainer.removeCurrentWidget();
                                callbacks.onWidgetsChanged();
                                renderPage(7);
                            } else {
                                widgetContainer.showWidgetPicker();
                            }
                        }
                    }));
        } else if (currentPage == PAGE_SYSTEM) {
            headerTitle.setText("Uygulamalar & Sistem");
            headerSub.setText("Düzen sıfırlama ve TV ayarları");

            rows.add(new RowSpec("← Geri", null, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec("Gizlenen Uygulamalar", "Yönet / Geri Getir", new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenHiddenApps();
                }
            }));
            rows.add(new RowSpec("Uygulama Sıralamasını Sıfırla", "A-Z Sırala", new Runnable() {
                @Override
                public void run() {
                    repository.resetDrawerOrder();
                    callbacks.onAppearanceChanged();
                    Toast.makeText(activity, "Uygulama sıralaması sıfırlandı", Toast.LENGTH_SHORT).show();
                }
            }));
            rows.add(new RowSpec("TV Sistem Ayarları", "Android Ayarları", new Runnable() {
                @Override
                public void run() {
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
                    } catch (Exception ignored) {}
                }
            }));
        }

        float density = activity.getResources().getDisplayMetrics().density;
        View targetFocus = null;
        for (int i = 0; i < rows.size(); i++) {
            View rowView = createDrawerRow(rows.get(i), density);
            listContainer.addView(rowView);
            if (i == focusIndex || (targetFocus == null && i == 0)) {
                targetFocus = rowView;
            }
        }
        if (targetFocus != null) {
            targetFocus.requestFocus();
        }
    }

    private View createDrawerRow(final RowSpec spec, float density) {
        final LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = Math.round(6 * density);
        row.setLayoutParams(rp);
        row.setPadding(
                Math.round(14 * density), Math.round(11 * density),
                Math.round(14 * density), Math.round(11 * density));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x12FFFFFF);
        normalBg.setCornerRadius(Math.round(11 * density));

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F4F5);
        focusBg.setCornerRadius(Math.round(11 * density));

        row.setBackground(normalBg);

        final TextView titleTv = new TextView(activity);
        titleTv.setText(spec.title);
        titleTv.setTextColor(0xFFE4E4E7);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(titleTv);

        final TextView valTv;
        if (spec.value != null) {
            valTv = new TextView(activity);
            valTv.setText(spec.value);
            valTv.setTextColor(0xFF94A3B8);
            valTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            valTv.setGravity(Gravity.END);
            valTv.setPadding(Math.round(8 * density), 0, 0, 0);
            row.addView(valTv);
        } else {
            valTv = null;
        }

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                row.setBackground(hasFocus ? focusBg : normalBg);
                titleTv.setTextColor(hasFocus ? 0xFF09090B : 0xFFE4E4E7);
                if (valTv != null) {
                    valTv.setTextColor(hasFocus ? 0xFF3F3F46 : 0xFF94A3B8);
                }
            }
        });

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                spec.action.run();
            }
        });

        return row;
    }
}
