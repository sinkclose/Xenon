package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.graphics.PathParser;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LiquidTouchEffect;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.LiquidGlassInputGroup;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;

import zxc.iconic.xenon.NekoConfig;

/** Three independently tappable surfaces in the viewer's coordinate space. */
final class FloatingMediaBar extends FrameLayout {
    enum Icon {
        BACK("M15 4 L7 12 L15 20", false),
        MORE("M4 10 a2 2 0 1 0 .01 0 M12 10 a2 2 0 1 0 .01 0 M20 10 a2 2 0 1 0 .01 0", true),
        SHARE("M2 21 Q2 8 13 8 L13 3 L22 12 L13 21 L13 16 Q6 15 2 21 Z", false),
        EDIT("M12 2 A10 10 0 1 0 12.01 2 Z M7 20 L9 12 L15 12 L17 20 M10 12 L12 6 L14 12 Z", false),
        DELETE("M3 5 H21 M9 5 V3 Q9 2 10 2 H14 Q15 2 15 3 V5 M5 5 L6 20 Q6 22 8 22 H16 Q18 22 18 20 L19 5 M9 8 L9.5 18 M12 8 V18 M15 8 L14.5 18", false),
        PAUSE("M6 4 Q6 3 7 3 H10 Q11 3 11 4 V20 Q11 21 10 21 H7 Q6 21 6 20 Z M14 4 Q14 3 15 3 H18 Q19 3 19 4 V20 Q19 21 18 21 H15 Q14 21 14 20 Z", true),
        PLAY("M6 4 Q6 2 8 3 L21 11 Q23 12 21 13 L8 21 Q6 22 6 20 Z", true);

        final Path path;
        final boolean fill;

        Icon(String data, boolean fill) {
            path = PathParser.createPathFromPathData(data);
            this.fill = fill;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean header;
    private final BlurredBackgroundDrawable[] surfaces = new BlurredBackgroundDrawable[3];
    private final LiquidTouchEffect[] springs = new LiquidTouchEffect[3];
    private final RectF[] bounds = {new RectF(), new RectF(), new RectF()};
    private final float[] opacity = {1, 1, 1};
    private final FrameLayout[] buttons = new FrameLayout[3];
    private final Icon[] icons = new Icon[3];
    private final TextView title, subtitle;
    private LiquidGlassInputGroup group;
    private boolean failed;
    private final RectF[] chat = {new RectF(), new RectF(), new RectF()};
    private final RectF[] frames = {new RectF(), new RectF(), new RectF()};
    private final int[] location = new int[2];
    private boolean linked;
    private float transition = 1f;

    void link(org.telegram.ui.ActionBar.ActionBar bar) {
        linked = Build.VERSION.SDK_INT >= 33 && NekoConfig.fadeViewOtherActivities()
                && org.telegram.ui.Components.NavigationHeaderButtons.copyChatBounds(bar, chat, location);
        invalidate();
    }

    void transition(float value) {
        if (transition == value) return;
        transition = value;
        invalidate();
    }

    View menuAnchor() {
        return buttons[2];
    }

    private float interpolate(float source, float target) {
        return source + (target - source) * transition;
    }

    private void updateFrames() {
        boolean morph = linked && transition < 1;
        if (morph) getLocationOnScreen(location);
        for (int i = 0; i < 3; i++) {
            View button = buttons[i];
            RectF frame = frames[i], source = chat[i];
            frame.set(button.getLeft(), button.getTop(), button.getRight(), button.getBottom());
            if (morph && !source.isEmpty()) {
                frame.set(interpolate(source.left - location[0], frame.left),
                        interpolate(source.top - location[1], frame.top),
                        interpolate(source.right - location[0], frame.right),
                        interpolate(source.bottom - location[1], frame.bottom));
            }
            surfaces[i].setBounds(Math.round(frame.left), Math.round(frame.top), Math.round(frame.right), Math.round(frame.bottom));
        }
    }
    private final Runnable ready = this::invalidate;

    FloatingMediaBar(Context context, boolean header, BlurredBackgroundDrawableViewFactory factory, Theme.ResourcesProvider resources) {
        super(context);
        this.header = header;
        setClipChildren(false);
        paint.setStrokeWidth(1.35f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Color.WHITE);
        for (int i = 0; i < 3; i++) {
            buttons[i] = new FrameLayout(context);
            addView(buttons[i], LayoutHelper.createFrame(46, 46, Gravity.CENTER_VERTICAL));
            surfaces[i] = surface(factory, this, resources, 23);
        }
        title = header ? label(16, 22, 2) : null;
        subtitle = header ? label(13, 18, 23) : null;
        if (header) {
            title.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.getActivityHeaderTypeface(false));
            subtitle.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(550, false));
            // A non-clickable title loses UP/CANCEL when the parent starts paging.
            buttons[1].setClickable(true);
        }
        setVisibility(GONE);
    }

    static BlurredBackgroundDrawable surface(BlurredBackgroundDrawableViewFactory factory, View host,
                                              Theme.ResourcesProvider resources, int radius) {
        BlurredBackgroundDrawable d = factory.create(host)
                .setColorProvider(BlurredBackgroundProviderImpl.photoViewer(resources)).setRadius(dp(radius));
        d.setLiquidGlassEffectAllowed();
        d.setFlatRimEnabled(true);
        return d;
    }

