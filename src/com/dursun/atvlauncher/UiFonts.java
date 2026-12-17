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

    private UiFonts() {}
}
