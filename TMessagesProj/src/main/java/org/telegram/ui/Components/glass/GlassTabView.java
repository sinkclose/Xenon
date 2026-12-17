package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.RawRes;
import androidx.annotation.StringRes;
import androidx.core.graphics.ColorUtils;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.core.math.MathUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.DocumentObject;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.PremiumGradient;
import org.telegram.ui.Components.RLottieDrawable;
import org.telegram.ui.Components.RLottieImageView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.MainTabsLayout;

import me.vkryl.android.AnimatorUtils;
import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import zxc.iconic.xenon.helpers.MainTabsUiHelper;

public class GlassTabView extends FrameLayout implements MainTabsLayout.Tab, FactorAnimator.Target, Theme.Colorable {
    private final TextView textView;
    private final RLottieImageView imageView;
    private BackupImageView backupImageView;
    private Theme.ResourcesProvider resourcesProvider;
    public int radiusOverride = -1;
    private final Paint paintCounterBackground = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final AnimatedTextView.AnimatedTextDrawable counter;

    private static final int ANIMATOR_ID_IS_SELECTED = 0;
    private static final int ANIMATOR_ID_COUNTER_VISIBLE = 1;
    private static final int ANIMATOR_ID_COUNTER_ERROR = 2;

    private final BoolAnimator isSelectedAnimator = new BoolAnimator(ANIMATOR_ID_IS_SELECTED, this, AnimatorUtils.DECELERATE_INTERPOLATOR, 320);
    private final BoolAnimator isHasCounterAnimator = new BoolAnimator(ANIMATOR_ID_COUNTER_VISIBLE, this, CubicBezierInterpolator.EASE_OUT_QUINT, 380);
    private final BoolAnimator isHasCounterErrorAnimator = new BoolAnimator(ANIMATOR_ID_COUNTER_ERROR, this, CubicBezierInterpolator.EASE_OUT_QUINT, 380);
    private int colorSelected;
    private int colorSelectedText;
    private int colorDefault;
    private boolean usePremiumCounter;
    private boolean useMainTabSelectedIndicator;
    private boolean liquidMainTabStyle;
    private boolean horizontalNavigation;
    private float navigationSelection;
    private SpringAnimation navigationSelectionSpring;
    private RippleDrawable navigationRipple;
    private final RectF navigationIndicator = new RectF();

    public void setMaterial3Horizontal(boolean horizontal) {
        if (horizontalNavigation != horizontal) {
            horizontalNavigation = horizontal;
            requestLayout();
        }
    }

    private void setNavigationSelected(boolean selected, boolean animated) {
        float target = selected ? 1f : 0f;
        if (navigationSelectionSpring == null) {
            navigationSelectionSpring = new SpringAnimation(new FloatValueHolder(navigationSelection));
            // ShortNavigationBar's NavigationItem uses Expressive DefaultSpatial.
            navigationSelectionSpring.setSpring(new SpringForce(target).setDampingRatio(0.8f).setStiffness(380f));
            navigationSelectionSpring.setMinimumVisibleChange(0.01f);
            navigationSelectionSpring.addUpdateListener((animation, value, velocity) -> {
                navigationSelection = value;
                invalidate();
            });
        }
        if (animated && isAttachedToWindow()) {
            navigationSelectionSpring.animateToFinalPosition(target);
        } else {
            navigationSelectionSpring.cancel();
            navigationSelection = target;
            navigationSelectionSpring.setStartValue(target).setStartVelocity(0f);
            invalidate();
        }
    }

    private void ensureNavigationRipple() {
        if (navigationRipple == null) {
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(Color.WHITE);
            mask.setCornerRadius(dp(20));
            navigationRipple = new RippleDrawable(ColorStateList.valueOf(Color.TRANSPARENT), null, mask);
            navigationRipple.setCallback(this);
            navigationRipple.setState(getDrawableState());
        }
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (navigationRipple != null) navigationRipple.setState(getDrawableState());
    }

    @Override
    public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (navigationRipple != null) navigationRipple.setHotspot(x, y);
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return who == navigationRipple || super.verifyDrawable(who);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseLensIcons();
        if (fontWeightAnimator != null) fontWeightAnimator.cancel();
        if (navigationSelectionSpring != null) navigationSelectionSpring.cancel();
        navigationSelection = isTabSelected() ? 1f : 0f;
        if (navigationSelectionSpring != null) {
            navigationSelectionSpring.setStartValue(navigationSelection).setStartVelocity(0f);
        }
        if (navigationRipple != null) {
            navigationRipple.setState(new int[0]);
            navigationRipple.jumpToCurrentState();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (navigationRipple != null) navigationRipple.setState(getDrawableState());
    }

    private TabAnimation tabAnimation;
    private TLRPC.TL_attachMenuBot tabAnimationBot;

    private final TextPaint defaultTextPaint;
    private boolean showTitle = true;

    public GlassTabView(@NonNull Context context) {
        super(context);
        imageView = new RLottieImageView(context);
        imageView.setColorFilter(new PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN));

        textView = new TextView(context);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
        textView.setSingleLine();
        textView.setLines(1);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
        textView.setGravity(Gravity.CENTER);

        defaultTextPaint = new TextPaint(textView.getPaint());