    private TextView label(int size, int height, int top) {
        TextView text = new TextView(getContext());
        text.setTextColor(Color.WHITE);
        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        text.setGravity(Gravity.CENTER);
        text.setSingleLine();
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setIncludeFontPadding(false);
        buttons[1].addView(text, LayoutHelper.createFrame(-1, height, Gravity.TOP, 10, top, 10, 0));
        return text;
    }

    void refreshEffects() {
        boolean enabled = NekoConfig.liquidChatElementsEnabled();
        for (int i = 0; i < 3; i++) {
            if (enabled && springs[i] == null) {
                springs[i] = new LiquidTouchEffect(this);
                View button = buttons[i];
                springs[i].setBounds(button.getLeft(), button.getTop(), button.getRight(), button.getBottom());
            } else if (!enabled && springs[i] != null) {
                springs[i].reset();
                springs[i] = null;
            }
        }
        invalidate();
    }

    void setTitle(CharSequence name, CharSequence date) {
        title.setText(name);
        subtitle.setText(date);
        title.setTranslationY(TextUtils.isEmpty(date) ? dp(10) : 0);
    }

    void bind(int i, Icon icon, String description, OnClickListener click) {
        buttons[i].setOnClickListener(click);
        setIcon(i, icon, description);
    }

    void setIcon(int i, Icon icon, String description) {
        if (icons[i] == icon) return;
        icons[i] = icon;
        buttons[i].setContentDescription(description);
        invalidate();
    }

    void show(int i, boolean visible) {
        buttons[i].setVisibility(visible ? VISIBLE : INVISIBLE);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (header) buttons[1].getLayoutParams().width = Math.min(dp(236), Math.min(
                Math.max(dp(184), width / 2), Math.max(0, width - dp(140))));
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int edge = dp(header ? 16 : 27);
        for (int i = 0; i < 3; i++) {
            View button = buttons[i];
            int w = button.getMeasuredWidth(), h = button.getMeasuredHeight();
            int x = i == 0 ? edge : i == 1 ? (getWidth() - w) / 2 : getWidth() - edge - w;
            int y = (getHeight() - h) / 2;
            button.layout(x, y, x + w, y + h);
            surfaces[i].setBounds(x, y, x + w, y + h);
            if (springs[i] != null) springs[i].setBounds(x, y, x + w, y + h);
        }
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility != VISIBLE && springs != null) {
            for (LiquidTouchEffect spring : springs) if (spring != null) spring.reset();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (getAlpha() < .05f) return false;
        for (int i = 0; i < 3; i++) {
            if (springs[i] != null) springs[i].onTouchEvent(event, buttons[i].getVisibility() == VISIBLE);
        }
        boolean handled = super.dispatchTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !handled) {
            for (LiquidTouchEffect spring : springs) if (spring != null) spring.reset();
        }
        return handled;
    }

    private boolean drawConnected(Canvas canvas) {
        if (!header || !linked || failed || Build.VERSION.SDK_INT < 33 || !canvas.isHardwareAccelerated()
                || !NekoConfig.fadeViewOtherActivities() || !SharedConfig.chatBlurEnabled()
                || !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)) return false;
        try {
            if (group == null) {
                group = LiquidGlassInputGroup.acquirePrepared(3, ready);
                if (group == null) return false;
                group.setMergeDistance(dp(6));
                group.setPairMergeDistance(0, 1, dp(6));
            }
            for (int i = 0; i < 3; i++) {
                bounds[i].set(surfaces[i].getPaddedBounds());
                if (springs[i] != null) springs[i].mapBounds(bounds[i], bounds[i]);
                if (!surfaces[i].hasDisplayList()) surfaces[i].updateDisplayList();
                opacity[i] = buttons[i].getVisibility() == VISIBLE ? 1f : 0f;
            }
            group.draw(canvas, surfaces, bounds, opacity, springs);
            return true;
        } catch (RuntimeException error) {
            FileLog.e(error);
            failed = true;
            return false;
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        updateFrames();
        for (int i = 0; i < 3; i++) LiquidTouchEffect.updateBackground(surfaces[i], springs[i], 0, 0);
        boolean connected = drawConnected(canvas);
        for (int i = 0; i < 3; i++) {
            View button = buttons[i];
            if (button.getVisibility() != VISIBLE) continue;
            int save = canvas.save();
            if (springs[i] != null) springs[i].begin(canvas);
            if (!connected) surfaces[i].draw(canvas);
            if (springs[i] != null) springs[i].drawHighlight(canvas, dp(23));
            canvas.translate(frames[i].centerX() - button.getLeft() - button.getWidth() / 2f,
                    frames[i].centerY() - button.getTop() - button.getHeight() / 2f);
            if (icons[i] == null) {
                float scale = Math.min(1f, frames[i].width() / Math.max(1, button.getWidth()));
                canvas.scale(scale, scale, button.getLeft() + button.getWidth() / 2f, button.getTop() + button.getHeight() / 2f);
                drawChild(canvas, button, getDrawingTime());
            } else {
                canvas.translate(button.getLeft() + button.getWidth() / 2f, button.getTop() + button.getHeight() / 2f);
                canvas.scale(dp(25) / 24f, dp(25) / 24f);
                canvas.translate(-12, -12);
                paint.setStyle(icons[i].fill ? Paint.Style.FILL : Paint.Style.STROKE);
                paint.setStrokeWidth(icons[i] == Icon.BACK ? 2 : 1.35f);
                canvas.drawPath(icons[i].path, paint);
            }
            canvas.restoreToCount(save);
        }
    }
}
