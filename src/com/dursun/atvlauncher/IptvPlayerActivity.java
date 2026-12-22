package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zero-dependency fullscreen TV IPTV player using Android platform MediaPlayer + SurfaceView.
 * Features brushed-obsidian auto-hiding Info Bar, left-sliding Category-filtered Channel List
 * overlay (OK), Player Options dialog (MENU/INFO/long-OK), external player fallback, and
 * graceful error recovery with zero crashes.
 */
public class IptvPlayerActivity extends Activity implements SurfaceHolder.Callback {

    public static final String EXTRA_CHANNEL_INDEX = "channel_index";
    public static final String EXTRA_CHANNEL_ID = "channel_id";
    public static final String EXTRA_OPEN_CHANNEL_LIST = "open_channel_list";

    private static final int ASPECT_FIT = 0;
    private static final int ASPECT_FILL = 1;
    private static final int ASPECT_16_9 = 2;
    private static final long INFO_BAR_TIMEOUT_MS = 3500L;

    private IptvRepository iptvRepo;
    private UiPreferences uiPrefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private List<IptvChannel> allChannels = new ArrayList<>();
    private int currentIndex = 0;
    private int aspectMode = ASPECT_FIT;

    private MediaPlayer mediaPlayer;
    private SurfaceView surfaceView;
    private boolean surfaceReady = false;
    private int videoWidth = 0;
    private int videoHeight = 0;

    private FrameLayout rootContainer;
    private LinearLayout infoBar;
    private TextView infoNumTv;
    private TextView infoNameTv;
    private TextView infoGroupTv;
    private TextView infoFormatTv;
    private TextView infoFavTv;
    private TextView infoHintsTv;
    private TextView statusPillTv;

    private LinearLayout errorCard;
    private TextView errorMsgTv;
    private TextView retryBtn;
    private TextView externalBtn;

    private LinearLayout channelOverlay;
    private LinearLayout catChipsRow;
    private LinearLayout channelListBox;
    private boolean overlayOpen = false;
    private String selectedCategory = "";
    private boolean filterFavoritesOnly = false;
    private boolean okLongPressHandled = false;

    private final Runnable hideInfoBarRunnable = new Runnable() {
        @Override
        public void run() {
            if (infoBar != null) {
                infoBar.animate().alpha(0f).setDuration(220).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (infoBar != null && infoBar.getAlpha() < 0.05f) {
                            infoBar.setVisibility(View.GONE);
                        }
                    }
                }).start();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        uiPrefs = new UiPreferences(this);
        iptvRepo = IptvRepository.getInstance(this);
        allChannels = new ArrayList<>(iptvRepo.getChannelsEnsuringLoaded());

