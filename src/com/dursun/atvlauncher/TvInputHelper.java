package com.dursun.atvlauncher;

import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Android TV physical & virtual input switcher (HDMI 1/2/3, AV, Tuner, Composite)
 * using the built-in TvInputManager API without requiring special permissions.
 */
public final class TvInputHelper {

    public static final class InputSource {
        public final String id;
        public final String label;
        public final boolean passthrough;

        public InputSource(String id, String label, boolean passthrough) {
            this.id = id;
            this.label = label;
            this.passthrough = passthrough;
        }
    }

    private TvInputHelper() {}

    public static List<InputSource> getAvailableInputs(Context ctx) {
        List<InputSource> out = new ArrayList<>();
        try {
            TvInputManager tim = (TvInputManager) ctx.getSystemService(Context.TV_INPUT_SERVICE);
            if (tim == null) return out;
            List<TvInputInfo> infos = tim.getTvInputList();
            if (infos == null) return out;
            for (TvInputInfo info : infos) {
                if (info == null || info.isHidden(ctx)) continue;
                CharSequence cs = info.loadCustomLabel(ctx);
                if (cs == null || cs.length() == 0) {
                    cs = info.loadLabel(ctx);
                }
                String label = (cs != null && cs.length() > 0) ? cs.toString().trim() : typeName(info.getType());
                out.add(new InputSource(info.getId(), label, info.isPassthroughInput()));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static boolean hasPassthroughInputs(Context ctx) {
        List<InputSource> list = getAvailableInputs(ctx);
        for (InputSource src : list) {
            if (src.passthrough) return true;
        }
        return false;
    }

    public static void showInputSwitcherDialog(final Context ctx, final UiPreferences uiPrefs) {
        final List<InputSource> inputs = getAvailableInputs(ctx);
        List<String> labels = new ArrayList<>();
        if (inputs.isEmpty()) {
            labels.add(L10n.t(uiPrefs, "tv_no_input"));
            labels.add(L10n.t(uiPrefs, "tv_live_tuner"));
            TvDialogHelper.showListDialog(
                    ctx,
                    L10n.t(uiPrefs, "tv_inputs"),
                    L10n.t(uiPrefs, "inputs"),
                    labels,
                    new TvDialogHelper.OnItemSelected() {
                        @Override
                        public void onSelect(int index) {
                            launchLiveTvFallback(ctx, uiPrefs);
                        }
                    });
            return;
        }

        for (InputSource s : inputs) {
            labels.add(s.label);
        }
        TvDialogHelper.showListDialog(
                ctx,
                L10n.t(uiPrefs, "tv_inputs"),
                inputs.size() + " " + L10n.t(uiPrefs, "inputs"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        if (index >= 0 && index < inputs.size()) {
                            switchToInput(ctx, inputs.get(index), uiPrefs);
                        }
                    }
                });
    }

    public static void switchToInput(Context ctx, InputSource src, UiPreferences uiPrefs) {
        try {
            Uri uri = src.passthrough
                    ? TvContract.buildChannelUriForPassthroughInput(src.id)
                    : TvContract.Channels.CONTENT_URI;
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Exception e) {
            launchLiveTvFallback(ctx, uiPrefs);
        }
    }

    private static void launchLiveTvFallback(Context ctx, UiPreferences uiPrefs) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(ctx, L10n.t(uiPrefs, "tv_input_failed"), Toast.LENGTH_SHORT).show();
        }
    }

    private static String typeName(int type) {
        switch (type) {
            case TvInputInfo.TYPE_HDMI: return "HDMI";
            case TvInputInfo.TYPE_TUNER: return "TV Tuner";
            case TvInputInfo.TYPE_COMPOSITE: return "AV / Composite";
            case TvInputInfo.TYPE_COMPONENT: return "Component";
            case TvInputInfo.TYPE_VGA: return "VGA";
            case TvInputInfo.TYPE_DVI: return "DVI";
            case TvInputInfo.TYPE_DISPLAY_PORT: return "DisplayPort";
            default: return "TV Input";
        }
    }
}
