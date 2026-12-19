package org.telegram.ui.Components;

import android.graphics.*;
import android.os.SystemClock;
import org.telegram.ui.ActionBar.Theme;
import zxc.iconic.xenon.NekoConfig;
import static org.telegram.messenger.AndroidUtilities.density;

/** Size-dependent horizontal loupe response shared by tabs and segments. */
public final class ControlLensMotion {
    private float position, velocity, acceleration, drift, driftSpeed, sx = 1, sy = 1, vx, vy;
    private long time;
    // Closed-form unit-mass spring, response in seconds. Same clock for all axes.
    static final class Axis {
        float value, speed;
        void reset(float x) { value = x; speed = 0; }
        void advance(float target, float ratio, float response, float dt) {
            if (dt <= 0) return;
            double w = 2 * Math.PI / response;
            double decay = w * ratio;
            double d = w * Math.sqrt(Math.max(0, 1 - ratio * ratio));
            double e = Math.exp(-decay * dt);
            double c = Math.cos(d * dt), s = d == 0 ? dt : Math.sin(d * dt) / d;
            double x = (double) value - target;
            value = (float) (target + e * (x * c + (speed + decay * x) * s));
            speed = (float) (e * (speed * c - (decay * speed + w * w * x) * s));
        }
    }
    private final Axis horizontal = new Axis(), vertical = new Axis(), lateral = new Axis();
    private final Paint selected = new Paint(), normal = new Paint();

    private static float limit(float value, float low, float high) {
        if (value >= low && value <= high) return value;
        float bound = value < low ? low : high;
        float margin = (high - low) / 3;
        return bound + margin * (float) Math.tanh(.55f * (value - bound) / margin);
    }

    public boolean apply(RectF rect, boolean tracking, float lift) {
        long now = SystemClock.uptimeMillis();
        float dt = time == 0 ? Float.POSITIVE_INFINITY : (now - time) * .001f;
        time = now;
        float x = rect.centerX() / density;
        float w = rect.width() / density, h = rect.height() / density;
        if (dt > 1f || w < 1 || h < 1) {
            position = x;
            velocity = acceleration = drift = driftSpeed = vx = vy = 0;
            sx = sy = 1;
            horizontal.reset(1);
            vertical.reset(1);
            lateral.reset(0);
            return false;
        }
        dt = Math.min(dt, .1f);
        if (lift == 0) {
            position = x;
            acceleration = velocity = 0;
        }
        if (dt > 0) {
            float alpha = 1 - (float) Math.pow(.7, dt * 60);
            float delta = (x - position) * alpha;
            position += delta;
            float old = velocity;
            velocity += (delta / dt - velocity) * alpha;
            acceleration += ((Math.abs(velocity) - Math.abs(old)) / dt - acceleration) * alpha;
            float f = Math.max(0, Math.min(1, (Math.min(w, h) - 37) / 33));
            float points = 10 + 90 * f, a = Math.min(1f, lift * 4f) * acceleration / (2000 + 500 * f);
            float min = .90f - .15f * f, max = 1.10f + .05f * f;
            float hi = Math.min(max, 1 + points / w), lo = Math.max(min, 1 - points / h);
            float tx = limit(1 + a * (hi - 1), Math.max(min, 1 - points / w), hi);
            float ty = limit(1 + a * (lo - 1), lo, Math.min(max, 1 + points / h));
            float targetDrift = (1 - tx) * w * .5f * Math.signum(velocity);
            float response = .444f + .056f * f;
            float damping = .56f + (tracking ? .34f : .44f) * f;
            horizontal.advance(tx, damping, response, dt);
            vertical.advance(ty, damping, response, dt);
            lateral.advance(targetDrift, damping, response, dt);
            sx = horizontal.value;
            sy = vertical.value;
            drift = lateral.value;
            vx = horizontal.speed;
            vy = vertical.speed;
            driftSpeed = lateral.speed;
        }
        float dx = (1 - sx) * rect.width() * .5f;
        rect.offset(drift * density, 0);
        rect.inset(dx, (1 - sy) * rect.height() * .5f);
        return Math.abs(position - x) > .01f || Math.abs(velocity) > .1f || Math.abs(acceleration) > 2
                || Math.abs(sx - 1) + Math.abs(sy - 1) > .001f || Math.abs(drift) > .025f
                || Math.abs(vx) + Math.abs(vy) > .01f || Math.abs(driftSpeed) > .25f;
    }

    private int selectedColor, normalColor;
    final Paint contrastPaint = new Paint();

    // Apply the palette only to the foreground.
    public Paint palette(int color, boolean active, boolean counters) {
        Paint paint = active ? selected : normal;
        if (color != (active ? selectedColor : normalColor)) {
            if (active) selectedColor = color; else normalColor = color;
            if (!counters) {
                paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
                return paint;
            }
            // Keep the contrasting digits cut out of folder counters.
            float end = Theme.isCurrentThemeDark() ? 0f : 255f;
            float k = end == 0 ? 1f : -1f;
            android.graphics.ColorMatrix contrast = new android.graphics.ColorMatrix(new float[]{
                    0, k * 5, 0, 0, -end * k * 5,
                    0, k * 5, 0, 0, -end * k * 5,
                    0, k * 5, 0, 0, -end * k * 5,
                    0, 0, 0, 1, 0
            });
            android.graphics.ColorMatrix palette = new android.graphics.ColorMatrix(new float[]{
                    (Color.red(color) - end) / 255f, 0, 0, 0, end,
                    0, (Color.green(color) - end) / 255f, 0, 0, end,
                    0, 0, (Color.blue(color) - end) / 255f, 0, end,
                    0, 0, 0, Color.alpha(color) / 255f, 0
            });
            paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(palette));
            contrastPaint.setColorFilter(new android.graphics.ColorMatrixColorFilter(contrast));
        }
        return paint;
    }

    // Finish the crossfade before the press spring settles, so holding the
    // lens never needs a filtered plane, even with small spring oscillations.
    static float restingWeight(float lift) {
        float t = Math.max(0f, Math.min(1f, lift / .9f));
        return 1f - t * t * (3f - 2f * t);
    }

    public static float backdropOpacity(float lift) {
        return backdropOpacity() * restingWeight(lift);
    }

    public static float backdropOpacity() {
        if (NekoConfig.ios27LiquidGlass) {
            // This pass is clipped OUTSIDE the track. The track already filters
            // its own fill, and the resting lens applies its own 2dp blur.
            if (android.os.Build.VERSION.SDK_INT >= 33
                    && org.telegram.ui.Components.blur3.GlassShaderCache.localBlurSigma() > 0f) return 0f;
            return NekoConfig.getIos27GlassBlurOpacity();
        }
        return NekoConfig.isAdvancedGlassEnabled() ? NekoConfig.getGlassAlphaPercent() / 100f : 1f;
    }

}
