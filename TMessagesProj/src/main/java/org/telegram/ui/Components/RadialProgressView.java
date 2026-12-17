/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Keep;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;
import zxc.iconic.xenon.NekoConfig;

public class RadialProgressView extends View implements Theme.Colorable {

    private long lastUpdateTime;
    private float radOffset = -90;
    private float currentCircleLength;
    private boolean risingCircleLength;
    private float currentProgressTime;
    private RectF cicleRect = new RectF();
    private boolean useSelfAlpha;
    private float drawingCircleLenght;

    private int progressColor;

    private DecelerateInterpolator decelerateInterpolator;
    private AccelerateInterpolator accelerateInterpolator;
    private Paint progressPaint;
    private static final float rotationTime = 2000;
    private static final float risingTime = 500;
    private int size;

    private float currentProgress;
    private float progressAnimationStart;
    private int progressTime;
    private float animatedProgress;
    private boolean toCircle;
    private float toCircleProgress;

    private boolean noProgress = true;
    private boolean rotationEnabled = true;
    private long kickPhaseStartTime;
    private long lastAnimationNewTime;
    private final Theme.ResourcesProvider resourcesProvider;

    private final WavyProgressPath wavyProgressPath = new WavyProgressPath();
    private float wavePhaseAngle;
    private float wavyAmplitudeSmooth = 1f;
    private float bgThicknessScale;

    public RadialProgressView(Context context) {
        this(context, null);
    }

    public RadialProgressView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;

        size = AndroidUtilities.dp(40);

