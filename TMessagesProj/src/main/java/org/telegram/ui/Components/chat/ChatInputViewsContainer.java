package org.telegram.ui.Components.chat;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.chat.layouts.ChatActivityActionsButtonsLayout;
import org.telegram.ui.Components.chat.layouts.ChatActivityChannelButtonsLayout;
import org.telegram.ui.Components.LiquidTouchEffect;
import org.telegram.ui.Components.LiquidTouchDispatcher;
import org.telegram.ui.Components.LiquidPressAnimationSuppressor;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.LiquidGlassInputGroup;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.FileLog;
import org.telegram.ui.Components.inset.InAppKeyboardInsetView;
import org.telegram.ui.Components.inset.WindowInsetsProvider;

public class ChatInputViewsContainer extends FrameLayout implements LiquidTouchDispatcher.Target, Theme.Colorable {
    public static final int INPUT_BUBBLE_RADIUS = 22;
    public static final int INPUT_KEYBOARD_RADIUS = 29;

    public static final int INPUT_BUBBLE_BOTTOM = 9;

    private WindowInsetsProvider windowInsetsProvider;

    private LiquidTouchEffect liquidTouch;
    private LiquidTouchEffect[] iosLiquidEffects;
    private final RectF[] iosSurfaceBounds = {new RectF(), new RectF(), new RectF()};
    private final BlurredBackgroundDrawable[] iosSideDrawables = new BlurredBackgroundDrawable[2];
    private final BlurredBackgroundDrawable[] iosGroupMembers = new BlurredBackgroundDrawable[3];
    private final RectF[] iosGroupBounds = {new RectF(), new RectF(), new RectF()};
    private final float[] iosGroupAlpha = new float[3];
    private LiquidGlassInputGroup iosGlassGroup;
    private final Runnable onIosGlassGroupReady = this::postInvalidateOnAnimation;
    private boolean iosGlassGroupFailed;
    private ChatActivityEnterView iosComposer;
    private float iosComposerVisibility = 1f;

    public void setIosComposerVisibility(float visibility) {
        visibility = Math.max(0f, Math.min(1f, visibility));
        if (iosComposerVisibility == visibility) return;
        iosComposerVisibility = visibility;
        if (visibility == 0f) resetLiquidTouch();
        invalidate();
    }

    public void resetLiquidTouch() {
        if (liquidTouch != null) liquidTouch.reset();
        if (iosLiquidEffects != null) for (LiquidTouchEffect effect : iosLiquidEffects) effect.reset();
    }

    private void applyIosSurfaceVisibility(float visibility, Rect stockBounds) {
        RectF center = iosSurfaceBounds[1];
        center.set(stockBounds.left + (center.left - stockBounds.left) * visibility,
                stockBounds.top + (center.top - stockBounds.top) * visibility,
                stockBounds.right + (center.right - stockBounds.right) * visibility,
                stockBounds.bottom + (center.bottom - stockBounds.bottom) * visibility);
        iosSurfaceBounds[0].offset(-dp(64) * (1f - visibility), 0);
        iosSurfaceBounds[2].offset(dp(64) * (1f - visibility), 0);
    }

    public void setIosSideDrawables(BlurredBackgroundDrawable left, BlurredBackgroundDrawable right) {
        iosSideDrawables[0] = left;
        iosSideDrawables[1] = right;
        for (BlurredBackgroundDrawable drawable : iosSideDrawables) {
            drawable.setPadding(dp(7));
            drawable.setRadius(dp(INPUT_BUBBLE_RADIUS));
        }
    }

    private ChatActivityEnterView findIosComposer() {
        for (int i = 0; i < inputIslandBubbleContainer.getChildCount(); i++) {
            View child = inputIslandBubbleContainer.getChildAt(i);
            if (child instanceof ChatActivityEnterView && child.getVisibility() == VISIBLE
                    && ((ChatActivityEnterView) child).isIosLikeInputField()) return (ChatActivityEnterView) child;
        }
        return null;
    }

