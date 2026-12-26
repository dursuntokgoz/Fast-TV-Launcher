package com.dursun.atvlauncher;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Centralized 10-foot living-room design tokens for Fast TV Launcher:
 * - Core dark obsidian surface & ink palette
 * - Semantic status roles
 * - Spacing / radius scale (4pt grid)
 * - Damped, non-bouncy motion constants honoring Android ANIMATOR_DURATION_SCALE
 */
public final class DesignTokens {

    // Core surface & ink roles (calm dark living-room canvas)
    public static final int BG_CANVAS        = 0xFF0E1014;
    public static final int SURFACE_CARD     = 0xFF151922;
    public static final int SURFACE_ELEVATED = 0xFF1C2230;
    public static final int SURFACE_CONTROL  = 0x22FFFFFF;
    public static final int INK_PRIMARY      = 0xFFF1F5F9;
    public static final int INK_SECONDARY    = 0xFF94A3B8;
    public static final int INK_TERTIARY     = 0xFF64748B;
    public static final int HAIRLINE         = 0x1AFFFFFF;
    public static final int HAIRLINE_STRONG  = 0x33FFFFFF;
    public static final int SCRIM_DRAWER     = 0xC4090C11;

    // Semantic status colors (used strictly for real status indicators)
    public static final int STATUS_LIVE   = 0xFF10B981;
    public static final int STATUS_WARN   = 0xFFF59E0B;
    public static final int STATUS_DANGER = 0xFFEF4444;

    // 4pt spacing grid (dp)
    public static final int SPACE_1 = 4;
    public static final int SPACE_2 = 8;
    public static final int SPACE_3 = 12;
    public static final int SPACE_4 = 16;
    public static final int SPACE_5 = 20;
    public static final int SPACE_6 = 24;
    public static final int SPACE_8 = 32;

    // Corner radii (dp)
    public static final int RADIUS_CARD  = 12;
    public static final int RADIUS_SHEET = 20;
    public static final int RADIUS_PILL  = 999;

    // Motion durations (ms) — fast, damped, zero bounce (Emil Kowalski / Jakub Krehel)
    public static final long DUR_FOCUS_MS   = 130L;
    public static final long DUR_TURBO_MS   = 65L;
    public static final long DUR_OVERLAY_MS = 180L;
    public static final long DUR_SHEET_MS   = 220L;

    /**
     * Standard Material 3 / Emil Kowalski damped ease-out curve (zero overshoot).
     * Initialized safely so pure-JVM unit tests (android.jar stubs) do not fail in clinit.
     */
    public static final Interpolator EASE_OUT_STANDARD;

    static {
        Interpolator interp = null;
        try {
            interp = new PathInterpolator(0.2f, 0f, 0f, 1f);
        } catch (Throwable ignored) {}
        EASE_OUT_STANDARD = interp;
    }

    private DesignTokens() {}

    /**
     * Reads the system "Animator duration scale" accessibility/developer setting.
     * Returns 1.0f if unavailable (e.g., JVM unit tests).
     */
    public static float getSystemAnimatorScale(Context ctx) {
        if (ctx == null) return 1f;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
                return Settings.Global.getFloat(
                        ctx.getContentResolver(),
                        Settings.Global.ANIMATOR_DURATION_SCALE,
                        1f);
            }
        } catch (Throwable ignored) {}
        return 1f;
    }

    /**
     * Returns false when the user disabled system animations (reduced motion) or scale <= 0.
     */
    public static boolean areAnimationsEnabled(Context ctx, UiPreferences prefs) {
        float scale = getSystemAnimatorScale(ctx);
        return scale > 0.01f;
    }

    /**
     * Computes effective animation duration respecting both system reduced-motion
     * (ANIMATOR_DURATION_SCALE) and launcher Turbo Mode.
     */
    public static long scaledDuration(Context ctx, UiPreferences prefs, long baseMs) {
        if (baseMs <= 0L) return 0L;
        float scale = getSystemAnimatorScale(ctx);
        if (scale <= 0.01f) return 0L;
        long target = (prefs != null && prefs.isTurboActive())
                ? Math.min(baseMs, DUR_TURBO_MS)
                : baseMs;
        long scaled = Math.round(target * Math.min(1.5f, scale));
        return Math.max(0L, scaled);
    }
}
