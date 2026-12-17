/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.ActionBar;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.window.OnBackAnimationCallback;
import android.window.OnBackInvokedDispatcher;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.Interpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.NestedScrollingParent;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnimationNotificationsLocker;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.camera.CameraView;
import org.telegram.messenger.utils.LeakDetector;
import org.telegram.messenger.utils.WindowVisibilityManager;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.AnimationProperties;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;
import org.telegram.utils.glass.GlassEngine;

import android.annotation.SuppressLint;
import java.util.ArrayList;
import java.util.HashSet;

import zxc.iconic.xenon.helpers.WindowBackdropBlur;

public class BottomSheet extends Dialog implements BaseFragment.AttachedSheet {
    private final static boolean AVOID_SYSTEM_CUTOUT_FULLSCREEN = false;

    protected int currentAccount = UserConfig.selectedAccount;
    protected ViewGroup containerView;

    public final ContainerView container;
    protected boolean keyboardVisible;
    private int lastKeyboardHeight;
    protected int keyboardHeight;
    private WindowInsets lastInsets;
    public boolean drawNavigationBar;
    public boolean drawDoubleNavigationBar;
    public boolean scrollNavBar;
    public boolean occupyNavigationBar;
    public boolean occupyNavigationBarWithoutKeyboard;
    protected boolean waitingKeyboard;
    public FrameLayout topBulletinContainer;
    protected int navigationBarHeight;

    protected boolean useSmoothKeyboard;

    protected Runnable startAnimationRunnable;
    private int layoutCount;

    private boolean dismissed;
    private int tag;
    private OnBackAnimationCallback predictiveBackCallback;
    private OnBackInvokedDispatcher predictiveBackDispatcher;

    protected boolean useHardwareLayer = true;

    private DialogInterface.OnClickListener onClickListener;

    private CharSequence[] items;
    private int[] itemIcons;
    private View customView;
    private CharSequence title;
    private boolean bigTitle;
    private boolean multipleLinesTitle;
    private int bottomInset;
    private int leftInset;
    private int rightInset;
    protected boolean fullWidth;
    protected boolean isFullscreen;
    private boolean fullHeight;
    private int cellType;
    private Integer selectedPos;
    protected SheetBackDrawable backDrawable = new SheetBackDrawable();
    private WindowBackdropBlur backdropBlur;

    protected static class SheetBackDrawable extends Drawable {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public SheetBackDrawable() {
            bgPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
            bgPaint.setColor(0xFF000000);
        }

        public final Rect insets = new Rect();
        public final Rect boundsWithInsets = new Rect();

        public void setBackgroundInsets(int l, int t, int r, int b) {
            if (insets.left != l || insets.top != t || insets.right != r || insets.bottom != b) {
                insets.set(l, t, r, b);
                onBoundsChange(getBounds());
                invalidateSelf();
            }
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            boundsWithInsets.set(bounds);
            boundsWithInsets.left += Math.max(0, insets.left);
            boundsWithInsets.top += Math.max(0, insets.top);
            boundsWithInsets.right -= Math.max(0, insets.right);
            boundsWithInsets.bottom -= Math.max(0, insets.bottom);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (boundsWithInsets.isEmpty() || getAlpha() == 0 || AndroidUtilities.makingGlobalBlurBitmap) {
                return;
            }
            canvas.drawRect(boundsWithInsets, bgPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            bgPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public int getAlpha() {
            return bgPaint.getAlpha();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            bgPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.UNKNOWN;
        }
    }

    protected boolean useLightStatusBar = true;
    protected boolean useLightNavBar;

    protected int behindKeyboardColorKey = Theme.key_dialogBackground;
    protected int behindKeyboardColor;

    private boolean canDismissWithSwipe = true;
    private boolean canDismissWithTouchOutside = true;

    private boolean allowCustomAnimation = true;
    private boolean showWithoutAnimation;
    boolean showing;

    private int statusBarHeight = AndroidUtilities.statusBarHeight;

    protected boolean calcMandatoryInsets;

    private int touchSlop;
    private boolean useFastDismiss;
    private static final long OPEN_SPRING_DURATION_MS = 500;
    private static final Interpolator DEFAULT_OPEN_INTERPOLATOR = BottomSheet::getOpenSpringInterpolation;
    protected Interpolator openInterpolator = DEFAULT_OPEN_INTERPOLATOR;

    private TextView titleView;

    private boolean focusable;
    private int focusableSoftInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

    protected boolean dimBehind = true;
    protected int dimBehindAlpha = 51;

    protected boolean allowNestedScroll = true;

    protected Drawable shadowDrawable;

    /**
     * NinePatchDrawable does not report the color filter it was given (getColorFilter() returns null), which made the
     * "is the sheet background still the themed one" check fail, so default sheet backgrounds never followed theme switches.
     */
    private class FilterTrackingDrawable extends android.graphics.drawable.DrawableWrapper {
        private org.telegram.ui.Components.SheetGlassBackground glass;

        @Override public void draw(Canvas canvas) {
            if (zxc.iconic.xenon.NekoConfig.glassBottomSheets && android.os.Build.VERSION.SDK_INT >= 31
                    && containerView != null && canvas.isHardwareAccelerated() && getAlpha() == 255) {
                if (glass == null) glass = new org.telegram.ui.Components.SheetGlassBackground(containerView, resourcesProvider);
                Rect rect = getBounds();
                float radius = dp(22);
                if (glass.draw(canvas, containerView, attachedFragment == null ? null : attachedFragment.getFragmentView(),
                        rect.left + backgroundPaddingLeft, rect.top + backgroundPaddingTop,
                        rect.right - backgroundPaddingLeft, rect.bottom, radius, radius * container.floatingFraction())) return;
            }
            super.draw(canvas);
        }

        private ColorFilter colorFilter;

        FilterTrackingDrawable(Drawable drawable) {
            super(drawable);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            this.colorFilter = colorFilter;
            super.setColorFilter(colorFilter);
        }

        @Override
        public ColorFilter getColorFilter() {
            return colorFilter;
        }
    }
    protected int backgroundPaddingTop;
    protected int backgroundPaddingLeft;

    private boolean applyTopPadding = true;
    private boolean applyBottomPadding = true;

    private ArrayList<BottomSheetCell> itemViews = new ArrayList<>();

    private Runnable dismissRunnable = this::dismiss;

    protected BottomSheetDelegateInterface delegate;

    protected AnimatorSet currentSheetAnimation;
    protected int currentSheetAnimationType;
    protected ValueAnimator navigationBarAnimation;
    protected float navigationBarAlpha = 0;

    protected View nestedScrollChild;
    private boolean disableScroll;
    private float currentPanTranslationY;

    protected int navBarColorKey = Theme.key_windowBackgroundGray;
    protected int navBarColor;

    private OnDismissListener onHideListener;
    protected Theme.ResourcesProvider resourcesProvider;
    protected boolean isPortrait;
    public boolean pauseAllHeavyOperations = true;
    private AnimationNotificationsLocker notificationsLocker = new AnimationNotificationsLocker();
    protected int playingImagesLayerNum;
    protected int openedLayerNum;
    private boolean skipDismissAnimation;
    private float predictiveBackDismissProgress = -1f;
    private boolean predictiveBackTransformActive;
    private final RectF sheetDrawingBounds = new RectF();
    private final android.graphics.Path predictiveClip = new android.graphics.Path();
    public boolean doNotOverlayNavigationBar;

    public void skipDismissAnimation() {
        skipDismissAnimation = true;
    }

    public void setDisableScroll(boolean b) {
        disableScroll = b;
    }

    public ValueAnimator keyboardContentAnimator;
    public boolean smoothKeyboardAnimationEnabled;
    public boolean smoothKeyboardByBottom;
    private boolean openNoDelay;

    private float hideSystemVerticalInsetsProgress;
    public boolean useBackgroundTopPadding = true;
    protected int customViewGravity = Gravity.LEFT | Gravity.TOP;
    private boolean transitionFromRight;

    public void transitionFromRight(boolean transitionFromRight) {
        this.transitionFromRight = transitionFromRight;
    }

    public void onOpenAnimationEnd() {

    }

    /**
     * Called on every theme color update (each frame of a theme animation, and after a theme change) while the sheet is
     * shown: recolor whatever is not a ThemeBind binding or a Theme.Colorable view (drawables drawn manually, popups, ...).
     */
    public void onThemeColorsChanged() {
        if (this instanceof Theme.Colorable && !dispatchingThemeColors) {
            dispatchingThemeColors = true;
            try {
                ((Theme.Colorable) this).updateColors();
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                dispatchingThemeColors = false;
            }
        }
    }
    private boolean dispatchingThemeColors;

    /** theme editor: color keys this sheet shows that no ThemeBind binding / Theme.Colorable view reports (see ContainerView) */
    public void addThemeColorKeys(HashSet<Integer> keys) {
    }

    public class ContainerView extends FrameLayout implements NestedScrollingParent, Theme.Colorable {

        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            addThemeColorKeys(colors);
        }

        @Override
        public void updateColors() {
            try {
                updateThemedSheetColors();
            } catch (Exception e) {
                FileLog.e(e);
            }
            onThemeColorsChanged();
        }

        private VelocityTracker velocityTracker = null;
        private int startedTrackingX;
        private int startedTrackingY;
        private int startedTrackingPointerId = -1;
        private boolean maybeStartTracking = false;
        private boolean startedTracking = false;
        private AnimatorSet currentAnimation = null;
        private NestedScrollingParentHelper nestedScrollingParentHelper;
        private Rect rect = new Rect();
        private Paint backgroundPaint = new Paint();
        private boolean keyboardChanged;

        public ContainerView(Context context) {
            super(context);
            nestedScrollingParentHelper = new NestedScrollingParentHelper(this);
            setWillNotDraw(false);
        }

        @Override
        public boolean onStartNestedScroll(@NonNull View child, @NonNull View target, int nestedScrollAxes) {
            return !(nestedScrollChild != null && child != nestedScrollChild) &&
                    !dismissed && allowNestedScroll && nestedScrollAxes == ViewCompat.SCROLL_AXIS_VERTICAL && !canDismissWithSwipe();
        }

        @Override
        public void onNestedScrollAccepted(@NonNull View child, @NonNull View target, int nestedScrollAxes) {
            nestedScrollingParentHelper.onNestedScrollAccepted(child, target, nestedScrollAxes);
            if (dismissed || !allowNestedScroll) {
                return;
            }
            cancelCurrentAnimation();
        }

        @Override
        public void onStopNestedScroll(@NonNull View target) {
            nestedScrollingParentHelper.onStopNestedScroll(target);
            if (dismissed || !allowNestedScroll) {
                return;
            }
            checkDismiss(0, 0);
        }

        @Override
        public void onNestedScroll(@NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {
            if (dismissed || !allowNestedScroll) {
                return;
            }
            cancelCurrentAnimation();
            if (dyUnconsumed != 0) {
                float currentTranslation = containerView.getTranslationY();
                currentTranslation -= dyUnconsumed;
                if (currentTranslation < 0) {
                    currentTranslation = 0;
                }
                containerView.setTranslationY(currentTranslation);
                onContainerViewTranslation();
                container.invalidate();
            }
        }

        @Override
        public void onNestedPreScroll(@NonNull View target, int dx, int dy, @NonNull int[] consumed) {
            if (dismissed || !allowNestedScroll) {
                return;
            }
            cancelCurrentAnimation();
            float currentTranslation = containerView.getTranslationY();
            if (currentTranslation > 0 && dy > 0) {
                currentTranslation -= dy;
                consumed[1] = dy;
                if (currentTranslation < 0) {
                    currentTranslation = 0;
                }
                containerView.setTranslationY(currentTranslation);
                onContainerViewTranslation();
                container.invalidate();
            }
        }

        @Override
        public boolean onNestedFling(@NonNull View target, float velocityX, float velocityY, boolean consumed) {
            return false;
        }

        @Override
        public boolean onNestedPreFling(@NonNull View target, float velocityX, float velocityY) {
            return false;
        }

        @Override
        public int getNestedScrollAxes() {
            return nestedScrollingParentHelper.getNestedScrollAxes();
        }

        private void checkDismiss(float velX, float velY) {
            float translationY = containerView.getTranslationY();
            boolean backAnimation = translationY < AndroidUtilities.getPixelsInCM(0.8f, false) && (velY < 3500 || Math.abs(velY) < Math.abs(velX)) || velY < 0 && Math.abs(velY) >= 3500;
            if (!backAnimation) {
                boolean allowOld = allowCustomAnimation;
                allowCustomAnimation = false;
                useFastDismiss = true;
                dismiss();
                allowCustomAnimation = allowOld;
            } else {
                maybeStartTracking = false;
                currentAnimation = new AnimatorSet();
                ValueAnimator invalidateContainer = ValueAnimator.ofFloat(0, 1);
                invalidateContainer.addUpdateListener(a -> {
                    if (container != null) {
                        container.invalidate();
                    }
                    onContainerViewTranslation();
                });
                currentAnimation.playTogether(
                    ObjectAnimator.ofFloat(containerView, "translationY", 0),
                    invalidateContainer
                );
                currentAnimation.setDuration((int) (250 * (Math.max(0, translationY) / AndroidUtilities.getPixelsInCM(0.8f, false))));
                currentAnimation.setInterpolator(CubicBezierInterpolator.DEFAULT);
                currentAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (currentAnimation != null && currentAnimation.equals(animation)) {
                            currentAnimation = null;
                        }
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
                    }
                });
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
                currentAnimation.start();
            }
        }