        addView(imageView, LayoutHelper.createFrame(44, 44, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, -6, 0, 0));
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 28.33f, 0, 0));

        counter = new AnimatedTextView.AnimatedTextDrawable();
        counter.setTypeface(AndroidUtilities.bold());
        counter.setCallback(this);
        counter.setGravity(Gravity.CENTER);
        counter.setTextColor(Color.WHITE);
        counter.setTextSize(dp(10));
    }

    private boolean hasVisualWidth;
    private float visualWidth;
    public void setVisualWidth(float width) {
        hasVisualWidth = true;
        if (visualWidth != width) {
            visualWidth = width;
            checkVisualWidth();
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        checkVisualWidth();
    }

    private void checkVisualWidth() {
        if (hasVisualWidth) {
            final float offset = (visualWidth - getMeasuredWidth()) / 2f;
            imageView.setTranslationX(offset);
            textView.setTranslationX(offset);
        }
    }

    private static final RectF tmpRectF = new RectF();

    private boolean hasGestureSelectedOverride;
    private float gestureSelectedOverride;
    private boolean skipDrawSelector;

    public void setGestureSelectedOverride(float gestureSelectedOverride, boolean allow) {
        this.gestureSelectedOverride = gestureSelectedOverride;
        this.hasGestureSelectedOverride = allow;
        invalidate();
    }

    public void setSkipDrawSelector(boolean skipDrawSelector) {
        if (this.skipDrawSelector != skipDrawSelector) {
            this.skipDrawSelector = skipDrawSelector;
            invalidate();
        }
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        drawTabFrame(canvas, null, false);
    }

    // The lens can intersect two slots at once. Each plane needs its own
    // endpoints, independent of the selected destination and animation clock.
    private final RLottieDrawable[] lensIcons = new RLottieDrawable[2];
    private TabAnimation lensAnimation;
    private final TextPaint lensLabel = new TextPaint();

    private void releaseLensIcons() {
        for (int i = 0; i < lensIcons.length; i++) {
            if (lensIcons[i] != null) {
                lensIcons[i].recycle(true);
                lensIcons[i] = null;
            }
        }
        lensAnimation = null;
    }

    private RLottieDrawable lensIcon(boolean filled) {
        if (lensAnimation != tabAnimation) {
            releaseLensIcons();
            lensAnimation = tabAnimation;
        }
        if (tabAnimation == null || tabAnimation.iconStatic != -1) return null;
        int index = filled ? 1 : 0;
        if (lensIcons[index] == null) {
            int res = filled ? tabAnimation.iconToFilled : tabAnimation.iconToOutline;
            RLottieDrawable icon = new RLottieDrawable(res, dp(24), dp(24), false, null);
            icon.setMasterParent(getParent() instanceof View parent ? parent : this);
            int frame = iconEndpoint(tabAnimation, filled, icon.getFramesCount());
            icon.setCustomEndFrame(frame);
            icon.setCurrentFrame(frame, true);
            icon.setAllowDecodeSingleFrame(true);
            lensIcons[index] = icon;
        }
        return lensIcons[index];
    }

    private static int iconEndpoint(TabAnimation animation, boolean filled, int frames) {
        if (animation.endFrameMid != -1) return filled ? animation.endFrameMid : 0;
        return filled || animation.iconToFilled != animation.iconToOutline ? (int) (frames * .99f) : 0;
    }

    private void drawLensChild(Canvas canvas, View child, boolean filled) {
        RLottieDrawable icon = child == imageView ? lensIcon(filled) : null;
        if (child != textView && (icon == null || !icon.hasBitmap())) {
            drawChild(canvas, child, getDrawingTime());
            return;
        }
        int save = canvas.save();
        canvas.translate(child.getLeft(), child.getTop());
        canvas.concat(child.getMatrix());
        if (child.getAlpha() < 1f) canvas.saveLayerAlpha(null, Math.round(255 * child.getAlpha()));
        if (child == textView) {
            lensLabel.set(textView.getPaint());
            if (zxc.iconic.xenon.helpers.TypefaceHelper.supportsRoundedTypeface()) {
                lensLabel.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(filled ? 800 : 500, false));
            } else {
                lensLabel.setTypeface(filled ? AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_EXTRA_BOLD)
                        : zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
            }
            lensLabel.setTextAlign(Paint.Align.CENTER);
            int width = Math.max(0, child.getWidth() - child.getPaddingLeft() - child.getPaddingRight());
            CharSequence label = TextUtils.ellipsize(textView.getText(), lensLabel, width, TextUtils.TruncateAt.END);
            canvas.drawText(label, 0, label.length(), child.getPaddingLeft() + width * .5f, textView.getBaseline(), lensLabel);
        } else {
            int size = Math.min(child.getWidth(), child.getHeight());
            int left = (child.getWidth() - size) / 2, top = (child.getHeight() - size) / 2;
            icon.setBounds(left, top, left + size, top + size);
            icon.draw(canvas);
        }
        canvas.restoreToCount(save);
    }

    public void drawTabFrame(Canvas canvas, Paint foreground, boolean filled) {
        final float viewWidth = hasVisualWidth ? visualWidth : getWidth();
        final float selectedFactor = useMainTabSelectedIndicator ? navigationSelection
                : hasGestureSelectedOverride ? gestureSelectedOverride : isSelectedAnimator.getFloatValue();
        if (foreground == null && selectedFactor > 0 && !skipDrawSelector) {
            final float alpha;
            if (useMainTabSelectedIndicator) {
                alpha = MathUtils.clamp(navigationSelection, 0f, 1f);
            } else {
                alpha = AnimatorUtils.DECELERATE_INTERPOLATOR.getInterpolation(selectedFactor);
            }
            if (useMainTabSelectedIndicator) {
                MainTabsUiHelper.applyTabSelectedIndicatorColor(paintCounterBackground,
                        MainTabsUiHelper.getNavigationColors(resourcesProvider).indicator, alpha);
                MainTabsUiHelper.setNavigationIndicatorBounds(tmpRectF, viewWidth, getHeight(),
                        horizontalNavigation, showTitle, textView.getMeasuredWidth());
            } else {
                boolean liquidSelector = liquidMainTabStyle && zxc.iconic.xenon.NekoConfig.liquidChatElements;
                int selectorColor = liquidSelector
                        ? (Theme.isCurrentThemeDark() ? Color.WHITE : Color.BLACK) : colorSelected;
                paintCounterBackground.setColor(Theme.multAlpha(selectorColor,
                        (liquidSelector ? 0.1f : 0.09f) * alpha));
                tmpRectF.set(0, 0, viewWidth, getHeight());
            }
            final float r = Math.min(tmpRectF.width(), tmpRectF.height()) / 2f;
            final float selectedBackgroundScaleX = (useMainTabSelectedIndicator ? MainTabsUiHelper.getSelectedBackgroundScaleX(true, selectedFactor) : 1f) * MathUtils.clamp(attachScale, 0, 1);
            final float selectedBackgroundScaleY = (useMainTabSelectedIndicator ? MainTabsUiHelper.getSelectedBackgroundScaleY(true, selectedFactor) : 1f) * MathUtils.clamp(attachScale, 0, 1);
            canvas.save();
            canvas.scale(selectedBackgroundScaleX, selectedBackgroundScaleY, tmpRectF.centerX(), tmpRectF.centerY());
            canvas.drawRoundRect(tmpRectF, r, r, paintCounterBackground);
            canvas.restore();
        }

        if (useMainTabSelectedIndicator) {
            MainTabsUiHelper.setNavigationIndicatorBounds(navigationIndicator, viewWidth, getHeight(),
                    horizontalNavigation, showTitle, textView.getMeasuredWidth());
            ensureNavigationRipple();
            navigationRipple.setBounds(Math.round(navigationIndicator.left), Math.round(navigationIndicator.top),
                    Math.round(navigationIndicator.right), Math.round(navigationIndicator.bottom));
            navigationRipple.draw(canvas);
        }

        final float hasCounter = (usePremiumCounter ? 1f : isHasCounterAnimator.getFloatValue()) * attachScale;
        final boolean saveLayer = hasCounter > 0;
        if (saveLayer) {
            canvas.saveLayer(0, 0, viewWidth, getHeight(), null);
        }

        if (foreground == null) {
            super.dispatchDraw(canvas);
        } else {
            // Keep photos and the numeric badge in their native colors.
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() != VISIBLE) continue;
                int save = child == backupImageView ? -1 : canvas.saveLayer(null, foreground);
                drawLensChild(canvas, child, filled);
                if (save >= 0) canvas.restoreToCount(save);
            }
        }

        if (hasCounter > 0) {
            canvas.save();

            final float gap = dpf2(1.33f);
            final float cx = useMainTabSelectedIndicator ? imageView.getX() + imageView.getWidth() / 2f + dpf2(11)
                    : viewWidth / 2f + dpf2(11);
            final float cy = useMainTabSelectedIndicator ? imageView.getY() + dpf2(6)
                    : MainTabsUiHelper.getMainTabCounterCenterY(false);
            final float height = dpf2(16);
            final float width = Math.max(height, counter.getCurrentWidth() + dp(8));
            final float rOuter = dpf2(9.333f);
            final float rInner = dpf2(8f);
            tmpRectF.set(
                    cx - width / 2f - gap,
                    cy - height / 2f - gap,
                    cx + width / 2f + gap,
                    cy + height / 2f + gap
            );

            canvas.scale(hasCounter, hasCounter, cx, cy);
            canvas.drawRoundRect(tmpRectF, rOuter, rOuter, Theme.PAINT_CLEAR);
            tmpRectF.inset(gap, gap);

            if (usePremiumCounter) {
                if (premiumStarDrawable == null) {
                    premiumStarDrawable = getContext().getResources().getDrawable(R.drawable.star).mutate();
                }

                PremiumGradient.getInstance().updateMainGradientMatrix(0, 0, dp(96), dp(16), 0, 0);
                canvas.drawRoundRect(tmpRectF, rInner, rInner, PremiumGradient.getInstance().getMainGradientPaint());
                int x = (int)(cx - dpf2(7f));
                int y = (int)(cy - dpf2(7f));
                premiumStarDrawable.setBounds(x, y, x + dp(14), y + dp(14));
                premiumStarDrawable.draw(canvas);
            } else {
                paintCounterBackground.setColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_telegram_color), Theme.getColor(Theme.key_fill_RedNormal), isHasCounterErrorAnimator.getFloatValue()));
                canvas.drawRoundRect(tmpRectF, rInner, rInner, paintCounterBackground);
                counter.setBounds(tmpRectF);
                counter.draw(canvas);
            }
            canvas.restore();
        }

        if (saveLayer) {
            canvas.restore();
        }
    }

    private Drawable premiumStarDrawable;

    public void setCounter(String text, boolean isError, boolean animated) {
        counter.setText(text, animated);
        isHasCounterAnimator.setValue(!TextUtils.isEmpty(text), animated);
        isHasCounterErrorAnimator.setValue(isError, animated);
    }

    public void setPremiumBadge(boolean usePremiumBadge) {
        usePremiumCounter = usePremiumBadge;
    }

    private android.animation.ValueAnimator fontWeightAnimator;
    private float fontSelection;
    private float fontSelectionTarget = -1f;

    private void updateFontSelection(boolean selected, boolean animated) {
        if (!zxc.iconic.xenon.helpers.TypefaceHelper.supportsRoundedTypeface()) return;
        float target = selected ? 1f : 0f;
        // Selection callbacks may repeat during a page transition; keep the original deadline.
        if (animated && fontSelectionTarget == target && fontWeightAnimator != null && fontWeightAnimator.isRunning()) return;
        fontSelectionTarget = target;
        if (fontWeightAnimator != null) fontWeightAnimator.cancel();
        if (animated && isAttachedToWindow()) {
            fontWeightAnimator = android.animation.ValueAnimator.ofFloat(fontSelection, target);
            fontWeightAnimator.setDuration(300);
            fontWeightAnimator.setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT);
            fontWeightAnimator.addUpdateListener(animation -> {
                fontSelection = (float) animation.getAnimatedValue();
                applyRoundedFontWeight();
            });
            fontWeightAnimator.start();
        } else {
            fontSelection = target;
            applyRoundedFontWeight();
        }
    }

    private void applyRoundedFontWeight() {
        int weight = Math.round(500 + 300 * fontSelection);
        textView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(weight, false));
        invalidate();
    }

    public void setSelected(boolean selected, boolean animated) {
        if (useMainTabSelectedIndicator) {
            super.setSelected(selected);
            isSelectedAnimator.setValue(selected, false);
            setNavigationSelected(selected, animated);
            updateColors();
        } else {
            isSelectedAnimator.setValue(selected, animated && !(liquidMainTabStyle && zxc.iconic.xenon.NekoConfig.liquidChatElements));
        }
        checkPlayAnimation(animated);
        updateFontSelection(selected, animated);
        if (zxc.iconic.xenon.helpers.TypefaceHelper.supportsRoundedTypeface()) return;

        if (useMainTabSelectedIndicator) {
            textView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(500, false));
        } else if (!selected) {
            textView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
        } else {
            textView.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_EXTRA_BOLD));
        }
    }

    public boolean isTabSelected() {
        return isSelectedAnimator.getValue();
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_IS_SELECTED) {
            applyColors();
        }
        invalidate();
    }

    private boolean needUpdateBackupViewColor;

    private void applyColors() {
        final MainTabsUiHelper.NavigationColors navigationColors = useMainTabSelectedIndicator
                ? MainTabsUiHelper.getNavigationColors(resourcesProvider) : null;
        final int color = navigationColors != null ? (isTabSelected() ? navigationColors.icon : navigationColors.inactive)
                : ColorUtils.blendARGB(colorDefault, colorSelected, isSelectedAnimator.getFloatValue());
        final int colorText = navigationColors != null ? (isTabSelected() ? navigationColors.label : navigationColors.inactive)
                : ColorUtils.blendARGB(colorDefault, colorSelectedText, isSelectedAnimator.getFloatValue());
        if (navigationColors != null) {
            ensureNavigationRipple();
            navigationRipple.setColor(ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 26)));
        }

        final PorterDuffColorFilter filter = new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN);
        if (backupImageView != null && needUpdateBackupViewColor) {
            backupImageView.setColorFilter(filter);
            backupImageView.invalidate();
        }
        imageView.setColorFilter(filter);
        textView.setTextColor(colorText);
    }

    @Override
    public void updateColors() {
        // every theme frame: applyColors allocates a color filter, so only when a color changed
        if (colorDefault != Theme.getColor(Theme.key_glass_tabUnselected, resourcesProvider) ||
            colorSelected != Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider) ||
            colorSelectedText != Theme.getColor(Theme.key_glass_tabSelectedText, resourcesProvider)) {
            updateColorsLottie();
        }
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_glass_tabUnselected);
        colors.add(Theme.key_glass_tabSelected);
        colors.add(Theme.key_glass_tabSelectedText);
    }

    public void updateColorsLottie() {
        colorDefault = Theme.getColor(Theme.key_glass_tabUnselected, resourcesProvider);
        colorSelected = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        colorSelectedText = Theme.getColor(Theme.key_glass_tabSelectedText, resourcesProvider);
        applyColors();
        invalidate();
    }


    private boolean lastIsSelected;
    private int lastIconAnimationRaw;
    private long lastBotIconId;
    /**
     * The attach strip's tabs (views that are rebound and re-attached): a state set without an animation shows its
     * final frame at once and never plays, also when the view is attached again.
     */
    private boolean iconJumpsWithoutAnimation;
    /** The icon rests at the final frame of the selected state {@code restingSelected} (see showIconStateNow). */
    private boolean iconAtRest;
    private boolean restingSelected;

    private void checkPlayAnimation(boolean animated) {
        final boolean isSelected = isSelectedAnimator.getValue();

        if (tabAnimationBot !=  null) {
            boolean animatedIcon = true;
            TLRPC.TL_attachMenuBotIcon icon = MediaDataController.getAnimatedAttachMenuBotIcon(tabAnimationBot, isSelected);
            if (icon == null) {
                icon = MediaDataController.getStaticAttachMenuBotIcon(tabAnimationBot);
                animatedIcon = false;
            }
            if (icon != null && icon.icon != null) {
                TLRPC.Document iconDoc = icon.icon;
                if (lastBotIconId != icon.icon.id) {
                    String filter = "24_24" + (animatedIcon && !animated || true ? "_lastframe" : "");
                    backupImageView.setImage(
                        ImageLocation.getForDocument(iconDoc), filter,
                        ImageLocation.getForDocument(iconDoc), filter,
                        animatedIcon ? null : DocumentObject.getSvgThumb(iconDoc, Theme.key_windowBackgroundGray, 1f),
                        tabAnimationBot
                    );
                    lastBotIconId = iconDoc.id;
                }
            } else {
                backupImageView.clearImage();
            }
            applyColors();
            return;
        }

        if (tabAnimation == null) {
            return;
        }

        if (tabAnimation.iconStatic != -1) {
            imageView.setImageResource(tabAnimation.iconStatic);
            applyColors();
            return;
        }

        if (!animated && iconJumpsWithoutAnimation) {
            showIconStateNow(isSelected);
            return;
        }
        iconAtRest = false;

        final int animationToSet = isSelected ?
            tabAnimation.iconToFilled : tabAnimation.iconToOutline;

        if (tabAnimation.endFrameMid != -1) {
            boolean update = lastIsSelected != isSelected;
            if (lastIconAnimationRaw != animationToSet) {
                lastIconAnimationRaw = animationToSet;
                imageView.setAnimation(animationToSet, 24, 24);
                update = true;
            }

            if (update) {
                final RLottieDrawable drawable = imageView.getAnimatedDrawable();
                if (drawable == null) {
                    return;
                }

                if (isSelected) {
                    drawable.setCustomEndFrame(tabAnimation.endFrameMid);
                    if (drawable.getCurrentFrame() >= tabAnimation.endFrameEnd - 2) {
                        drawable.setCurrentFrame(0, false);
                    }
                    if (drawable.getCurrentFrame() <= tabAnimation.endFrameMid) {
                        drawable.start();
                    } else {
                        drawable.setCurrentFrame(tabAnimation.endFrameMid);
                    }
                } else {
                    if (drawable.getCurrentFrame() >= tabAnimation.endFrameMid - 1) {
                        drawable.setCustomEndFrame(tabAnimation.endFrameEnd - 1);
                        drawable.start();
                    } else {
                        drawable.setCustomEndFrame(0);
                        drawable.setCurrentFrame(0);
                    }
                }
            }
            lastIsSelected = isSelected;
            return;
        }

        if (tabAnimation.iconToFilled != tabAnimation.iconToOutline) {
            if (lastIconAnimationRaw != animationToSet) {
                lastIconAnimationRaw = animationToSet;

                imageView.setAnimation(animationToSet, 24, 24);
                imageView.getAnimatedDrawable().setPlayInDirectionOfCustomEndFrame(false);
                if (animated) {
                    imageView.getAnimatedDrawable().setCurrentFrame(0);
                    imageView.playAnimation();
                } else {
                    imageView.getAnimatedDrawable().setProgress(0.99f);
                }
            }
            return;
        }

        boolean update = lastIsSelected != isSelected;
        if (imageView.getAnimatedDrawable() == null) {
            imageView.setAnimation(tabAnimation.iconToFilled, 24, 24);
            update = true;
        }

        final RLottieDrawable drawable = imageView.getAnimatedDrawable();
        if (drawable == null) {
            return;
        }

        if (update || !animated) {
            lastIsSelected = isSelected;
            // Keep the decoded icon and reverse from its current frame when a
            // sliding gesture changes direction before the animation finishes.
            drawable.setPlayInDirectionOfCustomEndFrame(true);
            drawable.setCustomEndFrame(isSelected ? drawable.getFramesCount() : 0);
            if (animated) {
                drawable.setCurrentFrame(drawable.getCurrentFrame(), true, true);
                imageView.playAnimation();
            } else {
                imageView.stopAnimation();
                drawable.setCurrentFrame(isSelected ? Math.max(0, drawable.getFramesCount() - 1) : 0);
            }
        }
    }

    /**
     * The icon at the final frame of {@code selected}'s state, at once: a running animation stops, nothing plays (also
     * not when the view is attached again). Only the state shown decides the frame, never what the view showed before.
     */
    private void showIconStateNow(boolean selected) {
        final RLottieDrawable shown = imageView.getAnimatedDrawable();
        if (iconAtRest && restingSelected == selected && shown != null && !shown.isRunning()) {
            imageView.stopAnimation();
            return;
        }
        final int res = selected ? tabAnimation.iconToFilled : tabAnimation.iconToOutline;
        // a new drawable: no frame of an animation that ran on the old one can land after this
        imageView.clearAnimationDrawable();
        imageView.setAnimation(res, 24, 24);
        imageView.stopAnimation();
        final RLottieDrawable drawable = imageView.getAnimatedDrawable();
        if (drawable != null) {
            final int frame = iconEndpoint(tabAnimation, selected, drawable.getFramesCount());
            drawable.setPlayInDirectionOfCustomEndFrame(false);
            drawable.setCustomEndFrame(frame);
            if (frame > 0) {
                drawable.setCurrentFrame(frame, false);
            }
        }
        lastIconAnimationRaw = res;
        lastIsSelected = selected;
        iconAtRest = true;
        restingSelected = selected;
        applyColors();
    }

    public static GlassTabView createMainTab(Context context, Theme.ResourcesProvider resourcesProvider, TabAnimation tabAnimation, @StringRes int stringRes) {
        GlassTabView tab = new GlassTabView(context);
        tab.resourcesProvider = resourcesProvider;
        tab.tabAnimation = tabAnimation;
        tab.textView.setText(LocaleController.getString(stringRes));
        tab.checkPlayAnimation(false);
        tab.imageView.setLayoutParams(LayoutHelper.createFrame(24, 24, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 4, 0, 0));
        tab.colorDefault = Theme.getColor(Theme.key_glass_tabUnselected, resourcesProvider);
        tab.colorSelected = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        tab.colorSelectedText = Theme.getColor(Theme.key_glass_tabSelectedText, resourcesProvider);
        tab.applyColors();
        return tab;
    }

    public static GlassTabView createAvatar(Context context, Theme.ResourcesProvider resourcesProvider, int currentAccount, @StringRes int stringRes) {
        GlassTabView tab = new GlassTabView(context);
        tab.resourcesProvider = resourcesProvider;
        tab.textView.setText(LocaleController.getString(stringRes));
        tab.imageView.setVisibility(GONE);

        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(UserConfig.getInstance(currentAccount).getClientUserId());
        AvatarDrawable avatarDrawable = new AvatarDrawable(user);

        BackupImageView backupImageView = new BackupImageView(context);
        backupImageView.setForUserOrChat(user, avatarDrawable);
        backupImageView.setRoundRadius(dp(11));
        tab.backupImageView = backupImageView;

        tab.addView(backupImageView, LayoutHelper.createFrame(22, 22, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 5, 0, 0));
        tab.colorDefault = Theme.getColor(Theme.key_glass_tabUnselected, resourcesProvider);
        tab.colorSelected = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        tab.colorSelectedText = Theme.getColor(Theme.key_glass_tabSelectedText, resourcesProvider);
        tab.applyColors();
        return tab;
    }

    public void setMainTabStyle() {
        liquidMainTabStyle = !MainTabsUiHelper.isMaterial3NavigationBar();
        if (liquidMainTabStyle) setStateListAnimator(null);
        if (MainTabsUiHelper.isMaterial3NavigationBar()) {
            useMainTabSelectedIndicator = true;
            MainTabsUiHelper.applyMaterial3MainTabStyle(textView);
            updateFontSelection(isTabSelected(), false);
            if (!zxc.iconic.xenon.helpers.TypefaceHelper.supportsRoundedTypeface()) {
                textView.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM));
            }
            defaultTextPaint.set(textView.getPaint());
            setNavigationSelected(isTabSelected(), false);
            ensureNavigationRipple();
            updateColors();
            requestLayout();
        }
    }

    private void layoutNavigationContent(int width, int height) {
        final boolean horizontal = horizontalNavigation && showTitle;
        int labelWidth = horizontal ? Math.min((int) Math.ceil(measureTextWidth()), Math.max(0, width - dp(60))) : width;
        int labelHeight = dp(horizontal ? 20 : 16);
        int labelTop = horizontal ? (height - labelHeight) / 2 : dp(42);
        int contentLeft = (width - dp(24 + 4) - labelWidth) / 2;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        FrameLayout.LayoutParams label = (FrameLayout.LayoutParams) textView.getLayoutParams();
        label.width = labelWidth;
        label.height = labelHeight;
        label.gravity = Gravity.LEFT | Gravity.TOP;
        label.topMargin = labelTop;
        label.leftMargin = horizontal ? (rtl ? contentLeft : contentLeft + dp(28)) : 0;
        textView.setLayoutParams(label);
        textView.setVisibility(showTitle ? VISIBLE : GONE);
        textView.setAlpha(showTitle ? 1f : 0f);
        layoutNavigationIcon(imageView, width, height, 24, horizontal, rtl, contentLeft, labelWidth);
        layoutNavigationIcon(backupImageView, width, height, 22, horizontal, rtl, contentLeft, labelWidth);
    }

    private void layoutNavigationIcon(View icon, int width, int height, int sizeDp,
            boolean horizontal, boolean rtl, int contentLeft, int labelWidth) {
        if (icon == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) icon.getLayoutParams();
        lp.width = lp.height = dp(sizeDp);
        lp.gravity = Gravity.LEFT | Gravity.TOP;
        lp.leftMargin = horizontal ? (rtl ? contentLeft + labelWidth + dp(4) : contentLeft) + dp((24 - sizeDp) / 2)
                : (width - lp.width) / 2;
        lp.topMargin = horizontal || !showTitle ? (height - lp.height) / 2
                : dp(10) + dp((24 - sizeDp) / 2);
        icon.setTranslationY(0f);
        icon.setLayoutParams(lp);
    }

    public void updateUserAvatar(int currentAccount) {
        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(UserConfig.getInstance(currentAccount).getClientUserId());
        AvatarDrawable avatarDrawable = new AvatarDrawable(user);
        backupImageView.setForUserOrChat(user, avatarDrawable);
    }

    public static GlassTabView createAttachTab(Context context, Theme.ResourcesProvider resourcesProvider) {
        GlassTabView tab = new GlassTabView(context);
        tab.resourcesProvider = resourcesProvider;
        tab.iconJumpsWithoutAnimation = true;
        tab.selfMeasure = true;
        tab.textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        tab.textView.setPadding(dp(8), 0, dp(8), 0);
        tab.checkPlayAnimation(false);
        tab.imageView.setLayoutParams(LayoutHelper.createFrame(24, 24, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 4, 0, 0));
        tab.colorDefault = Theme.getColor(Theme.key_glass_tabUnselected, resourcesProvider);
        tab.colorSelected = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        tab.colorSelectedText = Theme.getColor(Theme.key_glass_tabSelectedText, resourcesProvider);
        tab.applyColors();
        return tab;
    }

    public static GlassTabView createAttachBotTab(Context context, Theme.ResourcesProvider resourcesProvider) {
        GlassTabView tab = new GlassTabView(context);
        tab.resourcesProvider = resourcesProvider;
        tab.selfMeasure = true;
        tab.textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        tab.textView.setPadding(dp(8), 0, dp(8), 0);
        tab.imageView.setVisibility(GONE);
        tab.checkPlayAnimation(false);
        tab.backupImageView = new BackupImageView(context);
        tab.addView(tab.backupImageView, LayoutHelper.createFrame(24, 24, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 4, 0, 0));
        tab.colorDefault = Theme.getColor(Theme.key_glass_tabUnselected, resourcesProvider);
        tab.colorSelected = Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider);
        tab.colorSelectedText = Theme.getColor(Theme.key_glass_tabSelectedText, resourcesProvider);
        tab.applyColors();
        return tab;
    }

    public BackupImageView getBackupImageView() {
        return backupImageView;
    }

    private boolean selfMeasure;
    private int additionalWidth;

    public void setAdditionalWidth(int additionalWidth) {
        this.additionalWidth = additionalWidth;
        this.selfMeasure = true;
    }

    public float measureAttachTabWidth() {
        final float textWidth = measureTextWidth();
        final float padding = lerp(dpf2(16), dp(8), MathUtils.clamp((textWidth - dp(40)) / dp(16), 0, 1));
        return Math.min(dp(84), (int) (textWidth + padding * 2));
    }

    public float attachScale = 1;
    public void setAttachScale(float scale) {
        textView.setScaleX(scale);
        textView.setScaleY(scale);
        imageView.setScaleX(scale);
        imageView.setScaleY(scale);
        if (backupImageView != null) {
            backupImageView.setScaleX(scale);
            backupImageView.setScaleY(scale);
        }
        attachScale = scale;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (useMainTabSelectedIndicator) {
            layoutNavigationContent(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
        }
        if (selfMeasure) {
            final int width = (int) (measureAttachTabWidth()) + additionalWidth;
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec);
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    @Override
    public float measureTextWidth() {
        return defaultTextPaint.measureText(textView.getText().toString());
    }

    private TextPaint scaledTextPaint;

    @Override
    public float measureTextWidth(float textSizeDp) {
        if (scaledTextPaint == null) {
            scaledTextPaint = new TextPaint(defaultTextPaint);
        }
        if (useMainTabSelectedIndicator) scaledTextPaint.setLetterSpacing(textSizeDp >= 14f ? 0.00714286f : 0.04166667f);
        scaledTextPaint.setTextSize(useMainTabSelectedIndicator
                ? TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeDp, getResources().getDisplayMetrics()) : dp(textSizeDp));
        return scaledTextPaint.measureText(textView.getText().toString());
    }

    @Override
    public void setTextSizeDp(float textSizeDp) {
        if (useMainTabSelectedIndicator) textView.setLetterSpacing(textSizeDp >= 14f ? 0.00714286f : 0.04166667f);
        final float px = useMainTabSelectedIndicator
                ? TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeDp, getResources().getDisplayMetrics()) : dp(textSizeDp);
        if (textView.getTextSize() != px) {
            textView.setTextSize(useMainTabSelectedIndicator ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, textSizeDp);
            defaultTextPaint.set(textView.getPaint());
        }
    }

    private enum TabAnimationType {
        LOTTIE,
        STATIC
    }

    public enum TabAnimation {
        CONTACTS(R.raw.tab_contacts),
        NEWS(R.raw.tab_news),
        CALLS(R.raw.tab_calls),
        CHATS(R.raw.tab_chats),
        SETTINGS(R.raw.tab_settings),
        FEED(R.raw.tab_article),

        CHECKLIST(R.raw.tab_checklist, R.raw.tab_checklist_reverse),
        COLORS(R.raw.tab_colors, R.raw.tab_colors_reverse),
        FILES(R.raw.tab_files, R.raw.tab_files_reverse),
        GALLERY(R.raw.tab_gallery, R.raw.tab_gallery_reverse),
        GIFT(R.raw.tab_gift, R.raw.tab_gift_reverse),
        LOCATION(R.raw.tab_location, R.raw.tab_location_reverse),
        STICKER(R.raw.tab_sticker, R.raw.tab_sticker_reverse),
        EMOJI(R.raw.tab_emoji, R.raw.tab_emoji_reverse),
        MODELS(R.raw.tab_models, R.raw.tab_models_reverse),
        MUSIC(R.raw.tab_music, R.raw.tab_music_reverse),
        POLL(R.raw.tab_poll, R.raw.tab_poll_reverse),
        SYMBOLS(R.raw.tab_symbols, R.raw.tab_symbols_reverse),
        REPLIES(R.raw.tab_reply, R.raw.tab_reply_reverse),
        WALLET(R.raw.tab_wallet, R.raw.tab_wallet_reverse),
        LINK(TabAnimationType.STATIC, R.drawable.tabs_link_24),
        ARTICLE(R.raw.tab_article, R.raw.tab_article_reverse),
        GRAM(R.raw.gram, R.raw.gram_reverse),

        BOOSTS(R.raw.boosts, 25, 49),
        MONETIZATION(R.raw.monetize, 19, 45),
        STORIES_SAVED(R.raw.msg_stories_saved, 20, 40),
        STORIES_ARCHIVE(R.raw.msg_stories_archive);

        public final @RawRes int iconToFilled;
        public final @RawRes int iconToOutline;
        public final @DrawableRes int iconStatic;
        public final int endFrameMid, endFrameEnd;

        TabAnimation(int iconRes, int endFrameMid, int endFrameEnd) {
            this.iconToFilled = iconRes;
            this.iconToOutline = iconRes;
            this.endFrameMid = endFrameMid;
            this.endFrameEnd = endFrameEnd;
            this.iconStatic = -1;
        }

        TabAnimation(TabAnimationType type, int icon) {
            if (type == TabAnimationType.LOTTIE) {
                this.iconToFilled = icon;
                this.iconToOutline = icon;
                this.iconStatic = -1;
            } else {
                this.iconStatic = icon;
                this.iconToFilled = -1;
                this.iconToOutline = -1;
            }
            this.endFrameMid = -1;
            this.endFrameEnd = -1;
        }

        TabAnimation(int iconRes) {
            this.iconToFilled = iconRes;
            this.iconToOutline = iconRes;
            this.endFrameMid = -1;
            this.endFrameEnd = -1;
            this.iconStatic = -1;
        }

        TabAnimation(int iconToFilled, int iconToOutline) {
            this.iconToFilled = iconToFilled;
            this.iconToOutline = iconToOutline;
            this.endFrameMid = -1;
            this.endFrameEnd = -1;
            this.iconStatic = -1;
        }
    }

    public void setTabAnimation(TabAnimation animation) {
        tabAnimation = animation;
        tabAnimationBot = null;
        lastIconAnimationRaw = 0;
        lastBotIconId = 0;
        iconAtRest = false;
        imageView.clearAnimationDrawable();
        checkPlayAnimation(false);
    }

    public void setText(CharSequence text) {
        textView.setText(text);
    }


    private AvatarDrawable avatarDrawable;

    public void setAttachBot(TLRPC.User user, TLRPC.TL_attachMenuBot bot, int currentAccount) {
        if (user == null || bot == null) {
            return;
        }
        tabAnimation = null;
        tabAnimationBot = bot;
        lastIconAnimationRaw = 0;
        lastBotIconId = 0;
        textView.setText(bot.short_name);

        backupImageView.setRoundRadius(0);
        backupImageView.setSize(dp(24), dp(24));
        backupImageView.setLayoutParams(LayoutHelper.createFrame(24, 24, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 4, 0, 0));
        needUpdateBackupViewColor = true;
        checkPlayAnimation(false);
        applyColors();
        invalidate();
    }

    public void setAttachBotUser(TLRPC.User user, int currentAccount) {
        if (user == null) {
            return;
        }
        tabAnimation = null;
        tabAnimationBot = null;
        lastIconAnimationRaw = 0;
        lastBotIconId = 0;

        textView.setText(ContactsController.formatName(user.first_name, user.last_name));
        if (avatarDrawable == null) {
            avatarDrawable = new AvatarDrawable();
        }
        avatarDrawable.setInfo(currentAccount, user);
        backupImageView.setForUserOrChat(user, avatarDrawable);
        backupImageView.setSize(-1, -1);
        backupImageView.setRoundRadius(dp(11.33f));
        backupImageView.setLayoutParams(LayoutHelper.createFrame(22, 22, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 5, 0, 0));
        backupImageView.setColorFilter(null);
        needUpdateBackupViewColor = false;
        invalidate();
    }

    public void onPreBind() {

    }

    public void setShowTitle(boolean show) {
        setShowTitle(show, false);
    }

    public void setShowTitle(boolean show, boolean animated) {
        showTitle = show;
        if (useMainTabSelectedIndicator) {
            textView.animate().cancel();
            textView.setTranslationY(0f);
            requestLayout();
            invalidate();
            return;
        }
        int gravity = show ? (Gravity.CENTER_HORIZONTAL | Gravity.TOP) : Gravity.CENTER;

        animateIconLayoutToState(imageView, gravity, show ? dp(4) : 0, animated, show);
        animateIconLayoutToState(backupImageView, gravity, show ? dp(5) : 0, animated, show);

        textView.animate().cancel();
        if (!animated) {
            textView.setVisibility(show ? VISIBLE : GONE);
            textView.setAlpha(show ? 1f : 0f);

            textView.setTranslationY(0f);
            return;
        }

        if (show) {
            textView.setVisibility(VISIBLE);
            textView.setAlpha(0f);
            textView.setTranslationY(dp(2));
            textView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                    .start();
        } else {
            textView.setAlpha(1f);
            textView.setTranslationY(0f);
            textView.animate()
                    .alpha(0f)
                    .translationY(-dp(2))
                    .setDuration(160)
                    .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                    .withEndAction(() -> {
                        if (!showTitle) {
                            textView.setVisibility(GONE);
                            textView.setTranslationY(0f);
                        }
                    })
                    .start();
        }
    }

    private void animateIconLayoutToState(View iconView, int gravity, int topMargin, boolean animated, boolean targetShowState) {
        if (iconView == null || !(iconView.getLayoutParams() instanceof FrameLayout.LayoutParams layoutParams)) {
            return;
        }

        iconView.animate().cancel();

        final float oldY = iconView.getY();
        layoutParams.gravity = gravity;
        layoutParams.topMargin = topMargin;
        iconView.setLayoutParams(layoutParams);

        if (!animated) {
            iconView.setTranslationY(0f);
            return;
        }

        iconView.post(() -> {
            if (showTitle != targetShowState || iconView.getParent() == null) {
                return;
            }

            final float deltaY = oldY - iconView.getY();
            iconView.setTranslationY(deltaY);
            iconView.animate()
                    .translationY(0f)
                    .setDuration(targetShowState ? 180 : 160)
                    .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                    .start();
        });
    }
}
