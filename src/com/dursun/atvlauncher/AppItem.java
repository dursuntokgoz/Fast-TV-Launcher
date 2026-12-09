package com.dursun.atvlauncher;

import android.content.Intent;
import android.graphics.drawable.Drawable;

public class AppItem {
    public final String packageName;
    public final String label;
    public final Intent launchIntent;
    public final Drawable banner;
    public final Drawable icon;
    public final boolean isLeanback;
    public boolean isFavorite;

    public AppItem(
            String packageName,
            String label,
            Intent launchIntent,
            Drawable banner,
            Drawable icon,
            boolean isLeanback,
            boolean isFavorite) {
        this.packageName = packageName;
        this.label = label;
        this.launchIntent = launchIntent;
        this.banner = banner;
        this.icon = icon;
        this.isLeanback = isLeanback;
        this.isFavorite = isFavorite;
    }
}
