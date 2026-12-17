package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Zero-permission floating "Now Playing" media control pill using AudioManager.isMusicActive()
 * and AudioManager.dispatchMediaKeyEvent() (compatible with Spotify, YouTube, Kodi, Plex, SmartTube).
 */
public final class MediaControlBarHelper {

    private MediaControlBarHelper() {}

    public static boolean isMediaPlaying(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.isMusicActive();
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void dispatchMediaKey(Context ctx, int keyCode) {
        try {
            AudioManager am = (AudioManager) ctx.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            long now = SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
        } catch (Exception ignored) {}
    }

    public static View buildMediaPill(final Context ctx, final UiPreferences uiPrefs, float density) {
        LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(Math.round(12 * density), Math.round(6 * density),
                Math.round(12 * density), Math.round(6 * density));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x520F172A);
        bg.setCornerRadius(Math.round(20 * density));
        bg.setStroke(Math.max(1, Math.round(1 * density)), 0x38FFFFFF);
        pill.setBackground(bg);

        TextView label = new TextView(ctx);
        label.setText("♪  " + L10n.t(uiPrefs, "now_playing"));
        label.setTextColor(0xE8F8FAFC);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.14f));
        label.setTypeface(UiFonts.MEDIUM);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Math.round(10 * density);
        label.setLayoutParams(lp);
        pill.addView(label);

        pill.addView(createMediaButton(ctx, "⏮", KeyEvent.KEYCODE_MEDIA_PREVIOUS, uiPrefs, density));
        pill.addView(createMediaButton(ctx, "⏯", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, uiPrefs, density));
        pill.addView(createMediaButton(ctx, "⏭", KeyEvent.KEYCODE_MEDIA_NEXT, uiPrefs, density));
        return pill;
    }

    private static View createMediaButton(
            final Context ctx,
            String glyph,
            final int keyCode,
            final UiPreferences uiPrefs,
            final float density) {
        final TextView btn = new TextView(ctx);
        btn.setText(glyph);
        btn.setTextColor(0xFFF8FAFC);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        btn.setGravity(Gravity.CENTER);
        int sz = Math.round(30 * density);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(sz, sz);
        bp.leftMargin = Math.round(4 * density);
        btn.setLayoutParams(bp);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x1CFFFFFF);
        normalBg.setCornerRadius(Math.round(15 * density));

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF4F7FB);
        focusBg.setCornerRadius(Math.round(15 * density));

        btn.setBackground(normalBg);
        btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                btn.setBackground(hasFocus ? focusBg : normalBg);
                btn.setTextColor(hasFocus ? Color.BLACK : 0xFFF8FAFC);
                if (hasFocus && uiPrefs.isFocusSoundEnabled()) {
                    v.playSoundEffect(SoundEffectConstants.CLICK);
                }
            }
        });
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dispatchMediaKey(ctx, keyCode);
            }
        });
        return btn;
    }
}
