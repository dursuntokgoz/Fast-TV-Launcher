package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Scrollable horizontal OTT & TV Channels widget for the Home screen.
 * Features large 16:9 rectangular faded-corner cards, category badges,
 * D-Pad smooth scroll centering, context menu reordering, and a "+ Ekle" card.
 */
public final class OttWidgetFactory {

    public interface OttCallbacks {
        void onOttAppClick(AppItem item);
        void onOttAppOptions(AppItem item);
        void onAddOttClick();
    }

    private static final DecelerateInterpolator FOCUS_INTERP = new DecelerateInterpolator(1.6f);

    private OttWidgetFactory() {}

    public static View buildOttWidget(
            final Context ctx,
            List<AppItem> ottApps,
            List<TvChannelWidgetHelper.ChannelItem> liveChannels,
            final float density,
            final OttCallbacks callbacks) {

        LinearLayout section = new LinearLayout(ctx);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setClipChildren(false);
        section.setClipToPadding(false);

        int totalCount = ottApps.size() + (liveChannels != null ? liveChannels.size() : 0);

        // Header row
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.leftMargin = Math.round(7 * density);
        hp.bottomMargin = Math.round(8 * density);
        header.setLayoutParams(hp);

        TextView title = new TextView(ctx);
        title.setText("OTT & TV Kanalları");
        title.setTextColor(0xFFE4E4E7);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        header.addView(title);

        View liveDot = new View(ctx);
        int dotSize = Math.round(7 * density);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dotSize, dotSize);
        dp.leftMargin = Math.round(8 * density);
        liveDot.setLayoutParams(dp);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(0xFF22C55E);
        liveDot.setBackground(dotBg);
        header.addView(liveDot);

