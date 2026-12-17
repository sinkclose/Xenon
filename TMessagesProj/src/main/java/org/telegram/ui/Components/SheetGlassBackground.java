package org.telegram.ui.Components;

import android.app.Activity;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewParent;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Capture only the underlying activity or fragment, never the dialog displaying this node. */
public final class SheetGlassBackground {
    private final GlassSourceRenderNode source = new GlassSourceRenderNode(null);
    private final BlurredBackgroundDrawable glass = new BlurredBackgroundDrawable(source);
    private final int[] origin = new int[2], position = new int[2];
    private View recorded;
    private boolean recording;

    public SheetGlassBackground(View host, Theme.ResourcesProvider resources) {
        source.setGlassBlur(dp(12));
        glass.setColorProvider(BlurredBackgroundProviderImpl.topPanel(resources));
        glass.setPadding(0);
        glass.setHasPadding(false);
        glass.setLiquidGlassEffectAllowed();
        glass.setEffectReadyListener(host::postInvalidateOnAnimation);
    }

    public boolean draw(Canvas canvas, View host, View behind, int l, int t, int r, int b, float top, float bottom) {
        if (recording || r <= l || b <= t || !canvas.isHardwareAccelerated()) return false;
        if (behind == null) {
            Activity activity = AndroidUtilities.findActivity(host.getContext());
            if (activity == null) return false;
            behind = activity.findViewById(android.R.id.content);
        }
        if (behind == null || behind == host || behind.getWidth() == 0 || behind.getHeight() == 0) return false;
        for (ViewParent p = host.getParent(); p != null; p = p.getParent()) {
            if (p == behind) return false;
        }
        int w = behind.getWidth(), h = behind.getHeight();
        if (behind != recorded || source.needUpdateDisplayList(w, h)) {
            Canvas capture = source.beginRecording(w, h);
            recording = true;
            try {
                behind.draw(capture);
            } finally {
                recording = false;
                source.endRecording();
            }
            recorded = behind;
            glass.invalidateDisplayList();
        }
        behind.getLocationOnScreen(origin);
        host.getLocationOnScreen(position);
        glass.setSourceOffset(position[0] - origin[0], position[1] - origin[1]);
        glass.setBounds(l, t, r, b);
        glass.setRadius(top, top, bottom, bottom);
        glass.draw(canvas);
        return true;
    }
}
