package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;


import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedLinearLayout;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.glass.GlassTabView;

import zxc.iconic.xenon.helpers.MainTabsUiHelper;
import zxc.iconic.xenon.helpers.LiquidNavigationMath;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.utils.glass.source.GlassSource;

import java.util.HashSet;
import java.util.Set;

import me.vkryl.android.animator.ListAnimator;
import me.vkryl.android.util.ClickHelper;

@SuppressLint("ViewConstructor")
/** The tab bar's glass pill floats over the content: a menu's item lifted out of the content passes under it. */
public class MainTabsLayout extends AnimatedLinearLayout implements ItemOptions.ScrimOccluder {

    @Override
    public void getScrimOcclusions(Utilities.Callback<Path> shapes) {
        if (getBackground() instanceof BlurredBackgroundDrawable) shapes.run(((BlurredBackgroundDrawable) getBackground()).getPath());
    }


    private final Theme.ResourcesProvider resourcesProvider;

    public MainTabsLayout(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setClipChildren(false);
        setClipToPadding(false);
    }

    private static final float[] PASS_TEXT_SIZES_DP = {12f, 12f, 10f};
    private static final int[] PASS_PADDINGS_DP = {16, 8, 4};

    private int maxWidthPx;
    private int navigationContentInset;
    private boolean swipeSelectionEnabled = true;

    public void setSwipeSelectionEnabled(boolean enabled) {
        if (!enabled && swipeSelectionEnabled) resetLiquidGesture();
        swipeSelectionEnabled = enabled;
    }

