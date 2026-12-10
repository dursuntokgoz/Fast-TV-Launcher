package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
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

    private enum AllAppsFilter {
        ALL, FAVORITES, MEDIA
    }

    private AppRepository repository;
    private UiPreferences uiPrefs;
    private AppWidgetContainer widgetContainer;
    private SettingsDrawer settingsDrawer;

    private FrameLayout rootFrame;
    private ImageView wallpaperView;
    private ImageView blurredWallpaperView;
    private View wallpaperScrim;
    private View ambientAuraView;
    private WallpaperManagerHelper.AmbientAuraDrawable ambientAuraDrawable;

    private LinearLayout foregroundLayout;
    private LinearLayout leftPillContainer;
    private LinearLayout heroWidgetContainer;
    private LinearLayout widgetAreaContainer;
    private LinearLayout homeDockContainer;
    private LinearLayout allAppsContainer;
    private ScrollView allAppsScrollView;
    private View homeSpacer;

    private LinearLayout moveModeBanner;
    private View moveDotIndicator;
    private TextView moveHudTextView;
    private ImageView netIconView;
    private LinearLayout compactClockBox;
    private TextClock compactTimeClock;
    private TextView compactDateTv;
    private ImageView appsToggleIcon;
    private TextView appsToggleLabel;
    private View appsToggleBtn;
    private final List<TextView> topCapsuleLabels = new ArrayList<>();

    private View firstHomeFocusTarget;
    private View firstDrawerFocusTarget;

    private Map<String, AppItem> cachedAppsMap;
    private boolean isAllAppsOpen = false;
    private AllAppsFilter currentFilter = AllAppsFilter.ALL;
    private long lastHomeIntentMs = 0L;

    private MoveZone moveZone = MoveZone.NONE;
    private String movingPkg = null;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadAll(false);
        }
    };

    private final BroadcastReceiver timeTickReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateCompactDateText();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        enableImmersiveFullscreen();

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
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            enableImmersiveFullscreen();
        }
    }

    private void enableImmersiveFullscreen() {
        if (getWindow() == null || getWindow().getDecorView() == null) return;
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (widgetContainer != null) widgetContainer.startListening();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (widgetContainer != null) widgetContainer.stopListening();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (WallpaperManagerHelper.handleActivityResult(this, requestCode, resultCode, data, uiPrefs)) {
            applyBackground();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.openWallpaper(false);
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
        if (intent.getBooleanExtra("open_wallpaper", false)) {
            exitMoveMode();
            setStage(false, false);
            if (settingsDrawer != null) {
                settingsDrawer.openWallpaper(false);
            }
            return true;
        }
        if (intent.getBooleanExtra("open_appearance", false)) {
            exitMoveMode();
            setStage(false, false);
            if (settingsDrawer != null) {
                settingsDrawer.openAppearance(false);
            }
            return true;
        }
        if (intent.getBooleanExtra("open_settings", false)) {
            exitMoveMode();
            setStage(false, false);
            if (settingsDrawer != null) {
                settingsDrawer.open(false);
            }
            return true;
        }
        if (intent.getBooleanExtra("demo_move_mode", false)) {
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            currentFilter = AllAppsFilter.ALL;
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
                settingsDrawer.closeImmediate();
            }
            currentFilter = AllAppsFilter.ALL;
            reloadAppsGrid(false);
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
        updateCompactDateText();
        updateTopBarTypography();
        reloadWidgets();
        WeatherWidgetHelper.ensureWeatherFresh(this, uiPrefs, false, this);

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pkgFilter.addDataScheme("package");
        registerReceiver(packageReceiver, pkgFilter);

        IntentFilter timeFilter = new IntentFilter();
        timeFilter.addAction(Intent.ACTION_TIME_TICK);
        timeFilter.addAction(Intent.ACTION_DATE_CHANGED);
        registerReceiver(timeTickReceiver, timeFilter);
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(packageReceiver); } catch (IllegalArgumentException ignored) {}
        try { unregisterReceiver(timeTickReceiver); } catch (IllegalArgumentException ignored) {}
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
        if (settingsDrawer != null && settingsDrawer.handleBack()) return;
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

    private void updateStageBackdropBlur(boolean animate) {
        if (blurredWallpaperView == null) return;
        boolean shouldBlur = isAllAppsOpen
                && uiPrefs.isDrawerBlurEnabled()
                && WallpaperBlurEngine.getBlurredBitmap() != null;
        if (shouldBlur) {
            blurredWallpaperView.setVisibility(View.VISIBLE);
            if (animate) {
                blurredWallpaperView.animate().alpha(1f).setDuration(220).start();
            } else {
                blurredWallpaperView.animate().cancel();
                blurredWallpaperView.setAlpha(1f);
            }
        } else {
            if (animate) {
                blurredWallpaperView.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAllAppsOpen || !uiPrefs.isDrawerBlurEnabled()) {
                            blurredWallpaperView.setVisibility(View.GONE);
                        }
                    }
                }).start();
            } else {
                blurredWallpaperView.animate().cancel();
                blurredWallpaperView.setAlpha(0f);
                blurredWallpaperView.setVisibility(View.GONE);
            }
        }
    }

    private void setStage(boolean openAllApps, boolean animate) {
        isAllAppsOpen = openAllApps;
        float density = getResources().getDisplayMetrics().density;
        updateTopClockVisibility();
        updateStageBackdropBlur(animate);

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
            if (appsToggleLabel != null) {
                appsToggleLabel.setText("Ana Ekran");
            }
            if (animate) {
                allAppsScrollView.setAlpha(0f);
                allAppsScrollView.setTranslationY(18 * density);
                allAppsScrollView.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(190)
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
            if (appsToggleLabel != null) {
                appsToggleLabel.setText("Uygulamalar");
            }
            if (animate) {
                homeDockContainer.setAlpha(0f);
                homeDockContainer.setTranslationY(14 * density);
                homeDockContainer.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(190)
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
        int padH = Math.round(48 * density);
        int padTop = Math.round(18 * density);

        rootFrame = new FrameLayout(this);
        rootFrame.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        wallpaperView = new ImageView(this);
        wallpaperView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaperView.setVisibility(View.GONE);
        rootFrame.addView(wallpaperView);

        blurredWallpaperView = new ImageView(this);
        blurredWallpaperView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        blurredWallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        blurredWallpaperView.setAlpha(0f);
        blurredWallpaperView.setVisibility(View.GONE);
        rootFrame.addView(blurredWallpaperView);

        wallpaperScrim = new View(this);
        wallpaperScrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        wallpaperScrim.setVisibility(View.GONE);
        rootFrame.addView(wallpaperScrim);

        ambientAuraDrawable = new WallpaperManagerHelper.AmbientAuraDrawable();
        ambientAuraDrawable.setEnabled(uiPrefs.isAmbientAuraEnabled());
        ambientAuraView = new View(this);
        ambientAuraView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ambientAuraView.setBackground(ambientAuraDrawable);
        rootFrame.addView(ambientAuraView);

        foregroundLayout = new LinearLayout(this);
        foregroundLayout.setOrientation(LinearLayout.VERTICAL);
        foregroundLayout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        foregroundLayout.setClipChildren(false);
        foregroundLayout.setClipToPadding(false);

        // Minimalist floating frosted-glass top bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(padH, padTop, padH, Math.round(4 * density));
        topBar.setClipChildren(false);
        topBar.setClipToPadding(false);

        // Left floating blurred-glass pill capsule with expanding contextual labels
        leftPillContainer = new LinearLayout(this);
        leftPillContainer.setOrientation(LinearLayout.HORIZONTAL);
        leftPillContainer.setGravity(Gravity.CENTER_VERTICAL);
        leftPillContainer.setClipChildren(false);
        leftPillContainer.setClipToPadding(false);
        leftPillContainer.setPadding(
                Math.round(5 * density), Math.round(4 * density),
                Math.round(5 * density), Math.round(4 * density));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = Math.round(7 * density);
        leftPillContainer.setLayoutParams(pillLp);
        leftPillContainer.setBackground(new WallpaperBlurEngine.FrostedGlassDrawable(
                leftPillContainer, 0x5A0D121E, 0x72080B13, Math.round(22 * density), density, true));

        topCapsuleLabels.clear();

        View micBtn = createExpandingActionButton(R.drawable.ic_mic, "Asistan", density, null, null);
        micBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AssistantHelper.launchAssistant(MainActivity.this);
            }
        });
        leftPillContainer.addView(micBtn);

        ImageView[] toggleIconHolder = new ImageView[1];
        TextView[] toggleLabelHolder = new TextView[1];
        appsToggleBtn = createExpandingActionButton(
                R.drawable.ic_apps, "Uygulamalar", density, toggleIconHolder, toggleLabelHolder);
        appsToggleIcon = toggleIconHolder[0];
        appsToggleLabel = toggleLabelHolder[0];
        ((LinearLayout.LayoutParams) appsToggleBtn.getLayoutParams()).leftMargin = Math.round(3 * density);
        appsToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                setStage(!isAllAppsOpen, true);
            }
        });
        leftPillContainer.addView(appsToggleBtn);

        View settingsBtn = createExpandingActionButton(R.drawable.ic_settings, "Özelleştir", density, null, null);
        ((LinearLayout.LayoutParams) settingsBtn.getLayoutParams()).leftMargin = Math.round(3 * density);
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
        leftPillContainer.addView(settingsBtn);

        topBar.addView(leftPillContainer);

        // Understated dark frosted obsidian HUD pill for Live Move Mode
        FrameLayout centerBannerSlot = new FrameLayout(this);
        centerBannerSlot.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        moveModeBanner = new LinearLayout(this);
        moveModeBanner.setOrientation(LinearLayout.HORIZONTAL);
        moveModeBanner.setGravity(Gravity.CENTER_VERTICAL);
        moveModeBanner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        moveModeBanner.setPadding(
                Math.round(14 * density), Math.round(6 * density),
                Math.round(16 * density), Math.round(6 * density));
        moveModeBanner.setElevation(Math.round(10 * density));
        GradientDrawable hudBg = new GradientDrawable();
        hudBg.setColor(0xE811151F);
        hudBg.setCornerRadius(Math.round(20 * density));
        hudBg.setStroke(Math.max(1, Math.round(1 * density)), 0x38FFFFFF);
        moveModeBanner.setBackground(hudBg);
        moveModeBanner.setVisibility(View.GONE);

        moveDotIndicator = new View(this);
        int dotSize = Math.round(7 * density);
        LinearLayout.LayoutParams mdp = new LinearLayout.LayoutParams(dotSize, dotSize);
        mdp.rightMargin = Math.round(9 * density);
        moveDotIndicator.setLayoutParams(mdp);
        updateMoveDotColor();
        moveModeBanner.addView(moveDotIndicator);

        moveHudTextView = new TextView(this);
        moveHudTextView.setText("Taşıma Modu  ·  Yön tuşlarıyla taşıyın  ·  OK ile sabitleyin");
        moveHudTextView.setTextColor(0xFFF4F7FB);
        moveHudTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        moveHudTextView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        moveModeBanner.addView(moveHudTextView);

        centerBannerSlot.addView(moveModeBanner);
        topBar.addView(centerBannerSlot);

        // Right status cluster
        LinearLayout rightInfo = new LinearLayout(this);
        rightInfo.setOrientation(LinearLayout.HORIZONTAL);
        rightInfo.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.rightMargin = Math.round(7 * density);
        rightInfo.setLayoutParams(rlp);

        netIconView = new ImageView(this);
        int netSize = Math.round(18 * density);
        netIconView.setLayoutParams(new LinearLayout.LayoutParams(netSize, netSize));
        netIconView.setAlpha(0.88f);
        rightInfo.addView(netIconView);

        compactClockBox = new LinearLayout(this);
        compactClockBox.setOrientation(LinearLayout.VERTICAL);
        compactClockBox.setGravity(Gravity.END);
        LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccp.leftMargin = Math.round(14 * density);
        compactClockBox.setLayoutParams(ccp);

        compactTimeClock = new TextClock(this);
        compactTimeClock.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        compactTimeClock.setSingleLine(true);
        compactTimeClock.setFormat12Hour("HH:mm");
        compactTimeClock.setFormat24Hour("HH:mm");
        compactTimeClock.setTextColor(0xFFF8FAFC);
        compactTimeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(20f, 1.16f));
        compactTimeClock.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        compactTimeClock.setIncludeFontPadding(false);
        compactTimeClock.setShadowLayer(6f, 0f, 1.5f, 0x80000000);
        compactClockBox.addView(compactTimeClock);

        compactDateTv = new TextView(this);
        compactDateTv.setText(WeatherWidgetHelper.formatTurkishDate(true));
        compactDateTv.setTextColor(0xFFB8C3D4);
        compactDateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.16f));
        compactDateTv.setShadowLayer(4f, 0f, 1.5f, 0x80000000);
        compactClockBox.addView(compactDateTv);

        rightInfo.addView(compactClockBox);
        topBar.addView(rightInfo);

        foregroundLayout.addView(topBar);

        homeSpacer = new View(this);
        homeSpacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        foregroundLayout.addView(homeSpacer);

        heroWidgetContainer = new LinearLayout(this);
        heroWidgetContainer.setOrientation(LinearLayout.VERTICAL);
        heroWidgetContainer.setPadding(padH, 0, padH, 0);
        heroWidgetContainer.setClipChildren(false);
        heroWidgetContainer.setClipToPadding(false);
        foregroundLayout.addView(heroWidgetContainer);

        widgetAreaContainer = new LinearLayout(this);
        widgetAreaContainer.setOrientation(LinearLayout.VERTICAL);
        widgetAreaContainer.setPadding(padH, Math.round(2 * density), padH, Math.round(6 * density));
        widgetAreaContainer.setClipChildren(false);
        widgetAreaContainer.setClipToPadding(false);
        foregroundLayout.addView(widgetAreaContainer);

        homeDockContainer = new LinearLayout(this);
        homeDockContainer.setOrientation(LinearLayout.VERTICAL);
        homeDockContainer.setPadding(padH, Math.round(4 * density), padH, Math.round(18 * density));
        homeDockContainer.setClipChildren(false);
        homeDockContainer.setClipToPadding(false);
        foregroundLayout.addView(homeDockContainer);

        allAppsScrollView = new ScrollView(this);
        allAppsScrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        allAppsScrollView.setVerticalScrollBarEnabled(false);
        allAppsScrollView.setClipChildren(false);
        allAppsScrollView.setClipToPadding(false);
        allAppsScrollView.setVisibility(View.GONE);

        allAppsContainer = new LinearLayout(this);
        allAppsContainer.setOrientation(LinearLayout.VERTICAL);
        allAppsContainer.setPadding(padH, Math.round(10 * density), padH, Math.round(32 * density));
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

    private View createExpandingActionButton(
            int drawableRes,
            String labelText,
            final float density,
            ImageView[] iconOut,
            TextView[] labelOut) {

        int minWidth = Math.round(38 * density);
        int height = Math.round(32 * density);
        int iconSize = Math.round(17 * density);

        final LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumWidth(minWidth);
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, height));
        btn.setPadding(Math.round(10 * density), 0, Math.round(10 * density), 0);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(18 * density));
        btn.setBackgroundColor(Color.TRANSPARENT);

        final ImageView icon = new ImageView(this);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        icon.setImageResource(drawableRes);
        icon.setColorFilter(0xFFDCE4F0);
        btn.addView(icon);

        final TextView lbl = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.round(6 * density);
        lbl.setLayoutParams(lp);
        lbl.setText(labelText);
        lbl.setTextColor(0xFF0B0E14);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        lbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        lbl.setVisibility(View.GONE);
        btn.addView(lbl);
        topCapsuleLabels.add(lbl);

        if (iconOut != null && iconOut.length > 0) iconOut[0] = icon;
        if (labelOut != null && labelOut.length > 0) labelOut[0] = lbl;

        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    btn.setBackground(focusBg);
                    lbl.setVisibility(View.VISIBLE);
                } else {
                    btn.setBackgroundColor(Color.TRANSPARENT);
                    lbl.setVisibility(View.GONE);
                }
                icon.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xFFDCE4F0);
                v.animate()
                        .scaleX(hasFocus ? 1.06f : 1f)
                        .scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(130)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            }
        });

        return btn;
    }

    private void updateTopBarTypography() {
        for (TextView lbl : topCapsuleLabels) {
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        }
        if (compactTimeClock != null) {
            compactTimeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(20f, 1.16f));
        }
        if (compactDateTv != null) {
            compactDateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.16f));
        }
        if (moveHudTextView != null) {
            moveHudTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        }
    }

    private void updateMoveDotColor() {
        if (moveDotIndicator == null) return;
        int accent = uiPrefs.getAccentColor();
        int dotColor = (accent == Color.WHITE) ? PremiumTileView.MOVE_RING_DEFAULT : accent;
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        dg.setColor(dotColor);
        moveDotIndicator.setBackground(dg);
    }

    private void applyBackground() {
        WallpaperManagerHelper.applyBackground(
                rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim, repository, uiPrefs);
        if (ambientAuraDrawable != null) {
            ambientAuraDrawable.setEnabled(uiPrefs.isAmbientAuraEnabled());
        }
        updateStageBackdropBlur(false);
        if (leftPillContainer != null) leftPillContainer.invalidate();
        if (homeDockContainer != null) homeDockContainer.invalidate();
        if (settingsDrawer != null) settingsDrawer.invalidateGlass();
    }

    private void updateTopClockVisibility() {
        if (compactClockBox == null) return;
        int mode = uiPrefs.getClockMode();
        boolean show = isAllAppsOpen || mode == UiPreferences.CLOCK_COMPACT;
        compactClockBox.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void updateCompactDateText() {
        if (compactDateTv != null) {
            compactDateTv.setText(WeatherWidgetHelper.formatTurkishDate(true));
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
                        netIconView.setColorFilter(0xFFE2E8F0);
                        return;
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        netIconView.setImageResource(R.drawable.ic_wifi);
                        netIconView.setColorFilter(0xFFE2E8F0);
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}
        netIconView.setImageResource(R.drawable.ic_offline);
        netIconView.setColorFilter(0xFFF87171);
    }

    private void reloadAll(boolean preserveMoveFocus) {
        cachedAppsMap = repository.loadAllAppsMap();
        updateMoveDotColor();
        updateTopBarTypography();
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

        if (repository.isOttWidgetEnabled()
                && uiPrefs.getHomeLayout() != UiPreferences.HOME_LAYOUT_MINIMAL) {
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
        int horizontalPadding = Math.round(96 * density);
        int usableWidth = dm.widthPixels - horizontalPadding;
        int totalMarginPerCard = Math.round(14 * density);
        float aspectRatio = (uiPrefs.getCardAspect() == UiPreferences.ASPECT_SQUARE) ? 0.96f : 0.5625f;

        // Stage 1: Floating Frosted-Glass Favorites Dock (4..7 columns)
        addSectionHeader(homeDockContainer, "Favoriler", null, density);

        int dockPadH = Math.round(8 * density);
        int dockCorner = Math.max(Math.round(16 * density),
                uiPrefs.getCornerRadiusPx(density) + Math.round(8 * density));

        final LinearLayout dockTray = new LinearLayout(this);
        dockTray.setOrientation(LinearLayout.VERTICAL);
        dockTray.setClipChildren(false);
        dockTray.setClipToPadding(false);
        LinearLayout.LayoutParams dtp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtp.topMargin = Math.round(2 * density);
        dockTray.setLayoutParams(dtp);
        dockTray.setPadding(dockPadH, Math.round(9 * density), dockPadH, Math.round(6 * density));
        dockTray.setElevation(Math.round(10 * density));
        dockTray.setBackground(new WallpaperBlurEngine.FrostedGlassDrawable(
                dockTray, 0x5E0E1422, 0x7C070A12, dockCorner, density, true));

        int favCols = uiPrefs.getFavColumns();
        int usableDockWidth = usableWidth - (dockPadH * 2);
        int favTileW = (usableDockWidth / favCols) - totalMarginPerCard;
        int favTileH = Math.round(favTileW * aspectRatio);
        int maxHomeTileH = Math.round(dm.heightPixels * 0.148f);
        if (favTileH > maxHomeTileH) {
            favTileH = maxHomeTileH;
        }

        if (favorites.isEmpty()) {
            TextView emptyHint = new TextView(this);
            emptyHint.setText("Henüz favori eklenmedi. Uygulamalar'da bir ikona uzun basıp ekleyebilirsiniz.");
            emptyHint.setTextColor(0xFF9BAAC0);
            emptyHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(13f));
            emptyHint.setPadding(Math.round(7 * density), Math.round(10 * density), 0, Math.round(10 * density));
            dockTray.addView(emptyHint);
            firstHomeFocusTarget = appsToggleBtn;
        } else {
            boolean singleRow = favorites.size() <= favCols;
            firstHomeFocusTarget = addAppRows(
                    dockTray, favorites, favCols, favTileW, favTileH,
                    MoveZone.FAVORITES, singleRow, density);
        }
        homeDockContainer.addView(dockTray);

        // Stage 2: Filtered All Apps 2D Grid
        List<AppItem> displayApps = filterAllApps(allApps);
        String headerLabel = currentFilter == AllAppsFilter.FAVORITES ? "Favoriler"
                : (currentFilter == AllAppsFilter.MEDIA ? "Medya & TV" : "Uygulamalar");
        addAllAppsHeaderWithFilters(allAppsContainer, headerLabel, displayApps.size(), density);

        int drawerCols = uiPrefs.getDrawerColumns();
        int drawerTileW = (usableWidth / drawerCols) - totalMarginPerCard;
        int drawerTileH = Math.round(drawerTileW * aspectRatio);

        firstDrawerFocusTarget = addAppRows(
                allAppsContainer, displayApps, drawerCols, drawerTileW, drawerTileH,
                MoveZone.ALL_APPS, false, density);

        if (preserveMoveFocus && movingPkg != null) {
            View container = (moveZone == MoveZone.FAVORITES) ? dockTray
                    : (moveZone == MoveZone.ALL_APPS ? allAppsContainer : null);
            if (container != null) {
                final View target = container.findViewWithTag(movingPkg);
                if (target != null) {
                    target.requestFocus();
                    target.post(new Runnable() {
                        @Override
                        public void run() {
                            target.requestFocus();
                        }
                    });
                    return;
                }
            }
        }

        if (moveZone == MoveZone.NONE && (settingsDrawer == null || !settingsDrawer.isOpen())) {
            final View focusTarget = isAllAppsOpen ? firstDrawerFocusTarget : firstHomeFocusTarget;
            if (focusTarget != null) {
                focusTarget.requestFocus();
                focusTarget.post(new Runnable() {
                    @Override
                    public void run() {
                        focusTarget.requestFocus();
                    }
                });
            }
        }
    }

    private List<AppItem> filterAllApps(List<AppItem> source) {
        if (currentFilter == AllAppsFilter.ALL) return source;
        List<AppItem> filtered = new ArrayList<>();
        for (AppItem item : source) {
            if (currentFilter == AllAppsFilter.FAVORITES && item.isFavorite) {
                filtered.add(item);
            } else if (currentFilter == AllAppsFilter.MEDIA
                    && AppRepository.isMediaOrTvPackage(item.packageName)) {
                filtered.add(item);
            }
        }
        return filtered.isEmpty() ? source : filtered;
    }

    private void addSectionHeader(LinearLayout parent, String title, String countText, float density) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(2 * density);
        lp.bottomMargin = Math.round(6 * density);
        lp.leftMargin = Math.round(7 * density);
        tv.setLayoutParams(lp);

        if (countText != null) {
            String suffix = "  ·  " + countText;
            SpannableString span = new SpannableString(title + suffix);
            span.setSpan(new ForegroundColorSpan(0xFFEAF0FA), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new ForegroundColorSpan(0xFF9BAAC0), title.length(), span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setText(span);
        } else {
            tv.setText(title);
            tv.setTextColor(0xFFEAF0FA);
        }

        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(13.5f));
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setLetterSpacing(0.03f);
        tv.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        parent.addView(tv);
    }

    private void addAllAppsHeaderWithFilters(
            LinearLayout parent,
            String title,
            int count,
            float density) {

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrp.leftMargin = Math.round(7 * density);
        hrp.rightMargin = Math.round(7 * density);
        hrp.bottomMargin = Math.round(10 * density);
        headerRow.setLayoutParams(hrp);

        TextView titleTv = new TextView(this);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String suffix = "  ·  " + count;
        SpannableString span = new SpannableString(title + suffix);
        span.setSpan(new ForegroundColorSpan(0xFFEAF0FA), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new ForegroundColorSpan(0xFF9BAAC0), title.length(), span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        titleTv.setText(span);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(13.5f));
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleTv.setLetterSpacing(0.03f);
        titleTv.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        headerRow.addView(titleTv);

        LinearLayout filterStrip = new LinearLayout(this);
        filterStrip.setOrientation(LinearLayout.HORIZONTAL);
        filterStrip.setGravity(Gravity.CENTER_VERTICAL);
        filterStrip.addView(createFilterChip("Tümü", AllAppsFilter.ALL, density));
        filterStrip.addView(createFilterChip("Favoriler", AllAppsFilter.FAVORITES, density));
        filterStrip.addView(createFilterChip("Medya & TV", AllAppsFilter.MEDIA, density));
        headerRow.addView(filterStrip);

        parent.addView(headerRow);
    }

    private View createFilterChip(
            String label,
            final AllAppsFilter targetFilter,
            final float density) {

        final boolean active = (currentFilter == targetFilter);
        final TextView chip = new TextView(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = Math.round(8 * density);
        chip.setLayoutParams(cp);
        chip.setText(label);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.8f, 1.15f));
        chip.setTypeface(Typeface.create(
                active ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        chip.setTextColor(active ? 0xFFF8FAFC : 0xFF9BAAC0);
        chip.setPadding(Math.round(13 * density), Math.round(5 * density),
                Math.round(13 * density), Math.round(5 * density));
        chip.setFocusable(true);
        chip.setFocusableInTouchMode(false);
        chip.setClickable(true);
        chip.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(active ? 0x32FFFFFF : 0x14FFFFFF);
        normalBg.setCornerRadius(Math.round(16 * density));
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), active ? 0x52FFFFFF : 0x1AFFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(16 * density));

        chip.setBackground(normalBg);
        chip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                chip.setBackground(hasFocus ? focusBg : normalBg);
                chip.setTextColor(hasFocus ? 0xFF0B0E14 : (active ? 0xFFF8FAFC : 0xFF9BAAC0));
            }
        });
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentFilter != targetFilter) {
                    currentFilter = targetFilter;
                    reloadAppsGrid(false);
                }
            }
        });
        return chip;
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
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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
        updateMoveDotColor();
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
    public void onCardFocused(AppItem item, int glowColor) {
        if (ambientAuraDrawable != null && uiPrefs.isAmbientAuraEnabled()) {
            ambientAuraDrawable.animateToColor(glowColor);
        }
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
    public void onOttCardFocused(AppItem item, int glowColor) {
        if (ambientAuraDrawable != null && uiPrefs.isAmbientAuraEnabled()) {
            ambientAuraDrawable.animateToColor(glowColor);
        }
    }

    @Override
    public void onAddOttClick() {
        openOttChannelPicker();
    }

    @Override
    public void onWeatherUpdated() {
        reloadWidgets();
    }

    // SettingsDrawer callbacks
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
        if (moveZone != MoveZone.NONE) return;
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
                "Ana sayfadaki şeride uygulama ekleyin veya çıkarın",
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
