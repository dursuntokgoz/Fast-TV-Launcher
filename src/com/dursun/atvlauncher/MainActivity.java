package com.dursun.atvlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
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
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity implements CardViewFactory.CardCallbacks {

    private static final int[][] THEMES = {
            {0xFF0F172A, 0xFF1E293B, 0xFF0B1120}, // Midnight Slate
            {0xFF0A192F, 0xFF112240, 0xFF020C1B}, // Deep Ocean
            {0xFF0B1F1C, 0xFF132E2A, 0xFF061311}, // Forest Charcoal
            {0xFF000000, 0xFF111111, 0xFF000000}  // Pure AMOLED
    };

    private static final String[] THEME_NAMES = {
            "Gece Mavisi (Varsayilan)",
            "Derin Okyanus",
            "Koyu Zumrut",
            "Saf Siyah (AMOLED)"
    };

    private AppRepository repository;
    private LinearLayout rootLayout;
    private LinearLayout sectionsContainer;
    private ScrollView scrollView;
    private TextView netStatusView;
    private View firstCardFocusTarget;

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
        buildUi();
        reloadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateNetworkStatus();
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
        if (scrollView != null) {
            scrollView.smoothScrollTo(0, 0);
        }
        if (firstCardFocusTarget != null) {
            firstCardFocusTarget.requestFocus();
        }
    }

    private void buildUi() {
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(32 * density);
        int padTop = Math.round(20 * density);

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        applyThemeBackground();

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(padH, padTop, padH, Math.round(12 * density));
        topBar.setClipChildren(false);
        topBar.setClipToPadding(false);

        // Left action pills
        LinearLayout leftActions = new LinearLayout(this);
        leftActions.setOrientation(LinearLayout.HORIZONTAL);
        leftActions.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftActions.setLayoutParams(leftParams);

        TextView assistantBtn = createTopPillButton("Sesli Asistan", density);
        assistantBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AssistantHelper.launchAssistant(MainActivity.this);
            }
        });
        leftActions.addView(assistantBtn);

        TextView settingsBtn = createTopPillButton("Ayarlar", density);
        LinearLayout.LayoutParams setParams = (LinearLayout.LayoutParams) settingsBtn.getLayoutParams();
        setParams.leftMargin = Math.round(12 * density);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openLauncherSettings();
            }
        });
        leftActions.addView(settingsBtn);

        topBar.addView(leftActions);

        // Right status + clock
        LinearLayout rightInfo = new LinearLayout(this);
        rightInfo.setOrientation(LinearLayout.HORIZONTAL);
        rightInfo.setGravity(Gravity.CENTER_VERTICAL);

        netStatusView = new TextView(this);
        netStatusView.setTextColor(0xFF94A3B8);
        netStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        netStatusView.setPadding(0, 0, Math.round(18 * density), 0);
        rightInfo.addView(netStatusView);

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setGravity(Gravity.END);

        TextClock timeClock = new TextClock(this);
        timeClock.setFormat12Hour("HH:mm");
        timeClock.setFormat24Hour("HH:mm");
        timeClock.setTextColor(0xFFF8FAFC);
        timeClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        timeClock.setTypeface(Typeface.DEFAULT_BOLD);
        clockBox.addView(timeClock);

        TextClock dateClock = new TextClock(this);
        dateClock.setFormat12Hour("dd MMM EEE");
        dateClock.setFormat24Hour("dd MMM EEE");
        dateClock.setTextColor(0xFF94A3B8);
        dateClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        clockBox.addView(dateClock);

        rightInfo.addView(clockBox);
        topBar.addView(rightInfo);

        rootLayout.addView(topBar);

        // Scrollable grid body
        scrollView = new ScrollView(this);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setClipChildren(false);
        scrollView.setClipToPadding(false);

        sectionsContainer = new LinearLayout(this);
        sectionsContainer.setOrientation(LinearLayout.VERTICAL);
        sectionsContainer.setPadding(padH, Math.round(6 * density), padH, Math.round(32 * density));
        sectionsContainer.setClipChildren(false);
        sectionsContainer.setClipToPadding(false);

        scrollView.addView(sectionsContainer);
        rootLayout.addView(scrollView);

        setContentView(rootLayout);
        updateNetworkStatus();
    }

    private TextView createTopPillButton(String text, final float density) {
        final TextView btn = new TextView(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        btn.setLayoutParams(p);
        btn.setText(text);
        btn.setTextColor(0xFFE2E8F0);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(
                Math.round(18 * density),
                Math.round(8 * density),
                Math.round(18 * density),
                Math.round(8 * density));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x33FFFFFF);
        normalBg.setCornerRadius(Math.round(20 * density));
        normalBg.setStroke(Math.round(1.5f * density), 0x44FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFF0284C7);
        focusBg.setCornerRadius(Math.round(20 * density));
        focusBg.setStroke(Math.round(2 * density), 0xFF7DD3FC);

        btn.setBackground(normalBg);
        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(hasFocus ? focusBg : normalBg);
                btn.setTextColor(hasFocus ? Color.WHITE : 0xFFE2E8F0);
                v.animate().scaleX(hasFocus ? 1.06f : 1f).scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(100).start();
            }
        });
        return btn;
    }

    private void applyThemeBackground() {
        int idx = repository.getThemeIndex();
        if (idx < 0 || idx >= THEMES.length) idx = 0;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                THEMES[idx]);
        rootLayout.setBackground(bg);
    }

    private void updateNetworkStatus() {
        if (netStatusView == null) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                if (caps != null) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        netStatusView.setText("Ethernet Bagli");
                        netStatusView.setTextColor(0xFF34D399);
                        return;
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        netStatusView.setText("Wi-Fi Bagli");
                        netStatusView.setTextColor(0xFF38BDF8);
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}
        netStatusView.setText("Cevrimdisi");
        netStatusView.setTextColor(0xFFF87171);
    }

    private void reloadApps() {
        if (sectionsContainer == null) return;
        sectionsContainer.removeAllViews();
        firstCardFocusTarget = null;

        Map<String, AppItem> allMap = repository.loadAllAppsMap();
        List<AppItem> favorites = repository.getFavorites(allMap);
        List<AppItem> allApps = repository.getVisibleApps(allMap);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float density = dm.density;
        int cols = repository.getColumns();
        int totalMarginPerCard = Math.round(14 * density);
        int horizontalPadding = Math.round(64 * density);
        int usableWidth = dm.widthPixels - horizontalPadding;
        int cardWidth = (usableWidth / cols) - totalMarginPerCard;
        int cardHeight = Math.round(cardWidth * 0.5625f); // 16:9 ATV card ratio

        if (!favorites.isEmpty()) {
            addSectionTitle("Favoriler", density);
            addAppRows(favorites, cols, cardWidth, cardHeight, density);
        }

        addSectionTitle("Tum Uygulamalar (" + allApps.size() + ")", density);
        addAppRows(allApps, cols, cardWidth, cardHeight, density);

        if (firstCardFocusTarget != null) {
            firstCardFocusTarget.requestFocus();
        }
    }

    private void addSectionTitle(String title, float density) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Math.round(12 * density);
        p.bottomMargin = Math.round(6 * density);
        p.leftMargin = Math.round(7 * density);
        tv.setLayoutParams(p);
        tv.setText(title);
        tv.setTextColor(0xFFCBD5E1);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        sectionsContainer.addView(tv);
    }

    private void addAppRows(
            List<AppItem> items,
            int cols,
            int cardWidth,
            int cardHeight,
            float density) {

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
                sectionsContainer.addView(currentRow);
            }
            View card = CardViewFactory.createCard(this, items.get(i), cardWidth, cardHeight, this);
            if (firstCardFocusTarget == null) {
                firstCardFocusTarget = card;
            }
            currentRow.addView(card);
        }
    }

    @Override
    public void onAppClick(AppItem item) {
        try {
            startActivity(item.launchIntent);
        } catch (Exception e) {
            Toast.makeText(this, item.label + " acilamadi", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onAppOptions(final AppItem item) {
        List<String> options = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        if (item.isFavorite) {
            options.add("Favorilerden Cikar");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.toggleFavorite(item.packageName);
                    reloadApps();
                }
            });
            options.add("Favorilerde Sola Tasi");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    repository.moveFavorite(item.packageName, -1);
                    reloadApps();
                }
            });
            options.add("Favorilerde Saga Tasi");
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

        options.add("Kaldir");
        actions.add(new Runnable() {
            @Override
            public void run() {
                Intent del = new Intent(Intent.ACTION_DELETE);
                del.setData(Uri.parse("package:" + item.packageName));
                startActivity(del);
            }
        });

        new AlertDialog.Builder(this)
                .setTitle(item.label)
                .setItems(options.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        actions.get(which).run();
                    }
                })
                .show();
    }

    private void openLauncherSettings() {
        String[] items = {
                "Sutun Sayisi: " + repository.getColumns() + " (Degistir: 4 / 5 / 6)",
                "Arka Plan Temasi: " + THEME_NAMES[repository.getThemeIndex() % THEME_NAMES.length],
                "Gizlenen Uygulamalari Yonet",
                "TV Sistem Ayarlarini Ac"
        };

        new AlertDialog.Builder(this)
                .setTitle("Android Tv Launcher Ayarlari")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            int next = repository.getColumns() + 1;
                            if (next > 6) next = 4;
                            repository.setColumns(next);
                            reloadApps();
                        } else if (which == 1) {
                            int nextTheme = (repository.getThemeIndex() + 1) % THEMES.length;
                            repository.setThemeIndex(nextTheme);
                            applyThemeBackground();
                        } else if (which == 2) {
                            showHiddenAppsDialog();
                        } else if (which == 3) {
                            try {
                                startActivity(new Intent(Settings.ACTION_SETTINGS));
                            } catch (Exception ignored) {}
                        }
                    }
                })
                .show();
    }

    private void showHiddenAppsDialog() {
        final List<AppItem> hidden = repository.getHiddenAppItems(repository.loadAllAppsMap());
        if (hidden.isEmpty()) {
            Toast.makeText(this, "Gizlenmis uygulama yok", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[hidden.size() + 1];
        for (int i = 0; i < hidden.size(); i++) {
            names[i] = hidden.get(i).label + " (Goster)";
        }
        names[hidden.size()] = "Tumunu Goster";

        new AlertDialog.Builder(this)
                .setTitle("Gizli Uygulamalar")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == hidden.size()) {
                            repository.clearHidden();
                        } else {
                            repository.unhidePackage(hidden.get(which).packageName);
                        }
                        reloadApps();
                    }
                })
                .show();
    }
}
