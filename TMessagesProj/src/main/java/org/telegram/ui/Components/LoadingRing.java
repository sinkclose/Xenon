package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared renderer for controls that already own their layout and frame clock. */
public final class LoadingRing {
    private CircularProgressDrawable spinner;
    private MediaActionDrawable transfer;

    public void draw(Canvas canvas, RectF bounds, Paint paint, float progress) {
        if (bounds.isEmpty() || paint.getAlpha() == 0) return;
        int left = Math.round(bounds.left), top = Math.round(bounds.top);
        int right = Math.round(bounds.right), bottom = Math.round(bounds.bottom);
        if (progress < 0) {
            if (spinner == null) spinner = new CircularProgressDrawable();
            spinner.size = Math.min(bounds.width(), bounds.height());
            spinner.thickness = paint.getStrokeWidth();
            spinner.setColor(paint.getColor());
            spinner.setBounds(left, top, right, bottom);
            spinner.draw(canvas);
        } else {
            if (transfer == null) {
                transfer = new MediaActionDrawable();
                transfer.setIcon(MediaActionDrawable.ICON_EMPTY, false);
            }
            transfer.setColor(paint.getColor());
            transfer.setOverrideAlpha(paint.getAlpha() / 255f);
            transfer.setProgress(Math.min(1, progress), false);
            // ICON_EMPTY has its own 5dp inset.
            int pad = dp(5);
            transfer.setBounds(left - pad, top - pad, right + pad, bottom + pad);
            transfer.draw(canvas);
        }
    }
}
