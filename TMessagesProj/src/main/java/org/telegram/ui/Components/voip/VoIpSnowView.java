package org.telegram.ui.Components.voip;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import org.telegram.messenger.LiteMode;
import zxc.iconic.xenon.NekoConfig;
import org.telegram.ui.Components.SnowflakesEffect;

public class VoIpSnowView extends View {
    private SnowflakesEffect snowflakesEffect;
    private boolean isPaused;

    public VoIpSnowView(Context context) {
        super(context);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isPaused || !NekoConfig.showSnowBackground() || !LiteMode.isEnabled(LiteMode.FLAG_CALLS_ANIMATIONS)) {
            snowflakesEffect = null;
            return;
        }
        if (snowflakesEffect == null) snowflakesEffect = new SnowflakesEffect(0);
        snowflakesEffect.drawFrame(this, canvas, true);
    }

    public void setState(boolean isPaused) {
        this.isPaused = isPaused;
        invalidate();
    }
}
