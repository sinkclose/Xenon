package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.graphics.Path;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

public class SearchTabsAndFiltersLayout extends FrameLayout implements Theme.Colorable {
    private final Path clipPath = new Path();
    private BlurredBackgroundDrawable blurredBackgroundDrawable;
    public zxc.iconic.xenon.helpers.BlurBehindHelper blurHelper;

    public SearchTabsAndFiltersLayout(@NonNull Context context) {
        super(context);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clipPath.rewind();
        clipPath.addRoundRect(dp(9), dp(9), w - dp(9), h - dp(9),
                dp(16), dp(16), Path.Direction.CW);
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        if (blurHelper != null) {
            blurHelper.draw(canvas);
            super.dispatchDraw(canvas);
            return;
        }
        canvas.save();
        canvas.clipPath(clipPath);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private void updateTabsBackground() {
        boolean material = false;
        if (zxc.iconic.xenon.NekoConfig.md3Folders) {
            for (int j = 0; j < getChildCount(); j++) {
                if (getChildAt(j) instanceof org.telegram.ui.Components.ViewPagerFixed.TabsView) material = true;
            }
        }
        setBackground(material ? null : blurredBackgroundDrawable);
    }

    @Override public void onViewAdded(View child) {
        super.onViewAdded(child);
        updateTabsBackground();
    }

    @Override public void onViewRemoved(View child) {
        super.onViewRemoved(child);
        updateTabsBackground();
    }

    public void setBlurredBackground(BlurredBackgroundDrawable drawable) {
        blurredBackgroundDrawable = drawable;
        updateTabsBackground();
    }

    @Override
    public void updateColors() {
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.updateColors();
        }
    }
}
