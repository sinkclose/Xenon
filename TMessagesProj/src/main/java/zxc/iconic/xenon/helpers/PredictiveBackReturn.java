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
    private static final long RETURN_TAIL_DURATION_MS = 120;

    private final OnBackAnimationCallback delegate;
    private BackEvent latest;
    private ValueAnimator returning;
    private float displayedProgress;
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
        delegate.onBackStarted(event);
    }

    @Override
    public void onBackProgressed(BackEvent event) {
        if (cancelling) return;
        latest = event;
        // Android's spring snaps its last small raw distance to zero. The preview
        // easing magnifies that distance, so forwarding zero would visibly cut
        // off the return before onBackCancelled can animate anything. Finish
        // just that tail locally, without replacing the system's rollback.
        if (NekoConfig.predictiveBackDecelerate && event.getProgress() == 0f && displayedProgress > 0f) {
            if (returning == null) startReturn(RETURN_TAIL_DURATION_MS);
            return;
        }
        // A finger can reach zero and move out again without cancelling. Resume
        // live tracking immediately; stationary coordinates alone aren't release.
        stopAnimator();
        publish(event);
    }

    @Override
    public void onBackCancelled() {
        if (!NekoConfig.predictiveBackDecelerate || latest == null || displayedProgress <= 0f) {
            reset();
            delegate.onBackCancelled();
            return;
        }
        cancelling = true;
        if (returning == null) {
            startReturn(RETURN_DURATION_MS);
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

    private void startReturn(long duration) {
        // Work in eased distance and invert the very same sampled curve used by
        // the preview. A separate inverse PathInterpolator has different sampling
        // error near zero and can itself introduce a jump on the first frame.
        final float rawStart = displayedProgress;
        final Interpolator curve = CubicBezierInterpolator.StandardDecelerate;
        float start = curve.getInterpolation(rawStart);
        ValueAnimator animator = ValueAnimator.ofFloat(start, 0f);
        returning = animator;
        animator.setDuration(duration);
        // The system is already returning: don't restart from rest at the tail.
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