    private ChatActivityEnterView findMaterialComposer() {
        if (!zxc.iconic.xenon.NekoConfig.materialChatElements) return null;
        for (int i = 0; i < inputIslandBubbleContainer.getChildCount(); i++) {
            View child = inputIslandBubbleContainer.getChildAt(i);
            if (child instanceof ChatActivityEnterView && child.getVisibility() == VISIBLE
                    && ((ChatActivityEnterView) child).isMaterialInputField()) return (ChatActivityEnterView) child;
        }
        return null;
    }
    private final LiquidPressAnimationSuppressor liquidPressAnimations = new LiquidPressAnimationSuppressor();

    public void setLiquidTouchEnabled(boolean enabled) {
        if (enabled == (liquidTouch != null)) return;
        if (liquidTouch != null) liquidTouch.reset();
        if (iosLiquidEffects != null) for (LiquidTouchEffect effect : iosLiquidEffects) effect.reset();
        iosLiquidEffects = enabled ? new LiquidTouchEffect[] {
                new LiquidTouchEffect(this), new LiquidTouchEffect(this), new LiquidTouchEffect(this)} : null;
        liquidTouch = enabled ? new LiquidTouchEffect(this) : null;
        if (!enabled) liquidPressAnimations.restore();
    }

    private boolean liquidTouchAllowed() {
        if (liquidTouch == null || !drawInputBackground || zxc.iconic.xenon.NekoConfig.materialChatElements
                || zxc.iconic.xenon.helpers.NonIslandHelper.chatElements()) return false;
        for (int i = 0; i < inputIslandBubbleContainer.getChildCount(); i++) {
            View child = inputIslandBubbleContainer.getChildAt(i);
            if (child instanceof ChatActivityActionsButtonsLayout && ((ChatActivityActionsButtonsLayout) child).hasVisibleButtons()) {
                return false; // Selection actions have independent liquid surfaces.
            }
        }
        return true;
    }

