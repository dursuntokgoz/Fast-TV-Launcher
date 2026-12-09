package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Detached floating smoked-glass Settings Studio (Apple tvOS / Projectivy Pro style).
 * Features vector icon cards on root and tactile visual controls (toggle switches,
 * color swatches, segmented value pills) on sub-pages with live home preview.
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

    private final View scrimBackdrop;
    private final FrameLayout drawerRoot;
    private final TextView headerTitle;
    private final TextView headerSub;
    private final LinearLayout listContainer;
    private final int drawerWidthPx;
    private final int drawerOffscreenPx;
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
        this.drawerWidthPx = Math.round(352 * density);
        int margin = Math.round(18 * density);
        this.drawerOffscreenPx = drawerWidthPx + margin + Math.round(12 * density);

        scrimBackdrop = new View(activity);
        scrimBackdrop.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scrimBackdrop.setBackgroundColor(0x6604060A);
        scrimBackdrop.setVisibility(View.GONE);
        scrimBackdrop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                close();
            }
        });
        parentOverlayContainer.addView(scrimBackdrop);

        drawerRoot = new FrameLayout(activity);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(
                drawerWidthPx, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        rp.setMargins(0, margin, margin, margin);
        drawerRoot.setLayoutParams(rp);
        drawerRoot.setVisibility(View.GONE);
        drawerRoot.setTranslationX(drawerOffscreenPx);
        drawerRoot.setElevation(Math.round(28 * density));

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF5141924, 0xF20B0E16});
        panelBg.setCornerRadius(Math.round(22 * density));
        panelBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);
        drawerRoot.setBackground(panelBg);

        LinearLayout inner = new LinearLayout(activity);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        inner.setPadding(
                Math.round(22 * density), Math.round(22 * density),
                Math.round(22 * density), Math.round(18 * density));

        headerTitle = new TextView(activity);
        headerTitle.setTextColor(0xFFF8FAFC);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        headerTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        inner.addView(headerTitle);

        headerSub = new TextView(activity);
        headerSub.setTextColor(0xFF8E9BB0);
        headerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(3 * density);
        headerSub.setLayoutParams(sp);
        inner.addView(headerSub);

        View topSep = new View(activity);
        LinearLayout.LayoutParams sepP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(1 * density)));
        sepP.topMargin = Math.round(14 * density);
        sepP.bottomMargin = Math.round(12 * density);
        topSep.setLayoutParams(sepP);
        topSep.setBackgroundColor(0x1EFFFFFF);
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
        openAtPage(PAGE_ROOT, 0, animate);
    }

    public void openAppearance(boolean animate) {
        openAtPage(PAGE_APPEARANCE, 1, animate);
    }

    private void openAtPage(int page, int focusIndex, boolean animate) {
        isOpen = true;
        currentPage = page;
        renderPage(focusIndex);
        scrimBackdrop.setVisibility(View.VISIBLE);
        drawerRoot.setVisibility(View.VISIBLE);
        if (animate) {
            scrimBackdrop.setAlpha(0f);
            scrimBackdrop.animate().alpha(1f).setDuration(180).start();
            drawerRoot.setTranslationX(drawerOffscreenPx);
            drawerRoot.animate()
                    .translationX(0f)
                    .setDuration(210)
                    .setInterpolator(SLIDE_INTERP)
                    .start();
        } else {
            scrimBackdrop.setAlpha(1f);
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

    public void closeImmediate() {
        if (!isOpen) return;
        isOpen = false;
        scrimBackdrop.animate().cancel();
        scrimBackdrop.setVisibility(View.GONE);
        drawerRoot.animate().cancel();
        drawerRoot.setTranslationX(drawerOffscreenPx);
        drawerRoot.setVisibility(View.GONE);
    }

    public void close() {
        if (!isOpen) return;
        isOpen = false;
        scrimBackdrop.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
            @Override
            public void run() {
                scrimBackdrop.setVisibility(View.GONE);
            }
        }).start();
        drawerRoot.animate()
                .translationX(drawerOffscreenPx)
                .setDuration(180)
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

    private enum AccessoryType {
        CHEVRON, PILL, SWITCH, SWATCHES, SEGMENTS, BACK
    }

    private static class RowSpec {
        final int iconRes;
        final String title;
        final String subtitleOrValue;
        final AccessoryType accessory;
        final boolean boolVal;
        final int stepCount;
        final int activeStep;
        final Runnable action;

        RowSpec(
                int iconRes,
                String title,
                String subtitleOrValue,
                AccessoryType accessory,
                boolean boolVal,
                int stepCount,
                int activeStep,
                Runnable action) {
            this.iconRes = iconRes;
            this.title = title;
            this.subtitleOrValue = subtitleOrValue;
            this.accessory = accessory;
            this.boolVal = boolVal;
            this.stepCount = stepCount;
            this.activeStep = activeStep;
            this.action = action;
        }
    }

    private void renderPage(int focusIndex) {
        listContainer.removeAllViews();
        final List<RowSpec> rows = new ArrayList<>();

        String curTheme = uiPrefs.isCustomWallpaperEnabled()
                ? "Özel Görsel"
                : WallpaperManagerHelper.THEME_NAMES[
                        repository.getThemeIndex() % WallpaperManagerHelper.THEME_NAMES.length];

        if (currentPage == PAGE_ROOT) {
            headerTitle.setText("Özelleştir");
            headerSub.setText("Değişiklikler ana ekranda anlık uygulanır");

            String appSummary = uiPrefs.getCornerStyleName() + " · "
                    + uiPrefs.getCardAspectName() + " · " + uiPrefs.getFavColumns() + " Sütun";
            rows.add(new RowSpec(R.drawable.ic_palette, "Görünüm ve Grid", appSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_APPEARANCE;
                    renderPage(1);
                }
            }));

            int parenIdx = curTheme.indexOf(" (");
            String shortTheme = parenIdx > 0 ? curTheme.substring(0, parenIdx) : curTheme;
            String scrimRaw = uiPrefs.getScrimLabel();
            int spIdx = scrimRaw.indexOf(" (");
            String shortScrim = spIdx > 0 ? scrimRaw.substring(0, spIdx) : scrimRaw;
            String wpSummary = shortTheme + " · " + shortScrim;
            rows.add(new RowSpec(R.drawable.ic_wallpaper, "Duvar Kağıdı", wpSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_WALLPAPER;
                    renderPage(1);
                }
            }));

            String wSummary = (uiPrefs.isWeatherEnabled()
                    ? (uiPrefs.getWeatherCity().isEmpty() ? "Otomatik" : uiPrefs.getWeatherCity())
                    : "Hava Kapalı") + " · OTT Şeridi";
            rows.add(new RowSpec(R.drawable.ic_widgets, "Widget Yönetimi", wSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_WIDGETS;
                    renderPage(1);
                }
            }));

            rows.add(new RowSpec(R.drawable.ic_tune, "Uygulama & Sistem",
                    "Gizli uygulamalar & sıfırlama",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_SYSTEM;
                    renderPage(1);
                }
            }));

            rows.add(new RowSpec(0, "Kapat", "Ana ekrana dön",
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    close();
                }
            }));
        } else if (currentPage == PAGE_APPEARANCE) {
            headerTitle.setText("Görünüm ve Grid");
            headerSub.setText("Canlı önizleme — her seçim anında uygulanır");

            rows.add(new RowSpec(R.drawable.ic_arrow_back, "Ana Menüye Dön", null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(0);
                }
            }));
            rows.add(new RowSpec(0, "Köşe Şekli", uiPrefs.getCornerStyleName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getCornerStyle(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCornerStyle((uiPrefs.getCornerStyle() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec(0, "Kart Biçimi", uiPrefs.getCardAspectName(),
                    AccessoryType.SEGMENTS, false, 2, uiPrefs.getCardAspect(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCardAspect(uiPrefs.getCardAspect() == UiPreferences.ASPECT_RECT
                            ? UiPreferences.ASPECT_SQUARE : UiPreferences.ASPECT_RECT);
                    callbacks.onAppearanceChanged();
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec(0, "Kart Yüzeyi", uiPrefs.getCardSurfaceName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getCardSurface(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCardSurface((uiPrefs.getCardSurface() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec(0, "Favoriler Sütun", uiPrefs.getFavColumns() + " Sütun",
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getFavColumns() - 4, new Runnable() {
                @Override
                public void run() {
                    int next = uiPrefs.getFavColumns() + 1;
                    if (next > 7) next = 4;
                    uiPrefs.setFavColumns(next);
                    callbacks.onAppearanceChanged();
                    renderPage(4);
                }
            }));
            rows.add(new RowSpec(0, "Uygulamalar Sütun", uiPrefs.getDrawerColumns() + " Sütun",
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getDrawerColumns() - 4, new Runnable() {
                @Override
                public void run() {
                    int next = uiPrefs.getDrawerColumns() + 1;
                    if (next > 7) next = 4;
                    uiPrefs.setDrawerColumns(next);
                    callbacks.onAppearanceChanged();
                    renderPage(5);
                }
            }));
            rows.add(new RowSpec(0, "Uygulama İsimleri", uiPrefs.getLabelModeName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getLabelMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setLabelMode((uiPrefs.getLabelMode() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(6);
                }
            }));
            rows.add(new RowSpec(0, "Odak Rengi", null,
                    AccessoryType.SWATCHES, false, 4, uiPrefs.getAccentIndex(), new Runnable() {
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

            rows.add(new RowSpec(R.drawable.ic_arrow_back, "Ana Menüye Dön", null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec(0, "Cihazdan / Galeriden Seç", "Sistem",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    WallpaperManagerHelper.openSystemImagePicker(activity);
                }
            }));
            rows.add(new RowSpec(0, "TV & USB Klasörleri", "Download / USB",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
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
            rows.add(new RowSpec(0, "Dahili Tema", curTheme,
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCustomWallpaperEnabled(false);
                    int next = (repository.getThemeIndex() + 1)
                            % WallpaperManagerHelper.THEME_NAMES.length;
                    repository.setThemeIndex(next);
                    callbacks.onBackgroundChanged();
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec(0, "Arka Plan Karartma", uiPrefs.getScrimLabel(),
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getScrimLevel(), new Runnable() {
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

            rows.add(new RowSpec(R.drawable.ic_arrow_back, "Ana Menüye Dön", null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec(0, "Saat Widget'ı", uiPrefs.getClockModeName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getClockMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setClockMode((uiPrefs.getClockMode() + 1) % 3);
                    callbacks.onWidgetsChanged();
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec(0, "Hava Durumu", null,
                    AccessoryType.SWITCH, uiPrefs.isWeatherEnabled(), 0, 0, new Runnable() {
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
                    ? "Otomatik"
                    : uiPrefs.getWeatherCity();
            rows.add(new RowSpec(0, "Hava Durumu Konumu", locVal,
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    WeatherWidgetHelper.showLocationPicker(activity, uiPrefs, weatherCallback);
                }
            }));
            rows.add(new RowSpec(0, "OTT & TV Kanalları", null,
                    AccessoryType.SWITCH, repository.isOttWidgetEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    repository.setOttWidgetEnabled(!repository.isOttWidgetEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(4);
                }
            }));
            rows.add(new RowSpec(0, "OTT Kanallarını Düzenle", "Ekle / Çıkar",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenOttPicker();
                }
            }));
            rows.add(new RowSpec(0, "Sistem Bilgisi (RAM)", null,
                    AccessoryType.SWITCH, repository.isSysInfoWidgetEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    repository.setSysInfoWidgetEnabled(!repository.isSysInfoWidgetEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(6);
                }
            }));
            boolean hasAppWidget = repository.getSavedAppWidgetId() != -1;
            rows.add(new RowSpec(
                    0,
                    hasAppWidget ? "Android Widget'ı Kaldır" : "Android Widget Ekle",
                    hasAppWidget ? "Bağlı" : "Seç",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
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
            headerTitle.setText("Uygulama & Sistem");
            headerSub.setText("Düzen sıfırlama ve TV ayarları");

            rows.add(new RowSpec(R.drawable.ic_arrow_back, "Ana Menüye Dön", null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec(0, "Gizlenen Uygulamalar", "Yönet",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenHiddenApps();
                }
            }));
            rows.add(new RowSpec(0, "Sıralamayı Sıfırla", "A–Z",
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    repository.resetDrawerOrder();
                    callbacks.onAppearanceChanged();
                    Toast.makeText(activity, "Uygulama sıralaması sıfırlandı", Toast.LENGTH_SHORT).show();
                }
            }));
            rows.add(new RowSpec(0, "TV Sistem Ayarları", "Android",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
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
            View rowView = (currentPage == PAGE_ROOT)
                    ? createRootCategoryRow(rows.get(i), density)
                    : createControlRow(rows.get(i), density);
            listContainer.addView(rowView);
            if (i == focusIndex || (targetFocus == null && i == 0)) {
                targetFocus = rowView;
            }
        }
        if (targetFocus != null) {
            final View fTarget = targetFocus;
            fTarget.requestFocus();
            fTarget.post(new Runnable() {
                @Override
                public void run() {
                    fTarget.requestFocus();
                }
            });
        }
    }

    private View createRootCategoryRow(final RowSpec spec, final float density) {
        final LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = Math.round(8 * density);
        row.setLayoutParams(rp);
        row.setPadding(
                Math.round(12 * density), Math.round(11 * density),
                Math.round(12 * density), Math.round(11 * density));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        row.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x0DFFFFFF);
        normalBg.setCornerRadius(Math.round(14 * density));
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x10FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(14 * density));

        row.setBackground(normalBg);

        final FrameLayout iconBadge;
        final ImageView iconIv;
        final GradientDrawable iconNormalBg = new GradientDrawable();
        final GradientDrawable iconFocusBg = new GradientDrawable();
        if (spec.iconRes != 0) {
            int badgeSize = Math.round(36 * density);
            iconBadge = new FrameLayout(activity);
            iconBadge.setLayoutParams(new LinearLayout.LayoutParams(badgeSize, badgeSize));
            iconNormalBg.setColor(0x18FFFFFF);
            iconNormalBg.setCornerRadius(Math.round(10 * density));
            iconFocusBg.setColor(0x140B0E14);
            iconFocusBg.setCornerRadius(Math.round(10 * density));
            iconBadge.setBackground(iconNormalBg);

            iconIv = new ImageView(activity);
            int iconSz = Math.round(19 * density);
            iconIv.setLayoutParams(new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
            iconIv.setImageResource(spec.iconRes);
            iconIv.setColorFilter(0xFFE2E8F0);
            iconBadge.addView(iconIv);
            row.addView(iconBadge);
        } else {
            iconBadge = null;
            iconIv = null;
        }

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (spec.iconRes != 0) {
            tp.leftMargin = Math.round(12 * density);
        } else {
            tp.leftMargin = Math.round(4 * density);
        }
        tp.rightMargin = Math.round(6 * density);
        textCol.setLayoutParams(tp);

        final TextView titleTv = new TextView(activity);
        titleTv.setText(spec.title);
        titleTv.setTextColor(0xFFF1F5F9);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(titleTv);

        final TextView subTv;
        if (spec.subtitleOrValue != null) {
            subTv = new TextView(activity);
            subTv.setText(spec.subtitleOrValue);
            subTv.setTextColor(0xFF8E9BB0);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            subTv.setMaxLines(1);
            subTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = Math.round(1 * density);
            subTv.setLayoutParams(sp);
            textCol.addView(subTv);
        } else {
            subTv = null;
        }
        row.addView(textCol);

        final ImageView chevronIv;
        if (spec.accessory == AccessoryType.CHEVRON) {
            chevronIv = new ImageView(activity);
            int cSize = Math.round(18 * density);
            chevronIv.setLayoutParams(new LinearLayout.LayoutParams(cSize, cSize));
            chevronIv.setImageResource(R.drawable.ic_chevron_right);
            chevronIv.setColorFilter(0xFF7A8699);
            row.addView(chevronIv);
        } else {
            chevronIv = null;
        }

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                row.setBackground(hasFocus ? focusBg : normalBg);
                titleTv.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFF1F5F9);
                if (subTv != null) {
                    subTv.setTextColor(hasFocus ? 0xFF475569 : 0xFF8E9BB0);
                }
                if (iconBadge != null) {
                    iconBadge.setBackground(hasFocus ? iconFocusBg : iconNormalBg);
                }
                if (iconIv != null) {
                    iconIv.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFFE2E8F0);
                }
                if (chevronIv != null) {
                    chevronIv.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFF7A8699);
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

    private View createControlRow(final RowSpec spec, final float density) {
        final LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = Math.round(4 * density);
        row.setLayoutParams(rp);
        row.setPadding(
                Math.round(13 * density), Math.round(8 * density),
                Math.round(13 * density), Math.round(8 * density));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        row.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x0DFFFFFF);
        normalBg.setCornerRadius(Math.round(12 * density));

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(12 * density));

        row.setBackground(normalBg);

        final ImageView backIcon;
        if (spec.accessory == AccessoryType.BACK && spec.iconRes != 0) {
            backIcon = new ImageView(activity);
            int sz = Math.round(16 * density);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(sz, sz);
            bp.rightMargin = Math.round(8 * density);
            backIcon.setLayoutParams(bp);
            backIcon.setImageResource(spec.iconRes);
            backIcon.setColorFilter(0xFFA6B2C4);
            row.addView(backIcon);
        } else {
            backIcon = null;
        }

        final TextView titleTv = new TextView(activity);
        titleTv.setText(spec.title);
        titleTv.setTextColor(spec.accessory == AccessoryType.BACK ? 0xFFA6B2C4 : 0xFFE2E8F0);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(titleTv);

        // Right-side tactile control widgets
        final List<FocusReactive> reactiveParts = new ArrayList<>();

        if (spec.accessory == AccessoryType.SWITCH) {
            final FrameLayout track = new FrameLayout(activity);
            int tw = Math.round(38 * density);
            int th = Math.round(22 * density);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(tw, th);
            tp.leftMargin = Math.round(8 * density);
            track.setLayoutParams(tp);

            final GradientDrawable onTrackBg = new GradientDrawable();
            onTrackBg.setColor(0xFF34D399);
            onTrackBg.setCornerRadius(th / 2f);

            final GradientDrawable offTrackNormal = new GradientDrawable();
            offTrackNormal.setColor(0x36FFFFFF);
            offTrackNormal.setCornerRadius(th / 2f);

            final GradientDrawable offTrackFocus = new GradientDrawable();
            offTrackFocus.setColor(0x380B0E14);
            offTrackFocus.setCornerRadius(th / 2f);

            track.setBackground(spec.boolVal ? onTrackBg : offTrackNormal);

            View thumb = new View(activity);
            int thumbSz = Math.round(16 * density);
            FrameLayout.LayoutParams thp = new FrameLayout.LayoutParams(
                    thumbSz, thumbSz,
                    (spec.boolVal ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL);
            thp.setMargins(Math.round(3 * density), 0, Math.round(3 * density), 0);
            thumb.setLayoutParams(thp);
            GradientDrawable thumbBg = new GradientDrawable();
            thumbBg.setShape(GradientDrawable.OVAL);
            thumbBg.setColor(Color.WHITE);
            thumb.setBackground(thumbBg);
            track.addView(thumb);

            row.addView(track);
            reactiveParts.add(new FocusReactive() {
                @Override
                public void apply(boolean hasFocus) {
                    if (!spec.boolVal) {
                        track.setBackground(hasFocus ? offTrackFocus : offTrackNormal);
                    }
                }
            });
        } else if (spec.accessory == AccessoryType.SWATCHES) {
            LinearLayout swatches = new LinearLayout(activity);
            swatches.setOrientation(LinearLayout.HORIZONTAL);
            swatches.setGravity(Gravity.CENTER_VERTICAL);
            int[] colors = uiPrefs.getAccentColors();
            for (int i = 0; i < colors.length; i++) {
                final boolean active = (i == spec.activeStep);
                View dot = new View(activity);
                int sz = Math.round((active ? 14 : 11) * density);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(sz, sz);
                dp.leftMargin = Math.round(5 * density);
                dot.setLayoutParams(dp);
                final GradientDrawable dg = new GradientDrawable();
                dg.setShape(GradientDrawable.OVAL);
                dg.setColor(colors[i]);
                dg.setStroke(
                        Math.round((active ? 2f : 1f) * density),
                        active ? 0xFF0B0E14 : 0x55000000);
                dot.setBackground(dg);
                swatches.addView(dot);
                final int swatchColor = colors[i];
                reactiveParts.add(new FocusReactive() {
                    @Override
                    public void apply(boolean hasFocus) {
                        if (active) {
                            dg.setStroke(Math.round(2f * density), hasFocus ? 0xFF0B0E14 : Color.WHITE);
                        } else if (swatchColor == Color.WHITE && hasFocus) {
                            dg.setStroke(Math.round(1.5f * density), 0xFF0B0E14);
                        }
                    }
                });
            }
            row.addView(swatches);
        } else if (spec.accessory == AccessoryType.SEGMENTS || spec.accessory == AccessoryType.PILL) {
            LinearLayout rightCol = new LinearLayout(activity);
            rightCol.setOrientation(LinearLayout.VERTICAL);
            rightCol.setGravity(Gravity.END);
            LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rcp.leftMargin = Math.round(8 * density);
            rightCol.setLayoutParams(rcp);

            final TextView pill = new TextView(activity);
            pill.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            pill.setText(spec.subtitleOrValue);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            pill.setTextColor(0xFFE2E8F0);
            pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pill.setPadding(Math.round(9 * density), Math.round(3 * density),
                    Math.round(9 * density), Math.round(3 * density));
            pill.setMaxLines(1);
            pill.setEllipsize(TextUtils.TruncateAt.END);
            final GradientDrawable pillNormal = new GradientDrawable();
            pillNormal.setColor(0x1EFFFFFF);
            pillNormal.setCornerRadius(Math.round(8 * density));
            final GradientDrawable pillFocus = new GradientDrawable();
            pillFocus.setColor(0x160B0E14);
            pillFocus.setCornerRadius(Math.round(8 * density));
            pill.setBackground(pillNormal);
            rightCol.addView(pill);

            if (spec.accessory == AccessoryType.SEGMENTS && spec.stepCount > 1) {
                LinearLayout dots = new LinearLayout(activity);
                dots.setOrientation(LinearLayout.HORIZONTAL);
                dots.setGravity(Gravity.END);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dp.topMargin = Math.round(4 * density);
                dp.rightMargin = Math.round(2 * density);
                dots.setLayoutParams(dp);
                for (int s = 0; s < spec.stepCount; s++) {
                    final boolean active = (s == spec.activeStep);
                    View seg = new View(activity);
                    LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(
                            Math.round((active ? 12 : 6) * density),
                            Math.max(2, Math.round(3 * density)));
                    sp2.leftMargin = Math.round(3 * density);
                    seg.setLayoutParams(sp2);
                    final GradientDrawable sg = new GradientDrawable();
                    sg.setCornerRadius(Math.round(2 * density));
                    sg.setColor(active ? 0xFFF8FAFC : 0x3CFFFFFF);
                    seg.setBackground(sg);
                    dots.addView(seg);
                    reactiveParts.add(new FocusReactive() {
                        @Override
                        public void apply(boolean hasFocus) {
                            if (active) {
                                sg.setColor(hasFocus ? 0xFF0B0E14 : 0xFFF8FAFC);
                            } else {
                                sg.setColor(hasFocus ? 0x440B0E14 : 0x3CFFFFFF);
                            }
                        }
                    });
                }
                rightCol.addView(dots);
            }

            row.addView(rightCol);
            reactiveParts.add(new FocusReactive() {
                @Override
                public void apply(boolean hasFocus) {
                    pill.setBackground(hasFocus ? pillFocus : pillNormal);
                    pill.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFE2E8F0);
                }
            });
        } else if (spec.accessory == AccessoryType.CHEVRON) {
            if (spec.subtitleOrValue != null) {
                final TextView sub = new TextView(activity);
                sub.setText(spec.subtitleOrValue);
                sub.setTextColor(0xFF8E9BB0);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                sub.setPadding(Math.round(8 * density), 0, Math.round(4 * density), 0);
                row.addView(sub);
                reactiveParts.add(new FocusReactive() {
                    @Override
                    public void apply(boolean hasFocus) {
                        sub.setTextColor(hasFocus ? 0xFF475569 : 0xFF8E9BB0);
                    }
                });
            }
            final ImageView chev = new ImageView(activity);
            int cs = Math.round(16 * density);
            chev.setLayoutParams(new LinearLayout.LayoutParams(cs, cs));
            chev.setImageResource(R.drawable.ic_chevron_right);
            chev.setColorFilter(0xFF7A8699);
            row.addView(chev);
            reactiveParts.add(new FocusReactive() {
                @Override
                public void apply(boolean hasFocus) {
                    chev.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFF7A8699);
                }
            });
        }

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                row.setBackground(hasFocus ? focusBg : normalBg);
                titleTv.setTextColor(hasFocus
                        ? 0xFF0B0E14
                        : (spec.accessory == AccessoryType.BACK ? 0xFFA6B2C4 : 0xFFE2E8F0));
                if (backIcon != null) {
                    backIcon.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFFA6B2C4);
                }
                for (FocusReactive part : reactiveParts) {
                    part.apply(hasFocus);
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

    private interface FocusReactive {
        void apply(boolean hasFocus);
    }
}