        private void cancelCurrentAnimation() {
            if (currentAnimation != null) {
                currentAnimation.cancel();
                currentAnimation = null;
            }
            onSwipeStarts();
        }


        private int internalPaddingBottom;

        private float y = 0f;
        private float swipeBackX = 0f;
        private boolean allowedSwipeToBack;
        private boolean outsideTouch;
        private boolean outsideMoved, outsideSystemGestureEdge;
        private float outsideDownX, outsideDownY;

        private void cancelTouchTracking() {
            boolean wasTracking = startedTracking || y != 0f || swipeBackX != 0f;
            outsideTouch = false;
            maybeStartTracking = startedTracking = allowedSwipeToBack = false;
            startedTrackingPointerId = -1;
            y = swipeBackX = 0f;
            if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
            if (wasTracking && containerView != null) {
                containerView.setTranslationX(0f);
                containerView.setTranslationY(0f);
                onContainerViewTranslation();
                invalidate();
            }
        }
        public boolean processTouchEvent(MotionEvent ev, boolean intercept) {
            // The system cancels the app's touch stream when it takes over edge Back.
            // Cancellation must never commit either of the sheet's swipe recognizers.
            if (ev == null || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                cancelTouchTracking();
                return false;
            }
            if (predictiveBackTransformActive) return false;
            if (outsideTouch) {
                if (Math.abs(ev.getX() - outsideDownX) >= touchSlop
                        || Math.abs(ev.getY() - outsideDownY) >= touchSlop) outsideMoved = true;
                if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                    outsideTouch = false;
                    if (!outsideMoved && !outsideSystemGestureEdge) onDismissWithTouchOutside();
                }
                return true;
            }
            if (dismissed) {
                return false;
            }
            if (onContainerTouchEvent(ev)) {
                return true;
            }
            if (canSwipeToBack(ev) || allowedSwipeToBack) {
                if (ev != null && (ev.getAction() == MotionEvent.ACTION_DOWN || ev.getAction() == MotionEvent.ACTION_MOVE) && (!startedTracking && !maybeStartTracking && ev.getPointerCount() == 1)) {
                    allowedSwipeToBack = true;
                    startedTrackingX = (int) ev.getX();
                    startedTrackingY = (int) ev.getY();
                    startedTrackingPointerId = ev.getPointerId(0);
                    maybeStartTracking = true;
                    cancelCurrentAnimation();
                } else if (ev != null && ev.getAction() == MotionEvent.ACTION_MOVE && ev.getPointerId(0) == startedTrackingPointerId) {
                    float dx = ev.getX() - startedTrackingX;
                    float dy = ev.getY() - startedTrackingY;
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    velocityTracker.addMovement(ev);
                    if (!disableScroll && maybeStartTracking && !startedTracking && (dx > 0 && dx / 3.0f > Math.abs(dy) && Math.abs(dx) >= touchSlop)) {
                        startedTrackingX = (int) ev.getX();
                        maybeStartTracking = false;
                        startedTracking = true;
                    } else if (startedTracking) {
                        swipeBackX += dx;
                        containerView.setTranslationX(Math.max(swipeBackX, 0));
                        startedTrackingX = (int) ev.getX();
                        container.invalidate();
                    }
                } else if (ev == null || ev.getPointerId(0) == startedTrackingPointerId && (ev.getAction() == MotionEvent.ACTION_CANCEL || ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_POINTER_UP)) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    float velX = velocityTracker.getXVelocity();
                    float velY = velocityTracker.getYVelocity();
                    final boolean backAnimation = swipeBackX < containerView.getMeasuredWidth() / 3.0f && (velX < 3500 || velX < velY);
                    if (backAnimation) {
                        swipeBackX = Math.max(swipeBackX, 0);
                        ValueAnimator animator = ValueAnimator.ofFloat(swipeBackX, 0);
                        animator.addUpdateListener(animation -> {
                            swipeBackX = (float) animation.getAnimatedValue();
                            containerView.setTranslationX(swipeBackX);
                            container.invalidate();
                        });
                        animator.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                swipeBackX = 0;
                                containerView.setTranslationX(0);
                                container.invalidate();
                            }
                        });
                        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                        animator.setDuration(220);
                        animator.start();
                    } else {
                        ValueAnimator animator = ValueAnimator.ofFloat(swipeBackX, getMeasuredWidth());
                        animator.addUpdateListener(animation -> {
                            swipeBackX = (float) animation.getAnimatedValue();
                            containerView.setTranslationX(swipeBackX);
                            container.invalidate();
                        });
                        animator.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                skipDismissAnimation = true;
                                containerView.setTranslationX(getMeasuredWidth());
                                dismiss();
                                container.invalidate();
                            }
                        });
                        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                        animator.setDuration(320);
                        animator.start();

                        ValueAnimator dimAnimator = ValueAnimator.ofFloat(1f, 0f);
                        dimAnimator.addUpdateListener(animation -> {
                            final float t = (float) animation.getAnimatedValue();
                            backDrawable.setAlpha(dimBehind ? (int) (dimBehindAlpha * t) : 0);
                        });
                        dimAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                        dimAnimator.setDuration(320);
                        dimAnimator.start();
                    }
                    maybeStartTracking = false;
                    startedTracking = false;
                    startedTrackingPointerId = -1;
                    allowedSwipeToBack = false;
                }
            } else {
                if (canDismissWithTouchOutside() && ev != null && (ev.getAction() == MotionEvent.ACTION_DOWN || ev.getAction() == MotionEvent.ACTION_MOVE) && (!startedTracking && !maybeStartTracking && ev.getPointerCount() == 1)) {
                    startedTrackingX = (int) ev.getX();
                    startedTrackingY = (int) ev.getY();
                    if (isTouchOutside(startedTrackingX, startedTrackingY)) {
                        // Wait for a tap release: an edge Back starts outside short sheets.
                        outsideTouch = true;
                        outsideDownX = ev.getX();
                        outsideDownY = ev.getY();
                        outsideMoved = false;
                        int edge = AndroidUtilities.dp(24);
                        if (Build.VERSION.SDK_INT >= 29 && getRootWindowInsets() != null) {
                            android.graphics.Insets insets = getRootWindowInsets().getSystemGestureInsets();
                            outsideSystemGestureEdge = outsideDownX < Math.max(edge, insets.left)
                                    || outsideDownX > getWidth() - Math.max(edge, insets.right);
                        } else {
                            outsideSystemGestureEdge = outsideDownX < edge || outsideDownX > getWidth() - edge;
                        }
                        outsideSystemGestureEdge &= Build.VERSION.SDK_INT >= 34
                                && zxc.iconic.xenon.NekoConfig.predictiveBackAnimation;
                        return true;
                    }
                    onScrollUpBegin(y);
                    startedTrackingPointerId = ev.getPointerId(0);
                    maybeStartTracking = true;
                    cancelCurrentAnimation();
                    if (velocityTracker != null) {
                        velocityTracker.clear();
                    }
                } else if (canDismissWithSwipe() && ev != null && ev.getAction() == MotionEvent.ACTION_MOVE && ev.getPointerId(0) == startedTrackingPointerId) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    float dx = Math.abs((int) (ev.getX() - startedTrackingX));
                    float dy = (int) ev.getY() - startedTrackingY;
                    boolean canScrollUp = onScrollUp(y + dy);
                    velocityTracker.addMovement(ev);
                    if (!disableScroll && maybeStartTracking && !startedTracking && (dy > 0 && dy / 3.0f > Math.abs(dx) && Math.abs(dy) >= touchSlop)) {
                        startedTrackingY = (int) ev.getY();
                        maybeStartTracking = false;
                        startedTracking = true;
                        requestDisallowInterceptTouchEvent(true);
                    } else if (startedTracking) {
                        y += dy;
                        if (!canScrollUp)
                            y = Math.max(y, 0);
                        containerView.setTranslationY(Math.max(y, 0));
                        onContainerViewTranslation();
                        startedTrackingY = (int) ev.getY();
                        container.invalidate();
                    }
                } else if (ev == null || ev.getPointerId(0) == startedTrackingPointerId && (ev.getAction() == MotionEvent.ACTION_CANCEL || ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_POINTER_UP)) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    velocityTracker.computeCurrentVelocity(1000);
                    onScrollUpEnd(y);
                    if (startedTracking || y > 0) {
                        checkDismiss(velocityTracker.getXVelocity(), velocityTracker.getYVelocity());
                    } else {
                        maybeStartTracking = false;
                    }
                    startedTracking = false;
                    if (velocityTracker != null) {
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                    startedTrackingPointerId = -1;
                }
            }
            return (!intercept && maybeStartTracking) || startedTracking || !(canDismissWithSwipe() || canSwipeToBack(ev));
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            return processTouchEvent(ev, false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int height = MeasureSpec.getSize(heightMeasureSpec);
            int containerHeight = height;
            View rootView = getRootView();
            getWindowVisibleDisplayFrame(rect);
            int oldKeyboardHeight = keyboardHeight;
            if (rect.bottom != 0 && rect.top != 0) {
                int usableViewHeight = (int) (rootView.getHeight() - (rect.top != 0 ? AndroidUtilities.statusBarHeight * (1f - hideSystemVerticalInsetsProgress) : 0) - AndroidUtilities.getViewInset(rootView) * (1f - hideSystemVerticalInsetsProgress));
                keyboardHeight = Math.max(0, usableViewHeight - (rect.bottom - rect.top));
                if (keyboardHeight < dp(20)) {
                    keyboardHeight = 0;
                } else {
                    lastKeyboardHeight = keyboardHeight;
                }
                bottomInset -= keyboardHeight;
            } else {
                keyboardHeight = 0;
            }
            if (oldKeyboardHeight != keyboardHeight) {
                keyboardChanged = true;
            }
            keyboardVisible = keyboardHeight > dp(20);
            if (lastInsets != null) {
                bottomInset = lastInsets.getSystemWindowInsetBottom();
                leftInset = lastInsets.getSystemWindowInsetLeft();
                rightInset = lastInsets.getSystemWindowInsetRight();
                if (Build.VERSION.SDK_INT >= 29) {
                    bottomInset += getAdditionalMandatoryOffsets();
                }
                if (keyboardVisible && rect.bottom != 0 && rect.top != 0) {
                    bottomInset -= keyboardHeight;
                }
                if (!drawNavigationBar && !occupyNavigationBar && !occupyNavigationBarWithoutKeyboard) {
                    containerHeight -= getBottomInset();
                }
            }
            internalPaddingBottom = height - containerHeight;
            setMeasuredDimension(width, height);
            navigationBarHeight = 0;
            if (lastInsets != null && !occupyNavigationBar) {
                int inset = (int) (lastInsets.getSystemWindowInsetBottom() * (1f - hideSystemVerticalInsetsProgress));
                if (Build.VERSION.SDK_INT >= 29) {
                    inset += getAdditionalMandatoryOffsets();
                }
                if (!occupyNavigationBarWithoutKeyboard || inset > AndroidUtilities.navigationBarHeight + dp(10)) {
                    height -= inset;
                }
                navigationBarHeight = Math.min(inset, AndroidUtilities.navigationBarHeight);
            }
            if (lastInsets != null) {
                width -= getRightInset() + getLeftInset();
            }
            isPortrait = width < height;

            if (containerView != null) {
                if (!fullWidth) {
                    int widthSpec;
                    if (AndroidUtilities.isTablet()) {
                        widthSpec = MeasureSpec.makeMeasureSpec((int) Math.min(dp(500), Math.min(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) * 0.8f) + backgroundPaddingLeft * 2, MeasureSpec.EXACTLY);
                    } else {
                        widthSpec = MeasureSpec.makeMeasureSpec((getBottomSheetWidth(isPortrait, width, height)) + backgroundPaddingLeft * 2, MeasureSpec.EXACTLY);
                    }
                    containerView.measure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
                } else {
                    containerView.measure(MeasureSpec.makeMeasureSpec(width + backgroundPaddingLeft * 2, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
                }
            }
            int childCount = getChildCount();
            for (int i = 0; i < childCount; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE || child == containerView) {
                    continue;
                }
                if (child instanceof ItemOptions.DimView) {
                    measureChildWithMargins(child, MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), 0, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.EXACTLY), 0);
                    continue;
                }
                if (!onCustomMeasure(child, width, height)) {
                    measureChildWithMargins(child, MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), 0, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY), 0);
                }
            }
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            bottom -= internalPaddingBottom;

            onContainerLayout(left, top, right, bottom);

            layoutCount--;
            if (containerView != null) {
                int t = (bottom - top) - containerView.getMeasuredHeight();
                if (lastInsets != null) {
                    left += getLeftInset();
                    right -= getRightInset();
                    if (useSmoothKeyboard) {
                        t = 0;
                    } else if (!occupyNavigationBar) {
                        t -= lastInsets.getSystemWindowInsetBottom() * (1f - hideSystemVerticalInsetsProgress) - (drawNavigationBar ? 0 : getBottomInset());
                        if (Build.VERSION.SDK_INT >= 29) {
                            t -= getAdditionalMandatoryOffsets();
                        }
                    }
                }
                int l = ((right - left) - containerView.getMeasuredWidth()) / 2;
                if (lastInsets != null) {
                    l += getLeftInset();
                }
                if (smoothKeyboardAnimationEnabled && startAnimationRunnable == null && keyboardChanged && !dismissed && (smoothKeyboardByBottom ? containerView.getBottom() != t + containerView.getMeasuredHeight() : containerView.getTop() != t) || smoothContainerViewLayoutUntil > 0 && System.currentTimeMillis() < smoothContainerViewLayoutUntil) {
                    containerView.setTranslationY(smoothKeyboardByBottom ? containerView.getBottom() - (t + containerView.getMeasuredHeight()) : containerView.getTop() - t);
                    onContainerViewTranslation();
                    onSmoothContainerViewLayout(containerView.getTranslationY());
                    if (keyboardContentAnimator != null) {
                        keyboardContentAnimator.cancel();
                    }
                    keyboardContentAnimator = ValueAnimator.ofFloat(containerView.getTranslationY(), 0);
                    keyboardContentAnimator.addUpdateListener(valueAnimator -> {
                        containerView.setTranslationY((Float) valueAnimator.getAnimatedValue());
                        onContainerViewTranslation();
                        onSmoothContainerViewLayout(containerView.getTranslationY());
                        invalidate();
                    });
                    keyboardContentAnimator.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            containerView.setTranslationY(0);
                            onContainerViewTranslation();
                            onSmoothContainerViewLayout(containerView.getTranslationY());
                            invalidate();
                        }
                    });
                    keyboardContentAnimator.setDuration(AdjustPanLayoutHelper.keyboardDuration).setInterpolator(AdjustPanLayoutHelper.keyboardInterpolator);
                    keyboardContentAnimator.start();
                    smoothContainerViewLayoutUntil = -1;
                }
                containerView.layout(l, t, l + containerView.getMeasuredWidth(), t + containerView.getMeasuredHeight());
                org.telegram.ui.Components.SheetButtonGlass.applyToActions(containerView);
            }

            final int count = getChildCount();
            for (int i = 0; i < count; i++) {
                final View child = getChildAt(i);
                if (child.getVisibility() == GONE || child == containerView) {
                    continue;
                }
                if (!onCustomLayout(child, left, top, right, bottom - (drawNavigationBar ? getBottomInset() : 0))) {
                    final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) child.getLayoutParams();

                    final int width = child.getMeasuredWidth();
                    final int height = child.getMeasuredHeight();

                    int childLeft;
                    int childTop;

                    int gravity = lp.gravity;
                    if (gravity == -1) {
                        gravity = Gravity.TOP | Gravity.LEFT;
                    }

                    final int absoluteGravity = gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
                    final int verticalGravity = gravity & Gravity.VERTICAL_GRAVITY_MASK;

                    switch (absoluteGravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                        case Gravity.CENTER_HORIZONTAL:
                            childLeft = (right - left - width) / 2 + lp.leftMargin - lp.rightMargin;
                            break;
                        case Gravity.RIGHT:
                            childLeft = right - width - lp.rightMargin;
                            break;
                        case Gravity.LEFT:
                        default:
                            childLeft = lp.leftMargin;
                    }

                    switch (verticalGravity) {
                        case Gravity.CENTER_VERTICAL:
                            childTop = (bottom - top - height) / 2 + lp.topMargin - lp.bottomMargin;
                            break;
                        case Gravity.BOTTOM:
                            childTop = (bottom - top) - height - lp.bottomMargin;
                            break;
                        default:
                            childTop = lp.topMargin;
                    }
                    if (lastInsets != null) {
                        childLeft += getLeftInset();
                    }
                    child.layout(childLeft, childTop, childLeft + width, childTop + height);
                }
            }
            if (layoutCount == 0 && startAnimationRunnable != null && !waitingKeyboard) {
                AndroidUtilities.cancelRunOnUIThread(startAnimationRunnable);
                startAnimationRunnable.run();
                startAnimationRunnable = null;
            }
            if (waitingKeyboard && keyboardVisible) {
                if (startAnimationRunnable != null) {
                    AndroidUtilities.cancelRunOnUIThread(startAnimationRunnable);
                    startAnimationRunnable.run();
                }
                waitingKeyboard = false;
            }
            keyboardChanged = false;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent event) {
            if (canDismissWithSwipe() || canSwipeToBack(event)) {
                return processTouchEvent(event, true);
            }
            return super.onInterceptTouchEvent(event);
        }

        @Override
        public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
            if (maybeStartTracking && !startedTracking) {
                onTouchEvent(null);
            }
            super.requestDisallowInterceptTouchEvent(disallowIntercept);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        private final Paint internalBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (!hasContinuousNavigationBackground() && containerView != null && internalPaddingBottom > 0) {
                internalBackgroundPaint.setColor(internalBackgroundColor);
                canvas.drawRect(0,
                    getMeasuredHeight() - internalPaddingBottom + containerView.getTranslationY() - 1,
                    getMeasuredWidth(),
                    getMeasuredHeight() + containerView.getTranslationY(),
                    internalBackgroundPaint);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (navBarColorKey >= 0) {
                    backgroundPaint.setColor(getThemedColor(navBarColorKey));
                } else {
                    backgroundPaint.setColor(navBarColor);
                }
            } else {
                backgroundPaint.setColor(0xff000000);
            }
            if (drawDoubleNavigationBar && !shouldOverlayCameraViewOverNavBar()) {
                drawNavigationBar(canvas, 1f);
            }
            if (!hasContinuousNavigationBackground() && backgroundPaint.getAlpha() < 255 && drawNavigationBar) {
                float translation = 0;
                if (scrollNavBar || Build.VERSION.SDK_INT >= 29 && getAdditionalMandatoryOffsets() > 0) {
                    float dist = containerView.getMeasuredHeight() - containerView.getTranslationY();
                    translation = Math.max(0, getBottomInset() - dist);
                }
                int navBarHeight = drawNavigationBar ? getBottomInset() : 0;
                canvas.save();
                canvas.clipRect(containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, Region.Op.DIFFERENCE);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else {
                super.dispatchDraw(canvas);
            }
            if (!doNotOverlayNavigationBar) {
                if (!shouldOverlayCameraViewOverNavBar()) {
                    drawNavigationBar(canvas, (drawDoubleNavigationBar ? 0.7f * navigationBarAlpha : 1f));
                }
                if (drawNavigationBar && rightInset != 0 && rightInset > leftInset && fullWidth && AndroidUtilities.displaySize.x > AndroidUtilities.displaySize.y) {
                    canvas.drawRect(containerView.getRight() - backgroundPaddingLeft, containerView.getTranslationY(), containerView.getRight() + rightInset, getMeasuredHeight(), backgroundPaint);
                }

                if (drawNavigationBar && leftInset != 0 && leftInset > rightInset && fullWidth && AndroidUtilities.displaySize.x > AndroidUtilities.displaySize.y) {
                    canvas.drawRect(0, containerView.getTranslationY(), containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight(), backgroundPaint);
                }

                if (!hasContinuousNavigationBackground() && containerView.getY() + containerView.getMeasuredHeight() < getMeasuredHeight()) {
                    backgroundPaint.setColor(behindKeyboardColorKey >= 0 ? getThemedColor(behindKeyboardColorKey) : behindKeyboardColor);
                    canvas.drawRect(containerView.getLeft() + backgroundPaddingLeft, containerView.getY() + containerView.getMeasuredHeight(), containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight(), backgroundPaint);
                }
            } else {
                if (!hasContinuousNavigationBackground() && (getMeasuredHeight() - containerView.getY() - containerView.getMeasuredHeight()) > dp(48)) {
                    backgroundPaint.setColor(behindKeyboardColorKey >= 0 ? getThemedColor(behindKeyboardColorKey) : behindKeyboardColor);
                    canvas.drawRect(containerView.getLeft() + backgroundPaddingLeft, containerView.getY() + containerView.getMeasuredHeight(), containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight(), backgroundPaint);
                }
            }
        }

        private final android.graphics.Matrix floatingMatrix = new android.graphics.Matrix();
        private final android.graphics.Matrix inverseFloatingMatrix = new android.graphics.Matrix();
        private final android.graphics.Path floatingClip = new android.graphics.Path();

        private float floatingFraction() {
            if (!zxc.iconic.xenon.NekoConfig.floatingBottomSheets || containerView == null) return 0;
            int edge = containerView.getTop() + Math.max(0, shadowDrawable.getBounds().top + backgroundPaddingTop);
            return Math.max(0f, Math.min(1f, (edge - getStatusBarHeight() - dp(1)) / (float) dp(96)));
        }

        private boolean prepareFloatingTransform() {
            float fraction = floatingFraction();
            if (fraction <= 0) return false;
            getSheetDrawingBounds(sheetDrawingBounds);
            sheetDrawingBounds.top += Math.max(0, shadowDrawable.getBounds().top + backgroundPaddingTop);
            float gap = dp(7) * fraction;
            if (sheetDrawingBounds.width() <= 2 * gap || sheetDrawingBounds.height() <= gap) return false;
            floatingMatrix.setScale(1 - 2 * gap / sheetDrawingBounds.width(), 1 - gap / sheetDrawingBounds.height(),
                    sheetDrawingBounds.centerX(), sheetDrawingBounds.top);
            return true;
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            if (!prepareFloatingTransform() || !floatingMatrix.invert(inverseFloatingMatrix)) return super.dispatchTouchEvent(event);
            MotionEvent local = MotionEvent.obtain(event);
            try {
                local.transform(inverseFloatingMatrix);
                return super.dispatchTouchEvent(local);
            } finally {
                local.recycle();
            }
        }

        @Override
        protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
            if (child == containerView && prepareFloatingTransform()) {
                int save = canvas.save();
                try {
                    canvas.concat(floatingMatrix);
                    floatingClip.rewind();
                    float radius = dp(22) * floatingFraction();
                    floatingClip.addRoundRect(sheetDrawingBounds, radius, radius, android.graphics.Path.Direction.CW);
                    canvas.clipPath(floatingClip);
                    return super.drawChild(canvas, child, drawingTime);
                } finally {
                    canvas.restoreToCount(save);
                }
            }
            if (child == containerView && hasContinuousNavigationBackground()
                    && child.getVisibility() == View.VISIBLE && child.getAlpha() > 0f) {
                // Extend the actual sheet drawable under the transparent system bar.
                // Content keeps its existing inset so controls stay above the navigation gestures.
                getSheetDrawingBounds(sheetDrawingBounds);
                float bottom = sheetDrawingBounds.bottom;
                if (bottom < getHeight()) {
                    Drawable background = child.getBackground();
                    if (background == null) {
                        backgroundPaint.setColor(getSheetBackgroundColor());
                        backgroundPaint.setAlpha((int) (Color.alpha(getSheetBackgroundColor()) * child.getAlpha()));
                        canvas.drawRect(sheetDrawingBounds.left, bottom, sheetDrawingBounds.right, getHeight(), backgroundPaint);
                    } else {
                        Rect bounds = new Rect(background.getBounds());
                        Drawable.Callback callback = background.getCallback();
                        int save = canvas.save();
                        canvas.clipRect(sheetDrawingBounds.left, bottom, sheetDrawingBounds.right, getHeight());
                        // Continue the same drawable using the sheet's current transform.
                        canvas.translate(child.getLeft(), child.getTop());
                        canvas.concat(child.getMatrix());
                        final float extensionHeight = child.getHeight()
                                + (getHeight() - bottom) / Math.max(0.001f, child.getScaleY());
                        int layer = canvas.saveLayerAlpha(0, 0, child.getWidth(), extensionHeight,
                                (int) (255 * child.getAlpha()));
                        // Temporary bounds must not schedule another frame on every draw.
                        background.setCallback(null);
                        try {
                            background.setBounds(0, 0, child.getWidth(), (int) Math.ceil(extensionHeight));
                            background.draw(canvas);
                        } finally {
                            background.setBounds(bounds);
                            background.setCallback(callback);
                        }
                        canvas.restoreToCount(layer);
                        canvas.restoreToCount(save);
                    }
                }
            }
            if (child == containerView && predictiveBackTransformActive) {
                getSheetDrawingBounds(sheetDrawingBounds);
                int save = canvas.save();
                if (isExpandedForBack() && child.getScaleX() < 1f) {
                    // Include the status-bar area drawn above the sheet's local origin.
                    sheetDrawingBounds.top -= Math.max(0, child.getTop()) * child.getScaleY();
                    float radius = Math.min(dp(24), Math.max(0f, sheetDrawingBounds.top));
                    predictiveClip.rewind();
                    predictiveClip.addRoundRect(sheetDrawingBounds.left, sheetDrawingBounds.top,
                            sheetDrawingBounds.right, sheetDrawingBounds.bottom + radius,
                            radius, radius, android.graphics.Path.Direction.CW);
                    canvas.clipPath(predictiveClip);
                } else {
                    sheetDrawingBounds.top = 0;
                    canvas.clipRect(sheetDrawingBounds);
                }
                try {
                    return super.drawChild(canvas, child, drawingTime);
                } finally {
                    canvas.restoreToCount(save);
                }
            }
            if (child instanceof CameraView) {
                if (shouldOverlayCameraViewOverNavBar()) {
                    drawNavigationBar(canvas, 1f);
                }
                return super.drawChild(canvas, child, drawingTime);
            }
            return super.drawChild(canvas, child, drawingTime);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean restore = false;
            if (!hasContinuousNavigationBackground() && backgroundPaint.getAlpha() < 255 && drawNavigationBar) {
                float translation = 0;
                if (scrollNavBar || Build.VERSION.SDK_INT >= 29 && getAdditionalMandatoryOffsets() > 0) {
                    float dist = containerView.getMeasuredHeight() - containerView.getTranslationY();
                    translation = Math.max(0, getBottomInset() - dist);
                }
                int navBarHeight = drawNavigationBar ? getBottomInset() : 0;
                canvas.save();
                canvas.clipRect(containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, Region.Op.DIFFERENCE);
                restore = true;
            }
            super.onDraw(canvas);
            if (drawNavigationBar && lastInsets != null && keyboardHeight != 0) {
                backgroundPaint.setColor(behindKeyboardColorKey >= 0 ? getThemedColor(behindKeyboardColorKey) : behindKeyboardColor);
                canvas.drawRect(containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight() - keyboardHeight - (drawNavigationBar ? getBottomInset() : 0), containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() - (drawNavigationBar ? getBottomInset() : 0), backgroundPaint);
            }
            onContainerDraw(canvas);
            if (restore) {
                canvas.restore();
            }
        }

        public void drawNavigationBar(Canvas canvas, float alpha) {
            if (hasContinuousNavigationBackground()) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (navBarColorKey >= 0) {
                    backgroundPaint.setColor(getThemedColor(navBarColorKey));
                } else {
                    backgroundPaint.setColor(navBarColor);
                }
            } else {
                backgroundPaint.setColor(0xff000000);
            }
            if (transitionFromRight && containerView.getVisibility() != View.VISIBLE) {
                return;
            }
            if ((drawNavigationBar && bottomInset != 0) || currentPanTranslationY != 0) {
                float translation = 0;
                int navBarHeight = drawNavigationBar ? getBottomInset() : 0;
                if (scrollNavBar || Build.VERSION.SDK_INT >= 29 && getAdditionalMandatoryOffsets() > 0) {
                    if (drawDoubleNavigationBar) {
                        translation = Math.max(0, Math.min(navBarHeight - currentPanTranslationY, containerView.getTranslationY()));
                    } else {
                        float dist = containerView.getMeasuredHeight() - containerView.getTranslationY();
                        translation = Math.max(0, getBottomInset() - dist);
                    }
                }
                int wasAlpha = backgroundPaint.getAlpha();
                if (transitionFromRight) {
                    alpha *= containerView.getAlpha();
                }
                int left = transitionFromRight ? (int) containerView.getX() : containerView.getLeft();
                if (alpha < 1f) {
                    backgroundPaint.setAlpha((int) (wasAlpha * alpha));
                }
                canvas.drawRect(left + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, backgroundPaint);
                backgroundPaint.setAlpha(wasAlpha);

                if (overlayDrawNavBarColor != 0) {
                    backgroundPaint.setColor(overlayDrawNavBarColor);
                    wasAlpha = backgroundPaint.getAlpha();
                    float addAlpha = AndroidUtilities.getNavigationBarThirdButtonsFactor(navBarHeight);
                    if (alpha < 1f) {
                        backgroundPaint.setAlpha((int) (wasAlpha * alpha * addAlpha));
                        translation = 0;
                    }
                    if (backgroundPaint.getAlpha() > 0) {
                        canvas.drawRect(left + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, backgroundPaint);
                    }
                    backgroundPaint.setAlpha(wasAlpha);
                }
            }
        }
    }

    protected int getBottomSheetWidth(boolean isPortrait, int width,int height) {
        return isPortrait ? width : (int) Math.max(width * 0.8f, Math.min(dp(480), width));
    }

    protected boolean shouldOverlayCameraViewOverNavBar() {
        return false;
    }

    public void setHideSystemVerticalInsets(boolean hideSystemVerticalInsets) {
        ValueAnimator animator = ValueAnimator.ofFloat(hideSystemVerticalInsetsProgress, hideSystemVerticalInsets ? 1f : 0f).setDuration(180);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(animation -> {
            hideSystemVerticalInsetsProgress = (float) animation.getAnimatedValue();
            container.requestLayout();
            containerView.requestLayout();
        });
        animator.start();
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private int getAdditionalMandatoryOffsets() {
        if (!calcMandatoryInsets || lastInsets == null) {
            return 0;
        }
        Insets insets = lastInsets.getSystemGestureInsets();
        return !keyboardVisible && drawNavigationBar && insets != null && (insets.left != 0 || insets.right != 0) ? insets.bottom : 0;
    }

    protected void onContainerLayout(int l, int t, int r, int b) {

    }

    public boolean isKeyboardVisible() {
        return keyboardVisible;
    }

    public int getSystemBottomInset() {
        return lastInsets != null ? lastInsets.getSystemWindowInsetBottom() : 0;
    }

    public interface BottomSheetDelegateInterface {
        void onOpenAnimationStart();
        void onOpenAnimationEnd();
        boolean canDismiss();
    }

    public void setCalcMandatoryInsets(boolean value) {
        calcMandatoryInsets = value;
        drawNavigationBar = value;
    }

    protected final GlassEngine glassEngine = new GlassEngine();

    /* Glass menus: a menu growing out of a button of the sheet, as the menus of the simple headers */

    @Nullable
    private SimpleActionBarMenuOverlay simpleMenuOverlay;
    @Nullable
    private BaseFragmentSimpleGlass simpleMenuGlass;
    @Nullable
    private SimpleButtonMenuHost simpleButtonMenuHost;

    /**
     * The layer where the glass menus of this sheet open, above the sheet. Its glass has its own engine (the sheets'
     * {@link #glassEngine} has their own listeners) and blurs the sheet under the menu.
     */
    public SimpleActionBarMenuOverlay getSimpleMenuOverlay() {
        if (simpleMenuOverlay == null) {
            final GlassEngine engine = new GlassEngine();
            engine.setRoot(container);
            simpleMenuGlass = new BaseFragmentSimpleGlass(engine, () -> getThemedColor(Theme.key_dialogBackground));
            simpleMenuGlass.setViews(container, null, resourcesProvider);
            simpleMenuGlass.setCapture((canvas, position) -> {
                final View sheet = containerView;
                if (sheet == null || sheet.getVisibility() != View.VISIBLE || sheet.getParent() != container) {
                    return;
                }
                canvas.save();
                canvas.translate(sheet.getX(), sheet.getY());
                sheet.draw(canvas);
                canvas.restore();
            });
            simpleMenuOverlay = new SimpleActionBarMenuOverlay(getContext());
            container.addView(simpleMenuOverlay, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }
        return simpleMenuOverlay;
    }

    /** The glass of {@link #getSimpleMenuOverlay()}, for hosts of its menus. */
    public BaseFragmentSimpleGlass getSimpleMenuGlass() {
        getSimpleMenuOverlay();
        return simpleMenuGlass;
    }

    /**
     * Shows the menu of {@code options} growing out of {@code button}, a button without glass of its own (an icon);
     * the rows dismissing it pour it back into the button. Without the button laid out, as a popup.
     */
    public void showSimpleMenu(View button, ItemOptions options) {
        showSimpleMenu(button, options, false);
    }

    /**
     * As {@link #showSimpleMenu(View, ItemOptions)}; with {@code down} the menu always grows down out of the button
     * and rises over it only as far as it has to, staying on the screen.
     */
    public void showSimpleMenu(View button, ItemOptions options, boolean down) {
        if (!(options.getLayout() instanceof ActionBarPopupWindow.ActionBarPopupWindowLayout) || !button.isAttachedToWindow() || button.getWidth() <= 0 || !container.isAttachedToWindow()) { // not isLaidOut(): reset when the sheet's screen comes back
            options.show();
            return;
        }
        final SimpleActionBarMenuOverlay overlay = getSimpleMenuOverlay();
        if (overlay.isOpened()) {
            return;
        }
        if (simpleButtonMenuHost == null) {
            simpleButtonMenuHost = new SimpleButtonMenuHost(overlay, simpleMenuGlass, resourcesProvider);
        }
        simpleButtonMenuHost.setButton(button);
        simpleButtonMenuHost.setMenuDown(down);
        // without a popup window ItemOptions#dismiss only runs this
        options.setOnDismiss(() -> overlay.close(true));
        overlay.open(simpleButtonMenuHost, (ActionBarPopupWindow.ActionBarPopupWindowLayout) options.getLayout());
    }

    /** Whether a glass menu of this sheet is on screen (opening, open or closing). */
    public boolean isSimpleMenuShown() {
        return simpleMenuOverlay != null && simpleMenuOverlay.getVisibility() == View.VISIBLE;
    }

    public static class BottomSheetDelegate implements BottomSheetDelegateInterface {
        @Override
        public void onOpenAnimationStart() {

        }

        @Override
        public void onOpenAnimationEnd() {

        }

        @Override
        public boolean canDismiss() {
            return true;
        }
    }

    public static class BottomSheetCell extends FrameLayout {

        private final Theme.ResourcesProvider resourcesProvider;
        private AnimatedEmojiSpan.TextViewEmojis textView;
        private ImageView imageView;
        private ImageView imageView2;
        int currentType;
        private org.telegram.ui.Components.SheetButtonGlass sheetGlass;
        private Drawable originalFill, originalRipple;

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (currentType != 2) return;
            sheetGlass = org.telegram.ui.Components.SheetButtonGlass.attach(this);
            if (sheetGlass != null) {
                originalFill = textView.getBackground();
                originalRipple = getBackground();
                textView.setBackground(null);
                setBackground(null);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (sheetGlass != null) {
                sheetGlass.detach();
                sheetGlass = null;
                textView.setBackground(originalFill);
                setBackground(originalRipple);
            }
            super.onDetachedFromWindow();
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (sheetGlass != null) {
                MotionEvent local = MotionEvent.obtain(event);
                local.offsetLocation(-textView.getX(), -textView.getY());
                sheetGlass.touch(local);
                local.recycle();
            }
            return super.dispatchTouchEvent(event);
        }

        @Override
        protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
            if (sheetGlass == null || child != textView || !canvas.isHardwareAccelerated()) {
                return super.drawChild(canvas, child, drawingTime);
            }
            int save = canvas.save();
            canvas.translate(child.getX(), child.getY());
            sheetGlass.begin(canvas, getThemedColor(Theme.key_featuredStickers_addButton),
                    child.getWidth(), child.getHeight());
            if (textView.getCurrentTextColor() != sheetGlass.foreground()) textView.setTextColor(sheetGlass.foreground());
            canvas.translate(-child.getX(), -child.getY());
            boolean result = super.drawChild(canvas, child, drawingTime);
            canvas.restoreToCount(save);
            return result;
        }

        public BottomSheetCell(Context context, int type) {
            this(context, type, null);
        }

        public BottomSheetCell(Context context, int type, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            currentType = type;
            if (type != Builder.CELL_TYPE_CALL) {
                setBackgroundDrawable(Theme.getSelectorDrawable(false, resourcesProvider));
            }
            //setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);

            imageView = new ImageView(context);
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(imageView, Theme.key_dialogIcon, resourcesProvider, PorterDuff.Mode.MULTIPLY);
            addView(imageView, LayoutHelper.createFrame(56, 48, Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT)));

            imageView2 = new ImageView(context);
            imageView2.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(imageView2, Theme.key_radioBackgroundChecked, resourcesProvider, PorterDuff.Mode.SRC_IN);
            addView(imageView2, LayoutHelper.createFrame(56, 48, Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)));

            textView = new AnimatedEmojiSpan.TextViewEmojis(context);
            textView.setLines(1);
            textView.setSingleLine(true);
            textView.setGravity(Gravity.CENTER_HORIZONTAL);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            if (type == 0 || type == Builder.CELL_TYPE_CALL) {
                ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL));
            } else if (type == 1) {
                textView.setGravity(Gravity.CENTER);
                ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                textView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
                addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            } else if (type == 2) {
                textView.setGravity(Gravity.CENTER);
                ThemeBind.textColor(textView, Theme.key_featuredStickers_buttonText, resourcesProvider);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                textView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
                textView.setBackground(Theme.AdaptiveRipple.filledRect(getThemedColor(Theme.key_featuredStickers_addButton), 6));
                addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, 0, 16, 16, 16, 16));
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int height = currentType == 2 ? 80 : 48;
            if (currentType == 0) {
                widthMeasureSpec = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY);
            }
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(height), MeasureSpec.EXACTLY));
        }

        public void setTextColor(int color) {
            textView.setTextColor(color);
        }

        public void setIconColor(int color) {
            imageView.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY));
        }

        public void setGravity(int gravity) {
            textView.setGravity(gravity);
        }

        public void setTextAndIcon(CharSequence text, int icon) {
            setTextAndIcon(text, icon, null, false);
        }

        public void setTextAndIcon(CharSequence text, Drawable icon) {
            setTextAndIcon(text, 0, icon, false);
        }

        public void setTextAndIcon(CharSequence text, int icon, Drawable drawable, boolean bigTitle) {
            textView.setText(text);
            if (icon != 0 || drawable != null) {
                if (drawable != null) {
                    imageView.setImageDrawable(drawable);
                } else {
                    imageView.setImageResource(icon);
                }
                imageView.setVisibility(VISIBLE);
                if (bigTitle) {
                    textView.setPadding(dp(LocaleController.isRTL ? 21 : 72), 0, dp(LocaleController.isRTL ? 72 : 21), 0);
                    imageView.setPadding(LocaleController.isRTL ? 0 : dp(5), 0, LocaleController.isRTL ? dp(5) : 5, 0);
                } else {
                    textView.setPadding(dp(LocaleController.isRTL ? 16 : 72), 0, dp(LocaleController.isRTL ? 72 : 16), 0);
                    imageView.setPadding(0, 0, 0, 0);
                }
            } else {
                imageView.setVisibility(INVISIBLE);
                textView.setPadding(dp(bigTitle ? 21 : 16), 0, dp(bigTitle ? 21 : 16), 0);
            }
        }

        private boolean checked;
        public void setChecked(boolean checked) {
            imageView2.setImageResource((this.checked = checked) ? R.drawable.checkbig : 0);
        }

        public boolean isChecked() {
            return checked;
        }

        public AnimatedEmojiSpan.TextViewEmojis getTextView() {
            return textView;
        }

        public ImageView getImageView() {
            return imageView;
        }

        protected int getThemedColor(int key) {
            return Theme.getColor(key, resourcesProvider);
        }

        public boolean isSelected = false;

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (isSelected) {
                info.setSelected(true);
            }
        }
    }

    public void setAllowNestedScroll(boolean value) {
        allowNestedScroll = value;
        if (!allowNestedScroll) {
            containerView.setTranslationY(0);
            onContainerViewTranslation();
        }
    }

    public BottomSheet(Context context, boolean needFocus) {
        this(context, needFocus, null);
    }
    
    public BottomSheet(Context context, boolean needFocus, Theme.ResourcesProvider resourcesProvider) {
        this(context, needFocus, false, resourcesProvider);
    }

    public BottomSheet(Context context, boolean needFocus, boolean edgeToEdge, Theme.ResourcesProvider resourcesProvider) {
        this(context, needFocus, edgeToEdge ? EdgeToEdge.V1 : EdgeToEdge.NONE, resourcesProvider);
    }

    public BottomSheet(Context context, boolean needFocus, EdgeToEdge edgeToEdge, Theme.ResourcesProvider resourcesProvider) {
        super(context, R.style.TransparentDialog);
        // Outside taps are handled by the sheet container after ACTION_UP.
        // Dialog's own outside-down handling races the system Back gesture.
        setCanceledOnTouchOutside(false);
        this.resourcesProvider = resourcesProvider;
        if (BuildConfig.DEBUG_PRIVATE_VERSION) {
            LeakDetector.getInstance().add(this);
        }

        if (edgeToEdge == EdgeToEdge.V2) {
            AndroidUtilities.enableEdgeToEdge(getWindow());
            drawNavigationBar = false;
            doNotOverlayNavigationBar = false;
            drawDoubleNavigationBar = false;
        }

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            if (edgeToEdge != EdgeToEdge.NONE) {
                focusableSoftInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            }
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        }
        ViewConfiguration vc = ViewConfiguration.get(context);
        touchSlop = vc.getScaledTouchSlop();

        Rect padding = new Rect();
        shadowDrawable = new FilterTrackingDrawable(context.getResources().getDrawable(R.drawable.sheet_shadow_round).mutate());
        int backgroundKey = usesSystemMonetSurface() ? Theme.key_windowBackgroundWhite : Theme.key_dialogBackground;
        backgroundColorKey = backgroundKey;
        shadowDrawable.setColorFilter(themedBackgroundFilter = new PorterDuffColorFilter(internalBackgroundColor = getThemedColor(backgroundKey), PorterDuff.Mode.MULTIPLY));
        applySystemNavigationBarColor(internalBackgroundColor);
        if (usesSystemMonetSurface()) {
            navBarColorKey = -1;
            navBarColor = internalBackgroundColor;
            behindKeyboardColorKey = -1;
            behindKeyboardColor = internalBackgroundColor;
            setOverlayNavBarColor(internalBackgroundColor);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                getWindow().setNavigationBarContrastEnforced(false);
            }
        }
        shadowDrawable.getPadding(padding);
        backgroundPaddingLeft = padding.left;
        backgroundPaddingTop = padding.top;

        container = new ContainerView(getContext()) {
            @Override
            public boolean drawChild(Canvas canvas, View child, long drawingTime) {
                try {
                    return super.drawChild(canvas, child, drawingTime);
                } catch (Exception e) {
                    FileLog.e(e);
                }
                return true;
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                mainContainerDispatchDraw(canvas);
            }

            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                lastInsets = null;
                container.requestApplyInsets();
            }

            @Override
            protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                Bulletin.addDelegate(this, new Bulletin.Delegate() {
                    @Override
                    public int getTopOffset(int tag) {
                        return AndroidUtilities.statusBarHeight;
                    }
                });
            }

            @Override
            protected void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                Bulletin.removeDelegate(this);
            }
        };
        container.setClipChildren(false);
        container.setClipToPadding(false);
        container.setBackground(backDrawable);
        focusable = needFocus;
        if (edgeToEdge == EdgeToEdge.NONE) {
            container.setFitsSystemWindows(true);
            container.setOnApplyWindowInsetsListener((v, insets) -> {
                processLegacyContainerInsets(insets);
                if (Build.VERSION.SDK_INT >= 30) {
                    return WindowInsets.CONSUMED;
                } else {
                    return insets.consumeSystemWindowInsets();
                }
            });
        }
        if (Build.VERSION.SDK_INT >= 26 || usesSystemMonetSurface()) {
            container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } else {
            container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }

        backDrawable.setAlpha(0);

        if (edgeToEdge == EdgeToEdge.V2) {
            ViewCompat.setOnApplyWindowInsetsListener(container, this::onApplyWindowInsetsToRoot);
        }
    }

    protected void processLegacyContainerInsets(WindowInsets insets) {
        if (insets == null) {
            return;
        }

        int newTopInset = insets.getSystemWindowInsetTop();
        if ((newTopInset != 0 || AndroidUtilities.isInMultiwindow) && statusBarHeight != newTopInset) {
            statusBarHeight = newTopInset;
        }
        lastInsets = insets;
        container.requestLayout();
        onInsetsChanged();
    }

    protected void onInsetsChanged() {

    }

    protected void mainContainerDispatchDraw(Canvas canvas) {

    }

    public void fixNavigationBar() {
        if (usesSystemMonetSurface()) fixNavigationBar(internalBackgroundColor);
        else fixNavigationBarKey(Theme.key_windowBackgroundGray);
    }

    public void fixNavigationBar(int bgColor) {
        if (usesSystemMonetSurface() && bgColor == getThemedColor(Theme.key_dialogBackground)) {
            bgColor = internalBackgroundColor;
        }
        drawNavigationBar = !occupyNavigationBar;
        drawDoubleNavigationBar = true;
        scrollNavBar = true;
        navBarColorKey = -1;
        fixedNavBarColorKey = -1;
        setOverlayNavBarColor(navBarColor = bgColor);
    }

    private int fixedNavBarColorKey = -1;

    /** like fixNavigationBar(int), but the color follows theme switches (until the navigation bar color is set otherwise) */
    public void fixNavigationBarKey(int key) {
        fixNavigationBar(getThemedColor(key));
        fixedNavBarColorKey = key;
    }

    /** re-reads the background / navigation bar colors that came from theme keys */
    private void updateThemedSheetColors() {
        if (backgroundColorKey >= 0 && shadowDrawable != null && themedBackgroundFilter != null && shadowDrawable.getColorFilter() == themedBackgroundFilter) {
            final int color = getThemedColor(backgroundColorKey);
            if (color != internalBackgroundColor) {
                shadowDrawable.setColorFilter(themedBackgroundFilter = new PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY));
                internalBackgroundColor = color;
                if (container != null) {
                    container.invalidate();
                }
                if (containerView != null) {
                    containerView.invalidate();
                }
            }
        }
        if (fixedNavBarColorKey >= 0 && navBarColorKey < 0 && overlayDrawNavBarColor == navBarColor) {
            final int color = getThemedColor(fixedNavBarColorKey);
            if (color != navBarColor) {
                overlayDrawNavBarColor = navBarColor = color;
                if (container != null) {
                    container.invalidate();
                }
                final boolean light = AndroidUtilities.computePerceivedBrightness(color) > .721;
                if (attachedFragment != null) {
                    AndroidUtilities.setLightNavigationBar(getWindowView(), light);
                } else {
                    AndroidUtilities.setNavigationBarColor(this, color, false);
                    AndroidUtilities.setLightNavigationBar(this, light);
                }
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        org.telegram.ui.Components.IosPopupOpener.registerWindow(getWindow());
        super.onCreate(savedInstanceState);
        onCreateInternal();
    }

    private void onCreateInternal() {

        Window window = null;
        if (attachedFragment != null) {
            attachedFragment.addSheet(this);
            if (attachedFragment.getLayoutContainer() == null) return;

            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm.hideSoftInputFromWindow(attachedFragment.getLayoutContainer().getWindowToken(), InputMethodManager.HIDE_NOT_ALWAYS)) {
                AndroidUtilities.runOnUIThread(() -> {
                    AndroidUtilities.removeFromParent(container);
                    attachedFragment.getLayoutContainer().addView(container);
                }, 80);
            } else {
                AndroidUtilities.removeFromParent(container);
                attachedFragment.getLayoutContainer().addView(container);
            }

        } else {
            window = getWindow();
            window.setWindowAnimations(R.style.DialogNoAnimation);
            setContentView(container, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        if (useLightStatusBar && Build.VERSION.SDK_INT >= 23) {
            int color = Theme.getColor(Theme.key_actionBarDefault, null, true);
            if (AndroidUtilities.computePerceivedBrightness(color) >= 0.721f) {
                int flags = container.getSystemUiVisibility();
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                container.setSystemUiVisibility(flags);
            }
        }
        if (useLightNavBar && Build.VERSION.SDK_INT >= 26) {
            AndroidUtilities.setLightNavigationBar(this, false);
        }

        if (containerView == null) {
            containerView = new FrameLayout(getContext()) {
                @Override
                public boolean hasOverlappingRendering() {
                    return false;
                }

                @Override
                public void setTranslationY(float translationY) {
                    super.setTranslationY(translationY);
                    if (topBulletinContainer != null) {
                        topBulletinContainer.setTranslationY(-(container.getHeight() - containerView.getY()) + backgroundPaddingTop);
                    }
                    onContainerTranslationYChanged(translationY);
                }
            };
            containerView.setBackgroundDrawable(shadowDrawable);
            containerView.setPadding(backgroundPaddingLeft, (applyTopPadding ? dp(8) : 0) + backgroundPaddingTop - 1, backgroundPaddingLeft, (applyBottomPadding ? dp(8) : 0));
        }
        containerView.setVisibility(View.INVISIBLE);
        container.addView(containerView, 0, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        if (topBulletinContainer == null) {
            topBulletinContainer = new FrameLayout(getContext());
            container.addView(topBulletinContainer, container.indexOfChild(containerView) + 1, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));
        }

        int topOffset = 0;
        if (title != null) {
            titleView = new TextView(getContext()) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                    if (multipleLinesTitle) {
                        int topOffset = getMeasuredHeight();
                        if (customView != null) {
                            ((ViewGroup.MarginLayoutParams) customView.getLayoutParams()).topMargin = topOffset;
                        } else if (containerView != null) {
                            for (int i = 1; i < containerView.getChildCount(); ++i) {
                                View child = containerView.getChildAt(i);
                                if (child instanceof BottomSheetCell) {
                                    ((ViewGroup.MarginLayoutParams) child.getLayoutParams()).topMargin = topOffset;
                                    topOffset += dp(48);
                                }
                            }
                        }
                    }
                }
            };
            int height = 48;
            titleView.setText(title);
            if (bigTitle || zxc.iconic.xenon.helpers.TypefaceHelper.supportsRoundedTypeface()) {
                titleView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
            }
            if (bigTitle) {
                ThemeBind.textColor(titleView, Theme.key_dialogTextBlack, resourcesProvider);
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
                titleView.setPadding(dp(21), dp(multipleLinesTitle ? 14 : 6), dp(21), dp(8));
            } else {
                ThemeBind.textColor(titleView, Theme.key_dialogTextGray2, resourcesProvider);
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                titleView.setPadding(dp(16), dp(multipleLinesTitle ? 8 : 0), dp(16), dp(8));
            }
            if (multipleLinesTitle) {
                titleView.setSingleLine(false);
                titleView.setMaxLines(5);
                titleView.setEllipsize(TextUtils.TruncateAt.END);
            } else {
                titleView.setLines(1);
                titleView.setSingleLine(true);
                titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            }
            titleView.setGravity(Gravity.CENTER_VERTICAL);
            containerView.addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, multipleLinesTitle ? ViewGroup.LayoutParams.WRAP_CONTENT : height));
            titleView.setOnTouchListener((v, event) -> true);
            topOffset += height;
        }
        if (customView != null) {
            if (customView.getParent() != null) {
                ViewGroup viewGroup = (ViewGroup) customView.getParent();
                viewGroup.removeView(customView);
            }
            if (!useBackgroundTopPadding) {
                containerView.setClipToPadding(false);
                containerView.setClipChildren(false);
                container.setClipToPadding(false);
                container.setClipChildren(false);
                containerView.addView(customView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, customViewGravity, 0, topOffset, 0, 0));
                ((ViewGroup.MarginLayoutParams) customView.getLayoutParams()).topMargin = -backgroundPaddingTop + dp(topOffset);
            } else {
                containerView.addView(customView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, customViewGravity, 0, topOffset, 0, 0));
            }
        } else {
            if (items != null) {
                FrameLayout rowLayout = null;
                int lastRowLayoutNum = 0;
                for (int a = 0; a < items.length; a++) {
                    if (items[a] == null) {
                        continue;
                    }
                    BottomSheetCell cell = new BottomSheetCell(getContext(), cellType, resourcesProvider);
                    cell.setTextAndIcon(items[a], itemIcons != null ? itemIcons[a] : 0, null, bigTitle);
                    containerView.addView(cell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.LEFT | Gravity.TOP, 0, topOffset, 0, 0));
                    topOffset += 48;
                    cell.setTag(a);
                    cell.setOnClickListener(v -> dismissWithButtonClick((Integer) v.getTag()));
                    itemViews.add(cell);
                }
            }
        }

        if (attachedFragment != null) {

        } else if (window != null) {
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = ViewGroup.LayoutParams.MATCH_PARENT;
            params.gravity = Gravity.TOP | Gravity.LEFT;
            params.dimAmount = 0;
            params.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            if (focusable) {
                params.softInputMode = focusableSoftInputMode;
            } else {
                params.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            }
            if (isFullscreen) {
                params.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                    WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR |
                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
                params.flags |= WindowManager.LayoutParams.FLAG_FULLSCREEN;
                container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN);
            }
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            // same as the activity window: SHORT_EDGES keeps the window out of a cutout on a long edge (e.g. top in landscape), so it ends up below the status bar
            AndroidUtilities.applyEdgeToEdgeLayoutParams(params);
            window.setAttributes(params);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
    }

    public void setUseLightStatusBar(boolean value) {
        useLightStatusBar = value;
        if (Build.VERSION.SDK_INT >= 23) {
            int color = Theme.getColor(Theme.key_actionBarDefault, null, true);
            int flags = container.getSystemUiVisibility();
            if (useLightStatusBar && AndroidUtilities.computePerceivedBrightness(color) >= 0.721f) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags &=~ View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            container.setSystemUiVisibility(flags);
        }
        if (attachedFragment != null) {
            LaunchActivity.instance.checkSystemBarColors(true, true, true);
        }
    }

    @Override
    public boolean isAttachedLightStatusBar() {
        return useLightStatusBar;
    }

    public boolean isFocusable() {
        return focusable;
    }

    public void setFocusable(boolean value) {
        if (focusable == value) {
            return;
        }
        focusable = value;
        Window window = getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        if (focusable) {
            params.softInputMode = focusableSoftInputMode;
            params.flags &=~ WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        } else {
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            params.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        }
        window.setAttributes(params);
    }

    public void setShowWithoutAnimation(boolean value) {
        showWithoutAnimation = value;
    }

    private int internalBackgroundColor;
    private int backgroundColorKey = Theme.key_dialogBackground;
    private PorterDuffColorFilter themedBackgroundFilter;

    /** like setBackgroundColor(int), but the color follows theme switches (until something else recolors the sheet) */
    public void setBackgroundColorKey(int key) {
        setBackgroundColor(getThemedColor(key));
        shadowDrawable.setColorFilter(themedBackgroundFilter = new PorterDuffColorFilter(internalBackgroundColor, PorterDuff.Mode.MULTIPLY));
        backgroundColorKey = key;
    }

    private boolean usesSystemMonetSurface() {
        return Theme.getActiveTheme().isMonet() && Theme.isCurrentThemeDark();
    }

    protected int getSheetBackgroundColor() {
        return internalBackgroundColor;
    }

    protected void applySystemNavigationBarColor(int surfaceColor) {
        AndroidUtilities.setNavigationBarColor(this,
                Build.VERSION.SDK_INT >= 26 ? Color.TRANSPARENT : surfaceColor, false);
        if (Build.VERSION.SDK_INT >= 29 && getWindow() != null) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
    }

    public void setPredictiveBackTransformActive(boolean active) {
        predictiveBackTransformActive = active;
        if (container != null) {
            if (active) container.cancelTouchTracking();
            container.invalidate();
        }
    }

    protected boolean isPredictiveBackTransformActive() {
        return predictiveBackTransformActive;
    }

    public boolean isExpandedForBack() {
        return containerView != null && containerView.getTop() <= getStatusBarHeight() + dp(1);
    }

    private void getSheetDrawingBounds(RectF bounds) {
        bounds.set(backgroundPaddingLeft, 0,
                containerView.getWidth() - backgroundPaddingLeft, containerView.getHeight());
        containerView.getMatrix().mapRect(bounds);
        bounds.offset(containerView.getLeft(), containerView.getTop());
    }

    private boolean hasContinuousNavigationBackground() {
        return !keyboardVisible && !shouldOverlayCameraViewOverNavBar()
                && containerView != null;
    }

    public void setBackgroundColor(int color) {
        shadowDrawable.setColorFilter(color, PorterDuff.Mode.MULTIPLY);
        if (internalBackgroundColor != color) {
            internalBackgroundColor = color;
            behindKeyboardColorKey = -1;
            behindKeyboardColor = color;
            if (usesSystemMonetSurface()) {
                navBarColorKey = -1;
                navBarColor = color;
                setOverlayNavBarColor(color);
            }
            if (container != null) {
                container.invalidate(0,
                    container.getMeasuredHeight() - container.internalPaddingBottom,
                    container.getMeasuredWidth(),
                    container.getMeasuredHeight()
                );
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private void setupBackdropBlur(Activity activity) {
        if (attachedFragment == null && getWindow() == null) return;
        if (backdropBlur != null) backdropBlur.release();
        if (attachedFragment != null) {
            View background = attachedFragment.getFragmentView();
            if (background == null || background == container) return;
            backdropBlur = new WindowBackdropBlur(container, background);
        } else {
            // Blur our own content directly: some compositors accept blur-behind
            // attributes but only display them after a system overlay appears.
            // The sheet has its own window and stays outside this RenderEffect.
            View background = activity.findViewById(android.R.id.content);
            backdropBlur = new WindowBackdropBlur(getWindow(), background, background != null);
        }
        float target = zxc.iconic.xenon.NekoConfig.disableBlurBs ? 0f
                : zxc.iconic.xenon.NekoConfig.blurOverlayRadius * 4f;
        backdropBlur.animateTo(target,
                zxc.iconic.xenon.NekoConfig.blurSmoothly
                        ? zxc.iconic.xenon.NekoConfig.blurAnimationDuration : 0, false);
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    public void applyBlurRadius(int radius) {
        if (backdropBlur != null) {
            backdropBlur.cancelAnimation();
            backdropBlur.setRadius(zxc.iconic.xenon.NekoConfig.disableBlurBs ? 0f : radius * 4f);
        }
    }

    private void animateBackdropBlurOut(long duration) {
        if (backdropBlur == null) return;
        backdropBlur.animateTo(0f,
                zxc.iconic.xenon.NekoConfig.blurSmoothly ? duration : 0, false);
    }

    private void setBackdropBlurProgress(float progress) {
        if (backdropBlur == null) return;
        float clampedProgress = Math.max(0f, Math.min(1f, progress));
        float target = zxc.iconic.xenon.NekoConfig.disableBlurBs ? 0f
                : zxc.iconic.xenon.NekoConfig.blurOverlayRadius * 4f;
        float radius = target * (1f - clampedProgress);
        if (backdropBlur.getRadius() != radius) backdropBlur.setRadius(radius);
    }

    @Override
    public void show() {
        if (!AndroidUtilities.isSafeToShow(getContext())) return;
        if (attachedFragment != null) {
            onCreateInternal();
        } else {
            super.show();
            zxc.iconic.xenon.helpers.ClientFonts.observeWindow(getWindow().getDecorView());
        zxc.iconic.xenon.helpers.RoundedUiFonts.observe(getWindow().getDecorView());
        }
        if (Build.VERSION.SDK_INT >= 34 && zxc.iconic.xenon.NekoConfig.predictiveBackAnimation) {
            registerPredictiveBack();
        }
        setShowing(true);
        if (focusable) {
            getWindow().setSoftInputMode(focusableSoftInputMode);
        }
        dismissed = false;
        cancelSheetAnimation();
        // Cancel callbacks from an earlier sheet animation before creating the
        // new blur controller, otherwise they can release the newly opened blur.
        if (Build.VERSION.SDK_INT >= 31 && zxc.iconic.xenon.NekoConfig.blurOverlay) {
            Activity activity = AndroidUtilities.findActivity(getContext());
            if (activity != null && !activity.isFinishing()) setupBackdropBlur(activity);
        }
        containerView.measure(
            View.MeasureSpec.makeMeasureSpec(AndroidUtilities.displaySize.x + backgroundPaddingLeft * 2, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(AndroidUtilities.displaySize.y, View.MeasureSpec.AT_MOST)
        );
        if (showWithoutAnimation) {
            backDrawable.setAlpha(dimBehind ? dimBehindAlpha : 0);
            containerView.setTranslationY(0);
            onContainerViewTranslation();
            return;
        }
        backDrawable.setAlpha(0);
        layoutCount = 2;
        containerView.setTranslationY(AndroidUtilities.statusBarHeight * (1f - hideSystemVerticalInsetsProgress) + containerView.getMeasuredHeight() + (scrollNavBar ? Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())) : 0));
        onContainerViewTranslation();
        long delay = openNoDelay ? 0 : 150;
        if (waitingKeyboard) {
            delay = 500;
        }
        AndroidUtilities.runOnUIThread(startAnimationRunnable = new Runnable() {
            @Override
            public void run() {
                if (startAnimationRunnable != this || dismissed) {
                    return;
                }
                startAnimationRunnable = null;
                startOpenAnimation();
            }
        }, delay);
    }

    public Drawable getBackDrawable() {
        return backDrawable;
    }

    public int getBackgroundPaddingTop() {
        return backgroundPaddingTop ;
    }

    protected boolean canDismissWithSwipe() {
        return canDismissWithSwipe;
    }

    public void setCanDismissWithSwipe(boolean value) {
        canDismissWithSwipe = value;
    }

    protected boolean onContainerTouchEvent(MotionEvent event) {
        return false;
    }
    protected boolean onScrollUp(float translationY) {
        return false;
    }
    protected void onScrollUpEnd(float translationY) {
    }
    protected void onScrollUpBegin(float translationY) {}

    public void setCustomView(View view) {
        customView = view;
    }

    public void setTitle(CharSequence value) {
        setTitle(value, false);
    }

    public void setTitle(CharSequence value, boolean big) {
        title = value;
        bigTitle = big;
    }

    public void setApplyTopPadding(boolean value) {
        applyTopPadding = value;
    }

    public void setApplyBottomPadding(boolean value) {
        applyBottomPadding = value;
    }

    protected boolean onCustomMeasure(View view, int width, int height) {
        return false;
    }

    protected boolean onCustomLayout(View view, int left, int top, int right, int bottom) {
        return false;
    }

    protected void onDismissWithTouchOutside() {
        dismiss();
    }

    protected boolean canDismissWithTouchOutside() {
        return canDismissWithTouchOutside;
    }

    protected boolean isTouchOutside(float x, float y) {
        if (topBulletinContainer != null && topBulletinContainer.getChildCount() > 0) {
            View bulletinLayout = topBulletinContainer.getChildAt(0);
            if (
                y >= topBulletinContainer.getY() + bulletinLayout.getY() &&
                y <= topBulletinContainer.getY() + bulletinLayout.getY() + bulletinLayout.getHeight() &&
                x >= topBulletinContainer.getX() + bulletinLayout.getX() &&
                x <= topBulletinContainer.getX() + bulletinLayout.getX() + bulletinLayout.getWidth()
            )
                return false;
        }
        return y < containerView.getTop() || x < containerView.getLeft() || x > containerView.getRight();
    }

    public void setCanDismissWithTouchOutside(boolean value) {
        canDismissWithTouchOutside = value;
    }

    public TextView getTitleView() {
        return titleView;
    }

    protected void onContainerTranslationYChanged(float translationY) {
        if (container != null) {
            container.invalidate();
        }
    }

    protected void cancelSheetAnimation() {
        if (currentSheetAnimation != null) {
            currentSheetAnimation.cancel();
            currentSheetAnimation = null;
        }
        currentSheetAnimationType = 0;
    }

    public void setOnHideListener(OnDismissListener listener) {
        onHideListener = listener;
    }

    protected int getTargetOpenTranslationY() {
        return 0;
    }

    private static float getOpenSpringInterpolation(float progress) {
        if (progress <= 0f) return 0f;
        if (progress >= 1f) return 1f;
        // Material 3 Expressive default spatial spring: stiffness 380, damping ratio 0.8.
        // Evaluate in seconds, with unit mass and zero initial velocity.
        final double omega = Math.sqrt(380.0);
        final double dampingRatio = 0.8;
        final double dampedOmega = omega * Math.sqrt(1.0 - dampingRatio * dampingRatio);
        final double time = progress * OPEN_SPRING_DURATION_MS / 1000.0;
        return (float) (1.0 - Math.exp(-dampingRatio * omega * time)
                * (Math.cos(dampedOmega * time)
                + dampingRatio * omega / dampedOmega * Math.sin(dampedOmega * time)));
    }

    private void startOpenAnimation() {
        if (dismissed) {
            return;
        }
        containerView.setVisibility(View.VISIBLE);

        if (!onCustomOpenAnimation()) {
            if (useHardwareLayer) {
                container.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }
            if (transitionFromRight) {
                containerView.setTranslationX(dp(48));
                containerView.setAlpha(0);
                containerView.setTranslationY(0);
            } else {
                containerView.setTranslationY(getContainerViewHeight()
                    + keyboardHeight
                    + dp(10)
                    + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())));
            }
            onContainerViewTranslation();
            currentSheetAnimationType = 1;
            if (navigationBarAnimation != null) {
                navigationBarAnimation.cancel();
            }
            navigationBarAnimation = ValueAnimator.ofFloat(navigationBarAlpha, 1f);
            navigationBarAnimation.addUpdateListener(a -> {
                navigationBarAlpha = (float) a.getAnimatedValue();
                if (container != null) {
                    container.invalidate();
                }
            });
            currentSheetAnimation = new AnimatorSet();
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(containerView, View.TRANSLATION_X, 0));
            animators.add(ObjectAnimator.ofFloat(containerView, View.ALPHA, 1f));
            final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y, 0);
            anim.addUpdateListener(a -> onContainerViewTranslation());
            animators.add(anim);
            animators.add(ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, dimBehind ? dimBehindAlpha : 0));
            animators.add(navigationBarAnimation);
            appendOpenAnimator(true, animators);
            currentSheetAnimation.playTogether(animators);
            // Only spatial motion may overshoot; alpha and scrim effects stay monotonic.
            for (Animator animator : animators) {
                animator.setDuration(transitionFromRight ? 250 : 400);
                animator.setInterpolator(transitionFromRight
                        ? CubicBezierInterpolator.DEFAULT : CubicBezierInterpolator.EASE_OUT_QUINT);
            }
            if (!transitionFromRight) {
                anim.setInterpolator(openInterpolator);
                if (openInterpolator == DEFAULT_OPEN_INTERPOLATOR) {
                    anim.setDuration(OPEN_SPRING_DURATION_MS);
                }
            }
            navigationBarAnimation.setDuration(250);
            currentSheetAnimation.setStartDelay(waitingKeyboard ? 0 : 20);
            int finalAccount = currentAccount;
            notificationsLocker.lock();
            currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                        currentSheetAnimation = null;
                        currentSheetAnimationType = 0;
                        onOpenAnimationEnd();
                        if (delegate != null) {
                            delegate.onOpenAnimationEnd();
                        }
                        if (useHardwareLayer) {
                            container.setLayerType(View.LAYER_TYPE_NONE, null);
                        }

                        if (isFullscreen) {
                            WindowManager.LayoutParams params = getWindow().getAttributes();
                            params.flags &= ~WindowManager.LayoutParams.FLAG_FULLSCREEN;
                            getWindow().setAttributes(params);
                        }
                    }
                    if (pauseAllHeavyOperations) {
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
                    }
                    notificationsLocker.unlock();
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                        currentSheetAnimation = null;
                        currentSheetAnimationType = 0;
                    }
                }
            });
            if (pauseAllHeavyOperations) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
            }
            currentSheetAnimation.start();
        }
    }

    public void setDelegate(BottomSheetDelegateInterface bottomSheetDelegate) {
        delegate = bottomSheetDelegate;
    }

    public ContainerView getContainer() {
        return container;
    }

    public ViewGroup getSheetContainer() {
        return containerView;
    }

    public int getTag() {
        return tag;
    }

    public BottomSheet setDimBehind(boolean value) {
        dimBehind = value;
        return this;
    }

    public void setDimBehindAlpha(int value) {
        dimBehindAlpha = value;
    }

    public void setItemText(int item, CharSequence text) {
        if (item < 0 || item >= itemViews.size()) {
            return;
        }
        BottomSheetCell cell = itemViews.get(item);
        cell.textView.setText(text);
    }

    public void setItemColor(int item, int color, int icon) {
        if (item < 0 || item >= itemViews.size()) {
            return;
        }
        BottomSheetCell cell = itemViews.get(item);
        cell.textView.setTextColor(color);
        cell.imageView.setColorFilter(new PorterDuffColorFilter(icon, PorterDuff.Mode.MULTIPLY));
    }

    public ArrayList<BottomSheetCell> getItemViews() {
        return itemViews;
    }

    public void setItems(CharSequence[] i, int[] icons, final OnClickListener listener) {
        items = i;
        itemIcons = icons;
        onClickListener = listener;
    }

    public void setTitleColor(int color) {
        if (titleView == null) {
            return;
        }
        titleView.setTextColor(color);
    }

    public boolean isDismissed() {
        return dismissed;
    }

    public void dismissWithButtonClick(final int item) {
        if (dismissed) {
            return;
        }
        dismissed = true;
        if (backdropBlur != null) backdropBlur.cancelAnimation();
        cancelSheetAnimation();
        currentSheetAnimationType = 2;
        currentSheetAnimation = new AnimatorSet();
        final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y, getContainerViewHeight()
                + keyboardHeight
                + dp(10)
                + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())));
        anim.addUpdateListener(a -> onContainerViewTranslation());
        currentSheetAnimation.playTogether(
                anim,
                ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, 0)
        );
        long duration = cellType == Builder.CELL_TYPE_CALL ? 330 : 180;
        currentSheetAnimation.setDuration(duration);
        animateBackdropBlurOut(duration);
        currentSheetAnimation.setInterpolator(CubicBezierInterpolator.EASE_OUT);
        currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                    currentSheetAnimation = null;
                    currentSheetAnimationType = 0;
                    if (onClickListener != null) {
                        onClickListener.onClick(BottomSheet.this, item);
                    }
                    AndroidUtilities.runOnUIThread(() -> {
                        if (onHideListener != null) {
                            onHideListener.onDismiss(BottomSheet.this);
                        }
                        try {
                            dismissInternal();
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
                    });
                }
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                    currentSheetAnimation = null;
                    currentSheetAnimationType = 0;
                }
            }
        });
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
        currentSheetAnimation.start();

        if (cellType == Builder.CELL_TYPE_CALL && selectedPos != null) {
            int color1 = getItemViews().get(selectedPos).getTextView().getCurrentTextColor();
            int color2 = getItemViews().get(item).getTextView().getCurrentTextColor();
            ValueAnimator animator = ValueAnimator.ofArgb(color1, color2);
            animator.addUpdateListener(a -> {
                int color = (int) a.getAnimatedValue();
                setItemColor(selectedPos, color, color);
            });
            animator.setDuration(130);
            animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animator.start();
            ValueAnimator animator2 = ValueAnimator.ofArgb(color2, color1);
            animator2.addUpdateListener(a -> {
                int color = (int) a.getAnimatedValue();
                setItemColor(item, color, color);
            });
            animator2.setDuration(130);
            animator2.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animator2.start();
        }
    }

    @Override
    public boolean dispatchTouchEvent(@NonNull MotionEvent ev) {
        if (dismissed) {
            return false;
        }
        return super.dispatchTouchEvent(ev);
    }

    public void onDismissAnimationStart() {}

    public int getContainerViewHeight() {
        if (containerView == null) {
            return 0;
        }
        return containerView.getMeasuredHeight();
    }

    protected boolean canSwipeToBack(MotionEvent event) {
        return false;
    }

    private boolean forceKeyboardOnDismiss;
    public void forceKeyboardOnDismiss() {
        forceKeyboardOnDismiss = true;
    }

    @Override
    public View getWindowView() {
        return container;
    }

    @Override
    public boolean isShown() {
        return !dismissed;
    }

    protected void appendOpenAnimator(boolean opening, ArrayList<Animator> animators) {

    }

    @Override
    public void dismiss() {
        if (delegate != null && !delegate.canDismiss()) {
            return;
        }
        if (dismissed) {
            return;
        }
        dismissed = true;
        if (backdropBlur != null) backdropBlur.cancelAnimation();
        final boolean predictiveDismiss = predictiveBackDismissProgress >= 0f;
        if (simpleMenuOverlay != null) {
            simpleMenuOverlay.close(false);
        }
        if (onHideListener != null) {
            onHideListener.onDismiss(this);
        }
        cancelSheetAnimation();
        long duration = 0;
        onDismissAnimationStart();
        if (skipDismissAnimation) {
            animateBackdropBlurOut(0);
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    dismissInternal();
                } catch (Exception e) {
                    FileLog.e(e);
                }
            });
        } else {
            if (!allowCustomAnimation || !onCustomCloseAnimation()) {
                AndroidUtilities.hideKeyboard(container);
                currentSheetAnimationType = 2;
                if (navigationBarAnimation != null) {
                    navigationBarAnimation.cancel();
                }
                navigationBarAnimation = ValueAnimator.ofFloat(navigationBarAlpha, 0f);
                navigationBarAnimation.addUpdateListener(a -> {
                    navigationBarAlpha = (float) a.getAnimatedValue();
                    if (container != null) {
                        container.invalidate();
                    }
                });
                currentSheetAnimation = new AnimatorSet();
                ArrayList<Animator> animators = new ArrayList<>();
                if (containerView != null) {
                    if (transitionFromRight) {
                        final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_X, dp(48));
                        anim.addUpdateListener(a -> onContainerViewTranslation());
                        animators.add(anim);
                        animators.add(ObjectAnimator.ofFloat(containerView, View.ALPHA, 0));
                    } else {
                        final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y,
                                getDismissTranslationY(predictiveDismiss));
                        anim.addUpdateListener(a -> onContainerViewTranslation());
                        animators.add(anim);
                    }
                }
                if (predictiveDismiss) {
                    ValueAnimator backdrop = ValueAnimator.ofFloat(predictiveBackDismissProgress, 1f);
                    backdrop.addUpdateListener(a -> setPredictiveBackProgress((float) a.getAnimatedValue()));
                    animators.add(backdrop);
                } else {
                    animators.add(ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, 0));
                }
                animators.add(navigationBarAnimation);
                appendOpenAnimator(false, animators);
                currentSheetAnimation.playTogether(animators);

                if (predictiveDismiss && !transitionFromRight) {
                    duration = getPredictiveBackDismissDuration();
                    currentSheetAnimation.setDuration(duration);
                    currentSheetAnimation.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
                } else if (transitionFromRight) {
                    currentSheetAnimation.setDuration(200);
                    currentSheetAnimation.setInterpolator(CubicBezierInterpolator.DEFAULT);
                } else {
                    currentSheetAnimation.setDuration(duration = 250);
                    currentSheetAnimation.setInterpolator(CubicBezierInterpolator.EASE_OUT);
                }
                currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                            currentSheetAnimation = null;
                            currentSheetAnimationType = 0;
                            AndroidUtilities.runOnUIThread(() -> {
                                try {
                                    dismissInternal();
                                } catch (Exception e) {
                                    FileLog.e(e);
                                }
                            });
                        }
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
                    }

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                            currentSheetAnimation = null;
                            currentSheetAnimationType = 0;
                        }
                    }
                });
                if (!predictiveDismiss) animateBackdropBlurOut(duration);
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
                currentSheetAnimation.start();
            } else {
                animateBackdropBlurOut(zxc.iconic.xenon.NekoConfig.blurAnimationDuration);
            }
        }

        Bulletin bulletin = Bulletin.getVisibleBulletin();
        if (bulletin != null && bulletin.isShowing() && bulletin.hideAfterBottomSheet) {
            if (duration > 0) {
                bulletin.hide((long) (duration * 0.6f));
            } else {
                bulletin.hide();
            }
        }
        setShowing(false);
    }

    @Override
    public void dismiss(boolean tabs) {
        this.dismiss();
    }

    @Override
    public void release() {
        dismissInternal();
    }

    @Override
    public boolean isFullyVisible() {
        return false;
    }

    @Override
    public boolean attachedToParent() {
        return container != null && container.isAttachedToWindow();
    }

    @Override
    public boolean showDialog(Dialog dialog) {
        return false;
    }

    @Override
    public void setKeyboardHeightFromParent(int keyboardHeight) {

    }


    protected void onContainerViewTranslation() {
    }

    @Override
    public int getNavigationBarColor(int color) {
        if (Build.VERSION.SDK_INT >= 26) {
            return Color.TRANSPARENT;
        }
        final float t;
        if (!attachedToParent() || containerView == null) {
            t = 0;
        } else if (transitionFromRight) {
            t = containerView.getAlpha();
        } else {
            final float fullHeight = getContainerViewHeight() + keyboardHeight + dp(10) + (scrollNavBar ? Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())) : 0);
            t = Utilities.clamp01(1f - containerView.getTranslationY() / fullHeight);
        }
        return ColorUtils.blendARGB(color, navBarColor, t);
    }

    @Override
    public void setOnDismissListener(Runnable onDismiss) {
        if (onDismiss != null) {
            setOnHideListener(d -> onDismiss.run());
        }
    }

    @Override
    public void setOnDismissListener(@Nullable OnDismissListener listener) {
        super.setOnDismissListener(listener);
    }

    public int getSheetAnimationType() {
        return currentSheetAnimationType;
    }

    public void dismissInternal() {
        if (Build.VERSION.SDK_INT >= 34) {
            unregisterPredictiveBack();
        }
        if (backdropBlur != null) backdropBlur.release();
        backdropBlur = null;
        if (attachedFragment != null) {
            attachedFragment.removeSheet(this);
            AndroidUtilities.removeFromParent(container);
        } else {
            try {
                super.dismiss();
            } catch (Exception e) {
                //ignore: not attached to window manager
                FileLog.e(e, false);
            }
        }
    }

    protected boolean onCustomCloseAnimation() {
        return false;
    }

    protected boolean onCustomOpenAnimation() {
        return false;
    }

    public static class Builder {

        public static int CELL_TYPE_CALL = 4;

        public BottomSheet bottomSheet;

        public Builder(Context context) {
            this(context, false);
        }

        public Builder(Context context, int bgColor) {
            this(context, false, null, bgColor);
        }

        public Builder(Context context, boolean needFocus) {
            this(context, needFocus, null);
        }

        public Builder(Context context, boolean needFocus, int bgColor) {
            this(context, needFocus, null, bgColor);
        }

        public Builder(Context context, boolean needFocus, Theme.ResourcesProvider resourcesProvider) {
            bottomSheet = new BottomSheet(context, needFocus, resourcesProvider);
            bottomSheet.fixNavigationBar();
        }

        public Builder(Context context, boolean needFocus, Theme.ResourcesProvider resourcesProvider, int bgColor) {
            bottomSheet = new BottomSheet(context, needFocus, resourcesProvider);
            bottomSheet.setBackgroundColor(bgColor);
            bottomSheet.fixNavigationBar(bgColor);
        }

        public Builder setItems(CharSequence[] items, final OnClickListener onClickListener) {
            bottomSheet.items = items;
            bottomSheet.onClickListener = onClickListener;
            return this;
        }

        public Builder setItems(CharSequence[] items, int[] icons, final OnClickListener onClickListener) {
            bottomSheet.items = items;
            bottomSheet.itemIcons = icons;
            bottomSheet.onClickListener = onClickListener;
            return this;
        }

        public Builder setCustomView(View view) {
            bottomSheet.customView = view;
            return this;
        }

        public Builder setCustomView(View view, int gravity) {
            bottomSheet.customView = view;
            bottomSheet.customViewGravity = gravity;
            return this;
        }

        public View getCustomView() {
            return bottomSheet.customView;
        }

        public Builder setTitle(CharSequence title) {
            return setTitle(title, false);
        }

        public Builder setTitle(CharSequence title, boolean big) {
            bottomSheet.title = title;
            bottomSheet.bigTitle = big;
            return this;
        }

        public Builder selectedPos(Integer pos) {
            bottomSheet.selectedPos = pos;
            return this;
        }

        public Builder setCellType(int cellType) {
            bottomSheet.cellType = cellType;
            return this;
        }

        public Builder setTitleMultipleLines(boolean allowMultipleLines) {
            bottomSheet.multipleLinesTitle = allowMultipleLines;
            return this;
        }

        public BottomSheet create() {
            return bottomSheet;
        }

        public BottomSheet setDimBehind(boolean value) {
            bottomSheet.dimBehind = value;
            return bottomSheet;
        }

        public BottomSheet show() {
            bottomSheet.show();
            return bottomSheet;
        }

        public Builder setTag(int tag) {
            bottomSheet.tag = tag;
            return this;
        }

        public Builder setUseHardwareLayer(boolean value) {
            bottomSheet.useHardwareLayer = value;
            return this;
        }

        public Builder setDelegate(BottomSheetDelegate delegate) {
            bottomSheet.setDelegate(delegate);
            return this;
        }

        public Builder setApplyTopPadding(boolean value) {
            bottomSheet.applyTopPadding = value;
            return this;
        }

        public Builder setApplyBottomPadding(boolean value) {
            bottomSheet.applyBottomPadding = value;
            return this;
        }

        public Runnable getDismissRunnable() {
            return bottomSheet.dismissRunnable;
        }

        public BottomSheet setUseFullWidth(boolean value) {
            bottomSheet.fullWidth = value;
            return bottomSheet;
        }

        public BottomSheet setUseFullscreen(boolean value) {
            bottomSheet.isFullscreen = value;
            return bottomSheet;
        }

        public Builder setOnPreDismissListener(OnDismissListener onDismissListener) {
            bottomSheet.setOnHideListener(onDismissListener);
            return this;
        }
    }

    public int getLeftInset() {
        if (lastInsets != null) {
            float inset;
            if (AVOID_SYSTEM_CUTOUT_FULLSCREEN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && lastInsets.getDisplayCutout() != null) {
                inset = lastInsets.getDisplayCutout().getSafeInsetLeft() + (lastInsets.getSystemWindowInsetLeft() - lastInsets.getDisplayCutout().getSafeInsetLeft()) * (1f - hideSystemVerticalInsetsProgress);
            } else {
                inset = lastInsets.getSystemWindowInsetLeft() * (1f - hideSystemVerticalInsetsProgress);
            }
            return (int) inset;
        }
        return 0;
    }

    public int getRightInset() {
        if (lastInsets != null) {
            float inset;
            if (AVOID_SYSTEM_CUTOUT_FULLSCREEN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && lastInsets.getDisplayCutout() != null) {
                inset = lastInsets.getDisplayCutout().getSafeInsetRight() + (lastInsets.getSystemWindowInsetRight() - lastInsets.getDisplayCutout().getSafeInsetRight()) * (1f - hideSystemVerticalInsetsProgress);
            } else {
                inset = lastInsets.getSystemWindowInsetRight() * (1f - hideSystemVerticalInsetsProgress);
            }
            return (int) inset;
        }
        return 0;
    }

    public int getStatusBarHeight() {
        return (int) (statusBarHeight * (1f - hideSystemVerticalInsetsProgress));
    }

    public int getBottomInset() {
        return (int) (bottomInset * (1f - hideSystemVerticalInsetsProgress));
    }

    public int getKeyboardHeight() {
        return keyboardHeight;
    }

    public void setSkipDismissAnimation(boolean skip) {
        this.skipDismissAnimation = skip;
    }

    private float getDismissTranslationY(boolean predictiveDismiss) {
        final float height = predictiveDismiss
                ? containerView.getHeight() * containerView.getScaleY()
                : getContainerViewHeight() + dp(10);
        return height + (forceKeyboardOnDismiss ? lastKeyboardHeight : keyboardHeight)
                + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset()));
    }

    private int getPredictiveBackDismissDuration() {
        final int maxDuration = com.google.android.material.motion.MotionUtils.resolveThemeDuration(
                getContext(), com.google.android.material.R.attr.motionDurationMedium2, 300);
        final int minDuration = com.google.android.material.motion.MotionUtils.resolveThemeDuration(
                getContext(), com.google.android.material.R.attr.motionDurationShort3, 150);
        return Math.round(maxDuration + (minDuration - maxDuration) * predictiveBackDismissProgress);
    }

    /** Apply Material finish timing only if the Back handler actually dismisses this sheet. */
    public void dispatchPredictiveBack(float progress) {
        predictiveBackDismissProgress = Math.max(0f, Math.min(1f, progress));
        try {
            onBackPressed();
        } finally {
            predictiveBackDismissProgress = -1f;
        }
    }

    public void predictiveBackFinish() {
        if (dismissed) return;
        dismissed = true;
        dismissInternal();
    }

    public void setPredictiveBackProgress(float progress) {
        float p = Math.max(0f, Math.min(1f, progress));
        if (backdropBlur != null) {
            backdropBlur.cancelAnimation();
            setBackdropBlurProgress(p);
        }
        if (dimBehind) {
            backDrawable.setAlpha((int) (dimBehindAlpha * (1f - p)));
        }
    }

    @RequiresApi(34)
    private void registerPredictiveBack() {
        if (predictiveBackCallback != null) return;
        OnBackAnimationCallback callback = zxc.iconic.xenon.helpers.BottomSheetPredictiveBack.createCallback(this);
        OnBackInvokedDispatcher dispatcher = getBackDispatcher();
        if (dispatcher != null) {
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
            predictiveBackDispatcher = dispatcher;
            predictiveBackCallback = callback;
        }
    }

    @RequiresApi(34)
    private void unregisterPredictiveBack() {
        if (predictiveBackCallback == null) return;
        OnBackInvokedDispatcher dispatcher = predictiveBackDispatcher;
        if (dispatcher != null) {
            dispatcher.unregisterOnBackInvokedCallback(predictiveBackCallback);
        }
        zxc.iconic.xenon.helpers.BottomSheetPredictiveBack.releaseCallback(predictiveBackCallback);
        predictiveBackCallback = null;
        predictiveBackDispatcher = null;
    }

    @RequiresApi(34)
    private OnBackInvokedDispatcher getBackDispatcher() {
        if (attachedFragment != null) {
            if (attachedFragment.getLayoutContainer() != null) {
                try {
                    java.lang.reflect.Method vm = View.class.getMethod("getOnBackInvokedDispatcher");
                    return (OnBackInvokedDispatcher) vm.invoke(attachedFragment.getLayoutContainer());
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
            if (LaunchActivity.instance != null) {
                return LaunchActivity.instance.getOnBackInvokedDispatcher();
            }
        }
        try {
            java.lang.reflect.Method m = Window.class.getMethod("getOnBackInvokedDispatcher");
            Window w = getWindow();
            if (w != null) {
                return (OnBackInvokedDispatcher) m.invoke(w);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return null;
    }

    public void onConfigurationChanged(android.content.res.Configuration newConfig) {

    }

    public void onContainerDraw(Canvas canvas) {

    }

    public ArrayList<ThemeDescription> getThemeDescriptions() {
        return null;
    }

    public void setCurrentPanTranslationY(float currentPanTranslationY) {
        this.currentPanTranslationY = currentPanTranslationY;
        container.invalidate();
    }

    private int overlayDrawNavBarColor;

    public void setOverlayNavBarColor(int color) {
        overlayDrawNavBarColor = color;
        if (container != null) {
            container.invalidate();
        }

        if (attachedFragment != null) {
            LaunchActivity.instance.checkSystemBarColors(true, true, true);
            AndroidUtilities.setLightNavigationBar(getWindowView(), AndroidUtilities.computePerceivedBrightness(getSheetBackgroundColor()) >= .721f);
//            AndroidUtilities.setLightStatusBar(dialog != null ? dialog.windowView : windowView, attachedToActionBar && AndroidUtilities.computePerceivedBrightness(actionBar.getBackgroundColor()) > .721f);
            return;
        }
//        if (Color.alpha(color) > 120) {
//            AndroidUtilities.setLightStatusBar(getWindow(), false);
//            AndroidUtilities.setLightNavigationBar(getWindow(), false);
//        } else {
//            AndroidUtilities.setLightStatusBar(getWindow(), !useLightStatusBar);
//            AndroidUtilities.setLightNavigationBar(getWindow(), !useLightNavBar);
//        }
        applySystemNavigationBarColor(overlayDrawNavBarColor);
        AndroidUtilities.setLightNavigationBar(this, AndroidUtilities.computePerceivedBrightness(overlayDrawNavBarColor) > .721);
    }

    public ViewGroup getContainerView() {
        return containerView;
    }

    public int getCurrentAccount() {
        return currentAccount;
    }

    protected int getThemedColor(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    public void setOpenNoDelay(boolean openNoDelay) {
        this.openNoDelay = openNoDelay;
    }

    public int getBackgroundPaddingLeft() {
        return this.backgroundPaddingLeft;
    }

    private void setShowing(boolean showing) {
        if (this.showing == showing) {
            return;
        }
        this.showing = showing;
        if (openedLayerNum > 0) {
            if (showing) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, openedLayerNum);
            } else {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, openedLayerNum);
            }
        }
    }

    @Override
    public boolean dispatchKeyEvent(@NonNull KeyEvent event) {
        return super.dispatchKeyEvent(event);
    }

    public void setImageReceiverNumLevel(int playingImages, int onShowing) {
        this.playingImagesLayerNum = playingImages;
        this.openedLayerNum = onShowing;
    }

    private long smoothContainerViewLayoutUntil = -1;
    public void smoothContainerViewLayout() {
        smoothContainerViewLayoutUntil = System.currentTimeMillis() + 80;
    }

    protected void onSmoothContainerViewLayout(float ty) {
        if (container != null) {
            container.invalidate();
        }
    }


    public BaseFragment attachedFragment;

    public void makeAttached(BaseFragment fragment) {
        if (AndroidUtilities.isTablet()) return;
        if (fragment != null && fragment.isSupportEdgeToEdge()) return;
        this.attachedFragment = fragment;
        if (backDrawable != null) {
            backDrawable.bgPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
        }
    }

    @Override
    public boolean onAttachedBackPressed() {
        onBackPressed();
        return true;
    }

    @Override
    public void onBackPressed() {
        if (simpleMenuOverlay != null && simpleMenuOverlay.isOpened()) {
            simpleMenuOverlay.close(true);
            return;
        }
        if (attachedFragment == null) {
            super.onBackPressed();
        } else {
            dismiss();
        }
    }

    private WindowVisibilityManager windowVisibilityManager;

    public WindowVisibilityManager.Controller obtainWindowVisibilityController() {
        if (windowVisibilityManager == null) {
            windowVisibilityManager = new WindowVisibilityManager(getWindow());
        }
        return windowVisibilityManager.obtainController();
    }

    public Theme.ResourcesProvider getResourcesProvider() {
        return resourcesProvider;
    }

    protected void onSwipeStarts() {}

    @Override
    public BulletinFactory getBulletinFactory() {
        return BulletinFactory.of(topBulletinContainer, resourcesProvider);
    }

    public enum EdgeToEdge {
        NONE,
        V1,
        V2
    }

    @NonNull
    protected WindowInsetsCompat onApplyWindowInsetsToRoot(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        return insets;
    }
}
