package org.telegram.ui.Components.blur3;

import org.telegram.messenger.FileLog;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.animation.Interpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.core.math.MathUtils;

import org.telegram.messenger.utils.DrawableUtils;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.utils.glass.source.GlassSource;
import org.telegram.utils.glass.source.GlassSourceBitmap;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

public class BlurredBackgroundWithFadeDrawable extends Drawable implements Theme.Colorable {
    private final Paint maskFadeGradientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BlurredBackgroundDrawable drawable;

    private final Matrix matrix = new Matrix();
    private Shader shader;

    private final Matrix matrixTmp = new Matrix();

    private Shader gradientShader;
    private BitmapShader bitmapShader;
    private Shader composeShader;
    private final Matrix bitmapMatrix = new Matrix();
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap lastBitmap;

    private int fadeHeight;
    private boolean opacity;
    private boolean opaqueFade;
    private int dimAlpha = 0;
    private int dimColor = Color.BLACK;
    private BlurredBackgroundDrawable dimDrawable;
    private int dimFadeZoneTop = -1;
    private final Paint dimGradientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader dimGradientShader;
    private int dimGradientLast = -1;

    public void setDimFadeZoneTop(int height) {
        if (dimFadeZoneTop != height) {
            dimFadeZoneTop = height;
            invalidateSelf();
        }
    }

    public void setDimColor(int color) {
        if (this.dimColor != color) {
            this.dimColor = color;
            dimGradientShader = null;
        }
    }

    public void setDimDrawable(BlurredBackgroundDrawable dimDrawable) {
        if (this.dimDrawable != null) this.dimDrawable.setCallback(null);
        this.dimDrawable = dimDrawable;
        if (dimDrawable != null) dimDrawable.setCallback(callback);
        if (dimDrawable != null && !getBounds().isEmpty()) {
            dimDrawable.setBounds(getBounds());
        }
    }

    public void setOpaqueFade(boolean opaqueFade) {
        if (this.opaqueFade != opaqueFade) {
            this.opaqueFade = opaqueFade;
            // The bounds can stay identical while the mask's shape changes.
            int height = fadeHeight;
            fadeHeight = Integer.MIN_VALUE;
            dimGradientShader = null;
            setFadeHeight(height, opacity);
        }
    }

    public void setDimAlpha(int alpha) {
        this.dimAlpha = Math.max(0, Math.min(255, alpha));
    }

    private final Drawable.Callback callback = new Callback() {
        @Override
        public void invalidateDrawable(@NonNull Drawable who) {
            BlurredBackgroundWithFadeDrawable.this.invalidateSelf();
        }

        @Override
        public void scheduleDrawable(@NonNull Drawable who, @NonNull Runnable what, long when) {
            BlurredBackgroundWithFadeDrawable.this.scheduleSelf(what, when);
        }

        @Override
        public void unscheduleDrawable(@NonNull Drawable who, @NonNull Runnable what) {
            BlurredBackgroundWithFadeDrawable.this.unscheduleSelf(what);
        }
    };

    public BlurredBackgroundWithFadeDrawable(BlurredBackgroundDrawable drawable) {
        this.drawable = drawable;
        maskFadeGradientPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        bitmapPaint.setFilterBitmap(true);
        setFadeHeight(dp(40), false);
        drawable.setCallback(callback);
    }

    public void setFadeHeight(int fadeHeight, boolean opacity) {
        if (this.fadeHeight == fadeHeight && this.opacity == opacity) {
            return;
        }
        this.fadeHeight = fadeHeight;
        this.opacity = opacity;
        maskFadeGradientPaint.setShader(shader = opaqueFade ? createGradientOpaque(Color.BLACK) : createGradient(Color.BLACK, opacity));
        gradientShader = null;
        dimGradientShader = null;

        matrix.reset();
        matrix.setScale(1, fadeHeight);
        if (fadeHeight < 0) {
            matrix.postTranslate(0, -fadeHeight);
        }
        shader.setLocalMatrix(matrix);
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        super.onBoundsChange(bounds);
        drawable.setBounds(bounds);
        if (dimDrawable != null) {
            dimDrawable.setBounds(bounds);
        }
    }

