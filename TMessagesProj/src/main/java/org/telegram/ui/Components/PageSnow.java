package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RenderNode;
import android.os.Build;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.view.View;
import android.view.ViewGroup;

import org.telegram.ui.ActionBar.Theme;

import zxc.iconic.xenon.NekoConfig;

/** One snow layer per visible page, below list rows and glass controls. */
public final class PageSnow {
    private View page, host;
    private SnowflakesEffect flakes;
    private Drawable original;
    private DrawableWrapper backdrop;
    private long drawingTime = -1;
    private RenderNode layer;

    public void attach(View root) {
        if (root instanceof SizeNotifierFrameLayout frame && frame.backgroundView != null) {
            // The wallpaper already draws Telegram's own snow.
            root = null;
        }
        if (page == root && (host == null || (host.isShown() && (backdrop == null || host.getBackground() == backdrop)))) return;
        detach();
        if (root == null || !root.isShown() || root.getWidth() == 0 || root.getHeight() == 0) return;
        page = root;
        host = findList(root, root.getWidth() / 2, root.getHeight() / 2);
        if (host == null) host = root;
        if (host instanceof RecyclerListView list) {
            list.pageSnow = this;
        } else if (host instanceof SizeNotifierFrameLayout frame) {
            frame.pageSnow = this;
        } else {
            // Generic pages have no shared dispatchDraw hook. Preserve the theme
            // drawable and restore it only if the page hasn't replaced it.
            original = host.getBackground();
            backdrop = new DrawableWrapper(original != null ? original : new ColorDrawable(Color.TRANSPARENT)) {
                @Override public void draw(Canvas canvas) {
                    super.draw(canvas);
                    if (backdrop == this) drawBehindChildren(canvas);
                }
            };
            host.setBackground(backdrop);
            if (original != null) original.setCallback(backdrop);
        }
        host.invalidate();
    }

    private static RecyclerListView findList(View view, int minWidth, int minHeight) {
        if (view.getVisibility() != View.VISIBLE || view.getWidth() < minWidth || view.getHeight() < minHeight) return null;
        if (view instanceof RecyclerListView list) return list;
        if (view instanceof ViewGroup group) {
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View child = group.getChildAt(i);
                if (child.getX() >= view.getWidth() || child.getX() + child.getWidth() <= 0) continue;
                RecyclerListView list = findList(child, minWidth, minHeight);
                if (list != null) return list;
            }
        }
        return null;
    }

    private void detach() {
        if (host instanceof RecyclerListView list) list.pageSnow = null;
        if (host instanceof SizeNotifierFrameLayout frame) frame.pageSnow = null;
        if (backdrop != null && host.getBackground() == backdrop) host.setBackground(original);
        if (host != null) host.invalidate();
        host = page = null;
        original = backdrop = null;
        if (Build.VERSION.SDK_INT >= 29 && layer != null) layer.discardDisplayList();
        layer = null;
        flakes = null;
        drawingTime = -1;
    }

    void drawBehindChildren(Canvas canvas) {
        if (host == null || !NekoConfig.showSnowEverywhere()) return;
        if (flakes == null) flakes = new SnowflakesEffect(1);
        // Blur captures replay the same positions, even if a list draws twice.
        long now = host.getDrawingTime();
        if (now != drawingTime && !SizeNotifierFrameLayout.drawingBlur && !IosPopupMorph.isCapturingBackdrop()) {
            drawingTime = now;
            flakes.setForcedColor(Theme.isCurrentThemeDark() ? Color.WHITE : 0xff93adc9);
            flakes.advanceFrame(host);
            if (Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated()) {
                if (layer == null) layer = new RenderNode("Page snowfall");
                layer.setPosition(0, 0, host.getWidth(), host.getHeight());
                Canvas recording = layer.beginRecording();
                try {
                    flakes.drawFrame(host, recording, false);
                } finally {
                    layer.endRecording();
                }
            }
            host.postInvalidateOnAnimation();
        }
        drawSnapshot(canvas);
    }

    void drawSnapshot(Canvas canvas) {
        if (host == null || flakes == null || !NekoConfig.showSnowEverywhere()) return;
        if (Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated() && layer != null && layer.hasDisplayList()) {
            canvas.drawRenderNode(layer);
        } else {
            flakes.drawFrame(host, canvas, false);
        }
    }
}
