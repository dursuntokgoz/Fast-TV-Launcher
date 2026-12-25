package com.dursun.atvlauncher;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Layout;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Crisp architectural full-bleed TV tile:
 * - Native 16:9 rectangular TV banners render pure full-bleed edge-to-edge.
 * - Icon-only apps synthesize clean full-bleed brand or pearl-silver horizontal TV banners
 *   (vibrant icon + crisp typography) matching the reference ATV Launcher aesthetic.
 * - Supports hidden-app visual badge ("GİZLİ"), crisp focus border, elevation shadow, and move mode.
 */
public class PremiumTileView extends FrameLayout {

    private static final OvershootInterpolator FOCUS_SPRING = new OvershootInterpolator(0.9f);
    private static final DecelerateInterpolator TURBO_DECEL = new DecelerateInterpolator(1.5f);
    public static final int MOVE_RING_DEFAULT = 0xFF7DD3FC;

    private final float density;
    private final int moveRingColor;
    private final int ambientGlowColor;
    private final boolean isMoving;
    private final boolean turboMode;
    private final boolean isCircle;

    private final TileSurfaceDrawable surfaceDrawable;
    private final RimOverlayView rimOverlay;
    private final View iconParallaxRef;
    private ObjectAnimator moveBreathAnimator;

    public PremiumTileView(
            Context ctx,
            AppItem item,
            int tileW,
            int tileH,
            int aspect,
            int surfaceStyle,
            int cornerRadiusPx,
            int accentColor,
            boolean isMoving,
            float density) {
        this(ctx, item, tileW, tileH, aspect, surfaceStyle, cornerRadiusPx, accentColor,
                isMoving, false, new UiPreferences(ctx), density);
    }