        if (allChannels.isEmpty()) {
            Toast.makeText(this, L10n.t(uiPrefs, "iptv_no_channels"), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String requestedId = getIntent() != null ? getIntent().getStringExtra(EXTRA_CHANNEL_ID) : null;
        if (requestedId != null && !requestedId.isEmpty()) {
            currentIndex = iptvRepo.findChannelIndex(requestedId);
        } else if (getIntent() != null) {
            currentIndex = getIntent().getIntExtra(EXTRA_CHANNEL_INDEX, 0);
        }
        if (currentIndex < 0 || currentIndex >= allChannels.size()) {
            currentIndex = 0;
        }

        buildUi();
        updateInfoBar(true);
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_OPEN_CHANNEL_LIST, false)) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing() && !isDestroyed()) {
                        openChannelOverlay();
                    }
                }
            });
        }
    }

    private void buildUi() {
        final float density = getResources().getDisplayMetrics().density;

        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(0xFF05070B);
        rootContainer.setFocusable(true);
        rootContainer.setFocusableInTouchMode(true);
        rootContainer.setDefaultFocusHighlightEnabled(false);

        surfaceView = new SurfaceView(this);
        FrameLayout.LayoutParams svp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER);
        surfaceView.setLayoutParams(svp);
        surfaceView.getHolder().addCallback(this);
        rootContainer.addView(surfaceView);

        // Top-right subtle buffering/status pill
        statusPillTv = new TextView(this);
        statusPillTv.setTextColor(0xFFE2E8F0);
        statusPillTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        statusPillTv.setTypeface(UiFonts.MEDIUM);
        statusPillTv.setPadding(Math.round(14 * density), Math.round(7 * density),
                Math.round(14 * density), Math.round(7 * density));
        GradientDrawable spBg = new GradientDrawable();
        spBg.setColor(0xCC0D131F);
        spBg.setCornerRadius(Math.round(14 * density));
        spBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);
        statusPillTv.setBackground(spBg);
        FrameLayout.LayoutParams spp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        spp.setMargins(0, Math.round(24 * density), Math.round(28 * density), 0);
        statusPillTv.setLayoutParams(spp);
        statusPillTv.setVisibility(View.GONE);
        rootContainer.addView(statusPillTv);

        // Graceful Error Card (non-blocking: rootContainer keeps default focus so OK/UP/DOWN still zap)
        errorCard = new LinearLayout(this);
        errorCard.setOrientation(LinearLayout.VERTICAL);
        errorCard.setGravity(Gravity.CENTER_HORIZONTAL);
        errorCard.setPadding(Math.round(28 * density), Math.round(22 * density),
                Math.round(28 * density), Math.round(22 * density));
        GradientDrawable errBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF2151E2E, 0xF50A0E17});
        errBg.setCornerRadius(Math.round(20 * density));
        errBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x33FFFFFF);
        errorCard.setBackground(errBg);
        FrameLayout.LayoutParams ecp = new FrameLayout.LayoutParams(
                Math.round(440 * density), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        errorCard.setLayoutParams(ecp);
        errorCard.setVisibility(View.GONE);

        errorMsgTv = new TextView(this);
        errorMsgTv.setText(L10n.t(uiPrefs, "iptv_stream_error"));
        errorMsgTv.setTextColor(0xFFF8FAFC);
        errorMsgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(15.5f, 1.15f));
        errorMsgTv.setTypeface(UiFonts.MEDIUM);
        errorMsgTv.setGravity(Gravity.CENTER);
        errorCard.addView(errorMsgTv);

        LinearLayout errBtns = new LinearLayout(this);
        errBtns.setOrientation(LinearLayout.HORIZONTAL);
        errBtns.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ebp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ebp.topMargin = Math.round(16 * density);
        errBtns.setLayoutParams(ebp);

        retryBtn = createActionPill(L10n.t(uiPrefs, "iptv_retry"), density, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playCurrentChannel();
            }
        });
        externalBtn = createActionPill(L10n.t(uiPrefs, "iptv_external_player"), density, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openCurrentInExternalPlayer();
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.rightMargin = Math.round(10 * density);
        retryBtn.setLayoutParams(rlp);
        errBtns.addView(retryBtn);
        errBtns.addView(externalBtn);
        errorCard.addView(errBtns);
        rootContainer.addView(errorCard);

        // Brushed-obsidian Bottom Info Bar
        infoBar = new LinearLayout(this);
        infoBar.setOrientation(LinearLayout.VERTICAL);
        infoBar.setPadding(Math.round(24 * density), Math.round(16 * density),
                Math.round(24 * density), Math.round(16 * density));
        GradientDrawable barBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE8121A28, 0xF2080C14});
        barBg.setCornerRadius(Math.round(18 * density));
        barBg.setStroke(Math.max(1, Math.round(1 * density)), 0x2AFFFFFF);
        infoBar.setBackground(barBg);
        FrameLayout.LayoutParams ibp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        ibp.setMargins(Math.round(36 * density), 0, Math.round(36 * density), Math.round(26 * density));
        infoBar.setLayoutParams(ibp);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        infoNumTv = new TextView(this);
        infoNumTv.setTextColor(0xFF08101C);
        infoNumTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13f, 1.15f));
        infoNumTv.setTypeface(UiFonts.MEDIUM);
        infoNumTv.setPadding(Math.round(10 * density), Math.round(4 * density),
                Math.round(10 * density), Math.round(4 * density));
        GradientDrawable numBg = new GradientDrawable();
        numBg.setColor(0xFF38BDF8);
        numBg.setCornerRadius(Math.round(8 * density));
        infoNumTv.setBackground(numBg);
        topRow.addView(infoNumTv);

        infoNameTv = new TextView(this);
        infoNameTv.setTextColor(0xFFF8FAFC);
        infoNameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(20f, 1.15f));
        infoNameTv.setTypeface(UiFonts.MEDIUM);
        infoNameTv.setMaxLines(1);
        infoNameTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        np.leftMargin = Math.round(12 * density);
        np.rightMargin = Math.round(12 * density);
        infoNameTv.setLayoutParams(np);
        topRow.addView(infoNameTv);

        infoGroupTv = createBadgePill(0x22FFFFFF, 0xFFCBD5E1, density);
        topRow.addView(infoGroupTv);

        infoFormatTv = createBadgePill(0x2634D399, 0xFF6EE7B7, density);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.leftMargin = Math.round(8 * density);
        infoFormatTv.setLayoutParams(fp);
        topRow.addView(infoFormatTv);

        infoFavTv = new TextView(this);
        infoFavTv.setTextColor(0xFFFBBF24);
        infoFavTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(17f, 1.15f));
        LinearLayout.LayoutParams favP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        favP.leftMargin = Math.round(10 * density);
        infoFavTv.setLayoutParams(favP);
        topRow.addView(infoFavTv);

        infoBar.addView(topRow);

        infoHintsTv = new TextView(this);
        infoHintsTv.setText(L10n.t(uiPrefs, "iptv_player_hints"));
        infoHintsTv.setTextColor(0xFF94A3B8);
        infoHintsTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.15f));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = Math.round(8 * density);
        infoHintsTv.setLayoutParams(hp);
        infoBar.addView(infoHintsTv);

        rootContainer.addView(infoBar);

        // Left-sliding Channel List Overlay
        channelOverlay = new LinearLayout(this);
        channelOverlay.setOrientation(LinearLayout.VERTICAL);
        channelOverlay.setPadding(Math.round(20 * density), Math.round(22 * density),
                Math.round(20 * density), Math.round(18 * density));
        GradientDrawable ovBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF2101725, 0xF7080C14});
        ovBg.setCornerRadius(Math.round(20 * density));
        ovBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x2EFFFFFF);
        channelOverlay.setBackground(ovBg);
        FrameLayout.LayoutParams ovp = new FrameLayout.LayoutParams(
                Math.round(420 * density), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        int ovMargin = Math.round(18 * density);
        ovp.setMargins(ovMargin, ovMargin, 0, ovMargin);
        channelOverlay.setLayoutParams(ovp);
        channelOverlay.setVisibility(View.GONE);

        TextView ovTitle = new TextView(this);
        ovTitle.setText(L10n.t(uiPrefs, "iptv_channel_list") + "  ·  " + allChannels.size());
        ovTitle.setTextColor(0xFFF8FAFC);
        ovTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(19f, 1.15f));
        ovTitle.setTypeface(UiFonts.MEDIUM);
        channelOverlay.addView(ovTitle);

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams csp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csp.topMargin = Math.round(12 * density);
        csp.bottomMargin = Math.round(10 * density);
        catScroll.setLayoutParams(csp);

        catChipsRow = new LinearLayout(this);
        catChipsRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(catChipsRow);
        channelOverlay.addView(catScroll);

        ScrollView chScroll = new ScrollView(this);
        chScroll.setVerticalScrollBarEnabled(false);
        chScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        channelListBox = new LinearLayout(this);
        channelListBox.setOrientation(LinearLayout.VERTICAL);
        chScroll.addView(channelListBox);
        channelOverlay.addView(chScroll);

        rootContainer.addView(channelOverlay);

        setContentView(rootContainer);
        rootContainer.requestFocus();
    }

    private TextView createBadgePill(int bgColor, int textColor, float density) {
        TextView tv = new TextView(this);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.15f));
        tv.setTypeface(UiFonts.MEDIUM);
        tv.setPadding(Math.round(10 * density), Math.round(4 * density),
                Math.round(10 * density), Math.round(4 * density));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(Math.round(8 * density));
        tv.setBackground(bg);
        return tv;
    }

    private TextView createActionPill(String label, final float density, View.OnClickListener listener) {
        final TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFE2E8F0);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13.5f, 1.15f));
        tv.setTypeface(UiFonts.MEDIUM);
        tv.setPadding(Math.round(16 * density), Math.round(9 * density),
                Math.round(16 * density), Math.round(9 * density));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x22FFFFFF);
        normalBg.setCornerRadius(Math.round(11 * density));
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x2EFFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF8FAFC);
        focusBg.setCornerRadius(Math.round(11 * density));
        focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());

        tv.setBackground(normalBg);
        tv.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tv.setBackground(hasFocus ? focusBg : normalBg);
                tv.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFE2E8F0);
            }
        });
        tv.setOnClickListener(listener);
        return tv;
    }

    private void updateInfoBar(boolean autoHide) {
        if (allChannels.isEmpty() || infoBar == null) return;
        IptvChannel ch = allChannels.get(currentIndex);
        infoNumTv.setText("CH " + ch.number);
        infoNameTv.setText(ch.name);
        if (ch.group != null && !ch.group.isEmpty()) {
            infoGroupTv.setText(ch.group);
            infoGroupTv.setVisibility(View.VISIBLE);
        } else {
            infoGroupTv.setVisibility(View.GONE);
        }
        String lowerUrl = ch.url.toLowerCase();
        infoFormatTv.setText(lowerUrl.contains(".ts") && !lowerUrl.contains(".m3u8") ? "TS" : "HLS");
        infoFavTv.setText(iptvRepo.isFavorite(ch.id) ? "★" : "☆");

        mainHandler.removeCallbacks(hideInfoBarRunnable);
        infoBar.animate().cancel();
        infoBar.setAlpha(1f);
        infoBar.setVisibility(View.VISIBLE);
        if (autoHide) {
            mainHandler.postDelayed(hideInfoBarRunnable, INFO_BAR_TIMEOUT_MS);
        }
    }

    private void showStatus(String msg) {
        if (statusPillTv == null) return;
        if (msg == null || msg.isEmpty()) {
            statusPillTv.setVisibility(View.GONE);
        } else {
            statusPillTv.setText(msg);
            statusPillTv.setVisibility(View.VISIBLE);
        }
    }

    private void playCurrentChannel() {
        if (!surfaceReady || allChannels.isEmpty()) return;
        releasePlayer();
        errorCard.setVisibility(View.GONE);
        showStatus(L10n.t(uiPrefs, "iptv_buffering"));
        updateInfoBar(true);

        final IptvChannel ch = allChannels.get(currentIndex);
        if (!IptvM3uParser.isAllowedStreamUrl(ch.url)) {
            showPlaybackError();
            return;
        }

        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            mediaPlayer.setDisplay(surfaceView.getHolder());

            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", !ch.userAgent.isEmpty() ? ch.userAgent : "FastTVLauncher/14.0");
            if (!ch.referer.isEmpty()) {
                headers.put("Referer", ch.referer);
            }
            mediaPlayer.setDataSource(this, Uri.parse(ch.url), headers);

            mediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    showStatus(null);
                    errorCard.setVisibility(View.GONE);
                    videoWidth = mp.getVideoWidth();
                    videoHeight = mp.getVideoHeight();
                    applyAspectRatio();
                    try {
                        mp.start();
                    } catch (Exception ignored) {
                        showPlaybackError();
                    }
                }
            });
            mediaPlayer.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override
                public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                    if (width > 0 && height > 0) {
                        videoWidth = width;
                        videoHeight = height;
                        applyAspectRatio();
                    }
                }
            });
            mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    showPlaybackError();
                    return true;
                }
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            showPlaybackError();
        }
    }

    private void showPlaybackError() {
        showStatus(null);
        if (errorCard != null) {
            errorMsgTv.setText(L10n.t(uiPrefs, "iptv_stream_error"));
            errorCard.setVisibility(View.VISIBLE);
        }
        if (!overlayOpen && rootContainer != null) {
            rootContainer.requestFocus();
        }
    }

    private void applyAspectRatio() {
        if (surfaceView == null || rootContainer == null) return;
        int rootW = rootContainer.getWidth();
        int rootH = rootContainer.getHeight();
        if (rootW <= 0 || rootH <= 0) return;

        int targetW = rootW;
        int targetH = rootH;

        if (aspectMode == ASPECT_FIT && videoWidth > 0 && videoHeight > 0) {
            float vidRatio = (float) videoWidth / (float) videoHeight;
            float scrRatio = (float) rootW / (float) rootH;
            if (vidRatio > scrRatio) {
                targetW = rootW;
                targetH = Math.round(rootW / vidRatio);
            } else {
                targetH = rootH;
                targetW = Math.round(rootH * vidRatio);
            }
        } else if (aspectMode == ASPECT_16_9) {
            float targetRatio = 16f / 9f;
            float scrRatio = (float) rootW / (float) rootH;
            if (targetRatio > scrRatio) {
                targetW = rootW;
                targetH = Math.round(rootW / targetRatio);
            } else {
                targetH = rootH;
                targetW = Math.round(rootH * targetRatio);
            }
        }

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) surfaceView.getLayoutParams();
        lp.width = targetW;
        lp.height = targetH;
        lp.gravity = Gravity.CENTER;
        surfaceView.setLayoutParams(lp);
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try { mediaPlayer.reset(); } catch (Exception ignored) {}
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void zapChannel(int delta) {
        if (allChannels.isEmpty()) return;
        currentIndex = (currentIndex + delta + allChannels.size()) % allChannels.size();
        playCurrentChannel();
    }

    private void openChannelOverlay() {
        overlayOpen = true;
        renderChannelOverlay();
        channelOverlay.setVisibility(View.VISIBLE);
        updateInfoBar(false);
    }

    private void closeChannelOverlay() {
        overlayOpen = false;
        channelOverlay.setVisibility(View.GONE);
        if (rootContainer != null) rootContainer.requestFocus();
        updateInfoBar(true);
    }

    private void renderChannelOverlay() {
        final float density = getResources().getDisplayMetrics().density;
        catChipsRow.removeAllViews();
        channelListBox.removeAllViews();

        // Category chips: All, Favorites, + groups
        addCategoryChip(L10n.t(uiPrefs, "filter_all"), "", false, density);
        addCategoryChip(L10n.t(uiPrefs, "favorites"), "", true, density);
        List<String> cats = iptvRepo.getCategories();
        for (String c : cats) {
            addCategoryChip(c, c, false, density);
        }

        List<IptvChannel> filtered = iptvRepo.getChannelsByCategory(selectedCategory, filterFavoritesOnly, "");
        View focusTarget = null;
        IptvChannel activeCh = allChannels.get(currentIndex);

        if (filtered.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(L10n.t(uiPrefs, "iptv_no_channels"));
            empty.setTextColor(0xFF94A3B8);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.15f));
            empty.setPadding(Math.round(8 * density), Math.round(16 * density), 0, 0);
            channelListBox.addView(empty);
            return;
        }

        int maxVisible = Math.min(filtered.size(), 250);
        for (int i = 0; i < maxVisible; i++) {
            final IptvChannel ch = filtered.get(i);
            final boolean isCurrent = ch.id.equals(activeCh.id);
            final boolean isFav = iptvRepo.isFavorite(ch.id);

            final LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = Math.round(3 * density);
            rp.bottomMargin = Math.round(3 * density);
            row.setLayoutParams(rp);
            row.setPadding(Math.round(12 * density), Math.round(10 * density),
                    Math.round(12 * density), Math.round(10 * density));
            row.setFocusable(true);
            row.setFocusableInTouchMode(false);
            row.setClickable(true);
            row.setDefaultFocusHighlightEnabled(false);

            final GradientDrawable normalBg = new GradientDrawable();
            normalBg.setColor(isCurrent ? 0x2638BDF8 : 0x10FFFFFF);
            normalBg.setCornerRadius(Math.round(11 * density));
            normalBg.setStroke(Math.max(1, Math.round(1 * density)), isCurrent ? 0x6638BDF8 : 0x14FFFFFF);

            final GradientDrawable focusBg = new GradientDrawable();
            focusBg.setColor(0xFFF8FAFC);
            focusBg.setCornerRadius(Math.round(11 * density));
            focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());
            row.setBackground(normalBg);

            final TextView numTv = new TextView(this);
            numTv.setText(String.valueOf(ch.number));
            numTv.setTextColor(0xFF38BDF8);
            numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12.5f, 1.15f));
            numTv.setTypeface(UiFonts.MEDIUM);
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                    Math.round(40 * density), ViewGroup.LayoutParams.WRAP_CONTENT);
            numTv.setLayoutParams(nLp);
            row.addView(numTv);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final TextView nameTv = new TextView(this);
            nameTv.setText(ch.name);
            nameTv.setTextColor(0xFFEAF0FA);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.15f));
            nameTv.setTypeface(UiFonts.MEDIUM);
            nameTv.setMaxLines(1);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            textCol.addView(nameTv);

            final TextView grpTv = new TextView(this);
            if (!ch.group.isEmpty()) {
                grpTv.setText(ch.group);
                grpTv.setTextColor(0xFF94A3B8);
                grpTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11f, 1.15f));
                grpTv.setMaxLines(1);
                grpTv.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(grpTv);
            }
            row.addView(textCol);

            if (isFav) {
                TextView star = new TextView(this);
                star.setText("★");
                star.setTextColor(0xFFFBBF24);
                star.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.15f));
                row.addView(star);
            }

            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    row.setBackground(hasFocus ? focusBg : normalBg);
                    numTv.setTextColor(hasFocus ? 0xFF0284C7 : 0xFF38BDF8);
                    nameTv.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFEAF0FA);
                    grpTv.setTextColor(hasFocus ? 0xFF475569 : 0xFF94A3B8);
                }
            });

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    currentIndex = iptvRepo.findChannelIndex(ch.id);
                    closeChannelOverlay();
                    playCurrentChannel();
                }
            });

            if (focusTarget == null || isCurrent) {
                focusTarget = row;
            }
            channelListBox.addView(row);
        }

        if (focusTarget != null) {
            final View ft = focusTarget;
            ft.post(new Runnable() {
                @Override
                public void run() {
                    ft.requestFocus();
                }
            });
        }
    }

    private void addCategoryChip(
            String label,
            final String categoryValue,
            final boolean favOnly,
            final float density) {
        final boolean active = (favOnly == filterFavoritesOnly)
                && (favOnly || categoryValue.equals(selectedCategory));

        final TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextColor(active ? 0xFF08101C : 0xFFCBD5E1);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
        chip.setTypeface(UiFonts.MEDIUM);
        chip.setPadding(Math.round(12 * density), Math.round(6 * density),
                Math.round(12 * density), Math.round(6 * density));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.rightMargin = Math.round(8 * density);
        chip.setLayoutParams(cp);
        chip.setFocusable(true);
        chip.setFocusableInTouchMode(false);
        chip.setClickable(true);
        chip.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(active ? 0xFF38BDF8 : 0x1AFFFFFF);
        normalBg.setCornerRadius(Math.round(12 * density));

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF8FAFC);
        focusBg.setCornerRadius(Math.round(12 * density));
        focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());

        chip.setBackground(normalBg);
        chip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                chip.setBackground(hasFocus ? focusBg : normalBg);
                chip.setTextColor(hasFocus ? 0xFF0B0E14 : (active ? 0xFF08101C : 0xFFCBD5E1));
            }
        });
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filterFavoritesOnly = favOnly;
                selectedCategory = favOnly ? "" : categoryValue;
                renderChannelOverlay();
            }
        });
        catChipsRow.addView(chip);
    }

    private String getAspectModeName() {
        if (aspectMode == ASPECT_FILL) return L10n.t(uiPrefs, "iptv_aspect_fill");
        if (aspectMode == ASPECT_16_9) return "16:9";
        return L10n.t(uiPrefs, "iptv_aspect_fit");
    }

    private void showPlayerOptionsDialog() {
        if (allChannels.isEmpty()) return;
        final IptvChannel ch = allChannels.get(currentIndex);
        boolean isFav = iptvRepo.isFavorite(ch.id);

        List<String> opts = new ArrayList<>();
        opts.add(isFav ? L10n.t(uiPrefs, "iptv_fav_remove") : L10n.t(uiPrefs, "iptv_fav_add"));
        opts.add(L10n.t(uiPrefs, "iptv_aspect_prefix") + getAspectModeName());
        opts.add(L10n.t(uiPrefs, "iptv_external_player"));
        opts.add(L10n.t(uiPrefs, "iptv_sync_now"));

        TvDialogHelper.showListDialog(
                this,
                L10n.t(uiPrefs, "iptv_options"),
                "CH " + ch.number + " · " + ch.name,
                opts,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index == 0) {
                            iptvRepo.toggleFavorite(ch.id);
                            updateInfoBar(true);
                            if (overlayOpen) renderChannelOverlay();
                        } else if (index == 1) {
                            aspectMode = (aspectMode + 1) % 3;
                            applyAspectRatio();
                        } else if (index == 2) {
                            openCurrentInExternalPlayer();
                        } else if (index == 3) {
                            Toast.makeText(IptvPlayerActivity.this,
                                    L10n.t(uiPrefs, "iptv_syncing"), Toast.LENGTH_SHORT).show();
                            iptvRepo.syncAsync(new IptvRepository.SyncCallback() {
                                @Override
                                public void onSyncComplete(boolean ok, int count, String err) {
                                    if (isFinishing() || isDestroyed()) return;
                                    if (ok && count > 0) {
                                        allChannels = new ArrayList<>(iptvRepo.getChannelsSnapshot());
                                        if (currentIndex >= allChannels.size()) currentIndex = 0;
                                        Toast.makeText(IptvPlayerActivity.this,
                                                count + L10n.t(uiPrefs, "iptv_sync_ok"), Toast.LENGTH_SHORT).show();
                                        updateInfoBar(true);
                                        if (overlayOpen) renderChannelOverlay();
                                    } else {
                                        Toast.makeText(IptvPlayerActivity.this,
                                                L10n.t(uiPrefs, "iptv_sync_err") + (err != null ? err : ""),
                                                Toast.LENGTH_LONG).show();
                                    }
                                }
                            });
                        }
                    }
                });
    }

    private void openCurrentInExternalPlayer() {
        if (allChannels.isEmpty()) return;
        IptvChannel ch = allChannels.get(currentIndex);
        if (!IptvM3uParser.isAllowedStreamUrl(ch.url)) return;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(ch.url), "video/*");
            intent.putExtra("title", ch.name);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, L10n.t(uiPrefs, "iptv_external_missing"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (overlayOpen) {
                closeChannelOverlay();
                return true;
            }
            finish();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
            showPlayerOptionsDialog();
            return true;
        }
        if (overlayOpen) {
            return super.onKeyDown(keyCode, event);
        }

        // Overlay is closed
        if (keyCode == KeyEvent.KEYCODE_CHANNEL_UP) {
            zapChannel(1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN) {
            zapChannel(-1);
            return true;
        }

        View focused = getCurrentFocus();
        boolean onErrorBtn = (focused == retryBtn || focused == externalBtn);

        if (!onErrorBtn) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                zapChannel(1);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                zapChannel(-1);
                return true;
            }
            if ((keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
                    && errorCard != null && errorCard.getVisibility() == View.VISIBLE) {
                retryBtn.requestFocus();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() == 0) {
                    okLongPressHandled = false;
                    event.startTracking();
                } else if (event.isLongPress() && !okLongPressHandled) {
                    okLongPressHandled = true;
                    showPlayerOptionsDialog();
                }
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (!overlayOpen && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
            View focused = getCurrentFocus();
            boolean onErrorBtn = (focused == retryBtn || focused == externalBtn);
            if (!onErrorBtn) {
                if (!okLongPressHandled) {
                    openChannelOverlay();
                }
                okLongPressHandled = false;
                return true;
            }
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        playCurrentChannel();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        applyAspectRatio();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        releasePlayer();
    }

    @Override
    protected void onStop() {
        super.onStop();
        mainHandler.removeCallbacks(hideInfoBarRunnable);
        releasePlayer();
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(hideInfoBarRunnable);
        releasePlayer();
        super.onDestroy();
    }
}
