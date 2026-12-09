package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity implements
        CardViewFactory.CardCallbacks,
        OttWidgetFactory.OttCallbacks,
        WeatherWidgetHelper.WeatherCallback,
        SettingsDrawer.DrawerCallbacks {

    private static final long DOUBLE_HOME_WINDOW_MS = 1200L;
    private static final DecelerateInterpolator STAGE_INTERPOLATOR = new DecelerateInterpolator(1.8f);

    private enum MoveZone {
        NONE, FAVORITES, ALL_APPS, OTT
    }

    private AppRepository repository;
    private UiPreferences uiPrefs;
    private AppWidgetContainer widgetContainer;
    private SettingsDrawer settingsDrawer;

    private FrameLayout rootFrame;
    private ImageView wallpaperView;
    private View wallpaperScrim;
    private LinearLayout foregroundLayout;
    private LinearLayout heroWidgetContainer;
    private LinearLayout widgetAreaContainer;
    private LinearLayout homeDockContainer;
    private LinearLayout allAppsContainer;
    private ScrollView allAppsScrollView;
    private View homeSpacer;

    private TextView moveModeBanner;
    private ImageView netIconView;
    private LinearLayout compactClockBox;
    private ImageView appsToggleIcon;
    private View appsToggleBtn;
    private View firstHomeFocusTarget;
    private View firstDrawerFocusTarget;

    private Map<String, AppItem> cachedAppsMap;
    private boolean isAllAppsOpen = false;
    private long lastHomeIntentMs = 0L;

    private MoveZone moveZone = MoveZone.NONE;
    private String movingPkg = null;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadAll(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repository = new AppRepository(this);
        uiPrefs = new UiPreferences(this);
        widgetContainer = new AppWidgetContainer(this, repository);

        buildUi();
        settingsDrawer = new SettingsDrawer(
                this, rootFrame, repository, uiPrefs, widgetContainer, this, this);

        reloadAll(false);
        handleShowcaseExtras(getIntent());
        WeatherWidgetHelper.ensureWeatherFresh(this, uiPrefs, false, this);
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
        if (WallpaperManagerHelper.handleActivityResult(this, requestCode, resultCode, data, uiPrefs)) {
            applyBackground();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.open(false);
            }
            return;
        }
        if (widgetContainer != null && widgetContainer.handleActivityResult(requestCode, resultCode, data)) {
            reloadWidgets();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        if (handleShowcaseExtras(intent)) {
            return;
        }

        if (intent != null && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.hasCategory(Intent.CATEGORY_HOME)) {
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.close();
            }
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

    private boolean handleShowcaseExtras(Intent intent) {
        if (intent == null) return false;
        if (intent.getBooleanExtra("open_settings", false)) {
            exitMoveMode();
            setStage(false, false);
            if (settingsDrawer != null && !settingsDrawer.isOpen()) {
                settingsDrawer.open(false);
            }
            return true;
        }
        if (intent.getBooleanExtra("demo_move_mode", false)) {
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.close();
            }
            setStage(true, false);
            List<AppItem> apps = repository.getOrderedVisibleApps(cachedAppsMap);
            if (!apps.isEmpty()) {
                int targetIdx = Math.min(1, apps.size() - 1);
                enterMoveMode(MoveZone.ALL_APPS, apps.get(targetIdx).packageName);
            }
            return true;
        }
        if (intent.getBooleanExtra("open_all_apps", false)) {
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.close();
            }
            setStage(true, false);
            return true;
        }
        if (!isAllAppsOpen) {
            setStage(false, false);
        }
        return false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateNetworkStatus();
        applyBackground();
        updateTopClockVisibility();
        reloadWidgets();
        WeatherWidgetHelper.ensureWeatherFresh(this, uiPrefs, false, this);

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
        if (settingsDrawer != null && settingsDrawer.handleBack()) {
            return;
        }
        if (moveZone != MoveZone.NONE) {
            exitMoveMode();
            return;
        }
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
            heroWidgetContainer.setVisibility(View.GONE);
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
            if (moveZone == MoveZone.NONE && firstDrawerFocusTarget != null) {
                firstDrawerFocusTarget.requestFocus();
            }
        } else {
            allAppsScrollView.setVisibility(View.GONE);
            homeSpacer.setVisibility(View.VISIBLE);
            heroWidgetContainer.setVisibility(View.VISIBLE);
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
            if (moveZone == MoveZone.NONE && firstHomeFocusTarget != null) {
                firstHomeFocusTarget.requestFocus();
            }
        }
    }

    private void buildUi() {
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(44 * density);
        int padTop = Math.round(22 * density);

        rootFrame = new FrameLayout(this);
        rootFrame.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        wallpaperView = new ImageView(this);
        wallpaperView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaperView.setVisibility(View.GONE);
        rootFrame.addView(wallpaperView);

        wallpaperScrim = new View(this);
        wallpaperScrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        wallpaperScrim.setVisibility(View.GONE);
        rootFrame.addView(wallpaperScrim);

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
        topBar.setPadding(padH, padTop, padH, Math.round(6 * density));
        topBar.setClipChildren(false);
        topBar.setClipToPadding(false);

        LinearLayout leftActions = new LinearLayout(this);
        leftActions.setOrientation(LinearLayout.HORIZONTAL);
        leftActions.setGravity(Gravity.CENTER_VERTICAL);
        leftActions.setClipChildren(false);
        leftActions.setClipToPadding(false);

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
        ((LinearLayout.LayoutParams) appsToggleBtn.getLayoutParams()).leftMargin = Math.round(12 * density);
        appsToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                setStage(!isAllAppsOpen, true);
            }
        });
        leftActions.addView(appsToggleBtn);

        View settingsBtn = createCircleIconButton(R.drawable.ic_settings, density, null);
        ((LinearLayout.LayoutParams) settingsBtn.getLayoutParams()).leftMargin = Math.round(12 * density);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                if (settingsDrawer != null) {
                    if (settingsDrawer.isOpen()) {
                        settingsDrawer.close();
                    } else {
                        settingsDrawer.open(true);
                    }
                }
            }
        });
        leftActions.addView(settingsBtn);

        topBar.addView(leftActions);

        // Center Live Move Mode indicator banner
        FrameLayout centerBannerSlot = new FrameLayout(this);
        centerBannerSlot.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        moveModeBanner = new TextView(this);
        FrameLayout.LayoutParams mbp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        moveModeBanner.setLayoutParams(mbp);
        moveModeBanner.setText("Taşıma Modu — Yön tuşlarıyla kaydırın, OK ile sabitleyin");
        moveModeBanner.setTextColor(0xFF101216);
        moveModeBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        moveModeBanner.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        moveModeBanner.setPadding(
                Math.round(16 * density), Math.round(6 * density),
                Math.round(16 * density), Math.round(6 * density));
        GradientDrawable mbBg = new GradientDrawable();
        mbBg.setColor(0xFFF5C563);
        mbBg.setCornerRadius(Math.round(16 * density));
        moveModeBanner.setBackground(mbBg);
        moveModeBanner.setVisibility(View.GONE);
        centerBannerSlot.addView(moveModeBanner);
        topBar.addView(centerBannerSlot);

        // Right status icon + compact top clock (visible when Hero clock is off/compact)
        LinearLayout rightInfo = new LinearLayout(this);
        rightInfo.setOrientation(LinearLayout.HORIZONTAL);
        rightInfo.setGravity(Gravity.CENTER_VERTICAL);

        netIconView = new ImageView(this);
        int netSize = Math.round(20 * density);
        netIconView.setLayoutParams(new LinearLayout.LayoutParams(netSize, netSize));
        netIconView.setAlpha(0.80f);
        rightInfo.addView(netIconView);

        compactClockBox = new LinearLayout(this);
        compactClockBox.setOrientation(LinearLayout.VERTICAL);
        compactClockBox.setGravity(Gravity.END);
        LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccp.leftMargin = Math.round(16 * density);
        compactClockBox.setLayoutParams(ccp);

        TextClock timeClock = new TextClock(this);
        timeClock.setFormat12Hour("HH:mm");
        timeClock.setFormat24Hour("HH:mm");
        timeClock.setTextColor(0xFFF4F4F5);
        timeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        timeClock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        timeClock.setIncludeFontPadding(false);
        timeClock.setShadowLayer(6f, 0f, 2f, 0x99000000);
        compactClockBox.addView(timeClock);

        TextClock dateClock = new TextClock(this);
        dateClock.setFormat12Hour("d MMMM EEEE");
        dateClock.setFormat24Hour("d MMMM EEEE");
        dateClock.setTextColor(0xFFA1A1AA);
        dateClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        dateClock.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        compactClockBox.addView(dateClock);

        rightInfo.addView(compactClockBox);
        topBar.addView(rightInfo);

        foregroundLayout.addView(topBar);

        // Stage 1 Flexible top spacer
        homeSpacer = new View(this);
        homeSpacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        foregroundLayout.addView(homeSpacer);

        // Stage 1 Hero Clock + Live Weather container
        heroWidgetContainer = new LinearLayout(this);
        heroWidgetContainer.setOrientation(LinearLayout.VERTICAL);
        heroWidgetContainer.setPadding(padH, 0, padH, Math.round(2 * density));
        heroWidgetContainer.setClipChildren(false);
        heroWidgetContainer.setClipToPadding(false);
        foregroundLayout.addView(heroWidgetContainer);

        // Stage 1 Widget Area (OTT, System Info, Android AppWidgetHost)
        widgetAreaContainer = new LinearLayout(this);
        widgetAreaContainer.setOrientation(LinearLayout.VERTICAL);
        widgetAreaContainer.setPadding(padH, Math.round(2 * density), padH, Math.round(6 * density));
        widgetAreaContainer.setClipChildren(false);
        widgetAreaContainer.setClipToPadding(false);
        foregroundLayout.addView(widgetAreaContainer);

        // Stage 1 Bottom Favorites Dock
        homeDockContainer = new LinearLayout(this);
        homeDockContainer.setOrientation(LinearLayout.VERTICAL);
        homeDockContainer.setPadding(padH, Math.round(6 * density), padH, Math.round(22 * density));
        homeDockContainer.setClipChildren(false);
        homeDockContainer.setClipToPadding(false);
        foregroundLayout.addView(homeDockContainer);

        // Stage 2 All Apps 2D Grid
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
        updateTopClockVisibility();
    }

    private View createCircleIconButton(int drawableRes, final float density, ImageView[] iconOut) {
        int size = Math.round(40 * density);
        int iconSize = Math.round(19 * density);

        final FrameLayout btn = new FrameLayout(this);
        btn.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setShape(GradientDrawable.OVAL);
        normalBg.setColor(0x22FFFFFF);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setShape(GradientDrawable.OVAL);
        focusBg.setColor(0xFFF4F4F5);
        focusBg.setStroke(Math.round(2 * density), 0xFFFFFFFF);

        btn.setBackground(normalBg);

        final ImageView icon = new ImageView(this);
        icon.setLayoutParams(new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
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
        WallpaperManagerHelper.applyBackground(
                rootFrame, wallpaperView, wallpaperScrim, repository, uiPrefs);
    }

    private void updateTopClockVisibility() {
        if (compactClockBox == null) return;
        int mode = uiPrefs.getClockMode();
        compactClockBox.setVisibility(mode == UiPreferences.CLOCK_COMPACT ? View.VISIBLE : View.GONE);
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

    private void reloadAll(boolean preserveMoveFocus) {
        cachedAppsMap = repository.loadAllAppsMap();
        reloadWidgets();
        reloadAppsGrid(preserveMoveFocus);
    }

    private void reloadWidgets() {
        if (heroWidgetContainer == null || widgetAreaContainer == null) return;
        heroWidgetContainer.removeAllViews();
        widgetAreaContainer.removeAllViews();

        float density = getResources().getDisplayMetrics().density;
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap();
        }

        View hero = WeatherWidgetHelper.buildHeroWidget(this, uiPrefs, density, this);
        if (hero != null) {
            heroWidgetContainer.addView(hero);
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
            String movingOtt = (moveZone == MoveZone.OTT) ? movingPkg : null;
            View ottWidget = OttWidgetFactory.buildOttWidget(
                    this, ottApps, liveCh, uiPrefs, movingOtt, density, this);
            if (ottWidget != null) {
                widgetAreaContainer.addView(ottWidget);
                if (moveZone == MoveZone.OTT && movingPkg != null) {
                    View target = ottWidget.findViewWithTag("ott:" + movingPkg);
                    if (target != null) {
                        target.requestFocus();
                    }
                }
            }
        }
    }

    private void reloadAppsGrid(boolean preserveMoveFocus) {
        if (homeDockContainer == null || allAppsContainer == null) return;
        homeDockContainer.removeAllViews();
        allAppsContainer.removeAllViews();
        firstHomeFocusTarget = null;
        firstDrawerFocusTarget = null;

        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap();
        }
        List<AppItem> favorites = repository.getFavorites(cachedAppsMap);
        List<AppItem> allApps = repository.getOrderedVisibleApps(cachedAppsMap);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        int horizontalPadding = Math.round(88 * density);
        int usableWidth = dm.widthPixels - horizontalPadding;
        int totalMarginPerCard = Math.round(14 * density);
        float aspectRatio = uiPrefs.getAspectRatio();

        // Stage 1: Bottom Favorites Dock (4..7 columns)
        int favCols = uiPrefs.getFavColumns();
        int favTileW = (usableWidth / favCols) - totalMarginPerCard;
        int favTileH = Math.round(favTileW * aspectRatio);
        // Clamp card height on Square mode so home dock + OTT never exceed screen height
        int maxHomeTileH = Math.round(dm.heightPixels * 0.175f);
        if (favTileH > maxHomeTileH) {
            favTileH = maxHomeTileH;
        }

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
            boolean singleRow = favorites.size() <= favCols;
            firstHomeFocusTarget = addAppRows(
                    homeDockContainer, favorites, favCols, favTileW, favTileH,
                    MoveZone.FAVORITES, singleRow, density);
        }

        // Stage 2: All Apps 2D Grid (4..7 columns)
        int drawerCols = uiPrefs.getDrawerColumns();
        int drawerTileW = (usableWidth / drawerCols) - totalMarginPerCard;
        int drawerTileH = Math.round(drawerTileW * aspectRatio);

        addSectionHeader(allAppsContainer, "Uygulamalar", String.valueOf(allApps.size()), density);
        firstDrawerFocusTarget = addAppRows(
                allAppsContainer, allApps, drawerCols, drawerTileW, drawerTileH,
                MoveZone.ALL_APPS, false, density);

        if (preserveMoveFocus && movingPkg != null) {
            View container = (moveZone == MoveZone.FAVORITES) ? homeDockContainer
                    : (moveZone == MoveZone.ALL_APPS ? allAppsContainer : null);
            if (container != null) {
                View target = container.findViewWithTag(movingPkg);
                if (target != null) {
                    target.requestFocus();
                    return;
                }
            }
        }

        if (moveZone == MoveZone.NONE && (settingsDrawer == null || !settingsDrawer.isOpen())) {
            if (isAllAppsOpen && firstDrawerFocusTarget != null) {
                firstDrawerFocusTarget.requestFocus();
            } else if (!isAllAppsOpen && firstHomeFocusTarget != null) {
                firstHomeFocusTarget.requestFocus();
            }
        }
    }

    private void addSectionHeader(LinearLayout parent, String title, String badgeText, float density) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Math.round(2 * density);
        rp.bottomMargin = Math.round(8 * density);
        rp.leftMargin = Math.round(7 * density);
        row.setLayoutParams(rp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(0xFFE4E4E7);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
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
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            badge.setPadding(
                    Math.round(8 * density), Math.round(2 * density),
                    Math.round(8 * density), Math.round(2 * density));
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(0x22FFFFFF);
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
            MoveZone zone,
            boolean isSingleRow,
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
                rp.bottomMargin = Math.round(4 * density);
                currentRow.setLayoutParams(rp);
                parent.addView(currentRow);
            }
            AppItem item = items.get(i);
            boolean isMoving = (moveZone == zone) && movingPkg != null && movingPkg.equals(item.packageName);
            View card = CardViewFactory.createCard(
                    this, item, tileWidth, tileHeight, uiPrefs, isMoving, isSingleRow, this);
            if (firstCard == null) {
                firstCard = card;
            }
            currentRow.addView(card);
        }
        return firstCard;
    }

    // Live Move Mode transitions
    private void enterMoveMode(MoveZone zone, String pkg) {
        moveZone = zone;
        movingPkg = pkg;
        if (moveModeBanner != null) {
            moveModeBanner.setVisibility(View.VISIBLE);
        }
        if (zone == MoveZone.OTT) {
            reloadWidgets();
        } else {
            reloadAppsGrid(true);
        }
    }

    private void exitMoveMode() {
        if (moveZone == MoveZone.NONE) return;
        MoveZone prevZone = moveZone;
        String prevPkg = movingPkg;
        moveZone = MoveZone.NONE;
        movingPkg = null;
        if (moveModeBanner != null) {
            moveModeBanner.setVisibility(View.GONE);
        }
        if (prevZone == MoveZone.OTT) {
            reloadWidgets();
            if (prevPkg != null && widgetAreaContainer != null) {
                View target = widgetAreaContainer.findViewWithTag("ott:" + prevPkg);
                if (target != null) target.requestFocus();
            }
        } else {
            reloadAppsGrid(false);
            View container = (prevZone == MoveZone.FAVORITES) ? homeDockContainer : allAppsContainer;
            if (prevPkg != null && container != null) {
                View target = container.findViewWithTag(prevPkg);
                if (target != null) target.requestFocus();
            }
        }
    }

    @Override
    public boolean onMoveKey(AppItem item, int keyCode) {
        if (moveZone == MoveZone.FAVORITES) {
            int delta = 0;
            int cols = uiPrefs.getFavColumns();
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) delta = -1;
            else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) delta = 1;
            else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) delta = -cols;
            else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) delta = cols;
            if (delta != 0 && repository.moveFavorite(item.packageName, delta)) {
                reloadAppsGrid(true);
            }
            return true;
        } else if (moveZone == MoveZone.ALL_APPS) {
            int delta = 0;
            int cols = uiPrefs.getDrawerColumns();
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) delta = -1;
            else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) delta = 1;
            else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) delta = -cols;
            else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) delta = cols;
            if (delta != 0 && repository.moveAppInDrawer(item.packageName, delta, cachedAppsMap)) {
                reloadAppsGrid(true);
            }
            return true;
        }
        return false;
    }

    @Override
    public void onExitMoveMode() {
        exitMoveMode();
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

        final MoveZone targetZone = isAllAppsOpen ? MoveZone.ALL_APPS : MoveZone.FAVORITES;
        options.add("Konumu Değiştir (Taşı)");
        actions.add(new Runnable() {
            @Override
            public void run() {
                enterMoveMode(targetZone, item.packageName);
            }
        });

        if (item.isFavorite) {
            options.add("Favorilerden Çıkar");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.toggleFavorite(item.packageName);
                    reloadAppsGrid(false);
                }
            });
        } else {
            options.add("Favorilere Ekle");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.toggleFavorite(item.packageName);
                    reloadAppsGrid(false);
                }
            });
        }

        options.add("Ana Ekrandan Gizle");
        actions.add(new Runnable() {
            @Override
            public void run() {
                repository.hidePackage(item.packageName);
                reloadAll(false);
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

    // OTT callbacks
    @Override
    public void onOttAppClick(AppItem item) {
        onAppClick(item);
    }

    @Override
    public void onOttAppOptions(final AppItem item) {
        List<String> options = new ArrayList<>();
        options.add("Konumu Değiştir (Taşı)");
        options.add("OTT Şeridinden Kaldır");

        TvDialogHelper.showListDialog(
                this,
                item.label,
                "OTT Kanal Yönetimi",
                options,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            enterMoveMode(MoveZone.OTT, item.packageName);
                        } else if (which == 1) {
                            repository.toggleOttChannel(item.packageName);
                            reloadWidgets();
                        }
                    }
                });
    }

    @Override
    public boolean onOttMoveKey(AppItem item, int keyCode) {
        if (moveZone != MoveZone.OTT) return false;
        int delta = 0;
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) delta = -1;
        else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) delta = 1;
        if (delta != 0 && repository.moveOttChannel(item.packageName, delta)) {
            reloadWidgets();
        }
        return true;
    }

    @Override
    public void onOttExitMoveMode() {
        exitMoveMode();
    }

    @Override
    public void onAddOttClick() {
        openOttChannelPicker();
    }

    @Override
    public void onWeatherUpdated() {
        reloadWidgets();
    }

    // SettingsDrawer callbacks (live preview on Home/Apps)
    @Override
    public void onAppearanceChanged() {
        reloadAll(false);
    }

    @Override
    public void onBackgroundChanged() {
        applyBackground();
    }

    @Override
    public void onWidgetsChanged() {
        updateTopClockVisibility();
        reloadWidgets();
    }

    @Override
    public void onOpenOttPicker() {
        openOttChannelPicker();
    }

    @Override
    public void onOpenHiddenApps() {
        showHiddenAppsDialog();
    }

    @Override
    public void onDrawerClosed() {
        if (isAllAppsOpen && firstDrawerFocusTarget != null) {
            firstDrawerFocusTarget.requestFocus();
        } else if (!isAllAppsOpen && firstHomeFocusTarget != null) {
            firstHomeFocusTarget.requestFocus();
        }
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

    private void showHiddenAppsDialog() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap();
        }
        final List<AppItem> hidden = repository.getHiddenAppItems(cachedAppsMap);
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
                        reloadAppsGrid(false);
                    }
                });
    }
}