    private final Paint colorStaticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int colorStaticLast;
    private boolean ignoreFastWay;
    private boolean hardEdge;

    public void setHardEdge(boolean enabled) { hardEdge = enabled; }

    public void setIgnoreFastWay(boolean ignoreFastWay) {
        this.ignoreFastWay = ignoreFastWay;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect bounds = getBounds();
        if (bounds.isEmpty() || alpha == 0) {
            return;
        }

        GlassSource source = drawable.getUnwrappedSource();
        if (hardEdge) {
            if (!(source instanceof GlassSourceColor)) {
                int save = canvas.saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, alpha);
                canvas.clipRect(bounds);
                drawable.draw(canvas);
                canvas.restoreToCount(save);
            }
            return;
        }
        if (!ignoreFastWay && source instanceof GlassSourceColor) {
            // fast way - just draw gradient

            final int color = ((GlassSourceColor) source).getColor();
            if (colorStaticLast != color ||gradientShader == null) {
                gradientShader = createGradient(color, opacity);
                colorStaticLast = color;
                colorStaticPaint.setShader(gradientShader);
            }

            int offset = 0;
            if (fadeHeight < 0) {
                offset = bounds.height() + fadeHeight;
            }

            matrixTmp.set(matrix);
            matrixTmp.postTranslate(bounds.left, bounds.top + offset);
            gradientShader.setLocalMatrix(matrixTmp);

            colorStaticPaint.setAlpha(alpha);
            canvas.drawRect(bounds, colorStaticPaint);
            return;
        }

        if (!ignoreFastWay && source instanceof GlassSourceBitmap && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // fast way - just draw gradient

            final GlassSourceBitmap s = (GlassSourceBitmap) source;
            final Bitmap bitmap = s.getBitmap();
            if (bitmap == null) {
                return;
            }

            final int color = Color.BLACK;
            boolean changed = false;
            if (colorStaticLast != color || gradientShader == null) {
                gradientShader = createGradient(color, opacity);
                colorStaticLast = color;
                changed = true;
            }

            if (bitmapShader == null || lastBitmap != bitmap) {
                lastBitmap = bitmap;
                bitmapShader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    bitmapShader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
                }
                changed = true;
            }

            if (changed || composeShader == null) {
                composeShader = new ComposeShader(bitmapShader, gradientShader, PorterDuff.Mode.DST_IN);
                bitmapPaint.setShader(composeShader);
            }

            int offset = 0;
            if (fadeHeight < 0) {
                offset = bounds.height() + fadeHeight;
            }

            matrixTmp.set(matrix);
            matrixTmp.postTranslate(bounds.left, bounds.top + offset);
            gradientShader.setLocalMatrix(matrixTmp);

            bitmapMatrix.set(s.getMatrix());
            bitmapMatrix.postTranslate(-drawable.getSourceOffsetX(), -drawable.getSourceOffsetY());
            bitmapShader.setLocalMatrix(bitmapMatrix);

