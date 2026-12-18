package org.telegram.ui.Components;

import android.view.MotionEvent;
import android.view.View;
import android.view.Window;

import androidx.appcompat.view.WindowCallbackWrapper;


/** Forward only the already-started source gesture; preserve the source's own touch listener. */
public final class IosPopupGestureBridge {
    /** Pill menus live in an overlay instead of a PopupWindow. Reuse its hit testing and scrolling. */
    public static Runnable attachOverlay(View source, View content) {
        if (source == null || !source.isAttachedToWindow()) return null;
        IosPopupOpener.install(source);
        int[] location = new int[2];
        IosPopupInteraction interaction = new IosPopupInteraction(content, content::invalidate, false, false);
        IosPopupGestureBridge bridge = new IosPopupGestureBridge(source, event -> {
            content.getLocationOnScreen(location);
            return interaction.touch(event, event.getRawX() - location[0], event.getRawY() - location[1], true);
        });
        return () -> {
            bridge.release();
            interaction.release();
        };
    }

    interface Handler { boolean touch(MotionEvent event); }
    private final Window window;
    private final Callback callback;

    IosPopupGestureBridge(View source, Handler handler) {
        source.cancelLongPress();
        source.setPressed(false);
        cancelLiquidPress(source);
        window = IosPopupOpener.findWindow(source);
        callback = window == null || window.getCallback() == null ? null : new Callback(window.getCallback(), source, handler);
        if (callback != null) window.setCallback(callback);
    }

    private static void cancelLiquidPress(View source) {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        try {
            for (View view = source; view != null;
                 view = view.getParent() instanceof View ? (View) view.getParent() : null) {
                view.setPressed(false);
                view.cancelLongPress();
                if (view instanceof org.telegram.ui.MainTabsLayout) {
                    ((org.telegram.ui.MainTabsLayout) view).releaseLiquidPressForPopup();
                }
                if (view instanceof LiquidTouchDispatcher.Target) {
                    ((LiquidTouchDispatcher.Target) view).observeLiquidTouch(cancel);
                }
            }
            // Clear the source's press without cancelling ancestors' touch routing.
            // The bridge continues the original pointer in window coordinates.
            if (source instanceof org.telegram.ui.MainTabsLayout) source.onTouchEvent(cancel);
            else source.dispatchTouchEvent(cancel);
        } finally {
            cancel.recycle();
        }
    }

    void release() {
        if (callback == null) return;
        callback.active = false;
        callback.source.setPressed(false);
        callback.source.cancelLongPress();
        if (window.getCallback() == callback) {
            Window.Callback previous = callback.previous;
            while (previous instanceof Callback && !((Callback) previous).active) previous = ((Callback) previous).previous;
            window.setCallback(previous);
        }
    }

    private static final class Callback extends WindowCallbackWrapper {
        final Window.Callback previous;
        final View source;
        final Handler handler;
        boolean active = true, continuing = true;

        Callback(Window.Callback previous, View source, Handler handler) {
            super(previous);
            this.previous = previous;
            this.source = source;
            this.handler = handler;
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            // A fresh DOWN belongs to normal window dispatch. Only MOVE/UP from
            // the hold that opened the popup may bypass the source view.
            if (action == MotionEvent.ACTION_DOWN) continuing = false;
            if (active && continuing) {
                boolean handled = handler.touch(event);
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
                    continuing = false;
                    source.setPressed(false);
                    source.cancelLongPress();
                }
                if (handled) return true;
            }
            return super.dispatchTouchEvent(event);
        }
    }
}
