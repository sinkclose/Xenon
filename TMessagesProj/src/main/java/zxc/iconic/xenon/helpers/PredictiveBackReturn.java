package zxc.iconic.xenon.helpers;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.animation.Interpolator;
import android.window.BackEvent;
import android.window.OnBackAnimationCallback;

import org.telegram.ui.Components.CubicBezierInterpolator;

import zxc.iconic.xenon.NekoConfig;

/** Shapes rollback frames sent by the Android dispatcher before onBackCancelled. */
public final class PredictiveBackReturn implements OnBackAnimationCallback {
    private static final long RETURN_DURATION_MS = 240;

    private final OnBackAnimationCallback delegate;
    private BackEvent latest;
    private ValueAnimator returning;
    private float displayedProgress;
    private float inputProgress;
    private float phaseInput, phaseOutput;
    private int direction = 1;
    private boolean cancelling;

    public PredictiveBackReturn(OnBackAnimationCallback delegate) {
        this.delegate = delegate;
    }

    public OnBackAnimationCallback delegate() {
        return delegate;
    }

    @Override
    public void onBackStarted(BackEvent event) {
        finishPendingCancellation();
        reset();
        latest = event;
        displayedProgress = event.getProgress();
        inputProgress = event.getProgress();
        delegate.onBackStarted(event);
    }

    @Override
    public void onBackProgressed(BackEvent event) {
        if (cancelling) return;
        latest = event;
        final float raw = Math.max(0f, Math.min(1f, event.getProgress()));
        if (!NekoConfig.predictiveBackDecelerate) {
            inputProgress = raw;
            phaseInput = phaseOutput = 0f;
            direction = 1;
            publish(event);
            return;
        }
        final int nextDirection = Float.compare(raw, inputProgress);
        if (nextDirection != 0 && nextDirection != direction) {
            phaseInput = inputProgress;
            phaseOutput = displayedProgress;
            direction = nextDirection;
        }
        inputProgress = raw;
        final float progress;
        if (direction < 0) {
            // Shape the system's existing rollback, rather than appending a
            // second animation when it snaps to zero. u*smoothstep(u) has the
            // same initial slope and a cubic zero; the preview's steep easing
            // can no longer magnify the final spring cutoff into a visible jump.
            float u = phaseInput <= 0f ? 0f : Math.max(0f, Math.min(1f, raw / phaseInput));
            progress = phaseOutput * u * u * u * (3f - 2f * u);
        } else {
            // Reversing the finger again continues from the currently displayed
            // position. Reapplying the original raw curve would teleport ahead.
            float u = phaseInput >= 1f ? 1f : Math.max(0f, Math.min(1f, (raw - phaseInput) / (1f - phaseInput)));
            progress = phaseOutput + (1f - phaseOutput) * u;
        }
        publish(new BackEvent(event.getTouchX(), event.getTouchY(), progress, event.getSwipeEdge()));
    }

    @Override
    public void onBackCancelled() {
        if (cancelling) return;
        if (!NekoConfig.predictiveBackDecelerate || latest == null || displayedProgress <= .000001f) {
            if (NekoConfig.predictiveBackDecelerate) publishProgress(0f);
            reset();
            delegate.onBackCancelled();
            return;
        }
        cancelling = true;
        if (returning == null) {
            startReturn();
        }
    }

    @Override
    public void onBackInvoked() {
        finishPendingCancellation();
        reset();
        delegate.onBackInvoked();
    }

    private void finishPendingCancellation() {
        if (cancelling) {
            publishProgress(0f);
            reset();
            delegate.onBackCancelled();
        }
    }

    private void startReturn() {
        // Work in eased distance and invert the very same sampled curve used by
        // the preview. A separate inverse PathInterpolator has different sampling
        // error near zero and can itself introduce a jump on the first frame.
        final float rawStart = displayedProgress;
        final Interpolator curve = CubicBezierInterpolator.StandardDecelerate;
        float start = curve.getInterpolation(rawStart);
        ValueAnimator animator = ValueAnimator.ofFloat(start, 0f);
        returning = animator;
        animator.setDuration(Math.max(1L, Math.round(RETURN_DURATION_MS * Math.sqrt(start))));
        // Only dispatchers that cancel without rollback frames need this fallback.
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT);
        animator.addUpdateListener(animation -> {
            float remaining = (float) animation.getAnimatedValue();
            float low = 0f, high = rawStart;
            for (int i = 0; i < 24; i++) {
                float mid = (low + high) * .5f;
                if (curve.getInterpolation(mid) < remaining) low = mid;
                else high = mid;
            }
            publishProgress(remaining <= 0f ? 0f : Math.min(displayedProgress, (low + high) * .5f));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                returning = null;
                publishProgress(0f);
                if (cancelling) {
                    reset();
                    delegate.onBackCancelled();
                }
            }
        });
        animator.start();
    }

    private void publishProgress(float progress) {
        if (displayedProgress != progress && latest != null) {
            publish(new BackEvent(latest.getTouchX(), latest.getTouchY(), progress, latest.getSwipeEdge()));
        }
    }

    private void publish(BackEvent event) {
        displayedProgress = event.getProgress();
        delegate.onBackProgressed(event);
    }

    public void reset() {
        stopAnimator();
        latest = null;
        displayedProgress = 0f;
        inputProgress = phaseInput = phaseOutput = 0f;
        direction = 1;
        cancelling = false;
    }

    private void stopAnimator() {
        if (returning != null) {
            returning.removeAllListeners();
            returning.removeAllUpdateListeners();
            returning.cancel();
            returning = null;
        }
    }
}
