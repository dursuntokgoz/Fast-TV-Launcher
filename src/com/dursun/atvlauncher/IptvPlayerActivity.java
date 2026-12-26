package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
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

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.dash.DashMediaSource;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory;
import androidx.media3.extractor.ts.TsExtractor;

import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.net.ssl.SSLException;

/**
 * Fullscreen TV IPTV player powered by Google AndroidX Media3 ExoPlayer (HLS, MPEG-TS, DASH)
 * with cross-protocol HTTP<->HTTPS redirects, configurable User-Agent profiles, automatic
 * HLS<->TS fallback, live-window recovery, hardware->software decoder fallback, legacy
 * Android MediaPlayer fallback, and rich external player handoff (VLC/MX/Nova/Kodi).
 */
public class IptvPlayerActivity extends Activity implements SurfaceHolder.Callback {

    public static final String EXTRA_CHANNEL_INDEX = "channel_index";
    public static final String EXTRA_CHANNEL_ID = "channel_id";
    public static final String EXTRA_OPEN_CHANNEL_LIST = "open_channel_list";

    private static final int ASPECT_FIT = 0;
    private static final int ASPECT_FILL = 1;
    private static final int ASPECT_16_9 = 2;
    private static final long INFO_BAR_TIMEOUT_MS = 3500L;
    private static final long RECONNECT_DELAY_MS = 1600L;
    private static final int MAX_LIVE_RECONNECTS = 2;
    private static final int HTTP_CONNECT_TIMEOUT_MS = 12000;
    private static final int HTTP_READ_TIMEOUT_MS = 15000;

    private IptvRepository iptvRepo;
    private UiPreferences uiPrefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private List<IptvChannel> allChannels = new ArrayList<>();
    private int currentIndex = 0;
    private int aspectMode = ASPECT_FIT;

    private ExoPlayer exoPlayer;
    private MediaPlayer platformPlayer;
    private SurfaceView surfaceView;
    private boolean surfaceReady = false;
    private int videoWidth = 0;
    private int videoHeight = 0;
    private float pixelWidthHeightRatio = 1f;

    // Per-channel playback session state (for automatic fallback & recovery)
    private String activeStreamUrl = "";
    private int activeFormatOverride = IptvStreamHelper.FORMAT_UNKNOWN;
    private boolean triedAlternateUrl = false;
    private boolean triedAlternateSourceType = false;
    private boolean hadReadyPlayback = false;
    private int reconnectAttempts = 0;
    private int playbackGeneration = 0;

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
    private TextView switchFormatBtn;
    private TextView externalBtn;

    private LinearLayout channelOverlay;
    private LinearLayout catChipsRow;
    private LinearLayout channelListBox;
    private boolean overlayOpen = false;
    private String selectedCategory = "";
    private boolean filterFavoritesOnly = false;
    private boolean okLongPressHandled = false;
    private boolean launchOpenedOverlay = false;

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

    private Runnable pendingReconnectRunnable = null;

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

        launchOpenedOverlay = getIntent() != null
                && getIntent().getBooleanExtra(EXTRA_OPEN_CHANNEL_LIST, false);

