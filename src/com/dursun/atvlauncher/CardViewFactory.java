package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class CardViewFactory {

    public interface CardCallbacks {
        void onAppClick(AppItem item);
        void onAppOptions(AppItem item);
    }

    private CardViewFactory() {}

    public static View createCard(
            final Context ctx,
            final AppItem item,
            int cardWidthPx,
            int cardHeightPx,
            final CardCallbacks callbacks) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final int cornerRadiusPx = Math.round(12 * density);

        final FrameLayout card = new FrameLayout(ctx);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(cardWidthPx, cardHeightPx);
        int margin = Math.round(6 * density);
        params.setMargins(margin, margin, margin, margin);
        card.setLayoutParams(params);
        card.setFocusable(true);
        card.setFocusableInTouchMode(false);
        card.setClickable(true);
        card.setLongClickable(true);

        // Inner clipped content container
        FrameLayout content = new FrameLayout(ctx);
        content.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        content.setClipToOutline(true);
        content.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });

        int baseColor = pickCardColor(item.packageName);
        GradientDrawable cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{withAlpha(baseColor, 210), withAlpha(darken(baseColor, 0.50f), 225)});
        cardBg.setCornerRadius(cornerRadiusPx);
        content.setBackground(cardBg);

        // Icon + App Name below icon
        LinearLayout iconLayout = new LinearLayout(ctx);
        iconLayout.setOrientation(LinearLayout.VERTICAL);
        iconLayout.setGravity(Gravity.CENTER);
        iconLayout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        int pad = Math.round(8 * density);
        iconLayout.setPadding(pad, pad, pad, pad);

        ImageView iconView = new ImageView(ctx);
        int iconSize = Math.round(cardHeightPx * 0.50f);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconView.setLayoutParams(iconParams);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Drawable displayIcon = item.icon != null ? item.icon : item.banner;
        if (displayIcon != null) {
            iconView.setImageDrawable(displayIcon);
        }
        iconLayout.addView(iconView);

        TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = Math.round(6 * density);
        titleView.setLayoutParams(titleParams);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText(item.label);
        titleView.setTextColor(0xFFF8FAFC);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        iconLayout.addView(titleView);

        content.addView(iconLayout);
        card.addView(content);

        // Focus ring overlay
        final View focusRing = new View(ctx);
        focusRing.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        final GradientDrawable ringDrawable = new GradientDrawable();
        ringDrawable.setCornerRadius(cornerRadiusPx);
        ringDrawable.setColor(Color.TRANSPARENT);
        ringDrawable.setStroke(Math.round(3 * density), 0xFF38BDF8);
        focusRing.setBackground(ringDrawable);
        focusRing.setAlpha(0f);
        card.addView(focusRing);

        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                float targetScale = hasFocus ? 1.07f : 1.0f;
                v.animate().scaleX(targetScale).scaleY(targetScale).setDuration(110).start();
                v.setElevation(hasFocus ? 14 * density : 2 * density);
                focusRing.animate().alpha(hasFocus ? 1f : 0f).setDuration(110).start();
            }
        });

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onAppClick(item);
            }
        });

        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                callbacks.onAppOptions(item);
                return true;
            }
        });

        card.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO)) {
                    callbacks.onAppOptions(item);
                    return true;
                }
                return false;
            }
        });

        return card;
    }

    private static int pickCardColor(String pkg) {
        int[] palette = {
                0xFF1E293B, // Slate
                0xFF1E3A5F, // Steel Blue
                0xFF312E81, // Indigo
                0xFF134E4A, // Teal
                0xFF3B0764, // Deep Purple
                0xFF4C1D95, // Violet
                0xFF1F2937  // Charcoal
        };
        int hash = Math.abs(pkg.hashCode());
        return palette[hash % palette.length];
    }

    private static int darken(int color, float factor) {
        int r = Math.round(Color.red(color) * factor);
        int g = Math.round(Color.green(color) * factor);
        int b = Math.round(Color.blue(color) * factor);
        return Color.rgb(r, g, b);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
