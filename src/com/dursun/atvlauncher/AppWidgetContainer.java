package com.dursun.atvlauncher;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Standard Android AppWidgetHost manager so any installed Android widget
 * can be hosted on the TV home screen (just like ATV Launcher).
 */
public class AppWidgetContainer {
    public static final int HOST_ID = 1024;
    public static final int REQ_BIND_APPWIDGET = 4001;
    public static final int REQ_CONFIGURE_APPWIDGET = 4002;

    private final Activity activity;
    private final AppRepository repository;
    private final AppWidgetManager widgetManager;
    private final AppWidgetHost widgetHost;
    private int pendingWidgetId = -1;
    private AppWidgetProviderInfo pendingProviderInfo;

    public AppWidgetContainer(Activity activity, AppRepository repository) {
        this.activity = activity;
        this.repository = repository;
        this.widgetManager = AppWidgetManager.getInstance(activity);
        this.widgetHost = new AppWidgetHost(activity, HOST_ID);
    }

    public void startListening() {
        try {
            widgetHost.startListening();
        } catch (Exception ignored) {}
    }

    public void stopListening() {
        try {
            widgetHost.stopListening();
        } catch (Exception ignored) {}
    }

    public void showWidgetPicker() {
        UiPreferences prefs = new UiPreferences(activity);
        final List<AppWidgetProviderInfo> providers = widgetManager.getInstalledProviders();
        if (providers == null || providers.isEmpty()) {
            Toast.makeText(activity, L10n.t(prefs, "no_android_widgets"), Toast.LENGTH_SHORT).show();
            return;
        }

        PackageManager pm = activity.getPackageManager();
        List<String> labels = new ArrayList<>();
        for (AppWidgetProviderInfo info : providers) {
            String label = info.loadLabel(pm);
            if (label == null || label.trim().isEmpty()) {
                label = info.provider.getShortClassName();
            }
            labels.add(label);
        }

        TvDialogHelper.showListDialog(
                activity,
                L10n.t(prefs, "pick_android_widget"),
                providers.size() + L10n.t(prefs, "widgets_found_suffix"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        bindProvider(providers.get(index));
                    }
                });
    }

    private void bindProvider(AppWidgetProviderInfo info) {
        removeCurrentWidget();
        pendingWidgetId = widgetHost.allocateAppWidgetId();
        pendingProviderInfo = info;

        boolean allowed = widgetManager.bindAppWidgetIdIfAllowed(pendingWidgetId, info.provider);
        if (allowed) {
            completeBinding(pendingWidgetId, info);
        } else {
            Intent bindIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            bindIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId);
            bindIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
            try {
                activity.startActivityForResult(bindIntent, REQ_BIND_APPWIDGET);
            } catch (Exception e) {
                widgetHost.deleteAppWidgetId(pendingWidgetId);
                pendingWidgetId = -1;
                Toast.makeText(activity,
                        L10n.t(new UiPreferences(activity), "widget_bind_failed"),
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    public boolean handleActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_BIND_APPWIDGET) {
            if (resultCode == Activity.RESULT_OK && pendingWidgetId != -1) {
                AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(pendingWidgetId);
                if (info == null) info = pendingProviderInfo;
                completeBinding(pendingWidgetId, info);
            } else if (pendingWidgetId != -1) {
                widgetHost.deleteAppWidgetId(pendingWidgetId);
                pendingWidgetId = -1;
            }
            return true;
        } else if (requestCode == REQ_CONFIGURE_APPWIDGET) {
            if (resultCode == Activity.RESULT_OK && pendingWidgetId != -1) {
                repository.setSavedAppWidgetId(pendingWidgetId);
                pendingWidgetId = -1;
            } else if (pendingWidgetId != -1) {
                widgetHost.deleteAppWidgetId(pendingWidgetId);
                pendingWidgetId = -1;
            }
            return true;
        }
        return false;
    }

    private void completeBinding(int appWidgetId, AppWidgetProviderInfo info) {
        if (info != null && info.configure != null) {
            Intent cfg = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
            cfg.setComponent(info.configure);
            cfg.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            try {
                activity.startActivityForResult(cfg, REQ_CONFIGURE_APPWIDGET);
                return;
            } catch (Exception ignored) {}
        }
        repository.setSavedAppWidgetId(appWidgetId);
        pendingWidgetId = -1;
    }

    public void removeCurrentWidget() {
        int existing = repository.getSavedAppWidgetId();
        if (existing != -1) {
            try {
                widgetHost.deleteAppWidgetId(existing);
            } catch (Exception ignored) {}
            repository.setSavedAppWidgetId(-1);
        }
    }

    public View buildHostedWidgetView(float density) {
        int widgetId = repository.getSavedAppWidgetId();
        if (widgetId == -1) return null;

        AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(widgetId);
        if (info == null) return null;

        try {
            AppWidgetHostView hostView = widgetHost.createView(activity, widgetId, info);
            hostView.setAppWidget(widgetId, info);

            FrameLayout box = new FrameLayout(activity);
            int width = Math.round(380 * density);
            int height = Math.round(130 * density);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height);
            lp.leftMargin = Math.round(7 * density);
            lp.bottomMargin = Math.round(12 * density);
            box.setLayoutParams(lp);
            int pad = Math.round(8 * density);
            box.setPadding(pad, pad, pad, pad);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x1AFFFFFF);
            bg.setCornerRadius(Math.round(14 * density));
            bg.setStroke(Math.max(1, Math.round(1 * density)), 0x22FFFFFF);
            box.setBackground(bg);

            hostView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            box.addView(hostView);
            return box;
        } catch (Exception e) {
            return null;
        }
    }
}
