package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Architectural 16:9 visual folder tile displaying a frosted 2x2 mini-icon grid
 * of the apps inside the folder alongside the folder title and app count.
 */
public final class FolderTileView {

    private static final OvershootInterpolator FOCUS_SPRING = new OvershootInterpolator(0.9f);

    public interface FolderCallbacks {
        void onFolderClick(String folderName);
        void onFolderLongClick(String folderName);
    }

    private FolderTileView() {}

    public static View createFolderTile(
            final Context ctx,
            final String folderName,
            List<AppItem> appsInFolder,
            int tileW,
            int tileH,
            final UiPreferences uiPrefs,
            final FolderCallbacks callbacks) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final int cornerRadius = uiPrefs.getCornerRadiusPx(density);
        final int accentColor = uiPrefs.getAccentColor();
        final boolean turbo = uiPrefs.isTurboActive();
        final int marginH = Math.round(6 * density);
        final int marginV = Math.round(5 * density);

        final FrameLayout card = new FrameLayout(ctx);
        card.setTag("folder:" + folderName);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileW, tileH);
        lp.setMargins(marginH, marginV, marginH, marginV);
        card.setLayoutParams(lp);
        card.setFocusable(true);
        card.setFocusableInTouchMode(false);
        card.setClickable(true);
        card.setLongClickable(true);
        card.setDefaultFocusHighlightEnabled(false);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setElevation(0f);
        if (!turbo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            card.setOutlineSpotShadowColor(0xA8000000);
            card.setOutlineAmbientShadowColor(0x52000000);
        }

        final GradientDrawable normalBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xDC1E2B40, 0xE6101827});
        normalBg.setCornerRadius(cornerRadius);
        normalBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x42FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xEA273852, 0xF0142033});
        focusBg.setCornerRadius(cornerRadius);
        focusBg.setStroke(Math.round(2.5f * density), accentColor);

        card.setBackground(normalBg);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadius);
            }
        });

        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        int padH = Math.round(12 * density);
        int padV = Math.round(10 * density);
        content.setPadding(padH, padV, padH, padV);
        content.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Left 2x2 mini-icon glass box
        int gridBoxSize = Math.max(Math.round(44 * density), Math.round(tileH * 0.68f));
        LinearLayout miniGrid = new LinearLayout(ctx);
        miniGrid.setOrientation(LinearLayout.VERTICAL);
        miniGrid.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mgp = new LinearLayout.LayoutParams(gridBoxSize, gridBoxSize);
        mgp.rightMargin = Math.round(12 * density);
        miniGrid.setLayoutParams(mgp);
        int innerPad = Math.round(4 * density);
        miniGrid.setPadding(innerPad, innerPad, innerPad, innerPad);
        GradientDrawable gridBg = new GradientDrawable();
        gridBg.setColor(0x28FFFFFF);
        gridBg.setCornerRadius(Math.round(8 * density));
        gridBg.setStroke(Math.max(1, Math.round(0.8f * density)), 0x26FFFFFF);
        miniGrid.setBackground(gridBg);

        int cellGap = Math.round(3 * density);
        int cellSize = Math.max(12, (gridBoxSize - (innerPad * 2) - cellGap) / 2);

        if (appsInFolder == null || appsInFolder.isEmpty()) {
            ImageView emptyIv = new ImageView(ctx);
            int es = Math.round(gridBoxSize * 0.48f);
            emptyIv.setLayoutParams(new LinearLayout.LayoutParams(es, es));
            emptyIv.setImageResource(R.drawable.ic_apps);
            emptyIv.setColorFilter(0xCCF8FAFC);
            miniGrid.addView(emptyIv);
        } else {
            for (int r = 0; r < 2; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (r == 0) rp.bottomMargin = cellGap;
                row.setLayoutParams(rp);

                for (int c = 0; c < 2; c++) {
                    int idx = r * 2 + c;
                    View cellView;
                    if (idx < appsInFolder.size()) {
                        AppItem a = appsInFolder.get(idx);
                        Drawable src = (a.icon != null) ? a.icon
                                : (a.customBanner != null ? a.customBanner : a.banner);
                        ImageView iv = new ImageView(ctx);
                        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        if (src != null) {
                            iv.setImageDrawable(AsyncAppLoader.cloneDrawable(ctx, src));
                        } else {
                            iv.setImageResource(R.drawable.ic_apps);
                            iv.setColorFilter(0xAAE2E8F0);
                        }
                        cellView = iv;
                    } else {
                        View dot = new View(ctx);
                        GradientDrawable dbg = new GradientDrawable();
                        dbg.setColor(0x18FFFFFF);
                        dbg.setCornerRadius(Math.round(3 * density));
                        dot.setBackground(dbg);
                        cellView = dot;
                    }
                    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cellSize, cellSize);
                    if (c == 0) cp.rightMargin = cellGap;
                    cellView.setLayoutParams(cp);
                    row.addView(cellView);
                }
                miniGrid.addView(row);
            }
        }
        content.addView(miniGrid);

        // Right folder title + app count
        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView nameTv = new TextView(ctx);
        nameTv.setText(folderName);
        nameTv.setTextColor(Color.WHITE);
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.16f));
        nameTv.setTypeface(UiFonts.MEDIUM);
        nameTv.setMaxLines(2);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        if (!turbo) {
            nameTv.setShadowLayer(3f, 0f, 1f, 0x66000000);
        }
        textCol.addView(nameTv);

        int count = (appsInFolder != null) ? appsInFolder.size() : 0;
        TextView countTv = new TextView(ctx);
        countTv.setText(count + " " + L10n.t(uiPrefs, "apps_count_unit"));
        countTv.setTextColor(0xDCE2E8F0);
        countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11f, 1.14f));
        countTv.setTypeface(UiFonts.MEDIUM);
        countTv.setPadding(
                Math.round(7 * density), Math.round(2 * density),
                Math.round(7 * density), Math.round(2 * density));
        GradientDrawable countPillBg = new GradientDrawable();
        countPillBg.setColor(0x22FFFFFF);
        countPillBg.setCornerRadius(Math.round(8 * density));
        countTv.setBackground(countPillBg);
        LinearLayout.LayoutParams ctp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctp.topMargin = Math.round(4 * density);
        countTv.setLayoutParams(ctp);
        textCol.addView(countTv);

        content.addView(textCol);
        card.addView(content);

        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                card.setBackground(hasFocus ? focusBg : normalBg);
                if (hasFocus && uiPrefs.isFocusSoundEnabled()) {
                    v.playSoundEffect(SoundEffectConstants.CLICK);
                }
                v.animate().cancel();
                v.animate()
                        .scaleX(hasFocus ? 1.06f : 1f)
                        .scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(turbo ? 70 : 145)
                        .setInterpolator(FOCUS_SPRING)
                        .withLayer()
                        .start();
                card.setElevation((hasFocus && !turbo) ? Math.round(14 * density) : 0f);
            }
        });

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onFolderClick(folderName);
            }
        });

        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (callbacks != null) callbacks.onFolderLongClick(folderName);
                return true;
            }
        });

        return card;
    }
}
