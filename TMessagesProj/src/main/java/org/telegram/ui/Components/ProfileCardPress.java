package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.util.SparseArray;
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
    private float downX, downY;

    ProfileCardPress(View host) {
        effect = new LiquidTouchEffect(host);
        effect.setDragStrength(0);
        effect.setPressStrength(0);
        slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
    }

    void beginFrame() {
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
        effect.reset();
    }

    void touch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            reset();
            downX = event.getX();
            downY = event.getY();
            active = find(downX, downY);
        }
        if (active == null) return;
        if (action == MotionEvent.ACTION_CANCEL || active.isEmpty() ||
                (action == MotionEvent.ACTION_MOVE && (Math.abs(event.getX() - downX) > slop ||
                        Math.abs(event.getY() - downY) > slop))) {
            reset();
            return;
        }
        effect.setBounds(active.left, active.top, active.right, active.bottom);
        effect.onTouchEvent(event, true, true);
    }

    public void draw(Canvas canvas, BlurredBackgroundDrawable card, int slot, RectF bounds, float radius) {
        RectF rect = cards.get(slot);
        if (rect == null) cards.put(slot, rect = new RectF());
        rect.set(bounds);
        if (active == rect) effect.setBounds(rect.left, rect.top, rect.right, rect.bottom);
        LiquidTouchEffect.updateBackground(card, active == rect ? effect : null, 0, 0);
        card.draw(canvas);
        if (active == rect) {
            int save = canvas.save();
            canvas.clipPath(card.getPath());
            effect.drawHighlight(canvas, radius);
            canvas.restoreToCount(save);
        }
    }
}
