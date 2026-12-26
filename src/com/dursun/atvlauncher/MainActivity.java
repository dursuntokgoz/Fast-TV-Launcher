package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements
        CardViewFactory.CardCallbacks,
        OttWidgetFactory.OttCallbacks,
        WeatherWidgetHelper.WeatherCallback,
        SettingsDrawer.DrawerCallbacks {

    private static final long DOUBLE_HOME_WINDOW_MS = 1200L;
    private static final DecelerateInterpolator STAGE_INTERPOLATOR = new DecelerateInterpolator(1.8f);
    private static boolean bootAutoLaunchConsumed = false;

    private enum MoveZone {
        NONE, FAVORITES, ALL_APPS, OTT
    }

    private enum AllAppsFilter {
        ALL, FAVORITES, MEDIA, GAMES, TOOLS
    }

    private AppRepository repository;
    private UiPreferences uiPrefs;
    private TileCustomizationStore tileCustomStore;
    private CategoryManager categoryManager;
    private AppUsageTracker usageTracker;
    private FolderManager folderManager;
    private ProfileManager profileManager;
    private AppWidgetContainer widgetContainer;
    private SettingsDrawer settingsDrawer;
    private AmbientScreensaverOverlay screensaverOverlay;
    private View nightDimmerOverlay;
    private final Runnable idleScreensaverTask = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing() && !isDestroyed() && screensaverOverlay != null
                    && uiPrefs.getScreensaverTimeoutMs() > 0L) {
                if (liveShaderView != null) {
                    liveShaderView.onPause();
                }
                screensaverOverlay.show();
            }
        }
    };
    private String pendingBannerPkg = null;
    private Intent pendingShowcaseIntent = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();

    private long coldStartBeginMs = 0L;
    private long lastColdStartMs = 0L;
    private long lastResumeMs = 0L;
    private boolean allAppsDirty = true;
    private String lastWallpaperSignature = "";
    private String lastWidgetSignature = "";

    private LinearLayout bootAutoBanner;
    private TextView bootAutoBannerText;
    private Runnable pendingBootLaunchRunnable;

    private FrameLayout rootFrame;
    private LiveShaderWallpaperView liveShaderView;
    private CompanionWebServer companionWebServer;
    private IptvRepository iptvRepository;
    private android.app.Dialog webStudioDialog;
    private android.app.Dialog visualFolderDialog;
    private ImageView wallpaperView;
    private ImageView blurredWallpaperView;
    private View wallpaperScrim;
    private View ambientAuraView;
    private View googleTvBackdropScrim;
    private WallpaperManagerHelper.AmbientAuraDrawable ambientAuraDrawable;

    private LinearLayout foregroundLayout;
    private LinearLayout leftTopCluster;
    private LinearLayout classicLeftActionRail;
    private LinearLayout googleTvNavRail;
    private LinearLayout gtvSearchTab;
    private LinearLayout gtvHomeTab;
    private LinearLayout gtvLiveTab;
    private LinearLayout gtvAppsTab;
    private TextView gtvSearchTabLabel;
    private TextView gtvHomeTabLabel;
    private TextView gtvLiveTabLabel;
    private TextView gtvAppsTabLabel;
    private ImageView gtvSearchTabIcon;
    private LinearLayout gtvRightQuickRail;
    private View gtvHdmiBtn;
    private View topHomeSpacer;
    private LinearLayout heroWidgetContainer;
    private LinearLayout widgetAreaContainer;
    private LinearLayout homeDockContainer;
    private View homeSpacer;

    // Stage 2: Persistent header/search bar + scrollable grid container
    private LinearLayout allAppsStageContainer;
    private LinearLayout allAppsHeaderBar;
    private TextView allAppsTitleTv;
    private TextView hiddenModeBadgeTv;
    private TextView allAppsSortChip;
    private LinearLayout allAppsSearchBox;
    private EditText allAppsSearchInput;
    private ImageView allAppsSearchClearBtn;
    private LinearLayout allAppsFilterStrip;
    private ScrollView allAppsScrollView;
    private LinearLayout allAppsGridRows;

    private LinearLayout moveModeBanner;
    private View moveDotIndicator;
    private TextView moveHudTextView;
    private ImageView usbIconView;
    private ImageView btIconView;
    private ImageView netIconView;
    private View topRightDivider;
    private LinearLayout compactClockBox;
    private TextClock compactTimeClock;
    private TextView compactWeekdayTv;
    private TextView compactDateTv;
    private ImageView appsToggleIcon;
    private TextView appsToggleLabel;
    private View appsToggleBtn;
    private TextView micBtnLabel;
    private TextView settingsBtnLabel;
    private TextView hdmiBtnLabel;
    private View hdmiBtn;
    private final List<TextView> topCapsuleLabels = new ArrayList<>();

    private View firstHomeFocusTarget;
    private View firstDrawerFocusTarget;

    private Map<String, AppItem> cachedAppsMap;
    private boolean isAllAppsOpen = false;
    private AllAppsFilter currentFilter = AllAppsFilter.ALL;
    private String searchQuery = "";
    private boolean suppressSearchWatcher = false;
    private long lastHomeIntentMs = 0L;
    private boolean initialHomeFocusApplied = false;

    private MoveZone moveZone = MoveZone.NONE;
    private String movingPkg = null;
    private boolean packageReceiverRegistered = false;
    private boolean initialGridLoaded = false;
    private boolean pendingFullReload = false;
    private int asyncLoadGeneration = 0;

    private android.app.Dialog otaDownloadDialog;
    private OtaUpdateManager.DownloadHandle activeOtaHandle;
    private boolean otaWaitingUnknownSources = false;
    private TextView otaStatusViewRef;
    private TextView otaDetailViewRef;
    private TextView otaPermBtnRef;
    private TextView otaInstallBtnRef;
    private String otaVerifiedShortHash = "";
    private LinearLayout updateBannerPill;
    private TextView updateBannerTextView;
    private UpdateChecker.CheckResult pendingUpdateResult;
    private final Handler autoUpdateHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingAutoUpdateCheck;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isFinishing() || isDestroyed()) return;
            String action = (intent != null) ? intent.getAction() : null;
            Uri data = (intent != null) ? intent.getData() : null;
            String pkg = (data != null) ? data.getSchemeSpecificPart() : null;
            boolean replacing = (intent != null) && intent.getBooleanExtra(Intent.EXTRA_REPLACING, false);

            if (pkg != null && !pkg.isEmpty()) {
                AsyncAppLoader.removeCachedPackage(pkg);
                ColorExtractor.removeCachedPackage(pkg);
                if (Intent.ACTION_PACKAGE_REMOVED.equals(action) && replacing) {
                    // App upgrade in progress; wait for ACTION_PACKAGE_ADDED / ACTION_PACKAGE_REPLACED
                    return;
                }
                if (Intent.ACTION_PACKAGE_REMOVED.equals(action)) {
                    handlePackageUninstalled(pkg);
                    reloadAllAsync(false);
                } else if (Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(action)) {
                    if (cachedAppsMap != null && cachedAppsMap.containsKey(pkg)) {
                        handlePackageUninstalled(pkg);
                        reloadAllAsync(false);
                    } else {
                        repository.removePackageReferences(pkg);
                        categoryManager.removePackageFromCustomGroup(pkg);
                        tileCustomStore.resetCustomization(MainActivity.this, pkg);
                        if (usageTracker != null) usageTracker.removePackage(pkg);
                        if (folderManager != null) folderManager.removePackageFromAllFolders(pkg);
                        if (profileManager != null) profileManager.removePackage(pkg);
                        if (pkg.equals(uiPrefs.getBootAutoApp())) uiPrefs.setBootAutoApp("");
                    }
                } else {
                    reloadAllAsync(false);
                }
            } else {
                AsyncAppLoader.clearDrawableCache();
                ColorExtractor.clearAllCaches();
                reloadAllAsync(false);
            }
        }
    };

    private final BroadcastReceiver mediaReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateHardwareStatusIcons();
        }
    };

    private final BroadcastReceiver timeTickReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateCompactDateText();
            if (intent != null && Intent.ACTION_DATE_CHANGED.equals(intent.getAction())) {
                reloadWidgets();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        coldStartBeginMs = SystemClock.elapsedRealtime();
        super.onCreate(savedInstanceState);
        enableImmersiveFullscreen();

        repository = new AppRepository(this);
        uiPrefs = new UiPreferences(this);
        tileCustomStore = new TileCustomizationStore(this);
        categoryManager = new CategoryManager(this);
        usageTracker = new AppUsageTracker(this);
        folderManager = new FolderManager(this);
        profileManager = new ProfileManager(this);
        widgetContainer = new AppWidgetContainer(this, repository);
        iptvRepository = IptvRepository.getInstance(this);

        buildUi();
        settingsDrawer = new SettingsDrawer(
                this, rootFrame, repository, uiPrefs, widgetContainer, this, this);
        screensaverOverlay = new AmbientScreensaverOverlay(this, rootFrame, uiPrefs);
        screensaverOverlay.setOnUserDismissListener(new Runnable() {
            @Override
            public void run() {
                if (liveShaderView != null) {
                    liveShaderView.onResume();
                }
                resetScreensaverIdleTimer();
            }
        });
        applyNightDimmer();

        pendingShowcaseIntent = getIntent();
        registerPackageReceiver();
        reloadAllAsync(false);
        WeatherWidgetHelper.ensureWeatherFresh(this, uiPrefs, false, this);
        OtaUpdateManager.cleanupStaleFilesAsync(this);
    }

    private void registerSystemReceiverCompat(BroadcastReceiver receiver, IntentFilter filter) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Method m = Context.class.getMethod(
                        "registerReceiver", BroadcastReceiver.class, IntentFilter.class, int.class);
                m.invoke(this, receiver, filter, 2); // Context.RECEIVER_EXPORTED
                return;
            } catch (Exception ignored) {}
        }
        registerReceiver(receiver, filter);
    }

    private void registerPackageReceiver() {
        if (packageReceiverRegistered) return;
        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addDataScheme("package");
        registerSystemReceiverCompat(packageReceiver, pkgFilter);
        packageReceiverRegistered = true;
    }

    private void handlePackageUninstalled(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        AsyncAppLoader.removeCachedPackage(pkg);
        ColorExtractor.removeCachedPackage(pkg);
        repository.removePackageReferences(pkg);
        categoryManager.removePackageFromCustomGroup(pkg);
        tileCustomStore.resetCustomization(this, pkg);
        if (usageTracker != null) usageTracker.removePackage(pkg);
        if (folderManager != null) folderManager.removePackageFromAllFolders(pkg);
        if (profileManager != null) profileManager.removePackage(pkg);
        if (pkg.equals(uiPrefs.getBootAutoApp())) uiPrefs.setBootAutoApp("");

        if (cachedAppsMap != null) {
            cachedAppsMap.remove(pkg);
        }
        if (movingPkg != null && movingPkg.equals(pkg)) {
            moveZone = MoveZone.NONE;
            movingPkg = null;
            if (moveModeBanner != null) {
                moveModeBanner.setVisibility(View.GONE);
            }
        }
        reloadWidgets();
        reloadAppsGrid(false);
        if (settingsDrawer != null && settingsDrawer.isOpen()) {
            settingsDrawer.refreshCurrentPage();
        }
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        bgExecutor.shutdownNow();
        cancelPendingBootAutoLaunch();
        if (ambientAuraDrawable != null) {
            ambientAuraDrawable.cancel();
        }
        if (screensaverOverlay != null) {
            screensaverOverlay.dismiss();
        }
        stopCompanionWebServer();
        cancelAndDismissOtaDialog();
        if (visualFolderDialog != null && visualFolderDialog.isShowing()) {
            try { visualFolderDialog.dismiss(); } catch (Exception ignored) {}
            visualFolderDialog = null;
        }
        detachLiveShaderView();
        if (packageReceiverRegistered) {
            try { unregisterReceiver(packageReceiver); } catch (IllegalArgumentException ignored) {}
            packageReceiverRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        AsyncAppLoader.trimMemory(level);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            enableImmersiveFullscreen();
            if (!initialHomeFocusApplied && !isAllAppsOpen
                    && (settingsDrawer == null || !settingsDrawer.isOpen())
                    && firstHomeFocusTarget != null) {
                initialHomeFocusApplied = true;
                firstHomeFocusTarget.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAllAppsOpen && (settingsDrawer == null || !settingsDrawer.isOpen())
                                && firstHomeFocusTarget != null) {
                            firstHomeFocusTarget.requestFocus();
                        }
                    }
                }, 150);
            }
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
        if (screensaverOverlay != null && screensaverOverlay.isActive()) {
            screensaverOverlay.dismiss();
        }
        if (widgetContainer != null) widgetContainer.stopListening();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == TileCustomizationStore.REQ_PICK_TILE_BANNER) {
            String targetPkg = pendingBannerPkg;
            pendingBannerPkg = null;
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null && targetPkg != null) {
                if (tileCustomStore.saveCustomBannerFromUri(this, targetPkg, data.getData())) {
                    Toast.makeText(this, L10n.t(uiPrefs, "banner_applied"), Toast.LENGTH_SHORT).show();
                    reloadAll(false);
                } else {
                    Toast.makeText(this, L10n.t(uiPrefs, "banner_load_failed"), Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
        if (BackupRestoreManager.handleActivityResult(this, requestCode, resultCode, data, tileCustomStore,
                new Runnable() {
                    @Override
                    public void run() {
                        applyAfterBackupRestore();
                    }
                })) {
            return;
        }
        if (WallpaperManagerHelper.handleActivityResult(this, requestCode, resultCode, data, uiPrefs)) {
            applyBackground();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.openWallpaper(false);
            }
            return;
        }
        if (widgetContainer != null && widgetContainer.handleActivityResult(requestCode, resultCode, data)) {
            reloadWidgets();
            reloadAppsGrid(false);
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.refreshCurrentPage();
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (screensaverOverlay != null && screensaverOverlay.isActive()) {
            screensaverOverlay.dismiss();
            if (liveShaderView != null) {
                liveShaderView.onResume();
            }
            resetScreensaverIdleTimer();
        }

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

        if (intent.getBooleanExtra("demo_screensaver", false)) {
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            onLaunchScreensaver();
            return true;
        }
        if (intent.getBooleanExtra("demo_diagnostics", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            onOpenDiagnostics();
            return true;
        }
        if (intent.getBooleanExtra("demo_update_check", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            String curVer = UpdateChecker.getCurrentVersionName(this);
            showUpdateResultDialog(new UpdateChecker.CheckResult(
                    UpdateChecker.Status.UP_TO_DATE,
                    curVer,
                    curVer,
                    "Fast TV Launcher v" + curVer,
                    "",
                    UpdateChecker.REPO_RELEASES_URL,
                    "",
                    "",
                    0L,
                    "",
                    ""));
            return true;
        }
        if (intent.getBooleanExtra("demo_update_available", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            String curVer = UpdateChecker.getCurrentVersionName(this);
            showUpdateResultDialog(new UpdateChecker.CheckResult(
                    UpdateChecker.Status.UPDATE_AVAILABLE,
                    curVer,
                    "99.0",
                    "Fast TV Launcher v99.0",
                    "In-App OTA SHA-256 verified update preview",
                    UpdateChecker.REPO_RELEASES_URL,
                    "Fast-TV-Launcher-v99.0.apk",
                    UpdateChecker.REPO_RELEASES_URL + "/download/v99.0/Fast-TV-Launcher-v99.0.apk",
                    1600000L,
                    UpdateChecker.REPO_RELEASES_URL + "/download/v99.0/SHA256SUMS.txt",
                    ""));
            return true;
        }
        if (intent.getBooleanExtra("demo_reset_hidden", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            repository.clearHidden();
            uiPrefs.setShowHiddenApps(false);
            clearSearchQueryQuietly();
            currentFilter = AllAppsFilter.ALL;
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            reloadAll(false);
            setStage(false, false);
            return true;
        }
        if (intent.getBooleanExtra("demo_hidden_options", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            List<AppItem> hidden = repository.getHiddenAppItems(cachedAppsMap);
            if (!hidden.isEmpty()) {
                setStage(true, false);
                onAppOptions(hidden.get(0));
            }
            return true;
        }
        if (intent.getBooleanExtra("demo_hidden_flow", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            clearSearchQueryQuietly();
            currentFilter = AllAppsFilter.ALL;
            if (cachedAppsMap == null) cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
            String demoPkg = null;
            List<AppItem> visible = repository.getOrderedVisibleApps(cachedAppsMap);
            for (AppItem a : visible) {
                if (!a.isFavorite) {
                    demoPkg = a.packageName;
                    break;
                }
            }
            if (demoPkg != null) {
                repository.hidePackage(demoPkg);
            }
            uiPrefs.setShowHiddenApps(true);
            isAllAppsOpen = true;
            reloadAll(false);
            setStage(true, false);
            return true;
        }
        String demoSearch = intent.getStringExtra("demo_search_query");
        if (demoSearch != null) {
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            currentFilter = AllAppsFilter.ALL;
            rebuildFilterChips(getResources().getDisplayMetrics().density, false);
            isAllAppsOpen = true;
            if (allAppsSearchInput != null) {
                allAppsSearchInput.setText(demoSearch);
                allAppsSearchInput.setSelection(demoSearch.length());
            }
            setStage(true, false);
            return true;
        }
        if (intent.getBooleanExtra("demo_visual_folder", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            if (cachedAppsMap == null) cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
            String demoFolder = "Sinema";
            folderManager.createFolder(demoFolder);
            List<AppItem> vis = repository.getOrderedVisibleApps(cachedAppsMap);
            int added = 0;
            for (AppItem a : vis) {
                if (added >= 4) break;
                List<AppItem> cur = folderManager.getFolderAppItems(demoFolder, cachedAppsMap);
                boolean has = false;
                for (AppItem c : cur) {
                    if (c.packageName.equals(a.packageName)) { has = true; break; }
                }
                if (!has) folderManager.togglePackageInFolder(demoFolder, a.packageName);
                added++;
            }
            isAllAppsOpen = true;
            clearSearchQueryQuietly();
            currentFilter = AllAppsFilter.ALL;
            rebuildAllAppsGridOnly(false);
            setStage(true, false);
            if (intent.getBooleanExtra("open_folder_dialog", false)) {
                showFolderDetailDialog(demoFolder);
            }
            return true;
        }
        if (intent.getBooleanExtra("demo_web_studio", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            setStage(false, false);
            onOpenWebStudio();
            return true;
        }
        if (intent.getBooleanExtra("demo_iptv_player", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            openIptvPlayer(null);
            return true;
        }
        if (intent.getBooleanExtra("demo_google_tv", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            uiPrefs.setHomeLayout(UiPreferences.HOME_LAYOUT_GOOGLE_TV);
            if (intent.getBooleanExtra("demo_circle_cards", false)) {
                uiPrefs.setCardAspect(UiPreferences.ASPECT_CIRCLE);
            }
            onAppearanceChanged();
            setStage(false, false);
            return true;
        }
        if (intent.getBooleanExtra("demo_cinema_ambient", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            uiPrefs.setScreensaverStyle(UiPreferences.SCREENSAVER_STYLE_CINEMA);
            setStage(false, false);
            onLaunchScreensaver();
            return true;
        }
        int demoShader = intent.getIntExtra("demo_live_shader", -1);
        if (demoShader >= 0) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            exitMoveMode();
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            uiPrefs.setLiveShaderMode(demoShader);
            if (demoShader != LiveShaderWallpaperView.SHADER_OFF) {
                uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
            }
            applyBackground();
            setStage(false, false);
            return true;
        }
        if (intent.getBooleanExtra("open_system", false)) {
            exitMoveMode();
            setStage(false, false);
            openSettingsWithOptionalPin(new Runnable() {
                @Override
                public void run() {
                    if (settingsDrawer != null) {
                        settingsDrawer.openSystem(false);
                    }
                }
            });
            return true;
        }
        if (intent.getBooleanExtra("open_wallpaper", false)) {
            exitMoveMode();
            setStage(false, false);
            openSettingsWithOptionalPin(new Runnable() {
                @Override
                public void run() {
                    if (settingsDrawer != null) {
                        settingsDrawer.openWallpaper(false);
                    }
                }
            });
            return true;
        }
        if (intent.getBooleanExtra("open_appearance", false)) {
            exitMoveMode();
            setStage(false, false);
            openSettingsWithOptionalPin(new Runnable() {
                @Override
                public void run() {
                    if (settingsDrawer != null) {
                        settingsDrawer.openAppearance(false);
                    }
                }
            });
            return true;
        }
        if (intent.getBooleanExtra("open_settings", false)) {
            exitMoveMode();
            setStage(false, false);
            openSettingsWithOptionalPin(new Runnable() {
                @Override
                public void run() {
                    if (settingsDrawer != null) {
                        settingsDrawer.open(false);
                    }
                }
            });
            return true;
        }
        if (intent.getBooleanExtra("demo_move_mode", false)) {
            if (uiPrefs.isPinEnabled()) {
                return true;
            }
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.closeImmediate();
            }
            clearSearchQueryQuietly();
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
            clearSearchQueryQuietly();
            currentFilter = AllAppsFilter.ALL;
            isAllAppsOpen = true;
            rebuildFilterChips(getResources().getDisplayMetrics().density, false);
            rebuildAllAppsGridOnly(false);
            setStage(true, false);
            return true;
        }
        return false;
    }

    @Override
    protected void onResume() {
        long t0 = SystemClock.elapsedRealtime();
        super.onResume();
        updateNetworkStatus();
        updateHardwareStatusIcons();
        applyBackgroundIfChanged();
        if (liveShaderView != null && (screensaverOverlay == null || !screensaverOverlay.isActive())) {
            liveShaderView.onResume();
        }
        DynamicWallpaperEngine.ensureBingWallpaperFresh(this, uiPrefs, false, new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && !isDestroyed()) {
                    applyBackground();
                }
            }
        });
        updateTopClockVisibility();
        updateCompactDateText();
        updateTopBarTypography();
        reloadWidgetsIfChanged();
        WeatherWidgetHelper.ensureWeatherFresh(this, uiPrefs, false, this);
        if (initialGridLoaded) {
            syncInstalledPackagesIfChangedAsync();
        }
        if (otaWaitingUnknownSources && otaDownloadDialog != null && otaDownloadDialog.isShowing()
                && OtaUpdateManager.canInstallPackages(this)) {
            otaWaitingUnknownSources = false;
            boolean launched = OtaUpdateManager.launchPackageInstaller(this);
            if (otaStatusViewRef != null) {
                otaStatusViewRef.setText(L10n.t(uiPrefs, launched ? "ota_installing" : "ota_permission_granted"));
            }
            if (otaDetailViewRef != null) {
                otaDetailViewRef.setText(otaVerifiedShortHash);
            }
            if (otaPermBtnRef != null) {
                otaPermBtnRef.setVisibility(View.GONE);
            }
            if (otaInstallBtnRef != null) {
                otaInstallBtnRef.requestFocus();
            }
        }
        scheduleSilentUpdateCheck();

        IntentFilter timeFilter = new IntentFilter();
        timeFilter.addAction(Intent.ACTION_TIME_TICK);
        timeFilter.addAction(Intent.ACTION_DATE_CHANGED);
        registerSystemReceiverCompat(timeTickReceiver, timeFilter);

        IntentFilter mediaFilter = new IntentFilter();
        mediaFilter.addAction(Intent.ACTION_MEDIA_MOUNTED);
        mediaFilter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        mediaFilter.addAction(Intent.ACTION_MEDIA_EJECT);
        mediaFilter.addDataScheme("file");
        registerSystemReceiverCompat(mediaReceiver, mediaFilter);
        resetScreensaverIdleTimer();
        lastResumeMs = SystemClock.elapsedRealtime() - t0;
    }

    private String computeWallpaperSignature(long customMod) {
        return uiPrefs.isCustomWallpaperEnabled() + "|" + customMod + "|" + repository.getThemeIndex()
                + "|" + uiPrefs.getScrimLevel() + "|" + uiPrefs.isAmbientAuraEnabled()
                + "|" + uiPrefs.isDrawerBlurEnabled()
                + "|" + uiPrefs.getDynamicWallpaperMode() + "|" + uiPrefs.getBingLastFetchMs()
                + "|" + uiPrefs.getLiveShaderMode();
    }

    private String computeWallpaperSignature() {
        File customWp = uiPrefs.getCustomWallpaperFile();
        long customMod = (uiPrefs.isCustomWallpaperEnabled() && customWp.exists()) ? customWp.lastModified() : 0L;
        return computeWallpaperSignature(customMod);
    }

    private void applyBackgroundIfChanged() {
        if (!uiPrefs.isCustomWallpaperEnabled()) {
            String sig = computeWallpaperSignature(0L);
            if (!sig.equals(lastWallpaperSignature)) {
                applyBackground();
            }
            return;
        }
        final File customWp = uiPrefs.getCustomWallpaperFile();
        if (bgExecutor.isShutdown()) return;
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final long customMod = customWp.exists() ? customWp.lastModified() : 0L;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        String sig = computeWallpaperSignature(customMod);
                        if (!sig.equals(lastWallpaperSignature)) {
                            applyBackground();
                        }
                    }
                });
            }
        });
    }

    private String computeWidgetSignature() {
        return uiPrefs.getClockMode() + "|" + uiPrefs.getClockStyle() + "|" + uiPrefs.isClock12Hour()
                + "|" + uiPrefs.isWeatherEnabled() + "|" + uiPrefs.isFahrenheit()
                + "|" + uiPrefs.getWeatherCity() + "|" + uiPrefs.getWeatherTimestamp()
                + "|" + uiPrefs.getFontSizeIndex() + "|" + uiPrefs.getLanguageMode()
                + "|" + repository.isOttWidgetEnabled() + "|" + repository.isSysInfoWidgetEnabled()
                + "|" + repository.getSavedAppWidgetId() + "|" + uiPrefs.getHomeLayout()
                + "|" + (profileManager != null && profileManager.isKidsMode())
                + "|" + (moveZone == MoveZone.OTT ? movingPkg : "");
    }

    private void reloadWidgetsIfChanged() {
        String sig = computeWidgetSignature();
        if (!sig.equals(lastWidgetSignature)) {
            reloadWidgets();
        }
    }

    @Override
    protected void onPause() {
        mainHandler.removeCallbacks(idleScreensaverTask);
        if (pendingAutoUpdateCheck != null) {
            autoUpdateHandler.removeCallbacks(pendingAutoUpdateCheck);
        }
        cancelPendingBootAutoLaunch();
        if (liveShaderView != null) {
            liveShaderView.onPause();
        }
        super.onPause();
        try { unregisterReceiver(timeTickReceiver); } catch (IllegalArgumentException ignored) {}
        try { unregisterReceiver(mediaReceiver); } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        resetScreensaverIdleTimer();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (screensaverOverlay != null && screensaverOverlay.isActive()) {
            if (event != null && event.getAction() == KeyEvent.ACTION_DOWN) {
                screensaverOverlay.dismiss();
                if (liveShaderView != null) {
                    liveShaderView.onResume();
                }
                resetScreensaverIdleTimer();
            }
            return true;
        }
        resetScreensaverIdleTimer();
        return super.dispatchKeyEvent(event);
    }

    private void resetScreensaverIdleTimer() {
        mainHandler.removeCallbacks(idleScreensaverTask);
        if (uiPrefs == null) return;
        long timeoutMs = uiPrefs.getScreensaverTimeoutMs();
        if (timeoutMs > 0L) {
            mainHandler.postDelayed(idleScreensaverTask, timeoutMs);
        }
    }

    private void applyNightDimmer() {
        if (nightDimmerOverlay == null) return;
        int mode = uiPrefs.getNightDimmerMode();
        if (mode == UiPreferences.DIMMER_NIGHT) {
            nightDimmerOverlay.setBackgroundColor(0x28140902);
            nightDimmerOverlay.setVisibility(View.VISIBLE);
        } else if (mode == UiPreferences.DIMMER_CINEMA) {
            nightDimmerOverlay.setBackgroundColor(0x4C04060A);
            nightDimmerOverlay.setVisibility(View.VISIBLE);
        } else {
            nightDimmerOverlay.setVisibility(View.GONE);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (AssistantHelper.isAssistantKey(keyCode)) {
            AssistantHelper.launchAssistant(this);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_SETTINGS && moveZone == MoveZone.NONE) {
            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                settingsDrawer.close();
            } else {
                openSettingsWithOptionalPin();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU
                && moveZone == MoveZone.NONE
                && (settingsDrawer == null || !settingsDrawer.isOpen())) {
            openSettingsWithOptionalPin();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_PROG_RED
                || keyCode == KeyEvent.KEYCODE_PROG_GREEN
                || keyCode == KeyEvent.KEYCODE_PROG_YELLOW
                || keyCode == KeyEvent.KEYCODE_PROG_BLUE) {
            if (moveZone == MoveZone.NONE && (settingsDrawer == null || !settingsDrawer.isOpen())) {
                int slot = (keyCode == KeyEvent.KEYCODE_PROG_RED) ? 0
                        : (keyCode == KeyEvent.KEYCODE_PROG_GREEN ? 1
                        : (keyCode == KeyEvent.KEYCODE_PROG_YELLOW ? 2 : 3));
                int action = uiPrefs.getColorKeyAction(slot);
                if (executeRemoteShortcutAction(action)) {
                    return true;
                }
            }
        }
        if (isAllAppsOpen
                && moveZone == MoveZone.NONE
                && (settingsDrawer == null || !settingsDrawer.isOpen())
                && allAppsSearchInput != null
                && !allAppsSearchInput.hasFocus()) {
            if (keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z) {
                char ch = (char) ('a' + (keyCode - KeyEvent.KEYCODE_A));
                allAppsSearchInput.requestFocus();
                allAppsSearchInput.append(String.valueOf(ch));
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (cancelPendingBootAutoLaunch()) return;
        if (settingsDrawer != null && settingsDrawer.handleBack()) return;
        if (moveZone != MoveZone.NONE) {
            exitMoveMode();
            return;
        }
        if (isAllAppsOpen && !searchQuery.isEmpty()) {
            clearSearchQueryAndFocusGrid();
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

    private void hideSoftKeyboard() {
        if (allAppsSearchInput == null) return;
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(allAppsSearchInput.getWindowToken(), 0);
            }
        } catch (Exception ignored) {}
    }

    private void clearSearchQueryQuietly() {
        searchQuery = "";
        if (allAppsSearchInput != null && allAppsSearchInput.getText().length() > 0) {
            suppressSearchWatcher = true;
            try {
                allAppsSearchInput.setText("");
            } finally {
                suppressSearchWatcher = false;
            }
        }
        if (allAppsSearchClearBtn != null) {
            allAppsSearchClearBtn.setVisibility(View.GONE);
        }
    }

    private void clearSearchQueryAndFocusGrid() {
        hideSoftKeyboard();
        clearSearchQueryQuietly();
        rebuildAllAppsGridOnly(false);
        if (firstDrawerFocusTarget != null) {
            firstDrawerFocusTarget.requestFocus();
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
        hideSoftKeyboard();

        if (openAllApps) {
            if (allAppsDirty) {
                rebuildFilterChips(density, false);
                rebuildAllAppsGridOnly(false);
                allAppsDirty = false;
            }
            // Reveal destination stage BEFORE hiding source stage so clearChildFocus never bounces to topBar
            allAppsStageContainer.setVisibility(View.VISIBLE);
            allAppsScrollView.scrollTo(0, 0);
            if (firstHomeFocusTarget != null) {
                firstHomeFocusTarget.setFocusedByDefault(false);
            }
            if (firstDrawerFocusTarget != null) {
                firstDrawerFocusTarget.setFocusedByDefault(true);
            }
            if (moveZone == MoveZone.NONE
                    && (settingsDrawer == null || !settingsDrawer.isOpen())
                    && firstDrawerFocusTarget != null) {
                firstDrawerFocusTarget.requestFocus();
                final View drawerTarget = firstDrawerFocusTarget;
                drawerTarget.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isAllAppsOpen && moveZone == MoveZone.NONE
                                && (settingsDrawer == null || !settingsDrawer.isOpen())
                                && (allAppsSearchInput == null || !allAppsSearchInput.hasFocus())
                                && drawerTarget == firstDrawerFocusTarget) {
                            drawerTarget.requestFocus();
                        }
                    }
                });
            }
            topHomeSpacer.setVisibility(View.GONE);
            homeSpacer.setVisibility(View.GONE);
            heroWidgetContainer.setVisibility(View.GONE);
            widgetAreaContainer.setVisibility(View.GONE);
            homeDockContainer.setVisibility(View.GONE);
            if (appsToggleIcon != null) {
                appsToggleIcon.setImageResource(R.drawable.ic_home);
            }
            if (appsToggleLabel != null) {
                appsToggleLabel.setText(L10n.t(uiPrefs, "home"));
            }
            boolean turbo = uiPrefs.isTurboActive();
            if (animate && !turbo) {
                allAppsStageContainer.setAlpha(0f);
                allAppsStageContainer.setTranslationY(16 * density);
                allAppsStageContainer.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(180)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            } else {
                allAppsStageContainer.setAlpha(1f);
                allAppsStageContainer.setTranslationY(0f);
            }
            updateGoogleTvChromeState();
        } else {
            boolean gtv = uiPrefs.isGoogleTvLayout();
            topHomeSpacer.setVisibility(gtv ? View.GONE : View.VISIBLE);
            homeSpacer.setVisibility(gtv ? View.GONE : View.VISIBLE);
            heroWidgetContainer.setVisibility(gtv ? View.GONE : View.VISIBLE);
            widgetAreaContainer.setVisibility(
                    (!gtv && widgetAreaContainer.getChildCount() > 0) ? View.VISIBLE : View.GONE);
            LinearLayout.LayoutParams dockLp = (LinearLayout.LayoutParams) homeDockContainer.getLayoutParams();
            if (dockLp != null) {
                dockLp.height = gtv ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT;
                dockLp.weight = gtv ? 1f : 0f;
                homeDockContainer.setLayoutParams(dockLp);
            }
            homeDockContainer.setVisibility(View.VISIBLE);
            if (firstDrawerFocusTarget != null) {
                firstDrawerFocusTarget.setFocusedByDefault(false);
            }
            if (firstHomeFocusTarget != null) {
                firstHomeFocusTarget.setFocusedByDefault(true);
            }
            if (moveZone == MoveZone.NONE
                    && (settingsDrawer == null || !settingsDrawer.isOpen())
                    && firstHomeFocusTarget != null) {
                firstHomeFocusTarget.requestFocus();
                final View homeTarget = firstHomeFocusTarget;
                homeTarget.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAllAppsOpen && moveZone == MoveZone.NONE
                                && (settingsDrawer == null || !settingsDrawer.isOpen())
                                && homeTarget == firstHomeFocusTarget) {
                            homeTarget.requestFocus();
                        }
                    }
                });
            }
            allAppsStageContainer.setVisibility(View.GONE);
            if (appsToggleIcon != null) {
                appsToggleIcon.setImageResource(R.drawable.ic_apps);
            }
            if (appsToggleLabel != null) {
                appsToggleLabel.setText(L10n.t(uiPrefs, "apps"));
            }
            updateGoogleTvChromeState();
            boolean turbo = uiPrefs.isTurboActive();
            if (animate && !turbo) {
                homeDockContainer.setAlpha(0f);
                homeDockContainer.setTranslationY(12 * density);
                homeDockContainer.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(180)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            } else {
                homeDockContainer.setAlpha(1f);
                homeDockContainer.setTranslationY(0f);
            }
        }
    }

    private void buildUi() {
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(44 * density);
        int padTop = Math.round(14 * density);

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
        wallpaperScrim.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        wallpaperScrim.setVisibility(View.GONE);
        rootFrame.addView(wallpaperScrim);

        boolean auraActive = uiPrefs.isAmbientAuraEnabled() && !uiPrefs.isTurboActive();
        ambientAuraDrawable = new WallpaperManagerHelper.AmbientAuraDrawable();
        ambientAuraDrawable.setEnabled(auraActive);
        ambientAuraView = new View(this);
        ambientAuraView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ambientAuraView.setBackground(ambientAuraDrawable);
        ambientAuraView.setVisibility(auraActive ? View.VISIBLE : View.GONE);
        rootFrame.addView(ambientAuraView);

        // Google TV cinematic dark gradient backdrop (blends top wallpaper cleanly into #0E1014 shelves)
        googleTvBackdropScrim = new View(this);
        googleTvBackdropScrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        GradientDrawable gtvScrimBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x420E1014, 0xCC0E1014, 0xF50E1014});
        googleTvBackdropScrim.setBackground(gtvScrimBg);
        googleTvBackdropScrim.setClickable(false);
        googleTvBackdropScrim.setFocusable(false);
        googleTvBackdropScrim.setVisibility(uiPrefs.isGoogleTvLayout() ? View.VISIBLE : View.GONE);
        rootFrame.addView(googleTvBackdropScrim);

        foregroundLayout = new LinearLayout(this);
        foregroundLayout.setOrientation(LinearLayout.VERTICAL);
        foregroundLayout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        foregroundLayout.setClipChildren(false);
        foregroundLayout.setClipToPadding(false);

        // Borderless crisp top bar matching reference architecture (NO clunky dark pill box)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(padH, padTop, padH, Math.round(4 * density));
        topBar.setClipChildren(false);
        topBar.setClipToPadding(false);

        // Left borderless cluster: minimalist white launcher emblem + borderless remote shortcuts
        leftTopCluster = new LinearLayout(this);
        leftTopCluster.setOrientation(LinearLayout.HORIZONTAL);
        leftTopCluster.setGravity(Gravity.CENTER_VERTICAL);
        leftTopCluster.setClipChildren(false);
        leftTopCluster.setClipToPadding(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = Math.round(6 * density);
        leftTopCluster.setLayoutParams(clp);

        ImageView brandMark = new ImageView(this);
        int markSz = Math.round(26 * density);
        LinearLayout.LayoutParams bmp = new LinearLayout.LayoutParams(markSz, markSz);
        bmp.rightMargin = Math.round(12 * density);
        brandMark.setLayoutParams(bmp);
        brandMark.setImageResource(R.drawable.ic_launcher_mark);
        brandMark.setFocusable(false);
        brandMark.setFocusableInTouchMode(false);
        brandMark.setClickable(false);
        brandMark.setDefaultFocusHighlightEnabled(false);
        leftTopCluster.addView(brandMark);

        topCapsuleLabels.clear();

        classicLeftActionRail = new LinearLayout(this);
        LinearLayout leftActionRail = classicLeftActionRail;
        leftActionRail.setOrientation(LinearLayout.HORIZONTAL);
        leftActionRail.setGravity(Gravity.CENTER_VERTICAL);
        leftActionRail.setClipChildren(false);
        leftActionRail.setClipToPadding(false);
        leftActionRail.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftActionRail.setPadding(
                Math.round(3 * density), Math.round(2 * density),
                Math.round(3 * density), Math.round(2 * density));
        GradientDrawable railBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x28070B12, 0x3805080F});
        railBg.setCornerRadius(Math.round(16 * density));
        railBg.setStroke(Math.max(1, Math.round(0.85f * density)), 0x16FFFFFF);
        leftActionRail.setBackground(railBg);

        ImageView[] toggleIconHolder = new ImageView[1];
        TextView[] toggleLabelHolder = new TextView[1];
        appsToggleBtn = createBorderlessActionButton(
                R.drawable.ic_apps, L10n.t(uiPrefs, "apps"), density, toggleIconHolder, toggleLabelHolder);
        appsToggleIcon = toggleIconHolder[0];
        appsToggleLabel = toggleLabelHolder[0];
        appsToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                setStage(!isAllAppsOpen, true);
            }
        });
        leftActionRail.addView(appsToggleBtn);

        TextView[] micLabelHolder = new TextView[1];
        View micBtn = createBorderlessActionButton(
                R.drawable.ic_mic, L10n.t(uiPrefs, "assistant"), density, null, micLabelHolder);
        micBtnLabel = micLabelHolder[0];
        ((LinearLayout.LayoutParams) micBtn.getLayoutParams()).leftMargin = Math.round(2 * density);
        micBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AssistantHelper.launchAssistant(MainActivity.this);
            }
        });
        leftActionRail.addView(micBtn);

        TextView[] hdmiLabelHolder = new TextView[1];
        hdmiBtn = createBorderlessActionButton(
                R.drawable.ic_hdmi, L10n.t(uiPrefs, "inputs"), density, null, hdmiLabelHolder);
        hdmiBtnLabel = hdmiLabelHolder[0];
        ((LinearLayout.LayoutParams) hdmiBtn.getLayoutParams()).leftMargin = Math.round(2 * density);
        hdmiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                TvInputHelper.showInputSwitcherDialog(MainActivity.this, uiPrefs);
            }
        });
        hdmiBtn.setVisibility(TvInputHelper.hasPassthroughInputs(this) ? View.VISIBLE : View.GONE);
        leftActionRail.addView(hdmiBtn);

        TextView[] settingsLabelHolder = new TextView[1];
        View settingsBtn = createBorderlessActionButton(
                R.drawable.ic_settings, L10n.t(uiPrefs, "customize"), density, null, settingsLabelHolder);
        settingsBtnLabel = settingsLabelHolder[0];
        ((LinearLayout.LayoutParams) settingsBtn.getLayoutParams()).leftMargin = Math.round(2 * density);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                if (settingsDrawer != null) {
                    if (settingsDrawer.isOpen()) {
                        settingsDrawer.close();
                    } else {
                        openSettingsWithOptionalPin();
                    }
                }
            }
        });
        leftActionRail.addView(settingsBtn);

        leftTopCluster.addView(leftActionRail);

        // Google TV Material 3 TV Top Navigation Tabs (Search · Home · Live TV · Apps)
        googleTvNavRail = new LinearLayout(this);
        googleTvNavRail.setOrientation(LinearLayout.HORIZONTAL);
        googleTvNavRail.setGravity(Gravity.CENTER_VERTICAL);
        googleTvNavRail.setClipChildren(false);
        googleTvNavRail.setClipToPadding(false);
        googleTvNavRail.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView[] searchLblRef = new TextView[1];
        ImageView[] searchIcoRef = new ImageView[1];
        gtvSearchTab = GoogleTvHeroBuilder.createNavTabPill(
                this, uiPrefs, R.drawable.ic_search, L10n.t(uiPrefs, "nav_search"),
                density, searchLblRef, searchIcoRef);
        gtvSearchTabLabel = searchLblRef[0];
        gtvSearchTabIcon = searchIcoRef[0];
        gtvSearchTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                setStage(true, true);
                if (allAppsSearchInput != null) {
                    allAppsSearchInput.post(new Runnable() {
                        @Override
                        public void run() {
                            if (allAppsSearchInput != null) allAppsSearchInput.requestFocus();
                        }
                    });
                }
            }
        });
        googleTvNavRail.addView(gtvSearchTab);

        TextView[] homeLblRef = new TextView[1];
        gtvHomeTab = GoogleTvHeroBuilder.createNavTabPill(
                this, uiPrefs, 0, L10n.t(uiPrefs, "nav_home"), density, homeLblRef, null);
        gtvHomeTabLabel = homeLblRef[0];
        ((LinearLayout.LayoutParams) gtvHomeTab.getLayoutParams()).leftMargin = Math.round(6 * density);
        gtvHomeTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                if (isAllAppsOpen) {
                    setStage(false, true);
                } else if (firstHomeFocusTarget != null) {
                    firstHomeFocusTarget.requestFocus();
                }
            }
        });
        googleTvNavRail.addView(gtvHomeTab);

        TextView[] liveLblRef = new TextView[1];
        gtvLiveTab = GoogleTvHeroBuilder.createNavTabPill(
                this, uiPrefs, 0, L10n.t(uiPrefs, "nav_live_tv"), density, liveLblRef, null);
        gtvLiveTabLabel = liveLblRef[0];
        ((LinearLayout.LayoutParams) gtvLiveTab.getLayoutParams()).leftMargin = Math.round(6 * density);
        gtvLiveTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                if (iptvRepository != null && iptvRepository.getChannelCount() > 0) {
                    Intent intent = new Intent(MainActivity.this, IptvPlayerActivity.class);
                    intent.putExtra(IptvPlayerActivity.EXTRA_OPEN_CHANNEL_LIST, true);
                    startActivity(intent);
                } else {
                    onOpenIptvSetup();
                }
            }
        });
        googleTvNavRail.addView(gtvLiveTab);

        TextView[] appsLblRef = new TextView[1];
        gtvAppsTab = GoogleTvHeroBuilder.createNavTabPill(
                this, uiPrefs, 0, L10n.t(uiPrefs, "nav_apps"), density, appsLblRef, null);
        gtvAppsTabLabel = appsLblRef[0];
        ((LinearLayout.LayoutParams) gtvAppsTab.getLayoutParams()).leftMargin = Math.round(6 * density);
        gtvAppsTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                if (!isAllAppsOpen) {
                    setStage(true, true);
                } else if (firstDrawerFocusTarget != null) {
                    firstDrawerFocusTarget.requestFocus();
                }
            }
        });
        googleTvNavRail.addView(gtvAppsTab);

        googleTvNavRail.setVisibility(View.GONE);
        leftTopCluster.addView(googleTvNavRail);
        topBar.addView(leftTopCluster);

        // Center Live Move Mode HUD pill
        FrameLayout centerBannerSlot = new FrameLayout(this);
        centerBannerSlot.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        centerBannerSlot.setClipChildren(false);
        centerBannerSlot.setClipToPadding(false);
        moveModeBanner = new LinearLayout(this);
        moveModeBanner.setOrientation(LinearLayout.HORIZONTAL);
        moveModeBanner.setGravity(Gravity.CENTER_VERTICAL);
        moveModeBanner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        moveModeBanner.setPadding(
                Math.round(13 * density), Math.round(5.5f * density),
                Math.round(15 * density), Math.round(5.5f * density));
        moveModeBanner.setElevation(Math.round(6 * density));
        GradientDrawable hudBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE80C1018, 0xF0080B11});
        hudBg.setCornerRadius(Math.round(16 * density));
        hudBg.setStroke(Math.max(1, Math.round(0.9f * density)), 0x28FFFFFF);
        moveModeBanner.setBackground(hudBg);
        moveModeBanner.setVisibility(View.GONE);

        moveDotIndicator = new View(this);
        int dotSize = Math.round(6 * density);
        LinearLayout.LayoutParams mdp = new LinearLayout.LayoutParams(dotSize, dotSize);
        mdp.rightMargin = Math.round(8.5f * density);
        moveDotIndicator.setLayoutParams(mdp);
        updateMoveDotColor();
        moveModeBanner.addView(moveDotIndicator);

        moveHudTextView = new TextView(this);
        moveHudTextView.setTextColor(0xD4CBD5E1);
        moveHudTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        moveHudTextView.setTypeface(UiFonts.MEDIUM);
        moveHudTextView.setLetterSpacing(0.015f);
        moveHudTextView.setIncludeFontPadding(false);
        moveHudTextView.setSingleLine(true);
        applyMoveHudText();
        moveModeBanner.addView(moveHudTextView);

        centerBannerSlot.addView(moveModeBanner);

        // In-App Update Notification Pill (shown automatically when a newer GitHub release is available)
        updateBannerPill = new LinearLayout(this);
        updateBannerPill.setOrientation(LinearLayout.HORIZONTAL);
        updateBannerPill.setGravity(Gravity.CENTER_VERTICAL);
        updateBannerPill.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        updateBannerPill.setPadding(
                Math.round(13 * density), Math.round(6 * density),
                Math.round(15 * density), Math.round(6 * density));
        updateBannerPill.setFocusable(true);
        updateBannerPill.setFocusableInTouchMode(false);
        updateBannerPill.setClickable(true);
        updateBannerPill.setDefaultFocusHighlightEnabled(false);
        final GradientDrawable updNormalBg = new GradientDrawable();
        updNormalBg.setColor(0xE6151922);
        updNormalBg.setCornerRadius(Math.round(999 * density));
        updNormalBg.setStroke(Math.max(1, Math.round(1f * density)), 0x5510B981);
        final GradientDrawable updFocusBg = new GradientDrawable();
        updFocusBg.setColor(0xFFF1F5F9);
        updFocusBg.setCornerRadius(Math.round(999 * density));
        updateBannerPill.setBackground(updNormalBg);
        updateBannerPill.setVisibility(View.GONE);

        final View updDot = new View(this);
        int updDotSz = Math.round(7 * density);
        LinearLayout.LayoutParams udp = new LinearLayout.LayoutParams(updDotSz, updDotSz);
        udp.rightMargin = Math.round(8 * density);
        updDot.setLayoutParams(udp);
        GradientDrawable updDotBg = new GradientDrawable();
        updDotBg.setShape(GradientDrawable.OVAL);
        updDotBg.setColor(DesignTokens.STATUS_LIVE);
        updDot.setBackground(updDotBg);
        updateBannerPill.addView(updDot);

        updateBannerTextView = new TextView(this);
        updateBannerTextView.setTextColor(DesignTokens.INK_PRIMARY);
        updateBannerTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.8f, 1.12f));
        updateBannerTextView.setTypeface(UiFonts.MEDIUM);
        updateBannerTextView.setSingleLine(true);
        updateBannerTextView.setIncludeFontPadding(false);
        updateBannerPill.addView(updateBannerTextView);

        updateBannerPill.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && uiPrefs.isFocusSoundEnabled()) {
                    v.playSoundEffect(android.view.SoundEffectConstants.CLICK);
                }
                updateBannerPill.setBackground(hasFocus ? updFocusBg : updNormalBg);
                updateBannerTextView.setTextColor(hasFocus ? DesignTokens.BG_CANVAS : DesignTokens.INK_PRIMARY);
                float sc = hasFocus ? 1.05f : 1.0f;
                long dur = DesignTokens.scaledDuration(MainActivity.this, uiPrefs, DesignTokens.DUR_FOCUS_MS);
                v.animate().cancel();
                if (dur == 0L) {
                    v.setScaleX(sc);
                    v.setScaleY(sc);
                } else {
                    v.animate()
                            .scaleX(sc)
                            .scaleY(sc)
                            .setDuration(dur)
                            .setInterpolator(DesignTokens.EASE_OUT_STANDARD)
                            .start();
                }
            }
        });
        updateBannerPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingUpdateResult != null) {
                    showUpdateNotificationModal(pendingUpdateResult);
                }
            }
        });
        centerBannerSlot.addView(updateBannerPill);
        topBar.addView(centerBannerSlot);

        // Google TV Right Quick Actions (Assistant · HDMI · Settings) next to clock
        gtvRightQuickRail = new LinearLayout(this);
        gtvRightQuickRail.setOrientation(LinearLayout.HORIZONTAL);
        gtvRightQuickRail.setGravity(Gravity.CENTER_VERTICAL);
        gtvRightQuickRail.setClipChildren(false);
        gtvRightQuickRail.setClipToPadding(false);
        LinearLayout.LayoutParams gqrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gqrp.rightMargin = Math.round(8 * density);
        gtvRightQuickRail.setLayoutParams(gqrp);

        View gtvMicBtn = createBorderlessActionButton(
                R.drawable.ic_mic, L10n.t(uiPrefs, "assistant"), density, null, null);
        gtvMicBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AssistantHelper.launchAssistant(MainActivity.this);
            }
        });
        gtvRightQuickRail.addView(gtvMicBtn);

        gtvHdmiBtn = createBorderlessActionButton(
                R.drawable.ic_hdmi, L10n.t(uiPrefs, "inputs"), density, null, null);
        ((LinearLayout.LayoutParams) gtvHdmiBtn.getLayoutParams()).leftMargin = Math.round(4 * density);
        gtvHdmiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                TvInputHelper.showInputSwitcherDialog(MainActivity.this, uiPrefs);
            }
        });
        gtvHdmiBtn.setVisibility(TvInputHelper.hasPassthroughInputs(this) ? View.VISIBLE : View.GONE);
        gtvRightQuickRail.addView(gtvHdmiBtn);

        View gtvSettingsBtn = createBorderlessActionButton(
                R.drawable.ic_settings, L10n.t(uiPrefs, "customize"), density, null, null);
        ((LinearLayout.LayoutParams) gtvSettingsBtn.getLayoutParams()).leftMargin = Math.round(4 * density);
        gtvSettingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMoveMode();
                if (settingsDrawer != null) {
                    if (settingsDrawer.isOpen()) {
                        settingsDrawer.close();
                    } else {
                        openSettingsWithOptionalPin();
                    }
                }
            }
        });
        gtvRightQuickRail.addView(gtvSettingsBtn);
        gtvRightQuickRail.setVisibility(View.GONE);
        topBar.addView(gtvRightQuickRail);

        // Right whisper-glass status & clock capsule: [USB] [BT] [Wi-Fi] | 13:06  PERŞEMBE / 10 ARALIK 2026
        LinearLayout rightInfo = new LinearLayout(this);
        rightInfo.setOrientation(LinearLayout.HORIZONTAL);
        rightInfo.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.rightMargin = Math.round(6 * density);
        rightInfo.setLayoutParams(rlp);
        rightInfo.setMinimumHeight(Math.round(32 * density));
        rightInfo.setPadding(
                Math.round(12 * density), Math.round(4.5f * density),
                Math.round(13 * density), Math.round(4.5f * density));
        GradientDrawable rightCapsuleBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x28070B12, 0x3A05080F});
        rightCapsuleBg.setCornerRadius(Math.round(16 * density));
        rightCapsuleBg.setStroke(Math.max(1, Math.round(0.85f * density)), 0x16FFFFFF);
        rightInfo.setBackground(rightCapsuleBg);

        int hwIconSize = Math.round(15.5f * density);
        usbIconView = new ImageView(this);
        LinearLayout.LayoutParams usbp = new LinearLayout.LayoutParams(hwIconSize, hwIconSize);
        usbp.rightMargin = Math.round(8 * density);
        usbIconView.setLayoutParams(usbp);
        usbIconView.setImageResource(R.drawable.ic_usb);
        usbIconView.setColorFilter(0xEEF1F5F9);
        usbIconView.setAlpha(0.94f);
        usbIconView.setVisibility(View.GONE);
        rightInfo.addView(usbIconView);

        btIconView = new ImageView(this);
        LinearLayout.LayoutParams btp = new LinearLayout.LayoutParams(hwIconSize, hwIconSize);
        btp.rightMargin = Math.round(8 * density);
        btIconView.setLayoutParams(btp);
        btIconView.setImageResource(R.drawable.ic_bluetooth);
        btIconView.setColorFilter(0xEEF1F5F9);
        btIconView.setAlpha(0.94f);
        btIconView.setVisibility(View.GONE);
        rightInfo.addView(btIconView);

        netIconView = new ImageView(this);
        int netSize = Math.round(16 * density);
        netIconView.setLayoutParams(new LinearLayout.LayoutParams(netSize, netSize));
        netIconView.setAlpha(0.94f);
        rightInfo.addView(netIconView);

        topRightDivider = new View(this);
        LinearLayout.LayoutParams divP = new LinearLayout.LayoutParams(
                Math.max(1, Math.round(0.9f * density)), Math.round(15 * density));
        divP.leftMargin = Math.round(10 * density);
        divP.rightMargin = Math.round(10 * density);
        topRightDivider.setLayoutParams(divP);
        topRightDivider.setBackgroundColor(0x26FFFFFF);
        rightInfo.addView(topRightDivider);

        compactClockBox = new LinearLayout(this);
        compactClockBox.setOrientation(LinearLayout.HORIZONTAL);
        compactClockBox.setGravity(Gravity.CENTER_VERTICAL);
        compactClockBox.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        compactTimeClock = new TextClock(this);
        compactTimeClock.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        compactTimeClock.setSingleLine(true);
        String topClockFmt = uiPrefs.getClockFormatPattern();
        compactTimeClock.setFormat12Hour(topClockFmt);
        compactTimeClock.setFormat24Hour(topClockFmt);
        compactTimeClock.setTextColor(0xF8F8FAFC);
        compactTimeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(19f, 1.14f));
        compactTimeClock.setTypeface(UiFonts.LIGHT);
        compactTimeClock.setFontFeatureSettings("tnum");
        compactTimeClock.setIncludeFontPadding(false);
        compactTimeClock.setShadowLayer(4f, 0f, 1f, 0x80000000);
        compactClockBox.addView(compactTimeClock);

        LinearLayout stackedDateCol = new LinearLayout(this);
        stackedDateCol.setOrientation(LinearLayout.VERTICAL);
        stackedDateCol.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sdp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sdp.leftMargin = Math.round(8 * density);
        stackedDateCol.setLayoutParams(sdp);

        compactWeekdayTv = new TextView(this);
        compactWeekdayTv.setText(WeatherWidgetHelper.formatTopBarWeekday(uiPrefs));
        compactWeekdayTv.setTextColor(0xEBEEF2F7);
        compactWeekdayTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(8.2f, 1.14f));
        compactWeekdayTv.setTypeface(UiFonts.MEDIUM);
        compactWeekdayTv.setLetterSpacing(0.06f);
        compactWeekdayTv.setIncludeFontPadding(false);
        compactWeekdayTv.setSingleLine(true);
        compactWeekdayTv.setShadowLayer(3f, 0f, 1f, 0x80000000);
        stackedDateCol.addView(compactWeekdayTv);

        compactDateTv = new TextView(this);
        compactDateTv.setText(WeatherWidgetHelper.formatTopBarDateLine(uiPrefs));
        compactDateTv.setTextColor(0xD0DAE3F0);
        compactDateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(8.2f, 1.14f));
        compactDateTv.setLetterSpacing(0.04f);
        compactDateTv.setFontFeatureSettings("tnum");
        compactDateTv.setIncludeFontPadding(false);
        compactDateTv.setSingleLine(true);
        compactDateTv.setShadowLayer(3f, 0f, 1f, 0x80000000);
        LinearLayout.LayoutParams dtp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtp2.topMargin = Math.round(1.5f * density);
        compactDateTv.setLayoutParams(dtp2);
        stackedDateCol.addView(compactDateTv);

        compactClockBox.addView(stackedDateCol);
        rightInfo.addView(compactClockBox);
        topBar.addView(rightInfo);

        foregroundLayout.addView(topBar);

        // Stage 1 (Home) containers
        topHomeSpacer = new View(this);
        topHomeSpacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.28f));
        foregroundLayout.addView(topHomeSpacer);

        heroWidgetContainer = new LinearLayout(this);
        heroWidgetContainer.setOrientation(LinearLayout.VERTICAL);
        heroWidgetContainer.setPadding(padH, 0, padH, 0);
        heroWidgetContainer.setClipChildren(false);
        heroWidgetContainer.setClipToPadding(false);
        heroWidgetContainer.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        foregroundLayout.addView(heroWidgetContainer);

        homeSpacer = new View(this);
        homeSpacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        foregroundLayout.addView(homeSpacer);

        widgetAreaContainer = new LinearLayout(this);
        widgetAreaContainer.setOrientation(LinearLayout.VERTICAL);
        widgetAreaContainer.setPadding(padH, Math.round(2 * density), padH, Math.round(4 * density));
        widgetAreaContainer.setClipChildren(false);
        widgetAreaContainer.setClipToPadding(false);
        widgetAreaContainer.setVisibility(View.GONE);
        foregroundLayout.addView(widgetAreaContainer);

        homeDockContainer = new LinearLayout(this);
        homeDockContainer.setOrientation(LinearLayout.VERTICAL);
        homeDockContainer.setPadding(padH, Math.round(2 * density), padH, Math.round(16 * density));
        homeDockContainer.setClipChildren(false);
        homeDockContainer.setClipToPadding(false);
        foregroundLayout.addView(homeDockContainer);

        // Stage 2 (All Apps): Persistent Header + Live Search Box + Scrollable Grid
        buildAllAppsStage(padH, density);
        foregroundLayout.addView(allAppsStageContainer);

        rootFrame.addView(foregroundLayout);

        // Cancellable Boot Auto-Launch bottom HUD pill (hidden by default)
        bootAutoBanner = new LinearLayout(this);
        bootAutoBanner.setOrientation(LinearLayout.HORIZONTAL);
        bootAutoBanner.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams bap = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bap.bottomMargin = Math.round(28 * density);
        bootAutoBanner.setLayoutParams(bap);
        bootAutoBanner.setPadding(Math.round(18 * density), Math.round(9 * density),
                Math.round(18 * density), Math.round(9 * density));
        GradientDrawable baBg = new GradientDrawable();
        baBg.setColor(0xE80F172A);
        baBg.setCornerRadius(Math.round(22 * density));
        baBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x55FFFFFF);
        bootAutoBanner.setBackground(baBg);
        bootAutoBanner.setElevation(Math.round(14 * density));
        bootAutoBanner.setVisibility(View.GONE);

        bootAutoBannerText = new TextView(this);
        bootAutoBannerText.setTextColor(0xFFF8FAFC);
        bootAutoBannerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12.5f, 1.14f));
        bootAutoBannerText.setTypeface(UiFonts.MEDIUM);
        bootAutoBanner.addView(bootAutoBannerText);
        rootFrame.addView(bootAutoBanner);

        // Zero-cost Night / Cinema Eye-Comfort Dimmer overlay (non-focusable)
        nightDimmerOverlay = new View(this);
        nightDimmerOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        nightDimmerOverlay.setClickable(false);
        nightDimmerOverlay.setFocusable(false);
        nightDimmerOverlay.setVisibility(View.GONE);
        nightDimmerOverlay.setElevation(Math.round(35 * density));
        rootFrame.addView(nightDimmerOverlay);

        setContentView(rootFrame);

        applyBackground();
        updateNetworkStatus();
        updateTopClockVisibility();
        updateGoogleTvChromeState();
    }

    private void buildAllAppsStage(int padH, final float density) {
        allAppsStageContainer = new LinearLayout(this);
        allAppsStageContainer.setOrientation(LinearLayout.VERTICAL);
        allAppsStageContainer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        allAppsStageContainer.setClipChildren(false);
        allAppsStageContainer.setClipToPadding(false);
        allAppsStageContainer.setVisibility(View.GONE);

        // Persistent 2-row header bar (calm hierarchy, <= 4-5 items per row, never destroyed while searching)
        allAppsHeaderBar = new LinearLayout(this);
        allAppsHeaderBar.setOrientation(LinearLayout.VERTICAL);
        allAppsHeaderBar.setPadding(
                padH + Math.round(6 * density), Math.round(6 * density),
                padH + Math.round(6 * density), Math.round(6 * density));
        allAppsHeaderBar.setClipChildren(false);
        allAppsHeaderBar.setClipToPadding(false);

        LinearLayout headerTopRow = new LinearLayout(this);
        headerTopRow.setOrientation(LinearLayout.HORIZONTAL);
        headerTopRow.setGravity(Gravity.CENTER_VERTICAL);
        headerTopRow.setClipChildren(false);
        headerTopRow.setClipToPadding(false);
        headerTopRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        allAppsTitleTv = new TextView(this);
        allAppsTitleTv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        allAppsTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(16f));
        allAppsTitleTv.setTypeface(UiFonts.MEDIUM);
        allAppsTitleTv.setLetterSpacing(0.015f);
        allAppsTitleTv.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        headerTopRow.addView(allAppsTitleTv);

        hiddenModeBadgeTv = new TextView(this);
        LinearLayout.LayoutParams hbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hbp.leftMargin = Math.round(10 * density);
        hiddenModeBadgeTv.setLayoutParams(hbp);
        hiddenModeBadgeTv.setText(L10n.t(uiPrefs, "hidden_on"));
        hiddenModeBadgeTv.setTextColor(0xFFFDE68A);
        hiddenModeBadgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(10.5f, 1.12f));
        hiddenModeBadgeTv.setTypeface(UiFonts.MEDIUM);
        hiddenModeBadgeTv.setPadding(Math.round(9 * density), Math.round(3 * density),
                Math.round(9 * density), Math.round(3 * density));
        GradientDrawable hBadgeBg = new GradientDrawable();
        hBadgeBg.setColor(0xB80F172A);
        hBadgeBg.setCornerRadius(Math.round(10 * density));
        hBadgeBg.setStroke(Math.max(1, Math.round(1 * density)), DesignTokens.STATUS_WARN);
        hiddenModeBadgeTv.setBackground(hBadgeBg);
        hiddenModeBadgeTv.setVisibility(View.GONE);
        headerTopRow.addView(hiddenModeBadgeTv);

        View headerSpacer = new View(this);
        headerSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        headerTopRow.addView(headerSpacer);

        // Live App Search Box (Row 1 right)
        allAppsSearchBox = new LinearLayout(this);
        allAppsSearchBox.setOrientation(LinearLayout.HORIZONTAL);
        allAppsSearchBox.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(
                Math.round(260 * density), Math.round(34 * density));
        allAppsSearchBox.setLayoutParams(sbp);
        allAppsSearchBox.setPadding(Math.round(12 * density), 0, Math.round(8 * density), 0);

        final GradientDrawable searchNormalBg = new GradientDrawable();
        searchNormalBg.setColor(0x99121722);
        searchNormalBg.setCornerRadius(Math.round(17 * density));
        searchNormalBg.setStroke(Math.max(1, Math.round(1 * density)), DesignTokens.HAIRLINE_STRONG);

        final GradientDrawable searchFocusBg = new GradientDrawable();
        searchFocusBg.setColor(0xD8151C2A);
        searchFocusBg.setCornerRadius(Math.round(17 * density));
        searchFocusBg.setStroke(Math.round(1.8f * density), uiPrefs.getAccentColor());
        allAppsSearchBox.setBackground(searchNormalBg);

        ImageView searchIv = new ImageView(this);
        int sIconSz = Math.round(15 * density);
        LinearLayout.LayoutParams sip = new LinearLayout.LayoutParams(sIconSz, sIconSz);
        sip.rightMargin = Math.round(8 * density);
        searchIv.setLayoutParams(sip);
        searchIv.setImageResource(R.drawable.ic_search);
        searchIv.setColorFilter(0xDCE2E8F0);
        allAppsSearchBox.addView(searchIv);

        allAppsSearchInput = new EditText(this);
        allAppsSearchInput.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        allAppsSearchInput.setBackgroundColor(Color.TRANSPARENT);
        allAppsSearchInput.setHint(L10n.t(uiPrefs, "search_hint"));
        allAppsSearchInput.setHintTextColor(0x99DCE6F2);
        allAppsSearchInput.setTextColor(Color.WHITE);
        allAppsSearchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12.2f, 1.14f));
        allAppsSearchInput.setSingleLine(true);
        allAppsSearchInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_FILTER
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        allAppsSearchInput.setPadding(0, 0, 0, 0);
        allAppsSearchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        allAppsSearchInput.setDefaultFocusHighlightEnabled(false);

        allAppsSearchInput.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                searchFocusBg.setStroke(Math.round(1.8f * density), uiPrefs.getAccentColor());
                allAppsSearchBox.setBackground(hasFocus ? searchFocusBg : searchNormalBg);
            }
        });
        allAppsSearchInput.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && firstDrawerFocusTarget != null) {
                        hideSoftKeyboard();
                        firstDrawerFocusTarget.requestFocus();
                        return true;
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_UP && appsToggleBtn != null) {
                        hideSoftKeyboard();
                        appsToggleBtn.requestFocus();
                        return true;
                    }
                    if (keyCode == KeyEvent.KEYCODE_BACK && !searchQuery.isEmpty()) {
                        clearSearchQueryAndFocusGrid();
                        return true;
                    }
                }
                return false;
            }
        });
        allAppsSearchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    hideSoftKeyboard();
                    if (firstDrawerFocusTarget != null) {
                        firstDrawerFocusTarget.requestFocus();
                    }
                    return true;
                }
                return false;
            }
        });
        allAppsSearchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressSearchWatcher) return;
                String q = s != null ? s.toString().trim() : "";
                if (!q.equals(searchQuery)) {
                    searchQuery = q;
                    if (allAppsSearchClearBtn != null) {
                        allAppsSearchClearBtn.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                    }
                    rebuildAllAppsGridOnly(false);
                }
            }
        });
        allAppsSearchBox.addView(allAppsSearchInput);

        allAppsSearchClearBtn = new ImageView(this);
        int clrSz = Math.round(22 * density);
        allAppsSearchClearBtn.setLayoutParams(new LinearLayout.LayoutParams(clrSz, clrSz));
        int clrPad = Math.round(4 * density);
        allAppsSearchClearBtn.setPadding(clrPad, clrPad, clrPad, clrPad);
        allAppsSearchClearBtn.setImageResource(R.drawable.ic_close);
        allAppsSearchClearBtn.setColorFilter(0xCCFFFFFF);
        allAppsSearchClearBtn.setFocusable(true);
        allAppsSearchClearBtn.setFocusableInTouchMode(false);
        allAppsSearchClearBtn.setClickable(true);
        allAppsSearchClearBtn.setDefaultFocusHighlightEnabled(false);
        allAppsSearchClearBtn.setVisibility(View.GONE);
        final GradientDrawable clrFocusBg = new GradientDrawable();
        clrFocusBg.setShape(GradientDrawable.OVAL);
        clrFocusBg.setColor(0xFFF4F7FB);
        allAppsSearchClearBtn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                allAppsSearchClearBtn.setBackground(hasFocus ? clrFocusBg : null);
                allAppsSearchClearBtn.setColorFilter(hasFocus ? 0xFF0B0E14 : 0xCCFFFFFF);
            }
        });
        allAppsSearchClearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                clearSearchQueryAndFocusGrid();
            }
        });
        allAppsSearchBox.addView(allAppsSearchClearBtn);
        headerTopRow.addView(allAppsSearchBox);
        allAppsHeaderBar.addView(headerTopRow);

        // Row 2: Category filter chips (left) + Smart Sort chip with vector icon (right)
        LinearLayout headerControlsRow = new LinearLayout(this);
        headerControlsRow.setOrientation(LinearLayout.HORIZONTAL);
        headerControlsRow.setGravity(Gravity.CENTER_VERTICAL);
        headerControlsRow.setClipChildren(false);
        headerControlsRow.setClipToPadding(false);
        LinearLayout.LayoutParams hcrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hcrp.topMargin = Math.round(8 * density);
        headerControlsRow.setLayoutParams(hcrp);

        allAppsFilterStrip = new LinearLayout(this);
        allAppsFilterStrip.setOrientation(LinearLayout.HORIZONTAL);
        allAppsFilterStrip.setGravity(Gravity.CENTER_VERTICAL);
        headerControlsRow.addView(allAppsFilterStrip);
        rebuildFilterChips(density, false);

        View row2Spacer = new View(this);
        row2Spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        headerControlsRow.addView(row2Spacer);

        // Smart Sort toggle chip (Custom -> A-Z -> Most Used -> Recent) with crisp vector ic_sort
        allAppsSortChip = new TextView(this);
        allAppsSortChip.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        allAppsSortChip.setText(uiPrefs.getAllAppsSortName());
        allAppsSortChip.setTextColor(0xE0DCE6F2);
        allAppsSortChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11f, 1.14f));
        allAppsSortChip.setTypeface(UiFonts.MEDIUM);
        allAppsSortChip.setGravity(Gravity.CENTER_VERTICAL);
        allAppsSortChip.setCompoundDrawablePadding(Math.round(6 * density));
        allAppsSortChip.setPadding(Math.round(10 * density), Math.round(4.5f * density),
                Math.round(11 * density), Math.round(4.5f * density));
        final android.graphics.drawable.Drawable sortIconNormal = getResources().getDrawable(R.drawable.ic_sort, getTheme()).mutate();
        final android.graphics.drawable.Drawable sortIconFocus = getResources().getDrawable(R.drawable.ic_sort, getTheme()).mutate();
        int sortIconSz = Math.round(13 * density);
        sortIconNormal.setBounds(0, 0, sortIconSz, sortIconSz);
        sortIconNormal.setTint(0xCCE2E8F0);
        sortIconFocus.setBounds(0, 0, sortIconSz, sortIconSz);
        sortIconFocus.setTint(0xFF0E1014);
        allAppsSortChip.setCompoundDrawablesRelative(sortIconNormal, null, null, null);
        allAppsSortChip.setFocusable(true);
        allAppsSortChip.setFocusableInTouchMode(false);
        allAppsSortChip.setClickable(true);
        allAppsSortChip.setDefaultFocusHighlightEnabled(false);
        final GradientDrawable sortNormBg = new GradientDrawable();
        sortNormBg.setColor(0x200B111E);
        sortNormBg.setCornerRadius(Math.round(14 * density));
        sortNormBg.setStroke(Math.max(1, Math.round(1 * density)), DesignTokens.HAIRLINE_STRONG);
        final GradientDrawable sortFocusBg = new GradientDrawable();
        sortFocusBg.setColor(0xFFF8FAFC);
        sortFocusBg.setCornerRadius(Math.round(14 * density));
        sortFocusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());
        allAppsSortChip.setBackground(sortNormBg);
        allAppsSortChip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    sortFocusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());
                }
                allAppsSortChip.setBackground(hasFocus ? sortFocusBg : sortNormBg);
                allAppsSortChip.setTextColor(hasFocus ? 0xFF0E1014 : 0xE0DCE6F2);
                allAppsSortChip.setCompoundDrawablesRelative(hasFocus ? sortIconFocus : sortIconNormal, null, null, null);
            }
        });
        allAppsSortChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                uiPrefs.setAllAppsSortMode((uiPrefs.getAllAppsSortMode() + 1) % 4);
                allAppsSortChip.setText(uiPrefs.getAllAppsSortName());
                rebuildAllAppsGridOnly(false);
                allAppsSortChip.requestFocus();
            }
        });
        headerControlsRow.addView(allAppsSortChip);
        allAppsHeaderBar.addView(headerControlsRow);

        allAppsStageContainer.addView(allAppsHeaderBar);

        // Clipped ScrollView so scrolled tiles never bleed over the persistent header or top bar
        allAppsScrollView = new ScrollView(this);
        allAppsScrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        allAppsScrollView.setVerticalScrollBarEnabled(false);
        allAppsScrollView.setVerticalFadingEdgeEnabled(true);
        allAppsScrollView.setFadingEdgeLength(Math.round(20 * density));
        allAppsScrollView.setClipChildren(true);
        allAppsScrollView.setClipToPadding(true);

        allAppsGridRows = new LinearLayout(this);
        allAppsGridRows.setOrientation(LinearLayout.VERTICAL);
        allAppsGridRows.setPadding(padH, Math.round(12 * density), padH, Math.round(28 * density));
        allAppsGridRows.setClipChildren(false);
        allAppsGridRows.setClipToPadding(false);

        allAppsScrollView.addView(allAppsGridRows);
        allAppsStageContainer.addView(allAppsScrollView);
    }

    private void rebuildFilterChips(float density, boolean focusActiveChip) {
        if (allAppsFilterStrip == null) return;
        allAppsFilterStrip.removeAllViews();
        View allChip = createFilterChip(L10n.t(uiPrefs, "filter_all"), AllAppsFilter.ALL, density);
        View favChip = createFilterChip(L10n.t(uiPrefs, "favorites"), AllAppsFilter.FAVORITES, density);
        View mediaChip = createFilterChip(L10n.t(uiPrefs, "filter_media"), AllAppsFilter.MEDIA, density);
        View gamesChip = createFilterChip(L10n.t(uiPrefs, "filter_games"), AllAppsFilter.GAMES, density);
        View toolsChip = createFilterChip(L10n.t(uiPrefs, "filter_tools"), AllAppsFilter.TOOLS, density);
        allAppsFilterStrip.addView(allChip);
        allAppsFilterStrip.addView(favChip);
        allAppsFilterStrip.addView(mediaChip);
        allAppsFilterStrip.addView(gamesChip);
        allAppsFilterStrip.addView(toolsChip);
        if (focusActiveChip) {
            View activeView;
            switch (currentFilter) {
                case FAVORITES: activeView = favChip; break;
                case MEDIA: activeView = mediaChip; break;
                case GAMES: activeView = gamesChip; break;
                case TOOLS: activeView = toolsChip; break;
                case ALL:
                default: activeView = allChip; break;
            }
            activeView.requestFocus();
        }
    }

    private View createBorderlessActionButton(
            int drawableRes,
            String labelText,
            final float density,
            ImageView[] iconOut,
            TextView[] labelOut) {

        int minWidth = Math.round(32 * density);
        int height = Math.round(28 * density);
        int iconSize = Math.round(16 * density);

        final LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumWidth(minWidth);
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, height));
        btn.setPadding(Math.round(9.5f * density), 0, Math.round(9.5f * density), 0);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable focusBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC162033, 0xE20B101B});
        focusBg.setCornerRadius(Math.round(14 * density));
        btn.setBackground(null);

        final ImageView icon = new ImageView(this);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        icon.setImageResource(drawableRes);
        icon.setColorFilter(0xE8F1F5F9);
        btn.addView(icon);

        final TextView lbl = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.round(6 * density);
        lbl.setLayoutParams(lp);
        lbl.setText(labelText);
        lbl.setTextColor(0xFFF8FAFC);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        lbl.setTypeface(UiFonts.MEDIUM);
        lbl.setLetterSpacing(0.01f);
        lbl.setSingleLine(true);
        lbl.setIncludeFontPadding(false);
        lbl.setVisibility(View.GONE);
        btn.addView(lbl);
        topCapsuleLabels.add(lbl);

        if (iconOut != null && iconOut.length > 0) iconOut[0] = icon;
        if (labelOut != null && labelOut.length > 0) labelOut[0] = lbl;

        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    int accent = uiPrefs.getAccentColor();
                    int rimColor = (accent == Color.WHITE)
                            ? 0xD8F8FAFC
                            : ((accent & 0x00FFFFFF) | 0xE6000000);
                    focusBg.setStroke(Math.max(1, Math.round(1.25f * density)), rimColor);
                    btn.setBackground(focusBg);
                    lbl.setVisibility(View.VISIBLE);
                } else {
                    btn.setBackground(null);
                    lbl.setVisibility(View.GONE);
                }
                icon.setColorFilter(hasFocus ? 0xFFFFFFFF : 0xE8F1F5F9);
                v.animate()
                        .scaleX(hasFocus ? 1.03f : 1f)
                        .scaleY(hasFocus ? 1.03f : 1f)
                        .setDuration(140)
                        .setInterpolator(STAGE_INTERPOLATOR)
                        .start();
            }
        });

        return btn;
    }

    private void updateTopBarTypography() {
        for (TextView lbl : topCapsuleLabels) {
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        }
        if (compactTimeClock != null) {
            compactTimeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(19f, 1.14f));
        }
        if (compactWeekdayTv != null) {
            compactWeekdayTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(8.2f, 1.14f));
        }
        if (compactDateTv != null) {
            compactDateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(8.2f, 1.14f));
        }
        if (moveHudTextView != null) {
            moveHudTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        }
        if (allAppsTitleTv != null) {
            allAppsTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(15f));
        }
        if (allAppsSearchInput != null) {
            allAppsSearchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12.2f, 1.14f));
        }
        if (gtvSearchTabLabel != null) {
            float tabSp = uiPrefs.spClamped(13.5f, 1.12f);
            gtvSearchTabLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, tabSp);
            if (gtvHomeTabLabel != null) gtvHomeTabLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, tabSp);
            if (gtvLiveTabLabel != null) gtvLiveTabLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, tabSp);
            if (gtvAppsTabLabel != null) gtvAppsTabLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, tabSp);
        }
    }

    private void updateGoogleTvChromeState() {
        boolean gtv = (uiPrefs != null && uiPrefs.isGoogleTvLayout());
        float density = getResources().getDisplayMetrics().density;

        if (googleTvBackdropScrim != null) {
            googleTvBackdropScrim.setVisibility(gtv ? View.VISIBLE : View.GONE);
        }
        if (classicLeftActionRail != null) {
            classicLeftActionRail.setVisibility(gtv ? View.GONE : View.VISIBLE);
        }
        if (googleTvNavRail != null) {
            googleTvNavRail.setVisibility(gtv ? View.VISIBLE : View.GONE);
        }
        if (gtvRightQuickRail != null) {
            gtvRightQuickRail.setVisibility(gtv ? View.VISIBLE : View.GONE);
        }
        if (gtvHdmiBtn != null) {
            gtvHdmiBtn.setVisibility(TvInputHelper.hasPassthroughInputs(this) ? View.VISIBLE : View.GONE);
        }
        if (gtvSearchTabLabel != null) gtvSearchTabLabel.setText(L10n.t(uiPrefs, "nav_search"));
        if (gtvHomeTabLabel != null) gtvHomeTabLabel.setText(L10n.t(uiPrefs, "nav_home"));
        if (gtvLiveTabLabel != null) gtvLiveTabLabel.setText(L10n.t(uiPrefs, "nav_live_tv"));
        if (gtvAppsTabLabel != null) gtvAppsTabLabel.setText(L10n.t(uiPrefs, "nav_apps"));

        if (gtv) {
            GoogleTvHeroBuilder.styleNavTabPill(
                    gtvSearchTab, gtvSearchTabIcon, gtvSearchTabLabel,
                    false, gtvSearchTab != null && gtvSearchTab.hasFocus(), density);
            GoogleTvHeroBuilder.styleNavTabPill(
                    gtvHomeTab, null, gtvHomeTabLabel,
                    !isAllAppsOpen, gtvHomeTab != null && gtvHomeTab.hasFocus(), density);
            GoogleTvHeroBuilder.styleNavTabPill(
                    gtvLiveTab, null, gtvLiveTabLabel,
                    false, gtvLiveTab != null && gtvLiveTab.hasFocus(), density);
            GoogleTvHeroBuilder.styleNavTabPill(
                    gtvAppsTab, null, gtvAppsTabLabel,
                    isAllAppsOpen, gtvAppsTab != null && gtvAppsTab.hasFocus(), density);
        }

        if (!isAllAppsOpen && homeDockContainer != null) {
            if (topHomeSpacer != null) topHomeSpacer.setVisibility(gtv ? View.GONE : View.VISIBLE);
            if (homeSpacer != null) homeSpacer.setVisibility(gtv ? View.GONE : View.VISIBLE);
            if (heroWidgetContainer != null) heroWidgetContainer.setVisibility(gtv ? View.GONE : View.VISIBLE);
            if (widgetAreaContainer != null) {
                widgetAreaContainer.setVisibility(
                        (!gtv && widgetAreaContainer.getChildCount() > 0) ? View.VISIBLE : View.GONE);
            }
            LinearLayout.LayoutParams dockLp = (LinearLayout.LayoutParams) homeDockContainer.getLayoutParams();
            if (dockLp != null) {
                int targetH = gtv ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT;
                float targetW = gtv ? 1f : 0f;
                if (dockLp.height != targetH || dockLp.weight != targetW) {
                    dockLp.height = targetH;
                    dockLp.weight = targetW;
                    homeDockContainer.setLayoutParams(dockLp);
                }
            }
        }
    }

    private void applyMoveHudText() {
        if (moveHudTextView == null) return;
        String raw = L10n.t(uiPrefs, "move_hud");
        String sep = "  ·  ";
        SpannableString ss = new SpannableString(raw);
        int firstSep = raw.indexOf(sep);
        if (firstSep < 0) {
            ss.setSpan(new ForegroundColorSpan(0xFFF1F5F9), 0, raw.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            ss.setSpan(new ForegroundColorSpan(0xFFF1F5F9), 0, firstSep, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int pos = firstSep;
            while (pos < raw.length()) {
                int nextSep = raw.indexOf(sep, pos);
                if (nextSep == pos) {
                    ss.setSpan(new ForegroundColorSpan(0xFF64748B), pos, pos + sep.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    pos += sep.length();
                } else {
                    int end = (nextSep >= 0) ? nextSep : raw.length();
                    ss.setSpan(new ForegroundColorSpan(0xD4CBD5E1), pos, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    pos = end;
                }
            }
        }
        moveHudTextView.setText(ss);
    }

    private void updateMoveDotColor() {
        if (moveDotIndicator == null) return;
        int accent = uiPrefs.getAccentColor();
        int base = (accent == Color.WHITE) ? 0xFF93C5FD : accent;
        int dotColor = (base & 0x00FFFFFF) | 0xCC000000;
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        dg.setColor(dotColor);
        moveDotIndicator.setBackground(dg);
    }

    private void detachLiveShaderView() {
        if (liveShaderView != null) {
            try {
                liveShaderView.onPause();
                if (rootFrame != null) {
                    rootFrame.removeView(liveShaderView);
                }
            } catch (Exception ignored) {}
            liveShaderView = null;
        }
    }

    private void applyBackground() {
        lastWallpaperSignature = computeWallpaperSignature();
        int shaderMode = uiPrefs.getLiveShaderMode();
        if (shaderMode != LiveShaderWallpaperView.SHADER_OFF && rootFrame != null) {
            if (liveShaderView == null) {
                liveShaderView = new LiveShaderWallpaperView(this, shaderMode);
                liveShaderView.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                rootFrame.addView(liveShaderView, 0);
            } else {
                liveShaderView.setShaderMode(shaderMode);
            }
            liveShaderView.setVisibility(View.VISIBLE);
            if (screensaverOverlay == null || !screensaverOverlay.isActive()) {
                liveShaderView.onResume();
            }
            wallpaperView.setVisibility(View.GONE);
            wallpaperScrim.setVisibility(View.VISIBLE);
            rootFrame.setBackground(null);
            if (ambientAuraDrawable != null) {
                ambientAuraDrawable.setEnabled(false);
            }
            updateStageBackdropBlur(false);
            if (homeDockContainer != null) homeDockContainer.invalidate();
            if (settingsDrawer != null) settingsDrawer.invalidateGlass();
            return;
        }

        detachLiveShaderView();
        WallpaperManagerHelper.applyBackground(
                rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim, repository, uiPrefs,
                new Runnable() {
                    @Override
                    public void run() {
                        updateStageBackdropBlur(false);
                        if (homeDockContainer != null) homeDockContainer.invalidate();
                        if (settingsDrawer != null) settingsDrawer.invalidateGlass();
                    }
                });
        if (uiPrefs.getDynamicWallpaperMode() == DynamicWallpaperEngine.MODE_BING_DAILY) {
            DynamicWallpaperEngine.ensureBingWallpaperFresh(this, uiPrefs, false, new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing() && !isDestroyed()) {
                        applyBackground();
                    }
                }
            });
        }
        if (ambientAuraDrawable != null) {
            boolean auraActive = uiPrefs.isAmbientAuraEnabled() && !uiPrefs.isTurboActive();
            ambientAuraDrawable.setEnabled(auraActive);
            if (ambientAuraView != null) {
                ambientAuraView.setVisibility(auraActive ? View.VISIBLE : View.GONE);
            }
        }
        updateStageBackdropBlur(false);
        if (homeDockContainer != null) homeDockContainer.invalidate();
        if (settingsDrawer != null) settingsDrawer.invalidateGlass();
    }

    private void updateHardwareStatusIcons() {
        if (usbIconView == null && btIconView == null) return;
        if (bgExecutor.isShutdown()) return;
        final Context appCtx = getApplicationContext();
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final boolean usb = SystemStatusHelper.isUsbStorageMounted();
                final boolean bt = SystemStatusHelper.isBluetoothConnected(appCtx);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (usbIconView != null) {
                            usbIconView.setVisibility(usb ? View.VISIBLE : View.GONE);
                        }
                        if (btIconView != null) {
                            btIconView.setVisibility(bt ? View.VISIBLE : View.GONE);
                        }
                    }
                });
            }
        });
    }

    private void updateTopClockVisibility() {
        if (compactClockBox == null) return;
        boolean heroClockOnHome = !isAllAppsOpen
                && uiPrefs.getClockMode() == UiPreferences.CLOCK_HERO
                && !uiPrefs.isGoogleTvLayout();
        boolean show = (uiPrefs.getClockMode() != UiPreferences.CLOCK_OFF) && !heroClockOnHome;
        compactClockBox.setVisibility(show ? View.VISIBLE : View.GONE);
        if (topRightDivider != null) {
            topRightDivider.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        if (compactTimeClock != null) {
            String fmt = uiPrefs.getClockFormatPattern();
            compactTimeClock.setFormat12Hour(fmt);
            compactTimeClock.setFormat24Hour(fmt);
        }
    }

    private void updateCompactDateText() {
        if (compactWeekdayTv != null) {
            compactWeekdayTv.setText(WeatherWidgetHelper.formatTopBarWeekday(uiPrefs));
        }
        if (compactDateTv != null) {
            compactDateTv.setText(WeatherWidgetHelper.formatTopBarDateLine(uiPrefs));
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
                        netIconView.setColorFilter(0xEEF1F5F9);
                        return;
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        netIconView.setImageResource(R.drawable.ic_wifi);
                        netIconView.setColorFilter(0xEEF1F5F9);
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}
        netIconView.setImageResource(R.drawable.ic_offline);
        netIconView.setColorFilter(0xFFF87171);
    }

    private void reloadAll(boolean preserveMoveFocus) {
        cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        initialGridLoaded = true;
        updateMoveDotColor();
        updateTopBarTypography();
        reloadWidgets();
        reloadAppsGrid(preserveMoveFocus);
    }

    private void reloadAllAsync(final boolean preserveMoveFocus) {
        final int gen = ++asyncLoadGeneration;
        pendingFullReload = true;
        AsyncAppLoader.loadAsync(this, repository, tileCustomStore, new AsyncAppLoader.LoadCallback() {
            @Override
            public void onAppsLoaded(Map<String, AppItem> appsMap, boolean changed) {
                if (isFinishing() || isDestroyed() || gen != asyncLoadGeneration) return;
                pendingFullReload = false;
                cachedAppsMap = appsMap;
                initialGridLoaded = true;
                updateMoveDotColor();
                updateTopBarTypography();
                reloadWidgets();
                reloadAppsGrid(preserveMoveFocus);
                if (lastColdStartMs == 0L && coldStartBeginMs > 0L) {
                    lastColdStartMs = SystemClock.elapsedRealtime() - coldStartBeginMs;
                }
                if (settingsDrawer != null && settingsDrawer.isOpen()) {
                    settingsDrawer.refreshCurrentPage();
                }

                boolean handledShowcase = false;
                if (pendingShowcaseIntent != null) {
                    Intent pending = pendingShowcaseIntent;
                    pendingShowcaseIntent = null;
                    handledShowcase = handleShowcaseExtras(pending);
                    if (!handledShowcase) {
                        setStage(false, false);
                    }
                }
                if (!handledShowcase) {
                    maybeScheduleBootAutoLaunch();
                }
            }
        });
    }

    private void syncInstalledPackagesIfChangedAsync() {
        if (pendingFullReload) return;
        final int gen = ++asyncLoadGeneration;
        AsyncAppLoader.loadAsync(this, repository, tileCustomStore, new AsyncAppLoader.LoadCallback() {
            @Override
            public void onAppsLoaded(Map<String, AppItem> appsMap, boolean changed) {
                if (isFinishing() || isDestroyed() || gen != asyncLoadGeneration) return;
                if (!hasAppSetChanged(cachedAppsMap, appsMap)) {
                    return;
                }
                if (cachedAppsMap != null) {
                    for (String oldPkg : cachedAppsMap.keySet()) {
                        if (!appsMap.containsKey(oldPkg)) {
                            AsyncAppLoader.removeCachedPackage(oldPkg);
                            ColorExtractor.removeCachedPackage(oldPkg);
                            repository.removePackageReferences(oldPkg);
                            categoryManager.removePackageFromCustomGroup(oldPkg);
                            if (usageTracker != null) usageTracker.removePackage(oldPkg);
                            if (folderManager != null) folderManager.removePackageFromAllFolders(oldPkg);
                            if (profileManager != null) profileManager.removePackage(oldPkg);
                            if (oldPkg.equals(uiPrefs.getBootAutoApp())) uiPrefs.setBootAutoApp("");
                            if (!isPackageInstalled(oldPkg)) {
                                tileCustomStore.resetCustomization(MainActivity.this, oldPkg);
                            }
                            if (movingPkg != null && movingPkg.equals(oldPkg)) {
                                moveZone = MoveZone.NONE;
                                movingPkg = null;
                                if (moveModeBanner != null) {
                                    moveModeBanner.setVisibility(View.GONE);
                                }
                            }
                        }
                    }
                }
                cachedAppsMap = appsMap;
                reloadWidgets();
                reloadAppsGrid(false);
                if (settingsDrawer != null && settingsDrawer.isOpen()) {
                    settingsDrawer.refreshCurrentPage();
                }
            }
        });
    }

    private boolean isPackageInstalled(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    private static boolean hasAppSetChanged(Map<String, AppItem> oldMap, Map<String, AppItem> newMap) {
        if (oldMap == null || newMap == null) return true;
        if (oldMap.size() != newMap.size()) return true;
        for (Map.Entry<String, AppItem> e : newMap.entrySet()) {
            AppItem prev = oldMap.get(e.getKey());
            if (prev == null) return true;
            String prevLbl = prev.getDisplayLabel();
            String nextLbl = e.getValue().getDisplayLabel();
            if (prevLbl == null ? nextLbl != null : !prevLbl.equals(nextLbl)) {
                return true;
            }
        }
        return false;
    }

    private void reloadWidgets() {
        if (heroWidgetContainer == null || widgetAreaContainer == null) return;
        lastWidgetSignature = computeWidgetSignature();
        heroWidgetContainer.removeAllViews();
        widgetAreaContainer.removeAllViews();

        float density = getResources().getDisplayMetrics().density;
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }

        if (uiPrefs.isMediaBarEnabled() && MediaControlBarHelper.isMediaPlaying(this)) {
            View mediaPill = MediaControlBarHelper.buildMediaPill(this, uiPrefs, density);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mp.leftMargin = Math.round(7 * density);
            mp.bottomMargin = Math.round(8 * density);
            mediaPill.setLayoutParams(mp);
            widgetAreaContainer.addView(mediaPill);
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
            if (profileManager != null && profileManager.isKidsMode()) {
                ottApps = profileManager.filterForCurrentProfile(ottApps);
            }
            List<TvChannelWidgetHelper.ChannelItem> liveCh = new ArrayList<>();
            if (iptvRepository != null) {
                List<IptvChannel> iptvTop = iptvRepository.getFavoriteOrTopChannels(8);
                for (IptvChannel ch : iptvTop) {
                    Intent playIntent = new Intent(this, IptvPlayerActivity.class);
                    playIntent.putExtra(IptvPlayerActivity.EXTRA_CHANNEL_ID, ch.id);
                    liveCh.add(new TvChannelWidgetHelper.ChannelItem(
                            ch.streamId,
                            String.valueOf(ch.number),
                            ch.name,
                            playIntent));
                }
            }
            List<TvChannelWidgetHelper.ChannelItem> tvCh = TvChannelWidgetHelper.loadOnlyLiveTvChannels(this, 8);
            if (tvCh != null) {
                liveCh.addAll(tvCh);
            }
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

        boolean hasExtraWidgets = widgetAreaContainer.getChildCount() > 0;
        View hero = WeatherWidgetHelper.buildHeroWidget(this, uiPrefs, density, hasExtraWidgets, this);
        if (hero != null) {
            heroWidgetContainer.addView(hero);
        }

        boolean gtv = uiPrefs.isGoogleTvLayout();
        heroWidgetContainer.setVisibility((!isAllAppsOpen && !gtv) ? View.VISIBLE : View.GONE);
        widgetAreaContainer.setVisibility((!isAllAppsOpen && !gtv && hasExtraWidgets) ? View.VISIBLE : View.GONE);

        // Ensure async weather refresh never steals focus away from the bottom Favorites grid
        if (!isAllAppsOpen && moveZone == MoveZone.NONE
                && (settingsDrawer == null || !settingsDrawer.isOpen())) {
            View cur = getCurrentFocus();
            if ((cur == null || cur == appsToggleBtn) && firstHomeFocusTarget != null) {
                firstHomeFocusTarget.requestFocus();
            }
        }
    }

    private void reloadAppsGrid(boolean preserveMoveFocus) {
        if (homeDockContainer == null || allAppsGridRows == null) return;
        homeDockContainer.removeAllViews();
        firstHomeFocusTarget = null;

        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        List<AppItem> favorites = repository.getFavorites(cachedAppsMap);
        if (profileManager != null && profileManager.isKidsMode()) {
            favorites = profileManager.filterForCurrentProfile(favorites);
        }
        List<AppItem> secondSectionApps = categoryManager.getSecondSectionApps(
                cachedAppsMap, repository.getHiddenPackages());
        if (profileManager != null && profileManager.isKidsMode()) {
            secondSectionApps = profileManager.filterForCurrentProfile(secondSectionApps);
        }
        String secondSectionTitle = categoryManager.getSecondSectionHeaderTitle();
        boolean hasSecondSection = (secondSectionTitle != null && !secondSectionApps.isEmpty());

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        float fontScale = uiPrefs.getFontScale();
        int horizontalPadding = Math.round(88 * density);
        int usableWidth = dm.widthPixels - horizontalPadding;
        int totalMarginPerCard = Math.round(12 * density);
        float aspectRatio = uiPrefs.getAspectRatio();

        if (uiPrefs.isGoogleTvLayout()) {
            buildGoogleTvHome(favorites, hasSecondSection ? secondSectionTitle : null, secondSectionApps, density);
        } else {
            // Stage 1: Borderless crisp Favorites grid (or optional Frosted Glass Dock)
            String primaryTitle = categoryManager.getPrimaryTitleText();
            if (primaryTitle != null) {
                int pMode = categoryManager.getPrimaryTitleMode();
                String localizedPrimary = (pMode == CategoryManager.PRIMARY_TITLE_FAVORITES)
                        ? L10n.t(uiPrefs, "favorites")
                        : (pMode == CategoryManager.PRIMARY_TITLE_APPS ? L10n.t(uiPrefs, "apps") : primaryTitle);
                addSectionHeader(homeDockContainer, localizedPrimary, null, density);
            }

            boolean useGlassDock = (uiPrefs.getHomeLayout() == UiPreferences.HOME_LAYOUT_GLASS_DOCK);
            int dockPadH = useGlassDock ? Math.round(8 * density) : 0;

            LinearLayout favHost;
            if (useGlassDock) {
                int dockCorner = Math.max(Math.round(14 * density),
                        uiPrefs.getCornerRadiusPx(density) + Math.round(6 * density));
                LinearLayout dockTray = new LinearLayout(this);
                dockTray.setOrientation(LinearLayout.VERTICAL);
                dockTray.setClipChildren(false);
                dockTray.setClipToPadding(false);
                LinearLayout.LayoutParams dtp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dtp.topMargin = Math.round(2 * density);
                dockTray.setLayoutParams(dtp);
                dockTray.setPadding(dockPadH, Math.round(8 * density), dockPadH, Math.round(6 * density));
                dockTray.setElevation(Math.round(10 * density));
                dockTray.setBackground(new WallpaperBlurEngine.FrostedGlassDrawable(
                        dockTray, 0x5E0E1422, 0x7C070A12, dockCorner, density, true));
                homeDockContainer.addView(dockTray);
                favHost = dockTray;
            } else {
                favHost = homeDockContainer;
            }

            int favCols = uiPrefs.getFavColumns();
            int usableFavWidth = usableWidth - (dockPadH * 2);
            int favTileW = (usableFavWidth / favCols) - totalMarginPerCard;
            int favTileH = Math.round(favTileW * aspectRatio);

            // Compute exact vertical budget so Favorites + labels + Hero + OTT never clip off-screen
            boolean hasExtraWidgets = (widgetAreaContainer != null && widgetAreaContainer.getChildCount() > 0);
            boolean hasHero = (heroWidgetContainer != null && heroWidgetContainer.getChildCount() > 0);
            float heroScale = Math.min(1.14f, Math.max(0.95f, fontScale));
            int topBarEstPx = Math.round(52 * density);
            int heroEstPx = hasHero
                    ? Math.round((hasExtraWidgets ? 158f : 192f) * heroScale * density)
                    : 0;
            int extraEstPx = 0;
            if (repository.isOttWidgetEnabled()) {
                boolean dualCards = (uiPrefs.getHomeLayout() == UiPreferences.HOME_LAYOUT_DUAL_CARDS);
                extraEstPx += Math.round((dualCards ? 126f : (98f * Math.min(1.12f, fontScale))) * density);
            }
            if (uiPrefs.isMediaBarEnabled() && MediaControlBarHelper.isMediaPlaying(this)) {
                extraEstPx += Math.round(46 * density);
            }

            if (repository.isSysInfoWidgetEnabled()) {
                extraEstPx += Math.round(40 * density);
            }
            if (repository.getSavedAppWidgetId() != -1) {
                extraEstPx += Math.round(146 * density);
            }
            boolean hasExternalLabels = (uiPrefs.getLabelMode() != UiPreferences.LABEL_HIDDEN)
                    || (moveZone == MoveZone.FAVORITES);
            int rowExtraPx = Math.round(12 * density)
                    + (hasExternalLabels ? Math.round((9f + 16f * fontScale) * density) : 0);

            int secTileH = 0;
            if (hasSecondSection) {
                int secHeaderEstPx = Math.round(28f * fontScale * density);
                float baseSecDp = (hasExtraWidgets || hasExternalLabels) ? 62f : 78f;
                secTileH = Math.min(favTileH, Math.round(baseSecDp * density));
                extraEstPx += secHeaderEstPx + secTileH + rowExtraPx;
            }
            int dockOverheadPx = Math.round((20f + 26f * fontScale + (useGlassDock ? 16f : 0f)) * density);
            int rawAvailableFavPx = dm.heightPixels - topBarEstPx - heroEstPx - extraEstPx - dockOverheadPx;
            int minFavFloorPx = Math.round((hasSecondSection ? 84f : 110f) * density);
            int availableFavPx = Math.max(minFavFloorPx, rawAvailableFavPx);

            int rowsCount = Math.max(1, (favorites.size() + favCols - 1) / favCols);
            int visibleRows = Math.min(hasSecondSection ? 1 : 2, rowsCount);
            int budgetPerRowTileH = (availableFavPx / visibleRows) - rowExtraPx;
            int hardMaxTileH = Math.round(dm.heightPixels * (hasExtraWidgets ? 0.165f : 0.185f));
            int minReadableTileH = Math.round((hasSecondSection ? 58f : 66f) * density);

            int targetTileH = Math.min(favTileH, Math.min(hardMaxTileH, Math.max(minReadableTileH, budgetPerRowTileH)));
            favTileH = targetTileH;

            boolean isSquareOrCircle = uiPrefs.isSquareOrCircleAspect();
            if (isSquareOrCircle) {
                int proportionalW = Math.round(favTileH / aspectRatio);
                if (proportionalW < favTileW) {
                    favTileW = proportionalW;
                }
            }

            if (favorites.isEmpty()) {
                TextView emptyHint = new TextView(this);
                emptyHint.setText(L10n.t(uiPrefs, "empty_favs"));
                emptyHint.setTextColor(0xFFD0DCEB);
                emptyHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(13f));
                emptyHint.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
                emptyHint.setPadding(Math.round(6 * density), Math.round(12 * density), 0, Math.round(12 * density));
                favHost.addView(emptyHint);
                firstHomeFocusTarget = appsToggleBtn;
            } else {
                boolean singleRow = favorites.size() <= favCols;
                int totalRowsNeededPx = rowsCount * (favTileH + rowExtraPx);
                boolean needsScroll = (favorites.size() > favCols * 2) || (totalRowsNeededPx > availableFavPx + Math.round(4 * density));
                if (needsScroll) {
                    ScrollView favScroll = new ScrollView(this);
                    int maxScrollH = Math.max(favTileH + rowExtraPx, availableFavPx);
                    favScroll.setLayoutParams(new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, maxScrollH));
                    favScroll.setVerticalScrollBarEnabled(false);
                    favScroll.setVerticalFadingEdgeEnabled(true);
                    favScroll.setFadingEdgeLength(Math.round(18 * density));
                    favScroll.setClipChildren(true);
                    favScroll.setClipToPadding(true);

                    LinearLayout favInner = new LinearLayout(this);
                    favInner.setOrientation(LinearLayout.VERTICAL);
                    favInner.setPadding(0, Math.round(6 * density), 0, Math.round(12 * density));
                    favInner.setClipChildren(false);
                    favInner.setClipToPadding(false);
                    firstHomeFocusTarget = addAppRows(
                            favInner, favorites, favCols, favTileW, favTileH,
                            MoveZone.FAVORITES, false, isSquareOrCircle, density);
                    favScroll.addView(favInner);
                    favHost.addView(favScroll);
                } else {
                    firstHomeFocusTarget = addAppRows(
                            favHost, favorites, favCols, favTileW, favTileH,
                            MoveZone.FAVORITES, singleRow, isSquareOrCircle, density);
                }
                if (firstHomeFocusTarget != null && !isAllAppsOpen) {
                    firstHomeFocusTarget.setFocusedByDefault(true);
                }
            }

            // Optional 2nd Home Section (default OFF so v5.0 clean layout is 100% preserved)
            if (hasSecondSection) {
                addSectionHeader(homeDockContainer, secondSectionTitle, null, density);
                int maxSecItems = Math.min(favCols, secondSectionApps.size());
                List<AppItem> secRowItems = secondSectionApps.subList(0, maxSecItems);
                int finalSecTileH = Math.min(favTileH, secTileH);
                int secTileW = isSquareOrCircle ? Math.min(favTileW, Math.round(finalSecTileH / aspectRatio)) : favTileW;
                addAppRows(homeDockContainer, secRowItems, favCols, secTileW, finalSecTileH,
                        MoveZone.NONE, true, isSquareOrCircle, density);
            }
        }
        if (isAllAppsOpen || moveZone == MoveZone.ALL_APPS) {
            rebuildFilterChips(density, false);
            rebuildAllAppsGridOnly(preserveMoveFocus);
            allAppsDirty = false;
        } else {
            allAppsDirty = true;
        }

        if (preserveMoveFocus && movingPkg != null) {
            if (moveZone == MoveZone.FAVORITES) {
                final View target = homeDockContainer.findViewWithTag(movingPkg);
                if (target != null) {
                    target.requestFocus();
                    target.post(new Runnable() {
                        @Override public void run() { target.requestFocus(); }
                    });
                    return;
                }
            } else if (moveZone == MoveZone.ALL_APPS) {
                return; // handled inside rebuildAllAppsGridOnly
            }
        }

        if (moveZone == MoveZone.NONE
                && (settingsDrawer == null || !settingsDrawer.isOpen())
                && (allAppsSearchInput == null || !allAppsSearchInput.hasFocus())) {
            final boolean targetIsDrawer = isAllAppsOpen;
            final View focusTarget = targetIsDrawer ? firstDrawerFocusTarget : firstHomeFocusTarget;
            if (focusTarget != null) {
                focusTarget.requestFocus();
                focusTarget.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isAllAppsOpen == targetIsDrawer
                                && moveZone == MoveZone.NONE
                                && (settingsDrawer == null || !settingsDrawer.isOpen())
                                && (allAppsSearchInput == null || !allAppsSearchInput.hasFocus())) {
                            focusTarget.requestFocus();
                        }
                    }
                });
            }
        }
    }

    /**
     * Renders the optional Google TV (Material 3 TV) Home experience:
     * Cinematic Hero Spotlight + horizontal scrollable "Your apps" rail (respecting the user's
     * selectable Card Aspect: Circle / Square / 16:9) + Live TV & IPTV rail + optional 2nd section
     * & custom folders rails.
     */
    private void buildGoogleTvHome(
            List<AppItem> favorites,
            String secondSectionTitle,
            List<AppItem> secondSectionApps,
            final float density) {

        ScrollView scrollView = new ScrollView(this);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setVerticalFadingEdgeEnabled(true);
        scrollView.setFadingEdgeLength(Math.round(20 * density));
        scrollView.setClipChildren(true);
        scrollView.setClipToPadding(true);

        LinearLayout feed = new LinearLayout(this);
        feed.setOrientation(LinearLayout.VERTICAL);
        feed.setClipChildren(false);
        feed.setClipToPadding(false);
        feed.setPadding(0, Math.round(4 * density), 0, Math.round(24 * density));
        feed.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Cinematic Hero Spotlight (Live IPTV featured channel or Greeting + Weather)
        IptvChannel featuredCh = null;
        int totalIptv = 0;
        if (iptvRepository != null) {
            totalIptv = iptvRepository.getChannelCount();
            List<IptvChannel> top = iptvRepository.getFavoriteOrTopChannels(1);
            if (!top.isEmpty()) featuredCh = top.get(0);
        }
        View heroView = GoogleTvHeroBuilder.buildHeroSpotlight(
                this, uiPrefs, featuredCh, totalIptv, this,
                new GoogleTvHeroBuilder.HeroCallbacks() {
                    @Override
                    public void onWatchFeaturedChannel(IptvChannel channel) {
                        if (channel != null) openIptvPlayer(channel.id);
                    }

                    @Override
                    public void onOpenChannelList() {
                        Intent intent = new Intent(MainActivity.this, IptvPlayerActivity.class);
                        intent.putExtra(IptvPlayerActivity.EXTRA_OPEN_CHANNEL_LIST, true);
                        startActivity(intent);
                    }

                    @Override
                    public void onOpenAllApps() {
                        exitMoveMode();
                        setStage(true, true);
                    }

                    @Override
                    public void onOpenIptvSetup() {
                        MainActivity.this.onOpenIptvSetup();
                    }

                    @Override
                    public void onOpenSettings() {
                        exitMoveMode();
                        openSettingsWithOptionalPin();
                    }
                }, density);
        feed.addView(heroView);

        // Optional Now Playing media pill
        if (uiPrefs.isMediaBarEnabled() && MediaControlBarHelper.isMediaPlaying(this)) {
            View mediaPill = MediaControlBarHelper.buildMediaPill(this, uiPrefs, density);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mp.leftMargin = Math.round(6 * density);
            mp.bottomMargin = Math.round(14 * density);
            mediaPill.setLayoutParams(mp);
            feed.addView(mediaPill);
        }

        // 2. Shelf 1: Favorites / Your Apps Horizontal Rail (honors Circle / Square / 16:9 aspect)
        String primaryTitle = categoryManager.getPrimaryTitleText();
        int pMode = categoryManager.getPrimaryTitleMode();
        String shelfTitle = (primaryTitle != null)
                ? (pMode == CategoryManager.PRIMARY_TITLE_FAVORITES
                        ? L10n.t(uiPrefs, "favorites")
                        : (pMode == CategoryManager.PRIMARY_TITLE_APPS ? L10n.t(uiPrefs, "apps") : primaryTitle))
                : L10n.t(uiPrefs, "favorites");
        addGoogleTvRailHeader(feed, shelfTitle, density);

        int aspect = uiPrefs.getCardAspect();
        int railTileW;
        int railTileH;
        if (aspect == UiPreferences.ASPECT_CIRCLE) {
            railTileW = Math.round(86 * density);
            railTileH = railTileW;
        } else if (aspect == UiPreferences.ASPECT_SQUARE) {
            railTileW = Math.round(94 * density);
            railTileH = Math.round(90 * density);
        } else {
            railTileW = Math.round(156 * density);
            railTileH = Math.round(88 * density);
        }
        boolean forceLabels = (aspect == UiPreferences.ASPECT_CIRCLE)
                || (uiPrefs.getLabelMode() != UiPreferences.LABEL_HIDDEN)
                || (moveZone == MoveZone.FAVORITES);

        HorizontalScrollView favScroll = new HorizontalScrollView(this);
        favScroll.setHorizontalScrollBarEnabled(false);
        favScroll.setClipChildren(false);
        favScroll.setClipToPadding(false);
        LinearLayout.LayoutParams fsp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fsp.bottomMargin = Math.round(18 * density);
        favScroll.setLayoutParams(fsp);

        LinearLayout favRail = new LinearLayout(this);
        favRail.setOrientation(LinearLayout.HORIZONTAL);
        favRail.setGravity(Gravity.TOP);
        favRail.setClipChildren(false);
        favRail.setClipToPadding(false);
        favRail.setPadding(Math.round(4 * density), Math.round(6 * density),
                Math.round(18 * density), Math.round(6 * density));

        for (AppItem app : favorites) {
            boolean isMoving = (moveZone == MoveZone.FAVORITES && app.packageName.equals(movingPkg));
            View card = CardViewFactory.createCard(
                    this, app, railTileW, railTileH, uiPrefs,
                    isMoving, false, true, forceLabels, this);
            if (firstHomeFocusTarget == null) {
                firstHomeFocusTarget = card;
            }
            favRail.addView(card);
        }

        View seeAllTile = GoogleTvHeroBuilder.createSeeAllTile(
                this, uiPrefs, railTileW, railTileH, density,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        exitMoveMode();
                        setStage(true, true);
                    }
                });
        if (firstHomeFocusTarget == null) {
            firstHomeFocusTarget = seeAllTile;
        }
        favRail.addView(seeAllTile);
        favScroll.addView(favRail);
        feed.addView(favScroll);

        if (firstHomeFocusTarget != null && !isAllAppsOpen) {
            firstHomeFocusTarget.setFocusedByDefault(true);
        }

        // 3. Shelf 2: Live TV & OTT Channels Rail (when enabled)
        if (repository.isOttWidgetEnabled()) {
            List<AppItem> ottApps = repository.getOttChannelApps(cachedAppsMap);
            if (profileManager != null && profileManager.isKidsMode()) {
                ottApps = profileManager.filterForCurrentProfile(ottApps);
            }
            List<TvChannelWidgetHelper.ChannelItem> liveCh = new ArrayList<>();
            if (iptvRepository != null) {
                List<IptvChannel> iptvTop = iptvRepository.getFavoriteOrTopChannels(12);
                for (IptvChannel ch : iptvTop) {
                    Intent playIntent = new Intent(this, IptvPlayerActivity.class);
                    playIntent.putExtra(IptvPlayerActivity.EXTRA_CHANNEL_ID, ch.id);
                    liveCh.add(new TvChannelWidgetHelper.ChannelItem(
                            ch.streamId, String.valueOf(ch.number), ch.name, playIntent));
                }
            }
            List<TvChannelWidgetHelper.ChannelItem> tvCh = TvChannelWidgetHelper.loadOnlyLiveTvChannels(this, 8);
            if (tvCh != null) liveCh.addAll(tvCh);

            String movingOtt = (moveZone == MoveZone.OTT) ? movingPkg : null;
            View ottWidget = OttWidgetFactory.buildOttWidget(
                    this, ottApps, liveCh, uiPrefs, movingOtt, density, this);
            if (ottWidget != null) {
                LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                op.bottomMargin = Math.round(16 * density);
                ottWidget.setLayoutParams(op);
                feed.addView(ottWidget);
            }
        }

        // 4. Shelf 3: Optional 2nd Home Section Horizontal Rail
        if (secondSectionTitle != null && secondSectionApps != null && !secondSectionApps.isEmpty()) {
            addGoogleTvRailHeader(feed, secondSectionTitle, density);
            HorizontalScrollView secScroll = new HorizontalScrollView(this);
            secScroll.setHorizontalScrollBarEnabled(false);
            secScroll.setClipChildren(false);
            secScroll.setClipToPadding(false);
            LinearLayout.LayoutParams ssp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ssp.bottomMargin = Math.round(16 * density);
            secScroll.setLayoutParams(ssp);

            LinearLayout secRail = new LinearLayout(this);
            secRail.setOrientation(LinearLayout.HORIZONTAL);
            secRail.setClipChildren(false);
            secRail.setClipToPadding(false);
            secRail.setPadding(Math.round(4 * density), Math.round(6 * density),
                    Math.round(18 * density), Math.round(6 * density));

            int secW = (aspect == UiPreferences.ASPECT_CIRCLE) ? railTileW : Math.round(156 * density);
            int secH = (aspect == UiPreferences.ASPECT_CIRCLE) ? railTileH : Math.round(88 * density);
            int maxSec = Math.min(12, secondSectionApps.size());
            for (int i = 0; i < maxSec; i++) {
                secRail.addView(CardViewFactory.createCard(
                        this, secondSectionApps.get(i), secW, secH, uiPrefs,
                        false, false, true, forceLabels, this));
            }
            secScroll.addView(secRail);
            feed.addView(secScroll);
        }

        // 5. Shelf 4: Custom Folders Horizontal Rail (when folders exist)
        if (folderManager != null) {
            List<String> fNames = folderManager.getFolderNames();
            if (!fNames.isEmpty()) {
                addGoogleTvRailHeader(feed, L10n.t(uiPrefs, "folders"), density);
                HorizontalScrollView fScroll = new HorizontalScrollView(this);
                fScroll.setHorizontalScrollBarEnabled(false);
                fScroll.setClipChildren(false);
                fScroll.setClipToPadding(false);

                LinearLayout fRail = new LinearLayout(this);
                fRail.setOrientation(LinearLayout.HORIZONTAL);
                fRail.setClipChildren(false);
                fRail.setClipToPadding(false);
                fRail.setPadding(Math.round(4 * density), Math.round(6 * density),
                        Math.round(18 * density), Math.round(6 * density));

                int fw = Math.round(156 * density);
                int fh = Math.round(88 * density);
                for (String fn : fNames) {
                    List<AppItem> fItems = folderManager.getFolderAppItems(fn, cachedAppsMap);
                    if (profileManager != null && profileManager.isKidsMode()) {
                        fItems = profileManager.filterForCurrentProfile(fItems);
                    }
                    fRail.addView(FolderTileView.createFolderTile(
                            this, fn, fItems, fw, fh, uiPrefs,
                            new FolderTileView.FolderCallbacks() {
                                @Override
                                public void onFolderClick(String folderName) {
                                    showFolderDetailDialog(folderName);
                                }

                                @Override
                                public void onFolderLongClick(String folderName) {
                                    showFolderAppPicker(folderName);
                                }
                            }));
                }
                fScroll.addView(fRail);
                feed.addView(fScroll);
            }
        }

        scrollView.addView(feed);
        homeDockContainer.addView(scrollView);
    }

    private void addGoogleTvRailHeader(LinearLayout parent, String title, float density) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.round(8 * density);
        lp.bottomMargin = Math.round(4 * density);
        tv.setLayoutParams(lp);
        tv.setText(title);
        tv.setTextColor(0xF0E8EAED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(15.5f, 1.14f));
        tv.setTypeface(UiFonts.MEDIUM);
        tv.setLetterSpacing(0.01f);
        tv.setShadowLayer(4f, 0f, 1f, 0x80000000);
        parent.addView(tv);
    }

    /**
     * Rebuilds ONLY the All Apps grid rows & header counter without rebuilding the persistent
     * search EditText, ensuring silky smooth live typing & D-Pad filtering.
     */
    private void rebuildAllAppsGridOnly(boolean preserveMoveFocus) {
        if (allAppsGridRows == null) return;
        allAppsGridRows.removeAllViews();
        firstDrawerFocusTarget = null;

        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        boolean showHidden = uiPrefs.isShowHiddenApps();
        List<AppItem> drawerApps = repository.getOrderedAppsForDrawer(cachedAppsMap, showHidden);
        if (profileManager != null && profileManager.isKidsMode()) {
            drawerApps = profileManager.filterForCurrentProfile(drawerApps);
        }
        List<AppItem> displayApps = filterAllApps(drawerApps);
        applyAllAppsSorting(displayApps);
        if (allAppsSortChip != null) {
            allAppsSortChip.setText(uiPrefs.getAllAppsSortName());
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        int horizontalPadding = Math.round(88 * density);
        int usableWidth = dm.widthPixels - horizontalPadding;
        int totalMarginPerCard = Math.round(12 * density);
        float aspectRatio = uiPrefs.getAspectRatio();

        String headerLabel;
        switch (currentFilter) {
            case FAVORITES: headerLabel = L10n.t(uiPrefs, "favorites"); break;
            case MEDIA: headerLabel = L10n.t(uiPrefs, "filter_media"); break;
            case GAMES: headerLabel = L10n.t(uiPrefs, "filter_games"); break;
            case TOOLS: headerLabel = L10n.t(uiPrefs, "filter_tools"); break;
            case ALL:
            default: headerLabel = L10n.t(uiPrefs, "apps"); break;
        }
        if (allAppsTitleTv != null) {
            String suffix = "  ·  " + displayApps.size();
            SpannableString span = new SpannableString(headerLabel + suffix);
            span.setSpan(new ForegroundColorSpan(0xFFF4F7FB), 0, headerLabel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new ForegroundColorSpan(0xB8DCE6F2), headerLabel.length(), span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            allAppsTitleTv.setText(span);
        }
        if (hiddenModeBadgeTv != null) {
            int hiddenCount = repository.getHiddenCount(cachedAppsMap);
            if (showHidden) {
                hiddenModeBadgeTv.setText(hiddenCount > 0
                        ? (L10n.t(uiPrefs, "hidden_on") + " (" + hiddenCount + ")")
                        : L10n.t(uiPrefs, "hidden_on"));
                hiddenModeBadgeTv.setVisibility(View.VISIBLE);
            } else {
                hiddenModeBadgeTv.setVisibility(View.GONE);
            }
        }

        if (displayApps.isEmpty()) {
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ep.topMargin = Math.round(48 * density);
            emptyBox.setLayoutParams(ep);

            TextView msg = new TextView(this);
            msg.setText(searchQuery.isEmpty()
                    ? L10n.t(uiPrefs, "empty_cat")
                    : "\"" + searchQuery + L10n.t(uiPrefs, "empty_search_suffix"));
            msg.setTextColor(0xFFE2E8F0);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(15f));
            msg.setTypeface(UiFonts.MEDIUM);
            msg.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
            emptyBox.addView(msg);

            if (!searchQuery.isEmpty() || currentFilter != AllAppsFilter.ALL) {
                final TextView resetBtn = new TextView(this);
                LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rbp.topMargin = Math.round(14 * density);
                resetBtn.setLayoutParams(rbp);
                resetBtn.setText(searchQuery.isEmpty()
                        ? L10n.t(uiPrefs, "show_all_apps") : L10n.t(uiPrefs, "clear_search"));
                resetBtn.setTextColor(0xFFEAF0FA);
                resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12.5f, 1.14f));
                resetBtn.setTypeface(UiFonts.MEDIUM);
                resetBtn.setPadding(Math.round(18 * density), Math.round(9 * density),
                        Math.round(18 * density), Math.round(9 * density));
                final GradientDrawable normalBg = new GradientDrawable();
                normalBg.setColor(0x36FFFFFF);
                normalBg.setCornerRadius(Math.round(18 * density));
                normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x48FFFFFF);
                final GradientDrawable focusBg = new GradientDrawable();
                focusBg.setColor(0xFFF4F7FB);
                focusBg.setCornerRadius(Math.round(18 * density));
                focusBg.setStroke(Math.round(2 * density), uiPrefs.getAccentColor());
                resetBtn.setBackground(normalBg);
                resetBtn.setFocusable(true);
                resetBtn.setFocusableInTouchMode(false);
                resetBtn.setClickable(true);
                resetBtn.setDefaultFocusHighlightEnabled(false);
                resetBtn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override
                    public void onFocusChange(View v, boolean hasFocus) {
                        resetBtn.setBackground(hasFocus ? focusBg : normalBg);
                        resetBtn.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFEAF0FA);
                        v.animate().scaleX(hasFocus ? 1.06f : 1f).scaleY(hasFocus ? 1.06f : 1f)
                                .setDuration(130).start();
                    }
                });
                resetBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        currentFilter = AllAppsFilter.ALL;
                        rebuildFilterChips(density, false);
                        clearSearchQueryAndFocusGrid();
                    }
                });
                emptyBox.addView(resetBtn);
                firstDrawerFocusTarget = resetBtn;
                if (isAllAppsOpen) {
                    firstDrawerFocusTarget.setFocusedByDefault(true);
                }
            }
            allAppsGridRows.addView(emptyBox);
            return;
        }

        int drawerCols = uiPrefs.getDrawerColumns();
        int drawerTileW = (usableWidth / drawerCols) - totalMarginPerCard;
        int drawerTileH = Math.round(drawerTileW * aspectRatio);
        if (uiPrefs.getCardAspect() == UiPreferences.ASPECT_CIRCLE) {
            int maxCircle = Math.round(118 * density);
            if (drawerTileW > maxCircle) {
                drawerTileW = maxCircle;
                drawerTileH = maxCircle;
            }
        }

        // v11.0 Visual 2x2 Folder Tiles row at top of All Apps when custom folders exist
        View firstFolderTile = null;
        if (searchQuery.isEmpty() && currentFilter == AllAppsFilter.ALL && folderManager != null) {
            List<String> fNames = folderManager.getFolderNames();
            if (!fNames.isEmpty()) {
                LinearLayout folderRow = new LinearLayout(this);
                folderRow.setOrientation(LinearLayout.HORIZONTAL);
                folderRow.setClipChildren(false);
                folderRow.setClipToPadding(false);
                LinearLayout.LayoutParams frp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                frp.bottomMargin = Math.round(8 * density);
                folderRow.setLayoutParams(frp);

                int shown = Math.min(fNames.size(), drawerCols);
                for (int fi = 0; fi < shown; fi++) {
                    final String fn = fNames.get(fi);
                    List<AppItem> fItems = folderManager.getFolderAppItems(fn, cachedAppsMap);
                    if (profileManager != null && profileManager.isKidsMode()) {
                        fItems = profileManager.filterForCurrentProfile(fItems);
                    }
                    View ft = FolderTileView.createFolderTile(
                            this, fn, fItems, drawerTileW, drawerTileH, uiPrefs,
                            new FolderTileView.FolderCallbacks() {
                                @Override
                                public void onFolderClick(String folderName) {
                                    showFolderDetailDialog(folderName);
                                }

                                @Override
                                public void onFolderLongClick(String folderName) {
                                    showFolderAppPicker(folderName);
                                }
                            });
                    if (firstFolderTile == null) firstFolderTile = ft;
                    folderRow.addView(ft);
                }
                allAppsGridRows.addView(folderRow);
            }
        }

        firstDrawerFocusTarget = addAppRows(
                allAppsGridRows, displayApps, drawerCols, drawerTileW, drawerTileH,
                MoveZone.ALL_APPS, false, false, density);
        if (firstDrawerFocusTarget == null) {
            firstDrawerFocusTarget = firstFolderTile;
        }
        if (firstDrawerFocusTarget != null && isAllAppsOpen) {
            firstDrawerFocusTarget.setFocusedByDefault(true);
        }

        if (preserveMoveFocus && movingPkg != null && moveZone == MoveZone.ALL_APPS) {
            final View target = allAppsGridRows.findViewWithTag(movingPkg);
            if (target != null) {
                target.requestFocus();
                target.post(new Runnable() {
                    @Override public void run() { target.requestFocus(); }
                });
            }
        }
    }

    private List<AppItem> filterAllApps(List<AppItem> source) {
        Locale searchLoc = L10n.getEffectiveLocale(uiPrefs);
        String normQuery = searchQuery == null ? "" : searchQuery.trim().toLowerCase(searchLoc);
        List<AppItem> filtered = new ArrayList<>();
        for (AppItem item : source) {
            boolean catOk;
            if (currentFilter == AllAppsFilter.FAVORITES) {
                catOk = item.isFavorite;
            } else if (currentFilter == AllAppsFilter.MEDIA) {
                catOk = (item.category == CategoryManager.CAT_MEDIA)
                        || AppRepository.isMediaOrTvPackage(item.packageName);
            } else if (currentFilter == AllAppsFilter.GAMES) {
                catOk = (item.category == CategoryManager.CAT_GAMES);
            } else if (currentFilter == AllAppsFilter.TOOLS) {
                catOk = (item.category == CategoryManager.CAT_TOOLS);
            } else {
                catOk = true;
            }
            if (!catOk) continue;

            if (!normQuery.isEmpty()) {
                String disp = item.getDisplayLabel().toLowerCase(searchLoc);
                String lbl = item.label != null ? item.label.toLowerCase(searchLoc) : "";
                String pkg = item.packageName != null ? item.packageName.toLowerCase(Locale.US) : "";
                if (!disp.contains(normQuery) && !lbl.contains(normQuery) && !pkg.contains(normQuery)) {
                    continue;
                }
            }
            filtered.add(item);
        }
        return filtered;
    }

    private void addSectionHeader(LinearLayout parent, String title, String countText, float density) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(false);
        row.setClickable(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Math.round(2 * density);
        rlp.bottomMargin = Math.round(6 * density);
        rlp.leftMargin = Math.round(6 * density);
        row.setLayoutParams(rlp);

        TextView tv = new TextView(this);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (countText != null) {
            String suffix = "  ·  " + countText;
            SpannableString span = new SpannableString(title + suffix);
            span.setSpan(new ForegroundColorSpan(DesignTokens.INK_PRIMARY), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new ForegroundColorSpan(DesignTokens.INK_SECONDARY), title.length(), span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setText(span);
        } else {
            tv.setText(title);
            tv.setTextColor(0xF5FFFFFF);
        }

        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(14.5f));
        tv.setTypeface(UiFonts.MEDIUM);
        tv.setLetterSpacing(0.02f);
        tv.setShadowLayer(6f, 0f, 1.5f, 0x99000000);
        row.addView(tv);
        parent.addView(row);
    }

    private View createFilterChip(
            String label,
            final AllAppsFilter targetFilter,
            final float density) {

        final boolean active = (currentFilter == targetFilter);
        final TextView chip = new TextView(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = Math.round(6 * density);
        chip.setLayoutParams(cp);
        chip.setText(label);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        chip.setTypeface(active ? UiFonts.MEDIUM : UiFonts.REGULAR);
        chip.setTextColor(active ? 0xFFFFFFFF : 0xC8CBD5E1);
        chip.setPadding(Math.round(12 * density), Math.round(5 * density),
                Math.round(12 * density), Math.round(5 * density));
        chip.setFocusable(true);
        chip.setFocusableInTouchMode(false);
        chip.setClickable(true);
        chip.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg;
        if (active) {
            normalBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x44FFFFFF, 0x26FFFFFF});
            normalBg.setCornerRadius(Math.round(15 * density));
            normalBg.setStroke(Math.max(1, Math.round(1.4f * density)), uiPrefs.getAccentColor());
        } else {
            normalBg = new GradientDrawable();
            normalBg.setColor(0x180A101C);
            normalBg.setCornerRadius(Math.round(15 * density));
            normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x28FFFFFF);
        }

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF8FAFC);
        focusBg.setCornerRadius(Math.round(15 * density));
        focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());

        chip.setBackground(normalBg);
        chip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());
                }
                chip.setBackground(hasFocus ? focusBg : normalBg);
                chip.setTextColor(hasFocus ? 0xFF0B0E14 : (active ? 0xFFFFFFFF : 0xC8CBD5E1));
                chip.setTypeface(hasFocus ? UiFonts.MEDIUM : (active ? UiFonts.MEDIUM : UiFonts.REGULAR));
            }
        });
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentFilter != targetFilter) {
                    currentFilter = targetFilter;
                    rebuildFilterChips(density, true);
                    rebuildAllAppsGridOnly(false);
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
            boolean centerRow,
            float density) {

        View firstCard = null;
        LinearLayout currentRow = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % cols == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                if (centerRow) {
                    currentRow.setGravity(Gravity.CENTER_HORIZONTAL);
                }
                currentRow.setClipChildren(false);
                currentRow.setClipToPadding(false);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = Math.round(2 * density);
                currentRow.setLayoutParams(rp);
                parent.addView(currentRow);
            }
            AppItem item = items.get(i);
            boolean isMoving = (moveZone == zone) && movingPkg != null && movingPkg.equals(item.packageName);
            boolean isHidden = (zone == MoveZone.ALL_APPS) && repository.isHidden(item.packageName);
            View card = CardViewFactory.createCard(
                    this, item, tileWidth, tileHeight, uiPrefs,
                    isMoving, isHidden, isSingleRow, this);
            if (firstCard == null) {
                firstCard = card;
            }
            currentRow.addView(card);
        }
        return firstCard;
    }

    // Live Move Mode transitions
    private void enterMoveMode(MoveZone zone, String pkg) {
        if (zone == MoveZone.ALL_APPS && (!searchQuery.isEmpty() || currentFilter != AllAppsFilter.ALL)) {
            clearSearchQueryQuietly();
            currentFilter = AllAppsFilter.ALL;
        }
        moveZone = zone;
        movingPkg = pkg;
        updateMoveDotColor();
        if (moveModeBanner != null) {
            moveModeBanner.setVisibility(View.VISIBLE);
        }
        refreshUpdateBannerVisibility();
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
        refreshUpdateBannerVisibility();
        if (prevZone == MoveZone.OTT) {
            reloadWidgets();
            if (prevPkg != null && widgetAreaContainer != null) {
                View target = widgetAreaContainer.findViewWithTag("ott:" + prevPkg);
                if (target != null) target.requestFocus();
            }
        } else {
            reloadAppsGrid(false);
            View container = (prevZone == MoveZone.FAVORITES) ? homeDockContainer : allAppsGridRows;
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
                rebuildAllAppsGridOnly(true);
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
        if (ambientAuraDrawable != null && uiPrefs.isAmbientAuraEnabled() && !uiPrefs.isTurboActive()) {
            ambientAuraDrawable.animateToColor(glowColor);
        }
    }

    @Override
    public void onAppClick(AppItem item) {
        if (usageTracker != null) {
            usageTracker.recordLaunch(item.packageName);
        }
        try {
            startActivity(item.launchIntent);
        } catch (Exception e) {
            Toast.makeText(this, item.getDisplayLabel() + L10n.t(uiPrefs, "open_failed_suffix"), Toast.LENGTH_SHORT).show();
        }
    }

    private void applyAllAppsSorting(List<AppItem> list) {
        if (list == null || list.size() <= 1 || moveZone == MoveZone.ALL_APPS) return;
        int sortMode = uiPrefs.getAllAppsSortMode();
        if (sortMode == UiPreferences.SORT_AZ) {
            Collections.sort(list, new Comparator<AppItem>() {
                @Override
                public int compare(AppItem a, AppItem b) {
                    return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
                }
            });
        } else if (sortMode == UiPreferences.SORT_MOST_USED && usageTracker != null) {
            usageTracker.sortByMostUsed(list);
        } else if (sortMode == UiPreferences.SORT_RECENT && usageTracker != null) {
            usageTracker.sortByRecent(list);
        }
    }

    private void maybeScheduleBootAutoLaunch() {
        if (bootAutoLaunchConsumed) return;
        bootAutoLaunchConsumed = true;
        final String pkg = uiPrefs.getBootAutoApp();
        if (pkg == null || pkg.isEmpty() || cachedAppsMap == null) return;
        final AppItem target = cachedAppsMap.get(pkg);
        if (target == null || target.launchIntent == null) return;
        if (bootAutoBanner != null && bootAutoBannerText != null) {
            bootAutoBannerText.setText(target.getDisplayLabel() + " " + L10n.t(uiPrefs, "launching")
                    + "  ·  " + L10n.t(uiPrefs, "cancel_back"));
            bootAutoBanner.setVisibility(View.VISIBLE);
        }
        pendingBootLaunchRunnable = new Runnable() {
            @Override
            public void run() {
                pendingBootLaunchRunnable = null;
                if (bootAutoBanner != null) bootAutoBanner.setVisibility(View.GONE);
                if (!isFinishing() && !isDestroyed()) {
                    onAppClick(target);
                }
            }
        };
        mainHandler.postDelayed(pendingBootLaunchRunnable, 2000L);
    }

    private boolean cancelPendingBootAutoLaunch() {
        if (pendingBootLaunchRunnable != null) {
            mainHandler.removeCallbacks(pendingBootLaunchRunnable);
            pendingBootLaunchRunnable = null;
            if (bootAutoBanner != null) bootAutoBanner.setVisibility(View.GONE);
            return true;
        }
        return false;
    }

    @Override
    public void onAppOptions(final AppItem item) {
        final boolean isHidden = repository.isHidden(item.packageName);
        List<String> options = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        if (isHidden) {
            options.add(L10n.t(uiPrefs, "opt_unhide"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.unhidePackage(item.packageName);
                    Toast.makeText(MainActivity.this,
                            item.getDisplayLabel() + L10n.t(uiPrefs, "app_unhidden_suffix"), Toast.LENGTH_SHORT).show();
                    refreshAfterAppMutation(item.packageName);
                }
            });
        } else {
            final MoveZone targetZone = isAllAppsOpen ? MoveZone.ALL_APPS : MoveZone.FAVORITES;
            options.add(L10n.t(uiPrefs, "opt_move"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    enterMoveMode(targetZone, item.packageName);
                }
            });

            if (item.isFavorite) {
                options.add(L10n.t(uiPrefs, "opt_fav_remove"));
                actions.add(new Runnable() {
                    @Override
                    public void run() {
                        repository.toggleFavorite(item.packageName);
                        item.isFavorite = false;
                        refreshAfterAppMutation(isAllAppsOpen ? item.packageName : null);
                    }
                });
            } else {
                options.add(L10n.t(uiPrefs, "opt_fav_add"));
                actions.add(new Runnable() {
                    @Override
                    public void run() {
                        repository.toggleFavorite(item.packageName);
                        item.isFavorite = true;
                        refreshAfterAppMutation(item.packageName);
                    }
                });
            }

            options.add(L10n.t(uiPrefs, "opt_hide"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.hidePackage(item.packageName);
                    item.isFavorite = false;
                    Toast.makeText(MainActivity.this,
                            item.getDisplayLabel() + L10n.t(uiPrefs, "app_hidden_suffix"),
                            Toast.LENGTH_SHORT).show();
                    refreshAfterAppMutation(null);
                }
            });

            options.add(L10n.t(uiPrefs, "opt_customize"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    showTileCustomizationDialog(item);
                }
            });
        }

        final boolean isVirtualIptv = AppRepository.VIRTUAL_IPTV_PKG.equals(item.packageName);
        if (isVirtualIptv) {
            options.add(L10n.t(uiPrefs, "iptv_title"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    onOpenIptvSetup();
                }
            });
        } else {
            options.add(L10n.t(uiPrefs, "opt_info"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        info.setData(Uri.parse("package:" + item.packageName));
                        startActivity(info);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, L10n.t(uiPrefs, "app_info_failed"), Toast.LENGTH_SHORT).show();
                    }
                }
            });

            options.add(L10n.t(uiPrefs, "opt_uninstall"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent del = new Intent(Intent.ACTION_DELETE);
                        del.setData(Uri.parse("package:" + item.packageName));
                        startActivity(del);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, L10n.t(uiPrefs, "uninstall_failed"), Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        if (!isHidden) {
            options.add(L10n.t(uiPrefs, "opt_folder"));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    showAssignAppToFolderDialog(item);
                }
            });
        }

        TvDialogHelper.showListDialog(
                this,
                item.getDisplayLabel(),
                isHidden ? L10n.t(uiPrefs, "hidden_app_prefix") + item.packageName : item.packageName,
                options,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        actions.get(index).run();
                    }
                });
    }

    private void showTileCustomizationDialog(final AppItem item) {
        List<String> opts = new ArrayList<>();
        final List<Runnable> acts = new ArrayList<>();

        opts.add(L10n.t(uiPrefs, "tile_rename"));
        acts.add(new Runnable() {
            @Override
            public void run() {
                TvDialogHelper.showInputDialog(
                        MainActivity.this,
                        L10n.t(uiPrefs, "tile_rename"),
                        L10n.t(uiPrefs, "tile_rename_hint"),
                        item.getDisplayLabel(),
                        L10n.t(uiPrefs, "save"),
                        new TvDialogHelper.OnTextSubmitted() {
                            @Override
                            public void onSubmit(String text) {
                                tileCustomStore.setCustomLabel(item.packageName, text);
                                item.displayLabel = text;
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "tile_renamed_prefix") + text, Toast.LENGTH_SHORT).show();
                                refreshAfterAppMutation(item.packageName);
                            }
                        });
            }
        });

        opts.add(L10n.t(uiPrefs, "tile_pick_color"));
        acts.add(new Runnable() {
            @Override
            public void run() {
                int currentPreset = tileCustomStore.getCustomColorPreset(item.packageName);
                List<String> colors = new ArrayList<>();
                colors.add((currentPreset < 0 ? "✓  " : "") + L10n.t(uiPrefs, "tile_color_auto"));
                int presetCount = TileCustomizationStore.getColorPresetCount();
                for (int i = 0; i < presetCount; i++) {
                    colors.add((currentPreset == i ? "✓  " : "")
                            + TileCustomizationStore.getColorPresetName(uiPrefs, i));
                }
                TvDialogHelper.showListDialog(
                        MainActivity.this,
                        L10n.t(uiPrefs, "tile_color_title"),
                        item.getDisplayLabel(),
                        colors,
                        new TvDialogHelper.OnItemSelected() {
                            @Override
                            public void onSelect(int which) {
                                int chosen = which - 1;
                                tileCustomStore.setCustomColorPreset(item.packageName, chosen);
                                item.customColorPreset = chosen;
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "tile_color_updated"), Toast.LENGTH_SHORT).show();
                                refreshAfterAppMutation(item.packageName);
                            }
                        });
            }
        });

        opts.add(L10n.t(uiPrefs, "tile_banner_gallery"));
        acts.add(new Runnable() {
            @Override
            public void run() {
                pendingBannerPkg = item.packageName;
                TileCustomizationStore.openSystemBannerPicker(MainActivity.this);
            }
        });

        opts.add(L10n.t(uiPrefs, "tile_banner_usb"));
        acts.add(new Runnable() {
            @Override
            public void run() {
                final List<File> found = WallpaperManagerHelper.scanLocalImages(MainActivity.this);
                if (found.isEmpty()) {
                    Toast.makeText(MainActivity.this,
                            L10n.t(uiPrefs, "no_local_images"),
                            Toast.LENGTH_LONG).show();
                    return;
                }
                List<String> labels = new ArrayList<>();
                for (File f : found) {
                    String parent = f.getParentFile() != null ? f.getParentFile().getName() : "";
                    labels.add(f.getName() + "  (" + parent + ")");
                }
                TvDialogHelper.showListDialog(
                        MainActivity.this,
                        L10n.t(uiPrefs, "tile_banner_title"),
                        found.size() + L10n.t(uiPrefs, "images_found_suffix"),
                        labels,
                        new TvDialogHelper.OnItemSelected() {
                            @Override
                            public void onSelect(int idx) {
                                File selected = found.get(idx);
                                if (tileCustomStore.saveCustomBannerFromFile(item.packageName, selected)) {
                                    item.customBanner = tileCustomStore.loadCustomBanner(MainActivity.this, item.packageName);
                                    Toast.makeText(MainActivity.this,
                                            L10n.t(uiPrefs, "banner_applied"), Toast.LENGTH_SHORT).show();
                                    refreshAfterAppMutation(item.packageName);
                                } else {
                                    Toast.makeText(MainActivity.this,
                                            L10n.t(uiPrefs, "img_read_failed"), Toast.LENGTH_SHORT).show();
                                }
                            }
                        });
            }
        });

        if (tileCustomStore.hasCustomization(this, item.packageName)) {
            opts.add(L10n.t(uiPrefs, "tile_reset"));
            acts.add(new Runnable() {
                @Override
                public void run() {
                    tileCustomStore.resetCustomization(MainActivity.this, item.packageName);
                    item.displayLabel = item.label;
                    item.customColorPreset = -1;
                    item.customBanner = null;
                    Toast.makeText(MainActivity.this,
                            L10n.t(uiPrefs, "tile_reset_done"), Toast.LENGTH_SHORT).show();
                    refreshAfterAppMutation(item.packageName);
                }
            });
        }

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "opt_customize"),
                item.getDisplayLabel() + " · " + item.packageName,
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        acts.get(which).run();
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
        options.add(L10n.t(uiPrefs, "opt_move"));
        options.add(L10n.t(uiPrefs, "ott_remove_strip"));

        TvDialogHelper.showListDialog(
                this,
                item.getDisplayLabel(),
                L10n.t(uiPrefs, "ott_manage_title"),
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
        if (ambientAuraDrawable != null && uiPrefs.isAmbientAuraEnabled() && !uiPrefs.isTurboActive()) {
            ambientAuraDrawable.animateToColor(glowColor);
        }
    }

    @Override
    public void onAddOttClick() {
        openOttChannelPicker();
    }

    private void refreshAfterAppMutation(String focusPkg) {
        reloadWidgets();
        reloadAppsGrid(false);
        if (focusPkg != null) {
            View container = isAllAppsOpen ? allAppsGridRows : homeDockContainer;
            if (container != null) {
                final View target = container.findViewWithTag(focusPkg);
                if (target != null) {
                    target.requestFocus();
                    target.post(new Runnable() {
                        @Override
                        public void run() {
                            if (moveZone == MoveZone.NONE
                                    && (settingsDrawer == null || !settingsDrawer.isOpen())) {
                                target.requestFocus();
                            }
                        }
                    });
                }
            }
        }
        if (settingsDrawer != null && settingsDrawer.isOpen()) {
            settingsDrawer.refreshCurrentPage();
        }
    }

    @Override
    public void onWeatherUpdated() {
        reloadWidgets();
        if (settingsDrawer != null && settingsDrawer.isOpen()) {
            settingsDrawer.refreshCurrentPage();
        }
    }

    // SettingsDrawer callbacks
    @Override
    public void onAppearanceChanged() {
        updateMoveDotColor();
        updateTopBarTypography();
        updateGoogleTvChromeState();
        applyNightDimmer();
        reloadWidgets();
        reloadAppsGrid(false);
    }

    @Override
    public void onBackgroundChanged() {
        applyBackground();
    }

    @Override
    public void onWidgetsChanged() {
        updateTopClockVisibility();
        resetScreensaverIdleTimer();
        reloadWidgets();
        reloadAppsGrid(false);
    }

    @Override
    public void onOpenOttPicker() {
        openOttChannelPicker();
    }

    @Override
    public void onOpenCustomGroupPicker() {
        openCustomGroupPicker();
    }

    @Override
    public void onOpenHiddenApps() {
        showHiddenAppsDialog();
    }

    @Override
    public void onBoostMemory() {
        if (bgExecutor.isShutdown()) return;
        final Context appCtx = getApplicationContext();
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final SystemStatusHelper.BoostResult res = SystemStatusHelper.boostMemory(appCtx);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        Toast.makeText(MainActivity.this, res.formatMessage(uiPrefs), Toast.LENGTH_LONG).show();
                        if (settingsDrawer != null && settingsDrawer.isOpen()) {
                            settingsDrawer.refreshCurrentPage();
                        }
                    }
                });
            }
        });
    }

    @Override
    public void onOpenBackupRestore() {
        List<String> opts = new ArrayList<>();
        opts.add(L10n.t(uiPrefs, "backup_local_export"));
        opts.add(L10n.t(uiPrefs, "backup_local_import"));
        opts.add(L10n.t(uiPrefs, "backup_saf_export"));
        opts.add(L10n.t(uiPrefs, "backup_saf_import"));

        File existing = BackupRestoreManager.findLatestLocalBackup(this);
        String sub = existing != null
                ? (L10n.t(uiPrefs, "backup_existing_prefix") + existing.getName())
                : L10n.t(uiPrefs, "backup_subtitle");

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "backup_restore"),
                sub,
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == 0) {
                            File saved = BackupRestoreManager.exportBackupToDefaultFile(
                                    MainActivity.this, tileCustomStore);
                            if (saved != null) {
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "backup_saved_prefix") + saved.getName(),
                                        Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "backup_save_failed"), Toast.LENGTH_SHORT).show();
                            }
                        } else if (which == 1) {
                            if (BackupRestoreManager.importBackupFromLocalFile(
                                    MainActivity.this, tileCustomStore)) {
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "backup_restored_ok"),
                                        Toast.LENGTH_LONG).show();
                                applyAfterBackupRestore();
                            } else {
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "backup_local_missing"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        } else if (which == 2) {
                            BackupRestoreManager.openSafExportPicker(MainActivity.this);
                        } else if (which == 3) {
                            BackupRestoreManager.openSafImportPicker(MainActivity.this);
                        }
                    }
                });
    }

    @Override
    public void onLanguageChanged() {
        if (appsToggleLabel != null) {
            appsToggleLabel.setText(L10n.t(uiPrefs, isAllAppsOpen ? "home" : "apps"));
        }
        if (micBtnLabel != null) micBtnLabel.setText(L10n.t(uiPrefs, "assistant"));
        if (hdmiBtnLabel != null) hdmiBtnLabel.setText(L10n.t(uiPrefs, "inputs"));
        if (settingsBtnLabel != null) settingsBtnLabel.setText(L10n.t(uiPrefs, "customize"));
        updateGoogleTvChromeState();
        applyMoveHudText();
        if (allAppsSearchInput != null) allAppsSearchInput.setHint(L10n.t(uiPrefs, "search_hint"));
        if (hiddenModeBadgeTv != null) hiddenModeBadgeTv.setText(L10n.t(uiPrefs, "hidden_on"));
        if (allAppsSortChip != null) allAppsSortChip.setText(uiPrefs.getAllAppsSortName());
        updateCompactDateText();
        rebuildFilterChips(getResources().getDisplayMetrics().density, false);
        reloadWidgets();
        reloadAllAsync(false);
    }

    @Override
    public void onOpenBootAppPicker() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        final List<AppItem> visible = repository.getOrderedVisibleApps(cachedAppsMap);
        final String curBoot = uiPrefs.getBootAutoApp();
        List<String> labels = new ArrayList<>();
        labels.add((curBoot.isEmpty() ? "✓  " : "") + L10n.t(uiPrefs, "off"));
        for (AppItem a : visible) {
            labels.add((curBoot.equals(a.packageName) ? "✓  " : "") + a.getDisplayLabel());
        }
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "boot_app"),
                curBoot.isEmpty() ? L10n.t(uiPrefs, "off") : curBoot,
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index == 0) {
                            uiPrefs.setBootAutoApp("");
                        } else if (index - 1 < visible.size()) {
                            uiPrefs.setBootAutoApp(visible.get(index - 1).packageName);
                        }
                        if (settingsDrawer != null && settingsDrawer.isOpen()) {
                            settingsDrawer.refreshCurrentPage();
                        }
                    }
                });
    }

    @Override
    public void onOpenTvInputs() {
        TvInputHelper.showInputSwitcherDialog(this, uiPrefs);
    }

    @Override
    public void onOpenFoldersManager() {
        showFoldersManagerDialog();
    }

    @Override
    public void onOpenRemoteShortcuts() {
        showRemoteShortcutsDialog();
    }

    @Override
    public void onLaunchScreensaver() {
        if (screensaverOverlay != null) {
            if (liveShaderView != null) {
                liveShaderView.onPause();
            }
            screensaverOverlay.show();
        }
    }

    @Override
    public void onOpenDiagnostics() {
        long availRam = SystemStatusHelper.getAvailableRamMb(this);
        long totalRam = SystemStatusHelper.getTotalRamMb(this);
        int appCount = (cachedAppsMap != null) ? cachedAppsMap.size() : 0;
        int folderCount = (folderManager != null) ? folderManager.getFolderCount() : 0;
        String appVer = UpdateChecker.getCurrentVersionName(this);
        List<String> lines = new ArrayList<>();
        lines.add(L10n.t(uiPrefs, "diag_version") + ": Fast TV Launcher (FTL) v" + appVer);
        lines.add(L10n.t(uiPrefs, "diag_cold_start") + ": " + lastColdStartMs + " ms  ·  "
                + L10n.t(uiPrefs, "diag_last_resume") + ": " + lastResumeMs + " ms");
        lines.add(L10n.t(uiPrefs, "diag_turbo_engine") + ": " + uiPrefs.getPerfModeName() + " "
                + L10n.t(uiPrefs, uiPrefs.isTurboActive() ? "diag_active_tag" : "diag_standard_tag"));
        lines.add("RAM: " + availRam + L10n.t(uiPrefs, "diag_ram_free_mid")
                + totalRam + L10n.t(uiPrefs, "diag_ram_total_suffix"));
        lines.add(L10n.t(uiPrefs, "diag_installed_apps") + ": " + appCount + "  ·  "
                + L10n.t(uiPrefs, "folders") + ": " + folderCount);
        lines.add(L10n.t(uiPrefs, "diag_profile") + ": " + profileManager.getStatusLabel(uiPrefs, cachedAppsMap));
        lines.add("↻ " + L10n.t(uiPrefs, "diag_rebuild_cache"));

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "perf_diagnostics"),
                "v" + appVer + "  ·  " + L10n.t(uiPrefs, "diag_engine_subtitle"),
                lines,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index == 6) {
                            AsyncAppLoader.clearDrawableCache();
                            ColorExtractor.clearAllCaches();
                            IconQualityInspector.clearCache();
                            WallpaperManagerHelper.clearWallpaperCache();
                            lastWallpaperSignature = "";
                            lastWidgetSignature = "";
                            applyBackground();
                            reloadAllAsync(false);
                            Toast.makeText(MainActivity.this, L10n.t(uiPrefs, "cache_rebuilt"), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private boolean isNetworkOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void scheduleSilentUpdateCheck() {
        if (pendingAutoUpdateCheck != null) {
            autoUpdateHandler.removeCallbacks(pendingAutoUpdateCheck);
        }
        long now = System.currentTimeMillis();
        if (!UpdateChecker.shouldAutoCheck(uiPrefs.getLastUpdateCheckMs(), now)) {
            refreshUpdateBannerVisibility();
            return;
        }
        pendingAutoUpdateCheck = new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                if (!isNetworkOnline()) return;
                long checkTime = System.currentTimeMillis();
                if (!UpdateChecker.shouldAutoCheck(uiPrefs.getLastUpdateCheckMs(), checkTime)) return;
                uiPrefs.setLastUpdateCheckMs(checkTime);
                UpdateChecker.checkLatestRelease(MainActivity.this, new UpdateChecker.Callback() {
                    @Override
                    public void onResult(UpdateChecker.CheckResult result) {
                        if (isFinishing() || isDestroyed()) return;
                        if (UpdateChecker.shouldNotifyUpdate(result, uiPrefs.getDismissedUpdateVersion())) {
                            pendingUpdateResult = result;
                            refreshUpdateBannerVisibility();
                            if ((settingsDrawer == null || !settingsDrawer.isOpen())
                                    && (otaDownloadDialog == null || !otaDownloadDialog.isShowing())
                                    && moveZone == MoveZone.NONE) {
                                Toast.makeText(
                                        MainActivity.this,
                                        L10n.t(uiPrefs, "update_toast_ready") + result.latestVersion,
                                        Toast.LENGTH_LONG).show();
                            }
                        } else if (result != null && result.status == UpdateChecker.Status.UP_TO_DATE) {
                            pendingUpdateResult = null;
                            refreshUpdateBannerVisibility();
                        }
                    }
                });
            }
        };
        autoUpdateHandler.postDelayed(pendingAutoUpdateCheck, 2500L);
    }

    private void refreshUpdateBannerVisibility() {
        if (updateBannerPill == null || updateBannerTextView == null) return;
        boolean shouldShow = (moveZone == MoveZone.NONE)
                && UpdateChecker.shouldNotifyUpdate(pendingUpdateResult, uiPrefs.getDismissedUpdateVersion());
        if (shouldShow) {
            updateBannerTextView.setText(
                    L10n.t(uiPrefs, "update_banner_prefix")
                            + " v" + pendingUpdateResult.latestVersion
                            + "  —  " + L10n.t(uiPrefs, "update_banner_cta"));
            if (updateBannerPill.getVisibility() != View.VISIBLE) {
                long dur = DesignTokens.scaledDuration(this, uiPrefs, DesignTokens.DUR_OVERLAY_MS);
                updateBannerPill.animate().cancel();
                updateBannerPill.setVisibility(View.VISIBLE);
                if (dur == 0L) {
                    updateBannerPill.setAlpha(1f);
                } else {
                    updateBannerPill.setAlpha(0f);
                    updateBannerPill.animate()
                            .alpha(1f)
                            .setDuration(dur)
                            .setInterpolator(DesignTokens.EASE_OUT_STANDARD)
                            .start();
                }
            }
        } else {
            updateBannerPill.animate().cancel();
            updateBannerPill.setVisibility(View.GONE);
        }
    }

    private void showUpdateNotificationModal(final UpdateChecker.CheckResult res) {
        if (res == null || !res.canInAppOta() || isFinishing() || isDestroyed()) return;
        final float density = getResources().getDisplayMetrics().density;
        final android.app.Dialog dialog = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);

        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(DesignTokens.SCRIM_DRAWER);
        backdrop.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Math.round(28 * density), Math.round(24 * density),
                Math.round(28 * density), Math.round(24 * density));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(DesignTokens.SURFACE_CARD);
        cardBg.setCornerRadius(Math.round(DesignTokens.RADIUS_SHEET * density));
        cardBg.setStroke(Math.max(1, Math.round(1f * density)), DesignTokens.HAIRLINE_STRONG);
        card.setBackground(cardBg);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                Math.round(480 * density), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        card.setLayoutParams(cp);

        TextView titleTv = new TextView(this);
        titleTv.setText(L10n.t(uiPrefs, "update_available") + "  (v" + res.latestVersion + ")");
        titleTv.setTextColor(DesignTokens.INK_PRIMARY);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(UiFonts.SP_SHEET_TITLE, 1.15f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        card.addView(titleTv);

        String sizeStr = (res.apkSizeBytes > 0L)
                ? String.format(Locale.US, " · %.1f MB", res.apkSizeBytes / (1024f * 1024f))
                : "";
        TextView verTv = new TextView(this);
        verTv.setText("v" + res.currentVersion + " → v" + res.latestVersion + sizeStr);
        verTv.setTextColor(0xFF34D399);
        verTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13f, 1.14f));
        verTv.setTypeface(UiFonts.MEDIUM);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vp.topMargin = Math.round(6 * density);
        verTv.setLayoutParams(vp);
        card.addView(verTv);

        if (!res.releaseNotes.isEmpty()) {
            TextView notesTv = new TextView(this);
            notesTv.setText(res.releaseNotes);
            notesTv.setTextColor(DesignTokens.INK_SECONDARY);
            notesTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13f, 1.14f));
            notesTv.setLineSpacing(Math.round(3 * density), 1f);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            np.topMargin = Math.round(12 * density);
            notesTv.setLayoutParams(np);
            card.addView(notesTv);
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.topMargin = Math.round(22 * density);
        btnRow.setLayoutParams(brp);

        View laterBtn = createDialogPillButton(L10n.t(uiPrefs, "update_later"), density, false, new Runnable() {
            @Override
            public void run() {
                uiPrefs.setDismissedUpdateVersion(res.latestVersion);
                refreshUpdateBannerVisibility();
                dialog.dismiss();
            }
        });
        btnRow.addView(laterBtn);

        View updateNowBtn = createDialogPillButton(L10n.t(uiPrefs, "update_now"), density, false, new Runnable() {
            @Override
            public void run() {
                dialog.dismiss();
                showOtaDownloadDialog(res);
            }
        });
        ((LinearLayout.LayoutParams) updateNowBtn.getLayoutParams()).leftMargin = Math.round(10 * density);
        btnRow.addView(updateNowBtn);

        card.addView(btnRow);
        backdrop.addView(card);
        dialog.setContentView(backdrop);
        dialog.show();
        updateNowBtn.requestFocus();
    }

    @Override
    public void onCheckForUpdates() {
        Toast.makeText(this, L10n.t(uiPrefs, "update_checking"), Toast.LENGTH_SHORT).show();
        uiPrefs.setLastUpdateCheckMs(System.currentTimeMillis());
        UpdateChecker.checkLatestRelease(this, new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.CheckResult result) {
                if (isFinishing() || isDestroyed()) return;
                if (result != null && result.status == UpdateChecker.Status.UPDATE_AVAILABLE && result.canInAppOta()) {
                    pendingUpdateResult = result;
                    uiPrefs.setDismissedUpdateVersion("");
                    refreshUpdateBannerVisibility();
                } else if (result != null && result.status == UpdateChecker.Status.UP_TO_DATE) {
                    pendingUpdateResult = null;
                    refreshUpdateBannerVisibility();
                }
                showUpdateResultDialog(result);
            }
        });
    }

    private void showUpdateResultDialog(final UpdateChecker.CheckResult res) {
        if (res == null || isFinishing() || isDestroyed()) return;
        String subtitle;
        if (res.status == UpdateChecker.Status.UPDATE_AVAILABLE) {
            subtitle = L10n.t(uiPrefs, "update_available") + ": v" + res.latestVersion;
        } else if (res.status == UpdateChecker.Status.UP_TO_DATE) {
            subtitle = L10n.t(uiPrefs, "update_up_to_date") + " (v" + res.currentVersion + ")";
        } else if (res.status == UpdateChecker.Status.NO_RELEASE_YET) {
            subtitle = L10n.t(uiPrefs, "update_no_release");
        } else {
            subtitle = L10n.t(uiPrefs, "update_error");
        }

        List<String> rows = new ArrayList<>();
        rows.add(L10n.t(uiPrefs, "update_current_ver") + ": Fast TV Launcher (FTL) v" + res.currentVersion);
        if (!res.latestVersion.isEmpty()) {
            rows.add(L10n.t(uiPrefs, "update_latest_ver") + ": v" + res.latestVersion);
        }
        if (!res.apkName.isEmpty()) {
            String sizeSuffix = (res.apkSizeBytes > 0)
                    ? String.format(Locale.US, " (%.1f MB)", res.apkSizeBytes / (1024f * 1024f))
                    : "";
            rows.add(L10n.t(uiPrefs, "update_apk_asset") + ": " + res.apkName + sizeSuffix);
        }
        if (!res.releaseNotes.isEmpty()) {
            rows.add(res.releaseNotes);
        }
        final int otaDownloadIdx;
        if (res.canInAppOta()) {
            otaDownloadIdx = rows.size();
            rows.add("⬇  " + L10n.t(uiPrefs, "update_download_install"));
        } else {
            otaDownloadIdx = -1;
        }
        final int openPageIdx = rows.size();
        rows.add("↗  " + L10n.t(uiPrefs, "update_open_page"));
        final int recheckIdx = rows.size();
        rows.add("↻  " + L10n.t(uiPrefs, "update_recheck"));

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "check_updates"),
                subtitle,
                rows,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (otaDownloadIdx >= 0 && index == otaDownloadIdx) {
                            showOtaDownloadDialog(res);
                        } else if (index == openPageIdx) {
                            String url = UpdateChecker.isAllowedReleaseLinkUrl(res.htmlUrl)
                                    ? res.htmlUrl
                                    : UpdateChecker.REPO_RELEASES_URL;
                            try {
                                Intent viewIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                                startActivity(viewIntent);
                            } catch (Exception ignored) {
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "update_no_browser"),
                                        Toast.LENGTH_LONG).show();
                            }
                        } else if (index == recheckIdx) {
                            onCheckForUpdates();
                        }
                    }
                });
    }

    private void cancelAndDismissOtaDialog() {
        if (activeOtaHandle != null) {
            activeOtaHandle.cancel();
            activeOtaHandle = null;
        }
        otaWaitingUnknownSources = false;
        otaStatusViewRef = null;
        otaDetailViewRef = null;
        otaPermBtnRef = null;
        otaInstallBtnRef = null;
        otaVerifiedShortHash = "";
        if (otaDownloadDialog != null && otaDownloadDialog.isShowing()) {
            try { otaDownloadDialog.dismiss(); } catch (Exception ignored) {}
        }
        otaDownloadDialog = null;
    }

    private String formatOtaError(OtaUpdateManager.ErrorCode code) {
        if (code == null) return L10n.t(uiPrefs, "ota_err_network");
        switch (code) {
            case CANCELLED: return L10n.t(uiPrefs, "ota_cancelled");
            case REDIRECT_BLOCKED:
            case INVALID_URL: return L10n.t(uiPrefs, "ota_err_redirect");
            case CHECKSUM_MISSING: return L10n.t(uiPrefs, "ota_err_checksum_missing");
            case CHECKSUM_MISMATCH: return L10n.t(uiPrefs, "ota_err_checksum_mismatch");
            case FILE_TOO_LARGE: return L10n.t(uiPrefs, "ota_err_too_large");
            case INVALID_PACKAGE: return L10n.t(uiPrefs, "ota_err_invalid_pkg");
            case IO_ERROR:
            case NETWORK_ERROR:
            default: return L10n.t(uiPrefs, "ota_err_network");
        }
    }

    private TextView buildOtaModalButton(String label, float density, final Runnable onClick) {
        final TextView btn = new TextView(this);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Math.round(6 * density);
        btn.setLayoutParams(bp);
        btn.setText(label);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(0xFFEAF0FA);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.15f));
        btn.setTypeface(UiFonts.MEDIUM);
        btn.setPadding(Math.round(16 * density), Math.round(11 * density),
                Math.round(16 * density), Math.round(11 * density));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x1CFFFFFF);
        normalBg.setCornerRadius(Math.round(12 * density));
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x30FFFFFF);
        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(12 * density));
        btn.setBackground(normalBg);

        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(hasFocus ? focusBg : normalBg);
                btn.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFEAF0FA);
            }
        });
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onClick != null) onClick.run();
            }
        });
        return btn;
    }

    private void showOtaDownloadDialog(final UpdateChecker.CheckResult res) {
        if (res == null || !res.canInAppOta() || isFinishing() || isDestroyed()) return;
        cancelAndDismissOtaDialog();

        final float density = getResources().getDisplayMetrics().density;
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        otaDownloadDialog = dialog;

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(24 * density);
        int padV = Math.round(22 * density);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF5141924, 0xF20B0E16});
        panelBg.setCornerRadius(Math.round(20 * density));
        panelBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);
        container.setBackground(panelBg);

        TextView titleView = new TextView(this);
        titleView.setText(L10n.t(uiPrefs, "ota_title"));
        titleView.setTextColor(0xFFF8FAFC);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(18.5f, 1.15f));
        titleView.setTypeface(UiFonts.MEDIUM);
        container.addView(titleView);

        TextView subView = new TextView(this);
        subView.setText(res.apkName + "  ·  v" + res.latestVersion);
        subView.setTextColor(0xFF9BAAC0);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(3 * density);
        subView.setLayoutParams(sp);
        container.addView(subView);

        final TextView statusTv = new TextView(this);
        statusTv.setText(L10n.t(uiPrefs, "ota_phase_checksum"));
        statusTv.setTextColor(0xFFEAF0FA);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.15f));
        statusTv.setTypeface(UiFonts.MEDIUM);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stp.topMargin = Math.round(16 * density);
        statusTv.setLayoutParams(stp);
        container.addView(statusTv);
        otaStatusViewRef = statusTv;

        // Zero-dependency smooth horizontal progress bar using weighted LinearLayout
        LinearLayout progressTrack = new LinearLayout(this);
        progressTrack.setOrientation(LinearLayout.HORIZONTAL);
        progressTrack.setWeightSum(100f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(10 * density));
        tp.topMargin = Math.round(10 * density);
        progressTrack.setLayoutParams(tp);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0x22FFFFFF);
        trackBg.setCornerRadius(Math.round(5 * density));
        progressTrack.setBackground(trackBg);

        final View fillBar = new View(this);
        fillBar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f));
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(uiPrefs.getAccentColor());
        fillBg.setCornerRadius(Math.round(5 * density));
        fillBar.setBackground(fillBg);

        final View emptyBar = new View(this);
        emptyBar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 95f));
        progressTrack.addView(fillBar);
        progressTrack.addView(emptyBar);
        container.addView(progressTrack);

        final TextView detailTv = new TextView(this);
        detailTv.setText("");
        detailTv.setTextColor(0xFF9BAAC0);
        detailTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        LinearLayout.LayoutParams dtp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtp.topMargin = Math.round(10 * density);
        dtp.bottomMargin = Math.round(10 * density);
        detailTv.setLayoutParams(dtp);
        container.addView(detailTv);
        otaDetailViewRef = detailTv;

        final LinearLayout actionsLayout = new LinearLayout(this);
        actionsLayout.setOrientation(LinearLayout.VERTICAL);
        container.addView(actionsLayout);

        final int[] currentPct = {5};
        final Runnable applyBarWeight = new Runnable() {
            @Override
            public void run() {
                float pct = Math.max(0f, Math.min(100f, currentPct[0]));
                fillBar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pct));
                emptyBar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100f - pct));
            }
        };

        final boolean[] inProgress = {true};
        final Runnable cleanupTempAsync = new Runnable() {
            @Override
            public void run() {
                OtaUpdateManager.deleteAllOtaFilesAsync(getApplicationContext());
            }
        };

        final Runnable[] startPipelineHolder = new Runnable[1];
        startPipelineHolder[0] = new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                if (activeOtaHandle != null) {
                    activeOtaHandle.cancel();
                    activeOtaHandle = null;
                }
                inProgress[0] = true;
                otaWaitingUnknownSources = false;
                otaPermBtnRef = null;
                otaInstallBtnRef = null;
                otaVerifiedShortHash = "";
                statusTv.setText(L10n.t(uiPrefs, "ota_phase_checksum"));
                detailTv.setText("");
                currentPct[0] = 5;
                applyBarWeight.run();

                actionsLayout.removeAllViews();
                TextView cancelBtn = buildOtaModalButton(L10n.t(uiPrefs, "cancel"), density, new Runnable() {
                    @Override
                    public void run() {
                        inProgress[0] = false;
                        if (activeOtaHandle != null) {
                            activeOtaHandle.cancel();
                            activeOtaHandle = null;
                        }
                        cleanupTempAsync.run();
                        Toast.makeText(MainActivity.this, L10n.t(uiPrefs, "ota_cancelled"), Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }
                });
                actionsLayout.addView(cancelBtn);
                cancelBtn.requestFocus();

                final OtaUpdateManager.DownloadHandle[] myHandle = new OtaUpdateManager.DownloadHandle[1];
                myHandle[0] = OtaUpdateManager.startDownloadAndVerify(
                        MainActivity.this,
                        res,
                        new OtaUpdateManager.DownloadListener() {
                            @Override
                            public void onProgress(OtaUpdateManager.Phase phase, long downloadedBytes, long totalBytes) {
                                if (isFinishing() || isDestroyed() || !dialog.isShowing()
                                        || !inProgress[0] || activeOtaHandle != myHandle[0]) return;
                                if (phase == OtaUpdateManager.Phase.FETCHING_CHECKSUM) {
                                    statusTv.setText(L10n.t(uiPrefs, "ota_phase_checksum"));
                                    currentPct[0] = 8;
                                    applyBarWeight.run();
                                } else if (phase == OtaUpdateManager.Phase.DOWNLOADING_APK) {
                                    int pct = OtaUpdateManager.computePercent(downloadedBytes, totalBytes);
                                    String dlStr = String.format(Locale.US, "%.1f MB", downloadedBytes / (1024f * 1024f));
                                    if (pct >= 0 && totalBytes > 0L) {
                                        String totStr = String.format(Locale.US, "%.1f MB", totalBytes / (1024f * 1024f));
                                        statusTv.setText(L10n.t(uiPrefs, "ota_phase_downloading")
                                                + "  " + pct + "%  (" + dlStr + " / " + totStr + ")");
                                        currentPct[0] = Math.max(10, Math.min(92, 10 + (pct * 82) / 100));
                                    } else {
                                        statusTv.setText(L10n.t(uiPrefs, "ota_phase_downloading") + "  (" + dlStr + ")");
                                        currentPct[0] = 50;
                                    }
                                    applyBarWeight.run();
                                } else if (phase == OtaUpdateManager.Phase.VERIFYING_SHA256) {
                                    statusTv.setText(L10n.t(uiPrefs, "ota_phase_verifying"));
                                    currentPct[0] = 95;
                                    applyBarWeight.run();
                                } else if (phase == OtaUpdateManager.Phase.READY_TO_INSTALL) {
                                    currentPct[0] = 100;
                                    applyBarWeight.run();
                                }
                            }

                            @Override
                            public void onVerified(File verifiedApk, String sha256Hex) {
                                if (isFinishing() || isDestroyed() || !dialog.isShowing()
                                        || activeOtaHandle != myHandle[0]) return;
                                inProgress[0] = false;
                                activeOtaHandle = null;
                                currentPct[0] = 100;
                                applyBarWeight.run();
                                String shortHash = (sha256Hex != null && sha256Hex.length() >= 16)
                                        ? ("SHA-256: " + sha256Hex.substring(0, 16) + "…")
                                        : "";
                                otaVerifiedShortHash = shortHash;
                                actionsLayout.removeAllViews();

                                if (OtaUpdateManager.canInstallPackages(MainActivity.this)) {
                                    boolean launched = OtaUpdateManager.launchPackageInstaller(MainActivity.this);
                                    if (launched) {
                                        statusTv.setText(L10n.t(uiPrefs, "ota_installing"));
                                        detailTv.setText(shortHash);
                                    } else {
                                        statusTv.setText(L10n.t(uiPrefs, "ota_err_installer"));
                                        detailTv.setText(shortHash);
                                    }
                                    TextView installBtn = buildOtaModalButton(
                                            L10n.t(uiPrefs, "ota_install_now"), density, new Runnable() {
                                                @Override
                                                public void run() {
                                                    if (!OtaUpdateManager.launchPackageInstaller(MainActivity.this)) {
                                                        Toast.makeText(MainActivity.this,
                                                                L10n.t(uiPrefs, "ota_err_installer"),
                                                                Toast.LENGTH_SHORT).show();
                                                    }
                                                }
                                            });
                                    TextView closeBtn = buildOtaModalButton(
                                            L10n.t(uiPrefs, "close"), density, new Runnable() {
                                                @Override
                                                public void run() {
                                                    cleanupTempAsync.run();
                                                    dialog.dismiss();
                                                }
                                            });
                                    actionsLayout.addView(installBtn);
                                    actionsLayout.addView(closeBtn);
                                    otaPermBtnRef = null;
                                    otaInstallBtnRef = installBtn;
                                    installBtn.requestFocus();
                                } else {
                                    otaWaitingUnknownSources = true;
                                    statusTv.setText(L10n.t(uiPrefs, "ota_phase_verified"));
                                    detailTv.setText(L10n.t(uiPrefs, "ota_unknown_sources_msg")
                                            + (shortHash.isEmpty() ? "" : ("\n" + shortHash)));
                                    TextView permBtn = buildOtaModalButton(
                                            L10n.t(uiPrefs, "ota_open_unknown_sources"), density, new Runnable() {
                                                @Override
                                                public void run() {
                                                    OtaUpdateManager.openUnknownSourcesSettings(MainActivity.this);
                                                }
                                            });
                                    TextView installBtn = buildOtaModalButton(
                                            L10n.t(uiPrefs, "ota_install_now"), density, new Runnable() {
                                                @Override
                                                public void run() {
                                                    if (!OtaUpdateManager.canInstallPackages(MainActivity.this)) {
                                                        OtaUpdateManager.openUnknownSourcesSettings(MainActivity.this);
                                                        return;
                                                    }
                                                    if (!OtaUpdateManager.launchPackageInstaller(MainActivity.this)) {
                                                        Toast.makeText(MainActivity.this,
                                                                L10n.t(uiPrefs, "ota_err_installer"),
                                                                Toast.LENGTH_SHORT).show();
                                                    }
                                                }
                                            });
                                    TextView closeBtn = buildOtaModalButton(
                                            L10n.t(uiPrefs, "close"), density, new Runnable() {
                                                @Override
                                                public void run() {
                                                    cleanupTempAsync.run();
                                                    dialog.dismiss();
                                                }
                                            });
                                    actionsLayout.addView(permBtn);
                                    actionsLayout.addView(installBtn);
                                    actionsLayout.addView(closeBtn);
                                    otaPermBtnRef = permBtn;
                                    otaInstallBtnRef = installBtn;
                                    permBtn.requestFocus();
                                }
                            }

                            @Override
                            public void onError(OtaUpdateManager.ErrorCode errorCode, String detail) {
                                if (isFinishing() || isDestroyed() || !dialog.isShowing()
                                        || activeOtaHandle != myHandle[0]) return;
                                inProgress[0] = false;
                                activeOtaHandle = null;
                                if (errorCode == OtaUpdateManager.ErrorCode.CANCELLED) {
                                    return;
                                }
                                currentPct[0] = 0;
                                applyBarWeight.run();
                                statusTv.setText(formatOtaError(errorCode));
                                detailTv.setText("");
                                actionsLayout.removeAllViews();

                                TextView retryBtn = buildOtaModalButton(
                                        L10n.t(uiPrefs, "ota_retry"), density, new Runnable() {
                                            @Override
                                            public void run() {
                                                startPipelineHolder[0].run();
                                            }
                                        });
                                TextView closeBtn = buildOtaModalButton(
                                        L10n.t(uiPrefs, "close"), density, new Runnable() {
                                            @Override
                                            public void run() {
                                                cleanupTempAsync.run();
                                                dialog.dismiss();
                                            }
                                        });
                                actionsLayout.addView(retryBtn);
                                actionsLayout.addView(closeBtn);
                                retryBtn.requestFocus();
                            }
                        });
                activeOtaHandle = myHandle[0];
            }
        };

        dialog.setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(android.content.DialogInterface d) {
                if (inProgress[0]) {
                    inProgress[0] = false;
                    if (activeOtaHandle != null) {
                        activeOtaHandle.cancel();
                        activeOtaHandle = null;
                    }
                    cleanupTempAsync.run();
                    Toast.makeText(MainActivity.this, L10n.t(uiPrefs, "ota_cancelled"), Toast.LENGTH_SHORT).show();
                } else {
                    cleanupTempAsync.run();
                }
            }
        });
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                if (inProgress[0] && activeOtaHandle != null) {
                    inProgress[0] = false;
                    activeOtaHandle.cancel();
                    activeOtaHandle = null;
                    cleanupTempAsync.run();
                }
                if (otaDownloadDialog == dialog) {
                    otaDownloadDialog = null;
                }
                otaWaitingUnknownSources = false;
                otaStatusViewRef = null;
                otaDetailViewRef = null;
                otaPermBtnRef = null;
                otaInstallBtnRef = null;
                otaVerifiedShortHash = "";
            }
        });

        dialog.setContentView(container);
        android.view.Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            android.view.WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(420 * density);
            lp.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.74f;
            win.setAttributes(lp);
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        startPipelineHolder[0].run();
    }

    @Override
    public void onOpenKidsMode() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        final boolean currentlyKids = profileManager.isKidsMode();
        List<String> opts = new ArrayList<>();
        opts.add(currentlyKids ? L10n.t(uiPrefs, "kids_mode_off") : L10n.t(uiPrefs, "kids_mode_on"));
        opts.add(L10n.t(uiPrefs, "kids_edit_apps"));
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "kids_mode"),
                profileManager.getStatusLabel(uiPrefs, cachedAppsMap),
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index == 0) {
                            if (!currentlyKids) {
                                List<AppItem> seed = repository.getFavorites(cachedAppsMap);
                                if (seed.isEmpty()) {
                                    seed = repository.getOrderedVisibleApps(cachedAppsMap);
                                }
                                profileManager.ensureDefaultKidsSeed(seed);
                                profileManager.setKidsMode(true);
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "kids_mode_active_toast"), Toast.LENGTH_SHORT).show();
                            } else {
                                profileManager.setKidsMode(false);
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "standard_profile_toast"), Toast.LENGTH_SHORT).show();
                            }
                            reloadWidgets();
                            reloadAppsGrid(false);
                            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                                settingsDrawer.refreshCurrentPage();
                            }
                        } else {
                            showKidsAppPicker();
                        }
                    }
                });
    }

    private void showKidsAppPicker() {
        final List<AppItem> all = repository.getOrderedVisibleApps(cachedAppsMap);
        final java.util.Set<String> allowed = profileManager.getAllowedKidsPackages();
        List<String> labels = new ArrayList<>();
        for (AppItem a : all) {
            labels.add((allowed.contains(a.packageName) ? "✓  " : "+  ") + a.getDisplayLabel());
        }
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "kids_mode_apps_title"),
                allowed.size() + " " + L10n.t(uiPrefs, "apps"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index >= 0 && index < all.size()) {
                            profileManager.toggleKidsPackage(all.get(index).packageName);
                            reloadWidgets();
                            reloadAppsGrid(false);
                            showKidsAppPicker();
                        }
                    }
                });
    }

    private boolean executeRemoteShortcutAction(int action) {
        switch (action) {
            case UiPreferences.KEY_ACTION_SEARCH:
                if (!isAllAppsOpen) {
                    setStage(true, true);
                }
                if (allAppsSearchInput != null) {
                    allAppsSearchInput.requestFocus();
                }
                return true;
            case UiPreferences.KEY_ACTION_RAM_BOOST:
                onBoostMemory();
                return true;
            case UiPreferences.KEY_ACTION_HDMI:
                onOpenTvInputs();
                return true;
            case UiPreferences.KEY_ACTION_RECENT:
                showRecentAppsDialog();
                return true;
            case UiPreferences.KEY_ACTION_FOLDERS:
                showFoldersManagerDialog();
                return true;
            case UiPreferences.KEY_ACTION_SCREENSAVER:
                onLaunchScreensaver();
                return true;
            default:
                return false;
        }
    }

    private void showRecentAppsDialog() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        List<AppItem> recentList = (usageTracker != null)
                ? usageTracker.getRecentApps(cachedAppsMap, 10)
                : new ArrayList<AppItem>();
        if (profileManager != null && profileManager.isKidsMode()) {
            recentList = profileManager.filterForCurrentProfile(recentList);
        }
        final List<AppItem> recent = recentList;
        if (recent.isEmpty()) {
            Toast.makeText(this, L10n.t(uiPrefs, "sort_recent") + ": 0", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> labels = new ArrayList<>();
        for (AppItem a : recent) {
            labels.add(a.getDisplayLabel());
        }
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "sort_recent"),
                recent.size() + " " + L10n.t(uiPrefs, "apps"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index >= 0 && index < recent.size()) {
                            onAppClick(recent.get(index));
                        }
                    }
                });
    }

    private void showFoldersManagerDialog() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        final List<String> names = folderManager.getFolderNames();
        List<String> opts = new ArrayList<>();
        opts.add(L10n.t(uiPrefs, "folder_create"));
        for (String n : names) {
            List<AppItem> items = folderManager.getFolderAppItems(n, cachedAppsMap);
            if (profileManager != null && profileManager.isKidsMode()) {
                items = profileManager.filterForCurrentProfile(items);
            }
            opts.add("📁 " + n + " (" + items.size() + ")");
        }
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "manage_folders"),
                names.size() + " " + L10n.t(uiPrefs, "folders"),
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index == 0) {
                            TvDialogHelper.showInputDialog(
                                    MainActivity.this,
                                    L10n.t(uiPrefs, "folder_create"),
                                    L10n.t(uiPrefs, "folder_name_hint"),
                                    new TvDialogHelper.OnTextSubmitted() {
                                        @Override
                                        public void onSubmit(String text) {
                                            if (folderManager.createFolder(text)) {
                                                reloadAppsGrid(false);
                                                Toast.makeText(MainActivity.this, text, Toast.LENGTH_SHORT).show();
                                                showFoldersManagerDialog();
                                            }
                                        }
                                    });
                        } else if (index - 1 < names.size()) {
                            showFolderDetailDialog(names.get(index - 1));
                        }
                    }
                });
    }

    private void showFolderDetailDialog(final String folderName) {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        List<AppItem> rawItems = folderManager.getFolderAppItems(folderName, cachedAppsMap);
        if (profileManager != null && profileManager.isKidsMode()) {
            rawItems = profileManager.filterForCurrentProfile(rawItems);
        }
        final List<AppItem> items = rawItems;

        if (visualFolderDialog != null && visualFolderDialog.isShowing()) {
            try { visualFolderDialog.dismiss(); } catch (Exception ignored) {}
        }

        final float density = getResources().getDisplayMetrics().density;
        final android.app.Dialog dialog = new android.app.Dialog(this);
        visualFolderDialog = dialog;
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(Math.round(26 * density), Math.round(22 * density),
                Math.round(26 * density), Math.round(22 * density));
        final int strokePx = Math.max(1, Math.round(1f * density));
        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFA141820, 0xFC0B0E14});
        panelBg.setCornerRadius(Math.round(20 * density));
        panelBg.setStroke(strokePx, 0x22FFFFFF);
        container.setBackground(panelBg);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setFocusable(false);
        headerRow.setClickable(false);
        LinearLayout.LayoutParams hrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrp.leftMargin = Math.round(6 * density);
        hrp.rightMargin = Math.round(6 * density);
        headerRow.setLayoutParams(hrp);

        TextView titleTv = new TextView(this);
        titleTv.setText(folderName);
        titleTv.setTextColor(0xFFF8FAFC);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(19f, 1.15f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setFocusable(false);
        titleTv.setClickable(false);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headerRow.addView(titleTv);

        TextView countBadgeTv = new TextView(this);
        countBadgeTv.setText(items.size() + " " + L10n.t(uiPrefs, "apps_count_unit"));
        countBadgeTv.setTextColor(0xFF94A3B8);
        countBadgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.12f));
        countBadgeTv.setTypeface(UiFonts.MEDIUM);
        countBadgeTv.setFocusable(false);
        countBadgeTv.setClickable(false);
        countBadgeTv.setPadding(Math.round(10 * density), Math.round(4 * density),
                Math.round(10 * density), Math.round(4 * density));
        GradientDrawable countBadgeBg = new GradientDrawable();
        countBadgeBg.setColor(0x14FFFFFF);
        countBadgeBg.setCornerRadius(Math.round(8 * density));
        countBadgeBg.setStroke(strokePx, 0x1CFFFFFF);
        countBadgeTv.setBackground(countBadgeBg);
        LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbp.leftMargin = Math.round(10 * density);
        countBadgeTv.setLayoutParams(cbp);
        headerRow.addView(countBadgeTv);
        container.addView(headerRow);

        View divider = new View(this);
        LinearLayout.LayoutParams dvp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, strokePx);
        dvp.leftMargin = Math.round(6 * density);
        dvp.rightMargin = Math.round(6 * density);
        dvp.topMargin = Math.round(14 * density);
        dvp.bottomMargin = Math.round(16 * density);
        divider.setLayoutParams(dvp);
        divider.setBackgroundColor(0x14FFFFFF);
        container.addView(divider);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(Math.round(16 * density));
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        LinearLayout gridBox = new LinearLayout(this);
        gridBox.setOrientation(LinearLayout.VERTICAL);
        gridBox.setPadding(Math.round(4 * density), Math.round(6 * density),
                Math.round(4 * density), Math.round(8 * density));
        gridBox.setClipChildren(false);
        gridBox.setClipToPadding(false);

        View firstFocus = null;
        if (items.isEmpty()) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText(L10n.t(uiPrefs, "folder_empty"));
            emptyTv.setTextColor(DesignTokens.INK_SECONDARY);
            emptyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(UiFonts.SP_BODY));
            emptyTv.setPadding(0, Math.round(18 * density), 0, Math.round(18 * density));
            gridBox.addView(emptyTv);
        } else {
            int cols = (items.size() == 4) ? 4 : Math.min(3, Math.max(1, items.size()));
            int tileW = Math.round((cols == 4 ? 164 : 184) * density);
            int tileH = Math.round(tileW * 0.5625f);
            LinearLayout row = null;
            for (int i = 0; i < items.size(); i++) {
                if (i % cols == 0) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setClipChildren(false);
                    row.setClipToPadding(false);
                    gridBox.addView(row);
                }
                final AppItem a = items.get(i);
                View card = CardViewFactory.createCard(
                        this, a, tileW, tileH, uiPrefs, false, false, false,
                        new CardViewFactory.CardCallbacks() {
                            @Override public void onAppClick(AppItem it) {
                                dialog.dismiss();
                                MainActivity.this.onAppClick(it);
                            }
                            @Override public void onAppOptions(AppItem it) {
                                dialog.dismiss();
                                MainActivity.this.onAppOptions(it);
                            }
                            @Override public boolean onMoveKey(AppItem it, int kc) { return false; }
                            @Override public void onExitMoveMode() {}
                            @Override public void onCardFocused(AppItem it, int glow) {}
                        });
                if (firstFocus == null) firstFocus = card;
                row.addView(card);
            }
        }
        scroll.addView(gridBox);
        container.addView(scroll);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arp.topMargin = Math.round(18 * density);
        arp.leftMargin = Math.round(6 * density);
        arp.rightMargin = Math.round(6 * density);
        actionRow.setLayoutParams(arp);

        View manageBtn = createDialogPillButton(L10n.t(uiPrefs, "folder_manage_apps"), density, new Runnable() {
            @Override
            public void run() {
                dialog.dismiss();
                showFolderAppPicker(folderName);
            }
        });
        actionRow.addView(manageBtn);

        View deleteBtn = createDialogPillButton(L10n.t(uiPrefs, "folder_delete"), density, true, new Runnable() {
            @Override
            public void run() {
                dialog.dismiss();
                folderManager.deleteFolder(folderName);
                reloadAppsGrid(false);
                Toast.makeText(MainActivity.this, L10n.t(uiPrefs, "folder_delete") + ": " + folderName, Toast.LENGTH_SHORT).show();
            }
        });
        ((LinearLayout.LayoutParams) deleteBtn.getLayoutParams()).leftMargin = Math.round(10 * density);
        actionRow.addView(deleteBtn);
        container.addView(actionRow);

        dialog.setContentView(container);
        android.view.Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            android.view.WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(640 * density);
            lp.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.76f;
            win.setAttributes(lp);
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        if (firstFocus != null) {
            firstFocus.requestFocus();
        } else {
            manageBtn.requestFocus();
        }
    }

    private View createDialogPillButton(String text, final float density, final Runnable onClick) {
        return createDialogPillButton(text, density, false, onClick);
    }

    private View createDialogPillButton(String text, final float density, final boolean destructive, final Runnable onClick) {
        final int normalTextColor = destructive ? 0xFFFCA5A5 : 0xFFE2E8F0;
        final int focusTextColor = destructive ? 0xFFFFFFFF : 0xFF0B0E14;
        final int strokePx = Math.max(1, Math.round(1f * density));

        final TextView btn = new TextView(this);
        btn.setText(text);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(normalTextColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13f, 1.14f));
        btn.setTypeface(UiFonts.MEDIUM);
        btn.setPadding(Math.round(18 * density), Math.round(9.5f * density),
                Math.round(18 * density), Math.round(9.5f * density));
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(destructive ? 0x18EF4444 : 0x16FFFFFF);
        normalBg.setCornerRadius(Math.round(10 * density));
        normalBg.setStroke(strokePx, destructive ? 0x30F87171 : 0x24FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(destructive ? 0xFFDC2626 : 0xFFF8FAFC);
        focusBg.setCornerRadius(Math.round(10 * density));
        focusBg.setStroke(strokePx, destructive ? 0x66FECACA : 0xFFFFFFFF);

        btn.setBackground(normalBg);
        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(hasFocus ? focusBg : normalBg);
                btn.setTextColor(hasFocus ? focusTextColor : normalTextColor);
            }
        });
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onClick != null) onClick.run();
            }
        });
        return btn;
    }

    private void stopCompanionWebServer() {
        if (companionWebServer != null) {
            companionWebServer.stop();
            companionWebServer = null;
        }
        if (webStudioDialog != null && webStudioDialog.isShowing()) {
            try { webStudioDialog.dismiss(); } catch (Exception ignored) {}
        }
        webStudioDialog = null;
    }

    @Override
    public int getIptvChannelCount() {
        return (iptvRepository != null) ? iptvRepository.getChannelCount() : 0;
    }

    @Override
    public void onOpenIptvSetup() {
        if (iptvRepository == null) return;
        int count = iptvRepository.getChannelCount();
        String host = iptvRepository.getSafeServerHost();
        String sub = count > 0
                ? (count + L10n.t(uiPrefs, "iptv_channels_suffix")
                        + (!host.isEmpty() ? (" · " + host) : ""))
                : L10n.t(uiPrefs, "iptv_no_channels");

        List<String> items = new ArrayList<>();
        items.add(L10n.t(uiPrefs, "iptv_enter_m3u"));
        items.add(L10n.t(uiPrefs, "iptv_enter_xtream"));
        items.add(L10n.t(uiPrefs, "iptv_open_player"));
        items.add(L10n.t(uiPrefs, "iptv_sync_now"));
        items.add(L10n.t(uiPrefs, "iptv_format_prefix")
                + (iptvRepository.isUseHls() ? "HLS (.m3u8)" : "MPEG-TS (.ts)"));
        int eng = iptvRepository.getPlayerEngine();
        String engLabel = (eng == IptvStreamHelper.ENGINE_MEDIAPLAYER)
                ? L10n.t(uiPrefs, "iptv_engine_platform")
                : (eng == IptvStreamHelper.ENGINE_EXTERNAL
                        ? L10n.t(uiPrefs, "iptv_engine_external")
                        : L10n.t(uiPrefs, "iptv_engine_exo"));
        items.add(L10n.t(uiPrefs, "iptv_engine_prefix") + engLabel);
        items.add(L10n.t(uiPrefs, "iptv_ua_prefix")
                + IptvStreamHelper.getUserAgentProfileLabel(iptvRepository.getUserAgentProfile()));
        items.add(L10n.t(uiPrefs, "iptv_via_web"));
        items.add(L10n.t(uiPrefs, "iptv_clear"));

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "iptv_title"),
                sub,
                items,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index == 0) {
                            promptIptvM3uUrl();
                        } else if (index == 1) {
                            promptIptvXtreamFlow();
                        } else if (index == 2) {
                            openIptvPlayer(null);
                        } else if (index == 3) {
                            triggerIptvSync();
                        } else if (index == 4) {
                            iptvRepository.setUseHls(!iptvRepository.isUseHls());
                            if (iptvRepository.getMode() == IptvRepository.MODE_XTREAM) {
                                triggerIptvSync();
                            } else {
                                onOpenIptvSetup();
                            }
                        } else if (index == 5) {
                            iptvRepository.setPlayerEngine((iptvRepository.getPlayerEngine() + 1) % 3);
                            onOpenIptvSetup();
                        } else if (index == 6) {
                            iptvRepository.setUserAgentProfile((iptvRepository.getUserAgentProfile() + 1) % 4);
                            onOpenIptvSetup();
                        } else if (index == 7) {
                            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                                settingsDrawer.close();
                            }
                            onOpenWebStudio();
                        } else if (index == 8) {
                            iptvRepository.clearAll();
                            Toast.makeText(MainActivity.this,
                                    L10n.t(uiPrefs, "iptv_cleared"), Toast.LENGTH_SHORT).show();
                            reloadAllAsync(false);
                            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                                settingsDrawer.refreshCurrentPage();
                            }
                        }
                    }
                });
    }

    private void promptIptvM3uUrl() {
        TvDialogHelper.showInputDialog(
                this,
                L10n.t(uiPrefs, "iptv_enter_m3u"),
                L10n.t(uiPrefs, "iptv_m3u_hint"),
                iptvRepository.getM3uUrl(),
                L10n.t(uiPrefs, "save"),
                new TvDialogHelper.OnTextSubmitted() {
                    @Override
                    public void onSubmit(String text) {
                        String raw = (text != null) ? text.trim() : "";
                        if (!IptvM3uParser.isAllowedStreamUrl(raw)) {
                            Toast.makeText(MainActivity.this,
                                    L10n.t(uiPrefs, "iptv_invalid_url"), Toast.LENGTH_LONG).show();
                            return;
                        }
                        IptvXtreamClient.Config detected = IptvXtreamClient.fromUrl(raw);
                        if (detected != null) {
                            iptvRepository.saveXtreamConfig(new IptvXtreamClient.Config(
                                    detected.server, detected.username, detected.password,
                                    iptvRepository.isUseHls()));
                        } else {
                            iptvRepository.saveM3uConfig(raw);
                        }
                        triggerIptvSync();
                    }
                });
    }

    private void promptIptvXtreamFlow() {
        TvDialogHelper.showInputDialog(
                this,
                L10n.t(uiPrefs, "iptv_xtream_server"),
                L10n.t(uiPrefs, "iptv_xtream_server_hint"),
                iptvRepository.getXtreamServer(),
                L10n.t(uiPrefs, "save"),
                new TvDialogHelper.OnTextSubmitted() {
                    @Override
                    public void onSubmit(String serverText) {
                        final String norm = IptvXtreamClient.normalizeServer(serverText);
                        if (norm == null) {
                            Toast.makeText(MainActivity.this,
                                    L10n.t(uiPrefs, "iptv_invalid_url"), Toast.LENGTH_LONG).show();
                            return;
                        }
                        TvDialogHelper.showInputDialog(
                                MainActivity.this,
                                L10n.t(uiPrefs, "iptv_xtream_user"),
                                L10n.t(uiPrefs, "iptv_xtream_user"),
                                iptvRepository.getXtreamUsername(),
                                L10n.t(uiPrefs, "save"),
                                new TvDialogHelper.OnTextSubmitted() {
                                    @Override
                                    public void onSubmit(final String userText) {
                                        final String user = (userText != null) ? userText.trim() : "";
                                        if (user.isEmpty()) return;
                                        TvDialogHelper.showInputDialog(
                                                MainActivity.this,
                                                L10n.t(uiPrefs, "iptv_xtream_pass"),
                                                L10n.t(uiPrefs, "iptv_xtream_pass"),
                                                "",
                                                L10n.t(uiPrefs, "save"),
                                                new TvDialogHelper.OnTextSubmitted() {
                                                    @Override
                                                    public void onSubmit(String passText) {
                                                        String pass = (passText != null) ? passText.trim() : "";
                                                        if (pass.isEmpty()) return;
                                                        iptvRepository.saveXtreamConfig(
                                                                new IptvXtreamClient.Config(
                                                                        norm, user, pass,
                                                                        iptvRepository.isUseHls()));
                                                        triggerIptvSync();
                                                    }
                                                });
                                    }
                                });
                    }
                });
    }

    private void triggerIptvSync() {
        Toast.makeText(this, L10n.t(uiPrefs, "iptv_syncing"), Toast.LENGTH_SHORT).show();
        iptvRepository.syncAsync(new IptvRepository.SyncCallback() {
            @Override
            public void onSyncComplete(boolean ok, int channelCount, String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                if (ok) {
                    Toast.makeText(MainActivity.this,
                            channelCount + L10n.t(uiPrefs, "iptv_sync_ok"), Toast.LENGTH_SHORT).show();
                    reloadAllAsync(false);
                    if (settingsDrawer != null && settingsDrawer.isOpen()) {
                        settingsDrawer.refreshCurrentPage();
                    }
                } else {
                    Toast.makeText(MainActivity.this,
                            L10n.t(uiPrefs, "iptv_sync_err") + (errorMessage != null ? errorMessage : ""),
                            Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void openIptvPlayer(String channelId) {
        if (iptvRepository == null || iptvRepository.getChannelCount() == 0) {
            Toast.makeText(this, L10n.t(uiPrefs, "iptv_no_channels"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, IptvPlayerActivity.class);
        if (channelId != null && !channelId.isEmpty()) {
            intent.putExtra(IptvPlayerActivity.EXTRA_CHANNEL_ID, channelId);
        }
        startActivity(intent);
    }

    @Override
    public void onOpenWebStudio() {
        stopCompanionWebServer();
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        companionWebServer = new CompanionWebServer(
                this, repository, uiPrefs, tileCustomStore,
                new CompanionWebServer.WebCallbacks() {
                    @Override
                    public Map<String, AppItem> getAppsSnapshot() {
                        return cachedAppsMap;
                    }

                    @Override
                    public void onDataMutatedFromWeb() {
                        reloadAllAsync(false);
                    }

                    @Override
                    public void onWallpaperMutatedFromWeb() {
                        applyBackground();
                    }

                    @Override
                    public void onIdleTimeoutFromWeb() {
                        stopCompanionWebServer();
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(MainActivity.this,
                                    L10n.t(uiPrefs, "web_studio_timeout"), Toast.LENGTH_LONG).show();
                        }
                    }
                });
        String url = companionWebServer.startAndGetUrl();
        if (url == null) {
            Toast.makeText(this, L10n.t(uiPrefs, "web_studio_err"), Toast.LENGTH_SHORT).show();
            stopCompanionWebServer();
            return;
        }
        String pin = companionWebServer.getSessionPin();

        final float density = getResources().getDisplayMetrics().density;
        final android.app.Dialog dialog = new android.app.Dialog(this);
        webStudioDialog = dialog;
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        final int strokePx = Math.max(1, Math.round(1f * density));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Math.round(32 * density), Math.round(26 * density),
                Math.round(32 * density), Math.round(26 * density));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFA141820, 0xFC0A0D12});
        bg.setCornerRadius(Math.round(20 * density));
        bg.setStroke(strokePx, 0x22FFFFFF);
        box.setBackground(bg);

        TextView lanBadgeTv = new TextView(this);
        lanBadgeTv.setText(L10n.t(uiPrefs, "web_studio_lan_badge") + "  ·  :" + companionWebServer.getBoundPort());
        lanBadgeTv.setTextColor(0xFF74C69D);
        lanBadgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        lanBadgeTv.setTypeface(UiFonts.MEDIUM);
        lanBadgeTv.setGravity(Gravity.CENTER);
        lanBadgeTv.setPadding(
                Math.round(11 * density), Math.round(4 * density),
                Math.round(11 * density), Math.round(4 * density));
        GradientDrawable lanBadgeBg = new GradientDrawable();
        lanBadgeBg.setColor(0x14FFFFFF);
        lanBadgeBg.setCornerRadius(Math.round(14 * density));
        lanBadgeBg.setStroke(strokePx, 0x20FFFFFF);
        lanBadgeTv.setBackground(lanBadgeBg);
        lanBadgeTv.setFocusable(false);
        lanBadgeTv.setClickable(false);
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lbp.bottomMargin = Math.round(14 * density);
        lanBadgeTv.setLayoutParams(lbp);
        box.addView(lanBadgeTv);

        TextView titleTv = new TextView(this);
        titleTv.setText(L10n.t(uiPrefs, "web_studio"));
        titleTv.setTextColor(0xFFF8FAFC);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(20f, 1.15f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setGravity(Gravity.CENTER_HORIZONTAL);
        titleTv.setFocusable(false);
        titleTv.setClickable(false);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(L10n.t(uiPrefs, "web_studio_sub"));
        subTv.setTextColor(0xFF8E9BAE);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12.5f, 1.14f));
        subTv.setTypeface(UiFonts.REGULAR);
        subTv.setGravity(Gravity.CENTER_HORIZONTAL);
        subTv.setFocusable(false);
        subTv.setClickable(false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(5 * density);
        subTv.setLayoutParams(sp);
        box.addView(subTv);

        TextView urlTv = new TextView(this);
        urlTv.setText(url);
        urlTv.setTextColor(0xFFEEF2F6);
        urlTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19.5f);
        urlTv.setTypeface(UiFonts.MEDIUM);
        urlTv.setLetterSpacing(0.015f);
        urlTv.setGravity(Gravity.CENTER);
        urlTv.setPadding(
                Math.round(20 * density), Math.round(9 * density),
                Math.round(20 * density), Math.round(9 * density));
        GradientDrawable urlCapsuleBg = new GradientDrawable();
        urlCapsuleBg.setColor(0xCC07090E);
        urlCapsuleBg.setCornerRadius(Math.round(10 * density));
        urlCapsuleBg.setStroke(strokePx, 0x22FFFFFF);
        urlTv.setBackground(urlCapsuleBg);
        urlTv.setFocusable(false);
        urlTv.setClickable(false);
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        up.topMargin = Math.round(18 * density);
        urlTv.setLayoutParams(up);
        box.addView(urlTv);

        TextView pinTv = new TextView(this);
        pinTv.setText(L10n.t(uiPrefs, "web_studio_pin"));
        pinTv.setTextColor(DesignTokens.INK_SECONDARY);
        pinTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, UiFonts.SP_LABEL);
        pinTv.setTypeface(UiFonts.MEDIUM);
        pinTv.setLetterSpacing(0.03f);
        pinTv.setGravity(Gravity.CENTER_HORIZONTAL);
        pinTv.setFocusable(false);
        pinTv.setClickable(false);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pp.topMargin = Math.round(18 * density);
        pp.bottomMargin = Math.round(10 * density);
        pinTv.setLayoutParams(pp);
        box.addView(pinTv);

        LinearLayout pinKeycapsRow = new LinearLayout(this);
        pinKeycapsRow.setOrientation(LinearLayout.HORIZONTAL);
        pinKeycapsRow.setGravity(Gravity.CENTER);
        pinKeycapsRow.setFocusable(false);
        pinKeycapsRow.setClickable(false);
        pinKeycapsRow.setContentDescription(L10n.t(uiPrefs, "web_studio_pin") + ": " + pin);
        LinearLayout.LayoutParams pkrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkrp.bottomMargin = Math.round(22 * density);
        pinKeycapsRow.setLayoutParams(pkrp);
        for (int i = 0; i < pin.length(); i++) {
            TextView keycap = new TextView(this);
            keycap.setText(String.valueOf(pin.charAt(i)));
            keycap.setGravity(Gravity.CENTER);
            keycap.setTextColor(0xFFF8FAFC);
            keycap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
            keycap.setTypeface(UiFonts.MEDIUM);
            keycap.setFocusable(false);
            keycap.setClickable(false);
            GradientDrawable kcBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xFF1E2430, 0xFF12161F});
            kcBg.setCornerRadius(Math.round(10 * density));
            kcBg.setStroke(strokePx, 0x2EFFFFFF);
            keycap.setBackground(kcBg);
            LinearLayout.LayoutParams kcp = new LinearLayout.LayoutParams(
                    Math.round(44 * density), Math.round(48 * density));
            if (i > 0) kcp.leftMargin = Math.round(8 * density);
            keycap.setLayoutParams(kcp);
            pinKeycapsRow.addView(keycap);
        }
        box.addView(pinKeycapsRow);

        View stopBtn = createDialogPillButton(L10n.t(uiPrefs, "web_studio_stop"), density, false, new Runnable() {
            @Override
            public void run() {
                dialog.dismiss();
            }
        });
        box.addView(stopBtn);

        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                if (companionWebServer != null) {
                    companionWebServer.stop();
                    companionWebServer = null;
                }
                webStudioDialog = null;
            }
        });

        dialog.setContentView(box);
        android.view.Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            android.view.WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(468 * density);
            lp.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.76f;
            win.setAttributes(lp);
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        stopBtn.requestFocus();
    }

    private void showFolderAppPicker(final String folderName) {
        final List<AppItem> all = repository.getOrderedVisibleApps(cachedAppsMap);
        final List<AppItem> inFolder = folderManager.getFolderAppItems(folderName, cachedAppsMap);
        List<String> labels = new ArrayList<>();
        for (AppItem a : all) {
            boolean has = false;
            for (AppItem f : inFolder) {
                if (f.packageName.equals(a.packageName)) {
                    has = true;
                    break;
                }
            }
            labels.add((has ? "✓  " : "+  ") + a.getDisplayLabel());
        }
        TvDialogHelper.showListDialog(
                this,
                "📁 " + folderName,
                L10n.t(uiPrefs, "opt_folder"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index >= 0 && index < all.size()) {
                            folderManager.togglePackageInFolder(folderName, all.get(index).packageName);
                            showFolderDetailDialog(folderName);
                        }
                    }
                });
    }

    private void showAssignAppToFolderDialog(final AppItem item) {
        final List<String> names = folderManager.getFolderNames();
        if (names.isEmpty()) {
            TvDialogHelper.showInputDialog(
                    this,
                    L10n.t(uiPrefs, "folder_create_title"),
                    L10n.t(uiPrefs, "folder_create_hint"),
                    new TvDialogHelper.OnTextSubmitted() {
                        @Override
                        public void onSubmit(String text) {
                            if (folderManager.createFolder(text)) {
                                folderManager.togglePackageInFolder(text.trim(), item.packageName);
                                Toast.makeText(MainActivity.this,
                                        item.getDisplayLabel() + " → " + text.trim(), Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
            return;
        }
        List<String> opts = new ArrayList<>();
        for (String n : names) {
            List<AppItem> fItems = folderManager.getFolderAppItems(n, cachedAppsMap);
            boolean has = false;
            for (AppItem fi : fItems) {
                if (fi.packageName.equals(item.packageName)) {
                    has = true;
                    break;
                }
            }
            opts.add((has ? "✓  " : "+  ") + n);
        }
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "opt_folder"),
                item.getDisplayLabel(),
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index >= 0 && index < names.size()) {
                            String fname = names.get(index);
                            boolean added = folderManager.togglePackageInFolder(fname, item.packageName);
                            Toast.makeText(MainActivity.this,
                                    item.getDisplayLabel()
                                            + L10n.t(uiPrefs, added ? "folder_added_mid" : "folder_removed_mid")
                                            + fname,
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void showRemoteShortcutsDialog() {
        final String[] keyNames = {
                L10n.t(uiPrefs, "key_red"),
                L10n.t(uiPrefs, "key_green"),
                L10n.t(uiPrefs, "key_yellow"),
                L10n.t(uiPrefs, "key_blue")
        };
        List<String> opts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            opts.add(keyNames[i] + "  →  " + uiPrefs.getKeyActionName(uiPrefs.getColorKeyAction(i)));
        }
        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "remote_shortcuts"),
                L10n.t(uiPrefs, "remote_shortcuts_sub"),
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int slot) {
                        int next = (uiPrefs.getColorKeyAction(slot) + 1) % 7;
                        uiPrefs.setColorKeyAction(slot, next);
                        Toast.makeText(MainActivity.this,
                                keyNames[slot] + ": " + uiPrefs.getKeyActionName(next),
                                Toast.LENGTH_SHORT).show();
                        showRemoteShortcutsDialog();
                    }
                });
    }

    @Override
    public void onConfigurePinLock() {
        if (uiPrefs.isPinEnabled()) {
            TvDialogHelper.showPinDialog(
                    this,
                    L10n.t(uiPrefs, "pin_enter_current"),
                    L10n.t(uiPrefs, "pin_disable_sub"),
                    new TvDialogHelper.OnTextSubmitted() {
                        @Override
                        public void onSubmit(String entered) {
                            if (uiPrefs.verifyPin(entered)) {
                                uiPrefs.setPinCode("");
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "pin_disabled_toast"), Toast.LENGTH_SHORT).show();
                                if (settingsDrawer != null && settingsDrawer.isOpen()) {
                                    settingsDrawer.refreshCurrentPage();
                                }
                            } else {
                                Toast.makeText(MainActivity.this,
                                        L10n.t(uiPrefs, "pin_wrong"), Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
        } else {
            TvDialogHelper.showPinDialog(
                    this,
                    L10n.t(uiPrefs, "pin_set_title"),
                    L10n.t(uiPrefs, "pin_set_sub"),
                    new TvDialogHelper.OnTextSubmitted() {
                        @Override
                        public void onSubmit(String pin) {
                            uiPrefs.setPinCode(pin);
                            Toast.makeText(MainActivity.this,
                                    L10n.t(uiPrefs, "pin_enabled_toast"), Toast.LENGTH_SHORT).show();
                            if (settingsDrawer != null && settingsDrawer.isOpen()) {
                                settingsDrawer.refreshCurrentPage();
                            }
                        }
                    });
        }
    }

    private void openSettingsWithOptionalPin() {
        openSettingsWithOptionalPin(new Runnable() {
            @Override
            public void run() {
                if (settingsDrawer != null) {
                    settingsDrawer.open(true);
                }
            }
        });
    }

    private void openSettingsWithOptionalPin(final Runnable openAction) {
        if (settingsDrawer == null || openAction == null) return;
        if (!uiPrefs.isPinEnabled()) {
            openAction.run();
            return;
        }
        TvDialogHelper.showPinDialog(
                this,
                L10n.t(uiPrefs, "pin_lock_title"),
                L10n.t(uiPrefs, "pin_unlock_sub"),
                new TvDialogHelper.OnTextSubmitted() {
                    @Override
                    public void onSubmit(String entered) {
                        if (uiPrefs.verifyPin(entered)) {
                            openAction.run();
                        } else {
                            Toast.makeText(MainActivity.this,
                                    L10n.t(uiPrefs, "pin_wrong"), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void applyAfterBackupRestore() {
        if (folderManager != null) folderManager.invalidateCache();
        applyBackground();
        applyNightDimmer();
        updateTopClockVisibility();
        updateTopBarTypography();
        resetScreensaverIdleTimer();
        onLanguageChanged();
        reloadAll(false);
        if (settingsDrawer != null && settingsDrawer.isOpen()) {
            settingsDrawer.refreshCurrentPage();
        }
    }

    @Override
    public void onShowHiddenAppsChanged(boolean showHidden) {
        if (showHidden) {
            clearSearchQueryQuietly();
            currentFilter = AllAppsFilter.ALL;
            isAllAppsOpen = true;
            reloadAppsGrid(false);
            setStage(true, false);
        } else {
            reloadAppsGrid(false);
        }
    }

    @Override
    public void onShowOemUtilitiesChanged(boolean showOem) {
        cachedAppsMap = null;
        reloadAllAsync(false);
    }

    @Override
    public String getAppDisplayLabel(String packageName) {
        if (packageName == null || packageName.isEmpty()) return "";
        if (cachedAppsMap != null) {
            AppItem item = cachedAppsMap.get(packageName);
            if (item != null) return item.getDisplayLabel();
        }
        return packageName;
    }

    @Override
    public int getInstalledHiddenCount() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        return repository.getHiddenCount(cachedAppsMap);
    }

    @Override
    public void onDrawerOpened() {
        if (foregroundLayout != null) {
            foregroundLayout.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        }
    }

    @Override
    public void onDrawerClosed() {
        if (foregroundLayout != null) {
            foregroundLayout.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        }
        if (moveZone != MoveZone.NONE) return;
        if (isAllAppsOpen && firstDrawerFocusTarget != null) {
            firstDrawerFocusTarget.requestFocus();
        } else if (!isAllAppsOpen && firstHomeFocusTarget != null) {
            firstHomeFocusTarget.requestFocus();
        }
    }

    private void openCustomGroupPicker() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        final List<AppItem> all = repository.getVisibleApps(cachedAppsMap);
        final List<String> currentGroup = categoryManager.getCustomGroupPackages();
        List<String> labels = new ArrayList<>();
        for (AppItem a : all) {
            boolean selected = currentGroup.contains(a.packageName);
            labels.add((selected ? "✓  " : "+  ") + a.getDisplayLabel());
        }

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "custom_group_apps"),
                L10n.t(uiPrefs, "custom_group_sub"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        categoryManager.toggleCustomGroupPackage(all.get(index).packageName);
                        reloadAppsGrid(false);
                        if (settingsDrawer != null && settingsDrawer.isOpen()) {
                            settingsDrawer.refreshCurrentPage();
                        }
                    }
                });
    }

    private void openOttChannelPicker() {
        if (cachedAppsMap == null) {
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        final List<AppItem> all = repository.getVisibleApps(cachedAppsMap);
        final List<String> currentOtt = repository.getOttChannelOrder();
        List<String> labels = new ArrayList<>();
        for (AppItem a : all) {
            boolean selected = currentOtt.contains(a.packageName);
            labels.add((selected ? "✓  " : "+  ") + a.getDisplayLabel());
        }

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "edit_ott"),
                L10n.t(uiPrefs, "ott_picker_sub"),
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
            cachedAppsMap = repository.loadAllAppsMap(tileCustomStore);
        }
        final List<AppItem> hidden = repository.getHiddenAppItems(cachedAppsMap);
        if (hidden.isEmpty()) {
            Toast.makeText(this, L10n.t(uiPrefs, "no_hidden_apps"), Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> names = new ArrayList<>();
        for (AppItem h : hidden) {
            names.add(h.getDisplayLabel() + L10n.t(uiPrefs, "unhide_suffix"));
        }
        names.add(L10n.t(uiPrefs, "unhide_all"));

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "hidden_apps"),
                hidden.size() + L10n.t(uiPrefs, "apps_hidden_suffix"),
                names,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int which) {
                        if (which == hidden.size()) {
                            repository.clearHidden();
                        } else {
                            repository.unhidePackage(hidden.get(which).packageName);
                        }
                        refreshAfterAppMutation(null);
                    }
                });
    }
}
