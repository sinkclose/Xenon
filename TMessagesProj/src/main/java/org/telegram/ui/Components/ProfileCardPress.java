package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.util.SparseArray;
import android.os.Build;
import org.telegram.ui.Components.blur3.drawable.LiquidGlassInputGroup;
import zxc.iconic.xenon.NekoConfig;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

// One touch animation per host. Only cards actually painted as glass replace the selector.
public final class ProfileCardPress {
    private final SparseArray<RectF> cards = new SparseArray<>();
    private final LiquidTouchEffect effect;
    private final int slop;
    private RectF active;
    private final boolean actions;
    private final Runnable onReady;
    private LiquidGlassInputGroup group;
    private final BlurredBackgroundDrawable[] members = new BlurredBackgroundDrawable[8];
    private final RectF[] shapes = new RectF[8];
    private final LiquidTouchEffect[] effects = new LiquidTouchEffect[8];
    private final float[] opacity = new float[8];
    private boolean queued, tracking;
    private float downX, downY;

    ProfileCardPress(View host) {
        effect = new LiquidTouchEffect(host);
        actions = host instanceof ProfileActionsView;
        onReady = host::postInvalidateOnAnimation;
        effect.setDragStrength(actions ? 2.5f : 0f);
        effect.setPressStrength(actions ? 1.4f : 0f);
        effect.setPressSpring(1f, 450f);
        effect.setGlowAttackStiffness(480f);
        slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
    }

    void beginFrame() {
        if (!NekoConfig.liquidChatElements && active != null) reset();
        if (queued) {
            java.util.Arrays.fill(members, null);
            java.util.Arrays.fill(effects, null);
            queued = false;
        }
        for (int i = 0; i < cards.size(); i++) cards.valueAt(i).setEmpty();
    }

    private RectF find(float x, float y) {
        for (int i = 0; i < cards.size(); i++) {
            RectF card = cards.valueAt(i);
            if (card.contains(x, y)) return card;
        }
        return null;
    }

    boolean contains(float x, float y) {
        return find(x, y) != null;
    }

    void reset() {
        active = null;
        tracking = false;
        effect.reset();
    }

    void touch(MotionEvent event) {
        if (!NekoConfig.liquidChatElements) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            RectF next = find(downX, downY);
            if (next != active) reset();
            active = next;
            tracking = active != null;
        }
        if (!tracking) return;
        if (!actions && action == MotionEvent.ACTION_MOVE && (Math.abs(event.getX() - downX) > slop ||
                Math.abs(event.getY() - downY) > slop)) {
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            effect.onTouchEvent(cancel, true, true);
            cancel.recycle();
            tracking = false;
            return;
        }
        if (!active.isEmpty()) effect.setBounds(active.left, active.top, active.right, active.bottom);
        if (actions && action == MotionEvent.ACTION_MOVE) {
            // Bound the deformation without changing the coordinates used to decide clicks.
            float limit = Math.min(active.width(), active.height()) * .65f;
            MotionEvent drag = MotionEvent.obtain(event);
            drag.setLocation(downX + Math.max(-limit, Math.min(limit, event.getX() - downX)),
                    downY + Math.max(-limit, Math.min(limit, event.getY() - downY)));
            effect.onTouchEvent(drag, true, true);
            drag.recycle();
        } else {
            effect.onTouchEvent(event, true, true);
        }
        if (action == MotionEvent.ACTION_DOWN) effect.setMinimumPressDuration(100);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) tracking = false;
    }

    public void draw(Canvas canvas, BlurredBackgroundDrawable card, int slot, RectF bounds, float radius) {
        RectF rect = cards.get(slot);
        if (rect == null) cards.put(slot, rect = new RectF());
        rect.set(bounds);
        if (active == rect) effect.setBounds(rect.left, rect.top, rect.right, rect.bottom);
        LiquidTouchEffect press = active == rect ? effect : null;
        if (actions && slot >= 0 && slot < members.length && NekoConfig.liquidChatElements
                && Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated()) {
            if (group == null) group = LiquidGlassInputGroup.acquirePrepared(members.length, onReady);
            if (group != null) {
                if (shapes[slot] == null) shapes[slot] = new RectF();
                members[slot] = card;
                effects[slot] = press;
                opacity[slot] = 1f;
                if (press == null) shapes[slot].set(rect);
                else press.mapBounds(rect, shapes[slot]);
                queued = true;
                return;
            }
        }
        LiquidTouchEffect.updateBackground(card, press, 0, 0);
        int transform = press == null ? -1 : press.begin(canvas);
        card.draw(canvas);
        if (active == rect) {
            int save = canvas.save();
            canvas.clipPath(card.getPath());
            effect.drawHighlight(canvas, radius);
            canvas.restoreToCount(save);
        }
        if (transform >= 0) canvas.restoreToCount(transform);
    }

    void drawActions(Canvas canvas) {
        if (queued && Build.VERSION.SDK_INT >= 33) group.draw(canvas, members, shapes, opacity, effects);
    }

    int beginContent(Canvas canvas, int index) {
        return active != null && active == cards.get(index) ? effect.begin(canvas) : -1;
    }

    void detach() {
        reset();
        if (group != null && Build.VERSION.SDK_INT >= 33) group.release();
        group = null;
    }
}
