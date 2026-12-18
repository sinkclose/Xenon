package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

import zxc.iconic.xenon.NekoConfig;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared selection lens. The strip retains ownership of paging, scrolling and reordering. */
final class SegmentLens {
    interface Content { void draw(Canvas canvas); }
    private final View host;
    private final RectF target = new RectF(), bounds = new RectF();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private boolean down, sliding, pressed, scrollable, cancelled;
    private long pulseEnd, pressStart;
    private final ControlLensMotion.Axis horizontal = new ControlLensMotion.Axis();
    private final ControlLensMotion.Axis extent = new ControlLensMotion.Axis();
    boolean isLifted() { return lift > .001f || pressed && down && !scrollable; }
    private int activeColor, inactiveColor;
    void colors(int active, int inactive) { activeColor = active; inactiveColor = inactive; }
    private float startY, grabbedCenter;
    private final int slop;
    private float center, width;
    private boolean initialized;
    private final org.telegram.ui.Components.blur3.drawable.GlassRimRenderer flatEdge = new org.telegram.ui.Components.blur3.drawable.GlassRimRenderer();
    private final ControlLensMotion motion = new ControlLensMotion();
    private float lift, velocity, finger, start, shift;
    private long frame;
    private Capture capture;

    SegmentLens(View host) {
        this.host = host;
        slop = android.view.ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
    }

    interface Pick { void choose(float x); }
    interface Dispatch { boolean send(MotionEvent event); }