        buildUi();
        updateInfoBar(true);
        if (launchOpenedOverlay) {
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
                Math.round(520 * density), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        errorCard.setLayoutParams(ecp);
        errorCard.setVisibility(View.GONE);

        errorMsgTv = new TextView(this);
        errorMsgTv.setText(L10n.t(uiPrefs, "iptv_stream_error"));
        errorMsgTv.setTextColor(0xFFF8FAFC);
        errorMsgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(15f, 1.15f));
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
        switchFormatBtn = createActionPill(L10n.t(uiPrefs, "iptv_switch_format"), density, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String alt = IptvStreamHelper.buildAlternateFormatUrl(activeStreamUrl);
                if (alt != null) {
                    triedAlternateUrl = true;
                    triedAlternateSourceType = false;
                    activeFormatOverride = IptvStreamHelper.FORMAT_UNKNOWN;
                    playUrlInternal(alt);
                } else {
                    playCurrentChannel();
                }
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
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.rightMargin = Math.round(10 * density);
        switchFormatBtn.setLayoutParams(slp);
        switchFormatBtn.setVisibility(View.GONE);
        errBtns.addView(retryBtn);
        errBtns.addView(switchFormatBtn);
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
        catScroll.setHorizontalFadingEdgeEnabled(true);
        catScroll.setFadingEdgeLength(Math.round(24 * density));
        LinearLayout.LayoutParams csp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csp.topMargin = Math.round(12 * density);
        csp.bottomMargin = Math.round(10 * density);
        catScroll.setLayoutParams(csp);

        catChipsRow = new LinearLayout(this);
        catChipsRow.setOrientation(LinearLayout.HORIZONTAL);
        catChipsRow.setPadding(0, 0, Math.round(16 * density), 0);
        catScroll.addView(catChipsRow);
        channelOverlay.addView(catScroll);

        ScrollView chScroll = new ScrollView(this);
        chScroll.setVerticalScrollBarEnabled(false);
        chScroll.setVerticalFadingEdgeEnabled(true);
        chScroll.setFadingEdgeLength(Math.round(24 * density));
        chScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        channelListBox = new LinearLayout(this);
        channelListBox.setOrientation(LinearLayout.VERTICAL);
        channelListBox.setPadding(0, Math.round(2 * density), 0, Math.round(16 * density));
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
        String urlForBadge = !activeStreamUrl.isEmpty() ? activeStreamUrl : ch.url;
        String engineTag = (iptvRepo.getPlayerEngine() == IptvStreamHelper.ENGINE_EXOPLAYER)
                ? "EXO · " : "";
        infoFormatTv.setText(engineTag + IptvStreamHelper.formatBadgeLabel(urlForBadge));
        infoFavTv.setText(iptvRepo.isFavorite(ch.id) ? "★" : "☆");

        if (overlayOpen) {
            mainHandler.removeCallbacks(hideInfoBarRunnable);
            infoBar.setVisibility(View.GONE);
            return;
        }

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
        if (msg == null || msg.isEmpty() || overlayOpen) {
            statusPillTv.setVisibility(View.GONE);
        } else {
            statusPillTv.setText(msg);
            statusPillTv.setVisibility(View.VISIBLE);
        }
    }

    private void playCurrentChannel() {
        if (allChannels.isEmpty()) return;
        final IptvChannel ch = allChannels.get(currentIndex);

        if (iptvRepo.getPlayerEngine() == IptvStreamHelper.ENGINE_EXTERNAL) {
            if (!overlayOpen && !launchOpenedOverlay) {
                openCurrentInExternalPlayer();
            }
            launchOpenedOverlay = false;
            return;
        }
        launchOpenedOverlay = false;

        if (!surfaceReady) return;
        triedAlternateUrl = false;
        triedAlternateSourceType = false;
        hadReadyPlayback = false;
        reconnectAttempts = 0;
        activeFormatOverride = IptvStreamHelper.FORMAT_UNKNOWN;
        playUrlInternal(ch.url);
    }

    private void playUrlInternal(final String url) {
        if (!surfaceReady || allChannels.isEmpty()) return;
        releasePlayer();
        final int gen = ++playbackGeneration;
        activeStreamUrl = (url != null) ? url : "";
        errorCard.setVisibility(View.GONE);
        showStatus(L10n.t(uiPrefs, "iptv_buffering"));
        updateInfoBar(true);

        final IptvChannel ch = allChannels.get(currentIndex);
        if (!IptvM3uParser.isAllowedStreamUrl(activeStreamUrl)) {
            showPlaybackError(L10n.t(uiPrefs, "iptv_invalid_url"));
            return;
        }

        if (iptvRepo.getPlayerEngine() == IptvStreamHelper.ENGINE_MEDIAPLAYER) {
            playWithPlatformMediaPlayer(ch, activeStreamUrl, gen);
        } else {
            playWithExoPlayer(ch, activeStreamUrl, gen);
        }
    }

    private void playWithExoPlayer(final IptvChannel ch, final String url, final int gen) {
        try {
            final String effectiveUa = IptvStreamHelper.resolveUserAgent(
                    ch.userAgent, iptvRepo.getUserAgentProfile());

            Map<String, String> headers = new HashMap<>();
            headers.put("Accept", "*/*");
            headers.put("Icy-MetaData", "0");
            if (ch.referer != null && !ch.referer.isEmpty()) {
                headers.put("Referer", ch.referer);
            }

            DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                    .setUserAgent(effectiveUa)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(HTTP_CONNECT_TIMEOUT_MS)
                    .setReadTimeoutMs(HTTP_READ_TIMEOUT_MS)
                    .setDefaultRequestProperties(headers);

            DefaultExtractorsFactory extractorsFactory = new DefaultExtractorsFactory()
                    .setTsExtractorFlags(
                            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
                                    | DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
                                    | DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS)
                    .setTsExtractorTimestampSearchBytes(TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES * 2)
                    .setConstantBitrateSeekingEnabled(true);

            DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this)
                    .setEnableDecoderFallback(true)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);

            DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                            6000,   // minBufferMs
                            30000,  // maxBufferMs
                            1500,   // bufferForPlaybackMs (fast zap)
                            3000)   // bufferForPlaybackAfterRebufferMs
                    .build();

            AudioAttributes audioAttrs = new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build();

            exoPlayer = new ExoPlayer.Builder(this, renderersFactory)
                    .setLoadControl(loadControl)
                    .setAudioAttributes(audioAttrs, true)
                    .build();

            exoPlayer.setVideoSurfaceView(surfaceView);
            exoPlayer.addListener(new Player.Listener() {
                @Override
                public void onPlaybackStateChanged(int playbackState) {
                    if (gen != playbackGeneration || isFinishing() || isDestroyed()) return;
                    if (playbackState == Player.STATE_BUFFERING) {
                        showStatus(L10n.t(uiPrefs, "iptv_buffering"));
                    } else if (playbackState == Player.STATE_READY) {
                        hadReadyPlayback = true;
                        reconnectAttempts = 0;
                        showStatus(null);
                        errorCard.setVisibility(View.GONE);
                    } else if (playbackState == Player.STATE_ENDED) {
                        if (hadReadyPlayback && reconnectAttempts < MAX_LIVE_RECONNECTS) {
                            scheduleLiveReconnect(gen);
                        } else {
                            showPlaybackError(L10n.t(uiPrefs, "iptv_stream_error"));
                        }
                    }
                }

                @Override
                public void onVideoSizeChanged(VideoSize videoSize) {
                    if (gen != playbackGeneration) return;
                    if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
                        videoWidth = videoSize.width;
                        videoHeight = videoSize.height;
                        pixelWidthHeightRatio = (videoSize.pixelWidthHeightRatio > 0f)
                                ? videoSize.pixelWidthHeightRatio : 1f;
                        applyAspectRatio();
                    }
                }

                @Override
                public void onPlayerError(PlaybackException error) {
                    if (gen != playbackGeneration || isFinishing() || isDestroyed()) return;
                    handleExoPlaybackError(error, gen);
                }
            });

            MediaSource mediaSource = buildExoMediaSource(url, httpFactory, extractorsFactory);
            exoPlayer.setMediaSource(mediaSource);
            exoPlayer.setPlayWhenReady(true);
            exoPlayer.prepare();
        } catch (Exception e) {
            showPlaybackError(classifyGenericException(e));
        }
    }

    private MediaSource buildExoMediaSource(
            String url,
            DefaultHttpDataSource.Factory httpFactory,
            DefaultExtractorsFactory extractorsFactory) {
        MediaItem mediaItem = MediaItem.fromUri(Uri.parse(url));
        int fmt = (activeFormatOverride != IptvStreamHelper.FORMAT_UNKNOWN)
                ? activeFormatOverride
                : IptvStreamHelper.detectStreamFormat(url);

        if (fmt == IptvStreamHelper.FORMAT_HLS) {
            return new HlsMediaSource.Factory(httpFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem);
        }
        if (fmt == IptvStreamHelper.FORMAT_DASH) {
            return new DashMediaSource.Factory(httpFactory)
                    .createMediaSource(mediaItem);
        }
        if (fmt == IptvStreamHelper.FORMAT_TS) {
            return new ProgressiveMediaSource.Factory(httpFactory, extractorsFactory)
                    .createMediaSource(mediaItem);
        }
        return new DefaultMediaSourceFactory(httpFactory, extractorsFactory)
                .createMediaSource(mediaItem);
    }

    private void handleExoPlaybackError(PlaybackException error, int gen) {
        if (error == null) {
            showPlaybackError(L10n.t(uiPrefs, "iptv_stream_error"));
            return;
        }

        // 1. Live window drift -> seek straight to live edge
        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && exoPlayer != null) {
            showStatus(L10n.t(uiPrefs, "iptv_reconnecting"));
            exoPlayer.seekToDefaultPosition();
            exoPlayer.prepare();
            return;
        }

        // 2. If container/manifest mismatch on same URL (e.g. extensionless or .php redirect URL),
        //    flip HLS <-> Progressive MPEG-TS before giving up.
        if (!triedAlternateSourceType && isFormatOrParseError(error.errorCode)) {
            int curFmt = (activeFormatOverride != IptvStreamHelper.FORMAT_UNKNOWN)
                    ? activeFormatOverride
                    : IptvStreamHelper.detectStreamFormat(activeStreamUrl);
            triedAlternateSourceType = true;
            activeFormatOverride = (curFmt == IptvStreamHelper.FORMAT_HLS)
                    ? IptvStreamHelper.FORMAT_TS
                    : IptvStreamHelper.FORMAT_HLS;
            showStatus(L10n.t(uiPrefs, "iptv_trying_fallback"));
            playUrlInternal(activeStreamUrl);
            return;
        }

        // 3. Automatic HLS <-> TS alternate URL fallback (e.g. Xtream .m3u8 <-> .ts)
        if (!triedAlternateUrl && !isDecoderError(error.errorCode)) {
            String altUrl = IptvStreamHelper.buildAlternateFormatUrl(activeStreamUrl);
            if (altUrl != null) {
                triedAlternateUrl = true;
                triedAlternateSourceType = false;
                activeFormatOverride = IptvStreamHelper.FORMAT_UNKNOWN;
                showStatus(L10n.t(uiPrefs, "iptv_trying_fallback"));
                playUrlInternal(altUrl);
                return;
            }
        }

        // 4. Transient mid-stream network drop -> auto-reconnect up to MAX_LIVE_RECONNECTS
        if (hadReadyPlayback && reconnectAttempts < MAX_LIVE_RECONNECTS && isNetworkIoError(error.errorCode)) {
            scheduleLiveReconnect(gen);
            return;
        }

        showPlaybackError(diagnoseExoError(error));
    }

    private void scheduleLiveReconnect(final int gen) {
        reconnectAttempts++;
        showStatus(L10n.t(uiPrefs, "iptv_reconnecting"));
        cancelPendingReconnect();
        pendingReconnectRunnable = new Runnable() {
            @Override
            public void run() {
                if (gen != playbackGeneration || isFinishing() || isDestroyed() || !surfaceReady) return;
                playUrlInternal(activeStreamUrl);
            }
        };
        mainHandler.postDelayed(pendingReconnectRunnable, RECONNECT_DELAY_MS);
    }

    private void cancelPendingReconnect() {
        if (pendingReconnectRunnable != null) {
            mainHandler.removeCallbacks(pendingReconnectRunnable);
            pendingReconnectRunnable = null;
        }
    }

    private static boolean isFormatOrParseError(int code) {
        return code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
                || code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                || code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED
                || code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED;
    }

    private static boolean isDecoderError(int code) {
        return code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                || code == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED
                || code == PlaybackException.ERROR_CODE_DECODING_FAILED
                || code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES
                || code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                || code == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED
                || code == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED;
    }

    private static boolean isNetworkIoError(int code) {
        return code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                || code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                || code == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE;
    }

    private String diagnoseExoError(PlaybackException error) {
        int lang = L10n.resolveEffectiveLang(uiPrefs);
        int httpStatus = 0;
        boolean isTimeout = (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT);
        boolean isCodec = isDecoderError(error.errorCode);
        boolean isTls = false;
        boolean isSource = isFormatOrParseError(error.errorCode)
                || error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED;

        Throwable cause = error.getCause();
        int depth = 0;
        while (cause != null && depth < 6) {
            if (cause instanceof HttpDataSource.InvalidResponseCodeException) {
                httpStatus = ((HttpDataSource.InvalidResponseCodeException) cause).responseCode;
                break;
            }
            if (cause instanceof SocketTimeoutException) {
                isTimeout = true;
            }
            if (cause instanceof SSLException) {
                isTls = true;
            }
            cause = cause.getCause();
            depth++;
        }

        return IptvStreamHelper.buildDiagnosticMessage(
                lang, httpStatus, isTimeout, isCodec, isTls, isSource, error.getErrorCodeName());
    }

    private String classifyGenericException(Exception e) {
        int lang = L10n.resolveEffectiveLang(uiPrefs);
        boolean isTls = (e instanceof SSLException);
        boolean isTimeout = (e instanceof SocketTimeoutException);
        String msg = (e != null && e.getClass() != null) ? e.getClass().getSimpleName() : "";
        return IptvStreamHelper.buildDiagnosticMessage(lang, 0, isTimeout, false, isTls, true, msg);
    }

    /**
     * Secondary fallback engine: legacy Android platform MediaPlayer.
     */
    private void playWithPlatformMediaPlayer(final IptvChannel ch, final String url, final int gen) {
        try {
            platformPlayer = new MediaPlayer();
            platformPlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            platformPlayer.setDisplay(surfaceView.getHolder());

            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", IptvStreamHelper.resolveUserAgent(
                    ch.userAgent, iptvRepo.getUserAgentProfile()));
            if (ch.referer != null && !ch.referer.isEmpty()) {
                headers.put("Referer", ch.referer);
            }
            platformPlayer.setDataSource(this, Uri.parse(url), headers);

            platformPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    if (gen != playbackGeneration) return;
                    showStatus(null);
                    errorCard.setVisibility(View.GONE);
                    videoWidth = mp.getVideoWidth();
                    videoHeight = mp.getVideoHeight();
                    pixelWidthHeightRatio = 1f;
                    applyAspectRatio();
                    try {
                        mp.start();
                    } catch (Exception e) {
                        showPlaybackError(classifyGenericException(e));
                    }
                }
            });
            platformPlayer.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override
                public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                    if (gen != playbackGeneration) return;
                    if (width > 0 && height > 0) {
                        videoWidth = width;
                        videoHeight = height;
                        pixelWidthHeightRatio = 1f;
                        applyAspectRatio();
                    }
                }
            });
            platformPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    if (gen != playbackGeneration) return true;
                    if (!triedAlternateUrl) {
                        String alt = IptvStreamHelper.buildAlternateFormatUrl(activeStreamUrl);
                        if (alt != null) {
                            triedAlternateUrl = true;
                            showStatus(L10n.t(uiPrefs, "iptv_trying_fallback"));
                            playUrlInternal(alt);
                            return true;
                        }
                    }
                    int lang = L10n.resolveEffectiveLang(uiPrefs);
                    boolean isCodec = (extra == MediaPlayer.MEDIA_ERROR_UNSUPPORTED
                            || extra == MediaPlayer.MEDIA_ERROR_MALFORMED);
                    boolean isTimeout = (extra == MediaPlayer.MEDIA_ERROR_TIMED_OUT);
                    String detail = IptvStreamHelper.buildDiagnosticMessage(
                            lang, 0, isTimeout, isCodec, false, !isCodec && !isTimeout,
                            what + "/" + extra);
                    showPlaybackError(detail);
                    return true;
                }
            });
            platformPlayer.prepareAsync();
        } catch (Exception e) {
            showPlaybackError(classifyGenericException(e));
        }
    }

    private void showPlaybackError(String message) {
        showStatus(null);
        if (errorCard != null) {
            errorMsgTv.setText((message != null && !message.isEmpty())
                    ? message : L10n.t(uiPrefs, "iptv_stream_error"));
            boolean hasAlt = IptvStreamHelper.buildAlternateFormatUrl(activeStreamUrl) != null;
            if (switchFormatBtn != null) {
                switchFormatBtn.setVisibility(hasAlt ? View.VISIBLE : View.GONE);
            }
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
            float vidRatio = ((float) videoWidth * pixelWidthHeightRatio) / (float) videoHeight;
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
        cancelPendingReconnect();
        if (exoPlayer != null) {
            try { exoPlayer.stop(); } catch (Exception ignored) {}
            try { exoPlayer.clearVideoSurfaceView(surfaceView); } catch (Exception ignored) {}
            try { exoPlayer.release(); } catch (Exception ignored) {}
            exoPlayer = null;
        }
        if (platformPlayer != null) {
            try { platformPlayer.reset(); } catch (Exception ignored) {}
            try { platformPlayer.release(); } catch (Exception ignored) {}
            platformPlayer = null;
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
        if (infoBar != null) {
            mainHandler.removeCallbacks(hideInfoBarRunnable);
            infoBar.animate().cancel();
            infoBar.setVisibility(View.GONE);
        }
        if (statusPillTv != null) {
            statusPillTv.setVisibility(View.GONE);
        }
        float density = getResources().getDisplayMetrics().density;
        long dur = DesignTokens.scaledDuration(this, uiPrefs, DesignTokens.DUR_OVERLAY_MS);
        channelOverlay.animate().cancel();
        channelOverlay.setVisibility(View.VISIBLE);
        if (dur == 0L) {
            channelOverlay.setAlpha(1f);
            channelOverlay.setTranslationX(0f);
        } else {
            channelOverlay.setAlpha(0f);
            channelOverlay.setTranslationX(-28f * density);
            channelOverlay.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(dur)
                    .setInterpolator(DesignTokens.EASE_OUT_STANDARD)
                    .start();
        }
    }

    private void closeChannelOverlay() {
        overlayOpen = false;
        float density = getResources().getDisplayMetrics().density;
        long dur = DesignTokens.scaledDuration(this, uiPrefs, DesignTokens.DUR_OVERLAY_MS);
        channelOverlay.animate().cancel();
        if (dur == 0L) {
            channelOverlay.setVisibility(View.GONE);
            channelOverlay.setAlpha(1f);
            channelOverlay.setTranslationX(0f);
        } else {
            channelOverlay.animate()
                    .alpha(0f)
                    .translationX(-20f * density)
                    .setDuration(dur)
                    .setInterpolator(DesignTokens.EASE_OUT_STANDARD)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            if (!overlayOpen && channelOverlay != null) {
                                channelOverlay.setVisibility(View.GONE);
                                channelOverlay.setAlpha(1f);
                                channelOverlay.setTranslationX(0f);
                            }
                        }
                    })
                    .start();
        }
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

    private String getEngineLabel(int engine) {
        if (engine == IptvStreamHelper.ENGINE_MEDIAPLAYER) return L10n.t(uiPrefs, "iptv_engine_platform");
        if (engine == IptvStreamHelper.ENGINE_EXTERNAL) return L10n.t(uiPrefs, "iptv_engine_external");
        return L10n.t(uiPrefs, "iptv_engine_exo");
    }

    private void showPlayerOptionsDialog() {
        if (allChannels.isEmpty()) return;
        final IptvChannel ch = allChannels.get(currentIndex);
        boolean isFav = iptvRepo.isFavorite(ch.id);

        List<String> opts = new ArrayList<>();
        opts.add(isFav ? L10n.t(uiPrefs, "iptv_fav_remove") : L10n.t(uiPrefs, "iptv_fav_add"));
        opts.add(L10n.t(uiPrefs, "iptv_aspect_prefix") + getAspectModeName());
        opts.add(L10n.t(uiPrefs, "iptv_engine_prefix") + getEngineLabel(iptvRepo.getPlayerEngine()));
        opts.add(L10n.t(uiPrefs, "iptv_ua_prefix")
                + IptvStreamHelper.getUserAgentProfileLabel(iptvRepo.getUserAgentProfile()));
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
                            int nextEngine = (iptvRepo.getPlayerEngine() + 1) % 3;
                            iptvRepo.setPlayerEngine(nextEngine);
                            updateInfoBar(true);
                            playCurrentChannel();
                        } else if (index == 3) {
                            int nextUa = (iptvRepo.getUserAgentProfile() + 1) % 4;
                            iptvRepo.setUserAgentProfile(nextUa);
                            playCurrentChannel();
                        } else if (index == 4) {
                            openCurrentInExternalPlayer();
                        } else if (index == 5) {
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
        String targetUrl = !activeStreamUrl.isEmpty() ? activeStreamUrl : ch.url;
        if (!IptvM3uParser.isAllowedStreamUrl(targetUrl)) return;

        releasePlayer();
        String ua = IptvStreamHelper.resolveUserAgent(ch.userAgent, iptvRepo.getUserAgentProfile());
        String[] headerArr = IptvStreamHelper.buildExternalHeadersArray(ua, ch.referer);

        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(Uri.parse(targetUrl), "video/*");
        intent.putExtra("title", ch.name);
        if (headerArr.length > 0) {
            // Supported by MX Player, Nova Video Player, Just Player & many TV players
            intent.putExtra("headers", headerArr);
            Bundle headerBundle = new Bundle();
            headerBundle.putString("User-Agent", ua);
            if (ch.referer != null && !ch.referer.isEmpty()) {
                headerBundle.putString("Referer", ch.referer);
            }
            intent.putExtra("http_headers", headerBundle);
        }

        try {
            startActivity(intent);
        } catch (Exception e) {
            // Fallback without explicit video/* MIME type
            try {
                Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl));
                fallback.putExtra("title", ch.name);
                if (headerArr.length > 0) fallback.putExtra("headers", headerArr);
                startActivity(fallback);
            } catch (Exception e2) {
                Toast.makeText(this, L10n.t(uiPrefs, "iptv_external_missing"), Toast.LENGTH_SHORT).show();
            }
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
        boolean onErrorBtn = (focused == retryBtn || focused == switchFormatBtn || focused == externalBtn);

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
            boolean onErrorBtn = (focused == retryBtn || focused == switchFormatBtn || focused == externalBtn);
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
