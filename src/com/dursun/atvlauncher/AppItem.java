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

    // v6.0 per-app customization & smart category fields
    public String displayLabel;
    public Drawable customBanner;
    public int customColorPreset;
    public int category;

    // v12.0 self-invalidating color cache fingerprint (resId:semanticTag:schemaVersion)
    public String iconFingerprint;

    public AppItem(
            String packageName,
            String label,
            Intent launchIntent,
            Drawable banner,
            Drawable icon,
            boolean isLeanback,
            boolean isFavorite) {
        this(packageName, label, launchIntent, banner, icon, isLeanback, isFavorite,
                label, null, -1, CategoryManager.CAT_TOOLS);
    }

    public AppItem(
            String packageName,
            String label,
            Intent launchIntent,
            Drawable banner,
            Drawable icon,
            boolean isLeanback,
            boolean isFavorite,
            String displayLabel,
            Drawable customBanner,
            int customColorPreset,
            int category) {
        this.packageName = packageName;
        this.label = label;
        this.launchIntent = launchIntent;
        this.banner = banner;
        this.icon = icon;
        this.isLeanback = isLeanback;
        this.isFavorite = isFavorite;
        this.displayLabel = (displayLabel != null && !displayLabel.trim().isEmpty()) ? displayLabel.trim() : label;
        this.customBanner = customBanner;
        this.customColorPreset = customColorPreset;
        this.category = category;
    }

    public String getDisplayLabel() {
        return (displayLabel != null && !displayLabel.isEmpty()) ? displayLabel : label;
    }
}