            bitmapPaint.setAlpha(alpha);
            canvas.drawRect(bounds, bitmapPaint);
            return;
        }

        //if (source instanceof GlassSourceRenderNode) {
        //    return;
        //}
        final int save = canvas.saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, alpha);
        int offset = 0;
        if (fadeHeight < 0) {
            offset = bounds.height() + fadeHeight;
        }

        drawable.draw(canvas);
        canvas.translate(bounds.left, bounds.top + offset);
        canvas.drawRect(0, - offset, bounds.width(), bounds.height() - offset, maskFadeGradientPaint);
        canvas.restoreToCount(save);
        if (dimAlpha > 0) {
            final int dimOffset = dimFadeZoneTop > 0 ? dimFadeZoneTop + fadeHeight - bounds.top : offset;
            if (dimDrawable != null) {
                // Dim layer shows the wallpaper itself: global transparency comes
                // from the dimming strength slider, fade shape from the same mask.
                final int saveDim = canvas.saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, dimAlpha);
                dimDrawable.draw(canvas);
                canvas.translate(bounds.left, bounds.top + offset);
                canvas.drawRect(0, -offset, bounds.width(), bounds.height() - offset, maskFadeGradientPaint);
                canvas.restoreToCount(saveDim);
            } else {
                final int color = ColorUtils.setAlphaComponent(dimColor, dimAlpha);
                if (dimGradientShader == null || dimGradientLast != color) {
                    dimGradientLast = color;
                    dimGradientShader = opaqueFade ? createGradientOpaque(color) : createGradient(color, opacity);
                    dimGradientPaint.setShader(dimGradientShader);
                }
                matrixTmp.set(matrix);
                matrixTmp.postTranslate(bounds.left, bounds.top + dimOffset);
                dimGradientShader.setLocalMatrix(matrixTmp);
                canvas.drawRect(bounds, dimGradientPaint);
            }
        }
    }

    private int alpha = 255;

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        //
    }

    @Override
    public int getOpacity() {
        return PixelFormat.UNKNOWN;
    }

    private static LinearGradient createGradient(int color, boolean opacity) {
        final int alpha = Color.alpha(color);

        if (opacity) {
            return new LinearGradient(0, 0, 0, 1, new int[]{
                ColorUtils.setAlphaComponent(color, 0),
                ColorUtils.setAlphaComponent(color, 0x60 * alpha / 285),
                ColorUtils.setAlphaComponent(color, 0xB0 * alpha / 285),
                ColorUtils.setAlphaComponent(color, 0xE8 * alpha / 285),
            }, null, Shader.TileMode.CLAMP);
        }

        return new LinearGradient(0, 0, 0, 1, new int[]{
            ColorUtils.setAlphaComponent(color, 0),
            ColorUtils.setAlphaComponent(color, 0x60 * alpha / 255),
            ColorUtils.setAlphaComponent(color, 0xB0 * alpha / 255),
            ColorUtils.setAlphaComponent(color, 0xE8 * alpha / 255),
            ColorUtils.setAlphaComponent(color, 0xFF * alpha / 255),
        }, null, Shader.TileMode.CLAMP);
    }

    private static LinearGradient createGradientOpaque(int color) {
        final int alpha = Color.alpha(color);
        return new LinearGradient(0, 0, 0, 1, new int[]{
            ColorUtils.setAlphaComponent(color, 0),
            ColorUtils.setAlphaComponent(color, 0x60 * alpha / 255),
            ColorUtils.setAlphaComponent(color, 0xB0 * alpha / 255),
            ColorUtils.setAlphaComponent(color, 0xFF * alpha / 255),
            ColorUtils.setAlphaComponent(color, 0xFF * alpha / 255),
        }, new float[]{0f, 0.25f, 0.5f, 0.65f, 1f}, Shader.TileMode.CLAMP);
    }




    public static void fillAlphaGradientColors(
        int[] outColors,
        int baseColor,
        int alphaStart,
        int alphaEnd,
        Interpolator interpolator
    ) {
        if (outColors == null || outColors.length == 0) {
            return;
        }

        final int count = outColors.length;
        if (count == 1) {
            outColors[0] = ColorUtils.setAlphaComponent(baseColor, (alphaStart + alphaEnd) / 2);
            return;
        }

        for (int i = 0; i < count; i++) {
            final float t = (float) i / (count - 1);
            final float it = interpolator != null ? interpolator.getInterpolation(t) : t;

            final int alpha = MathUtils.clamp(lerp(alphaStart, alphaEnd, it), 0, 255);

            outColors[i] = ColorUtils.setAlphaComponent(baseColor, alpha);
        }
    }

    @Override
    public void updateColors() {
        try {
            drawable.updateColors();
            invalidateSelf();
    
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
