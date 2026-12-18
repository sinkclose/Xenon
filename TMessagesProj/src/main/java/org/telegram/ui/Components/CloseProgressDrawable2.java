/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;

public class CloseProgressDrawable2 extends Drawable {

    private Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LoadingRing loadingRing = new LoadingRing();
    private final RectF rect = new RectF();
    private boolean animating;
    private int side;
    private int globalColorAlpha = 255;
    private int currentColor;

    public CloseProgressDrawable2() {
        this(2);
    }

    public CloseProgressDrawable2(float widthDp) {
        super();
        paint.setColor(0xffffffff);
        paint.setStrokeWidth(AndroidUtilities.dp(widthDp));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        side = AndroidUtilities.dp(8);
    }

    public void startAnimation() {
        animating = true;
        invalidateSelf();
    }

    public void stopAnimation() {
        animating = false;
        invalidateSelf();
    }

    public boolean isAnimating() {
        return animating;
    }

    private void setColor(int value) {
        if (currentColor != value) {
            globalColorAlpha = Color.alpha(value);
            value = ColorUtils.setAlphaComponent(value, 255);
            paint.setColor(value);
        }
    }

    public void setSide(int value) {
        side = value;
    }

    @Override
    public void draw(Canvas canvas) {
        setColor(getCurrentColor());
        int cx = getBounds().centerX(), cy = getBounds().centerY();
        paint.setAlpha(globalColorAlpha);
        if (animating) {
            rect.set(cx - side, cy - side, cx + side, cy + side);
            loadingRing.draw(canvas, rect, paint, -1);
            invalidateSelf();
        } else {
            canvas.save();
            canvas.translate(cx, cy);
            canvas.rotate(-45);
            canvas.drawLine(0, -side, 0, side, paint);
            canvas.drawLine(-side, 0, side, 0, paint);
            canvas.restore();
        }
    }

    @Override
    public void setAlpha(int alpha) {

    }

    @Override
    public void setColorFilter(ColorFilter cf) {

    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSPARENT;
    }

    @Override
    public int getIntrinsicWidth() {
        return AndroidUtilities.dp(24);
    }

    @Override
    public int getIntrinsicHeight() {
        return AndroidUtilities.dp(24);
    }

    protected int getCurrentColor() {
        return Color.WHITE;
    }
}