        progressColor = getThemedColor(Theme.key_progressCircle);
        decelerateInterpolator = new DecelerateInterpolator();
        accelerateInterpolator = new AccelerateInterpolator();
        progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setStrokeWidth(AndroidUtilities.dp(3));
        progressPaint.setColor(progressColor);
        themedProgressColor = progressColor;
    }

    // the key progressColor came from (Theme.key_progressCircle by default, see setProgressColorKey), and the color it gave
    private int progressColorKey = Theme.key_progressCircle;
    private int themedProgressColor;

    /** same as setProgressColor(getThemedColor(key)), but follows theme changes */
    public void setProgressColorKey(int key) {
        progressColorKey = key;
        setProgressColor(getThemedColor(key));
        themedProgressColor = progressColor;
    }

    @Override
    public void updateColors() {
        try {
            if (progressPaint == null || progressColor != themedProgressColor) {
                return; // custom color set by the caller
            }
            final int color = getThemedColor(progressColorKey);
            themedProgressColor = color;
            if (color != progressColor) {
                final int alpha = progressPaint.getAlpha();
                setProgressColor(color);
                themedProgressColor = color;
                if (useSelfAlpha) {
                    progressPaint.setAlpha(alpha);
                }
                invalidate();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(progressColorKey);
    }

    public void setUseSelfAlpha(boolean value) {
        useSelfAlpha = value;
    }

    @Keep
    @Override
    public void setAlpha(float alpha) {
        super.setAlpha(alpha);
        if (useSelfAlpha) {
            Drawable background = getBackground();
            int a = (int) (alpha * 255);
            if (background != null) {
                background.setAlpha(a);
            }
            progressPaint.setAlpha(a);
        }
    }

    public void setNoProgress(boolean value) {
        noProgress = value;
    }

    public void setRotationEnabled(boolean enabled) {
        rotationEnabled = enabled;
    }

    public void setRadOffset(float offset) {
        radOffset = offset;
    }

    public void setProgressImmediately(float value) {
        currentProgress = value;
        animatedProgress = value;
        progressAnimationStart = value;
        progressTime = 0;
    }

    public void setProgress(float value) {
        currentProgress = value;
        if (animatedProgress > value) {
            animatedProgress = value;
        }
        progressAnimationStart = animatedProgress;
        progressTime = 0;
    }

    public void sync(RadialProgressView from) {
        lastUpdateTime = from.lastUpdateTime;
        radOffset = from.radOffset;
        toCircle = from.toCircle;
        toCircleProgress = from.toCircleProgress;
        noProgress = from.noProgress;
        currentCircleLength = from.currentCircleLength;
        drawingCircleLenght = from.drawingCircleLenght;
        currentProgressTime = from.currentProgressTime;
        currentProgress = from.currentProgress;
        progressTime = from.progressTime;
        animatedProgress = from.animatedProgress;
        risingCircleLength = from.risingCircleLength;
        progressAnimationStart = from.progressAnimationStart;
        updateAnimation(17 * 5);
    }

    private void updateAnimation() {
        long newTime = System.currentTimeMillis();
        lastAnimationNewTime = newTime;
        long dt = newTime - lastUpdateTime;
        if (dt > 17) {
            dt = 17;
        }
        lastUpdateTime = newTime;
        updateAnimation(dt);
    }

    private void updateAnimation(long dt) {
        if (!NekoConfig.wavyEnabled) {
            radOffset += 360 * dt / rotationTime;
            int count = (int) (radOffset / 360);
            radOffset -= count * 360;

            if (toCircle && toCircleProgress != 1f) {
                toCircleProgress += 16 / 220f;
                if (toCircleProgress > 1f) {
                    toCircleProgress = 1f;
                }
            } else if (!toCircle && toCircleProgress != 0f) {
                toCircleProgress -= 16 / 400f;
                if (toCircleProgress < 0) {
                    toCircleProgress = 0f;
                }
            }

            if (noProgress) {
                if (toCircleProgress == 0) {
                    currentProgressTime += dt;
                    if (currentProgressTime >= risingTime) {
                        currentProgressTime = risingTime;
                    }
                    if (risingCircleLength) {
                        currentCircleLength = 4 + 266 * accelerateInterpolator.getInterpolation(currentProgressTime / risingTime);
                    } else {
                        currentCircleLength = 4 - 270 * (1.0f - decelerateInterpolator.getInterpolation(currentProgressTime / risingTime));
                    }

                    if (currentProgressTime == risingTime) {
                        if (risingCircleLength) {
                            radOffset += 270;
                            currentCircleLength = -266;
                        }
                        risingCircleLength = !risingCircleLength;
                        currentProgressTime = 0;
                    }
                } else {
                    if (risingCircleLength) {
                        float old = currentCircleLength;
                        currentCircleLength = 4 + 266 * accelerateInterpolator.getInterpolation(currentProgressTime / risingTime);
                        currentCircleLength += 360 * toCircleProgress;
                        float dx = old - currentCircleLength;
                        if (dx > 0) {
                            radOffset += old - currentCircleLength;
                        }
                    } else {
                        float old = currentCircleLength;
                        currentCircleLength = 4 - 270 * (1.0f - decelerateInterpolator.getInterpolation(currentProgressTime / risingTime));
                        currentCircleLength -= 364 * toCircleProgress;
                        float dx = old - currentCircleLength;
                        if (dx > 0) {
                            radOffset += old - currentCircleLength;
                        }
                    }
                }
            } else {
                float progressDiff = currentProgress - progressAnimationStart;
                if (progressDiff > 0) {
                    progressTime += dt;
                    if (progressTime >= 200.0f) {
                        animatedProgress = progressAnimationStart = currentProgress;
                        progressTime = 0;
                    } else {
                        animatedProgress = progressAnimationStart + progressDiff * AndroidUtilities.decelerateInterpolator.getInterpolation(progressTime / 200.0f);
                    }
                }
                currentCircleLength = Math.max(4, 360 * animatedProgress);
            }
            invalidate();
            return;
        }
        if (rotationEnabled) {
            if (noProgress) {
                long kickElapsed = lastAnimationNewTime - kickPhaseStartTime;
                if (kickElapsed < 300) {
                    radOffset += 360 * dt / 500f;
                } else {
                    radOffset += 360 * dt / rotationTime;
                }
                if (kickElapsed > 1000) {
                    kickPhaseStartTime = lastAnimationNewTime + 200;
                }
            } else {
                radOffset += 360 * dt / rotationTime;
            }
            int count = (int) (radOffset / 360);
            radOffset -= count * 360;
        }

        wavePhaseAngle += (dt * 50.0f) / 1000f;
        wavePhaseAngle %= 360f;

        float targetScale;
        if (noProgress) {
            targetScale = 0f;
        } else {
            float absArc = Math.abs(currentCircleLength);
            targetScale = (absArc > 0.85f * 360) ? 0f : 1f;
        }
        wavyAmplitudeSmooth += (targetScale - wavyAmplitudeSmooth) * Math.min(1f, dt / 80f);

        if (toCircle && toCircleProgress != 1f) {
            toCircleProgress += 16 / 220f;
            if (toCircleProgress > 1f) {
                toCircleProgress = 1f;
            }
        } else if (!toCircle && toCircleProgress != 0f) {
            toCircleProgress -= 16 / 400f;
            if (toCircleProgress < 0) {
                toCircleProgress = 0f;
            }
        }

        if (noProgress) {
            if (toCircleProgress == 0) {
                currentProgressTime += dt;
                if (currentProgressTime >= risingTime) {
                    currentProgressTime = risingTime;
                }
                if (risingCircleLength) {
                    currentCircleLength = 4 + 266 * accelerateInterpolator.getInterpolation(currentProgressTime / risingTime);
                } else {
                    currentCircleLength = 4 + 266 * (1.0f - decelerateInterpolator.getInterpolation(currentProgressTime / risingTime));
                }

                if (currentProgressTime == risingTime) {
                    risingCircleLength = !risingCircleLength;
                    currentProgressTime = 0;
                }
            } else {
                if (risingCircleLength) {
                    currentCircleLength = 4 + 266 * accelerateInterpolator.getInterpolation(currentProgressTime / risingTime);
                } else {
                    currentCircleLength = 4 + 266 * (1.0f - decelerateInterpolator.getInterpolation(currentProgressTime / risingTime));
                }
                currentCircleLength += (360 - currentCircleLength) * toCircleProgress;
            }
        } else {
            float progressDiff = currentProgress - progressAnimationStart;
            if (progressDiff > 0) {
                progressTime += dt;
                if (progressTime >= 200.0f) {
                    animatedProgress = progressAnimationStart = currentProgress;
                    progressTime = 0;
                } else {
                    animatedProgress = progressAnimationStart + progressDiff * AndroidUtilities.decelerateInterpolator.getInterpolation(progressTime / 200.0f);
                }
            }
            currentCircleLength = Math.max(4, 360 * animatedProgress);
        }
        invalidate();
    }

    public void setSize(int value) {
        size = value;
        invalidate();
    }

    public void setStrokeWidth(float value) {
        progressPaint.setStrokeWidth(AndroidUtilities.dp(value));
    }

    public void setProgressColor(int color) {
        progressColor = color;
        progressPaint.setColor(progressColor);
    }

    public void toCircle(boolean toCircle, boolean animated) {
        this.toCircle = toCircle;
        if (!animated) {
            toCircleProgress = toCircle ? 1f : 0f;
        }
    }

    private final LoadingRing ring = new LoadingRing();

    private boolean drawIndicator(Canvas canvas, float cx, float cy) {
        // Preserve the explicit morph to a closed circle and manually positioned static arcs.
        if (toCircle || toCircleProgress > 0 || !rotationEnabled) return false;
        float radius = (size - progressPaint.getStrokeWidth()) / 2f;
        cicleRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        ring.draw(canvas, cicleRect, progressPaint, noProgress ? -1 : animatedProgress);
        updateAnimation();
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (drawIndicator(canvas, getMeasuredWidth() / 2f, getMeasuredHeight() / 2f)) return;
        if (!NekoConfig.wavyEnabled) {
            int x = (getMeasuredWidth() - size) / 2;
            int y = (getMeasuredHeight() - size) / 2;
            cicleRect.set(x, y, x + size, y + size);
            cicleRect.inset(AndroidUtilities.dp(1f), AndroidUtilities.dp(1f));
            canvas.drawArc(cicleRect, radOffset, drawingCircleLenght = currentCircleLength, false, progressPaint);
            updateAnimation();
            return;
        }
        int x = (getMeasuredWidth() - size) / 2;
        int y = (getMeasuredHeight() - size) / 2;
        cicleRect.set(x, y, x + size, y + size);
        float inset = AndroidUtilities.dp(1f);
        RectF insetOval = new RectF(cicleRect);
        insetOval.inset(inset, inset);
        float absSweep = Math.abs(drawingCircleLenght = currentCircleLength);
        if (absSweep < 360) {
            int alpha = progressPaint.getAlpha();
            progressPaint.setAlpha(alpha * 40 / 100);
            float saveWidth = progressPaint.getStrokeWidth();
            progressPaint.setStrokeWidth(saveWidth * bgThicknessScale);
            float gap = 16;
            float dir = currentCircleLength >= 0 ? 1 : -1;
            float bgSweep = 360 - absSweep - 2 * gap;
            if (bgSweep > 0) {
                canvas.drawArc(insetOval, radOffset + currentCircleLength + dir * gap, dir * bgSweep, false, progressPaint);
            }
            progressPaint.setStrokeWidth(saveWidth);
            progressPaint.setAlpha(alpha);
        }
        drawWavyArc(canvas, insetOval, radOffset, currentCircleLength, progressPaint);
        updateAnimation();
    }

    public void draw(Canvas canvas, float cx, float cy) {
        if (drawIndicator(canvas, cx, cy)) return;
        if (!NekoConfig.wavyEnabled) {
            cicleRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy +  size / 2f);
            cicleRect.inset(AndroidUtilities.dp(1f), AndroidUtilities.dp(1f));
            canvas.drawArc(cicleRect, radOffset, drawingCircleLenght = currentCircleLength, false, progressPaint);
            updateAnimation();
            return;
        }
        cicleRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy +  size / 2f);
        float inset = AndroidUtilities.dp(1f);
        RectF insetOval = new RectF(cicleRect);
        insetOval.inset(inset, inset);
        float absSweep = Math.abs(drawingCircleLenght = currentCircleLength);
        if (absSweep < 360) {
            int alpha = progressPaint.getAlpha();
            progressPaint.setAlpha(alpha * 40 / 100);
            float saveWidth = progressPaint.getStrokeWidth();
            progressPaint.setStrokeWidth(saveWidth * bgThicknessScale);
            float gap = 16;
            float dir = currentCircleLength >= 0 ? 1 : -1;
            float bgSweep = 360 - absSweep - 2 * gap;
            if (bgSweep > 0) {
                canvas.drawArc(insetOval, radOffset + currentCircleLength + dir * gap, dir * bgSweep, false, progressPaint);
            }
            progressPaint.setStrokeWidth(saveWidth);
            progressPaint.setAlpha(alpha);
        }
        drawWavyArc(canvas, insetOval, radOffset, currentCircleLength, progressPaint);
        updateAnimation();
    }

    public boolean isCircle() {
        return Math.abs(drawingCircleLenght) >= 360;
    }

    private void drawWavyArc(Canvas canvas, RectF oval, float startAngle, float sweepAngle, Paint paint) {
        wavyProgressPath.draw(canvas, oval, startAngle, sweepAngle, wavePhaseAngle,
                wavyAmplitudeSmooth, paint);
    }

    private int getThemedColor(int key) {
        return Theme.getColor(key, resourcesProvider);
    }
}