    public PremiumTileView(
            Context ctx,
            AppItem item,
            int tileW,
            int tileH,
            int aspect,
            int surfaceStyle,
            int cornerRadiusPx,
            int accentColor,
            boolean isMoving,
            boolean isHiddenItem,
            UiPreferences uiPrefs,
            float density) {
        super(ctx);
        this.density = density;
        this.moveRingColor = (accentColor == Color.WHITE) ? MOVE_RING_DEFAULT : accentColor;
        this.isMoving = isMoving;
        this.turboMode = (uiPrefs != null && uiPrefs.isTurboActive());
        this.isCircle = (aspect == UiPreferences.ASPECT_CIRCLE);
        final int effectiveRadiusPx = isCircle
                ? Math.max(1, Math.min(tileW, tileH) / 2)
                : cornerRadiusPx;

        Drawable paletteSource = (item.icon != null) ? item.icon : item.banner;
        ColorExtractor.TileColorStyle customStyle = (item.customColorPreset >= 0)
                ? TileCustomizationStore.getColorStyleForPreset(item.customColorPreset)
                : null;
        ColorExtractor.TileColorStyle tileColor = (customStyle != null)
                ? customStyle
                : ColorExtractor.getVibrantTileStyle(item.packageName, paletteSource, item.iconFingerprint);
        this.ambientGlowColor = tileColor.glowColor;

        setClipChildren(false);
        setClipToPadding(false);
        if (!turboMode) {
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int r = isCircle ? Math.min(view.getWidth(), view.getHeight()) / 2 : effectiveRadiusPx;
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
                }
            });
        }

        Drawable effectiveBanner = (item.customBanner != null) ? item.customBanner : item.banner;
        boolean showNativeBanner = (effectiveBanner != null && aspect == UiPreferences.ASPECT_RECT);

        FrameLayout surface = new FrameLayout(ctx);
        surface.setLayoutParams(new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (showNativeBanner || isCircle) {
            surface.setClipToOutline(true);
            surface.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int r = isCircle ? Math.min(view.getWidth(), view.getHeight()) / 2 : effectiveRadiusPx;
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
                }
            });
        }

        this.surfaceDrawable = new TileSurfaceDrawable(
                surfaceStyle,
                tileColor,
                showNativeBanner,
                effectiveRadiusPx,
                isMoving);
        surface.setBackground(surfaceDrawable);

        View createdParallax = null;
        if (showNativeBanner) {
            ImageView bannerView = new ImageView(ctx);
            bannerView.setLayoutParams(new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerView.setImageDrawable(AsyncAppLoader.cloneDrawable(ctx, effectiveBanner));
            if (isHiddenItem) bannerView.setAlpha(0.55f);
            surface.addView(bannerView);
        } else if (aspect == UiPreferences.ASPECT_RECT) {
            // Synthesized full-bleed 16:9 TV banner (icon + clean brand title filling the rectangular tile)
            LinearLayout bannerRow = new LinearLayout(ctx);
            bannerRow.setOrientation(LinearLayout.HORIZONTAL);
            bannerRow.setGravity(Gravity.CENTER_VERTICAL);
            int padH = Math.min(Math.round(tileW * 0.12f),
                    Math.max(Math.round(8 * density), Math.round(tileW * 0.085f)));
            int padV = Math.round(8 * density);
            bannerRow.setPadding(padH, padV, padH, padV);
            bannerRow.setLayoutParams(new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (isHiddenItem) bannerRow.setAlpha(0.55f);

            int iconRightMargin = Math.min(Math.round(11 * density),
                    Math.max(Math.round(5 * density), Math.round(tileW * 0.065f)));
            int iconSize = Math.min(Math.round(tileH * 0.56f), Math.round(tileW * 0.34f));
            Drawable displayIcon = (item.icon != null) ? item.icon : item.banner;
            boolean darkText = (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE && tileColor.lightSurface);
            if (displayIcon != null) {
                FrameLayout iconHolder = new FrameLayout(ctx);
                LinearLayout.LayoutParams ihp = new LinearLayout.LayoutParams(iconSize, iconSize);
                ihp.rightMargin = iconRightMargin;
                iconHolder.setLayoutParams(ihp);

                if (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE && tileColor.needsIconPlate) {
                    GradientDrawable plate = new GradientDrawable();
                    plate.setColor(0xE8FFFFFF);
                    plate.setCornerRadius(Math.round(iconSize * 0.24f));
                    iconHolder.setBackground(plate);
                    int p = Math.round(3.5f * density);
                    iconHolder.setPadding(p, p, p, p);
                }

                ImageView iconView = new ImageView(ctx);
                iconView.setLayoutParams(new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconView.setImageDrawable(AsyncAppLoader.cloneDrawable(ctx, displayIcon));
                iconHolder.addView(iconView);

                bannerRow.addView(iconHolder);
                createdParallax = iconHolder;
            } else {
                View monogram = createMonogramBadge(ctx, item.getDisplayLabel(), iconSize, darkText, density);
                LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(iconSize, iconSize);
                mp.rightMargin = iconRightMargin;
                monogram.setLayoutParams(mp);
                bannerRow.addView(monogram);
                createdParallax = monogram;
            }

            TextView titleTv = new TextView(ctx);
            titleTv.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            titleTv.setText(item.getDisplayLabel());
            titleTv.setTextColor(darkText ? 0xFF1E293B : 0xFFFFFFFF);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13.5f, 1.18f));
            titleTv.setTypeface(UiFonts.MEDIUM);
            titleTv.setMaxLines(2);
            titleTv.setEllipsize(TextUtils.TruncateAt.END);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                titleTv.setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED);
                titleTv.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
            }
            if (!darkText && !turboMode) {
                titleTv.setShadowLayer(3f, 0f, 1f, 0x55000000);
            }
            bannerRow.addView(titleTv);

            surface.addView(bannerRow);
        } else {
            // Square aspect: clean bold centered icon filling the vibrant/pearl square tile
            int iconSize = Math.round(tileH * 0.62f);
            Drawable displayIcon = (item.icon != null) ? item.icon : item.banner;
            boolean darkText = (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE && tileColor.lightSurface);
            if (displayIcon != null) {
                FrameLayout iconHolder = new FrameLayout(ctx);
                iconHolder.setLayoutParams(new LayoutParams(iconSize, iconSize, Gravity.CENTER));
                if (isHiddenItem) iconHolder.setAlpha(0.55f);

                if (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE && tileColor.needsIconPlate) {
                    GradientDrawable plate = new GradientDrawable();
                    plate.setColor(0xE8FFFFFF);
                    plate.setCornerRadius(Math.round(iconSize * 0.24f));
                    iconHolder.setBackground(plate);
                    int p = Math.round(4 * density);
                    iconHolder.setPadding(p, p, p, p);
                }

                ImageView iconView = new ImageView(ctx);
                iconView.setLayoutParams(new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconView.setImageDrawable(AsyncAppLoader.cloneDrawable(ctx, displayIcon));
                iconHolder.addView(iconView);

                surface.addView(iconHolder);
                createdParallax = iconHolder;
            } else {
                View monogram = createMonogramBadge(ctx, item.getDisplayLabel(), iconSize, darkText, density);
                monogram.setLayoutParams(new LayoutParams(iconSize, iconSize, Gravity.CENTER));
                if (isHiddenItem) monogram.setAlpha(0.55f);
                surface.addView(monogram);
                createdParallax = monogram;
            }
        }
        this.iconParallaxRef = createdParallax;

        // Crisp "GİZLİ" pill badge when viewing hidden apps via Settings -> Gizli Uygulamaları Göster
        if (isHiddenItem) {
            LinearLayout badge = new LinearLayout(ctx);
            badge.setOrientation(LinearLayout.HORIZONTAL);
            badge.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams bp = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END);
            bp.setMargins(0, Math.round(6 * density), Math.round(6 * density), 0);
            badge.setLayoutParams(bp);
            badge.setPadding(Math.round(6 * density), Math.round(2.5f * density),
                    Math.round(7 * density), Math.round(2.5f * density));

            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(0xE00F172A);
            badgeBg.setCornerRadius(Math.round(4 * density));
            badgeBg.setStroke(Math.max(1, Math.round(1 * density)), 0xFFF59E0B);
            badge.setBackground(badgeBg);

            ImageView eyeIv = new ImageView(ctx);
            int es = Math.round(11 * density);
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(es, es);
            ep.rightMargin = Math.round(4 * density);
            eyeIv.setLayoutParams(ep);
            eyeIv.setImageResource(R.drawable.ic_visibility_off);
            eyeIv.setColorFilter(0xFFFBBF24);
            badge.addView(eyeIv);

            TextView badgeTv = new TextView(ctx);
            badgeTv.setText(L10n.t(uiPrefs, "hidden_badge"));
            badgeTv.setTextColor(0xFFFDE68A);
            badgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f);
            badgeTv.setTypeface(UiFonts.MEDIUM);
            badgeTv.setLetterSpacing(0.06f);
            badge.addView(badgeTv);

            surface.addView(badge);
        }

        int haloPad = Math.round(6f * density);
        this.rimOverlay = new RimOverlayView(
                ctx, effectiveRadiusPx, haloPad, accentColor, moveRingColor, isMoving, turboMode, density);
        LayoutParams rimLp = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        rimLp.setMargins(-haloPad, -haloPad, -haloPad, -haloPad);
        this.rimOverlay.setLayoutParams(rimLp);
        this.rimOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(surface);
        addView(rimOverlay);

        if (isMoving) {
            setScaleX(1.09f);
            setScaleY(1.09f);
            applyElevation(true);
        } else {
            applyElevation(false);
        }
    }

    public int getAmbientGlowColor() {
        return ambientGlowColor;
    }

    private static View createMonogramBadge(
            Context ctx,
            String label,
            int sizePx,
            boolean darkText,
            float density) {
        TextView badge = new TextView(ctx);
        badge.setGravity(Gravity.CENTER);
        badge.setText(IconQualityInspector.extractMonogramText(label));
        badge.setTextColor(darkText ? 0xFF1E293B : 0xFFF8FAFC);
        float textPx = Math.max(12f * density, sizePx * 0.40f);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
        badge.setTypeface(UiFonts.MEDIUM_BOLD);
        badge.setLetterSpacing(-0.02f);
        badge.setSingleLine(true);

        int[] gradCols = darkText
                ? new int[]{0x180F172A, 0x0A0F172A}
                : new int[]{0x42FFFFFF, 0x18FFFFFF};
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, gradCols);
        bg.setCornerRadius(Math.round(sizePx * 0.24f));
        bg.setStroke(Math.max(1, Math.round(1.2f * density)), darkText ? 0x300F172A : 0x60FFFFFF);
        badge.setBackground(bg);
        return badge;
    }

    public void setTileFocused(boolean focused) {
        if (isMoving) return;
        float targetScale = focused ? (isCircle ? 1.10f : 1.07f) : 1.0f;
        animate().cancel();
        animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(turboMode ? 70 : 145)
                .setInterpolator(turboMode ? TURBO_DECEL : FOCUS_SPRING)
                .start();

        if (iconParallaxRef != null && !turboMode) {
            iconParallaxRef.animate().cancel();
            iconParallaxRef.animate()
                    .scaleX(focused ? 1.05f : 1.0f)
                    .scaleY(focused ? 1.05f : 1.0f)
                    .setDuration(155)
                    .setInterpolator(FOCUS_SPRING)
                    .withLayer()
                    .start();
        }

        applyElevation(focused);
        surfaceDrawable.setFocused(focused);
        rimOverlay.setFocused(focused);
    }

    private void applyElevation(boolean lifted) {
        // Unfocused tiles always stay at 0dp so Skia never computes dozens of idle hardware shadows per frame.
        // In Turbo Mode (low-RAM TVs), focused tiles rely on crisp focus ring + scale for locked 60fps.
        float elev = (lifted && !turboMode) ? (14f * density) : 0f;
        setElevation(elev);
        if (elev > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            setOutlineSpotShadowColor(0xD8000000);
            setOutlineAmbientShadowColor(0x68000000);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (isMoving && moveBreathAnimator == null) {
            moveBreathAnimator = ObjectAnimator.ofPropertyValuesHolder(
                    this,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1.075f, 1.105f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.075f, 1.105f));
            moveBreathAnimator.setDuration(860);
            moveBreathAnimator.setRepeatCount(ValueAnimator.INFINITE);
            moveBreathAnimator.setRepeatMode(ValueAnimator.REVERSE);
            moveBreathAnimator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (moveBreathAnimator != null) {
            moveBreathAnimator.cancel();
            moveBreathAnimator = null;
        }
        rimOverlay.cancelSheen();
        super.onDetachedFromWindow();
    }

    private static final class TileSurfaceDrawable extends Drawable {

        private final int surfaceStyle;
        private final ColorExtractor.TileColorStyle colorStyle;
        private final boolean isBanner;
        private final float radius;
        private boolean focused;

        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rectF = new RectF();
        private Shader normalShader;
        private Shader focusedShader;
        private int cachedW = -1;
        private int cachedH = -1;

        TileSurfaceDrawable(
                int surfaceStyle,
                ColorExtractor.TileColorStyle colorStyle,
                boolean isBanner,
                int cornerRadiusPx,
                boolean initialFocus) {
            this.surfaceStyle = surfaceStyle;
            this.colorStyle = colorStyle;
            this.isBanner = isBanner;
            this.radius = cornerRadiusPx;
            this.focused = initialFocus;
        }

        void setFocused(boolean focused) {
            if (this.focused != focused) {
                this.focused = focused;
                applyCurrentFocusPaint();
                invalidateSelf();
            }
        }

        private void applyCurrentFocusPaint() {
            if (isBanner) {
                basePaint.setShader(null);
                basePaint.setColor(0xFF141922);
            } else if (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT) {
                basePaint.setShader(null);
                basePaint.setColor(focused ? 0x38FFFFFF : 0x20FFFFFF);
            } else {
                basePaint.setShader(focused ? focusedShader : normalShader);
            }
        }

        private void rebuildShaders(int w, int h) {
            cachedW = w;
            cachedH = h;
            rectF.set(0f, 0f, w, h);

            if (isBanner || surfaceStyle == UiPreferences.SURFACE_TRANSPARENT) {
                normalShader = null;
                focusedShader = null;
                sheenPaint.setShader(null);
                applyCurrentFocusPaint();
                return;
            }

            if (surfaceStyle == UiPreferences.SURFACE_FROSTED_GLASS) {
                normalShader = new LinearGradient(
                        0f, 0f, 0f, h, 0xBA141C2A, 0xB00D131E, Shader.TileMode.CLAMP);
                focusedShader = new LinearGradient(
                        0f, 0f, 0f, h, 0xD41D283A, 0xCA121A28, Shader.TileMode.CLAMP);
                sheenPaint.setShader(new LinearGradient(
                        0f, 0f, w * 0.65f, h * 0.85f,
                        0x1CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            } else {
                // Canlı Kart: bright architectural brand gradient or crisp pearl-silver
                int normTop = colorStyle.topColor;
                int focTop = !colorStyle.lightSurface
                        ? ColorExtractor.scaleColor(colorStyle.topColor, 1.08f)
                        : colorStyle.topColor;
                int botCol = colorStyle.bottomColor;
                normalShader = new LinearGradient(
                        0f, 0f, 0f, h, normTop, botCol, Shader.TileMode.CLAMP);
                focusedShader = (focTop == normTop)
                        ? normalShader
                        : new LinearGradient(0f, 0f, 0f, h, focTop, botCol, Shader.TileMode.CLAMP);
                // Subtle architectural top-left daylight gloss
                sheenPaint.setShader(new LinearGradient(
                        0f, 0f, w * 0.55f, h * 0.90f,
                        colorStyle.lightSurface ? 0x38FFFFFF : 0x1EFFFFFF,
                        0x00FFFFFF,
                        Shader.TileMode.CLAMP));
            }
            applyCurrentFocusPaint();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) return;
            if (w != cachedW || h != cachedH) {
                rebuildShaders(w, h);
            }
            canvas.drawRoundRect(rectF, radius, radius, basePaint);
            if (sheenPaint.getShader() != null) {
                canvas.drawRoundRect(rectF, radius, radius, sheenPaint);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Draws razor-thin top architectural catchlight, crisp focus/move highlight ring,
     * and subtle diagonal light sweep on focus gain.
     */
    private static final class RimOverlayView extends View {

        private static final DecelerateInterpolator SHEEN_INTERP = new DecelerateInterpolator(1.4f);

        private final float radius;
        private final int haloPad;
        private final int accentColor;
        private final int moveColor;
        private final boolean isMoving;
        private final boolean turboMode;
        private final float density;
        private boolean focused;

        private final Paint bevelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix sheenMatrix = new Matrix();
        private LinearGradient cachedSheenShader;
        private final RectF bevelRect = new RectF();
        private final RectF haloRect = new RectF();
        private final RectF ringRect = new RectF();
        private final RectF sheenRect = new RectF();

        private int cachedW = -1;
        private int cachedH = -1;
        private float sheenProgress = -1f;
        private ValueAnimator sheenAnim;

        RimOverlayView(
                Context ctx,
                int cornerRadiusPx,
                int haloPad,
                int accentColor,
                int moveColor,
                boolean isMoving,
                boolean turboMode,
                float density) {
            super(ctx);
            this.radius = cornerRadiusPx;
            this.haloPad = haloPad;
            this.accentColor = accentColor;
            this.moveColor = moveColor;
            this.isMoving = isMoving;
            this.turboMode = turboMode;
            this.density = density;
            this.focused = isMoving;

            bevelPaint.setStyle(Paint.Style.STROKE);
            haloPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStyle(Paint.Style.STROKE);
        }

        void setFocused(boolean focused) {
            if (this.focused != focused) {
                this.focused = focused;
                if (focused && !isMoving && !turboMode) {
                    startSheenSweep();
                } else {
                    cancelSheen();
                }
                invalidate();
            }
        }

        private void startSheenSweep() {
            cancelSheen();
            sheenAnim = ValueAnimator.ofFloat(0f, 1f);
            sheenAnim.setDuration(320);
            sheenAnim.setInterpolator(SHEEN_INTERP);
            sheenAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    sheenProgress = (Float) animation.getAnimatedValue();
                    invalidate();
                }
            });
            sheenAnim.start();
        }

        void cancelSheen() {
            if (sheenAnim != null) {
                sheenAnim.cancel();
                sheenAnim = null;
            }
            sheenProgress = -1f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float left = haloPad;
            float top = haloPad;
            float right = w - haloPad;
            float bottom = h - haloPad;
            float tileW = right - left;
            float tileH = bottom - top;
            if (tileW <= 0 || tileH <= 0) return;

            if (w != cachedW || h != cachedH) {
                cachedW = w;
                cachedH = h;
                bevelPaint.setShader(new LinearGradient(
                        0f, top, 0f, bottom,
                        0x30FFFFFF, 0x0A000000, Shader.TileMode.CLAMP));
                cachedSheenShader = new LinearGradient(
                        left - tileW * 0.35f, top,
                        left + tileW * 0.35f, bottom,
                        new int[]{0x00FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP);
                sheenPaint.setShader(cachedSheenShader);
                sheenRect.set(left, top, right, bottom);
            }

            if (sheenProgress >= 0f && sheenProgress < 1f && cachedSheenShader != null) {
                int sc = canvas.save();
                canvas.clipRect(left, top, right, bottom);
                float cx = (-tileW * 0.4f) + (tileW * 1.8f * sheenProgress);
                sheenMatrix.setTranslate(cx, 0f);
                cachedSheenShader.setLocalMatrix(sheenMatrix);
                canvas.drawRoundRect(sheenRect, radius, radius, sheenPaint);
                canvas.restoreToCount(sc);
            }

            if (!isMoving && !focused) {
                float bevelW = Math.max(1f, 0.8f * density);
                bevelPaint.setStrokeWidth(bevelW);
                float bh = bevelW * 0.5f;
                bevelRect.set(left + bh, top + bh, right - bh, bottom - bh);
                canvas.drawRoundRect(bevelRect, Math.max(1f, radius - bh), Math.max(1f, radius - bh), bevelPaint);
            }

            if (isMoving || focused) {
                int activeCol = isMoving ? moveColor : accentColor;
                float haloStroke = 5.5f * density;
                float haloOutset = 1.8f * density;
                haloPaint.setStrokeWidth(haloStroke);
                haloPaint.setColor((activeCol & 0x00FFFFFF) | 0x34000000);
                haloRect.set(left - haloOutset, top - haloOutset, right + haloOutset, bottom + haloOutset);
                canvas.drawRoundRect(haloRect, radius + haloOutset, radius + haloOutset, haloPaint);

                float strokeW = (isMoving ? 2.8f : 2.5f) * density;
                // Subtle dark hairline just inside the bright ring keeps white focus crisp even on bright white banners
                ringPaint.setStrokeWidth(Math.max(1f, 0.9f * density));
                ringPaint.setColor(0x66000000);
                float innerInset = strokeW + (0.45f * density);
                ringRect.set(left + innerInset, top + innerInset, right - innerInset, bottom - innerInset);
                canvas.drawRoundRect(
                        ringRect,
                        Math.max(1f, radius - innerInset),
                        Math.max(1f, radius - innerInset),
                        ringPaint);

                ringPaint.setStrokeWidth(strokeW);
                ringPaint.setColor(activeCol);
                float half = strokeW * 0.5f;
                ringRect.set(left + half, top + half, right - half, bottom - half);
                canvas.drawRoundRect(
                        ringRect,
                        Math.max(1f, radius - half),
                        Math.max(1f, radius - half),
                        ringPaint);
            }
        }
    }
}
