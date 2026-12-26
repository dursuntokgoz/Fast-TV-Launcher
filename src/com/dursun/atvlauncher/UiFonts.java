package com.dursun.atvlauncher;

import android.graphics.Typeface;

/**
 * Cached static Typeface instances to avoid repeated native Typeface.create()
 * allocations during grid inflation and SettingsDrawer rendering.
 */
public final class UiFonts {

    public static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    public static final Typeface MEDIUM_BOLD = Typeface.create("sans-serif-medium", Typeface.BOLD);

    // Centralized 10-foot TV typography scale (sp)
    public static final float SP_DISPLAY_CLOCK = 42f;
    public static final float SP_HERO_TITLE    = 28f;
    public static final float SP_SHEET_TITLE   = 20f;
    public static final float SP_BODY          = 14f;
    public static final float SP_SECTION       = 13.5f;
    public static final float SP_LABEL         = 12f;
    public static final float SP_CAPTION       = 11f;

    private UiFonts() {}
}