        TextView countBadge = new TextView(ctx);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.leftMargin = Math.round(10 * density);
        countBadge.setLayoutParams(bp);
        countBadge.setText(String.valueOf(totalCount));
        countBadge.setTextColor(0xFFA1A1AA);
        countBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        countBadge.setPadding(
                Math.round(8 * density), Math.round(2 * density),
                Math.round(8 * density), Math.round(2 * density));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0x22FFFFFF);
        badgeBg.setCornerRadius(Math.round(10 * density));
        countBadge.setBackground(badgeBg);
        header.addView(countBadge);

        section.addView(header);

        // Smooth horizontal scrollable strip
        final HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        hsv.setClipToPadding(false);
        hsv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setClipChildren(false);
        strip.setClipToPadding(false);
        strip.setPadding(
                Math.round(2 * density),
                Math.round(6 * density),
                Math.round(24 * density),
                Math.round(8 * density));

        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int tileH = Math.round(screenH * 0.19f);
        int tileW = Math.round(tileH * 1.72f);

        // 1. Live TvContract channels (if available on TV)
        if (liveChannels != null) {
            for (TvChannelWidgetHelper.ChannelItem ch : liveChannels) {
                strip.addView(createLiveChannelCard(ctx, hsv, ch, tileW, tileH, density));
            }
        }

        // 2. User-curated OTT platform cards
        for (AppItem item : ottApps) {
            strip.addView(createOttAppCard(ctx, hsv, item, tileW, tileH, density, callbacks));
        }

        // 3. "+ Ekle" management card at end of strip
        strip.addView(createAddCard(ctx, hsv, Math.round(tileH * 1.05f), tileH, density, callbacks));

        hsv.addView(strip);
        section.addView(hsv);
        return section;
    }

    private static View createOttAppCard(
            final Context ctx,
            final HorizontalScrollView hsv,
            final AppItem item,
            int tileW,
            int tileH,
            final float density,
            final OttCallbacks callbacks) {

        final int radius = Math.round(16 * density);
        final LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(Math.round(7 * density), 0, Math.round(7 * density), 0);
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setLongClickable(true);

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setElevation(Math.round(3 * density));

        FrameLayout surface = new FrameLayout(ctx);
        surface.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.setClipToOutline(true);
        surface.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });

        GradientDrawable baseBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x28FFFFFF, 0x16FFFFFF});
        baseBg.setCornerRadius(radius);
        surface.setBackground(baseBg);

        if (item.banner != null) {
            ImageView bannerView = new ImageView(ctx);
            bannerView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerView.setImageDrawable(item.banner);
            surface.addView(bannerView);
        } else if (item.icon != null) {
            ImageView backdrop = new ImageView(ctx);
            backdrop.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
            backdrop.setImageDrawable(item.icon);
            backdrop.setAlpha(0.26f);
            surface.addView(backdrop);

            ImageView iconView = new ImageView(ctx);
            int iconSize = Math.round(tileH * 0.72f);
            iconView.setLayoutParams(new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconView.setImageDrawable(item.icon);
            surface.addView(iconView);
        }

        // Radial corner fade vignette
        final View cornerFade = new View(ctx);
        cornerFade.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        GradientDrawable fadeDrawable = new GradientDrawable();
        fadeDrawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        fadeDrawable.setGradientRadius(Math.max(tileW, tileH) * 0.68f);
        fadeDrawable.setGradientCenter(0.5f, 0.5f);
        fadeDrawable.setColors(new int[]{0x00000000, 0x22090A0E, 0x99090A0E});
        cornerFade.setBackground(fadeDrawable);
        surface.addView(cornerFade);

        // Top-left category badge
        TextView catBadge = new TextView(ctx);
        FrameLayout.LayoutParams cbp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        cbp.setMargins(Math.round(8 * density), Math.round(8 * density), 0, 0);
        catBadge.setLayoutParams(cbp);
        catBadge.setText(resolveCategoryBadge(item.packageName));
        catBadge.setTextColor(0xFFE4E4E7);
        catBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        catBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        catBadge.setPadding(Math.round(6 * density), Math.round(2 * density), Math.round(6 * density), Math.round(2 * density));
        GradientDrawable catBg = new GradientDrawable();
        catBg.setColor(0x99090A0E);
        catBg.setCornerRadius(Math.round(6 * density));
        catBadge.setBackground(catBg);
        surface.addView(catBadge);

        // Border overlay
        final View borderOverlay = new View(ctx);
        borderOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final GradientDrawable normalBorder = new GradientDrawable();
        normalBorder.setCornerRadius(radius);
        normalBorder.setColor(Color.TRANSPARENT);
        normalBorder.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);

        final GradientDrawable focusBorder = new GradientDrawable();
        focusBorder.setCornerRadius(radius);
        focusBorder.setColor(Color.TRANSPARENT);
        focusBorder.setStroke(Math.round(2.5f * density), 0xFFF8FAFC);

        borderOverlay.setBackground(normalBorder);
        surface.addView(borderOverlay);

        tile.addView(surface);
        wrapper.addView(tile);

        // Label below card
        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Math.round(6 * density);
        titleView.setLayoutParams(tp);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText(item.label);
        titleView.setTextColor(0xFFB4B8C2);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(4f, 0f, 1.5f, 0xCC000000);
        wrapper.addView(titleView);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.animate()
                        .scaleX(hasFocus ? 1.06f : 1f)
                        .scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(130)
                        .setInterpolator(FOCUS_INTERP)
                        .start();
                tile.setElevation(hasFocus ? Math.round(16 * density) : Math.round(3 * density));
                borderOverlay.setBackground(hasFocus ? focusBorder : normalBorder);
                cornerFade.animate().alpha(hasFocus ? 0.55f : 1f).setDuration(130).start();
                titleView.setTextColor(hasFocus ? Color.WHITE : 0xFFB4B8C2);
                titleView.setTypeface(hasFocus
                        ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        : Typeface.create("sans-serif", Typeface.NORMAL));
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                }
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onOttAppClick(item);
            }
        });

        wrapper.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                callbacks.onOttAppOptions(item);
                return true;
            }
        });

        wrapper.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO)) {
                    callbacks.onOttAppOptions(item);
                    return true;
                }
                return false;
            }
        });

        return wrapper;
    }

    private static View createLiveChannelCard(
            final Context ctx,
            final HorizontalScrollView hsv,
            final TvChannelWidgetHelper.ChannelItem ch,
            int tileW,
            int tileH,
            final float density) {

        final int radius = Math.round(16 * density);
        LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(Math.round(7 * density), 0, Math.round(7 * density), 0);
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);

        final LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setPadding(Math.round(14 * density), Math.round(10 * density), Math.round(14 * density), Math.round(10 * density));

        final GradientDrawable normalBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x26FFFFFF, 0x14FFFFFF});
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x38FFFFFF, 0x24FFFFFF});
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.round(2.5f * density), 0xFFF8FAFC);

        tile.setBackground(normalBg);

        TextView numTv = new TextView(ctx);
        numTv.setText("CH " + ch.number);
        numTv.setTextColor(0xFF22C55E);
        numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        numTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tile.addView(numTv);

        TextView nameInside = new TextView(ctx);
        nameInside.setText(ch.name);
        nameInside.setTextColor(0xFFF4F4F5);
        nameInside.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        nameInside.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        nameInside.setMaxLines(2);
        nameInside.setGravity(Gravity.CENTER);
        nameInside.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(nameInside);

        wrapper.addView(tile);

        final TextView subLabel = new TextView(ctx);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(6 * density);
        subLabel.setLayoutParams(sp);
        subLabel.setGravity(Gravity.CENTER);
        subLabel.setText("Canlı Yayın");
        subLabel.setTextColor(0xFFB4B8C2);
        subLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        wrapper.addView(subLabel);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.animate().scaleX(hasFocus ? 1.06f : 1f).scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(130).setInterpolator(FOCUS_INTERP).start();
                subLabel.setTextColor(hasFocus ? Color.WHITE : 0xFFB4B8C2);
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                }
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ctx.startActivity(ch.launchIntent);
                } catch (Exception e) {
                    Toast.makeText(ctx, ch.name + " açılamadı", Toast.LENGTH_SHORT).show();
                }
            }
        });

        return wrapper;
    }

    private static View createAddCard(
            final Context ctx,
            final HorizontalScrollView hsv,
            int tileW,
            int tileH,
            final float density,
            final OttCallbacks callbacks) {

        final int radius = Math.round(16 * density);
        LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(Math.round(7 * density), 0, Math.round(7 * density), 0);
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x16FFFFFF);
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0x2EFFFFFF);
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.round(2.5f * density), 0xFFF8FAFC);

        tile.setBackground(normalBg);

        final TextView plus = new TextView(ctx);
        plus.setText("+");
        plus.setTextColor(0xFFD4D4D8);
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        plus.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        plus.setGravity(Gravity.CENTER);
        tile.addView(plus);
        wrapper.addView(tile);

        final TextView lbl = new TextView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(6 * density);
        lbl.setLayoutParams(lp);
        lbl.setGravity(Gravity.CENTER);
        lbl.setText("Kanal Ekle");
        lbl.setTextColor(0xFFA1A1AA);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        wrapper.addView(lbl);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.animate().scaleX(hasFocus ? 1.06f : 1f).scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(130).setInterpolator(FOCUS_INTERP).start();
                plus.setTextColor(hasFocus ? Color.WHITE : 0xFFD4D4D8);
                lbl.setTextColor(hasFocus ? Color.WHITE : 0xFFA1A1AA);
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                }
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onAddOttClick();
            }
        });

        return wrapper;
    }

    private static void centerInScrollView(final HorizontalScrollView hsv, final View target) {
        hsv.post(new Runnable() {
            @Override
            public void run() {
                int scrollX = target.getLeft() - (hsv.getWidth() / 2) + (target.getWidth() / 2);
                hsv.smoothScrollTo(Math.max(0, scrollX), 0);
            }
        });
    }

    private static String resolveCategoryBadge(String pkg) {
        String p = pkg.toLowerCase();
        if (p.contains("livetuner") || p.contains("playtv") || p.contains("tvcenter") || p.contains("bp.box")) {
            return "CANLI TV";
        }
        if (p.contains("youtube") || p.contains("smarttube") || p.contains("twitch")) {
            return "VİDEO";
        }
        if (p.contains("netflix") || p.contains("disney") || p.contains("amazon")
                || p.contains("cloudstream") || p.contains("tabii") || p.contains("wbd") || p.contains("plex")) {
            return "FİLM & DİZİ";
        }
        if (p.contains("spotify") || p.contains("music")) {
            return "MÜZİK";
        }
        return "OTT";
    }
}
