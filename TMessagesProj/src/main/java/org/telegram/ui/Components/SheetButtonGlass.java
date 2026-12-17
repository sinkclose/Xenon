package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

import zxc.iconic.xenon.NekoConfig;

import static org.telegram.messenger.AndroidUtilities.dp;

/** A sheet-local material. Never record the button or its parent display list into its own source. */
public final class SheetButtonGlass implements BlurredBackgroundColorProvider {
    private final View host;
    private final GlassSourceRenderNode source = new GlassSourceRenderNode(null);
    private final BlurredBackgroundDrawable glass = new BlurredBackgroundDrawable(source);
    private final LiquidTouchEffect touch;
    private final int[] location = new int[2];
    private int tint, base, lastX, lastY;
    private Drawable backdrop;

    public static SheetButtonGlass attach(View host) {
        if (!NekoConfig.glassSheetButtons || Build.VERSION.SDK_INT < 31 || !host.isHardwareAccelerated()) return null;
        for (ViewParent p = host.getParent(); p != null; p = p.getParent()) {
            if (p instanceof BottomSheet.ContainerView) return new SheetButtonGlass(host);
        }
        return null;
    }

    private SheetButtonGlass(View host) {
        this.host = host;
        touch = new LiquidTouchEffect(host);
        glass.setColorProvider(this);
        glass.setLiquidGlassEffectAllowed();
        glass.setEffectReadyListener(host::postInvalidateOnAnimation);
        source.setGlassBlur(dp(8));
    }

    public void touch(MotionEvent event) {
        touch.setBounds(0, 0, host.getWidth(), host.getHeight());
        touch.onTouchEvent(event, host.isEnabled());
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) touch.setMinimumPressDuration(100);
    }

    public void detach() {
        touch.reset();
    }

    public int begin(Canvas canvas, int color, float corner) {
        return begin(canvas, color, corner, host.getWidth(), host.getHeight());
    }

    public int begin(Canvas canvas, int color, float corner, int w, int h) {
        if (w <= 0 || h <= 0) return -1;
        android.content.res.ColorStateList colors = host.getBackgroundTintList();
        if (colors != null) {
            color = colors.getColorForState(host.getDrawableState(), colors.getDefaultColor());
        } else if (host.getBackground() instanceof android.graphics.drawable.ShapeDrawable shape) {
            color = shape.getPaint().getColor();
        }
        int pad = dp(16);
        int background = Theme.getColor(Theme.key_dialogBackground);
        host.getLocationInWindow(location);
        int x = location[0], y = location[1];
        Drawable layer = null;
        for (ViewParent p = host.getParent(); p instanceof View parent; p = p.getParent()) {
            if (parent.getBackground() != null) {
                layer = parent.getBackground();
                parent.getLocationInWindow(location);
                x -= location[0];
                y -= location[1];
                break;
            }
        }
        if (base != background || tint != color || backdrop != layer || lastX != x || lastY != y ||
                source.needUpdateDisplayList(w + pad * 2, h + pad * 2)) {
            base = background;
            tint = color;
            backdrop = layer;
            lastX = x;
            lastY = y;
            Canvas recording = source.beginRecording(w + pad * 2, h + pad * 2);
            try {
                recording.drawColor(base);
                if (layer != null) {
                    recording.translate(pad - x, pad - y);
                    layer.draw(recording);
                }
                recording.drawColor(Theme.multAlpha(color, .64f));
            } finally {
                source.endRecording();
            }
            glass.setSourceOffset(pad, pad);
            glass.updateColors();
            glass.invalidateDisplayList();
        }
        float radius = Math.min(corner, Math.min(w, h) * .5f);
        glass.setBounds(0, 0, w, h);
        glass.setRadius(radius);
        touch.setBounds(0, 0, w, h);
        LiquidTouchEffect.updateBackground(glass, touch, 0, 0);
        int save = touch.begin(canvas);
        glass.draw(canvas);
        touch.drawHighlight(canvas, radius);
        return save;
    }

    public int getBackgroundColor() { return Theme.multAlpha(tint, .78f); }
    public int getStrokeColorTop() { return 0x36ffffff; }
    public int getStrokeColorBottom() { return 0x18ffffff; }
    public int getShadowColor() { return Color.TRANSPARENT; }
}
