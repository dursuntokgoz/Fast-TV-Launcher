package com.dursun.atvlauncher;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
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
 * Detached floating genuine-blurred frosted-glass Settings Studio.
 * Features Font Size customization, Home Layout presets, 2-column Visual Wallpaper
 * Thumbnail Gallery, "Gizli Uygulamaları Göster" toggle, Switches, Swatches, and Segment Bars.
 */
public class SettingsDrawer {

    public interface DrawerCallbacks {
        void onAppearanceChanged();
        void onBackgroundChanged();
        void onWidgetsChanged();
        void onOpenOttPicker();
        void onOpenCustomGroupPicker();
        void onOpenHiddenApps();
        void onShowHiddenAppsChanged(boolean showHidden);
        void onShowOemUtilitiesChanged(boolean showOem);
        void onBoostMemory();
        void onOpenBackupRestore();
        void onConfigurePinLock();
        void onLanguageChanged();
        void onOpenBootAppPicker();
        void onOpenTvInputs();
        void onOpenFoldersManager();
        void onOpenRemoteShortcuts();
        void onLaunchScreensaver();
        void onOpenKidsMode();
        void onOpenDiagnostics();
        void onOpenWebStudio();
        void onOpenIptvSetup();
        int getIptvChannelCount();
        void onCheckForUpdates();
        String getAppDisplayLabel(String packageName);
        int getInstalledHiddenCount();
        void onDrawerOpened();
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
    private final CategoryManager categoryManager;
    private final AppWidgetContainer widgetContainer;
    private final WeatherWidgetHelper.WeatherCallback weatherCallback;
    private final DrawerCallbacks callbacks;

    private final View scrimBackdrop;
    private final FrameLayout drawerRoot;
    private final WallpaperBlurEngine.FrostedGlassDrawable drawerGlassBg;
    private final TextView headerTitle;
    private final TextView headerSub;
    private final LinearLayout listContainer;
    private final int drawerWidthPx;
    private final int drawerOffscreenPx;
    private final SparseArray<Bitmap> wallpaperThumbCache = new SparseArray<>();
    private int currentPage = PAGE_ROOT;
    private int lastFocusIndex = 0;
    private int focusedWallpaperThumbIdx = 0;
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
        this.categoryManager = new CategoryManager(activity);
        this.widgetContainer = widgetContainer;
        this.weatherCallback = weatherCallback;
        this.callbacks = callbacks;

        float density = activity.getResources().getDisplayMetrics().density;
        this.drawerWidthPx = Math.round(356 * density);
        int margin = Math.round(18 * density);
        this.drawerOffscreenPx = drawerWidthPx + margin + Math.round(12 * density);

        scrimBackdrop = new View(activity);
        scrimBackdrop.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scrimBackdrop.setBackgroundColor(0x5204060A);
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

        drawerGlassBg = new WallpaperBlurEngine.FrostedGlassDrawable(
                drawerRoot, 0xC40D1420, 0xD8080D15, Math.round(20 * density), density, true);
        drawerRoot.setBackground(drawerGlassBg);

        LinearLayout inner = new LinearLayout(activity);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        inner.setPadding(
                Math.round(20 * density), Math.round(20 * density),
                Math.round(20 * density), Math.round(16 * density));

        headerTitle = new TextView(activity);
        headerTitle.setTextColor(0xFFF8FAFC);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(20f, 1.15f));
        headerTitle.setTypeface(UiFonts.MEDIUM);
        inner.addView(headerTitle);

