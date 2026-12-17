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
    private final android.graphics.Path outline = new android.graphics.Path();
    private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private int tint, base, lastX, lastY;
    private Drawable backdrop;

    public static SheetButtonGlass attach(View host) {
        if (!NekoConfig.glassSheetButtons || Build.VERSION.SDK_INT < 31 || !host.isHardwareAccelerated()) return null;
        for (ViewParent p = host.getParent(); p != null; p = p.getParent()) {
            if (p instanceof BottomSheet.ContainerView) return new SheetButtonGlass(host);
        }
        return null;
    }

    // Older sheets use a centered TextView or a clickable frame containing a label
    // and a progress indicator. Keep their listeners and loading animations intact.
    public interface CustomAction {}

    public static void applyToActions(View view) {
        if (!NekoConfig.glassSheetButtons || Build.VERSION.SDK_INT < 31 || view == null ||
                !view.isHardwareAccelerated() || view instanceof BottomSheet.BottomSheetCell || view instanceof CustomAction ||
                view instanceof org.telegram.ui.Stories.recorder.ButtonWithCounterView ||
                view instanceof org.telegram.ui.Components.Premium.PremiumButtonView ||
                view instanceof androidx.recyclerview.widget.RecyclerView || view instanceof android.widget.AbsListView) return;
        Drawable background = view.getBackground();
        if (background instanceof ActionFill) return;
        if (view.isClickable() && background != null && view.getHeight() >= dp(32) && view.getHeight() <= dp(80)) {
            android.widget.TextView label = view instanceof android.widget.TextView text ? text : null;
            if (view instanceof android.widget.FrameLayout frame) {
                for (int i = 0; i < frame.getChildCount(); i++) {
                    if (frame.getChildAt(i) instanceof android.widget.TextView text) {
                        label = text;
                        break;
                    }
                }
            }
            if (label != null && !(label instanceof android.widget.EditText) &&
                    (label.getGravity() & android.view.Gravity.HORIZONTAL_GRAVITY_MASK) == android.view.Gravity.CENTER_HORIZONTAL &&
                    Color.alpha(fillColor(background)) > 0) {
                ActionFill fill = new ActionFill(view, label, background);
                view.setBackground(fill);
                return;
            }
        }
        if (view instanceof android.view.ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) applyToActions(group.getChildAt(i));
        }
    }

    private static int fillColor(Drawable drawable) {
        if (drawable instanceof android.graphics.drawable.LayerDrawable layers) {
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (layers.getId(i) == android.R.id.mask) continue;
                int color = fillColor(layers.getDrawable(i));
                if (Color.alpha(color) != 0) return color;
            }
        } else if (drawable instanceof android.graphics.drawable.ShapeDrawable shape) {
            return shape.getPaint().getColor();
        } else if (drawable instanceof android.graphics.drawable.ColorDrawable color) {
            return color.getColor();
        } else if (drawable instanceof android.graphics.drawable.GradientDrawable gradient && gradient.getColor() != null) {
            return gradient.getColor().getDefaultColor();
        }
        return Color.TRANSPARENT;
    }

    public static Drawable originalBackground(Drawable drawable) {
        return Build.VERSION.SDK_INT >= 31 && drawable instanceof ActionFill fill ? fill.getDrawable() : drawable;
    }

    private static final class ActionFill extends android.graphics.drawable.DrawableWrapper {
        private final SheetButtonGlass glass;
        private final android.widget.TextView label;
        private boolean pressed;
        private float x = -1, y = -1;

        ActionFill(View host, android.widget.TextView label, Drawable original) {
            super(original);
            glass = new SheetButtonGlass(host);
            this.label = label;
        }

        @Override public boolean isStateful() { return true; }

        @Override public void setHotspot(float x, float y) {
            this.x = x;
            this.y = y;
            if (pressed) send(MotionEvent.ACTION_MOVE);
        }

        @Override protected boolean onStateChange(int[] state) {
            boolean next = false;
            for (int value : state) if (value == android.R.attr.state_pressed) next = true;
            if (glass != null && next != pressed) {
                pressed = next;
                send(next ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP);
            }
            return true;
        }

        private void send(int action) {
            long now = android.os.SystemClock.uptimeMillis();
            MotionEvent event = MotionEvent.obtain(now, now, action,
                    x < 0 ? getBounds().centerX() : x, y < 0 ? getBounds().centerY() : y, 0);
            glass.touch(event);
            event.recycle();
        }

        @Override public void draw(Canvas canvas) {
            if (!canvas.isHardwareAccelerated() || !NekoConfig.glassSheetButtons) {
                super.draw(canvas);
                return;
            }
            int save = glass.begin(canvas, fillColor(getDrawable()));
            if (label.getCurrentTextColor() != glass.foreground()) label.setTextColor(glass.foreground());
            if (save >= 0) canvas.restoreToCount(save);
        }
    }

    private SheetButtonGlass(View host) {
        this.host = host;
        if (host.getParent() instanceof android.view.ViewGroup parent && !(parent instanceof android.widget.ScrollView)
                && !(parent instanceof androidx.recyclerview.widget.RecyclerView)) {
            parent.setClipChildren(false);
            parent.setClipToPadding(false);
        }
        touch = new LiquidTouchEffect(host);
        // Sheet actions are much wider than toolbar icons and stacked with narrow gaps.
        touch.setPressStrength(.38f);
        touch.setDragStrength(.55f);
        glass.setPadding(0);
        glass.setColorProvider(this);
        glass.setLiquidGlassEffectAllowed();
        glass.setEffectReadyListener(host::postInvalidateOnAnimation);
        source.setGlassBlur(dp(8));
    }

    public void touch(MotionEvent event) {
        touch.setBounds(0, 0, host.getWidth(), host.getHeight());
        touch.onTouchEvent(event, host.isEnabled(), true);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) touch.setMinimumPressDuration(100);
    }

    public void detach() {
        touch.reset();
    }

    public int foreground() {
        return androidx.core.graphics.ColorUtils.calculateLuminance(tint) > .179 ? Color.BLACK : Color.WHITE;
    }

    public int begin(Canvas canvas, int color) {
        return begin(canvas, color, host.getWidth(), host.getHeight());
    }

    public int begin(Canvas canvas, int color, int w, int h) {
        if (w <= 0 || h <= 0) return -1;
        android.content.res.ColorStateList colors = host.getBackgroundTintList();
        if (colors != null) {
            color = colors.getColorForState(host.getDrawableState(), colors.getDefaultColor());
        } else if (host.getBackground() instanceof android.graphics.drawable.ShapeDrawable shape) {
            color = shape.getPaint().getColor();
        }
        if (Color.alpha(color) < 128) {
            color = androidx.core.graphics.ColorUtils.compositeColors(color, Theme.getColor(Theme.key_dialogBackground) | 0xff000000);
        }
        color |= 0xff000000;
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
        float radius = Math.min(w, h) * .5f;
        glass.setBounds(0, 0, w, h);
        glass.setRadius(radius);
        touch.setBounds(0, 0, w, h);
        LiquidTouchEffect.updateBackground(glass, touch, 0, 0);
        int save = canvas.save();
        touch.begin(canvas);
        outline.rewind();
        outline.addRoundRect(0, 0, w, h, radius, radius, android.graphics.Path.Direction.CW);
        canvas.clipPath(outline);
        fill.setColor(tint);
        canvas.drawRect(0, 0, w, h, fill);
        int material = canvas.save();
        glass.draw(canvas);
        canvas.restoreToCount(material);
        touch.drawHighlight(canvas, radius);
        return save;
    }

    // The opaque base owns the tint. Let the refracted material contribute above it.
    public int getBackgroundColor() { return Theme.multAlpha(tint, .68f); }
    public int getStrokeColorTop() { return 0x36ffffff; }
    public int getStrokeColorBottom() { return 0x18ffffff; }
    public int getShadowColor() { return Color.TRANSPARENT; }
}
