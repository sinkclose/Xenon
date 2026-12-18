package org.telegram.ui.Components;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

/** Canvas-only port of AndroidLiquidGlass LiquidButton's interactive layer.
 * Observes gestures without consuming them or changing layout / View animation properties.
 * Use the same instance for a surface and its contents, in their parent's coordinates.
 */
public final class LiquidTouchEffect {
    private final RectF bounds = new RectF();
    private final View host;
    private View contentView;
    private float progress, offsetX, offsetY;
    private float downX, downY;
    private int pointerId = -1;
    private long pressStartedAt, minimumPressDuration;
    private boolean releasePending;
    private final Runnable releasePress = this::finishRelease;
    private SpringAnimation press;
    private SpringAnimation returnX;
    private SpringAnimation returnY;
    private SpringAnimation glowAnimation, dissipationAnimation;
    private float glowProgress, dissipationProgress;
    private boolean glowReleased = true;
    private float glowAttackStiffness = 3947.8418f;

    public void setGlowAttackStiffness(float stiffness) {
        glowAttackStiffness = Math.max(1f, stiffness);
    }
    private org.telegram.ui.Components.blur3.GlasmioPressEffect nativeGlow;
    private Runnable onNativeGlowReady;
    private float dragStrength = 1f;
    private float pressStrength = .66f;
    private float maxExpansion = Float.POSITIVE_INFINITY;

    /** Space reserved around a surface inside its render layer, in pixels. */
    public void setMaxExpansion(float pixels) {
        maxExpansion = Math.max(0, pixels);
    }

    private final Paint heldLight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pressDamping = .5f, pressStiffness = 300f;
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path glowClip = new Path();
    private final RectF glowBounds = new RectF();
    private RadialGradient glowShader;
    private float glowX, glowY, glowRadius;
    private boolean glowSoft;
    private float scaleX = 1f, scaleY = 1f, translationX, translationY;

    public LiquidTouchEffect(View host) {
        this.host = host;
        glowPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
    }

    private void ensureSprings() {
        if (press != null) return;
        press = spring(value -> progress = value);
        press.getSpring().setDampingRatio(pressDamping).setStiffness(pressStiffness);
        returnX = spring(value -> offsetX = value);
        returnY = spring(value -> offsetY = value);
        glowAnimation = spring(value -> glowProgress = value);
        dissipationAnimation = spring(value -> dissipationProgress = value);
    }

    /** Changes drag deformation without changing press enlargement. */
    public void setDragStrength(float strength) {
        dragStrength = Math.max(0f, strength);
    }

    public void setPressStrength(float strength) {
        pressStrength = Math.max(0f, strength);
    }

    public void setPressSpring(float damping, float stiffness) {
        pressDamping = Math.max(.01f, damping);
        pressStiffness = Math.max(1f, stiffness);
        if (press != null) press.getSpring().setDampingRatio(pressDamping).setStiffness(pressStiffness);
    }

    /** Carry the tap's spring into a surface morph, including a newly revealed sibling. */
    public void pulsePress() {
        ensureSprings();
        if (pointerId != -1) return;
        downX = bounds.centerX();
        downY = bounds.centerY();
        startPress();
        releasePending = true;
        AndroidUtilities.runOnUIThread(releasePress, 180);
    }

    public float getPressProgress() { return Math.max(0f, Math.min(1f, progress)); }

    public void setContentView(View view) {
        contentView = view;
    }

    private void invalidateHost() {
        host.invalidate();
        // A shared parent effect is rendered inside this child's display list.
        if (contentView != null) contentView.invalidate();
    }

    private interface Update { void set(float value); }

    private SpringAnimation spring(Update update) {
        SpringAnimation animation = new SpringAnimation(new FloatValueHolder());
        animation.setSpring(new SpringForce(0f).setDampingRatio(0.5f).setStiffness(300f));
        animation.setMinimumVisibleChange(0.001f);
        animation.addUpdateListener((a, value, velocity) -> {
            update.set(value);
            invalidateHost();
        });
        return animation;
    }