    public void setMaxWidth(int maxWidthPx) {
        if (this.maxWidthPx != maxWidthPx) {
            this.maxWidthPx = maxWidthPx;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        final int height = MeasureSpec.getSize(heightMeasureSpec);
        final int tabHeight = height - getPaddingTop() - getPaddingBottom();

        if (maxWidthPx > 0 && width > maxWidthPx) {
            width = maxWidthPx;
        }

        final int maxTotalWidthForTabs = width - getPaddingLeft() - getPaddingRight();
        final int minTotalWidthForTabs = Math.min(dp(320), maxTotalWidthForTabs);

        final boolean m3 = zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar();
        if (m3) {
            measureMaterial3Tabs(width, height, tabHeight);
            return;
        }
        navigationContentInset = 0;
        if (zxc.iconic.xenon.NekoConfig.iosBottomBar) {
            measureTabTexts(10f);
            shortLabels = visibleChildCount >= 4 && visibleChildCount <= 5 && biggestTabTextWidth <= dp(42);
        }
        measureTabTexts(12f);
        // Preserve the original compact width, then distribute it into equal slots.
        float preferredWidth = 0;
        for (int i = 0; i < getChildCount(); i++) {
            if (isViewVisible(getChildAt(i))) preferredWidth += tabsTextWidth[i] + dp(32);
        }
        int contentWidth = Math.min(maxTotalWidthForTabs, Math.round(preferredWidth));
        if (!zxc.iconic.xenon.NekoConfig.dynamicTabSize && visibleChildCount > 0) {
            contentWidth = Math.max(minTotalWidthForTabs, contentWidth);
        }
        // Every label must fit its own equal slot, not the sum of all label widths.
        int chosenPass = PASS_TEXT_SIZES_DP.length - 1;
        for (int pass = 0; pass < PASS_TEXT_SIZES_DP.length; pass++) {
            measureTabTexts(PASS_TEXT_SIZES_DP[pass]);
            if (biggestTabTextWidth + dp(PASS_PADDINGS_DP[pass] * 2)
                    <= contentWidth / Math.max(1, visibleChildCount)) {
                chosenPass = pass;
                break;
            }
        }
        applyPassTextSize(chosenPass);
        int left = 0;
        int remaining = visibleChildCount;
        int remainingWidth = contentWidth;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int itemWidth = isViewVisible(child) && remaining > 0 ? remainingWidth / remaining : 0;
            tabsWidth[i] = itemWidth;
            tabsLeftPos[i] = left;
            if (isViewVisible(child)) {
                left += itemWidth;
                remainingWidth -= itemWidth;
                remaining--;
            }
            child.measure(MeasureSpec.makeMeasureSpec(itemWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(0, tabHeight), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(left + getPaddingLeft() + getPaddingRight(), height);
        calculateTotalSizesAfterMeasure();
    }

    private void measureMaterial3Tabs(int width, int height, int tabHeight) {
        navigationContentInset = 0;
        final int available = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        final boolean horizontal = MainTabsUiHelper.useHorizontalItems(available);
        final float textSize = horizontal ? 14f : 12f;
        measureTabTexts(textSize);
        if (visibleChildCount == 0) {
            setMeasuredDimension(width, height);
            calculateTotalSizesAfterMeasure();
            return;
        }
        int contentWidth = available;
        if (horizontal && visibleChildCount < 6) {
            // ShortNavigationBar Centered arrangement: grow for long labels.
            float padding = (100 - 10 * (visibleChildCount + 3)) / 200f;
            contentWidth = Math.min(available, Math.max(Math.round(available * (1 - 2 * padding)),
                    (biggestTabTextWidth + dp(60)) * visibleChildCount));
        }
        navigationContentInset = (available - contentWidth) / 2;
        int left = getPaddingLeft() + navigationContentInset;
        int remaining = visibleChildCount;
        int remainingWidth = contentWidth;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!isViewVisible(child)) {
                tabsWidth[i] = 0;
                continue;
            }
            int itemWidth = remainingWidth / remaining;
            tabsWidth[i] = itemWidth;
            tabsLeftPos[i] = left;
            left += itemWidth;
            remainingWidth -= itemWidth;
            remaining--;
            if (child instanceof GlassTabView) {
                ((GlassTabView) child).setMaterial3Horizontal(horizontal);
                ((GlassTabView) child).setTextSizeDp(textSize);
            }
            child.measure(MeasureSpec.makeMeasureSpec(itemWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(0, tabHeight), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
        calculateTotalSizesAfterMeasure();
    }

    public interface Tab {
        float measureTextWidth();
        default float measureTextWidth(float textSizeDp) { return measureTextWidth(); }
        default void setTextSizeDp(float textSizeDp) {}
    }



    // fills tabsTextWidth[] and return visible child count;

    private float[] tabsTextWidth;
    private float[] tabsTextWidthWithMargin;
    private int[] tabsWeight;
    private int[] tabsWidth;

    private int[] tabsLeftPos;


    private int visibleChildCount;
    private int biggestTabTextWidth;

    private void measureTabTexts(float textSizeDp) {
        final int childCount = getChildCount();
        if (tabsTextWidth == null || tabsTextWidth.length < childCount) {
            tabsTextWidth = new float[childCount];
            tabsTextWidthWithMargin = new float[childCount];
            tabsWeight = new int[childCount];
            tabsLeftPos = new int[childCount];
            tabsWidth = new int[childCount];
        }

        float maxTabWidthF = 0;
        int index = 0;

        for (int a = 0; a < childCount; a++) {
            final View child = getChildAt(a);
            if (!isViewVisible(child)) {
                tabsTextWidth[a] = -1;
                continue;
            }

            final float tabWidth;
            if (child instanceof MainTabsLayout.Tab) {
                tabWidth = ((MainTabsLayout.Tab) child).measureTextWidth(textSizeDp);
            } else {
                tabWidth = 0;
            }

            tabsTextWidth[a] = tabWidth;
            maxTabWidthF = Math.max(maxTabWidthF, tabWidth);
            index++;
        }

        biggestTabTextWidth = (int) Math.ceil(maxTabWidthF);
        visibleChildCount = index;
    }

    private void applyPassTextSize(int pass) {
        final float textSizeDp = PASS_TEXT_SIZES_DP[pass];
        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            if (child instanceof MainTabsLayout.Tab) {
                ((MainTabsLayout.Tab) child).setTextSizeDp(textSizeDp);
            }
        }
    }

    @Override
    protected void setChildVisibilityFactor(View view, float factor) {
        final float s = lerp(0.7f, 1f, factor);
        view.setAlpha(factor);
        view.setScaleX(s);
        view.setScaleY(s);
        if (MainTabsUiHelper.isMaterial3NavigationBar()) {
            view.setTranslationX(view.getTranslationX() + navigationContentInset);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        checkVisualWidth();
        float slot = getChildrenCenterSpan() / Math.max(1, visibleChildCount - 1);
        selectedTabPositionX.setMinimumVisibleChange(Math.max(0.001f, slot * 0.001f / 0.75f));
    }

    @Override
    protected void onItemsChanged() {
        super.onItemsChanged();
        checkVisualWidth();
    }

    private void checkVisualWidth() {
        for (int a = 0, N = getEntriesCount(); a < N; a++) {
            final ListAnimator.Entry<Holder> entry = getEntry(a);
            final float width = entry.getRectF().width();
            ((GlassTabView) entry.item.view).setVisualWidth(width);
        }
    }








    public void setTabSelected(View tab, boolean animated) {
        View previous = findSelectedTab();
        if (!animated && drawCustomSelector && !isInLongPress) resetLiquidGesture();
        if (swipeSelectionEnabled && useControlLens()
                && !isInLongPress && animated && isAttachedToWindow()
                && previous != null && tab != null && previous != tab && isViewVisible(tab)) {
            if (!drawCustomSelector) animatedLongSelectedViewCenterX = getCenterX(previous);
            AndroidUtilities.cancelRunOnUIThread(restoreDrawSelector);
            setSkipDrawSelector(true);
            // Retarget the existing springs even while the previous capsule is shrinking.
            animateLiquidPress();
            moveCapsule(getCenterX(tab), false);
            AndroidUtilities.runOnUIThread(restoreDrawSelector, 16);
        }
        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            if (child instanceof GlassTabView) {
                ((GlassTabView) child).setSelected(child == tab, animated);
            }
        }
    }

    private View findSelectedTab() {
        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }

            if (child instanceof GlassTabView) {
                if (((GlassTabView) child).isTabSelected()) {
                    return child;
                }
            }
        }
        return null;
    }

    // The iOS capsule lifts for at least 220 ms and releases within 8 dp of its target.
    private final Runnable restoreDrawSelector = new Runnable() {
        @Override public void run() {
            if (!drawCustomSelector || isInLongPress || liquidTouchDown) return;
            if (!liquidReleasing) {
                if (android.os.SystemClock.uptimeMillis() < liftUntil) {
                    AndroidUtilities.runOnUIThread(this, 16);
                    return;
                }
                float threshold = useControlLens() ? dp(8)
                        : Math.max(0.1f, getChildrenCenterSpan() * 0.025f);
                if (Math.abs(animatedLongSelectedViewCenterX
                        - selectedTabPositionX.getSpring().getFinalPosition()) > threshold) {
                    AndroidUtilities.runOnUIThread(this, 16);
                    return;
                }
                liquidReleasing = true;
                liquidPress.animateToFinalPosition(0f);
                liquidScaleX.animateToFinalPosition(1f);
                liquidScaleY.animateToFinalPosition(1f);
            }
            if (selectedTabPositionX.isRunning() || widthSpring.isRunning() || liquidPress.isRunning()
                    || liquidScaleX.isRunning() || liquidScaleY.isRunning()) {
                AndroidUtilities.runOnUIThread(this, 16);
            } else {
                setSkipDrawSelector(false);
            }
        }
    };

    private boolean drawCustomSelector;
    private void setSkipDrawSelector(boolean skipDrawSelector) {
        drawCustomSelector = skipDrawSelector;
        if (skipDrawSelector) liquidReleasing = false;
        if (drawCustomSelector) {
            selectorPaint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_glass_tabSelected, resourcesProvider), 0.09f));
        }
        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }

            if (child instanceof GlassTabView) {
                ((GlassTabView) child).setSkipDrawSelector(skipDrawSelector);
            }
        }
        invalidate();
    }







    private final RectF liquidBounds = new RectF();
    private final Path liquidClip = new Path();
    private final Paint liquidLight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix liquidLightMatrix = new Matrix();
    private final RadialGradient liquidSpotlight = new RadialGradient(0, 0, 1,
            Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP);
    private zxc.iconic.xenon.helpers.IosBottomSearchView searchSurface;

    public void setSearchSurface(zxc.iconic.xenon.helpers.IosBottomSearchView surface) {
        if (searchSurface != surface) {
            searchSurface = surface;
            invalidate();
        }
    }

    private final org.telegram.ui.Components.blur3.drawable.GlassRimRenderer flatEdge = new org.telegram.ui.Components.blur3.drawable.GlassRimRenderer();
    private final org.telegram.ui.Components.ControlLensMotion loupe = new org.telegram.ui.Components.ControlLensMotion();
    private float puff, pressX, touchAnchor;
    // Both floating tab layouts use the same lens. Material navigation keeps its own indicator.
    private boolean useControlLens() {
        return zxc.iconic.xenon.NekoConfig.liquidChatElements && !MainTabsUiHelper.isMaterial3NavigationBar();
    }

    private boolean panelDragging;
    private final Paint lensIcons = new Paint(), outsideIcons = new Paint();
    private int activeIcon, inactiveIcon;
    private boolean drawingLensIcons, renderingIos;
    private org.telegram.ui.Components.NativeTabLens iosLens;

    @Override
    protected boolean drawChild(Canvas canvas, View child, long time) {
        if ((!renderingIos && (!drawCustomSelector || !useControlLens() || liquidPressProgress <= 0)) ||
                !(child instanceof GlassTabView tab))
            return super.drawChild(canvas, child, time);
        boolean inside = drawingLensIcons;
        int color = Theme.getColor(inside ? Theme.key_glass_tabSelected : Theme.key_glass_tabUnselected, resourcesProvider);
        Paint paint = inside ? lensIcons : outsideIcons;
        if (color != (inside ? activeIcon : inactiveIcon)) {
            if (inside) activeIcon = color; else inactiveIcon = color;
            paint.setColorFilter(new android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN));
        }
        int save = canvas.save();
        float referenceScale = inside ? LiquidNavigationMath.contentScale(liquidPressProgress) : 1;
        canvas.translate((visualCenter(getCenterX(child)) - getCenterX(child)) / referenceScale, 0);
        if (inside && renderingIos) {
            float scale = (1 + .16f * liquidPressProgress) / referenceScale;
            canvas.scale(scale, scale, getCenterX(child), child.getY() + child.getHeight() / 2f);
        }
        canvas.translate(child.getLeft(), child.getTop());
        canvas.concat(child.getMatrix());
        if (child.getAlpha() < 1f) canvas.saveLayerAlpha(null, Math.round(255 * child.getAlpha()));
        tab.drawTabFrame(canvas, paint, inside);
        canvas.restoreToCount(save);
        return true;
    }
    private final SpringAnimation puffSpring = liquidSpring(0, .625f, 575f, value -> puff = value);

    private void puffPanel(boolean pressed) {
        float length = platterWidth();
        float f = length < 120 ? 0 : Math.min(1, (length - 44) / 116);
        float omega = 6.283185f / (pressed ? .262f + .052f * f : .40f - .04f * f);
        puffSpring.getSpring().setDampingRatio(pressed ? .625f : .375f + .225f * f).setStiffness(omega * omega);
        puffSpring.animateToFinalPosition(pressed ? 1f : 0f);
    }

    private float platterWidth() {
        return Math.max(1, (getWidth() - 2 * MainTabsUiHelper.getBackgroundInset()) / AndroidUtilities.density);
    }

    private float barScale() {
        if (!useControlLens())
            return LiquidNavigationMath.panelScale(liquidPressProgress, getWidth(), dp(16));
        float length = platterWidth();
        float expansion = length < 120 ? 16 : 16 - 12 * Math.min(1, Math.max(0, (58f - 44) / 116));
        return 1 + expansion * puff / length;
    }

    private boolean drawJoinedSurface(Canvas canvas) {
        return searchSurface != null && getBackground() instanceof BlurredBackgroundDrawable panel
                && searchSurface.drawJoined(canvas, panel, puff, barScale());
    }

    private BlurredBackgroundDrawable liquidLens;
    private BlurredBackgroundDrawable liquidBackdrop;
    private RenderNode liquidForegroundNode;
    private float lastLiquidLensRadius = Float.NaN;
    private boolean liquidTouchDown;
    private long liftUntil;
    private float liquidPressProgress, liquidWidthScale = 1f, liquidHeightScale = 1f;
    private float liquidVelocity, gestureStartX;
    private View gestureInitialTab;
    private boolean liquidReleasing;

    public void setLiquidLens(BlurredBackgroundDrawable drawable) {
        if (liquidLens != null) liquidLens.setCallback(null);
        lastLiquidLensRadius = Float.NaN;
        drawable.setLiquidGlassSamplePadding(dp(16));
        liquidBackdrop = drawable; // Its factory tracks the panel's position in the content source.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // a drawable owner: the lens is recorded into a render node, with the liquid glass effect
            final class CombinedSource implements GlassSource, org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory.DrawableOwner {
                @Override public BlurredBackgroundDrawable createDrawable() {
                    return new BlurredBackgroundDrawable(this);
                }
                @Override public void prepareToDraw() {
                    liquidBackdrop.getSource().prepareToDraw();
                }
                @Override public void draw(Canvas canvas, float l, float t, float r, float b) {
                    drawLiquidCapture(canvas, l, t, r, b);
                }
            }
            BlurredBackgroundDrawable lens = new CombinedSource().createDrawable();
            lens.setColorProvider(org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.topPanel(resourcesProvider));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens.setFollowGlassStyleLens();
            }
            lens.setThickness(dp(10));
            lens.setLiquidGlassSamplePadding(dp(16));
            lens.setIntensity(1f);
            liquidLens = lens;
        } else {
            liquidLens = drawable;
        }
        liquidLens.setCallback(this);
    }

    private void drawLiquidCapture(Canvas canvas, float l, float t, float r, float b) {
        float ox = liquidBackdrop.getSourceOffsetX(), oy = liquidBackdrop.getSourceOffsetY();
        canvas.save();
        clipOutBar(canvas);
        canvas.translate(-ox, -oy);
        liquidBackdrop.getSource().drawWithBlurOpacity(canvas, l + ox, t + oy, r + ox, b + oy, 1f);
        canvas.restore();
        canvas.save();
        drawLiquidBarBackground(canvas);
        canvas.scale(barScale(), barScale(), getWidth() / 2f, getHeight() / 2f);
        drawLiquidForegroundFrame(canvas);
        canvas.restore();
    }

    private void animateLiquidPress() {
        if (useControlLens() && !liquidTouchDown && !isInLongPress) return;
        liquidReleasing = false;
        boolean ios = useControlLens();
        liquidPress.getSpring().setStiffness(ios ? 631.65468f : 1000f);
        liquidScaleX.getSpring().setStiffness(ios ? 631.65468f : 250f).setDampingRatio(ios ? 1f : .6f);
        liquidScaleY.getSpring().setStiffness(ios ? 631.65468f : 250f).setDampingRatio(ios ? 1f : .7f);
        liquidPress.animateToFinalPosition(1f);
        liquidScaleX.animateToFinalPosition(ios ? 1f : 78f / 56f);
        liquidScaleY.animateToFinalPosition(ios ? 1f : 78f / 56f);
    }

    private boolean shortLabels;
    private float capsuleWidth;

    // GlassBottomBar.navigationTabGeometry. Xenon keeps equal hit slots, with
    // visual centers inset so the two outside capsules end at the panel padding.
    static float indicatorWidth(float available, int count, boolean shortLabels) {
        if (count < 2) return available;
        if (shortLabels && (count == 4 || count == 5)) {
            float inset = count == 4 ? 24 : 15;
            float inner = available + 8 - 2 * inset;
            int gaps = count - 1;
            float outset = inset - 4;
            float w = (inner - count * 54) / gaps < 14
                    ? (available - 20) / count + 20
                    : Math.max(Math.min(54, (inner - 2 * gaps) / count), inner / count - outset) + 2 * outset;
            return Math.min(available, Math.max(1, w));
        }
        float max = 2 * (available - (count - 1) * 18) / (count + 1);
        return Math.min(available, Math.max(1, Math.min(max, Math.max(75, available / count))));
    }

    private float iosWidth() {
        float available = Math.max(1, getWidth() - getPaddingLeft() - getPaddingRight());
        return indicatorWidth(available / AndroidUtilities.density, visibleChildCount, shortLabels) * AndroidUtilities.density;
    }

    private float visualCenter(float x) {
        if (visibleChildCount < 2) return x;
        float available = getWidth() - getPaddingLeft() - getPaddingRight();
        float half = getWidth() * .5f;
        float span = available - available / visibleChildCount;
        return span > 0 ? half + (x - half) * (available - iosWidth()) / span : x;
    }

    private final SpringAnimation widthSpring = liquidSpring(0, .85f, 109.66f, v -> capsuleWidth = v);

    private void moveCapsule(float x, boolean tracking) {
        if (useControlLens()) {
            if (!drawCustomSelector || capsuleWidth <= 0 || !widthSpring.isRunning() && liquidPressProgress == 0) {
                capsuleWidth = iosWidth();
                widthSpring.setStartValue(capsuleWidth).setStartVelocity(0);
            }
            widthSpring.getSpring().setStiffness(tracking ? 438.65f : 109.66f);
            widthSpring.animateToFinalPosition(iosWidth());
            selectedTabPositionX.getSpring().setDampingRatio(.85f).setStiffness(tracking ? 986.96f : 246.74f);
        } else {
            selectedTabPositionX.getSpring().setDampingRatio(1f).setStiffness(1000f);
        }
        if (tracking && useControlLens() && panelDragging) {
            // Track the finger directly. The spring takes over for the final snap.
            selectedTabPositionX.cancel();
            animatedLongSelectedViewCenterX = x;
            selectedTabPositionX.setStartValue(x).setStartVelocity(0f);
            invalidate();
        } else {
            selectedTabPositionX.animateToFinalPosition(x);
        }
    }

    private void beginLiquidPress(float x, float y) {
        if (MainTabsUiHelper.isMaterial3NavigationBar()) return;
        View selected = findSelectedTab();
        View touched = findChildUnder(this, x, y);
        if (selected == null || touched == null || tabsWithIgnoreClick.contains(touched)) return;
        gestureStartX = x;
        if (touched != selected && !useControlLens()) return;
        gestureInitialTab = selected;
        touchAnchor = Math.max(-.5f, Math.min(.5f, (x - getCenterX(touched)) / Math.max(1, touched.getWidth())));
        liquidTouchDown = true;
        if (useControlLens()) {
            requestDisallowInterceptTouchEvent(true);
            puffPanel(true);
            // Give the first rendered frame a head start without restarting a reversing spring.
            if (!liquidPress.isRunning() && liquidPressProgress == 0f) {
                liquidPressProgress = .08f;
                liquidPress.setStartValue(liquidPressProgress).setStartVelocity(9f);
            }
        }
        liftUntil = useControlLens() ? android.os.SystemClock.uptimeMillis() + 220 : 0;
        AndroidUtilities.cancelRunOnUIThread(restoreDrawSelector);
        if (!drawCustomSelector) {
            selectedTabPositionX.cancel();
            animatedLongSelectedViewCenterX = getCenterX(selected);
            selectedTabPositionX.setStartValue(animatedLongSelectedViewCenterX).setStartVelocity(0f);
        }
        setSkipDrawSelector(true);
        animateLiquidPress();
        moveCapsule(getCenterX(touched), useControlLens());
    }

    @Override protected boolean verifyDrawable(@NonNull Drawable drawable) {
        return drawable == liquidLens || super.verifyDrawable(drawable);
    }

    private SpringAnimation liquidSpring(float initial, float damping, float stiffness,
            java.util.function.Consumer<Float> update) {
        SpringAnimation spring = new SpringAnimation(new FloatValueHolder(initial));
        spring.setSpring(new SpringForce(initial).setDampingRatio(damping).setStiffness(stiffness));
        spring.setMinimumVisibleChange(0.001f / 0.75f);
        spring.addUpdateListener((animation, value, velocity) -> { update.accept(value); invalidate(); });
        return spring;
    }

    private final SpringAnimation liquidVelocitySpring = liquidSpring(0f, 0.5f, 300f, v -> liquidVelocity = v);
    private final SpringAnimation liquidPress = liquidSpring(0f, 1f, 1000f, v -> liquidPressProgress = v);
    private final SpringAnimation liquidScaleX = liquidSpring(1f, 0.6f, 250f, v -> liquidWidthScale = v);
    private final SpringAnimation liquidScaleY = liquidSpring(1f, 0.7f, 250f, v -> liquidHeightScale = v);

    @Override
    public void draw(@NonNull Canvas canvas) {
        boolean ios = useControlLens();
        if (!ios && drawCustomSelector) resetLiquidGesture();
        // The lens draws the panel directly, bypassing View.draw's bounds update.
        if (ios && getBackground() instanceof BlurredBackgroundDrawable panel) {
            panel.setBounds(0, 0, getWidth(), getHeight());
        }
        final boolean glassEnabled = Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated()
                && liquidLens != null && org.telegram.messenger.SharedConfig.chatBlurEnabled()
                && org.telegram.messenger.LiteMode.isEnabled(org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS);
        View resting = ios && !drawCustomSelector ? findSelectedTab() : null;
        if ((!drawCustomSelector && resting == null) || MainTabsUiHelper.isMaterial3NavigationBar()) {
            boolean joined = drawJoinedSurface(canvas);
            int save = canvas.save();
            canvas.scale(barScale(), barScale(), getWidth() / 2f, getHeight() / 2f);
            if (joined) super.dispatchDraw(canvas);
            else super.draw(canvas);
            canvas.restoreToCount(save);
            return;
        }
        final float progress = LiquidNavigationMath.clamp(liquidPressProgress, 0f, 1f);
        final float x = resting == null ? animatedLongSelectedViewCenterX : getCenterX(resting);
        final float cy = (getPaddingTop() + getHeight() - getPaddingBottom()) / 2f;
        final float width = ios ? iosWidth() : getInterpolatedWidthByX(x, this);
        final float height = Math.max(0, getHeight() - getPaddingTop() - getPaddingBottom());
        float w = ios ? (resting == null && capsuleWidth > 0 ? capsuleWidth : width) + dp(16) * progress : width * LiquidNavigationMath.lensScaleX(liquidWidthScale, liquidVelocity, 1f);
        float h = ios ? dp(50) + dp(16) * progress : height * LiquidNavigationMath.lensScaleY(liquidHeightScale, liquidVelocity, 1f);
        float cx = getWidth() * .5f + ((ios ? visualCenter(x) : x) - getWidth() * .5f) * barScale();
        liquidBounds.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        if (ios && loupe.apply(liquidBounds, isInLongPress && panelDragging, progress)) postInvalidateOnAnimation();
        if (ios) liquidBounds.inset((1 - barScale()) * liquidBounds.width() / 2,
                (1 - barScale()) * liquidBounds.height() / 2);
        float radius = Math.min(liquidBounds.width(), liquidBounds.height()) / 2f;
        liquidClip.rewind();
        liquidClip.addRoundRect(liquidBounds, radius, radius, Path.Direction.CW);
        boolean joined = drawJoinedSurface(canvas);
        if (!joined) drawLiquidBarBackground(canvas);
        canvas.save();
        canvas.clipPath(liquidClip, android.graphics.Region.Op.DIFFERENCE);
        float panelScale = barScale();
        canvas.scale(panelScale, panelScale, getWidth() / 2f, cy);
        renderingIos = ios;
        try {
            super.dispatchDraw(canvas);
            canvas.restore();
            if (glassEnabled) {
                drawingLensIcons = true;
                try { recordLiquidForegroundFrame(progress); }
                finally { drawingLensIcons = false; }
                if (ios && Build.VERSION.SDK_INT >= 33) {
                    if (iosLens == null) iosLens = new org.telegram.ui.Components.NativeTabLens();
                    updateLiquidLensBounds(radius);
                    if (iosLens.draw(canvas, liquidBounds, liquidClip, progress,
                            this::drawIosSurface, c -> {
                                c.scale(barScale(), barScale(), getWidth() / 2f, cy);
                                drawLiquidForegroundFrame(c);
                            })) return;
                }
            }
        } finally {
            renderingIos = false;
        }
        // Neutral reference surface: no accent/white fill layered over the panel.
        boolean dark = Theme.isCurrentThemeDark();
        selectorPaint.setColor(dark ? Color.WHITE : Color.BLACK);
        selectorPaint.setAlpha(Math.round(25.5f * (glassEnabled ? 1f - progress : 1f)));
        canvas.drawRoundRect(liquidBounds, radius, radius, selectorPaint);
        if (!glassEnabled) flatEdge.drawFlatCapsule(canvas, liquidBounds, radius);
        if (glassEnabled && progress > 0.001f && width > 0 && height > 0) {
            updateLiquidLensBounds(radius);
            liquidLens.setAlpha(Math.round(255 * progress));
            if (liquidLens instanceof BlurredBackgroundDrawable) {
                ((BlurredBackgroundDrawable) liquidLens).invalidateDisplayList();
            }
            liquidLens.draw(canvas);
            if (!liquidLens.hasDisplayList()) {
                liquidBackdrop.getSource().dispatchOnDrawablesRelativePositionChange();
                postInvalidateOnAnimation();
            }
        }
        selectorPaint.setColor(ios ? Color.WHITE : Color.BLACK);
        selectorPaint.setAlpha(ios ? 0 : Math.round(255f * 0.03f * progress));
        canvas.drawRoundRect(liquidBounds, radius, radius, selectorPaint);
        if (!ios && glassEnabled && !zxc.iconic.xenon.NekoConfig.ios27LiquidGlass && progress > 0.001f && width > 0 && height > 0) {
            liquidLightMatrix.setScale(height * 1.5f, height * 1.5f);
            liquidLightMatrix.postTranslate(x, cy);
            liquidSpotlight.setLocalMatrix(liquidLightMatrix);
            liquidLight.setShader(liquidSpotlight);
            liquidLight.setAlpha(Math.round(38 * progress));
            canvas.drawRoundRect(liquidBounds, radius, radius, liquidLight);
            // The lens shader draws the rim using the configured glare angle.
            liquidLight.setShader(null);
        }
        canvas.save();
        canvas.clipPath(liquidClip);
        if (glassEnabled) {
            // Crossfade sharp contents into the captured contents without double drawing.
            int sharpAlpha = Math.round(255f * (1f - progress));
            if (sharpAlpha > 0) {
                int layer = canvas.saveLayerAlpha(liquidBounds, sharpAlpha);
                drawLiquidForegroundFrame(canvas);
                canvas.restoreToCount(layer);
            }
        } else if (ios) {
            // Use the same selected foreground and slot transforms as the
            // captured lens, without recording a backdrop or creating a shader.
            renderingIos = drawingLensIcons = true;
            try {
                canvas.scale(panelScale, panelScale, getWidth() / 2f, cy);
                drawLiquidForeground(canvas, LiquidNavigationMath.contentScale(progress));
            } finally {
                renderingIos = drawingLensIcons = false;
            }
        } else {
            drawLiquidForeground(canvas, LiquidNavigationMath.contentScale(progress));
        }
        canvas.restore();
    }

    private void drawIosSurface(Canvas canvas) {
        float ox = liquidBackdrop.getSourceOffsetX(), oy = liquidBackdrop.getSourceOffsetY();
        int save = canvas.save();
        clipOutBar(canvas);
        canvas.translate(-ox, -oy);
        liquidBackdrop.getSource().prepareToDraw();
        liquidBackdrop.getSource().drawWithBlurOpacity(canvas, ox - dp(48), oy - dp(48),
                ox + getWidth() + dp(48), oy + getHeight() + dp(48),
                org.telegram.ui.Components.ControlLensMotion.backdropOpacity(liquidPressProgress));
        canvas.restoreToCount(save);
        drawLiquidBarBackground(canvas);
    }

    // The panel already samples the scene. Only the protruding lens needs a separate backdrop.
    private void clipOutBar(Canvas canvas) {
        if (getBackground() instanceof BlurredBackgroundDrawable panel) {
            float scale = barScale();
            float cx = getWidth() * .5f, cy = getHeight() * .5f;
            canvas.scale(scale, scale, cx, cy);
            canvas.clipOutPath(panel.getPath());
            canvas.scale(1f / scale, 1f / scale, cx, cy);
        }
    }

    private void drawLiquidBarBackground(Canvas canvas) {
        Drawable background = getBackground();
        if (background == null) return;
        canvas.save();
        float scale = barScale();
        canvas.scale(scale, scale, getWidth() / 2f, getHeight() / 2f);
        background.draw(canvas);
        canvas.restore();
    }

    private void drawLiquidForeground(Canvas canvas, float scale) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            canvas.save();
            // Same as LocalLiquidBottomTabScale: each slot has its own center.
            canvas.scale(scale, scale, getCenterX(child), child.getY() + child.getHeight() / 2f);
            drawChild(canvas, child, getDrawingTime());
            canvas.restore();
        }
    }

    private void drawLiquidForegroundFrame(Canvas canvas) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && canvas.isHardwareAccelerated()
                && liquidForegroundNode != null && liquidForegroundNode.hasDisplayList()) {
            canvas.drawRenderNode(liquidForegroundNode);
        } else {
            drawLiquidForeground(canvas, LiquidNavigationMath.contentScale(liquidPressProgress));
        }
    }

    private void updateLiquidLensBounds(float radius) {
        liquidLens.setBounds(Math.round(liquidBounds.left), Math.round(liquidBounds.top),
                Math.round(liquidBounds.right), Math.round(liquidBounds.bottom));
        // The factory-registered drawable owns the source capture region. Keep
        // it in sync with the expanded lens, even though only liquidLens draws.
        if (liquidBackdrop != null && liquidBackdrop != liquidLens) {
            liquidBackdrop.setBounds(Math.round(liquidBounds.left), Math.round(liquidBounds.top),
                    Math.round(liquidBounds.right), Math.round(liquidBounds.bottom));
        }
        if (lastLiquidLensRadius != radius) {
            liquidLens.setRadius(radius);
            if (liquidBackdrop != null) liquidBackdrop.setRadius(radius);
            lastLiquidLensRadius = radius;
        }
        if (liquidBackdrop != null && !liquidBackdrop.hasDisplayList()) liquidBackdrop.updateDisplayList();
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private void recordLiquidForegroundFrame(float progress) {
        if (liquidForegroundNode == null) {
            liquidForegroundNode = new RenderNode("MainTabsLiquidForeground");
            liquidForegroundNode.setClipToBounds(false);
        }
        liquidForegroundNode.setPosition(0, 0, getWidth(), getHeight());
        Canvas foreground = liquidForegroundNode.beginRecording();
        try {
            drawLiquidForeground(foreground, LiquidNavigationMath.contentScale(progress));
        } finally {
            liquidForegroundNode.endRecording();
        }
    }

    private float getChildrenCenterSpan() {
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            min = Math.min(min, getCenterX(child));
            max = Math.max(max, getCenterX(child));
        }
        return max >= min ? max - min : 0f;
    }

    final Paint selectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    final SpringAnimation selectedTabPositionOffsetX = new SpringAnimation(this, new FloatPropertyCompat<MainTabsLayout>("selectedTabPositionOffsetX") {
        @Override
        public float getValue(MainTabsLayout object) {
            return object.animatedLongSelectedViewOffsetX;
        }

        @Override
        public void setValue(MainTabsLayout object, float value) {
            object.setLiquidPanelOffsetX(value);
            object.invalidate();
        }
    });
    final SpringAnimation selectedTabPositionX = new SpringAnimation(this, new FloatPropertyCompat<MainTabsLayout>("selectedTabPositionX") {
        @Override
        public float getValue(MainTabsLayout object) {
            return object.animatedLongSelectedViewCenterX;
        }

        @Override
        public void setValue(MainTabsLayout object, float value) {
            object.animatedLongSelectedViewCenterX = value;
            object.invalidate();
        }
    });

    {
        selectedTabPositionOffsetX.setSpring(new SpringForce(0f)
            .setStiffness(300f).setDampingRatio(1f));
        selectedTabPositionX.setSpring(new SpringForce(0f)
            .setDampingRatio(1f).setStiffness(1000f));
        selectedTabPositionX.setMinimumVisibleChange(0.1f);
        liquidVelocitySpring.setMinimumVisibleChange(0.01f / 0.75f);
        selectedTabPositionOffsetX.setMinimumVisibleChange(dp(0.5f) / 0.75f);
        selectedTabPositionX.addUpdateListener((animation, value, velocity) -> {
            if (this.isInLongPress) {
                float range = getChildrenCenterSpan();
                liquidVelocitySpring.animateToFinalPosition(range > 0 ? velocity / range : 0f);
            }
        });
    }

    private float animatedLongSelectedViewCenterX;
    private float animatedLongSelectedViewOffsetX;
    private float panelBaseTranslationX;

    public void setPanelBaseTranslationX(float value) {
        panelBaseTranslationX = value;
        setTranslationX(panelBaseTranslationX + animatedLongSelectedViewOffsetX);
    }

    private void setLiquidPanelOffsetX(float value) {
        animatedLongSelectedViewOffsetX = value;
        setTranslationX(panelBaseTranslationX + animatedLongSelectedViewOffsetX);
    }

    private boolean isInLongPress;
    private View lastLongSelectedView;




    public static View findChildUnder(ViewGroup parent, float x, float y) {
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View child = parent.getChildAt(i);

            if (child.getVisibility() != View.VISIBLE) continue;

            if (x >= child.getLeft() && x <= child.getRight()
                    && y >= child.getTop() && y <= child.getBottom()) {
                return child;
            }
        }
        return null;
    }

    private void checkLongMove(float x_, float y, boolean start, boolean end) {
        final View found = findNearestVisibleChildByX(clampXToChildrenCenters(x_, this), this);
        float offset = useControlLens() && found != null ? touchAnchor * found.getWidth() : 0;
        final float x = clampXToChildrenCenters(x_ - offset, this);
        if (start && gestureInitialTab == null) gestureInitialTab = findSelectedTab();

        if (!end && useControlLens()) {
            moveCapsule(x, true);
            selectedTabPositionOffsetX.animateToFinalPosition(
                    LiquidNavigationMath.panelOffset(x_ - gestureStartX, getWidth(), dp(4)));
        }

        if (found != null) {
            lastLongSelectedView = found;
            setTabSelected(found, true);

            if (end && useControlLens()) {
                liquidVelocitySpring.animateToFinalPosition(0f);
                moveCapsule(getCenterX(found), false);
            }
        }
    }

    private final Set<View> tabsWithIgnoreClick = new HashSet<>();
    public void addTabToIgnoreClick(View v) {
        tabsWithIgnoreClick.add(v);
    }

    private final ClickHelper clickHelper = new ClickHelper(new ClickHelper.Delegate() {
        @Override
        public boolean needClickAt(View view, float x, float y) {
            if (!swipeSelectionEnabled) return false;
            lastLongSelectedView = null;
            final View found = findChildUnder(MainTabsLayout.this, x, y);
            return found != null && !tabsWithIgnoreClick.contains(found);
        }

        @Override public void onClickTouchDown(View view, float x, float y) {
            if (useControlLens()) beginLiquidPress(x, y);
        }

        @Override
        public void onClickAt(View view, float x, float y) {
        }

        @Override
        public boolean needLongPress(float x, float y) {
            return true;
        }

        @Override
        public boolean needLongPressOnSlopMove() {
            return true;
        }

        @Override
        public boolean needCancelTouchBySlopMove() {
            return false;
        }


        @Override
        public boolean onLongPressRequestedAt(View view, float x, float y) {
            if (!useControlLens()) {
                isInLongPress = true;
                checkLongMove(x, y, true, false);
                return true;
            }
            checkPivot(view, x, y);
            if (!drawCustomSelector) {
                View selected = findSelectedTab();
                if (selected != null) {
                    selectedTabPositionX.cancel();
                    animatedLongSelectedViewCenterX = getCenterX(selected);
                    selectedTabPositionX.setStartValue(animatedLongSelectedViewCenterX).setStartVelocity(0f);
                }
            }
            isInLongPress = true;
            animateLiquidPress();
            AndroidUtilities.cancelRunOnUIThread(restoreDrawSelector);
            setSkipDrawSelector(true);
            checkLongMove(x, y, true, false);
            invalidate();
            longTouchStart();
            return true;
        }

        @Override
        public void onLongPressMove(View view, MotionEvent e, float x, float y, float startX, float startY) {
            checkPivot(view, x, y);
            checkLongMove(x, y, false, false);
            invalidate();
        }

        @Override
        public long getLongPressDuration() {
            // Was 0, which made ClickHelper schedule the "hold and slide to switch tabs"
            // gesture essentially instantly on ACTION_DOWN (with slop-cancel disabled via
            // needCancelTouchBySlopMove() == false below). That meant any plain drag/swipe
            // across the tab bar - not just a genuine long-press-and-slide - was interpreted
            // as a request to switch the active tab. Use the standard system long-press
            // timeout so a real hold is required before drag-to-switch engages.
            return android.view.ViewConfiguration.getLongPressTimeout();
        }

        @Override
        public void onLongPressFinish(View view, float x, float y) {
            // ClickHelper.resetTouch also invokes finish on ACTION_CANCEL.
            if (cancellingLiquidTouch) {
                onLongPressCancelled(view, x, y);
                return;
            }
            checkPivot(view, x, y);
            checkLongMove(x, y, false, true);
            isInLongPress = false;
            selectedTabPositionOffsetX.animateToFinalPosition(0f);
            AndroidUtilities.runOnUIThread(restoreDrawSelector, 16);
            if (lastLongSelectedView != null) {
                lastLongSelectedView.performClick();
            }
            lastLongSelectedView = gestureInitialTab = null;
            invalidate();
            longTouchEnd();
        }

        @Override
        public void onLongPressCancelled(View view, float x, float y) {
            checkPivot(view, x, y);
            if (gestureInitialTab != null && gestureInitialTab.getParent() == MainTabsLayout.this) {
                setTabSelected(gestureInitialTab, true);
                if (useControlLens()) {
                    liquidVelocitySpring.animateToFinalPosition(0f);
                    moveCapsule(getCenterX(gestureInitialTab), false);
                }
            }
            isInLongPress = false;
            selectedTabPositionOffsetX.animateToFinalPosition(0f);
            AndroidUtilities.runOnUIThread(restoreDrawSelector, 16);
            gestureInitialTab = null;
            lastLongSelectedView = null;
            invalidate();
            longTouchEnd();
        }

        private void longTouchStart() {
            animateLiquidPress();
        }

        private void longTouchEnd() {
            liquidTouchDown = false;
        }
    });

    private void checkPivot(View view, float x, float y) {
        view.setPivotX(view.getWidth() / 2f);
        view.setPivotY(view.getHeight() / 2f);
    }

    /** The popup now owns MOVE/UP, including outside this panel's bounds. */
    public void releaseLiquidPressForPopup() {
        resetLiquidGesture();
        invalidate();
    }

    private void resetLiquidGesture() {
        cancellingLiquidTouch = true;
        try {
            clickHelper.cancel(this, 0f, 0f);
        } finally {
            cancellingLiquidTouch = false;
        }
        AndroidUtilities.cancelRunOnUIThread(restoreDrawSelector);
        selectedTabPositionX.cancel();
        selectedTabPositionOffsetX.cancel();
        liftUntil = 0;
        widthSpring.cancel();
        capsuleWidth = 0;
        puffSpring.cancel();
        puffSpring.setStartValue(0f).setStartVelocity(0f);
        puff = 0;
        panelDragging = false;
        liquidPress.cancel(); liquidScaleX.cancel(); liquidScaleY.cancel();
        liquidVelocitySpring.cancel();
        liquidVelocitySpring.setStartValue(0f).setStartVelocity(0f);
        liquidPress.setStartValue(0f).setStartVelocity(0f);
        liquidScaleX.setStartValue(1f).setStartVelocity(0f);
        liquidScaleY.setStartValue(1f).setStartVelocity(0f);
        liquidPressProgress = liquidVelocity = animatedLongSelectedViewOffsetX = 0f;
        liquidWidthScale = liquidHeightScale = 1f;
        isInLongPress = false;
        lastLongSelectedView = gestureInitialTab = null;
        liquidTouchDown = false;
        setLiquidPanelOffsetX(0f);
        setSkipDrawSelector(false);
    }

    private void refreshGlassFrame() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        Drawable background = getBackground();
        if (background instanceof BlurredBackgroundDrawable) {
            ((BlurredBackgroundDrawable) background).invalidateDisplayList();
        }
        if (liquidLens instanceof BlurredBackgroundDrawable) {
            ((BlurredBackgroundDrawable) liquidLens).invalidateDisplayList();
        }
        if (liquidBackdrop != null) {
            liquidBackdrop.getSource().dispatchOnDrawablesRelativePositionChange();
        }
        invalidate();
    }

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus) refreshGlassFrame();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        lastLiquidLensRadius = Float.NaN;
        refreshGlassFrame();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refreshGlassFrame();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == View.VISIBLE) refreshGlassFrame();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == View.VISIBLE) refreshGlassFrame();
    }

    @Override protected void onDetachedFromWindow() {
        resetLiquidGesture();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && liquidForegroundNode != null) {
            liquidForegroundNode.discardDisplayList();
        }
        super.onDetachedFromWindow();
    }

    private boolean cancellingLiquidTouch;
    private boolean childTouchCancelled;

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!useControlLens() && drawCustomSelector) resetLiquidGesture();
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) childTouchCancelled = false;
        boolean wasDragging = isInLongPress;
        cancellingLiquidTouch = ev.getActionMasked() == MotionEvent.ACTION_CANCEL;
        boolean finishTouch = ev.getActionMasked() == MotionEvent.ACTION_UP || cancellingLiquidTouch;
        if (useControlLens()) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                pressX = ev.getX();
                panelDragging = false;
            } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE && liquidTouchDown
                    && Math.abs(ev.getX() - pressX) > 1f) {
                panelDragging = true;
            } else if (finishTouch && liquidTouchDown) {
                panelDragging = false;
                puffPanel(false);
            }
        }
        if (cancellingLiquidTouch) liftUntil = 0;
        if (finishTouch) liquidTouchDown = false;
        try {
            if (swipeSelectionEnabled) clickHelper.onTouchEvent(this, ev);
        } finally {
            cancellingLiquidTouch = false;
        }
        if (panelDragging && liquidTouchDown && ev.getActionMasked() == MotionEvent.ACTION_MOVE
                && (!wasDragging || !isInLongPress)) {
            // ClickHelper starts a slide at the original DOWN coordinate. Apply
            // this MOVE immediately, without committing a tab before touch slop.
            if (isInLongPress) checkLongMove(ev.getX(), ev.getY(), false, false);
            else {
                View touched = findChildUnder(this, pressX, ev.getY());
                if (touched != null) moveCapsule(clampXToChildrenCenters(
                        ev.getX() - touchAnchor * touched.getWidth(), this), true);
            }
        }
        if (wasDragging || isInLongPress) {
            // Prevent a child ACTION_UP from opening the tab where this drag began.
            if (!childTouchCancelled) {
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                childTouchCancelled = true;
            }
            return true;
        }
        boolean handled = super.dispatchTouchEvent(ev);
        if (finishTouch && drawCustomSelector) {
            View target = !handled || ev.getActionMasked() == MotionEvent.ACTION_CANCEL || !useControlLens()
                    ? findSelectedTab() : findChildUnder(this, ev.getX(), ev.getY());
            if (target != null) {
                liquidVelocitySpring.animateToFinalPosition(0f);
                moveCapsule(getCenterX(target), false);
            }
            gestureInitialTab = null;
            AndroidUtilities.cancelRunOnUIThread(restoreDrawSelector);
            AndroidUtilities.runOnUIThread(restoreDrawSelector, 16);
        }
        return handled;
    }


    private static float clampXToChildrenCenters(float x, ViewGroup parent) {
        if (parent == null || parent.getChildCount() == 0) {
            return x;
        }

        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        boolean found = false;

        for (int i = 0; i < parent.getChildCount(); i++) {
            View view = parent.getChildAt(i);
            if (view == null || view.getVisibility() != View.VISIBLE) {
                continue;
            }

            float centerX = view.getX() + view.getWidth() * 0.5f;

            if (centerX < min) min = centerX;
            if (centerX > max) max = centerX;

            found = true;
        }

        if (!found) {
            return x;
        }

        if (x < min) return min;
        if (x > max) return max;
        return x;
    }

    @Nullable
    private View findNearestVisibleChildByX(float x, ViewGroup parent) {
        if (parent == null || parent.getChildCount() == 0) {
            return null;
        }

        View nearest = null;
        float nearestDistance = Float.MAX_VALUE;

        for (int i = 0; i < parent.getChildCount(); i++) {
            View view = parent.getChildAt(i);
            if (view == null || view.getVisibility() != View.VISIBLE || tabsWithIgnoreClick.contains(view)) {
                continue;
            }

            float centerX = view.getX() + view.getWidth() * 0.5f;
            float distance = Math.abs(centerX - x);

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = view;
            }
        }

        return nearest;
    }

    private static float getInterpolatedWidthByX(float x, ViewGroup parent) {
        if (parent == null || parent.getChildCount() == 0) {
            return 0f;
        }

        View left = null;
        View right = null;

        for (int i = 0; i < parent.getChildCount(); i++) {
            View view = parent.getChildAt(i);
            if (view == null || view.getVisibility() != View.VISIBLE) {
                continue;
            }

            float centerX = view.getX() + view.getWidth() * 0.5f;

            if (centerX <= x && (left == null || centerX > getCenterX(left))) {
                left = view;
            }

            if (centerX >= x && (right == null || centerX < getCenterX(right))) {
                right = view;
            }
        }

        if (left == null && right == null) {
            return 0f;
        }

        if (left == null) {
            return right.getWidth();
        }

        if (right == null) {
            return left.getWidth();
        }

        float leftX = getCenterX(left);
        float rightX = getCenterX(right);

        if (left == right || leftX == rightX) {
            return left.getWidth();
        }

        float ratio = (x - leftX) / (rightX - leftX);
        return lerp(left.getWidth(), right.getWidth(), ratio);
    }

    private static float getCenterX(View v) {
        return v.getX() + v.getWidth() * 0.5f;
    }

    private static int targetTotalWidth(boolean m3, int maxTotalWidth, int minTotalWidth) {
        return m3 ? maxTotalWidth : minTotalWidth;
    }
}
