package com.dursun.atvlauncher;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Multi-layered flagship TV tile with diagonal studio surface, radial ambient
 * backlight behind icons, 3D parallax inner squircle icon lift, diagonal specular sheen
 * sweep, automatic bright-banner cinema glaze, and spring focus / move elevation.
 */
public class PremiumTileView extends FrameLayout {

    private static final OvershootInterpolator FOCUS_SPRING = new OvershootInterpolator(1.0f);
    public static final int MOVE_RING_DEFAULT = 0xFF7DD3FC;

    private final float density;
    private final int moveRingColor;
    private final int ambientGlowColor;
    private final boolean isMoving;

    private final StudioSurfaceDrawable surfaceDrawable;
    private final RimOverlayView rimOverlay;
    private final FrameLayout iconFrameRef;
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
        super(ctx);
        this.density = density;
        this.moveRingColor = (accentColor == Color.WHITE) ? MOVE_RING_DEFAULT : accentColor;
        this.isMoving = isMoving;

        Drawable paletteSource = (item.icon != null) ? item.icon : item.banner;
        int[] palette = ColorExtractor.getStudioPalette(item.packageName, paletteSource);
        int studioBase = palette[0];
        this.ambientGlowColor = palette[1];

        setClipChildren(false);
        setClipToPadding(false);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });

        boolean showNativeBanner = (item.banner != null && aspect == UiPreferences.ASPECT_RECT);

        FrameLayout surface = new FrameLayout(ctx);
        surface.setLayoutParams(new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.setClipToOutline(true);
        surface.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });

        this.surfaceDrawable = new StudioSurfaceDrawable(
                surfaceStyle,
                studioBase,
                ambientGlowColor,
                showNativeBanner,
                cornerRadiusPx,
                density,
                isMoving);
        surface.setBackground(surfaceDrawable);

        FrameLayout createdIconFrame = null;
        if (showNativeBanner) {
            ImageView bannerView = new ImageView(ctx);
            bannerView.setLayoutParams(new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerView.setImageDrawable(item.banner);
            surface.addView(bannerView);

            boolean overbright = ColorExtractor.isOverbrightBanner(item.packageName, item.banner);
            View vignette = new View(ctx);
            vignette.setLayoutParams(new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            vignette.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    overbright
                            ? new int[]{0x420A0E16, 0x380A0E16, 0x5C06090F}
                            : new int[]{0x0C000000, 0x00000000, 0x2C000000}));
            surface.addView(vignette);
        } else {
            Drawable displayIcon = (item.icon != null) ? item.icon : item.banner;
            if (displayIcon != null) {
                float ratio = (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT) ? 0.64f
                        : (aspect == UiPreferences.ASPECT_SQUARE ? 0.58f : 0.54f);
                int iconSize = Math.round(tileH * ratio);
                final int iconCorner = Math.round(iconSize * 0.24f);

                createdIconFrame = new FrameLayout(ctx);
                createdIconFrame.setLayoutParams(new LayoutParams(iconSize, iconSize, Gravity.CENTER));
                createdIconFrame.setElevation(Math.round(4 * density));
                createdIconFrame.setClipToOutline(true);
                createdIconFrame.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), iconCorner);
                    }
                });

                ImageView iconView = new ImageView(ctx);
                iconView.setLayoutParams(new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconView.setImageDrawable(displayIcon);
                createdIconFrame.addView(iconView);

                surface.addView(createdIconFrame);
            }
        }
        this.iconFrameRef = createdIconFrame;

        this.rimOverlay = new RimOverlayView(
                ctx, cornerRadiusPx, accentColor, moveRingColor, isMoving, density);
        this.rimOverlay.setLayoutParams(new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.addView(rimOverlay);

        addView(surface);

        if (isMoving) {
            setScaleX(1.11f);
            setScaleY(1.11f);
            applyElevation(true);
        } else {
            applyElevation(false);
        }
    }

    public int getAmbientGlowColor() {
        return ambientGlowColor;
    }

    public void setTileFocused(boolean focused) {
        if (isMoving) return;
        float targetScale = focused ? 1.08f : 1.0f;
        animate().cancel();
        animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(165)
                .setInterpolator(FOCUS_SPRING)
                .start();

        // 3D layered inner parallax lift
        if (iconFrameRef != null) {
            iconFrameRef.animate().cancel();
            iconFrameRef.animate()
                    .scaleX(focused ? 1.06f : 1.0f)
                    .scaleY(focused ? 1.06f : 1.0f)
                    .translationY(focused ? (-2f * density) : 0f)
                    .setDuration(175)
                    .setInterpolator(FOCUS_SPRING)
                    .start();
            iconFrameRef.setElevation(Math.round((focused ? 9 : 4) * density));
        }

        applyElevation(focused);
        surfaceDrawable.setFocused(focused);
        rimOverlay.setFocused(focused);
    }

    private void applyElevation(boolean lifted) {
        float elev = lifted ? (22f * density) : (4f * density);
        setElevation(elev);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int ring = isMoving ? moveRingColor : ambientGlowColor;
            setOutlineSpotShadowColor(lifted ? ColorExtractor.withAlpha(ring, 195) : 0x80000000);
            setOutlineAmbientShadowColor(lifted ? ColorExtractor.withAlpha(ring, 120) : 0x45000000);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (isMoving && moveBreathAnimator == null) {
            moveBreathAnimator = ObjectAnimator.ofPropertyValuesHolder(
                    this,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1.095f, 1.125f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.095f, 1.125f));
            moveBreathAnimator.setDuration(900);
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

    private static final class StudioSurfaceDrawable extends Drawable {

        private final int surfaceStyle;
        private final int studioBase;
        private final int glowColor;
        private final boolean isBanner;
        private final float radius;
        private final float density;
        private boolean focused;

        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rectF = new RectF();
        private final RectF shadowRect = new RectF();

        private int cachedW = -1;
        private int cachedH = -1;
        private boolean cachedFocus = false;

        StudioSurfaceDrawable(
                int surfaceStyle,
                int studioBase,
                int glowColor,
                boolean isBanner,
                int cornerRadiusPx,
                float density,
                boolean initialFocus) {
            this.surfaceStyle = surfaceStyle;
            this.studioBase = studioBase;
            this.glowColor = glowColor;
            this.isBanner = isBanner;
            this.radius = cornerRadiusPx;
            this.density = density;
            this.focused = initialFocus;
        }

        void setFocused(boolean focused) {
            if (this.focused != focused) {
                this.focused = focused;
                this.cachedW = -1;
                invalidateSelf();
            }
        }

        private void rebuildShaders(int w, int h) {
            cachedW = w;
            cachedH = h;
            cachedFocus = focused;
            rectF.set(0f, 0f, w, h);

            if (isBanner) {
                basePaint.setShader(null);
                basePaint.setColor(0xFF0E131D);
                glowPaint.setShader(null);
                shadowPaint.setShader(null);
                return;
            }

            if (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT) {
                basePaint.setShader(null);
                basePaint.setColor(focused ? 0x2EFFFFFF : 0x18FFFFFF);
                if (focused) {
                    glowPaint.setShader(new RadialGradient(
                            w * 0.5f, h * 0.48f, Math.max(w, h) * 0.58f,
                            new int[]{ColorExtractor.withAlpha(glowColor, 62), 0x00000000},
                            new float[]{0f, 1f},
                            Shader.TileMode.CLAMP));
                } else {
                    glowPaint.setShader(null);
                }
            } else if (surfaceStyle == UiPreferences.SURFACE_FROSTED_GLASS) {
                int topCol = focused ? 0xE61C2434 : 0xD4111620;
                int botCol = focused ? 0xDA0E131E : 0xC60A0E16;
                basePaint.setShader(new LinearGradient(
                        0f, 0f, w * 0.25f, h,
                        topCol, botCol, Shader.TileMode.CLAMP));
                int glowAlpha = focused ? 82 : 50;
                glowPaint.setShader(new RadialGradient(
                        w * 0.5f, h * 0.47f, Math.max(w, h) * 0.60f,
                        new int[]{
                                ColorExtractor.withAlpha(glowColor, glowAlpha),
                                ColorExtractor.withAlpha(glowColor, glowAlpha / 3),
                                0x00000000
                        },
                        new float[]{0f, 0.54f, 1f},
                        Shader.TileMode.CLAMP));
            } else {
                int topCol = focused
                        ? ColorExtractor.withAlpha(ColorExtractor.scaleColor(studioBase, 1.32f), 245)
                        : ColorExtractor.withAlpha(studioBase, 240);
                int botCol = 0xF50C1018;
                basePaint.setShader(new LinearGradient(
                        0f, 0f, w * 0.45f, h,
                        topCol, botCol, Shader.TileMode.CLAMP));

                int centerAlpha = focused ? 168 : 96;
                int midAlpha = focused ? 58 : 26;
                glowPaint.setShader(new RadialGradient(
                        w * 0.5f, h * 0.47f, Math.max(w, h) * 0.62f,
                        new int[]{
                                ColorExtractor.withAlpha(glowColor, centerAlpha),
                                ColorExtractor.withAlpha(glowColor, midAlpha),
                                0x00000000
                        },
                        new float[]{0f, 0.52f, 1f},
                        Shader.TileMode.CLAMP));
            }

            float sRadius = Math.max(12f, h * (focused ? 0.38f : 0.34f));
            float sy = (h * 0.53f) + ((focused ? 4f : 3f) * density);
            shadowPaint.setShader(new RadialGradient(
                    w * 0.5f, sy, sRadius,
                    new int[]{focused ? 0x6A000000 : 0x56000000, 0x1E000000, 0x00000000},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP));
            shadowRect.set(w * 0.5f - sRadius, sy - sRadius * 0.72f,
                    w * 0.5f + sRadius, sy + sRadius * 0.72f);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) return;
            if (w != cachedW || h != cachedH || focused != cachedFocus) {
                rebuildShaders(w, h);
            }

            canvas.drawRoundRect(rectF, radius, radius, basePaint);
            if (glowPaint.getShader() != null) {
                canvas.drawRoundRect(rectF, radius, radius, glowPaint);
            }
            if (!isBanner && shadowPaint.getShader() != null) {
                canvas.drawOval(shadowRect, shadowPaint);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Draws 1dp top glass specular catchlight, optional focus/move ring, and a diagonal sheen sweep on focus gain.
     */
    private static final class RimOverlayView extends View {

        private static final DecelerateInterpolator SHEEN_INTERP = new DecelerateInterpolator(1.4f);

        private final float radius;
        private final int accentColor;
        private final int moveColor;
        private final boolean isMoving;
        private final float density;
        private boolean focused;

        private final Paint bevelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bevelRect = new RectF();
        private final RectF ringRect = new RectF();
        private final RectF sheenRect = new RectF();

        private int cachedW = -1;
        private int cachedH = -1;
        private boolean cachedFocus = false;
        private float sheenProgress = -1f;
        private ValueAnimator sheenAnim;

        RimOverlayView(
                Context ctx,
                int cornerRadiusPx,
                int accentColor,
                int moveColor,
                boolean isMoving,
                float density) {
            super(ctx);
            this.radius = cornerRadiusPx;
            this.accentColor = accentColor;
            this.moveColor = moveColor;
            this.isMoving = isMoving;
            this.density = density;
            this.focused = isMoving;

            bevelPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStyle(Paint.Style.STROKE);
        }

        void setFocused(boolean focused) {
            if (this.focused != focused) {
                this.focused = focused;
                if (focused && !isMoving) {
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
            sheenAnim.setDuration(360);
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

            if (w != cachedW || h != cachedH || focused != cachedFocus) {
                cachedW = w;
                cachedH = h;
                cachedFocus = focused;
                bevelPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, h,
                        focused ? 0x54FFFFFF : 0x32FFFFFF,
                        0x08FFFFFF,
                        Shader.TileMode.CLAMP));
            }

            if (sheenProgress >= 0f && sheenProgress < 1f) {
                float cx = (-w * 0.4f) + (w * 1.8f * sheenProgress);
                sheenRect.set(0f, 0f, w, h);
                sheenPaint.setShader(new LinearGradient(
                        cx - w * 0.35f, 0f,
                        cx + w * 0.35f, h,
                        new int[]{0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP));
                canvas.drawRoundRect(sheenRect, radius, radius, sheenPaint);
            }

            float bevelW = Math.max(1f, 1.1f * density);
            bevelPaint.setStrokeWidth(bevelW);
            float bh = bevelW * 0.5f;
            bevelRect.set(bh, bh, w - bh, h - bh);
            canvas.drawRoundRect(bevelRect, Math.max(1f, radius - bh), Math.max(1f, radius - bh), bevelPaint);

            if (isMoving || focused) {
                float strokeW = (isMoving ? 2.6f : 2.3f) * density;
                ringPaint.setStrokeWidth(strokeW);
                ringPaint.setColor(isMoving ? moveColor : accentColor);
                float half = strokeW * 0.5f;
                ringRect.set(half, half, w - half, h - half);
                canvas.drawRoundRect(
                        ringRect,
                        Math.max(1f, radius - half),
                        Math.max(1f, radius - half),
                        ringPaint);
            }
        }
    }
}
