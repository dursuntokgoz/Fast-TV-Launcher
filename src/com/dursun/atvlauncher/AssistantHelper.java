package com.dursun.atvlauncher;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.KeyEvent;
import android.widget.Toast;

/**
 * Keeps the remote's Voice Assistant / Search button working across
 * Android TV (12) and Google TV (14) by routing to Google Katniss or
 * the system-configured assistant.
 */
public final class AssistantHelper {
    public static final int KEYCODE_ASSIST = 219;
    public static final int KEYCODE_VOICE_ASSIST = 231;

    private static final String KATNISS_PKG = "com.google.android.katniss";
    private static final String KATNISS_TRAMPOLINE =
            "com.google.android.apps.tvsearch.app.launch.trampoline.SearchActivityTrampoline";

    private AssistantHelper() {}

    public static boolean isAssistantKey(int keyCode) {
        return keyCode == KEYCODE_ASSIST
                || keyCode == KEYCODE_VOICE_ASSIST
                || keyCode == KeyEvent.KEYCODE_SEARCH;
    }

    public static void launchAssistant(Context context) {
        // 1. Standard Android TV / Google TV ASSIST action
        if (tryStart(context, new Intent(Intent.ACTION_ASSIST))) {
            return;
        }
        // 2. Explicit Katniss search trampoline (Android TV / Google TV)
        Intent katnissExplicit = new Intent(Intent.ACTION_ASSIST);
        katnissExplicit.setComponent(new ComponentName(KATNISS_PKG, KATNISS_TRAMPOLINE));
        if (tryStart(context, katnissExplicit)) {
            return;
        }
        // 3. Generic voice command fallback
        if (tryStart(context, new Intent(Intent.ACTION_VOICE_COMMAND))) {
            return;
        }
        // 4. Package launch fallback for Katniss
        PackageManager pm = context.getPackageManager();
        Intent launch = pm.getLaunchIntentForPackage(KATNISS_PKG);
        if (launch != null && tryStart(context, launch)) {
            return;
        }
        Toast.makeText(context,
                L10n.t(new UiPreferences(context), "assistant_not_found"),
                Toast.LENGTH_SHORT).show();
    }

    private static boolean tryStart(Context context, Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
