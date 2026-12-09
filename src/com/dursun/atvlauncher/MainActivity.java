package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity implements CardViewFactory.CardCallbacks, OttWidgetFactory.OttCallbacks {

    private static final long DOUBLE_HOME_WINDOW_MS = 1200L;
    private static final DecelerateInterpolator STAGE_INTERPOLATOR = new DecelerateInterpolator(1.8f);

    // Built-in high-resolution TV wallpapers + minimal dark modes
    private static final int[] WALLPAPER_RES = {
            R.drawable.wp_mountains,
            R.drawable.wp_ocean,
            R.drawable.wp_forest,
            R.drawable.wp_waves,
            0, // Obsidyen (Koyu Grafit)
            0  // Saf Siyah (OLED)
    };

    private static final int[][] SOLID_THEMES = {
            null,
            null,
            null,
            null,
            {0xFF1A1C22, 0xFF111317, 0xFF0A0B0E},
            {0xFF000000, 0xFF060606, 0xFF000000}
    };

    private static final String[] THEME_NAMES = {
            "Dağ Manzarası (Alacakaranlık)",
            "Okyanus Kıyısı (Gün Batımı)",
            "Sisli Orman",
            "Koyu Mimari Dalgalar",
            "Obsidyen (Düz Koyu)",
            "Saf Siyah (OLED)"
    };

    private AppRepository repository;
    private AppWidgetContainer widgetContainer;
    private FrameLayout rootFrame;
    private ImageView wallpaperView;
    private View wallpaperScrim;
    private LinearLayout foregroundLayout;
    private LinearLayout widgetAreaContainer;
    private LinearLayout homeDockContainer;
    private LinearLayout allAppsContainer;
    private ScrollView allAppsScrollView;
    private View homeSpacer;
    private ImageView netIconView;
    private ImageView appsToggleIcon;
    private View appsToggleBtn;
    private View firstHomeFocusTarget;
    private View firstDrawerFocusTarget;

    private boolean isAllAppsOpen = false;
    private long lastHomeIntentMs = 0L;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repository = new AppRepository(this);
        widgetContainer = new AppWidgetContainer(this, repository);
        buildUi();
        reloadWidgets();
        reloadApps();
        setStage(false, false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (widgetContainer != null) {
            widgetContainer.startListening();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (widgetContainer != null) {
            widgetContainer.stopListening();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (widgetContainer != null && widgetContainer.handleActivityResult(requestCode, resultCode, data)) {
            reloadWidgets();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        if (intent != null && intent.getBooleanExtra("open_all_apps", false)) {
            setStage(true, false);
            return;
        }

        if (intent != null && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.hasCategory(Intent.CATEGORY_HOME)) {
            long now = SystemClock.uptimeMillis();
            if (isAllAppsOpen) {
                setStage(false, true);
                lastHomeIntentMs = 0L;
            } else if (now - lastHomeIntentMs <= DOUBLE_HOME_WINDOW_MS) {
                setStage(true, true);
                lastHomeIntentMs = 0L;
            } else {
                lastHomeIntentMs = now;
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateNetworkStatus();
        applyBackground();
        reloadWidgets();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        registerReceiver(packageReceiver, filter);
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(packageReceiver);
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (AssistantHelper.isAssistantKey(keyCode)) {
            AssistantHelper.launchAssistant(this);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (isAllAppsOpen) {
            setStage(false, true);
            return;
        }
        if (firstHomeFocusTarget != null) {
            firstHomeFocusTarget.requestFocus();
        }
    }

    private void setStage(boolean openAllApps, boolean animate) {
        isAllAppsOpen = openAllApps;
        float density = getResources().getDisplayMetrics().density;

        if (openAllApps) {
            homeSpacer.setVisibility(View.GONE);
            widgetAreaContainer.setVisibility(View.GONE);
            homeDockContainer.setVisibility(View.GONE);
            allAppsScrollView.setVisibility(View.VISIBLE);
            allAppsScrollView.scrollTo(0, 0);
            if (appsToggleIcon != null) {
                appsToggleIcon.setImageResource(R.drawable.ic_home);
            }
            if (animate) {
                allAppsScrollView.setAlpha(0f);
                allAppsScrollView.setTranslationY(18 * density);
                allAppsScrollView.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(180)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            }
            if (firstDrawerFocusTarget != null) {
                firstDrawerFocusTarget.requestFocus();
            }
        } else {
            allAppsScrollView.setVisibility(View.GONE);
            homeSpacer.setVisibility(View.VISIBLE);
            widgetAreaContainer.setVisibility(View.VISIBLE);
            homeDockContainer.setVisibility(View.VISIBLE);
            if (appsToggleIcon != null) {
                appsToggleIcon.setImageResource(R.drawable.ic_apps);
            }
            if (animate) {
                homeDockContainer.setAlpha(0f);
                homeDockContainer.setTranslationY(14 * density);
                homeDockContainer.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(180)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            }
            if (firstHomeFocusTarget != null) {
                firstHomeFocusTarget.requestFocus();
            }
        }
    }

    private void buildUi() {
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(44 * density);
        int padTop = Math.round(26 * density);

        rootFrame = new FrameLayout(this);
        rootFrame.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Optional local wallpaper layer
        wallpaperView = new ImageView(this);
        wallpaperView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaperView.setVisibility(View.GONE);
        rootFrame.addView(wallpaperView);

        // Subtle dark scrim for text & icon legibility over wallpapers
        wallpaperScrim = new View(this);
        wallpaperScrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        wallpaperScrim.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x55000000, 0x18000000, 0xB8000000}));
        wallpaperScrim.setVisibility(View.GONE);
        rootFrame.addView(wallpaperScrim);

        // Main foreground layout
        foregroundLayout = new LinearLayout(this);
        foregroundLayout.setOrientation(LinearLayout.VERTICAL);
        foregroundLayout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        foregroundLayout.setClipChildren(false);
        foregroundLayout.setClipToPadding(false);

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(padH, padTop, padH, Math.round(10 * density));
        topBar.setClipChildren(false);
        topBar.setClipToPadding(false);

        LinearLayout leftActions = new LinearLayout(this);
        leftActions.setOrientation(LinearLayout.HORIZONTAL);
        leftActions.setGravity(Gravity.CENTER_VERTICAL);
        leftActions.setClipChildren(false);
        leftActions.setClipToPadding(false);
        leftActions.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View micBtn = createCircleIconButton(R.drawable.ic_mic, density, null);
        micBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AssistantHelper.launchAssistant(MainActivity.this);
            }
        });
        leftActions.addView(micBtn);

        ImageView[] toggleIconHolder = new ImageView[1];
        appsToggleBtn = createCircleIconButton(R.drawable.ic_apps, density, toggleIconHolder);
        appsToggleIcon = toggleIconHolder[0];
        ((LinearLayout.LayoutParams) appsToggleBtn.getLayoutParams()).leftMargin = Math.round(14 * density);
        appsToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setStage(!isAllAppsOpen, true);
            }
        });
        leftActions.addView(appsToggleBtn);

        View settingsBtn = createCircleIconButton(R.drawable.ic_settings, density, null);
        ((LinearLayout.LayoutParams) settingsBtn.getLayoutParams()).leftMargin = Math.round(14 * density);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openLauncherSettings();
            }
        });
        leftActions.addView(settingsBtn);

        topBar.addView(leftActions);

        // Right status icon + refined light clock & date
        LinearLayout rightInfo = new LinearLayout(this);
        rightInfo.setOrientation(LinearLayout.HORIZONTAL);
        rightInfo.setGravity(Gravity.CENTER_VERTICAL);

        netIconView = new ImageView(this);
        int netSize = Math.round(20 * density);
        LinearLayout.LayoutParams netParams = new LinearLayout.LayoutParams(netSize, netSize);
        netParams.rightMargin = Math.round(18 * density);
        netIconView.setLayoutParams(netParams);
        netIconView.setAlpha(0.75f);
        rightInfo.addView(netIconView);

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setGravity(Gravity.END);

        TextClock timeClock = new TextClock(this);
        timeClock.setFormat12Hour("HH:mm");
        timeClock.setFormat24Hour("HH:mm");
        timeClock.setTextColor(0xFFF4F4F5);
        timeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        timeClock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        timeClock.setIncludeFontPadding(false);
        timeClock.setShadowLayer(6f, 0f, 2f, 0x99000000);
        clockBox.addView(timeClock);

        TextClock dateClock = new TextClock(this);
        dateClock.setFormat12Hour("d MMMM EEEE");
        dateClock.setFormat24Hour("d MMMM EEEE");
        dateClock.setTextColor(0xFFA1A1AA);
        dateClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        dateClock.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        clockBox.addView(dateClock);

        rightInfo.addView(clockBox);
        topBar.addView(rightInfo);

        foregroundLayout.addView(topBar);

        // Stage 1 Spacer
        homeSpacer = new View(this);
        homeSpacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        foregroundLayout.addView(homeSpacer);

        // Stage 1 Widget Area (TV Channels, AppWidgetHost, System Info)
        widgetAreaContainer = new LinearLayout(this);
        widgetAreaContainer.setOrientation(LinearLayout.VERTICAL);
        widgetAreaContainer.setPadding(padH, Math.round(4 * density), padH, Math.round(6 * density));
        widgetAreaContainer.setClipChildren(false);
        widgetAreaContainer.setClipToPadding(false);
        foregroundLayout.addView(widgetAreaContainer);

        // Stage 1 Bottom Favorites Dock (6 columns)
        homeDockContainer = new LinearLayout(this);
        homeDockContainer.setOrientation(LinearLayout.VERTICAL);
        homeDockContainer.setPadding(padH, Math.round(8 * density), padH, Math.round(26 * density));
        homeDockContainer.setClipChildren(false);
        homeDockContainer.setClipToPadding(false);
        foregroundLayout.addView(homeDockContainer);

        // Stage 2 All Apps Grid
        allAppsScrollView = new ScrollView(this);
        allAppsScrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        allAppsScrollView.setVerticalScrollBarEnabled(false);
        allAppsScrollView.setClipChildren(false);
        allAppsScrollView.setClipToPadding(false);
        allAppsScrollView.setVisibility(View.GONE);

        allAppsContainer = new LinearLayout(this);
        allAppsContainer.setOrientation(LinearLayout.VERTICAL);
        allAppsContainer.setPadding(padH, Math.round(8 * density), padH, Math.round(36 * density));
        allAppsContainer.setClipChildren(false);
        allAppsContainer.setClipToPadding(false);

        allAppsScrollView.addView(allAppsContainer);
        foregroundLayout.addView(allAppsScrollView);

        rootFrame.addView(foregroundLayout);
        setContentView(rootFrame);

        applyBackground();
        updateNetworkStatus();
    }

    private View createCircleIconButton(int drawableRes, final float density, ImageView[] iconOut) {
        int size = Math.round(42 * density);
        int iconSize = Math.round(20 * density);

        final FrameLayout btn = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        btn.setLayoutParams(lp);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setShape(GradientDrawable.OVAL);
        normalBg.setColor(0x1EFFFFFF);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x22FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setShape(GradientDrawable.OVAL);
        focusBg.setColor(0xFFF4F4F5);
        focusBg.setStroke(Math.round(2 * density), 0xFFFFFFFF);

        btn.setBackground(normalBg);

        final ImageView icon = new ImageView(this);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER);
        icon.setLayoutParams(ip);
        icon.setImageResource(drawableRes);
        icon.setColorFilter(0xFFE4E4E7);
        btn.addView(icon);

        if (iconOut != null && iconOut.length > 0) {
            iconOut[0] = icon;
        }

        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(hasFocus ? focusBg : normalBg);
                icon.setColorFilter(hasFocus ? 0xFF09090B : 0xFFE4E4E7);
                v.animate()
                        .scaleX(hasFocus ? 1.12f : 1f)
                        .scaleY(hasFocus ? 1.12f : 1f)
                        .setDuration(120)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            }
        });

        return btn;
    }

    private void applyBackground() {
        // Check for optional custom wallpaper at /sdcard/Download/wallpaper.jpg or .png
        File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File customJpg = new File(dlDir, "wallpaper.jpg");
        File customPng = new File(dlDir, "wallpaper.png");
        File chosen = customJpg.exists() ? customJpg : (customPng.exists() ? customPng : null);

        if (chosen != null && chosen.canRead()) {
            try {
                Bitmap bmp = BitmapFactory.decodeFile(chosen.getAbsolutePath());
                if (bmp != null) {
                    wallpaperView.setImageBitmap(bmp);
                    wallpaperView.setVisibility(View.VISIBLE);
                    wallpaperScrim.setVisibility(View.VISIBLE);
                    return;
                }
            } catch (Exception ignored) {}
        }

        int idx = repository.getThemeIndex();
        if (idx < 0 || idx >= THEME_NAMES.length) idx = 0;

        if (WALLPAPER_RES[idx] != 0) {
            wallpaperView.setImageResource(WALLPAPER_RES[idx]);
            wallpaperView.setVisibility(View.VISIBLE);
            wallpaperScrim.setVisibility(View.VISIBLE);
            rootFrame.setBackgroundColor(0xFF0A0B0E);
        } else {
            wallpaperView.setVisibility(View.GONE);
            wallpaperScrim.setVisibility(View.GONE);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    SOLID_THEMES[idx]);
            rootFrame.setBackground(bg);
        }
    }

    private void updateNetworkStatus() {
        if (netIconView == null) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                if (caps != null) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        netIconView.setImageResource(R.drawable.ic_ethernet);
                        netIconView.setColorFilter(0xFFE4E4E7);
                        return;
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        netIconView.setImageResource(R.drawable.ic_wifi);
                        netIconView.setColorFilter(0xFFE4E4E7);
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}
        netIconView.setImageResource(R.drawable.ic_offline);
        netIconView.setColorFilter(0xFFEF4444);
    }

    private Map<String, AppItem> cachedAppsMap;

    private void reloadWidgets() {
        if (widgetAreaContainer == null) return;
        widgetAreaContainer.removeAllViews();
        float density = getResources().getDisplayMetrics().density;

        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap();
        }

        if (repository.isSysInfoWidgetEnabled()) {
            widgetAreaContainer.addView(TvChannelWidgetHelper.buildSystemStatusWidget(this, density));
        }

        if (widgetContainer != null) {
            View hosted = widgetContainer.buildHostedWidgetView(density);
            if (hosted != null) {
                widgetAreaContainer.addView(hosted);
            }
        }

        if (repository.isOttWidgetEnabled()) {
            List<AppItem> ottApps = repository.getOttChannelApps(cachedAppsMap);
            List<TvChannelWidgetHelper.ChannelItem> liveCh = TvChannelWidgetHelper.loadOnlyLiveTvChannels(this, 8);
            View ottWidget = OttWidgetFactory.buildOttWidget(this, ottApps, liveCh, density, this);
            if (ottWidget != null) {
                widgetAreaContainer.addView(ottWidget);
            }
        }
    }

    private void reloadApps() {
        if (homeDockContainer == null || allAppsContainer == null) return;
        homeDockContainer.removeAllViews();
        allAppsContainer.removeAllViews();
        firstHomeFocusTarget = null;
        firstDrawerFocusTarget = null;

        cachedAppsMap = repository.loadAllAppsMap();
        Map<String, AppItem> allMap = cachedAppsMap;
        reloadWidgets();
        List<AppItem> favorites = repository.getFavorites(allMap);
        List<AppItem> allApps = repository.getVisibleApps(allMap);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        int horizontalPadding = Math.round(88 * density);
        int usableWidth = dm.widthPixels - horizontalPadding;
        int totalMarginPerCard = Math.round(14 * density);

        // Stage 1: Bottom 6-column Favorites Dock
        int homeCols = 6;
        int homeTileW = (usableWidth / homeCols) - totalMarginPerCard;
        int homeTileH = Math.round(homeTileW * 0.62f);

        addSectionHeader(homeDockContainer, "Favoriler", null, density);
        if (favorites.isEmpty()) {
            TextView emptyHint = new TextView(this);
            emptyHint.setText("Henüz favori eklenmedi. Tüm Uygulamalar'da bir ikona uzun basıp ekleyebilirsiniz.");
            emptyHint.setTextColor(0xFF9CA3AF);
            emptyHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            emptyHint.setPadding(Math.round(7 * density), Math.round(8 * density), 0, Math.round(8 * density));
            homeDockContainer.addView(emptyHint);
            firstHomeFocusTarget = appsToggleBtn;
        } else {
            firstHomeFocusTarget = addAppRows(homeDockContainer, favorites, homeCols, homeTileW, homeTileH, density);
        }

        // Stage 2: Full All-Apps Grid
        int drawerCols = repository.getColumns();
        int drawerTileW = (usableWidth / drawerCols) - totalMarginPerCard;
        int drawerTileH = Math.round(drawerTileW * 0.62f);

        addSectionHeader(allAppsContainer, "Uygulamalar", String.valueOf(allApps.size()), density);
        firstDrawerFocusTarget = addAppRows(allAppsContainer, allApps, drawerCols, drawerTileW, drawerTileH, density);

        if (isAllAppsOpen && firstDrawerFocusTarget != null) {
            firstDrawerFocusTarget.requestFocus();
        } else if (!isAllAppsOpen && firstHomeFocusTarget != null) {
            firstHomeFocusTarget.requestFocus();
        }
    }

    private void addSectionHeader(LinearLayout parent, String title, String badgeText, float density) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Math.round(4 * density);
        rp.bottomMargin = Math.round(10 * density);
        rp.leftMargin = Math.round(7 * density);
        row.setLayoutParams(rp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(0xFFE4E4E7);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        row.addView(tv);

        if (badgeText != null) {
            TextView badge = new TextView(this);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.leftMargin = Math.round(10 * density);
            badge.setLayoutParams(bp);
            badge.setText(badgeText);
            badge.setTextColor(0xFFA1A1AA);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            badge.setPadding(
                    Math.round(8 * density),
                    Math.round(2 * density),
                    Math.round(8 * density),
                    Math.round(2 * density));
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(0x1FFFFFFF);
            badgeBg.setCornerRadius(Math.round(10 * density));
            badge.setBackground(badgeBg);
            row.addView(badge);
        }

        parent.addView(row);
    }

    private View addAppRows(
            LinearLayout parent,
            List<AppItem> items,
            int cols,
            int tileWidth,
            int tileHeight,
            float density) {

        View firstCard = null;
        LinearLayout currentRow = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % cols == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setClipChildren(false);
                currentRow.setClipToPadding(false);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = Math.round(6 * density);
                currentRow.setLayoutParams(rp);
                parent.addView(currentRow);
            }
            View card = CardViewFactory.createCard(this, items.get(i), tileWidth, tileHeight, this);
            if (firstCard == null) {
                firstCard = card;
            }
            currentRow.addView(card);
        }
        return firstCard;
    }

    @Override
    public void onAppClick(AppItem item) {
        try {
            startActivity(item.launchIntent);
        } catch (Exception e) {
            Toast.makeText(this, item.label + " açılamadı", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onAppOptions(final AppItem item) {
        List<String> options = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        if (item.isFavorite) {
            options.add("Favorilerden Çıkar");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.toggleFavorite(item.packageName);
                    reloadApps();
                }
            });
            options.add("Favorilerde Sola Taşı");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.moveFavorite(item.packageName, -1);
                    reloadApps();
                }
            });
            options.add("Favorilerde Sağa Taşı");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.moveFavorite(item.packageName, 1);
                    reloadApps();
                }
            });
        } else {
            options.add("Favorilere Ekle");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.toggleFavorite(item.packageName);
                    reloadApps();
                }
            });
        }

        options.add("Ana Ekrandan Gizle");
        actions.add(new Runnable() {
            @Override
            public void run() {
                repository.hidePackage(item.packageName);
                reloadApps();
            }
        });

        options.add("Uygulama Bilgisi");
        actions.add(new Runnable() {
            @Override
            public void run() {
                Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                info.setData(Uri.parse("package:" + item.packageName));
                startActivity(info);
            }
        });

        options.add("Kaldır");
        actions.add(new Runnable() {
            @Override
            public void run() {
                Intent del = new Intent(Intent.ACTION_DELETE);
                del.setData(Uri.parse("package:" + item.packageName));
                startActivity(del);
            }
        });

        TvDialogHelper.showListDialog(
                this,
                item.label,
                item.packageName,
                options,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        actions.get(index).run();
                    }
                });
    }

    private void openLauncherSettings() {
        List<String> items = Arrays.asList(
                "Widget Yönetimi (TV Kanalları / Android Widget)",
                "Uygulamalar Sütun Sayısı: " + repository.getColumns() + " (4 / 5 / 6)",
                "Arka Plan: " + THEME_NAMES[repository.getThemeIndex() % THEME_NAMES.length],
                "Gizlenen Uygulamaları Yönet",
                "TV Sistem Ayarlarını Aç"
        );

        TvDialogHelper.showListDialog(
                this,
                "Android Tv Launcher",
                "Görünüm ve sistem ayarları",
                items,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            openWidgetSettings();
                        } else if (which == 1) {
                            int next = repository.getColumns() + 1;
                            if (next > 6) next = 4;
                            repository.setColumns(next);
                            reloadApps();
                        } else if (which == 2) {
                            openBackgroundPicker();
                        } else if (which == 3) {
                            showHiddenAppsDialog();
                        } else if (which == 4) {
                            try {
                                startActivity(new Intent(Settings.ACTION_SETTINGS));
                            } catch (Exception ignored) {}
                        }
                    }
                });
    }

    private void openBackgroundPicker() {
        List<String> list = new ArrayList<>();
        int current = repository.getThemeIndex() % THEME_NAMES.length;
        for (int i = 0; i < THEME_NAMES.length; i++) {
            list.add((i == current ? "✓  " : "") + THEME_NAMES[i]);
        }
        TvDialogHelper.showListDialog(
                this,
                "Arka Plan Seç",
                "Dahili 1080p duvar kağıtları ve koyu temalar",
                list,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        repository.setThemeIndex(index);
                        applyBackground();
                    }
                });
    }

    @Override
    public void onOttAppClick(AppItem item) {
        onAppClick(item);
    }

    @Override
    public void onOttAppOptions(final AppItem item) {
        List<String> options = Arrays.asList(
                "OTT Şeridinde Sola Taşı",
                "OTT Şeridinde Sağa Taşı",
                "OTT Şeridinden Kaldır"
        );
        TvDialogHelper.showListDialog(
                this,
                item.label,
                "OTT Kanal Yönetimi",
                options,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            repository.moveOttChannel(item.packageName, -1);
                        } else if (which == 1) {
                            repository.moveOttChannel(item.packageName, 1);
                        } else if (which == 2) {
                            repository.toggleOttChannel(item.packageName);
                        }
                        reloadWidgets();
                    }
                });
    }

    @Override
    public void onAddOttClick() {
        openOttChannelPicker();
    }

    private void openOttChannelPicker() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap();
        }
        final List<AppItem> all = repository.getVisibleApps(cachedAppsMap);
        final List<String> currentOtt = repository.getOttChannelOrder();
        List<String> labels = new ArrayList<>();
        for (AppItem a : all) {
            boolean selected = currentOtt.contains(a.packageName);
            labels.add((selected ? "✓  " : "+  ") + a.label);
        }

        TvDialogHelper.showListDialog(
                this,
                "OTT Kanallarını Düzenle",
                "Ana sayfadaki kaydırılabilir şeride ekleyin veya çıkarın",
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        repository.toggleOttChannel(all.get(index).packageName);
                        reloadWidgets();
                    }
                });
    }

    private void openWidgetSettings() {
        boolean ottOn = repository.isOttWidgetEnabled();
        boolean sysOn = repository.isSysInfoWidgetEnabled();
        boolean hasAppWidget = repository.getSavedAppWidgetId() != -1;

        List<String> items = new ArrayList<>();
        items.add("OTT & TV Kanalları Widget'ı: " + (ottOn ? "Açık" : "Kapalı"));
        items.add("OTT Kanallarını Düzenle (Ekle / Çıkar)");
        items.add("Sistem Bilgisi (RAM/Depolama): " + (sysOn ? "Açık" : "Kapalı"));
        items.add("Android Widget Ekle (AppWidget)");
        if (hasAppWidget) {
            items.add("Ekli Android Widget'ı Kaldır");
        }

        TvDialogHelper.showListDialog(
                this,
                "Widget Yönetimi",
                "Ana ekranda gösterilecek widget'ları seçin",
                items,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            repository.setOttWidgetEnabled(!repository.isOttWidgetEnabled());
                            reloadWidgets();
                        } else if (which == 1) {
                            openOttChannelPicker();
                        } else if (which == 2) {
                            repository.setSysInfoWidgetEnabled(!repository.isSysInfoWidgetEnabled());
                            reloadWidgets();
                        } else if (which == 3) {
                            widgetContainer.showWidgetPicker();
                        } else if (which == 4) {
                            widgetContainer.removeCurrentWidget();
                            reloadWidgets();
                            Toast.makeText(MainActivity.this, "Android Widget kaldırıldı", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void showHiddenAppsDialog() {
        final List<AppItem> hidden = repository.getHiddenAppItems(repository.loadAllAppsMap());
        if (hidden.isEmpty()) {
            Toast.makeText(this, "Gizlenmiş uygulama yok", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> names = new ArrayList<>();
        for (AppItem h : hidden) {
            names.add(h.label + " (Göster)");
        }
        names.add("Tümünü Göster");

        TvDialogHelper.showListDialog(
                this,
                "Gizli Uygulamalar",
                hidden.size() + " uygulama gizli",
                names,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == hidden.size()) {
                            repository.clearHidden();
                        } else {
                            repository.unhidePackage(hidden.get(which).packageName);
                        }
                        reloadApps();
                    }
                });
    }
}
