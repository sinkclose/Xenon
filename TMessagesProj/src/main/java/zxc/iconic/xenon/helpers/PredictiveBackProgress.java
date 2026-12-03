package zxc.iconic.xenon.helpers;

import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import org.telegram.ui.Components.CubicBezierInterpolator;

import zxc.iconic.xenon.NekoConfig;

public final class PredictiveBackProgress {
    static final Interpolator FULL_SCREEN = new PathInterpolator(.1f, .1f, 0f, 1f);
    private static final float FADE_THROUGH_THRESHOLD = .35f;

    private PredictiveBackProgress() {}

    public static float interpolate(float progress) {
        return NekoConfig.predictiveBackDecelerate
                ? CubicBezierInterpolator.StandardDecelerate.getInterpolation(progress) : progress;
    }

    /** Continue the remaining portion of a curve instead of restarting its easing at release. */
    static Interpolator continuation(Interpolator curve, float start) {
        final float value = Math.max(0f, Math.min(1f, start));
        if (value >= .99999f) return progress -> progress;
        float low = 0f, high = 1f;
        for (int i = 0; i < 24; i++) {
            float mid = (low + high) * .5f;
            if (curve.getInterpolation(mid) < value) low = mid;
            else high = mid;
        }
        final float phase = (low + high) * .5f;
        return progress -> Math.max(0f, Math.min(1f,
                (curve.getInterpolation(phase + (1f - phase) * progress) - value) / (1f - value)));
    }

    static float exitAlpha(float progress) {
        return 1f - Math.min(1f, progress / FADE_THROUGH_THRESHOLD);
    }

    static float enterAlpha(float progress) {
        return Math.max(0f, (progress - FADE_THROUGH_THRESHOLD) / (1f - FADE_THROUGH_THRESHOLD));
    }
}
