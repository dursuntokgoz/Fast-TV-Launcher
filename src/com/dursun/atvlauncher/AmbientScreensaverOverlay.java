package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/**
 * Ultra-lightweight OLED burn-in-safe Ambient Screensaver overlay.
 * Renders pure black canvas with softly drifting minimal Clock, Date & Weather.
 */
public final class AmbientScreensaverOverlay {

    private static final long DRIFT_INTERVAL_MS = 20000L;
    private static final float[][] DRIFT_OFFSETS = {
            {0.00f, 0.00f},
            {-0.18f, -0.14f},
            {0.18f, -0.12f},
            {0.16f, 0.14f},
            {-0.16f, 0.13f}
    };

    private final UiPreferences uiPrefs;
    private final FrameLayout overlay;
    private final ImageView cinemaBgIv;
    private final View cinemaScrim;
    private final LinearLayout clockGroup;
    private final TextClock clockTv;
    private final TextView dateTv;
    private final TextView weatherTv;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean active = false;
    private int driftIdx = 0;
    private Runnable onUserDismissListener;

    private final Runnable driftTask = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            driftIdx = (driftIdx + 1) % DRIFT_OFFSETS.length;
            int w = overlay.getWidth();
            int h = overlay.getHeight();
            if (w > 0 && h > 0) {
                float tx = w * DRIFT_OFFSETS[driftIdx][0];
                float ty = h * DRIFT_OFFSETS[driftIdx][1];
                clockGroup.animate().translationX(tx).translationY(ty).setDuration(900).start();
            }
            refreshContent();
            handler.postDelayed(this, DRIFT_INTERVAL_MS);
        }
    };

    public AmbientScreensaverOverlay(Context ctx, FrameLayout rootFrame, UiPreferences uiPrefs) {
        this.uiPrefs = uiPrefs;
        float density = ctx.getResources().getDisplayMetrics().density;

        overlay = new FrameLayout(ctx);
        overlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.setBackgroundColor(Color.BLACK);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setElevation(Math.round(40 * density));
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (dismiss() && onUserDismissListener != null) {
                    onUserDismissListener.run();
                }
            }
        });

        cinemaBgIv = new ImageView(ctx);
        cinemaBgIv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cinemaBgIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cinemaBgIv.setAlpha(0.42f);
        cinemaBgIv.setVisibility(View.GONE);
        overlay.addView(cinemaBgIv);

        cinemaScrim = new View(ctx);
        cinemaScrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cinemaScrim.setBackgroundColor(0x9A04070D);
        cinemaScrim.setVisibility(View.GONE);
        overlay.addView(cinemaScrim);

        clockGroup = new LinearLayout(ctx);
        clockGroup.setOrientation(LinearLayout.VERTICAL);
        clockGroup.setGravity(Gravity.CENTER_HORIZONTAL);
        clockGroup.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        clockTv = new TextClock(ctx);
        clockTv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        clockTv.setSingleLine(true);
        clockTv.setGravity(Gravity.CENTER);
        clockTv.setTextColor(0xE8F8FAFC);
        clockTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64f);
        clockTv.setTypeface(UiFonts.LIGHT);
        clockTv.setIncludeFontPadding(false);
        clockGroup.addView(clockTv);

        dateTv = new TextView(ctx);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp.topMargin = Math.round(6 * density);
        dateTv.setLayoutParams(dp);
        dateTv.setTextColor(0x99DCE6F2);
        dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        dateTv.setTypeface(UiFonts.MEDIUM);
        clockGroup.addView(dateTv);

        weatherTv = new TextView(ctx);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.topMargin = Math.round(8 * density);
        weatherTv.setLayoutParams(wp);
        weatherTv.setTextColor(0x8894A3B8);
        weatherTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        weatherTv.setTypeface(UiFonts.REGULAR);
        clockGroup.addView(weatherTv);

        overlay.addView(clockGroup);
        rootFrame.addView(overlay);
    }

    public boolean isActive() {
        return active;
    }

    public void show() {
        if (active) return;
        active = true;
        driftIdx = 0;
        refreshContent();
        clockGroup.setTranslationX(0f);
        clockGroup.setTranslationY(0f);
        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(0f);
        overlay.animate().alpha(1f).setDuration(uiPrefs.isTurboActive() ? 100 : 320).start();
        handler.removeCallbacks(driftTask);
        handler.postDelayed(driftTask, DRIFT_INTERVAL_MS);
    }

    public boolean dismiss() {
        if (!active) return false;
        active = false;
        handler.removeCallbacks(driftTask);
        overlay.animate().cancel();
        overlay.setVisibility(View.GONE);
        return true;
    }

    public void setOnUserDismissListener(Runnable listener) {
        this.onUserDismissListener = listener;
    }

    private void refreshContent() {
        int style = uiPrefs.getScreensaverStyle();
        if (style == UiPreferences.SCREENSAVER_STYLE_CINEMA) {
            Bitmap blurred = WallpaperBlurEngine.getBlurredBitmap();
            if (blurred != null && !blurred.isRecycled()) {
                cinemaBgIv.setImageBitmap(blurred);
                cinemaBgIv.setVisibility(View.VISIBLE);
                cinemaScrim.setVisibility(View.VISIBLE);
            } else {
                cinemaBgIv.setVisibility(View.GONE);
                cinemaScrim.setVisibility(View.GONE);
            }
            clockTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 72f);
            clockTv.setTextColor(0xFFF8FAFC);
        } else if (style == UiPreferences.SCREENSAVER_STYLE_BIG_CLOCK) {
            cinemaBgIv.setVisibility(View.GONE);
            cinemaScrim.setVisibility(View.GONE);
            clockTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 96f);
            clockTv.setTextColor(0xF0F8FAFC);
        } else {
            cinemaBgIv.setVisibility(View.GONE);
            cinemaScrim.setVisibility(View.GONE);
            clockTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64f);
            clockTv.setTextColor(0xE8F8FAFC);
        }

        String fmt = uiPrefs.getClockFormatPattern();
        clockTv.setFormat12Hour(fmt);
        clockTv.setFormat24Hour(fmt);
        clockTv.requestLayout();
        clockGroup.requestLayout();
        dateTv.setText(WeatherWidgetHelper.formatLocalizedDate(uiPrefs, false));
        if (uiPrefs.isWeatherEnabled() && uiPrefs.hasAnyWeatherCache()) {
            String city = uiPrefs.getWeatherCity();
            String cond = WeatherWidgetHelper.resolveWeatherLabel(uiPrefs, uiPrefs.getCachedWeatherCode());
            String temp = uiPrefs.formatTempValue(uiPrefs.getCachedTemp()) + uiPrefs.getTempUnitLabel();
            weatherTv.setText((city.isEmpty() ? "" : (city + "  ·  ")) + temp + "  ·  " + cond);
            weatherTv.setVisibility(View.VISIBLE);
        } else {
            weatherTv.setVisibility(View.GONE);
        }
    }
}