        headerSub = new TextView(activity);
        headerSub.setTextColor(0xFF9BAAC0);
        headerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.8f, 1.15f));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(3 * density);
        headerSub.setLayoutParams(sp);
        inner.addView(headerSub);

        View topSep = new View(activity);
        LinearLayout.LayoutParams sepP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(1 * density)));
        sepP.topMargin = Math.round(12 * density);
        sepP.bottomMargin = Math.round(10 * density);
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

    public void invalidateGlass() {
        if (drawerRoot != null) drawerRoot.invalidate();
    }

    public void open(boolean animate) {
        openAtPage(PAGE_ROOT, 0, animate);
    }

    public void openAppearance(boolean animate) {
        openAtPage(PAGE_APPEARANCE, 1, animate);
    }

    public void openWallpaper(boolean animate) {
        focusedWallpaperThumbIdx = 0;
        openAtPage(PAGE_WALLPAPER, 1, animate);
    }

    public void openSystem(boolean animate) {
        openAtPage(PAGE_SYSTEM, 1, animate);
    }

    public void refreshCurrentPage() {
        if (isOpen) {
            renderPage(lastFocusIndex);
        }
    }

    private void openAtPage(int page, int focusIndex, boolean animate) {
        scrimBackdrop.animate().cancel();
        drawerRoot.animate().cancel();
        isOpen = true;
        currentPage = page;
        callbacks.onDrawerOpened();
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
        callbacks.onDrawerClosed();
    }

    public void close() {
        if (!isOpen) return;
        isOpen = false;
        scrimBackdrop.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (!isOpen) {
                    scrimBackdrop.setVisibility(View.GONE);
                }
            }
        }).start();
        drawerRoot.animate()
                .translationX(drawerOffscreenPx)
                .setDuration(180)
                .setInterpolator(SLIDE_INTERP)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!isOpen) {
                            drawerRoot.setVisibility(View.GONE);
                            callbacks.onDrawerClosed();
                        }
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
        lastFocusIndex = focusIndex;
        listContainer.removeAllViews();
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(20f, 1.15f));
        headerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.8f, 1.15f));

        final List<RowSpec> rows = new ArrayList<>();
        final float density = activity.getResources().getDisplayMetrics().density;

        String curTheme = uiPrefs.isCustomWallpaperEnabled()
                ? L10n.t(uiPrefs, "custom_image")
                : WallpaperManagerHelper.getThemeName(uiPrefs,
                        repository.getThemeIndex() % WallpaperManagerHelper.WALLPAPER_RES.length);
        int parenIdx = curTheme.indexOf(" (");
        String shortTheme = parenIdx > 0 ? curTheme.substring(0, parenIdx) : curTheme;
        String scrimRaw = uiPrefs.getScrimLabel();
        int spIdx = scrimRaw.indexOf(" (");
        String shortScrim = spIdx > 0 ? scrimRaw.substring(0, spIdx) : scrimRaw;
        int hiddenCount = callbacks.getInstalledHiddenCount();

        if (currentPage == PAGE_ROOT) {
            headerTitle.setText(L10n.t(uiPrefs, "customize"));
            headerSub.setText(L10n.t(uiPrefs, "settings_sub"));

            String appSummary = uiPrefs.getHomeLayoutName() + " · "
                    + uiPrefs.getFontSizeName() + " · " + uiPrefs.getFavColumns() + " " + L10n.t(uiPrefs, "columns");
            rows.add(new RowSpec(R.drawable.ic_palette, L10n.t(uiPrefs, "appearance_grid"), appSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_APPEARANCE;
                    renderPage(1);
                }
            }));

            String wpSummary = shortTheme + " · " + shortScrim;
            rows.add(new RowSpec(R.drawable.ic_wallpaper, L10n.t(uiPrefs, "wallpaper"), wpSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_WALLPAPER;
                    focusedWallpaperThumbIdx = 0;
                    renderPage(1);
                }
            }));

            String wSummary = (uiPrefs.isWeatherEnabled()
                    ? (uiPrefs.getWeatherCity().isEmpty() ? L10n.t(uiPrefs, "auto") : uiPrefs.getWeatherCity())
                    : L10n.t(uiPrefs, "off"))
                    + " · " + uiPrefs.getTempUnitLabel() + " · " + (uiPrefs.isClock12Hour() ? "12h" : "24h");
            rows.add(new RowSpec(R.drawable.ic_widgets, L10n.t(uiPrefs, "widgets"), wSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_WIDGETS;
                    renderPage(1);
                }
            }));

            String sysSummary;
            if (uiPrefs.isShowHiddenApps()) {
                sysSummary = L10n.t(uiPrefs, "hidden_on") + " (" + hiddenCount + ")";
            } else {
                sysSummary = L10n.getLanguageModeName(uiPrefs.getLanguageMode())
                        + " · " + uiPrefs.getPerfModeName();
            }
            rows.add(new RowSpec(R.drawable.ic_tune, L10n.t(uiPrefs, "apps_system"), sysSummary,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_SYSTEM;
                    renderPage(1);
                }
            }));

            rows.add(new RowSpec(0, L10n.t(uiPrefs, "close"), L10n.t(uiPrefs, "return_home"),
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    close();
                }
            }));
        } else if (currentPage == PAGE_APPEARANCE) {
            headerTitle.setText(L10n.t(uiPrefs, "appearance_grid"));
            headerSub.setText(L10n.t(uiPrefs, "appearance_sub"));

            rows.add(new RowSpec(R.drawable.ic_arrow_back, L10n.t(uiPrefs, "back_main"), null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(0);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "home_layout"), uiPrefs.getHomeLayoutName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getHomeLayout(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setHomeLayout((uiPrefs.getHomeLayout() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "font_size"), uiPrefs.getFontSizeName(),
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getFontSizeIndex(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setFontSizeIndex((uiPrefs.getFontSizeIndex() + 1) % 4);
                    callbacks.onAppearanceChanged();
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "corner_shape"), uiPrefs.getCornerStyleName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getCornerStyle(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCornerStyle((uiPrefs.getCornerStyle() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "card_aspect"), uiPrefs.getCardAspectName(),
                    AccessoryType.SEGMENTS, false, 2, uiPrefs.getCardAspect(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCardAspect(uiPrefs.getCardAspect() == UiPreferences.ASPECT_RECT
                            ? UiPreferences.ASPECT_SQUARE : UiPreferences.ASPECT_RECT);
                    callbacks.onAppearanceChanged();
                    renderPage(4);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "card_surface"), uiPrefs.getCardSurfaceName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getCardSurface(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setCardSurface((uiPrefs.getCardSurface() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(5);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "fav_columns"), uiPrefs.getFavColumns() + " " + L10n.t(uiPrefs, "columns"),
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getFavColumns() - 4, new Runnable() {
                @Override
                public void run() {
                    int next = uiPrefs.getFavColumns() + 1;
                    if (next > 7) next = 4;
                    uiPrefs.setFavColumns(next);
                    callbacks.onAppearanceChanged();
                    renderPage(6);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "apps_columns"), uiPrefs.getDrawerColumns() + " " + L10n.t(uiPrefs, "columns"),
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getDrawerColumns() - 4, new Runnable() {
                @Override
                public void run() {
                    int next = uiPrefs.getDrawerColumns() + 1;
                    if (next > 7) next = 4;
                    uiPrefs.setDrawerColumns(next);
                    callbacks.onAppearanceChanged();
                    renderPage(7);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "app_labels"), uiPrefs.getLabelModeName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getLabelMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setLabelMode((uiPrefs.getLabelMode() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(8);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "focus_color"), null,
                    AccessoryType.SWATCHES, false, 4, uiPrefs.getAccentIndex(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setAccentIndex((uiPrefs.getAccentIndex() + 1) % 4);
                    callbacks.onAppearanceChanged();
                    renderPage(9);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "primary_title"), categoryManager.getPrimaryTitleModeName(),
                    AccessoryType.SEGMENTS, false, 3, categoryManager.getPrimaryTitleMode(), new Runnable() {
                @Override
                public void run() {
                    categoryManager.setPrimaryTitleMode((categoryManager.getPrimaryTitleMode() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(10);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "second_section"), categoryManager.getSecondSectionModeName(),
                    AccessoryType.SEGMENTS, false, 4, categoryManager.getSecondSectionMode(), new Runnable() {
                @Override
                public void run() {
                    categoryManager.setSecondSectionMode((categoryManager.getSecondSectionMode() + 1) % 4);
                    callbacks.onAppearanceChanged();
                    renderPage(11);
                }
            }));
            if (categoryManager.getSecondSectionMode() == CategoryManager.SECOND_SECTION_CUSTOM) {
                int customCount = categoryManager.getCustomGroupPackages().size();
                rows.add(new RowSpec(0, L10n.t(uiPrefs, "custom_group_apps"),
                        customCount > 0 ? (customCount + " " + L10n.t(uiPrefs, "apps")) : L10n.t(uiPrefs, "select"),
                        AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                    @Override
                    public void run() {
                        callbacks.onOpenCustomGroupPicker();
                    }
                }));
            }
            final int dimmerRowIdx = rows.size();
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "night_dimmer"), uiPrefs.getNightDimmerName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getNightDimmerMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setNightDimmerMode((uiPrefs.getNightDimmerMode() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(dimmerRowIdx);
                }
            }));
            final int soundRowIdx = rows.size();
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "focus_sound"), null,
                    AccessoryType.SWITCH, uiPrefs.isFocusSoundEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setFocusSoundEnabled(!uiPrefs.isFocusSoundEnabled());
                    callbacks.onAppearanceChanged();
                    renderPage(soundRowIdx);
                }
            }));
        } else if (currentPage == PAGE_WALLPAPER) {
            headerTitle.setText(L10n.t(uiPrefs, "wallpaper"));
            headerSub.setText(L10n.t(uiPrefs, "wallpaper_sub"));

            View backView = createControlRow(
                    new RowSpec(R.drawable.ic_arrow_back, L10n.t(uiPrefs, "back_main"), null,
                            AccessoryType.BACK, false, 0, 0, new Runnable() {
                        @Override
                        public void run() {
                            currentPage = PAGE_ROOT;
                            renderPage(1);
                        }
                    }), density);
            listContainer.addView(backView);

            View targetThumb = addWallpaperGallery(listContainer, density, focusedWallpaperThumbIdx);
            final int controlsBaseIdx = listContainer.getChildCount();

            rows.add(new RowSpec(0, L10n.t(uiPrefs, "live_shader"), uiPrefs.getLiveShaderModeName(),
                    AccessoryType.SEGMENTS, false, 5, uiPrefs.getLiveShaderMode(), new Runnable() {
                @Override
                public void run() {
                    int next = (uiPrefs.getLiveShaderMode() + 1) % 5;
                    uiPrefs.setLiveShaderMode(next);
                    if (next != LiveShaderWallpaperView.SHADER_OFF) {
                        uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
                    }
                    callbacks.onBackgroundChanged();
                    renderPage(controlsBaseIdx);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "dynamic_wp"), uiPrefs.getDynamicWallpaperModeName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getDynamicWallpaperMode(), new Runnable() {
                @Override
                public void run() {
                    int next = (uiPrefs.getDynamicWallpaperMode() + 1) % 3;
                    uiPrefs.setDynamicWallpaperMode(next);
                    if (next != DynamicWallpaperEngine.MODE_STATIC) {
                        uiPrefs.setLiveShaderMode(LiveShaderWallpaperView.SHADER_OFF);
                        uiPrefs.setCustomWallpaperEnabled(false);
                    }
                    callbacks.onBackgroundChanged();
                    renderPage(controlsBaseIdx + 1);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "pick_gallery"), "SAF",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setLiveShaderMode(LiveShaderWallpaperView.SHADER_OFF);
                    uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
                    WallpaperManagerHelper.openSystemImagePicker(activity);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "tv_usb_folders"), "Download / USB",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    WallpaperManagerHelper.showLocalImageBrowser(activity, uiPrefs, new Runnable() {
                        @Override
                        public void run() {
                            uiPrefs.setLiveShaderMode(LiveShaderWallpaperView.SHADER_OFF);
                            uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
                            callbacks.onBackgroundChanged();
                            renderPage(controlsBaseIdx + 3);
                        }
                    });
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "bg_scrim"), shortScrim,
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getScrimLevel(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setScrimLevel((uiPrefs.getScrimLevel() + 1) % 4);
                    callbacks.onBackgroundChanged();
                    renderPage(controlsBaseIdx + 4);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "ambient_aura"), null,
                    AccessoryType.SWITCH, uiPrefs.isAmbientAuraEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setAmbientAuraEnabled(!uiPrefs.isAmbientAuraEnabled());
                    callbacks.onBackgroundChanged();
                    renderPage(controlsBaseIdx + 5);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "drawer_bokeh"), null,
                    AccessoryType.SWITCH, uiPrefs.isDrawerBlurEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setDrawerBlurEnabled(!uiPrefs.isDrawerBlurEnabled());
                    callbacks.onBackgroundChanged();
                    renderPage(controlsBaseIdx + 6);
                }
            }));

            for (int i = 0; i < rows.size(); i++) {
                listContainer.addView(createControlRow(rows.get(i), density));
            }
            if (focusIndex == 1 && targetThumb != null) {
                targetThumb.requestFocus();
                final View ft = targetThumb;
                ft.post(new Runnable() {
                    @Override public void run() { ft.requestFocus(); }
                });
            } else if (listContainer.getChildCount() > 0) {
                int idx = Math.max(0, Math.min(listContainer.getChildCount() - 1, focusIndex));
                final View v = listContainer.getChildAt(idx);
                v.requestFocus();
                v.post(new Runnable() {
                    @Override public void run() { v.requestFocus(); }
                });
            }
            return;
        } else if (currentPage == PAGE_WIDGETS) {
            headerTitle.setText(L10n.t(uiPrefs, "widgets"));
            headerSub.setText(L10n.t(uiPrefs, "widgets_sub"));

            rows.add(new RowSpec(R.drawable.ic_arrow_back, L10n.t(uiPrefs, "back_main"), null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "clock_widget"), uiPrefs.getClockModeName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getClockMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setClockMode((uiPrefs.getClockMode() + 1) % 3);
                    callbacks.onWidgetsChanged();
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "clock_style"), uiPrefs.getClockStyleName(),
                    AccessoryType.SEGMENTS, false, 2, uiPrefs.getClockStyle(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setClockStyle(uiPrefs.getClockStyle() == UiPreferences.CLOCK_STYLE_LIGHT
                            ? UiPreferences.CLOCK_STYLE_EDITORIAL : UiPreferences.CLOCK_STYLE_LIGHT);
                    callbacks.onWidgetsChanged();
                    renderPage(2);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "weather_5d"), null,
                    AccessoryType.SWITCH, uiPrefs.isWeatherEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    boolean next = !uiPrefs.isWeatherEnabled();
                    uiPrefs.setWeatherEnabled(next);
                    if (next) {
                        WeatherWidgetHelper.ensureWeatherFresh(activity, uiPrefs, false, weatherCallback);
                    }
                    callbacks.onWidgetsChanged();
                    renderPage(3);
                }
            }));
            String locVal = uiPrefs.getWeatherCity().isEmpty()
                    ? L10n.t(uiPrefs, "auto") : uiPrefs.getWeatherCity();
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "weather_location"), locVal,
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    WeatherWidgetHelper.showLocationPicker(activity, uiPrefs, weatherCallback);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "ott_channels"), null,
                    AccessoryType.SWITCH, repository.isOttWidgetEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    repository.setOttWidgetEnabled(!repository.isOttWidgetEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(5);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "edit_ott"), "+ / -",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenOttPicker();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "sys_info_ram"), null,
                    AccessoryType.SWITCH, repository.isSysInfoWidgetEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    repository.setSysInfoWidgetEnabled(!repository.isSysInfoWidgetEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(7);
                }
            }));
            boolean hasAppWidget = repository.getSavedAppWidgetId() != -1;
            rows.add(new RowSpec(
                    0,
                    hasAppWidget ? L10n.t(uiPrefs, "remove_android_widget") : L10n.t(uiPrefs, "add_android_widget"),
                    hasAppWidget ? L10n.t(uiPrefs, "on") : L10n.t(uiPrefs, "select"),
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    if (repository.getSavedAppWidgetId() != -1) {
                        widgetContainer.removeCurrentWidget();
                        callbacks.onWidgetsChanged();
                        renderPage(8);
                    } else {
                        widgetContainer.showWidgetPicker();
                    }
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "temp_unit"), uiPrefs.getTempUnitLabel(),
                    AccessoryType.SEGMENTS, false, 2, uiPrefs.isFahrenheit() ? 1 : 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setFahrenheit(!uiPrefs.isFahrenheit());
                    callbacks.onWidgetsChanged();
                    renderPage(9);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "clock_format"), uiPrefs.getClockFormatLabel(),
                    AccessoryType.SEGMENTS, false, 2, uiPrefs.isClock12Hour() ? 1 : 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setClock12Hour(!uiPrefs.isClock12Hour());
                    callbacks.onWidgetsChanged();
                    renderPage(10);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "screensaver"), uiPrefs.getScreensaverTimeoutName(),
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getScreensaverTimeoutMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setScreensaverTimeoutMode((uiPrefs.getScreensaverTimeoutMode() + 1) % 4);
                    callbacks.onWidgetsChanged();
                    renderPage(11);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "screensaver_style"), uiPrefs.getScreensaverStyleName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getScreensaverStyle(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setScreensaverStyle((uiPrefs.getScreensaverStyle() + 1) % 3);
                    callbacks.onWidgetsChanged();
                    renderPage(12);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "launch_screensaver"), uiPrefs.getScreensaverStyleName(),
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    close();
                    callbacks.onLaunchScreensaver();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "media_bar"), null,
                    AccessoryType.SWITCH, uiPrefs.isMediaBarEnabled(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setMediaBarEnabled(!uiPrefs.isMediaBarEnabled());
                    callbacks.onWidgetsChanged();
                    renderPage(14);
                }
            }));
            int iptvCount = callbacks.getIptvChannelCount();
            String iptvVal = iptvCount > 0
                    ? (iptvCount + L10n.t(uiPrefs, "iptv_channels_suffix"))
                    : L10n.t(uiPrefs, "off");
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "iptv_title"), iptvVal,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenIptvSetup();
                }
            }));
        } else if (currentPage == PAGE_SYSTEM) {
            headerTitle.setText(L10n.t(uiPrefs, "apps_system"));
            headerSub.setText(L10n.t(uiPrefs, "apps_system_sub"));

            rows.add(new RowSpec(R.drawable.ic_arrow_back, L10n.t(uiPrefs, "back_main"), null,
                    AccessoryType.BACK, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    currentPage = PAGE_ROOT;
                    renderPage(3);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "show_hidden"), null,
                    AccessoryType.SWITCH, uiPrefs.isShowHiddenApps(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    boolean next = !uiPrefs.isShowHiddenApps();
                    uiPrefs.setShowHiddenApps(next);
                    callbacks.onShowHiddenAppsChanged(next);
                    if (next) {
                        Toast.makeText(
                                activity,
                                L10n.t(uiPrefs, "hidden_shown_toast"),
                                Toast.LENGTH_LONG).show();
                    }
                    renderPage(1);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "hidden_apps"),
                    hiddenCount > 0 ? (hiddenCount + L10n.t(uiPrefs, "hidden_count_suffix")) : L10n.t(uiPrefs, "off"),
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenHiddenApps();
                }
            }));
            long availRam = SystemStatusHelper.getAvailableRamMb(activity);
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "boost_ram"),
                    L10n.t(uiPrefs, "ram_free_prefix") + availRam + " MB",
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onBoostMemory();
                    renderPage(3);
                }
            }));
            boolean isDefHome = SystemStatusHelper.isDefaultHomeLauncher(activity);
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "default_launcher"), isDefHome ? L10n.t(uiPrefs, "on") : L10n.t(uiPrefs, "select"),
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    SystemStatusHelper.openDefaultHomeSettings(activity);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "backup_restore"), "JSON",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenBackupRestore();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "pin_lock"),
                    uiPrefs.isPinEnabled() ? L10n.t(uiPrefs, "pin_active_badge") : L10n.t(uiPrefs, "off"),
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onConfigurePinLock();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "reset_order"), "A–Z",
                    AccessoryType.PILL, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    repository.resetDrawerOrder();
                    callbacks.onAppearanceChanged();
                    Toast.makeText(activity, L10n.t(uiPrefs, "order_reset_toast"), Toast.LENGTH_SHORT).show();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "android_settings"), "Android",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    SystemStatusHelper.openSystemSettingsSafely(activity);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "language"),
                    L10n.getLanguageModeName(uiPrefs.getLanguageMode()),
                    AccessoryType.SEGMENTS, false, 4, uiPrefs.getLanguageMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setLanguageMode((uiPrefs.getLanguageMode() + 1) % 4);
                    callbacks.onLanguageChanged();
                    renderPage(9);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "perf_mode"), uiPrefs.getPerfModeName(),
                    AccessoryType.SEGMENTS, false, 3, uiPrefs.getPerfMode(), new Runnable() {
                @Override
                public void run() {
                    uiPrefs.setPerfMode((uiPrefs.getPerfMode() + 1) % 3);
                    callbacks.onAppearanceChanged();
                    renderPage(10);
                }
            }));
            String bootPkg = uiPrefs.getBootAutoApp();
            String bootLabel = bootPkg.isEmpty() ? L10n.t(uiPrefs, "off") : callbacks.getAppDisplayLabel(bootPkg);
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "boot_app"),
                    bootLabel,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenBootAppPicker();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "tv_inputs"), "HDMI / AV",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenTvInputs();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "manage_folders"), L10n.t(uiPrefs, "folders"),
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenFoldersManager();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "remote_shortcuts"), "R · G · Y · B",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenRemoteShortcuts();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "kids_mode"),
                    new ProfileManager(activity).isKidsMode() ? L10n.t(uiPrefs, "on") : L10n.t(uiPrefs, "off"),
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenKidsMode();
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "web_studio"), "Wi-Fi :8787",
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    close();
                    callbacks.onOpenWebStudio();
                }
            }));
            String appVerTag = "v" + UpdateChecker.getCurrentVersionName(activity);
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "perf_diagnostics"), appVerTag,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onOpenDiagnostics();
                }
            }));
            final int showOemRowIdx = rows.size();
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "show_oem_utilities"), null,
                    AccessoryType.SWITCH, uiPrefs.isShowOemUtilities(), 0, 0, new Runnable() {
                @Override
                public void run() {
                    boolean next = !uiPrefs.isShowOemUtilities();
                    uiPrefs.setShowOemUtilities(next);
                    callbacks.onShowOemUtilitiesChanged(next);
                    renderPage(showOemRowIdx);
                }
            }));
            rows.add(new RowSpec(0, L10n.t(uiPrefs, "check_updates"), appVerTag,
                    AccessoryType.CHEVRON, false, 0, 0, new Runnable() {
                @Override
                public void run() {
                    callbacks.onCheckForUpdates();
                }
            }));
        }

        View targetFocus = null;
        for (int i = 0; i < rows.size(); i++) {
            View rowView = (currentPage == PAGE_ROOT)
                    ? createRootCategoryRow(rows.get(i), density)
                    : createControlRow(rows.get(i), density);
            rowView.setTag(Integer.valueOf(i));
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

    private View addWallpaperGallery(LinearLayout parent, float density, int desiredFocusThumbIdx) {
        int activeIdx = uiPrefs.isCustomWallpaperEnabled() ? -1 : repository.getThemeIndex();
        int gap = Math.round(8 * density);
        int innerW = drawerWidthPx - Math.round(40 * density);
        int cardW = (innerW - gap) / 2;
        int cardH = Math.round(cardW * 0.44f);
        final int radius = Math.round(9 * density);

        String[] shortLabels = new String[WallpaperManagerHelper.WALLPAPER_RES.length];
        for (int i = 0; i < shortLabels.length; i++) {
            shortLabels[i] = WallpaperManagerHelper.getThemeName(uiPrefs, i);
        }

        View firstCard = null;
        View targetCard = null;
        LinearLayout currentRow = null;
        int count = WallpaperManagerHelper.WALLPAPER_RES.length;

        for (int i = 0; i < count; i++) {
            if (i % 2 == 0) {
                currentRow = new LinearLayout(activity);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = Math.round(6 * density);
                currentRow.setLayoutParams(rp);
                parent.addView(currentRow);
            }

            final int themeIdx = i;
            final boolean isSelected = (themeIdx == activeIdx);
            boolean spanFullRow = (i == count - 1) && (i % 2 == 0);

            final FrameLayout thumbTile = new FrameLayout(activity);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    spanFullRow ? ViewGroup.LayoutParams.MATCH_PARENT : cardW,
                    spanFullRow ? Math.round(cardH * 0.78f) : cardH);
            if (!spanFullRow && i % 2 == 0) tp.rightMargin = gap;
            thumbTile.setLayoutParams(tp);
            thumbTile.setFocusable(true);
            thumbTile.setFocusableInTouchMode(false);
            thumbTile.setClickable(true);
            thumbTile.setDefaultFocusHighlightEnabled(false);
            thumbTile.setClipToOutline(true);
            thumbTile.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });

            int resId = WallpaperManagerHelper.WALLPAPER_RES[i];
            if (resId != 0) {
                ImageView iv = new ImageView(activity);
                iv.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                Bitmap thumbBmp = wallpaperThumbCache.get(resId);
                if (thumbBmp == null || thumbBmp.isRecycled()) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 8;
                    thumbBmp = BitmapFactory.decodeResource(activity.getResources(), resId, opts);
                    if (thumbBmp != null) {
                        wallpaperThumbCache.put(resId, thumbBmp);
                    }
                }
                iv.setImageBitmap(thumbBmp);
                thumbTile.addView(iv);
            } else {
                View solidPreview = new View(activity);
                solidPreview.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                solidPreview.setBackground(new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        WallpaperManagerHelper.SOLID_THEMES[i]));
                thumbTile.addView(solidPreview);
            }

            View labelGrad = new View(activity);
            labelGrad.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            labelGrad.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, 0x18000000, 0xB006090F}));
            thumbTile.addView(labelGrad);

            TextView nameTv = new TextView(activity);
            FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.START);
            np.setMargins(Math.round(8 * density), 0, Math.round(8 * density), Math.round(5 * density));
            nameTv.setLayoutParams(np);
            nameTv.setText((isSelected ? "✓  " : "") + shortLabels[i]);
            nameTv.setTextColor(isSelected ? 0xFFF8FAFC : 0xFFD0D8E6);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(10.8f, 1.14f));
            nameTv.setTypeface(isSelected ? UiFonts.MEDIUM : UiFonts.REGULAR);
            nameTv.setMaxLines(1);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            thumbTile.addView(nameTv);

            final View borderView = new View(activity);
            borderView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            final GradientDrawable normalBorder = new GradientDrawable();
            normalBorder.setCornerRadius(radius);
            normalBorder.setColor(Color.TRANSPARENT);
            normalBorder.setStroke(
                    Math.round((isSelected ? 2f : 1f) * density),
                    isSelected ? 0xFF34D399 : 0x26FFFFFF);

            final GradientDrawable focusBorder = new GradientDrawable();
            focusBorder.setCornerRadius(radius);
            focusBorder.setColor(Color.TRANSPARENT);
            focusBorder.setStroke(Math.round(2.5f * density), 0xFFF8FAFC);

            borderView.setBackground(normalBorder);
            thumbTile.addView(borderView);

            thumbTile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        focusedWallpaperThumbIdx = themeIdx;
                    }
                    borderView.setBackground(hasFocus ? focusBorder : normalBorder);
                    v.animate().scaleX(hasFocus ? 1.04f : 1f).scaleY(hasFocus ? 1.04f : 1f)
                            .setDuration(120).start();
                }
            });

            thumbTile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    focusedWallpaperThumbIdx = themeIdx;
                    uiPrefs.setCustomWallpaperEnabled(false);
                    uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
                    uiPrefs.setLiveShaderMode(LiveShaderWallpaperView.SHADER_OFF);
                    repository.setThemeIndex(themeIdx);
                    callbacks.onBackgroundChanged();
                    renderPage(1);
                }
            });

            if (firstCard == null) firstCard = thumbTile;
            if (i == desiredFocusThumbIdx) targetCard = thumbTile;
            currentRow.addView(thumbTile);
        }
        return targetCard != null ? targetCard : firstCard;
    }

    private View createRootCategoryRow(final RowSpec spec, final float density) {
        final LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = Math.round(7 * density);
        row.setLayoutParams(rp);
        row.setPadding(
                Math.round(12 * density), Math.round(10 * density),
                Math.round(12 * density), Math.round(10 * density));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        row.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x10FFFFFF);
        normalBg.setCornerRadius(Math.round(12 * density));
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x14FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(12 * density));

        row.setBackground(normalBg);

        final FrameLayout iconBadge;
        final ImageView iconIv;
        final GradientDrawable iconNormalBg = new GradientDrawable();
        final GradientDrawable iconFocusBg = new GradientDrawable();
        if (spec.iconRes != 0) {
            int badgeSize = Math.round(34 * density);
            iconBadge = new FrameLayout(activity);
            iconBadge.setLayoutParams(new LinearLayout.LayoutParams(badgeSize, badgeSize));
            iconNormalBg.setColor(0x1EFFFFFF);
            iconNormalBg.setCornerRadius(Math.round(9 * density));
            iconNormalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x28FFFFFF);
            iconFocusBg.setColor(0x160B0E14);
            iconFocusBg.setCornerRadius(Math.round(9 * density));
            iconFocusBg.setStroke(Math.max(1, Math.round(1 * density)), 0x220B0E14);
            iconBadge.setBackground(iconNormalBg);

            iconIv = new ImageView(activity);
            int iconSz = Math.round(18 * density);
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
        tp.leftMargin = spec.iconRes != 0 ? Math.round(12 * density) : Math.round(4 * density);
        tp.rightMargin = Math.round(6 * density);
        textCol.setLayoutParams(tp);

        final TextView titleTv = new TextView(activity);
        titleTv.setText(spec.title);
        titleTv.setTextColor(0xFFF1F5F9);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14.5f, 1.15f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(titleTv);

        final TextView subTv;
        if (spec.subtitleOrValue != null) {
            subTv = new TextView(activity);
            subTv.setText(spec.subtitleOrValue);
            subTv.setTextColor(0xFF9BAAC0);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.15f));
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
            chevronIv.setColorFilter(0xFF8E9BB0);
            row.addView(chevronIv);
        } else {
            chevronIv = null;
        }

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && v.getTag() instanceof Integer) {
                    lastFocusIndex = (Integer) v.getTag();
                }
                row.setBackground(hasFocus ? focusBg : normalBg);
                titleTv.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFF1F5F9);
                if (subTv != null) subTv.setTextColor(hasFocus ? 0xFF475569 : 0xFF9BAAC0);
                if (iconBadge != null) iconBadge.setBackground(hasFocus ? iconFocusBg : iconNormalBg);
                if (iconIv != null) iconIv.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFFE2E8F0);
                if (chevronIv != null) chevronIv.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFF8E9BB0);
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
                Math.round(12 * density), Math.round(7.5f * density),
                Math.round(12 * density), Math.round(7.5f * density));
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        row.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x0EFFFFFF);
        normalBg.setCornerRadius(Math.round(10 * density));

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(10 * density));

        row.setBackground(normalBg);

        final ImageView backIcon;
        if (spec.accessory == AccessoryType.BACK && spec.iconRes != 0) {
            backIcon = new ImageView(activity);
            int sz = Math.round(15 * density);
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
        titleTv.setTextColor(spec.accessory == AccessoryType.BACK ? 0xFFA6B2C4 : 0xFFEAF0FA);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13.2f, 1.14f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(titleTv);

        final List<FocusReactive> reactiveParts = new ArrayList<>();

        if (spec.accessory == AccessoryType.SWITCH) {
            final FrameLayout track = new FrameLayout(activity);
            int tw = Math.round(38 * density);
            int th = Math.round(21 * density);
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
            int thumbSz = Math.round(15 * density);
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
                        active ? Color.WHITE : 0x55000000);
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
            LinearLayout rightRow = new LinearLayout(activity);
            rightRow.setOrientation(LinearLayout.HORIZONTAL);
            rightRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rcp.leftMargin = Math.round(6 * density);
            rightRow.setLayoutParams(rcp);

            if (spec.accessory == AccessoryType.SEGMENTS && spec.stepCount > 1) {
                LinearLayout dots = new LinearLayout(activity);
                dots.setOrientation(LinearLayout.HORIZONTAL);
                dots.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dp.rightMargin = Math.round(7 * density);
                dots.setLayoutParams(dp);
                for (int s = 0; s < spec.stepCount; s++) {
                    final boolean active = (s == spec.activeStep);
                    View seg = new View(activity);
                    LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(
                            Math.round((active ? 11 : 5) * density),
                            Math.max(2, Math.round(3 * density)));
                    sp2.leftMargin = Math.round(2.5f * density);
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
                rightRow.addView(dots);
            }

            final TextView pill = new TextView(activity);
            pill.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            pill.setText(spec.subtitleOrValue);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.2f, 1.14f));
            pill.setTextColor(0xFFEAF0FA);
            pill.setTypeface(UiFonts.MEDIUM);
            pill.setPadding(Math.round(9 * density), Math.round(3 * density),
                    Math.round(9 * density), Math.round(3 * density));
            pill.setMaxLines(1);
            pill.setEllipsize(TextUtils.TruncateAt.END);
            final GradientDrawable pillNormal = new GradientDrawable();
            pillNormal.setColor(0x20FFFFFF);
            pillNormal.setCornerRadius(Math.round(8 * density));
            final GradientDrawable pillFocus = new GradientDrawable();
            pillFocus.setColor(0x160B0E14);
            pillFocus.setCornerRadius(Math.round(8 * density));
            pill.setBackground(pillNormal);
            rightRow.addView(pill);

            row.addView(rightRow);
            reactiveParts.add(new FocusReactive() {
                @Override
                public void apply(boolean hasFocus) {
                    pill.setBackground(hasFocus ? pillFocus : pillNormal);
                    pill.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFEAF0FA);
                }
            });
        } else if (spec.accessory == AccessoryType.CHEVRON) {
            if (spec.subtitleOrValue != null) {
                final TextView sub = new TextView(activity);
                sub.setText(spec.subtitleOrValue);
                sub.setTextColor(0xFF9BAAC0);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.2f, 1.14f));
                sub.setPadding(Math.round(8 * density), 0, Math.round(4 * density), 0);
                row.addView(sub);
                reactiveParts.add(new FocusReactive() {
                    @Override
                    public void apply(boolean hasFocus) {
                        sub.setTextColor(hasFocus ? 0xFF475569 : 0xFF9BAAC0);
                    }
                });
            }
            final ImageView chev = new ImageView(activity);
            int cs = Math.round(16 * density);
            chev.setLayoutParams(new LinearLayout.LayoutParams(cs, cs));
            chev.setImageResource(R.drawable.ic_chevron_right);
            chev.setColorFilter(0xFF8E9BB0);
            row.addView(chev);
            reactiveParts.add(new FocusReactive() {
                @Override
                public void apply(boolean hasFocus) {
                    chev.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFF8E9BB0);
                }
            });
        }

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && v.getTag() instanceof Integer) {
                    lastFocusIndex = (Integer) v.getTag();
                }
                row.setBackground(hasFocus ? focusBg : normalBg);
                titleTv.setTextColor(hasFocus
                        ? 0xFF0B0E14
                        : (spec.accessory == AccessoryType.BACK ? 0xFFA6B2C4 : 0xFFEAF0FA));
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