    private android.view.ViewGroup items;
    boolean dispatch(MotionEvent event, android.view.ViewGroup items, boolean canSlide, Pick pick, Dispatch children) {
        this.items = items;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            sliding = false;
            scrollable = !canSlide;
        }
        boolean wasSliding = sliding;
        if ((wasSliding || canSlide) && slide(event, pick)) {
            if (!wasSliding) {
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                try { children.send(cancel); } finally { cancel.recycle(); }
            }
            return true;
        }
        touch(event);
        boolean handled = children.send(event);
        if (down && !scrollable && event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // Keep the selected capsule until UP/CANCEL even outside the strip.
            host.getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }
        return handled;
    }

    // Only take a horizontal drag starting on the current capsule. A scrollable
    // strip keeps its native pan, long press and reorder gestures.
    boolean slide(MotionEvent event, Pick pick) {
        if (!NekoConfig.iosSegments || pick == null) return false;
        int action = event.getActionMasked();
        if (down && !sliding && action == MotionEvent.ACTION_MOVE && Math.abs(event.getX() - start) > slop) {
            sliding = true;
            host.getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (!sliding) return false;
        finger = event.getX();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            down = pressed = sliding = false;
            if (action == MotionEvent.ACTION_UP) {
                pulseEnd = pressStart + 220;
                pick.choose(grabbedCenter + finger - start);
            }
        }
        host.invalidate();
        return true;
    }

    static void clickNearest(android.view.ViewGroup items, float x) {
        View nearest = null;
        float distance = Float.MAX_VALUE;
        for (int j = 0; j < items.getChildCount(); j++) {
            View item = items.getChildAt(j);
            if (item.getVisibility() != View.VISIBLE || !item.isEnabled()) continue;
            float dx = Math.abs(item.getX() + item.getWidth() * .5f - x);
            if (dx < distance) {
                distance = dx;
                nearest = item;
            }
        }
        if (nearest != null) nearest.performClick();
    }

    void touch(MotionEvent event) {
        if (!NekoConfig.iosSegments) return;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sliding = false;
                startY = event.getY();
                start = finger = event.getX();
                pressed = true;
                pressStart = event.getEventTime();
                cancelled = false;
                pulseEnd = 0;
                grabbedCenter = initialized ? center : target.centerX();
                down = target.contains(start + host.getScrollX(), event.getY());
                break;
            case MotionEvent.ACTION_MOVE:
                finger = event.getX();
                if ((scrollable || !down) && (Math.abs(event.getY() - startY) > slop
                        || Math.abs(finger - start) > slop)) {
                    cancelled = true;
                    pressed = down = false;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                if (!cancelled && event.getActionMasked() == MotionEvent.ACTION_UP && pressed) {
                    // Glasmio starts non-tracking taps when the gesture resolves.
                    if (scrollable || !down) pressStart = event.getEventTime();
                    pulseEnd = pressStart + 220;
                }
                pressed = down = false;
                break;
        }
        host.invalidate();
    }

    static int materialColor(boolean active) {
        int base = Theme.getColor(Theme.key_windowBackgroundWhite);
        return androidx.core.graphics.ColorUtils.blendARGB(base, Theme.getColor(Theme.key_glass_defaultIcon), active ? .22f : .07f);
    }

    static void material(Canvas canvas, float left, float top, float right, float bottom, int index, int count, boolean active) {
        int saved = canvas.save();
        canvas.translate(left, top);
        zxc.iconic.xenon.helpers.Md3FilterTabsHelper.drawTabBackground(canvas, Math.round(right - left),
                Math.round(bottom - top), index, count, dp(active ? 18 : 6), materialColor(active), null);
        canvas.restoreToCount(saved);
    }

    void select(float left, float top, float right, float bottom) {
        target.set(left, top, right, bottom);
    }

    // Glasmio small lens, critically damped with stiffness 631.65468.
    static float spring(float offset, float speed, float dt) {
        return (offset + (speed + 25.13274f * offset) * dt) * (float) Math.exp(-25.13274f * dt);
    }

    void draw(Canvas canvas, Content content) {
        if (!NekoConfig.iosSegments) {
            initialized = down = sliding = pressed = false;
            pulseEnd = 0;
            lift = velocity = 0;
            content.draw(canvas);
            return;
        }
        long now = android.os.SystemClock.uptimeMillis();
        float dt = Math.min(.1f, Math.max(0, now - Math.max(frame, pressStart)) * .001f);
        frame = now;
        boolean settling = pulseEnd > 0 && initialized && !target.isEmpty()
                && Math.abs(center - target.centerX()) > dp(8);
        if (!settling && now >= pulseEnd) pulseEnd = 0;
        float goal = (pressed && down && !scrollable) || now < pulseEnd || settling ? 1f : 0f;
        if (now < pulseEnd || settling) host.postInvalidateOnAnimation();
        float offset = lift - goal;
        lift = goal + spring(offset, velocity, dt);
        velocity = (velocity - 25.13274f * (velocity + 25.13274f * offset) * dt) * (float) Math.exp(-25.13274f * dt);
        if (Math.abs(lift - goal) < .001f && Math.abs(velocity) < .025f) {
            lift = goal;
            velocity = 0;
        } else host.postInvalidateOnAnimation();
        shift = down ? finger - start : 0f;
        boolean tracking = sliding || down && !scrollable;
        if (!tracking) shift = 0;
        boolean captureContent = Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated();
        boolean liquid = captureContent && Build.VERSION.SDK_INT >= 33
                && SharedConfig.chatBlurEnabled() && LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
        // PagerSlidingTabStrip sets its target in onDraw, before dispatchDraw.
        if (!(host instanceof PagerSlidingTabStrip)) target.setEmpty();
        if (captureContent) {
            if (capture == null) capture = new Capture();
            capture.record(content);
        } else content.draw(canvas);
        if (!target.isEmpty()) {
            float desired = tracking ? grabbedCenter + shift : target.centerX();
            float desiredWidth = target.width();
            if (tracking && items != null) {
                float origin = items.getX() - items.getScrollX();
                float left = -Float.MAX_VALUE, right = Float.MAX_VALUE;
                float lw = 0, rw = 0;
                for (int i = 0; i < items.getChildCount(); i++) {
                    View item = items.getChildAt(i);
                    if (item.getVisibility() != View.VISIBLE || item.getWidth() == 0) continue;
                    float x = origin + item.getX() + item.getWidth() * .5f;
                    if (x <= desired && x > left) { left = x; lw = item.getWidth(); }
                    if (x >= desired && x < right) { right = x; rw = item.getWidth(); }
                }
                if (lw > 0 || rw > 0) {
                    if (lw == 0) { desired = right; lw = rw; }
                    if (rw == 0) { desired = left; rw = lw; }
                    float ratio = lw == rw ? 0 : (desired - left) / (right - left);
                    desiredWidth = Math.max(target.height(), lw + (rw - lw) * ratio - dp(host instanceof ScrollSlidingTextTabStrip ? 4 : 8));
                }
            }
            if (!initialized || (lift == 0 && goal == 0) || Math.abs(desired - center) > host.getWidth()) {
                center = desired;
                width = target.width();
                horizontal.reset(center);
                extent.reset(width);
                initialized = true;
            } else {
                horizontal.advance(desired, .85f, tracking ? .20f : .40f, dt);
                extent.advance(desiredWidth, .85f, tracking ? .30f : .60f, dt);
                center = horizontal.value;
                width = extent.value;
                float epsilon = .05f * org.telegram.messenger.AndroidUtilities.density;
                if (Math.abs(desired - center) > epsilon || Math.abs(desiredWidth - width) > epsilon
                        || Math.abs(horizontal.speed) > 10 * epsilon || Math.abs(extent.speed) > 10 * epsilon) {
                    host.postInvalidateOnAnimation();
                }
            }
            bounds.set(center - width * .5f, target.top, center + width * .5f, target.bottom);
            bounds.inset(-dp(8) * lift, -dp(8) * lift);
            // NavigationTabMotion normalizes flex using 16 dp even for the wider segment.
            float referenceWidth = bounds.width();
            if (motion.apply(bounds, tracking, lift)) host.postInvalidateOnAnimation();
            // SegmentedIndicator adds 24 dp horizontally and 16 dp vertically.
            bounds.inset(-dp(4) * lift * bounds.width() / Math.max(1, referenceWidth), 0);
            if (tracking || lift > 0 && !scrollable) {
                float inset = host.getPaddingLeft() + (host instanceof ScrollSlidingTextTabStrip ? dp(9) : 0) - dp(12) * lift;
                float minX = host.getScrollX() + inset;
                float maxX = minX + host.getWidth() - 2 * inset;
                if (bounds.left < minX) bounds.offset(minX - bounds.left, 0);
                if (bounds.right > maxX) bounds.offset(maxX - bounds.right, 0);
            }
            // Spring stretch can exceed the strip even when the resting pill fits.
            // Fit the whole outline before computing its radius and shader bounds.
            float edge = dp(1);
            float maxHeight = host.getHeight() - 2 * edge;
            if (maxHeight > 0) {
                if (bounds.height() > maxHeight) bounds.inset(0, (bounds.height() - maxHeight) * .5f);
                if (bounds.top < edge) bounds.offset(0, edge - bounds.top);
                if (bounds.bottom > host.getHeight() - edge) bounds.offset(0, host.getHeight() - edge - bounds.bottom);
            }
            float r = Math.min(bounds.width(), bounds.height()) / 2f;
            if (captureContent) {
                capture.drawLens(canvas, r, liquid);
            } else {
                fill.setColor(Theme.isCurrentThemeDark() ? Color.WHITE : Color.BLACK);
                fill.setAlpha(30);
                canvas.drawRoundRect(bounds, r, r, fill);
                flatEdge.drawFlatCapsule(canvas, bounds, r);
            }
            return;
        }
        initialized = false;
        if (captureContent) capture.foreground(canvas, false);
    }

    @androidx.annotation.RequiresApi(29)
    private final class Capture {
        final RenderNode node = new RenderNode("Segment contents");
        NativeTabLens lens;

        void background(Canvas canvas) {
            BlurredBackgroundDrawable bg = host instanceof ScrollSlidingTextTabStrip strip
                    ? strip.backgroundDrawable : host.getBackground() instanceof BlurredBackgroundDrawable glass ? glass : null;
            if (bg != null) {
                int save = canvas.save();
                canvas.translate(host.getScrollX(), 0);
                float ox = bg.getSourceOffsetX(), oy = bg.getSourceOffsetY();
                bg.getSource().prepareToDraw();
                int outside = canvas.save();
                canvas.clipOutPath(bg.getPath());
                canvas.translate(-ox, -oy);
                bg.getSource().drawWithBlurOpacity(canvas, ox - dp(48), oy - dp(48),
                        ox + host.getWidth() + dp(48), oy + host.getHeight() + dp(48), ControlLensMotion.backdropOpacity(lift));
                canvas.restoreToCount(outside);
                bg.draw(canvas);
                canvas.restoreToCount(save);
            } else if (host instanceof FilledTabsView filled) {
                filled.drawIosTrack(canvas);
            } else if (host instanceof FilterTabsView filters && filters.blurHelper != null) {
                filters.blurHelper.draw(canvas);
            } else if (host.getBackground() != null) {
                host.getBackground().draw(canvas);
            }
        }
        void foreground(Canvas canvas, boolean active) {
            int color = active ? activeColor : inactiveColor;
            boolean counters = host instanceof FilterTabsView;
            int layer = color == 0 ? -1 : canvas.saveLayer(null, motion.palette(color, active, counters));
            if (layer >= 0 && counters) canvas.saveLayer(null, motion.contrastPaint);
            int save = canvas.save();
            canvas.translate(host.getScrollX(), 0);
            canvas.drawRenderNode(node);
            canvas.restoreToCount(save);
            if (layer >= 0) canvas.restoreToCount(layer);
        }
        void record(Content content) {
            node.setPosition(0, 0, host.getWidth(), host.getHeight());
            Canvas recording = node.beginRecording();
            recording.translate(-host.getScrollX(), 0);
            try { content.draw(recording); } finally { node.endRecording(); }
        }
        void drawLens(Canvas canvas, float radius, boolean liquid) {
            clip.rewind();
            clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
            int save = canvas.save();
            canvas.clipOutPath(clip);
            foreground(canvas, false);
            canvas.restoreToCount(save);
            if (liquid && Build.VERSION.SDK_INT >= 33) {
                if (lens == null) lens = new NativeTabLens();
                if (lens.draw(canvas, bounds, clip, lift, this::background,
                        c -> foreground(c, true))) return;
            }
            fill.setColor(Theme.isCurrentThemeDark() ? 0x1affffff : 0x1a000000);
            canvas.drawRoundRect(bounds, radius, radius, fill);
            flatEdge.drawFlatCapsule(canvas, bounds, radius);
            save = canvas.save();
            canvas.clipPath(clip);
            foreground(canvas, true);
            canvas.restoreToCount(save);
        }
    }
}
