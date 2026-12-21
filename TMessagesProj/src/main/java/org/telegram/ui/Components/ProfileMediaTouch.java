package org.telegram.ui.Components;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Tracks a single short tap from the profile root to its actual media receiver. */
public final class ProfileMediaTouch {
    private final int slop;
    private final int[] location = new int[2];
    private View receiver;
    private View pressedTab;
    private long downTime;
    private float rawX, rawY, localX, localY;
    private int left, top, scrollX, scrollY;

    ProfileMediaTouch(int slop) {
        this.slop = slop;
    }

    public void observeRoot(MotionEvent event) {
        if (receiver == null) return;
        int action = event.getActionMasked();
        if ((action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP)
                || event.getPointerCount() != 1 || event.getDownTime() != downTime
                || event.getEventTime() - downTime >= ViewConfiguration.getLongPressTimeout()
                || Math.abs(event.getRawX() - rawX) > slop || Math.abs(event.getRawY() - rawY) > slop) {
            receiver = null;
            pressedTab = null;
        }
    }

    void observeReceiver(View view, MotionEvent event, boolean handled) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN && handled && view.isEnabled() && event.getPointerCount() == 1) {
            receiver = view;
            downTime = event.getDownTime();
            rawX = event.getRawX();
            rawY = event.getRawY();
            localX = event.getX();
            localY = event.getY();
            if (view instanceof ScrollSlidingTextTabStrip) {
                pressedTab = tabAt((ScrollSlidingTextTabStrip) view, event);
                if (pressedTab == null) ProfileTouchTrace.mark("noTab");
                return;
            }
            pressedTab = null;
            view.getLocationOnScreen(location);
            left = location[0];
            top = location[1];
            scrollX = view.getScrollX();
            scrollY = view.getScrollY();
        } else if (view == receiver && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            if (action == MotionEvent.ACTION_CANCEL && event.getDownTime() != downTime) {
                ProfileTouchTrace.mark("syntheticCancel");
                // A detached row gets a framework CANCEL with a different down time.
                // Keep only the tab identity. The root still owns the original gesture.
                if (pressedTab != null) return;
            }
            // Even a child returning false has already processed its terminal event.
            receiver = null;
            pressedTab = null;
        }
    }

    private View tabAt(ScrollSlidingTextTabStrip strip, MotionEvent event) {
        if (strip.isReordering() || !strip.isEnabled() || !strip.isShown() || strip.getAlpha() <= 0f) return null;
        strip.getLocationOnScreen(location);
        float x = event.getRawX() - location[0];
        float y = event.getRawY() - location[1];
        if (x < 0 || x >= strip.getWidth() || y < 0 || y >= strip.getHeight()) return null;

        var tabs = strip.getTabsContainer();
        x += strip.getScrollX() - tabs.getX();
        y += strip.getScrollY() - tabs.getY();
        for (int i = 0; i < tabs.getChildCount(); i++) {
            View tab = tabs.getChildAt(i);
            if (tab.isEnabled() && tab.isShown() && tab.getAlpha() > 0f
                    && x >= tab.getX() && x < tab.getX() + tab.getWidth()
                    && y >= tab.getY() && y < tab.getY() + tab.getHeight()) {
                return tab;
            }
        }
        return null;
    }

    public boolean finishRoot(MotionEvent event) {
        if (receiver == null || event.getActionMasked() != MotionEvent.ACTION_UP) return false;
        View target = receiver;
        View tab = pressedTab;
        receiver = null;
        pressedTab = null;
        if (target instanceof ScrollSlidingTextTabStrip) {
            // The strip may no longer have a child touch target. Clear any pending
            // press before activating the same button through its click listener.
            if (!target.isAttachedToWindow()) return false;
            MotionEvent cancel = MotionEvent.obtain(event);
            try {
                cancel.setLocation(localX + (event.getRawX() - rawX), localY + (event.getRawY() - rawY));
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                target.dispatchTouchEvent(cancel);
            } finally {
                cancel.recycle();
            }
            if (tab == null || tab != tabAt((ScrollSlidingTextTabStrip) target, event)) return false;
            ProfileTouchTrace.mark("tabClick");
            return tab.performClick();
        }
        if (!target.isAttachedToWindow() || !target.isShown() || !target.isEnabled() || target.getAlpha() <= 0f
                || target.getScrollX() != scrollX || target.getScrollY() != scrollY) return false;
        target.getLocationOnScreen(location);
        if (location[0] != left || location[1] != top) return false;
        float x = localX + (event.getRawX() - rawX);
        float y = localY + (event.getRawY() - rawY);
        if (x < 0 || x >= target.getWidth() || y < 0 || y >= target.getHeight()) return false;

        // Only the original receiver can complete the tap. Let Android handle clicks,
        // pressed state and click scheduling, without guessing a tab or list position.
        MotionEvent up = MotionEvent.obtain(event);
        try {
            up.setLocation(x, y);
            ProfileTouchTrace.mark("relay");
            return target.dispatchTouchEvent(up);
        } finally {
            up.recycle();
        }
    }
}