    public void setBounds(float left, float top, float right, float bottom) {
        bounds.set(left, top, right, bottom);
    }

    public void onTouchEvent(MotionEvent event, boolean enabled) {
        onTouchEvent(event, enabled, contains(event.getX(), event.getY()));
    }

    public boolean contains(float x, float y) {
        return bounds.contains(x, y);
    }

    /** A detached avatar can share the title's layer while having its own hit area. */
    public void onTouchEvent(MotionEvent event, boolean enabled, boolean hit) {
        if (!enabled || bounds.isEmpty()) {
            reset();
            return;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!hit) {
                    return;
                }
                ensureSprings();
                returnX.cancel();
                returnY.cancel();
                offsetX = offsetY = 0f;
                downX = event.getX();
                downY = event.getY();
                pointerId = event.getPointerId(0);
                startPress();
                break;
            case MotionEvent.ACTION_MOVE:
                if (pointerId == -1) return;
                int index = event.findPointerIndex(pointerId);
                if (index < 0) {
                    release();
                    return;
                }
                offsetX = event.getX(index) - downX;
                offsetY = event.getY(index) - downY;
                invalidateHost();
                break;
            case MotionEvent.ACTION_UP:
                release(true);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                release();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == pointerId) release();
                break;
        }
    }

    @SuppressLint("RestrictedApi")
    private void startPress() {
        AndroidUtilities.cancelRunOnUIThread(releasePress);
        releasePending = false;
        minimumPressDuration = 0;
        pressStartedAt = SystemClock.uptimeMillis();
        press.cancel();
        press.setStartValue(progress).setStartVelocity(0f);
        press.animateToFinalPosition(1f);
        if (zxc.iconic.xenon.NekoConfig.ios27LiquidGlass) {
            glowReleased = false;
            glowAnimation.getSpring().setDampingRatio(1f).setStiffness(glowAttackStiffness);
            glowAnimation.animateToFinalPosition(1f);
            dissipationAnimation.cancel();
            dissipationProgress = 0f;
            dissipationAnimation.setStartValue(0f);
        }
        // Prime the spring's clock during ACTION_DOWN, before child controls handle it.
        // This only publishes the current size: no time advances and no scale jump.
        // The first scheduled frame can then integrate elapsed time instead of spending
        // a whole frame initializing the animation at the unchanged start value.
        press.doAnimationFrame(SystemClock.uptimeMillis());
    }

    /** Keep a quick send-button tap visible, without skipping the spring's initial frames. */
    public void setMinimumPressDuration(long millis) {
        if (pointerId != -1) minimumPressDuration = Math.max(0, millis);
    }

    private void finishRelease() {
        AndroidUtilities.cancelRunOnUIThread(releasePress);
        releasePending = false;
        minimumPressDuration = 0;
        press.animateToFinalPosition(0f);
        finishGlowRelease();
    }

    private void finishGlowRelease() {
        if (zxc.iconic.xenon.NekoConfig.ios27LiquidGlass && !glowReleased) {
            glowReleased = true;
            glowAnimation.getSpring().setDampingRatio(1f).setStiffness(157.91367f);
            glowAnimation.animateToFinalPosition(0f);
            dissipationAnimation.getSpring().setDampingRatio(1f).setStiffness(157.91367f);
            dissipationAnimation.animateToFinalPosition(1f);
        }
    }

    private void release() {
        release(false);
    }

    private void release(boolean completeTap) {
        if (pointerId == -1) {
            if (!completeTap && releasePending) finishRelease();
            return;
        }
        pointerId = -1;
        // The original deformation can hold a quick tap; the retained Glasmio glow
        // still starts dissipating at pointer-up, independently of that hold.
        finishGlowRelease();
        long remaining = completeTap ? minimumPressDuration - (SystemClock.uptimeMillis() - pressStartedAt) : 0;
        if (remaining > 0) {
            releasePending = true;
            AndroidUtilities.runOnUIThread(releasePress, remaining);
        } else {
            finishRelease();
        }
        returnX.setStartValue(offsetX).animateToFinalPosition(0f);
        returnY.setStartValue(offsetY).animateToFinalPosition(0f);
    }

    private void updateTransform() {
        scaleX = scaleY = 1f;
        translationX = translationY = 0f;
        if (bounds.isEmpty() || (progress == 0f && offsetX == 0f && offsetY == 0f)) return;
        float width = bounds.width(), height = bounds.height();
        // Match the channel's two 44dp buttons with a shared 6dp hit margin.
        // Transfer edge travel in pixels so narrow buttons and wide fields stretch equally.
        float min = AndroidUtilities.dp(56), max = min + AndroidUtilities.dp(44);
        float dragScale = AndroidUtilities.dpf2(4f) / min;
        float scale = 1f + dragScale * pressStrength * progress;
        double angle = Math.atan2(offsetY, offsetX);
        float stretchX = .70f * dragScale * dragStrength * (float) Math.abs(Math.cos(angle) * offsetX / max) * max / width;
        float stretchY = .70f * dragScale * dragStrength * (float) Math.abs(Math.sin(angle) * offsetY / max) * min / max * min / height;
        scaleX = scale + stretchX;
        scaleY = scale + stretchY;
        // Keep the trailing edge anchored while stretching toward the finger.
        translationX = min * .12f * (float) Math.tanh(.25f * dragStrength * offsetX / min)
                + Math.signum(offsetX) * stretchX * width * .5f + (1f - scaleX) * bounds.centerX();
        translationY = min * .12f * (float) Math.tanh(.25f * dragStrength * offsetY / min)
                + Math.signum(offsetY) * stretchY * height * .5f + (1f - scaleY) * bounds.centerY();
        if (maxExpansion != Float.POSITIVE_INFINITY) {
            // Limit each edge independently so long scrubs cannot clip a wide surface.
            float left = Math.max(-maxExpansion, (scaleX - 1f) * bounds.left + translationX);
            float right = Math.min(maxExpansion, (scaleX - 1f) * bounds.right + translationX);
            float top = Math.max(-maxExpansion, (scaleY - 1f) * bounds.top + translationY);
            float bottom = Math.min(maxExpansion, (scaleY - 1f) * bounds.bottom + translationY);
            scaleX = 1f + (right - left) / width;
            scaleY = 1f + (bottom - top) / height;
            translationX = left - (scaleX - 1f) * bounds.left;
            translationY = top - (scaleY - 1f) * bounds.top;
        }
    }

    /** origin is the drawable's origin in the effect's coordinates (negative for a parent drawable). */
    public static boolean updateBackground(BlurredBackgroundDrawable drawable, LiquidTouchEffect effect, float originX, float originY) {
        return updateBackground(drawable, effect, originX, originY, 1f, 1f, 0f, 0f);
    }

    public static boolean updateBackground(BlurredBackgroundDrawable drawable, LiquidTouchEffect effect, float originX, float originY,
                                           float scaleX, float scaleY, float translationX, float translationY) {
        if (drawable == null) return false;
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (effect != null && zxc.iconic.xenon.NekoConfig.ios27LiquidGlass) {
                drawable.setIos27Press(effect.glowProgress, effect.dissipationProgress,
                        effect.downX + effect.offsetX - originX, effect.downY + effect.offsetY - originY,
                        effect.bounds.left - originX, effect.bounds.top - originY,
                        effect.bounds.right - originX, effect.bounds.bottom - originY);
            } else drawable.setIos27Press(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f);
        }
        if (effect == null) return drawable.setSourceTransform(scaleX, scaleY, translationX, translationY);
        effect.updateTransform();
        return drawable.setSourceTransform(scaleX * effect.scaleX, scaleY * effect.scaleY,
                translationX + scaleX * (effect.translationX + (effect.scaleX - 1f) * originX),
                translationY + scaleY * (effect.translationY + (effect.scaleY - 1f) * originY));
    }

    /** Returns a save count to restore, or -1 when the layer is at rest. */
    public int begin(Canvas canvas) {
        updateTransform();
        if (scaleX == 1f && scaleY == 1f && translationX == 0f && translationY == 0f) return -1;
        int save = canvas.save();
        canvas.translate(translationX, translationY);
        canvas.scale(scaleX, scaleY);
        return save;
    }

    /** Current surface geometry in host coordinates, without coupling sibling springs. */
    public void mapBounds(RectF source, RectF destination) {
        updateTransform();
        destination.set(source.left * scaleX + translationX, source.top * scaleY + translationY,
                source.right * scaleX + translationX, source.bottom * scaleY + translationY);
    }

    /** Touch light in the same transformed host coordinates as the optical surface. */
    public void writeGlow(float[] values, int offset, float originX, float originY) {
        if (progress <= 0f || bounds.isEmpty()) return;
        updateTransform();
        float x = Math.max(bounds.left, Math.min(bounds.right, downX + offsetX));
        float y = Math.max(bounds.top, Math.min(bounds.bottom, downY + offsetY));
        values[offset] = x * scaleX + translationX - originX;
        values[offset + 1] = y * scaleY + translationY - originY;
        values[offset + 2] = Math.max(1f, Math.min(bounds.width(), bounds.height())
                * (zxc.iconic.xenon.NekoConfig.ios27LiquidGlass ? 3f : 1.5f) * Math.min(scaleX, scaleY));
        values[offset + 3] = bounds.isEmpty() ? 0f : Math.max(0f, Math.min(1f, progress));
    }

    public void writeIos27Glow(float[] values, int offset, float originX, float originY) {
        if (glowProgress <= 0f || bounds.isEmpty()) return;
        updateTransform();
        float x = Math.max(bounds.left, Math.min(bounds.right, downX + offsetX));
        float y = Math.max(bounds.top, Math.min(bounds.bottom, downY + offsetY));
        values[offset] = x * scaleX + translationX - originX;
        values[offset + 1] = y * scaleY + translationY - originY;
        values[offset + 2] = Math.max(0f, Math.min(1f, glowProgress));
        values[offset + 3] = Math.max(0f, Math.min(1f, dissipationProgress));
    }

    /** Apply a parent-coordinate effect while drawing inside one of its children. */
    public int beginInChild(Canvas canvas, float childX, float childY) {
        int save = canvas.save();
        canvas.translate(-childX, -childY);
        if (begin(canvas) == -1) {
            canvas.restoreToCount(save);
            return -1;
        }
        canvas.translate(childX, childY);
        return save;
    }

    /** Transform a child's complete render node, including its clipping bounds. */
    public int beginInParent(Canvas canvas, float childX, float childY) {
        return beginInChild(canvas, -childX, -childY);
    }

    /** Additive 8% surface light and 15% touch halo, matching InteractiveHighlight. */
    public void drawHighlight(Canvas canvas, float cornerRadius) {
        drawHighlight(canvas, cornerRadius, 0f);
    }

    public void drawHeldLight(Canvas canvas, float cornerRadius, float inset) {
        if (progress > 0f && !bounds.isEmpty()) {
            heldLight.setColor(0x00ffffff);
            heldLight.setAlpha(Math.round(16 * Math.min(1f, progress)));
            canvas.drawRoundRect(bounds.left + inset, bounds.top + inset, bounds.right - inset,
                    bounds.bottom - inset, cornerRadius, cornerRadius, heldLight);
        }
    }

    public void drawHighlight(Canvas canvas, float cornerRadius, float inset) {
        drawHeldLight(canvas, cornerRadius, inset);
        if (zxc.iconic.xenon.NekoConfig.ios27LiquidGlass
                && org.telegram.messenger.SharedConfig.chatBlurEnabled()
                && org.telegram.messenger.LiteMode.isEnabled(org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS)) {
            if (android.os.Build.VERSION.SDK_INT >= 36 && glowProgress > 0f) {
                if (nativeGlow == null) {
                    if (onNativeGlowReady == null) onNativeGlowReady = this::invalidateHost;
                    nativeGlow = org.telegram.ui.Components.blur3.GlassShaderCache.acquireIos27PressOverlay(onNativeGlowReady);
                    if (nativeGlow == null) return;
                }
                glowBounds.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset);
                if (glowBounds.isEmpty()) return;
                glowClip.rewind();
                glowClip.addRoundRect(glowBounds, cornerRadius, cornerRadius, Path.Direction.CW);
                int save = canvas.save(); canvas.clipPath(glowClip);
                nativeGlow.draw(canvas, glowBounds, downX + offsetX, downY + offsetY, glowProgress, dissipationProgress);
                canvas.restoreToCount(save);
            }
            return;
        }
        if (bounds.isEmpty() || progress <= 0f) return;
        glowBounds.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset);
        if (glowBounds.isEmpty()) return;
        float p = Math.min(1f, progress);
        final boolean soft = zxc.iconic.xenon.NekoConfig.ios27LiquidGlass;
        glowClip.rewind();
        glowClip.addRoundRect(glowBounds, cornerRadius, cornerRadius, Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(glowClip);
        glowPaint.setShader(null);
        glowPaint.setColor(0xffffffff);
        glowPaint.setAlpha(Math.round(255f * (soft ? 0f : 0.08f) * p));
        canvas.drawRect(glowBounds, glowPaint);
        float x = Math.max(glowBounds.left, Math.min(glowBounds.right, downX + offsetX));
        float y = Math.max(glowBounds.top, Math.min(glowBounds.bottom, downY + offsetY));
        float radius = Math.min(glowBounds.width(), glowBounds.height()) * (soft ? 3f : 1.5f);
        if (glowShader == null || glowX != x || glowY != y || glowRadius != radius || glowSoft != soft) {
            // Samples of the reference smoothstep(radius, radius * .5, distance).
            glowShader = new RadialGradient(x, y, radius,
                    soft ? new int[]{0xffffffff, 0xc7ffffff, 0x66ffffff, 0x21ffffff, 0x06ffffff, 0x00ffffff}
                            : new int[]{0xffffffff, 0xffffffff, 0xd7ffffff, 0x80ffffff, 0x28ffffff, 0x00ffffff},
                    soft ? new float[]{0f, .2f, .4f, .6f, .8f, 1f}
                            : new float[]{0f, .5f, .625f, .75f, .875f, 1f}, Shader.TileMode.CLAMP);
            glowX = x;
            glowY = y;
            glowRadius = radius;
            glowSoft = soft;
        }
        glowPaint.setShader(glowShader);
        glowPaint.setAlpha(Math.round(255f * (soft ? 0.025f : 0.15f) * p));
        canvas.drawRect(glowBounds, glowPaint);
        canvas.restoreToCount(save);
    }

    public void reset() {
        AndroidUtilities.cancelRunOnUIThread(releasePress);
        releasePending = false;
        minimumPressDuration = 0;
        if (press != null) {
            press.cancel();
            returnX.cancel();
            returnY.cancel();
            press.setStartValue(0f);
            glowAnimation.cancel(); dissipationAnimation.cancel();
            glowAnimation.setStartValue(0f); dissipationAnimation.setStartValue(0f);
        }
        boolean changed = progress != 0f || offsetX != 0f || offsetY != 0f || glowProgress != 0f;
        pointerId = -1;
        progress = offsetX = offsetY = 0f;
        glowProgress = dissipationProgress = 0f;
        glowReleased = true;
        if (changed) invalidateHost();
    }
}