    @Override
    public void observeLiquidTouch(MotionEvent event) {
        liquidPressAnimations.sync(inputIslandBubbleContainer, liquidTouchAllowed());
        if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            // Always release every surface, including one that disappeared during recording.
            if (iosLiquidEffects != null) for (LiquidTouchEffect effect : iosLiquidEffects) effect.onTouchEvent(event, liquidTouchAllowed());
            if (liquidTouch != null) liquidTouch.onTouchEvent(event, liquidTouchAllowed(), false);
            return;
        }
        if (iosComposer != null && iosLiquidEffects != null) {
            for (LiquidTouchEffect effect : iosLiquidEffects) effect.onTouchEvent(event, liquidTouchAllowed() && iosComposerVisibility > 0f);
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) iosLiquidEffects[0].setMinimumPressDuration(100);
            return;
        }
        boolean sideHit = false;
        for (int i = 0; i < inputIslandBubbleContainer.getChildCount(); i++) {
            View child = inputIslandBubbleContainer.getChildAt(i);
            if (child instanceof ChatActivityChannelButtonsLayout && child.getVisibility() == VISIBLE) {
                sideHit |= ((ChatActivityChannelButtonsLayout) child).isLiquidSideButtonHit(
                        event.getX() - inputIslandBubbleContainer.getX() - child.getX(),
                        event.getY() - inputIslandBubbleContainer.getY() - child.getY());
            }
        }
        if (liquidTouch != null) liquidTouch.onTouchEvent(event, liquidTouchAllowed(),
                !sideHit && liquidTouch.contains(event.getX(), event.getY()));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (!LiquidTouchDispatcher.isDispatchingControls()) observeLiquidTouch(event);
        boolean handled = super.dispatchTouchEvent(event);
        if (!LiquidTouchDispatcher.isDispatchingControls() && !handled) resetLiquidTouch();
        return handled;
    }

    public void onSendButtonLiquidDown(MotionEvent event) {
        if (!liquidTouchAllowed() || iosComposerVisibility <= 0f) return;
        LiquidTouchEffect effect = iosComposer != null && iosLiquidEffects != null
                ? iosLiquidEffects[1] : liquidTouch;
        // The button accepted this DOWN; bypass the previous draw's hit bounds.
        effect.onTouchEvent(event, true, true);
        effect.setMinimumPressDuration(100);
    }

    public void onAttachButtonLiquidDown(MotionEvent event) {
        if (!liquidTouchAllowed()) return;
        LiquidTouchEffect effect = iosComposer != null && iosLiquidEffects != null ? iosLiquidEffects[0] : liquidTouch;
        effect.onTouchEvent(event, true, true);
        effect.setMinimumPressDuration(100);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (liquidTouch != null) liquidTouch.reset();
        if (iosLiquidEffects != null) for (LiquidTouchEffect effect : iosLiquidEffects) effect.reset();
        liquidPressAnimations.restore();
        super.onDetachedFromWindow();
    }

    private final View fadeView;
    private final FrameLayout inputIslandBubbleContainer;
    private final FrameLayout inAppKeyboardBubbleContainer;

    public ChatInputViewsContainer(@NonNull Context context) {
        super(context);

        inputIslandBubbleContainer = new FrameLayout(context);
        addView(inputIslandBubbleContainer,
            LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        inAppKeyboardBubbleContainer = new FrameLayout(context) {
            @Override
            public void addView(View child, int width, int height) {
                super.addView(child, width, height);
                checkViewsPositions();
            }
        };
        addView(inAppKeyboardBubbleContainer,
            LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        fadeView = new View(context) {
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (backgroundWithFadeDrawable != null) {
                    backgroundWithFadeDrawable.draw(canvas);
                }
                super.dispatchDraw(canvas);
            }
        };
        fadeView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public View getFadeView() {
        return fadeView;
    }

    public void setWindowInsetsProvider(WindowInsetsProvider windowInsetsProvider) {
        this.windowInsetsProvider = windowInsetsProvider;
    }



    public boolean drawInputBackground = true;

    /** Only the text field collects snow, even when the circular buttons stretch. */
    public boolean getSnowFieldBounds(RectF out) {
        if (!drawInputBackground || blurredBackgroundDrawable == null || blurredBackgroundDrawable.getAlpha() == 0) return false;
        out.set(blurredBackgroundDrawable.getPaddedBounds());
        if (out.width() <= out.height() && out.width() <= dp(56)) return false;
        LiquidTouchEffect effect = iosComposer != null && iosLiquidEffects != null ? iosLiquidEffects[1]
                : liquidTouchAllowed() ? liquidTouch : null;
        if (effect != null) effect.mapBounds(out, out);
        return !out.isEmpty();
    }

    /** [DICTATION] draws the listening / enhancing glow right above the input island's glass. */
    public interface IslandDrawer {
        void draw(Canvas canvas, Rect island);
    }

    public IslandDrawer dictationDrawer; // [DICTATION]
    public IslandDrawer voiceRimDrawer; // [VOICE-RIM-WAVES] Night: the recording's light pulses along the island's rim
    public IslandDrawer aiGlowDrawer; // [AI-ALWAYS] subtle Night glint around the island while the AI rewrite runs
    public BlurredBackgroundDrawable blurredBackgroundDrawable;
    private BlurredBackgroundDrawable underKeyboardBackgroundDrawable;
    public void setInputIslandBubbleDrawable(BlurredBackgroundDrawable drawable) {
        blurredBackgroundDrawable = drawable;
        if (zxc.iconic.xenon.helpers.NonIslandHelper.chatElements()) {
            blurredBackgroundDrawable.setStrokeWidth(0, 0);
            return;
        }
        blurredBackgroundDrawable.setPadding(dp(7));
        blurredBackgroundDrawable.setRadius(dp(INPUT_BUBBLE_RADIUS));
    }

    public void setUnderKeyboardBackgroundDrawable(BlurredBackgroundDrawable drawable) {
        underKeyboardBackgroundDrawable = drawable;
        underKeyboardBackgroundDrawable.enableInAppKeyboardOptimization();
        int r = zxc.iconic.xenon.helpers.NonIslandHelper.chatElements() ? 0 : dp(INPUT_KEYBOARD_RADIUS);
        underKeyboardBackgroundDrawable.setRadius(r, r, 0, 0);
        underKeyboardBackgroundDrawable.setThickness(dp(32));
        underKeyboardBackgroundDrawable.setIntensity(0.4f);
    }

    /** also called on every theme update (Theme.Colorable) */
    @Override
    public void updateColors() {
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.updateColors();
        }
        if (underKeyboardBackgroundDrawable != null) {
            underKeyboardBackgroundDrawable.updateColors();
        }
        for (BlurredBackgroundDrawable drawable : iosSideDrawables) if (drawable != null) drawable.updateColors();
        invalidate();
    }


    @NonNull
    public FrameLayout getInputIslandBubbleContainer() {
        return inputIslandBubbleContainer;
    }

    @NonNull
    public FrameLayout getInAppKeyboardBubbleContainer() {
        return inAppKeyboardBubbleContainer;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        checkViewsPositions();
        checkInAppKeyboardChild();
    }



    private void checkInAppKeyboardViewHeight() {
        LayoutParams lp = (LayoutParams) inAppKeyboardBubbleContainer.getLayoutParams();

        final int oldHeight = lp.height;
        final int newHeight = windowInsetsProvider.getInAppKeyboardRecommendedViewHeight();

        if (oldHeight != newHeight) {
            lp.height = newHeight;
            requestLayout();
        }
    }

    private final Path underKeyboardPath = new Path();

    private int currentBlurredHeight;
    private void checkBlurredHeight(boolean force) {
        checkViewsPositions();

        final int blurredHeight = inputBubbleHeightRound + dp(INPUT_BUBBLE_BOTTOM) + Math.round(maxBottomInset);
        if (currentBlurredHeight != blurredHeight || force) {
            currentBlurredHeight = blurredHeight;

            final int r = dp(INPUT_KEYBOARD_RADIUS);
            tmpRectF.set(0, getMeasuredHeight() - imeBottomInset, getMeasuredWidth(), getMeasuredHeight());
            underKeyboardPath.rewind();
            underKeyboardPath.addRoundRect(tmpRectF, new float[] {r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
            underKeyboardPath.close();
            invalidate();
        }
    }

    private float maxBottomInset;
    private float imeBottomInset;
    private boolean needDrawInAppKeyboard;

    public void checkInsets() {
        maxBottomInset = windowInsetsProvider.getAnimatedMaxBottomInset();
        imeBottomInset = windowInsetsProvider.getAnimatedImeBottomInset();

        needDrawInAppKeyboard = windowInsetsProvider.inAppViewIsVisible();

        if ((inAppKeyboardBubbleContainer.getVisibility() == VISIBLE) != needDrawInAppKeyboard) {
            inAppKeyboardBubbleContainer.setVisibility(needDrawInAppKeyboard ? VISIBLE : GONE);
        }

        checkInAppKeyboardViewHeight();
        checkBlurredHeight(false);
        checkInAppKeyboardChild();

        if (underKeyboardBackgroundDrawable != null) {
            int leftBottomRadius = 0;
            int rightBottomRadius = 0;
            if (Build.VERSION.SDK_INT >= 31) {
                final WindowInsets insets = getRootWindowInsets();
                if (insets != null) {
                    final RoundedCorner bottomLeft = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
                    final RoundedCorner bottomRight = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT);
                    leftBottomRadius = bottomLeft == null ? 0 : bottomLeft.getRadius();
                    rightBottomRadius = bottomRight == null ? 0 : bottomRight.getRadius();
                }
            }
            underKeyboardBackgroundDrawable.setRadius(zxc.iconic.xenon.helpers.NonIslandHelper.chatElements() ? 0 : dp(INPUT_KEYBOARD_RADIUS), zxc.iconic.xenon.helpers.NonIslandHelper.chatElements() ? 0 : dp(INPUT_KEYBOARD_RADIUS), rightBottomRadius, leftBottomRadius, true);
        }
    }

    private void checkViewsPositions() {
        inputIslandBubbleContainer.setTranslationY(-maxBottomInset - dp(INPUT_BUBBLE_BOTTOM));
        inAppKeyboardBubbleContainer.setTranslationY(inAppKeyboardBubbleContainer.getMeasuredHeight() - imeBottomInset);
    }


    private void checkInAppKeyboardChild() {
        final int navbarHeight = windowInsetsProvider.getCurrentNavigationBarInset();
        final float keyboardHeight = windowInsetsProvider.getAnimatedImeBottomInset();

        for (int a = 0, N = inAppKeyboardBubbleContainer.getChildCount(); a < N; a++) {
            final View child = inAppKeyboardBubbleContainer.getChildAt(a);
            if (child instanceof InAppKeyboardInsetView) {
                InAppKeyboardInsetView insetView = (InAppKeyboardInsetView) child;
                insetView.applyNavigationBarHeight(navbarHeight);
                insetView.applyInAppKeyboardAnimatedHeight(keyboardHeight);
            }
        }
    }



    /* */

    private float inputBubbleOffsetLeft;
    private float inputBubbleOffsetRight;

    private float inputBubbleHeight;
    private int inputBubbleHeightRound;
    public void setInputBubbleHeight(float height) {
        inputBubbleHeight = height;
        inputBubbleHeightRound = Math.round(inputBubbleHeight);
        checkBlurredHeight(false);
    }

    public void setInputBubbleOffsets(float left, float right) {
        inputBubbleOffsetLeft = left;
        inputBubbleOffsetRight = right;
        invalidate();
    }

    public float getInputBubbleHeight() {
        return inputBubbleHeight;
    }

    public float getInputBubbleTop() {
        return getInputBubbleBottom() - getInputBubbleHeight();
    }

    public float getInputBubbleBottom() {
        return getMeasuredHeight() - maxBottomInset - dp(INPUT_BUBBLE_BOTTOM);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        checkBlurredHeight(true);
        checkDrawableBounds();
        checkViewsPositions();
        checkInAppKeyboardChild();
    }

    /* Render */

    private final Rect tmpRect = new Rect();
    private final RectF tmpRectF = new RectF();

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        underKeyboardBackgroundDrawable.setBounds(
            0,
            getMeasuredHeight() - (int) imeBottomInset,
            getMeasuredWidth(),
            Math.max(getMeasuredHeight(), getMeasuredHeight() - (int) imeBottomInset + dp(INPUT_KEYBOARD_RADIUS * 2))
        );

        final int blurTop = getMeasuredHeight() - currentBlurredHeight;

        tmpRect.set(
            Math.round(inputBubbleOffsetLeft),
            0,
            getMeasuredWidth() - Math.round(inputBubbleOffsetRight),
            inputBubbleHeightRound
        );
        tmpRect.inset(0, -dp(7));
        tmpRect.offset(0, blurTop + (int) bubbleInputTranlationY);

        ChatActivityEnterView previousComposer = iosComposer;
        iosComposer = drawInputBackground ? findIosComposer() : null;
        if (previousComposer != iosComposer) resetLiquidTouch();
        if (zxc.iconic.xenon.helpers.NonIslandHelper.chatElements() && iosComposer == null) {
            tmpRect.top += dp(16);
            tmpRect.bottom = getMeasuredHeight();
            tmpRect.left = 0;
            tmpRect.right = getMeasuredWidth();
        }

        ChatActivityEnterView materialComposer = drawInputBackground ? findMaterialComposer() : null;
        if (materialComposer != null && iosSideDrawables[1] != null) {
            float originX = inputIslandBubbleContainer.getX() + materialComposer.getX();
            float originY = inputIslandBubbleContainer.getY() + materialComposer.getY();
            materialComposer.getMaterialInputSurfaceBounds(iosSurfaceBounds[1], iosSurfaceBounds[2], originX, originY);
            blurredBackgroundDrawable.setRadius(dp(26));
            blurredBackgroundDrawable.setStrokeWidth(0, 0);
            RectF field = iosSurfaceBounds[1];
            blurredBackgroundDrawable.setBounds(Math.round(field.left), Math.round(field.top),
                    Math.round(field.right), Math.round(field.bottom));
            blurredBackgroundDrawable.draw(canvas);
            // The recording/send control draws its themed circular fill above this blur.
            BlurredBackgroundDrawable action = iosSideDrawables[1];
            action.setRadius(dp(26));
            action.setStrokeWidth(0, 0);
            action.setAlpha(blurredBackgroundDrawable.getAlpha());
            RectF bounds = iosSurfaceBounds[2];
            action.setBounds(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
            action.draw(canvas);
        } else if (iosComposer != null && iosSideDrawables[0] != null) {
            float originX = inputIslandBubbleContainer.getX() + iosComposer.getX();
            float originY = inputIslandBubbleContainer.getY() + iosComposer.getY();
            iosComposer.getIosInputSurfaceBounds(iosSurfaceBounds, originX, originY, tmpRect.top, tmpRect.bottom);
            float visibility = Math.min(iosComposerVisibility, iosComposer.getAlpha());
            applyIosSurfaceVisibility(visibility, tmpRect);
            iosComposer.setIosInputEffects(liquidTouchAllowed() && visibility > 0f ? iosLiquidEffects : null, originX, originY);
            boolean merged = drawIosGlassGroup(canvas, visibility);
            // The center glass is behind the detached buttons, including during expansion.
            for (int order = 0; order < 3; order++) {
                int i = order == 0 ? 1 : order == 1 ? 0 : 2;
                RectF bounds = iosSurfaceBounds[i];
                BlurredBackgroundDrawable drawable = i == 1 ? blurredBackgroundDrawable : iosSideDrawables[i == 0 ? 0 : 1];
                drawable.setAlpha(blurredBackgroundDrawable.getAlpha());
                drawable.setBounds(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
                LiquidTouchEffect effect = iosLiquidEffects == null ? null : iosLiquidEffects[i];
                if (effect != null) effect.setBounds(bounds.left + dp(7), bounds.top + dp(7), bounds.right - dp(7), bounds.bottom - dp(7));
                LiquidTouchEffect.updateBackground(drawable, liquidTouchAllowed() ? effect : null, 0f, 0f);
                int save = effect != null && liquidTouchAllowed() ? effect.begin(canvas) : -1;
                float surfaceAlpha = i == 1 ? 1f : visibility * (i == 2 ? 1f - iosComposer.getIosInputProgress() : 1f);
                int layer = surfaceAlpha < 1f ? canvas.saveLayerAlpha(bounds.left - dp(8), bounds.top - dp(8), bounds.right + dp(8), bounds.bottom + dp(8), Math.round(255 * surfaceAlpha)) : -1;
                if (!merged) drawable.draw(canvas);
                if (effect != null && liquidTouchAllowed()) {
                    if (merged) effect.drawHeldLight(canvas, dp(INPUT_BUBBLE_RADIUS), 0);
                    else effect.drawHighlight(canvas, dp(INPUT_BUBBLE_RADIUS), 0);
                }
                if (layer != -1) canvas.restoreToCount(layer);
                if (save != -1) canvas.restoreToCount(save);
            }
        } else {
            blurredBackgroundDrawable.setRadius(dp(zxc.iconic.xenon.NekoConfig.materialChatElements ? 26 : INPUT_BUBBLE_RADIUS));
            blurredBackgroundDrawable.setBounds(tmpRect);
            if (liquidTouch != null) liquidTouch.setBounds(tmpRect.left, tmpRect.top, tmpRect.right, tmpRect.bottom);
            if (drawInputBackground) {
                boolean channelMerged = false;
                for (int i = 0; i < inputIslandBubbleContainer.getChildCount(); i++) {
                    View item = inputIslandBubbleContainer.getChildAt(i);
                    if (item instanceof ChatActivityChannelButtonsLayout && item.getVisibility() == VISIBLE) {
                        channelMerged = ((ChatActivityChannelButtonsLayout) item).drawLiquidGlassGroup(
                                canvas, blurredBackgroundDrawable, liquidTouchAllowed() ? liquidTouch : null,
                                inputIslandBubbleContainer.getX() + item.getX(),
                                inputIslandBubbleContainer.getY() + item.getY());
                        break;
                    }
                }
                LiquidTouchEffect.updateBackground(blurredBackgroundDrawable, liquidTouchAllowed() ? liquidTouch : null, 0f, 0f);
                int save = liquidTouchAllowed() ? liquidTouch.begin(canvas) : -1;
                if (!channelMerged) blurredBackgroundDrawable.draw(canvas);
                if (!channelMerged && liquidTouchAllowed()) liquidTouch.drawHighlight(canvas, dp(INPUT_BUBBLE_RADIUS), dp(7));
                if (save != -1) canvas.restoreToCount(save);
            }
        }
        if (dictationDrawer != null && drawInputBackground) { // [DICTATION] glow above the island's glass, under its content
            dictationDrawer.draw(canvas, blurredBackgroundDrawable.getPaddedBounds());
        }
        if (voiceRimDrawer != null && drawInputBackground) { // [VOICE-RIM-WAVES] the same slot: above the glass, under the content
            voiceRimDrawer.draw(canvas, blurredBackgroundDrawable.getPaddedBounds());
        }
        if (aiGlowDrawer != null && drawInputBackground) { // [AI-ALWAYS]
            aiGlowDrawer.draw(canvas, blurredBackgroundDrawable.getPaddedBounds());
        }
        if (needDrawInAppKeyboard) {
            underKeyboardBackgroundDrawable.draw(canvas);
        }

        super.dispatchDraw(canvas);
    }

    /** The union shader is skipped while the chat opens: the separate surfaces draw instead. */
    public boolean glassUnionPaused;

    private boolean drawIosGlassGroup(Canvas canvas, float visibility) {
        if (glassUnionPaused || Build.VERSION.SDK_INT < 33 || !canvas.isHardwareAccelerated() || iosGlassGroupFailed
                || (!liquidTouchAllowed() && !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS))) return false;
        if (iosGlassGroup == null) {
            iosGlassGroup = LiquidGlassInputGroup.acquirePrepared(iosGroupMembers.length, onIosGlassGroupReady);
            if (iosGlassGroup == null) return false;
        }
        iosGroupMembers[0] = iosSideDrawables[0];
        iosGroupMembers[1] = blurredBackgroundDrawable;
        iosGroupMembers[2] = iosSideDrawables[1];
        try {
            for (int i = 0; i < 3; i++) {
                BlurredBackgroundDrawable drawable = iosGroupMembers[i];
                if (drawable == null) return false;
                RectF bounds = iosSurfaceBounds[i];
                drawable.setAlpha(blurredBackgroundDrawable.getAlpha());
                drawable.setBounds(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
                iosGroupBounds[i].set(drawable.getPaddedBounds());
                LiquidTouchEffect effect = iosLiquidEffects == null || !liquidTouchAllowed() ? null : iosLiquidEffects[i];
                if (effect != null) {
                    effect.setBounds(bounds.left + dp(7), bounds.top + dp(7), bounds.right - dp(7), bounds.bottom - dp(7));
                    effect.mapBounds(iosGroupBounds[i], iosGroupBounds[i]);
                }
                LiquidTouchEffect.updateBackground(drawable, effect, 0f, 0f);
                // Source capture discovers visible regions through the registered drawables.
                // Keep them participating even though the union replaces their final draw.
                if (!drawable.hasDisplayList()) drawable.updateDisplayList();
                iosGroupAlpha[i] = i == 1 ? 1f : visibility * (i == 2 ? 1f - iosComposer.getIosInputProgress() : 1f);
            }
            iosGlassGroup.draw(canvas, iosGroupMembers, iosGroupBounds, iosGroupAlpha,
                    liquidTouchAllowed() ? iosLiquidEffects : null);
            return true;
        } catch (RuntimeException error) {
            // Unsupported driver/shader: retain the independent glass surfaces.
            FileLog.e(error);
            iosGlassGroupFailed = true;
            iosGlassGroup = null;
            return false;
        }
    }

    @Override
    protected boolean drawChild(@NonNull Canvas canvas, View child, long drawingTime) {
        if (child == inputIslandBubbleContainer) liquidPressAnimations.sync(child, liquidTouchAllowed());
        boolean channelSurfaces = false;
        if (child == inputIslandBubbleContainer) {
            for (int i = 0; i < inputIslandBubbleContainer.getChildCount(); i++) {
                View item = inputIslandBubbleContainer.getChildAt(i);
                if (item instanceof ChatActivityChannelButtonsLayout && item.getVisibility() == VISIBLE) {
                    channelSurfaces = true;
                    ((ChatActivityChannelButtonsLayout) item).setLiquidCenterEffect(
                            liquidTouchAllowed() ? liquidTouch : null,
                            inputIslandBubbleContainer.getX() + item.getX(),
                            inputIslandBubbleContainer.getY() + item.getY());
                    if (liquidTouch != null) liquidTouch.setContentView(item);
                }
            }
            if (!channelSurfaces && liquidTouch != null) liquidTouch.setContentView(null);
        }
        final int liquidSave = child == inputIslandBubbleContainer && iosComposer == null && !channelSurfaces && liquidTouchAllowed() ? liquidTouch.begin(canvas) : -1;
        final boolean needClip = child == inAppKeyboardBubbleContainer;
        if (needClip) {
            canvas.save();
            canvas.clipPath(underKeyboardBackgroundDrawable.getPath());
        }

        final boolean result = super.drawChild(canvas, child, drawingTime);
        if (needClip) {
            canvas.restore();
        }

        if (liquidSave != -1) canvas.restoreToCount(liquidSave);
        return result;
    }





    private BlurredBackgroundWithFadeDrawable backgroundWithFadeDrawable;

    public void setBackgroundWithFadeDrawable(BlurredBackgroundWithFadeDrawable backgroundWithFadeDrawable) {
        this.backgroundWithFadeDrawable = backgroundWithFadeDrawable;
    }

    private float blurredBottomHeight;
    public void setBlurredBottomHeight(float height) {
        if (blurredBottomHeight != height) {
            blurredBottomHeight = height;
            checkDrawableBounds();
        }
    }

    private float bubbleInputTranlationY;
    public void setInputBubbleTranslationY(float translationY) {
        this.bubbleInputTranlationY = translationY;
        invalidate();
    }

    private int inputBubbleBaseAlpha = 255;
    private float inputBubbleExtraAlpha = 1f;

    /** Extra multiplier for the input island (New Voice preview splits it into separate islands). */
    public void setInputBubbleExtraAlpha(float extraAlpha) {
        if (inputBubbleExtraAlpha != extraAlpha) {
            inputBubbleExtraAlpha = extraAlpha;
            if (blurredBackgroundDrawable != null) {
                blurredBackgroundDrawable.setAlpha((int) (inputBubbleBaseAlpha * inputBubbleExtraAlpha));
            }
            invalidate();
        }
    }

    public void setInputBubbleAlpha(int alpha) {
        inputBubbleBaseAlpha = alpha;
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.setAlpha((int) (alpha * inputBubbleExtraAlpha));
            for (BlurredBackgroundDrawable drawable : iosSideDrawables) if (drawable != null) drawable.setAlpha((int) (alpha * inputBubbleExtraAlpha));
        }

    }

    private void checkDrawableBounds() {
        if (backgroundWithFadeDrawable == null) {
            return;
        }

        final int width = getMeasuredWidth();
        final int height = getMeasuredHeight();
        final int top = Math.max(0, height - Math.round(blurredBottomHeight));
        final Rect oldBounds = backgroundWithFadeDrawable.getBounds();
        if (oldBounds.top != top || oldBounds.right != width || oldBounds.bottom != height) {
            backgroundWithFadeDrawable.setBounds(0, top, width, height);
            fadeView.invalidate();
        }
    }


    private boolean captured;

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getAction();

        if (action == MotionEvent.ACTION_DOWN) {
            final int x = (int) event.getX();
            final int y = (int) event.getY();

            captured = blurredBackgroundDrawable != null && blurredBackgroundDrawable.getAlpha() == 255 && blurredBackgroundDrawable.getBounds().contains(x, y)
                || underKeyboardBackgroundDrawable != null && underKeyboardBackgroundDrawable.getBounds().contains(x, y);

        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            captured = false;
        }

        return captured;
    }
}
