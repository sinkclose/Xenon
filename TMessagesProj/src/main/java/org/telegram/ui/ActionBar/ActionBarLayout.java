/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.ActionBar;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.Utilities.clamp01;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.RelativeLayout;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.math.MathUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnimationNotificationsLocker;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.utils.ViewOutlineProviderImpl;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.BackButtonMenu;
import org.telegram.ui.EmptyBaseFragment;
import org.telegram.ui.MainTabsActivity;
import org.telegram.ui.bots.BotWebViewSheet;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.AttachSheetDialog;
import org.telegram.ui.Components.ChatAttachAlert;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FloatingDebug.FloatingDebugController;
import org.telegram.ui.Components.FloatingDebug.FloatingDebugProvider;
import org.telegram.ui.Components.GroupCallPip;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.Components.ProfileTouchTrace;
import org.telegram.ui.Stories.StoryViewer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import zxc.iconic.xenon.FragmentPreviewWindow;

import zxc.iconic.xenon.NekoConfig;
import zxc.iconic.xenon.helpers.NavigationTransition;
import zxc.iconic.xenon.helpers.SystemBackGesture;

public class ActionBarLayout extends FrameLayout implements INavigationLayout, FloatingDebugProvider {
    private final org.telegram.ui.Components.PageSnow pageSnow = new org.telegram.ui.Components.PageSnow();

    public boolean highlightActionButtons = false;
    private boolean attached;
    private org.telegram.ui.Components.NavigationHeaderButtons navigationHeaderButtons;
    private boolean isSheet;
    private Window window;

    @Override
    public void setHighlightActionButtons(boolean highlightActionButtons) {
        this.highlightActionButtons = highlightActionButtons;
    }

    public boolean storyViewerAttached() {
        BaseFragment lastFragment = null;
        if (!fragmentsStack.isEmpty()) {
            lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
        }
        return lastFragment != null && lastFragment.getLastStoryViewer() != null && lastFragment.getLastStoryViewer().attachedToParent();
    }

    public class LayoutContainer extends FrameLayout {

        private Rect rect = new Rect();
        private boolean isKeyboardVisible;

        private int fragmentPanTranslationOffset;
        private Paint backgroundPaint = new Paint();
        private int backgroundColor;

        private boolean wasPortrait;

        public LayoutContainer(Context context) {
            super(context);
            setWillNotDraw(false);
        }

        @Override
        public void onViewAdded(View child) {
            super.onViewAdded(child);
            updateChildrenAccessibilityImportance();
        }

        @Override
        public void onViewRemoved(View child) {
            super.onViewRemoved(child);
            updateChildrenAccessibilityImportance();
        }

        private void updateChildrenAccessibilityImportance() {
            try {
                int topSheetIndex = -1;
                final int count = getChildCount();
                for (int i = count - 1; i >= 0; i--) {
                    View v = getChildAt(i);
                    if (v instanceof BaseFragment.AttachedSheetWindow && v.getVisibility() == VISIBLE) {
                        topSheetIndex = i;
                        break;
                    }
                }
                for (int i = 0; i < count; i++) {
                    View v = getChildAt(i);
                    if (v == null) continue;
                    int desired;
                    if (topSheetIndex == -1 || i == topSheetIndex) {
                        desired = IMPORTANT_FOR_ACCESSIBILITY_AUTO;
                    } else {
                        desired = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS;
                    }
                    if (v.getImportantForAccessibility() != desired) {
                        v.setImportantForAccessibility(desired);
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        private int navbarHeight;
        private int navbarColor;
        private LinearGradient navbarGradient;
        private Matrix navbarGradientMatrix = new Matrix();
        private Paint navbarPaint;

        @Override
        protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
            BaseFragment lastFragment = null;
            if (!fragmentsStack.isEmpty()) {
                lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
            }
            if (sheetFragment != null && sheetFragment.sheetsStack != null && !sheetFragment.sheetsStack.isEmpty()) {
                lastFragment = sheetFragment;
            }
            BaseFragment.AttachedSheet lastSheet = null;
            if (lastFragment != null) lastSheet = lastFragment.getLastSheet();
            if (lastSheet != null && lastSheet.isFullyVisible() && lastSheet.getWindowView() != child) {
                return true;
            }
            if (child instanceof ActionBar) {
                return super.drawChild(canvas, child, drawingTime);
            } else {
                int actionBarHeight = 0;
                int actionBarY = 0;
                int actionBarShadowAlpha = 0;
                int childCount = getChildCount();
                for (int a = 0; a < childCount; a++) {
                    View view = getChildAt(a);
                    if (view == child) {
                        continue;
                    }
                    if (view instanceof ActionBar && view.getVisibility() == VISIBLE) {
                        final ActionBar actionBar = (ActionBar) view;
                        if (actionBar.getCastShadows() && actionBar.getShadowAlpha() > 0) {
                            actionBarHeight = view.getMeasuredHeight();
                            actionBarY = (int) view.getY();
                            actionBarShadowAlpha = actionBar.getShadowAlpha();
                        }
                        break;
                    }
                }
                boolean result = super.drawChild(canvas, child, drawingTime);
                if (actionBarHeight != 0 && headerShadowDrawable != null) {
                    int wasAlpha = headerShadowDrawable.getAlpha();
                    headerShadowDrawable.setBounds(0, actionBarY + actionBarHeight, getMeasuredWidth(), actionBarY + actionBarHeight + dp(6));
                    headerShadowDrawable.setAlpha(actionBarShadowAlpha);
                    headerShadowDrawable.draw(canvas);
                    headerShadowDrawable.setAlpha(wasAlpha);
                }
                drawNavigationBarGradient(canvas, lastFragment);
                return result;
            }
        }

        private void drawNavigationBarGradient(Canvas canvas, BaseFragment fragment) {
            // the layers layout is a window in the middle of the screen, the navigation bar is not under it
            if (isLayersLayout || !drawNavigationBar || !isSupportEdgeToEdge || fragment == null || fragment.getListViewForSimpleGlass() != null) return;

            int height = AndroidUtilities.navigationBarHeight;
            if (height < dp(32)) return;
            height = (int) (height * 1.33f);

            final int color = fragment.getNavigationBarColor();

            if (height != navbarHeight || navbarColor != color || navbarPaint == null) {
                if (navbarPaint == null) {
                    navbarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                }
                navbarColor = color;
                navbarGradient = new LinearGradient(0, 0, 0, navbarHeight = height, new int[] { Theme.multAlpha(color, 0.1f), Theme.multAlpha(color, 1.0f) }, new float[] { 0, 0.88f }, Shader.TileMode.CLAMP);
                navbarPaint.setShader(navbarGradient);
            }
            navbarGradientMatrix.reset();
            navbarGradientMatrix.postTranslate(0, getHeight() - height);
            navbarGradient.setLocalMatrix(navbarGradientMatrix);
            canvas.drawRect(0, getHeight() - height, getWidth(), getHeight(), navbarPaint);
        }

        @Override
        public boolean hasOverlappingRendering() {
            if (Build.VERSION.SDK_INT >= 28) {
                return true;
            }
            return false;
        }

        @Override
        protected void dispatchDraw(@NonNull Canvas canvas) {
            if (isLayersLayout) {
                super.dispatchDraw(canvas);
                return;
            }

            final int color = drawerLayoutContainer != null ?
                drawerLayoutContainer.getInternalNavbarPaint().getColor() :
                Theme.getColor(Theme.key_windowBackgroundGray);

            if (this == sheetContainer) {
                final float hasSheets = hasSheetsAnimator.set(sheetFragment != null && sheetFragment.hasSheet());
                if (hasSheets > 0) {
                    drawInsets(canvas, Theme.multAlpha(color, hasSheets), drawNavigationBar);
                }
            } else {
                final BaseFragment fragment = getLastFragment();
                if (fragment != null && !fragment.inPreviewMode) {
                    boolean drawNavbar = false;
                    if (this == containerView && edgeToEdgeSupportMode != EdgeToEdgeSupportMode.NONE) {
                        for (int a = 0, N = getChildCount(); a < N; a++) {
                            View child2 = getChildAt(a);
                            if (child2 instanceof BaseFragment.AttachedSheetWindow) {
                                drawNavbar = true;
                                break;
                            }
                        }
                    }

                    drawInsets(canvas, color, drawNavbar);
                    if (drawNavbar && isSupportEdgeToEdge && getBottomTabsHeight(false) <= 0 && systemAndDisplayInsets != null && systemAndDisplayInsets.bottom > 0) {
                        // attached sheets are measured above the navigation bar, while an edge-to-edge fragment draws under it
                        super.dispatchDraw(canvas);
                        canvas.drawRect(0, getHeight() - systemAndDisplayInsets.bottom, getWidth(), getHeight(), Theme.fillingPaint(color));
                        return;
                    }
                }
            }
            super.dispatchDraw(canvas);
        }

        private void drawInsets(Canvas canvas, int color, boolean drawNavigationBar) {
            final int pLeft = getPaddingLeft();
            final int pRight = getPaddingRight();
            final int pBottom = getPaddingBottom();

            final Paint paint = Theme.fillingPaint(color);
            if (pLeft > 0 && edgeToEdgeSupportMode != EdgeToEdgeSupportMode.FULL) {
                canvas.drawRect(0, 0, pLeft + 1, getHeight(), paint);
            }
            if (pRight > 0 && edgeToEdgeSupportMode != EdgeToEdgeSupportMode.FULL) {
                canvas.drawRect(getWidth() - (pRight + 1), 0, getWidth(), getHeight(), paint);
            }
            if (pBottom > 0 && (edgeToEdgeSupportMode == EdgeToEdgeSupportMode.NONE || drawNavigationBar)) {
                canvas.drawRect(0, getHeight() - (pBottom + 1), getWidth(), getHeight(), paint);
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int height = MeasureSpec.getSize(heightMeasureSpec);
            boolean isPortrait = height > width;
            if (wasPortrait != isPortrait && isInPreviewMode()) {
                finishPreviewFragment();
            }
            wasPortrait = isPortrait;

            int count = getChildCount();
            int actionBarHeight = 0;

            getWindowVisibleDisplayFrame(rect);

            if (bottomSheetTabs != null) {
                bottomSheetTabs.updateCurrentAccount();
            }

            for (int a = 0; a < count; a++) {
                View child = getChildAt(a);
                if (child instanceof ActionBar) {
                    child.measure(
                        MeasureSpec.makeMeasureSpec(width - getPaddingLeft() - getPaddingRight(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(height, MeasureSpec.UNSPECIFIED));
                    actionBarHeight = child.getMeasuredHeight();
                    break;
                }
            }
            for (int a = 0; a < count; a++) {
                View child = getChildAt(a);
                if (!(child instanceof ActionBar)) {
                    if (child instanceof BaseFragment.AttachedSheetWindow) {
                        measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, getBottomTabsHeight(false) > 0 || !isSupportEdgeToEdge ? 0 : systemAndDisplayInsets.bottom);
                    } else if (child.getTag(R.id.sheet_attached_to_fragment_tag) != null || child.getFitsSystemWindows()) {
                        int addHeight = isSupportEdgeToEdge ? systemAndDisplayInsets.bottom : 0;
                        measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, addHeight);
                    } else {
                        measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, actionBarHeight);
                    }
                }
            }
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int count = getChildCount();
            final int paddingLeft = getPaddingLeft();

            int actionBarHeight = 0;
            for (int a = 0; a < count; a++) {
                View child = getChildAt(a);
                if (child instanceof ActionBar) {
                    actionBarHeight = child.getMeasuredHeight();
                    child.layout(paddingLeft, 0, paddingLeft + child.getMeasuredWidth(), actionBarHeight);
                    break;
                }
            }
            for (int a = 0; a < count; a++) {
                View child = getChildAt(a);
                if (!(child instanceof ActionBar)) {
                    FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) child.getLayoutParams();
                    if (child.getTag(R.id.sheet_attached_to_fragment_tag) != null || child.getFitsSystemWindows() || child instanceof BaseFragment.AttachedSheetWindow) {
                        child.layout(
                            paddingLeft + layoutParams.leftMargin,
                            layoutParams.topMargin,
                            paddingLeft + layoutParams.leftMargin + child.getMeasuredWidth(),
                            layoutParams.topMargin + child.getMeasuredHeight()
                        );
                    } else {
                        child.layout(
                            paddingLeft + layoutParams.leftMargin,
                            layoutParams.topMargin + actionBarHeight,
                            paddingLeft + layoutParams.leftMargin + child.getMeasuredWidth(),
                            layoutParams.topMargin + actionBarHeight + child.getMeasuredHeight()
                        );
                    }
                }
            }

            View rootView = getRootView();
            getWindowVisibleDisplayFrame(rect);
            int usableViewHeight = rootView.getHeight() - (rect.top != 0 ? AndroidUtilities.statusBarHeight : 0) - AndroidUtilities.getViewInset(rootView);
            isKeyboardVisible = usableViewHeight - (rect.bottom - rect.top) > 0;
            if (waitingForKeyboardCloseRunnable != null && !containerView.isKeyboardVisible && !containerViewBack.isKeyboardVisible) {
                AndroidUtilities.cancelRunOnUIThread(waitingForKeyboardCloseRunnable);
                // NOTE: run synchronously, like upstream. The continuation self-guards on
                // field identity (waitingForKeyboardCloseRunnable != this -> drop), so it
                // must run while the field still points at it. Deferring it via post()
                // after nulling the field (or reposting without nulling) silently drops
                // the transition's second half every time: stuck fragments, leftover boxes.
                waitingForKeyboardCloseRunnable.run();
                waitingForKeyboardCloseRunnable = null;
            }
        }

        @Override
        public void addView(View child, int index, ViewGroup.LayoutParams params) {
            super.addView(child, index, params);
            applyInsets(this);
        }

        /**
         * The last insets straight to this container (and the new fragment in it). requestApplyInsets would dispatch
         * them through the whole window on the next traversal, on every fragment switch (a frame lost to it).
         */
        private void applyInsets(View fallback) {
            if (lastWindowInsetsCompat != null && getParent() == ActionBarLayout.this) {
                dispatchApplyWindowInsetsInternal(this, lastWindowInsetsCompat);
            } else if (fallback != null) {
                ViewCompat.requestApplyInsets(fallback);
            }
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                /*final int bottomSheetHeight = isKeyboardVisible ? 0 : getBottomTabsHeight(true);
                if (ev.getY() > getHeight() - bottomSheetHeight) {
                    return false;
                }*/
            }
//            processMenuButtonsTouch(ev);
            boolean passivePreview = inPreviewMode && previewMenu == null;
            if ((passivePreview || transitionAnimationPreviewMode) && (ev.getActionMasked() == MotionEvent.ACTION_DOWN || ev.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN)) {
                return false;
            }
            if (m3PredictiveActive) {
                return false;
            }
            try {
                return (!passivePreview || this != containerView) && super.dispatchTouchEvent(ev);
            } catch (Throwable e) {
                FileLog.e(e);
            }
            return false;
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            if (fragmentPanTranslationOffset != 0) {
                int color = Theme.getColor(Theme.key_windowBackgroundWhite);
                if (backgroundColor != color) {
                    backgroundPaint.setColor(backgroundColor = Theme.getColor(Theme.key_windowBackgroundWhite));
                }
                canvas.drawRect(0, getMeasuredHeight() - fragmentPanTranslationOffset - 3, getMeasuredWidth(), getMeasuredHeight(), backgroundPaint);
            }
            super.onDraw(canvas);
        }

        private EdgeToEdgeSupportMode edgeToEdgeSupportMode;
        private boolean isSupportEdgeToEdge;
        private boolean drawNavigationBar;

        public void setShouldHandleBottomInsets(EdgeToEdgeSupportMode edgeToEdgeSupportMode) {
            if (this.edgeToEdgeSupportMode != edgeToEdgeSupportMode) {
                this.edgeToEdgeSupportMode = edgeToEdgeSupportMode;
                this.isSupportEdgeToEdge = edgeToEdgeSupportMode != EdgeToEdgeSupportMode.NONE;
                applyInsets((View) getParent());
            }
        }
        public void setDrawNavigationBar(boolean drawNavigationBar) {
            if (this.drawNavigationBar != drawNavigationBar) {
                this.drawNavigationBar = drawNavigationBar;
                invalidate();
            }
        }

        public void setFragmentPanTranslationOffset(int fragmentPanTranslationOffset) {
            this.fragmentPanTranslationOffset = fragmentPanTranslationOffset;
            invalidate();
        }

        float lastY, startY;
        // for menu buttons to be clicked by hover:
        private float pressX, pressY;
        private boolean allowToPressByHover;
        public void processMenuButtonsTouch(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                startY = event.getY();
            }
            if (isInPreviewMode() && previewMenu == null) {
                lastY = event.getY();
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    finishPreviewFragment();
                } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    float dy = startY - lastY;
                    movePreviewFragment(dy);
                    if (dy < 0) {
                        startY = lastY;
                    }
                }
                return;
            }
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                pressX = event.getX();
                pressY = event.getY();
                allowToPressByHover = false;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE || event.getAction() == MotionEvent.ACTION_UP) {
                if (previewMenu != null && highlightActionButtons) {
//                    movePreviewFragment(Math.min(pressY, AndroidUtilities.displaySize.y * .4f) - event.getY());
                    if (!allowToPressByHover && Math.sqrt(Math.pow(pressX - event.getX(), 2) + Math.pow(pressY - event.getY(), 2)) > dp(30)) {
                        allowToPressByHover = true;
                    }
                    if (allowToPressByHover && (previewMenu.getSwipeBack() == null || !previewMenu.getSwipeBack().isForegroundOpen())) {
                        for (int i = 0; i < previewMenu.getItemsCount(); ++i) {
                            ActionBarMenuSubItem button = (ActionBarMenuSubItem) previewMenu.getItemAt(i);
                            if (button != null) {
                                Drawable ripple = button.getBackground();
                                button.getGlobalVisibleRect(AndroidUtilities.rectTmp2);
                                boolean shouldBeEnabled = AndroidUtilities.rectTmp2.contains((int) event.getX(), (int) event.getY()),
                                        enabled = ripple.getState().length == 2;
                                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                                    if (shouldBeEnabled != enabled) {
                                        ripple.setState(shouldBeEnabled ? new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled} : new int[]{});
                                        if (shouldBeEnabled) {
                                            AndroidUtilities.vibrateCursor(button);
                                        }
                                    }
                                } else if (event.getAction() == MotionEvent.ACTION_UP) {
                                    if (shouldBeEnabled) {
                                        button.performClick();
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (previewMenu != null && highlightActionButtons) {
                    int alpha = 255;
                    alpha = Theme.moveUpDrawable.getAlpha();
                    ValueAnimator arrowAlphaUpdate = ValueAnimator.ofFloat(alpha, 0);
                    arrowAlphaUpdate.addUpdateListener(a -> {
                        Theme.moveUpDrawable.setAlpha(((Float) a.getAnimatedValue()).intValue());
                        if (drawerLayoutContainer != null) {
                            drawerLayoutContainer.invalidate();
                        }
                        if (containerView != null) {
                            containerView.invalidate();
                        }
                        ActionBarLayout.this.invalidate();
                    });
                    arrowAlphaUpdate.setDuration(150);
                    arrowAlphaUpdate.setInterpolator(CubicBezierInterpolator.DEFAULT);
                    arrowAlphaUpdate.start();
                    ObjectAnimator containerTranslationUpdate = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y, 0);
                    containerTranslationUpdate.setDuration(150);
                    containerTranslationUpdate.setInterpolator(CubicBezierInterpolator.DEFAULT);
                    containerTranslationUpdate.start();
                }
                highlightActionButtons = false;
            }
        }
    }

    @Override
    public boolean allowSwipe() {
        return (sheetFragment == null || sheetFragment.getLastSheet() == null || !sheetFragment.getLastSheet().isShown());
    }

    private static Drawable headerShadowDrawable;
    private static Drawable layerShadowDrawable;
    private static Paint scrimPaint;

    private Runnable waitingForKeyboardCloseRunnable;
    private Runnable delayedOpenAnimationRunnable;

    private boolean inBubbleMode;

    private boolean inPreviewMode;
    private boolean previewOpenAnimationInProgress;
    private ColorDrawable previewBackgroundDrawable;

    public LayoutContainer containerView;
    public LayoutContainer containerViewBack;
    public LayoutContainer sheetContainer;
    private DrawerLayoutContainer drawerLayoutContainer;
    private FragmentPreviewWindow fragmentPreviewWindow;
    private ActionBar currentActionBar;
    private BottomSheetTabs bottomSheetTabs;
    private BottomSheetTabs.ClipTools bottomSheetTabsClip;

    private EmptyBaseFragment sheetFragment;
    public EmptyBaseFragment getSheetFragment() {
        return getSheetFragment(true);
    }
    public EmptyBaseFragment getSheetFragment(boolean create) {
        if (parentActivity == null)
            return null;
        if (sheetFragment == null) {
            sheetFragment = new EmptyBaseFragment() {
                @Override
                protected void updateSheetsVisibility() {
                    super.updateSheetsVisibility();
                    invalidate();
                }
            };
            sheetFragment.setParentLayout(this);
            View fragmentView = sheetFragment.fragmentView;
            if (fragmentView == null) {
                fragmentView = sheetFragment.performCreateView(parentActivity);
            }
            if (fragmentView.getParent() != sheetContainer) {
                AndroidUtilities.removeFromParent(fragmentView);
                sheetContainer.addView(fragmentView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
                sheetContainer.setShouldHandleBottomInsets(sheetFragment.getEdgeToEdgeSupportMode());
                sheetContainer.setDrawNavigationBar(sheetFragment.drawEdgeNavigationBar());
            }
            sheetFragment.onResume();
            sheetFragment.onBecomeFullyVisible();
        }
        return sheetFragment;
    }

    private BaseFragment newFragment;
    private BaseFragment oldFragment;

    /* Contest */
    private ActionBarPopupWindow.ActionBarPopupWindowLayout previewMenu;

    private AnimatorSet currentAnimation;
    private DecelerateInterpolator decelerateInterpolator = new DecelerateInterpolator(1.5f);
    private OvershootInterpolator overshootInterpolator = new OvershootInterpolator(1.02f);
    private AccelerateDecelerateInterpolator accelerateDecelerateInterpolator = new AccelerateDecelerateInterpolator();
    // AOSP open/close transition, ported 1:1 from ExteraGram's
    // WindowTransitionAnimationHelper: fixed 96dp slide on the Material Emphasized
    // curve, time-based fades (incoming from 50ms over 83ms on open, outgoing
    // from 35ms over 83ms on close), 450ms * system animator scale, plus the
    // RenderNode edge stretch drawn under the sliding containers.
    private boolean aospTransitionActive;
    private boolean aosp9TransitionActive;
    private WindowEdgeExtension aospEdgeExtension;
    private WindowEdgeExtension aospEdgeExtensionBack;

    public void setAospPredictiveTransitionActive(boolean active) {
        aospTransitionActive = active;
        if (!active) {
            if (aospEdgeExtension != null) aospEdgeExtension.release();
            if (aospEdgeExtensionBack != null) aospEdgeExtensionBack.release();
        }
        invalidate();
    }

    private void drawAospEdgeExtension(Canvas canvas, View view) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !canvas.isHardwareAccelerated()) {
            return;
        }
        float translationX = view.getTranslationX();
        if (translationX == 0.0f) {
            return;
        }
        boolean fromLeft = translationX > 0.0f;
        boolean isFront = view == containerView;
        WindowEdgeExtension extension = isFront ? aospEdgeExtension : aospEdgeExtensionBack;
        if (extension == null) {
            extension = new WindowEdgeExtension();
            if (isFront) {
                aospEdgeExtension = extension;
            } else {
                aospEdgeExtensionBack = extension;
            }
        }
        if (extension.isCaptured() || extension.capture(view, fromLeft)) {
            float slide = dp(96);
            extension.draw(canvas, fromLeft ? translationX - slide : translationX + view.getWidth(), slide, view.getAlpha());
        }
    }

    private static final class WindowEdgeExtension {
        private boolean captured;
        private final RenderNode node = new RenderNode("xenonAospEdgeExtension");

        boolean isCaptured() {
            return captured;
        }

        boolean capture(View view, boolean fromLeft) {
            int width = view.getWidth();
            int height = view.getHeight();
            if (width <= 0 || height <= 0) {
                return false;
            }
            node.setPosition(0, 0, 1, height);
            node.setPivotX(0.0f);
            node.setPivotY(0.0f);
            RecordingCanvas recordingCanvas = node.beginRecording(1, height);
            try {
                recordingCanvas.translate(fromLeft ? 0.0f : -(width - 1), 0.0f);
                view.draw(recordingCanvas);
                node.endRecording();
                node.setUseCompositingLayer(true, null);
                captured = true;
                return true;
            } catch (Throwable t) {
                node.endRecording();
                throw t;
            }
        }

        void draw(Canvas canvas, float x, float width, float alpha) {
            if (!captured || width <= 0.0f || alpha <= 0.0f || !canvas.isHardwareAccelerated()) {
                return;
            }
            node.setScaleX(width);
            node.setTranslationX(x);
            node.setAlpha(alpha);
            canvas.drawRenderNode(node);
        }

        void release() {
            if (captured) {
                captured = false;
                node.setUseCompositingLayer(false, null);
                node.discardDisplayList();
            }
        }
    }

    public float innerTranslationX;

    private boolean maybeStartTracking;
    private boolean swipeStartedAtSystemBackEdge;
    protected boolean startedTracking;
    private float startedTrackingX;
    private float startedTrackingY;
    private ValueAnimator swipeStartAnimator;
    private float swipeStartProgress = 1f;
    private float swipeTargetTranslationX;
    protected boolean animationInProgress;
    private VelocityTracker velocityTracker;
    private View layoutToIgnore;
    private boolean beginTrackingSent;
    private boolean transitionAnimationInProgress;
    private boolean transitionAnimationPreviewMode;
    private ArrayList<int[]> animateStartColors = new ArrayList<>();
    private ArrayList<int[]> animateEndColors = new ArrayList<>();

    StartColorsProvider startColorsProvider = new StartColorsProvider();
    public MessageDrawable messageDrawableOutStart;
    public MessageDrawable messageDrawableOutMediaStart;
    public ThemeAnimationSettings.onAnimationProgress animationProgressListener;

    private ArrayList<ArrayList<ThemeDescription>> themeAnimatorDescriptions = new ArrayList<>();
    private ArrayList<ThemeDescription> presentingFragmentDescriptions;
    private ArrayList<ThemeDescription.ThemeDescriptionDelegate> themeAnimatorDelegate = new ArrayList<>();

    // All theme keys whose color changes in the running theme animation (not only keys some ThemeDescription mentions):
    // their interpolated value is published as the animated color on every frame, so ThemeBind bindings and
    // Theme.Colorable hooks animate smoothly without ThemeDescriptions.
    private int[] themeKeysStart;          // colors of every key before the theme is applied
    private int[] animatedThemeKeys, animatedThemeKeysStart, animatedThemeKeysEnd;
    private int animatedThemeKeysCount;
    private Theme.ResourcesProvider animatedThemeKeysProvider;

    private static int themeKeyColor(int key, Theme.ResourcesProvider resourcesProvider, boolean ignoreAnimation) {
        if (resourcesProvider != null) {
            return resourcesProvider.getColor(key);
        }
        return Theme.getColor(key, null, ignoreAnimation);
    }

    private void snapshotThemeKeysStart(Theme.ResourcesProvider resourcesProvider) {
        try {
            final int n = Theme.colorsCount;
            themeKeysStart = new int[n];
            for (int key = 0; key < n; ++key) {
                themeKeysStart[key] = themeKeyColor(key, resourcesProvider, false);
            }
        } catch (Exception e) {
            FileLog.e(e);
            themeKeysStart = null;
        }
    }

    private void snapshotThemeKeysEnd(Theme.ResourcesProvider resourcesProvider) {
        animatedThemeKeysCount = 0;
        animatedThemeKeysProvider = resourcesProvider;
        if (themeKeysStart == null) {
            return;
        }
        try {
            final int n = Math.min(Theme.colorsCount, themeKeysStart.length);
            if (animatedThemeKeys == null || animatedThemeKeys.length < n) {
                animatedThemeKeys = new int[n];
                animatedThemeKeysStart = new int[n];
                animatedThemeKeysEnd = new int[n];
            }
            for (int key = 0; key < n; ++key) {
                final int end = themeKeyColor(key, resourcesProvider, true);
                if (end != themeKeysStart[key] && isInterpolatableThemeKey(key, themeKeysStart[key], end)) {
                    animatedThemeKeys[animatedThemeKeysCount] = key;
                    animatedThemeKeysStart[animatedThemeKeysCount] = themeKeysStart[key];
                    animatedThemeKeysEnd[animatedThemeKeysCount] = end;
                    animatedThemeKeysCount++;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
            animatedThemeKeysCount = 0;
        } finally {
            themeKeysStart = null;
        }
    }

    /**
     * Keys that are not plain colors switch at once instead of being blended: numbers and flags (wallpaper rotation and file
     * offset, the animated-gradient flag), and gradient colors where 0 means "no such gradient stop" (blending a color with 0
     * gives dark half-transparent stops, e.g. bubbles flashing black).
     */
    private static boolean isInterpolatableThemeKey(int key, int start, int end) {
        if (key == Theme.key_wallpaperFileOffset || key == Theme.key_chat_outBubbleGradientAnimated || key == Theme.key_chat_wallpaper_gradient_rotation) {
            return false;
        }
        if (key == Theme.key_chat_outBubbleGradient1 || key == Theme.key_chat_outBubbleGradient2 || key == Theme.key_chat_outBubbleGradient3
                || key == Theme.key_chat_wallpaper || key == Theme.key_chat_wallpaper_gradient_to1 || key == Theme.key_chat_wallpaper_gradient_to2 || key == Theme.key_chat_wallpaper_gradient_to3) {
            return start != 0 && end != 0;
        }
        return true;
    }

    private void applyAnimatedThemeKeys(float value) {
        for (int i = 0; i < animatedThemeKeysCount; ++i) {
            final int color = ColorUtils.blendARGB(animatedThemeKeysStart[i], animatedThemeKeysEnd[i], value);
            if (animatedThemeKeysProvider != null) {
                animatedThemeKeysProvider.setAnimatedColor(animatedThemeKeys[i], color);
            } else {
                Theme.setAnimatedColor(animatedThemeKeys[i], color);
            }
        }
    }

    private void clearAnimatedThemeKeys() {
        animatedThemeKeysCount = 0;
        animatedThemeKeysProvider = null;
        themeKeysStart = null;
    }
    private AnimatorSet themeAnimatorSet;
    AnimationNotificationsLocker notificationsLocker = new AnimationNotificationsLocker();
    private float themeAnimationValue;
    private boolean animateThemeAfterAnimation;
    private Theme.ThemeInfo animateSetThemeAfterAnimation;
    private boolean animateSetThemeAfterAnimationApply;
    private boolean animateSetThemeNightAfterAnimation;
    private int animateSetThemeAccentIdAfterAnimation;
    private boolean rebuildAfterAnimation;
    private boolean rebuildLastAfterAnimation;
    private boolean showLastAfterAnimation;
    private long transitionAnimationStartTime;
    private boolean inActionMode;
    private int startedTrackingPointerId;
    private Runnable onCloseAnimationEndRunnable;
    private Runnable onOpenAnimationEndRunnable;
    private boolean useAlphaAnimations;
    private View backgroundView;
    private boolean removeActionBarExtraHeight;
    private Choreographer.FrameCallback animationRunnable;

    private float animationProgress;
    private float layoutAnimationDuration;
    private long lastFrameTime;

    private String titleOverlayText;
    private int titleOverlayTextId;
    private Runnable overlayAction;

    private INavigationLayoutDelegate delegate;
    protected Activity parentActivity;
    private final boolean main;
    private boolean isLayersLayout;
    private boolean isRightLayout;

    private List<BaseFragment> fragmentsStack;
    private List<BackButtonMenu.PulledDialog> pulledDialogs;
    private Rect rect = new Rect();
    private boolean delayedAnimationResumed;
    private Runnable onFragmentStackChangedListener;

    private int overrideWidthOffset = -1;

    private boolean withShadow;
    private final Path clipPath = new Path();
    private float[] radii = new float[8];

    public ActionBarLayout(Context context, boolean main) {
        super(context);
        parentActivity = (Activity) context;
        this.main = main;

        if (layerShadowDrawable == null) {
            layerShadowDrawable = getResources().getDrawable(R.drawable.layer_shadow);
            headerShadowDrawable = getResources().getDrawable(R.drawable.header_shadow).mutate();
            scrimPaint = new Paint();
        }

        ViewCompat.setOnApplyWindowInsetsListener(this, this::onApplyWindowInsets);
    }

    public void setIsLayersLayout() {
        isLayersLayout = true;
    }

    public void setIsRightLayout() {
        isRightLayout = true;
    }

    @Override
    public boolean isRightLayout() {
        return isRightLayout;
    }

    @Override
    public boolean isLayersLayout() {
        return isLayersLayout;
    }

    @Override
    public void setFragmentStack(List<BaseFragment> stack) {
        this.fragmentsStack = stack;

        if (bottomSheetTabs != null) {
            bottomSheetTabs.stopListening(this::invalidate, this::relayout);
            AndroidUtilities.removeFromParent(bottomSheetTabs);
            bottomSheetTabs = null;
        }

        LayoutParams layoutParams;
        if (main) {
            bottomSheetTabs = new BottomSheetTabs(parentActivity, this);
            bottomSheetTabsClip = new BottomSheetTabs.ClipTools(bottomSheetTabs);
            bottomSheetTabs.listen(this::invalidate, this::relayout);
            layoutParams = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68 + 8));
            layoutParams.gravity = Gravity.BOTTOM | Gravity.FILL_HORIZONTAL;
            addView(bottomSheetTabs, layoutParams);

            if (LaunchActivity.instance.getBottomSheetTabsOverlay() != null) {
                LaunchActivity.instance.getBottomSheetTabsOverlay().setTabsView(bottomSheetTabs);
            }
        }

        if (containerViewBack != null) {
            AndroidUtilities.removeFromParent(containerViewBack);
        }
        this.containerViewBack = new LayoutContainer(parentActivity);
        addView(containerViewBack);
        layoutParams = (LayoutParams) containerViewBack.getLayoutParams();
        layoutParams.width = LayoutHelper.MATCH_PARENT;
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
        containerViewBack.setLayoutParams(layoutParams);

        if (containerView != null) {
            AndroidUtilities.removeFromParent(containerView);
        }
        containerView = new LayoutContainer(parentActivity);
        addView(containerView);
        layoutParams = (LayoutParams) containerView.getLayoutParams();
        layoutParams.width = LayoutHelper.MATCH_PARENT;
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
        containerView.setLayoutParams(layoutParams);

        if (sheetContainer != null) {
            AndroidUtilities.removeFromParent(sheetContainer);
        }
        sheetContainer = new LayoutContainer(parentActivity);
        hasSheetsAnimator.setParent(sheetContainer);
        addView(sheetContainer);
        layoutParams = (LayoutParams) sheetContainer.getLayoutParams();
        layoutParams.width = LayoutHelper.MATCH_PARENT;
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
        sheetContainer.setLayoutParams(layoutParams);
        if (sheetFragment != null) {
            sheetFragment.setParentLayout(this);
            View fragmentView = sheetFragment.fragmentView;
            if (fragmentView == null) {
                fragmentView = sheetFragment.performCreateView(parentActivity);
            }
            if (fragmentView.getParent() != sheetContainer) {
                AndroidUtilities.removeFromParent(fragmentView);
                sheetContainer.addView(fragmentView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
                sheetContainer.setShouldHandleBottomInsets(sheetFragment.getEdgeToEdgeSupportMode());
            }
            sheetFragment.onResume();
            sheetFragment.onBecomeFullyVisible();
        }

        for (BaseFragment fragment : fragmentsStack) {
            fragment.setParentLayout(this);
        }
    }

    @Override
    public void setIsSheet(boolean isSheet) {
        this.isSheet = isSheet;
    }

    @Override
    public boolean isSheet() {
        return isSheet;
    }

    @Override
    public void updateTitleOverlay() {
        BaseFragment fragment = getLastFragment();
        if (fragment != null) {
            fragment.setTitleOverlayText(titleOverlayText, titleOverlayTextId, overlayAction);
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!fragmentsStack.isEmpty()) {
            for (int a = 0, N = fragmentsStack.size(); a < N; a++) {
                BaseFragment fragment = fragmentsStack.get(a);
                fragment.onConfigurationChanged(newConfig);
                if (fragment.visibleDialog instanceof BottomSheet) {
                    ((BottomSheet) fragment.visibleDialog).onConfigurationChanged(newConfig);
                }
            }
        }
    }

    public boolean isKeyboardVisible;
    private int[] measureSpec = new int[2];
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        BaseFragment lastFragment = null;
        if (!fragmentsStack.isEmpty()) {
            lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
        }
        if (lastFragment != null && !lastFragment.isSupportEdgeToEdge() && storyViewerAttached()) {
            //remeasure only storyViewer if keyboard visibility changed
            int keyboardHeight = measureKeyboardHeight();
            lastFragment.setKeyboardHeightFromParent(keyboardHeight);
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec) + keyboardHeight, MeasureSpec.EXACTLY));
            return;
        }
        if (delegate != null) {
            measureSpec[0] = widthMeasureSpec;
            measureSpec[1] = heightMeasureSpec;
            delegate.onMeasureOverride(measureSpec);
            widthMeasureSpec = measureSpec[0];
            heightMeasureSpec = measureSpec[1];
        }
        isKeyboardVisible = measureKeyboardHeight() > dp(20);
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private boolean lastPortrait;
    private int savedBottomSheetTabsTop;
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final boolean isPortrait = getHeight() > getWidth();
        if (lastPortrait != isPortrait) {
            lastPortrait = isPortrait;
            savedBottomSheetTabsTop = 0;
        }

        final int count = getChildCount();

        final int parentLeft = getPaddingLeft();
        final int parentRight = right - left - getPaddingRight();

        final int parentTop = getPaddingTop();
        final int parentBottom = bottom - top - getPaddingBottom();

        for (int i = 0; i < count; i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                if (child == bottomSheetTabs) {
                    bottomSheetTabs.updateCurrentAccount();
                }

                final LayoutParams lp = (LayoutParams) child.getLayoutParams();

                final int width = child.getMeasuredWidth();
                final int height = child.getMeasuredHeight();

                int childLeft;
                int childTop;

                int gravity = lp.gravity;
                if (gravity == -1) {
                    gravity = Gravity.TOP | Gravity.START;
                }

                final int layoutDirection = getLayoutDirection();
                final int absoluteGravity = Gravity.getAbsoluteGravity(gravity, layoutDirection);
                final int verticalGravity = gravity & Gravity.VERTICAL_GRAVITY_MASK;

                switch (absoluteGravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                    case Gravity.CENTER_HORIZONTAL:
                        childLeft = parentLeft + (parentRight - parentLeft - width) / 2 +
                                lp.leftMargin - lp.rightMargin;
                        break;
                    case Gravity.RIGHT:
                        childLeft = parentRight - width - lp.rightMargin;
                        break;
                    case Gravity.LEFT:
                    default:
                        childLeft = parentLeft + lp.leftMargin;
                }

                switch (verticalGravity) {
                    case Gravity.TOP:
                        childTop = parentTop + lp.topMargin;
                        break;
                    case Gravity.CENTER_VERTICAL:
                        childTop = parentTop + (parentBottom - parentTop - height) / 2 +
                                lp.topMargin - lp.bottomMargin;
                        break;
                    case Gravity.BOTTOM:
                        childTop = parentBottom - height - lp.bottomMargin;
                        break;
                    default:
                        childTop = parentTop + lp.topMargin;
                }

                if (child == bottomSheetTabs && savedBottomSheetTabsTop != 0 && (isKeyboardVisible || getParent() instanceof View && ((View) getParent()).getHeight() > getHeight())) {
                    childTop = savedBottomSheetTabsTop;
                } else if (child == bottomSheetTabs) {
                    savedBottomSheetTabsTop = childTop;
                }
                child.layout(childLeft, childTop, childLeft + width, childTop + height);
            }
        }
    }

    @Override
    public void setInBubbleMode(boolean value) {
        inBubbleMode = value;
    }

    @Override
    public boolean isInBubbleMode() {
        return inBubbleMode;
    }

    @Override
    public void drawHeaderShadow(Canvas canvas, int alpha, int y) {
        if (headerShadowDrawable != null && SharedConfig.drawActionBarShadow && !NekoConfig.disableAppBarShadow) {
            alpha = alpha / 2;
            if (headerShadowDrawable.getAlpha() != alpha) {
                headerShadowDrawable.setAlpha(alpha);
            }
            final int shadowHeight = dp(6);
            headerShadowDrawable.setBounds(0, y, getMeasuredWidth(), y + shadowHeight);
            headerShadowDrawable.draw(canvas);
        }
    }

    @Keep
    public void setInnerTranslationX(float value) {
        innerTranslationX = value;
        if (startedTracking && !predictiveBackInProgress && !m3PredictiveActive) {
            // Keep the previous screen's parallax in sync during dragging and settling.
            float width = containerView.getMeasuredWidth();
            containerViewBack.setTranslationX(-0.25f * Math.max(0f, width - value));
        }
        invalidate();

        if (fragmentsStack.size() >= 2 && containerView.getMeasuredWidth() > 0) {
            float progress;
            if (newBackTransitions()) {
                progress = Utilities.clamp01(value / (6 * dp(56)));
            } else {
                progress = value / containerView.getMeasuredWidth();
            }
            final BaseFragment prevFragment = fragmentsStack.get(fragmentsStack.size() - 2);
            prevFragment.onSlideProgress(false, progress);
            final BaseFragment currFragment = fragmentsStack.get(fragmentsStack.size() - 1);
            float ratio = MathUtils.clamp(2f * progress, 0f, 1f);
            if (currFragment.isBeginToShow()) {
                int currNavigationBarColor = currFragment.getNavigationBarColor();
                int prevNavigationBarColor = prevFragment.getNavigationBarColor();
                if (currNavigationBarColor != prevNavigationBarColor) {
                    currFragment.setNavigationBarColor(ColorUtils.blendARGB(currNavigationBarColor, prevNavigationBarColor, ratio));
                }
            }
            if (currFragment != null && !currFragment.inPreviewMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !SharedConfig.noStatusBar) {
                int oldStatusBarColor = prevFragment.hasForceLightStatusBar() ? Color.TRANSPARENT : prevFragment.isLightStatusBar() ? AndroidUtilities.LIGHT_STATUS_BAR_OVERLAY : AndroidUtilities.DARK_STATUS_BAR_OVERLAY;
                int newStatusBarColor = currFragment.hasForceLightStatusBar() ? Color.TRANSPARENT : currFragment.isLightStatusBar() ? AndroidUtilities.LIGHT_STATUS_BAR_OVERLAY : AndroidUtilities.DARK_STATUS_BAR_OVERLAY;
                parentActivity.getWindow().setStatusBarColor(ColorUtils.blendARGB(newStatusBarColor, oldStatusBarColor, ratio));
            }
        }
    }

    @Keep
    public float getInnerTranslationX() {
        return innerTranslationX;
    }

    @Override
    public void onResume() {
//        if (transitionAnimationInProgress) {
//            if (currentAnimation != null) {
//                currentAnimation.cancel();
//                currentAnimation = null;
//            }
//            if (animationRunnable != null) {
//                AndroidUtilities.cancelRunOnUIThread(animationRunnable);
//                animationRunnable = null;
//            }
//            if (waitingForKeyboardCloseRunnable != null) {
//                AndroidUtilities.cancelRunOnUIThread(waitingForKeyboardCloseRunnable);
//                waitingForKeyboardCloseRunnable = null;
//            }
//            if (onCloseAnimationEndRunnable != null) {
//                onCloseAnimationEnd();
//            } else if (onOpenAnimationEndRunnable != null) {
//                onOpenAnimationEnd();
//            }
//        }
        if (!fragmentsStack.isEmpty()) {
            BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
            lastFragment.onResume();
        }
        if (sheetFragment != null) {
            sheetFragment.onResume();
        }
    }

    @Override
    public void onUserLeaveHint() {
        if (!fragmentsStack.isEmpty()) {
            BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
            lastFragment.onUserLeaveHint();
        }
        if (sheetFragment != null) {
            sheetFragment.onUserLeaveHint();
        }
    }

    @Override
    public void onPause() {
        if (!fragmentsStack.isEmpty()) {
            BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
            lastFragment.onPause();
        }
        if (sheetFragment != null) {
            sheetFragment.onPause();
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return animationInProgress || checkTransitionAnimation() || onTouchEvent(ev);
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        onTouchEvent(null);
        super.requestDisallowInterceptTouchEvent(disallowIntercept);
    }

    @Override
    public boolean dispatchKeyEventPreIme(KeyEvent event) {
        if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
            return delegate != null && delegate.onPreIme() || super.dispatchKeyEventPreIme(event);
        }
        return super.dispatchKeyEventPreIme(event);
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        Canvas destination = canvas;
        if (!org.telegram.ui.Components.SizeNotifierFrameLayout.drawingBlur
                && !org.telegram.ui.Components.IosPopupMorph.isCapturingBackdrop()) {
            BaseFragment page = NekoConfig.showSnowEverywhere() ? getLastFragmentIncludeMainTabs() : null;
            pageSnow.attach(page == null || page instanceof ChatActivity ? null : page.getFragmentView());
        }
        ProfileActivity returningProfile = null;
        if (Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated()
                && !org.telegram.ui.Components.IosPopupMorph.isCapturingBackdrop()
                && !org.telegram.ui.Components.SizeNotifierFrameLayout.drawingBlur) {
            if (navigationHeaderButtons == null && org.telegram.ui.Components.NavigationHeaderButtons.modeEnabled()) {
                navigationHeaderButtons = new org.telegram.ui.Components.NavigationHeaderButtons(this);
            }
            if (navigationHeaderButtons != null) {
                canvas = navigationHeaderButtons.begin(canvas,
                        !isSheet && !inPreviewMode && !transitionAnimationPreviewMode && !previewOpenAnimationInProgress
                                && !hasNavigationHeaderSheet());
            }
            if (onCloseAnimationEndRunnable != null && oldFragment instanceof ProfileActivity) {
                returningProfile = (ProfileActivity) oldFragment;
                BaseFragment destinationFragment = canvas != destination ? getNavigationHeaderFragment() : null;
                returningProfile.setNavigationReturningAvatarBar(destinationFragment == null ? null : destinationFragment.getActionBar());
            }
        }
        boolean legacyTransition = m3PredictiveActive
                ? NavigationTransition.usesBlackSurface(NekoConfig.predictiveBackAnimationStyle)
                : transitionAnimationInProgress && !transitionAnimationPreviewMode
                && (onOpenAnimationEndRunnable != null && NavigationTransition.usesBlackSurface(NekoConfig.openAnimationStyle)
                || onCloseAnimationEndRunnable != null && NavigationTransition.usesBlackSurface(NekoConfig.closeAnimationStyle));
        if (legacyTransition) canvas.drawColor(Color.BLACK);
        if (bottomSheetTabs != null && getBottomTabsHeight(true) > 0) {
            canvas.drawRect(0, getHeight() - (systemAndDisplayInsets.bottom + bottomSheetTabs.getMeasuredHeight()),
                    getWidth(), getHeight(), bottomSheetTabs.getBackgroundPaint());
        }

        withShadow = true;
        if (isLayersLayout) {
            canvas.save();
            final float r = dp(24);
            AndroidUtilities.rectTmp.set(0, 0, getWidth(), getHeight());
            clipPath.rewind();
            clipPath.addRoundRect(AndroidUtilities.rectTmp, r, r, Path.Direction.CW);
            canvas.clipPath(clipPath);
        }
        super.dispatchDraw(canvas);
        if (isLayersLayout) {
            canvas.restore();
        }
        if (canvas != destination) {
            navigationHeaderButtons.end(destination);
            if (returningProfile != null) returningProfile.drawNavigationReturningAvatar(destination, this);
        }
    }

    private final AnimatedFloat hasSheetsAnimator = new AnimatedFloat(this, 280, CubicBezierInterpolator.EASE_OUT_QUINT);


    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (fragmentPreviewWindow != null && fragmentPreviewWindow.isVisible()) {
            if (inPreviewMode || transitionAnimationPreviewMode || previewOpenAnimationInProgress) {
                if (child == (oldFragment != null && oldFragment.inPreviewMode ? containerViewBack : containerView)) {
                    fragmentPreviewWindow.invalidate();
                    return false;
                }
            }
        }

        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int translationX = (int) innerTranslationX + getPaddingRight();
        int clipLeft = getPaddingLeft();
        int clipRight = width + getPaddingLeft();
        int backOffset = 0;

        if (!m3PredictiveActive) {
            if (child == containerViewBack) {
                clipRight = translationX + dp(1);
            } else if (child == containerView) {
                clipLeft = translationX;
            }
        }

        final int restoreCount2 = canvas.save();
        if (child != bottomSheetTabs && bottomSheetTabsClip != null) {
            bottomSheetTabsClip.clip(canvas, withShadow, isKeyboardVisible, getWidth(), (int) getY() + getHeight(), 1.0f);
            withShadow = false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isSheet && (translationX != 0 || overrideWidthOffset != -1)) {
            if (child == containerView) {
                final WindowInsets insets = getRootWindowInsets();
                if (insets != null) {
                    AndroidUtilities.rectTmp.set(translationX, 0, translationX + getWidth(), getHeight());
                    if (newBackTransitions()) {
                        final float scale;
                        if (predictiveBackInProgress) {
                            scale = lerp(1.00f, lerp(0.90f, 0.85f, 1.0f - containerView.getAlpha()), clamp01(translationX / dpf2(56)));
                        } else {
                            scale = 1.00f - Math.min(0.25f, 0.05f * translationX / dpf2(56));
                        }
                        float dx = translationX > dp(56) && !animationInProgress && predictiveBackInProgress ? translationX : Utilities.clamp(translationX, dp(56), 0);
                        if (!predictiveBackInProgress || predictiveBackLeft) {
                            canvas.translate(-dx, 0);
                            clipRight += dx;
                            backOffset += dx;
                        } else {
                            canvas.translate(-dx, 0);
                            clipRight += dx;
                            AndroidUtilities.rectTmp.set(translationX, 0, translationX + getWidth(), getHeight());
                        }
                        canvas.scale(scale, scale, predictiveBackLeft ? AndroidUtilities.rectTmp.right - dp(82) : AndroidUtilities.rectTmp.left + dp(82), predictiveBackInProgress ? predictiveBackY : AndroidUtilities.rectTmp.centerY());
                    }

                    final RoundedCorner topLeft = insets.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT);
                    final RoundedCorner topRight = insets.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_RIGHT);
                    final RoundedCorner bottomRight = insets.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT);
                    final RoundedCorner bottomLeft = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
                    radii[0] = radii[1] = topLeft == null ? 0 : topLeft.getRadius();
                    radii[2] = radii[3] = topRight == null ? 0 : topRight.getRadius();
                    radii[4] = radii[5] = bottomRight == null ? 0 : bottomRight.getRadius();
                    radii[6] = radii[7] = bottomLeft == null ? 0 : bottomLeft.getRadius();

                    if (isRightLayout) {
                        final float factor = Utilities.clamp01(Math.abs(translationX) / dpf2(12));
                        radii[0] *= factor;
                        radii[1] *= factor;
                        radii[6] *= factor;
                        radii[7] *= factor;
                    }

                    clipPath.rewind();
                    clipPath.addRoundRect(AndroidUtilities.rectTmp, radii, Path.Direction.CW);
                    canvas.clipPath(clipPath);
                }
            } else if (child == containerViewBack) {
                final WindowInsets insets = getRootWindowInsets();
                if (insets != null) {
                    final RoundedCorner topLeft = insets.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT);
                    final RoundedCorner bottomLeft = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
                    clipRight += Math.max(topLeft == null ? 0 : topLeft.getRadius(), bottomLeft == null ? 0 : bottomLeft.getRadius());
                    if (newBackTransitions()) {
                        clipRight = width + getPaddingLeft();
                    }
                }
            }
        }

        final int restoreCount = canvas.save();
        boolean transitioning = isTransitionAnimationInProgress();
        if (!transitioning && !inPreviewMode) {
            canvas.clipRect(clipLeft, 0, clipRight, getHeight());
        }
        if ((transitioning || m3PredictiveActive) && Build.VERSION.SDK_INT >= 31
                && canvas.isHardwareAccelerated() && NekoConfig.ios27LiquidGlass) {
            clipBehindChat(canvas, child);
        }
        if ((inPreviewMode || transitionAnimationPreviewMode) && child == containerView) {
            drawPreviewDrawables(canvas, containerView);
        }
        final boolean result = super.drawChild(canvas, child, drawingTime);
        if (aospTransitionActive && (child == containerView || child == containerViewBack)) {
            // Populate the normal child display lists first. The one-pixel edge
            // capture can then reuse them instead of being the first scene draw.
            drawAospEdgeExtension(canvas, child);
        }
        canvas.restoreToCount(restoreCount);

        boolean slideTransition = m3PredictiveActive
                ? NekoConfig.predictiveBackAnimationStyle == NekoConfig.ANIMATION_STYLE_SLIDE
                : transitionAnimationInProgress && !transitionAnimationPreviewMode
                && (NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_SLIDE && onOpenAnimationEndRunnable != null
                || NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_SLIDE && onCloseAnimationEndRunnable != null);
        if (!slideTransition && (translationX != 0 || overrideWidthOffset != -1)) {
            int widthOffset = overrideWidthOffset != -1 ? overrideWidthOffset : width - translationX;
            if (child == containerView) {
                final int alpha = MathUtils.clamp(255 * widthOffset / dp(20), 0, 255);
                if (alpha > 0) {
                    final int tabsHeight = getBottomTabsHeight(false);
                    final int additionalHeight;
                    if (tabsHeight == 0) {
                        MarginLayoutParams mlp = (MarginLayoutParams) child.getLayoutParams();
                        additionalHeight = mlp.bottomMargin;
                    } else {
                        additionalHeight = 0;
                    }
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || isSheet) {
                        layerShadowDrawable.setBounds(
                                translationX - layerShadowDrawable.getIntrinsicWidth(),
                                child.getTop(),
                                translationX,
                                child.getBottom() + additionalHeight
                        );
                        layerShadowDrawable.setAlpha(alpha);
                        layerShadowDrawable.draw(canvas);
                    }
                }
            } else if (child == containerViewBack) {
                float opacity = MathUtils.clamp(widthOffset / (float) width, 0, 0.8f);
                scrimPaint.setColor(Color.argb((int) (120 * opacity), 0x00, 0x00, 0x00));
                if (overrideWidthOffset != -1) {
                    canvas.drawRect(0, 0, getWidth(), getHeight() * 1.5f, scrimPaint);
                } else {
                    canvas.drawRect(clipLeft, 0, clipRight, getHeight() * 1.5f, scrimPaint);
                }
            }
        }
        canvas.restoreToCount(restoreCount2);

        return result;
    }

    public void parentDraw(View parent, Canvas canvas) {
        if (bottomSheetTabs != null && getHeight() < parent.getHeight()) {
            canvas.save();
            canvas.translate(getX() + bottomSheetTabs.getX(), getY() + bottomSheetTabs.getY());
            bottomSheetTabs.draw(canvas);
            canvas.restore();
        }
    }

    public void setOverrideWidthOffset(int overrideWidthOffset) {
        this.overrideWidthOffset = overrideWidthOffset;
        invalidate();
    }

    @Override
    public float getCurrentPreviewFragmentAlpha() {
        if (inPreviewMode || transitionAnimationPreviewMode || previewOpenAnimationInProgress) {
            return (oldFragment != null && oldFragment.inPreviewMode ? containerViewBack : containerView).getAlpha();
        } else {
            return 0f;
        }
    }

    @Override
    public void drawCurrentPreviewFragment(Canvas canvas, Drawable foregroundDrawable) {
        if (inPreviewMode || transitionAnimationPreviewMode || previewOpenAnimationInProgress) {
            final ViewGroup v = oldFragment != null && oldFragment.inPreviewMode ? containerViewBack : containerView;
            drawPreviewDrawables(canvas, v);
            if (v.getAlpha() < 1f) {
                canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (v.getAlpha() * 255), Canvas.ALL_SAVE_FLAG);
            } else {
                canvas.save();
            }
            canvas.concat(v.getMatrix());
            v.draw(canvas);
            if (foregroundDrawable != null) {
                final View child = v.getChildAt(0);
                if (child != null) {
                    final MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
                    final Rect rect = new Rect();
                    child.getLocalVisibleRect(rect);
                    rect.offset(lp.leftMargin, lp.topMargin);
                    rect.top += AndroidUtilities.statusBarHeight - 1;
                    foregroundDrawable.setAlpha((int) (v.getAlpha() * 255));
                    foregroundDrawable.setBounds(rect);
                    foregroundDrawable.draw(canvas);
                }
            }
            canvas.restore();
        }
    }

    public void setPreviewMenuBackdrop(View backdrop) {
        if (previewMenu != null && NekoConfig.iosPopups) {
            previewMenu.setIosMessageBackdrop(backdrop);
        }
    }

    private void drawPreviewDrawables(Canvas canvas, ViewGroup containerView) {
        View view = containerView.getChildAt(0);
        if (view != null) {
            previewBackgroundDrawable.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
            previewBackgroundDrawable.draw(canvas);
            if (previewMenu == null) {
                int width = dp(32), height = width / 2;
                int x = (getMeasuredWidth() - width) / 2;
                int y = (int) (view.getTop() + containerView.getTranslationY() - dp(24));
                Theme.moveUpDrawable.setBounds(x, y, x + width, y + height);
                Theme.moveUpDrawable.draw(canvas);
            }
        }
    }

    @Override
    public void setDelegate(INavigationLayoutDelegate INavigationLayoutDelegate) {
        delegate = INavigationLayoutDelegate;
    }

    private NotificationCenter chatSwipeCenter;
    private int chatSwipeIndex;

    private boolean useSharedChatSwipe(BaseFragment page) {
        return Build.VERSION.SDK_INT >= 34 && predictiveBackInProgress
                && (NekoConfig.predictiveBackAnimationStyle == NekoConfig.ANIMATION_STYLE_IOS
                    || NekoConfig.predictiveBackAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP)
                && page instanceof ChatActivity && !isSheet && !isLayersLayout && !inPreviewMode
                && isHardwareAccelerated() && NekoConfig.ios27LiquidGlass && SharedConfig.chatBlurEnabled()
                && LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)
                && org.telegram.ui.Components.NavigationHeaderButtons.modeEnabled();
    }

    private void prepareSwipeLayer(BaseFragment currentFragment) {
        if (useSharedChatSwipe(currentFragment)) {
            // NavigationHeaderButtons already composites the moving pages.
            // Avoid a second full-screen layer and pause media as on normal close.
            if (chatSwipeCenter == null) {
                chatSwipeCenter = currentFragment.getNotificationCenter();
                chatSwipeIndex = chatSwipeCenter.setAnimationInProgress(0, null);
            }
        } else {
            containerView.setLayerType(LAYER_TYPE_HARDWARE, null);
        }
    }

    private void finishChatSwipe() {
        if (chatSwipeCenter == null) return;
        NotificationCenter center = chatSwipeCenter;
        chatSwipeCenter = null;
        center.onAnimationFinish(chatSwipeIndex);
    }

    public void onSlideAnimationEnd(final boolean backAnimation) {
        try {
            completeSlide(backAnimation);
        } finally {
            // Release our row layer before delivering deferred updates to the settled page.
            endSlideRows();
            finishChatSwipe();
        }
    }

    private void completeSlide(boolean backAnimation) {
        if (!backAnimation) {
            if (fragmentsStack.size() < 2) {
                checkBlackScreen("onSlideAnimationEnd exit");
                return;
            }
            BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
            lastFragment.prepareFragmentToSlide(true, false);
            lastFragment.onPause();
            lastFragment.onFragmentDestroy();
            lastFragment.setParentLayout(null);

            fragmentsStack.remove(fragmentsStack.size() - 1);
            onFragmentStackChanged("onSlideAnimationEnd");

            LayoutContainer temp = containerView;
            containerView.setAlpha(1.0f);
            containerView = containerViewBack;
            containerViewBack = temp;
            bringChildToFront(containerView);
            if (sheetContainer != null) {
                bringChildToFront(sheetContainer);
            }

            if (fragmentsStack.size() > 0) {
                lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                currentActionBar = lastFragment.actionBar;
                if (lastFragment.isPaused()) {
                    lastFragment.onResume();
                }
                lastFragment.onBecomeFullyVisible();
                lastFragment.prepareFragmentToSlide(false, false);
            }

            layoutToIgnore = containerView;
        } else {
            if (fragmentsStack.size() >= 2) {
                BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                lastFragment.prepareFragmentToSlide(true, false);

                lastFragment = fragmentsStack.get(fragmentsStack.size() - 2);
                lastFragment.prepareFragmentToSlide(false, false);
                lastFragment.onPause();
                if (lastFragment.fragmentView != null) {
                    ViewGroup parent = (ViewGroup) lastFragment.fragmentView.getParent();
                    if (parent != null) {
                        lastFragment.onRemoveFromParent();
                        parent.removeViewInLayout(lastFragment.fragmentView);
                    }
                }
                if (lastFragment.actionBar != null && lastFragment.actionBar.shouldAddToContainer()) {
                    ViewGroup parent = (ViewGroup) lastFragment.actionBar.getParent();
                    if (parent != null) {
                        parent.removeViewInLayout(lastFragment.actionBar);
                    }
                }
                lastFragment.detachSheets();
            }
            layoutToIgnore = null;
        }
        containerViewBack.setVisibility(View.INVISIBLE);
        startedTracking = false;
        animationInProgress = false;
        containerView.setTranslationX(0);
        containerViewBack.setTranslationX(0);
        containerView.setLayerType(LAYER_TYPE_NONE, null);
        containerViewBack.setLayerType(LAYER_TYPE_NONE, null);
        setInnerTranslationX(0);
    }

    private void cancelSwipeStartAnimation() {
        if (swipeStartAnimator != null) {
            swipeStartAnimator.cancel();
            swipeStartAnimator = null;
        }
        swipeStartProgress = 1f;
    }

    private void applySwipeTranslation() {
        float translation = swipeTargetTranslationX * swipeStartProgress;
        containerView.setTranslationX(translation);
        setInnerTranslationX(translation);
    }

    private void animateSwipeStart() {
        cancelSwipeStartAnimation();
        swipeStartProgress = 0f;
        swipeTargetTranslationX = 0f;
        swipeStartAnimator = ValueAnimator.ofFloat(0f, 1f);
        swipeStartAnimator.setDuration(120);
        swipeStartAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        swipeStartAnimator.addUpdateListener(animation -> {
            swipeStartProgress = (float) animation.getAnimatedValue();
            applySwipeTranslation();
        });
        swipeStartAnimator.start();
    }

    private void prepareForMoving() {
        prepareForMoving(false);
    }

    private void prepareForMoving(boolean directPredictive) {
        maybeStartTracking = false;
        startedTracking = true;
        layoutToIgnore = containerViewBack;
        containerViewBack.setVisibility(View.VISIBLE);
        beginTrackingSent = false;

        BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 2);
        View fragmentView = lastFragment.fragmentView;
        if (fragmentView == null) {
            fragmentView = lastFragment.performCreateView(parentActivity);
            if (fragmentView != null && lastFragment.isSupportEdgeToEdge() && lastFragment.drawEdgeNavigationBar()) {
                ViewCompat.setOnApplyWindowInsetsListener(fragmentView, lastFragment::onInsetsInternal);
                containerViewBack.invalidate();
            }
        }
        ViewGroup parent = (ViewGroup) fragmentView.getParent();
        if (parent != null) {
            lastFragment.onRemoveFromParent();
            parent.removeView(fragmentView);
        }
        containerViewBack.addView(fragmentView);
        containerViewBack.setShouldHandleBottomInsets(lastFragment.getEdgeToEdgeSupportMode());
        containerViewBack.setDrawNavigationBar(lastFragment.drawEdgeNavigationBar());
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) fragmentView.getLayoutParams();
        layoutParams.width = LayoutHelper.MATCH_PARENT;
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        layoutParams.topMargin = layoutParams.bottomMargin = layoutParams.rightMargin = layoutParams.leftMargin = 0;
        fragmentView.setLayoutParams(layoutParams);
        if (lastFragment.actionBar != null && lastFragment.actionBar.shouldAddToContainer()) {
            AndroidUtilities.removeFromParent(lastFragment.actionBar);
            if (removeActionBarExtraHeight) {
                lastFragment.actionBar.setOccupyStatusBar(false);
            }
            containerViewBack.addView(lastFragment.actionBar);
        }
        lastFragment.setTitleOverlayTextIfActionBarAttached(titleOverlayText, titleOverlayTextId, overlayAction);
        lastFragment.attachSheets(containerViewBack);
        if (!lastFragment.hasOwnBackground && fragmentView.getBackground() == null) {
            ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundWhite);
        }
        lastFragment.onResume();
        if (themeAnimatorSet != null) {
            presentingFragmentDescriptions = lastFragment.getThemeDescriptions();
        }

        BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
        prepareSwipeLayer(currentFragment);
        currentFragment.prepareFragmentToSlide(true, true, directPredictive);
        lastFragment.prepareFragmentToSlide(false, true, directPredictive);
        if (directPredictive && NekoConfig.predictiveBackAnimationStyle == NekoConfig.ANIMATION_STYLE_IOS) {
            beginSlideRows(currentFragment, lastFragment);
        }
        if (!predictiveBackInProgress && !m3PredictiveActive) {
            containerViewBack.setTranslationX(-0.25f * containerView.getMeasuredWidth());
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev != null) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                swipeStartedAtSystemBackEdge = SystemBackGesture.startsAtEdge(this, ev);
            }
            if (swipeStartedAtSystemBackEdge) return false;
        }
        if (!checkTransitionAnimation() && !inActionMode && !animationInProgress && !predictiveBackInProgress) {
            if (fragmentsStack.size() > 1 && allowSwipe()) {
                if (ev != null && ev.getAction() == MotionEvent.ACTION_DOWN) {
                    cancelSwipeStartAnimation();
                    BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                    if (!currentFragment.isSwipeBackEnabled(ev)) {
                        maybeStartTracking = false;
                        startedTracking = false;
                        if (containerView != null) {
                            containerView.setLayerType(LAYER_TYPE_NONE, null);
                        }
                        return false;
                    }
                    startedTrackingPointerId = ev.getPointerId(0);
                    maybeStartTracking = true;
                    startedTrackingX = ev.getX();
                    startedTrackingY = ev.getY();
                    if (velocityTracker != null) {
                        velocityTracker.clear();
                    }
                } else if (ev != null && ev.getAction() == MotionEvent.ACTION_MOVE && ev.getPointerId(0) == startedTrackingPointerId) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    float dx = Math.max(0f, ev.getX() - startedTrackingX);
                    float dy = Math.abs(ev.getY() - startedTrackingY);
                    velocityTracker.addMovement(ev);
                    if (!transitionAnimationInProgress && !inPreviewMode && maybeStartTracking && !startedTracking && dx >= AndroidUtilities.getPixelsInCM(0.4f, true) && dx / 3 > dy) {
                        BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                        if (currentFragment.canBeginSlide() && findScrollingChild(this, ev.getX(), ev.getY()) == null) {
                            startedTrackingX = ev.getX();
                            dx = 0f;
                            prepareForMoving();
                            animateSwipeStart();
                        } else {
                            maybeStartTracking = false;
                        }
                    }
                    if (startedTracking) {
                        if (!beginTrackingSent) {
                            if (parentActivity.getCurrentFocus() != null) {
                                AndroidUtilities.hideKeyboard(parentActivity.getCurrentFocus());
                            }
                            BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                            currentFragment.onBeginSlide();
                            beginTrackingSent = true;
                        }
                        if (newBackTransitions()) {
                            swipeTargetTranslationX = dx / (float) getWidth() * (5 * dp(56));
                        } else {
                            swipeTargetTranslationX = dx;
                        }
                        applySwipeTranslation();
                    }
                } else if (ev != null && ev.getPointerId(0) == startedTrackingPointerId && (ev.getAction() == MotionEvent.ACTION_CANCEL || ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_POINTER_UP)) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                    if (ev.getActionMasked() != MotionEvent.ACTION_CANCEL && !inPreviewMode && !transitionAnimationPreviewMode && !startedTracking && currentFragment.isSwipeBackEnabled(ev)) {
                        float velX = velocityTracker.getXVelocity();
                        float velY = velocityTracker.getYVelocity();
                        if (velX >= 3500 && velX > Math.abs(velY) && currentFragment.canBeginSlide()) {
                            startedTrackingX = (int) ev.getX();
                            prepareForMoving();
                            if (!beginTrackingSent) {
                                if (((Activity) getContext()).getCurrentFocus() != null) {
                                    AndroidUtilities.hideKeyboard(((Activity) getContext()).getCurrentFocus());
                                }
                                beginTrackingSent = true;
                            }
                        }
                    }
                    if (startedTracking) {
                        float x = containerView.getX();
                        float velX = velocityTracker.getXVelocity();
                        float velY = velocityTracker.getYVelocity();
                        final boolean backAnimation = ev.getActionMasked() == MotionEvent.ACTION_CANCEL || (newBackTransitions() ? x < dp(56) / 2 || velX < -1000 : x < containerView.getMeasuredWidth() / 3.0f) && (velX < 3500 || Math.abs(velX) < Math.abs(velY));
                        animateBackEndAnimation(backAnimation);
                    } else {
                        maybeStartTracking = false;
                        startedTracking = false;
                        layoutToIgnore = null;
                        if (containerView != null) {
                            containerView.setLayerType(LAYER_TYPE_NONE, null);
                        }
                    }
                    if (velocityTracker != null) {
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                } else if (ev == null) {
                    cancelSwipeStartAnimation();
                    maybeStartTracking = false;
                    startedTracking = false;
                    layoutToIgnore = null;
                    if (containerView != null) {
                        containerView.setLayerType(LAYER_TYPE_NONE, null);
                    }
                    if (velocityTracker != null) {
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                }
            }
            return startedTracking;
        }
        return false;
    }

    public boolean predictiveInput;
    public boolean predictiveBackInProgress;
    public Runnable predictiveBackFinishRunnable;
    // When true, an M3-style predictive back gesture (Inugram) is driving the transition directly;
    // the stock clip/translate path in drawChild and touch dispatch on containerView are suppressed.
    public boolean m3PredictiveActive;
    private boolean predictiveBackHasProgress;
    private float predictiveBackY;
    private boolean predictiveBackLeft;
    /** Finish a stock back settle before the next gesture selects its destination. */
    public void finishBackAnimationForPredictiveBack() {
        if (backAnimator != null) {
            backAnimator.end();
        }
    }

    public boolean onBackStarted(float touchX, float touchY) {
        return onBackStarted(touchX, touchY, false);
    }

    public boolean onBackStarted(float touchX, float touchY, boolean directPredictive) {
        if (animationInProgress) {
            if (backAnimator != null) {
                backAnimator.end();
                backAnimator = null;
            } else {
                return false;
            }
            if (animationInProgress) return false;
        }
        if (predictiveBackInProgress || predictiveInput) {
            return false;
        }
        if (transitionAnimationPreviewMode || startedTracking || checkTransitionAnimation() || fragmentsStack.size() <= 1) {
            return false;
        }
        if (isInPreviewMode()) {
            return false;
        }
        if (sheetFragment != null && sheetFragment.hasShownSheet()) {
            return false;
        }
        final BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
        if (!currentFragment.onBackPressed(false)) {
            return false;
        }
        if (currentFragment.simpleActionBar != null && currentFragment.simpleActionBar.hasBackAction()) {
            return false; // the back closes the menu or the search of the header, see onBackInvoked
        }
        if (currentFragment.hasShownSheet() || !currentFragment.canBeginSlide()) {
            return false;
        }
        predictiveBackHasProgress = false;
        predictiveBackInProgress = true;
        predictiveInput = true;
        predictiveBackLeft = touchX < AndroidUtilities.displaySize.x / 2f;
        predictiveBackY = touchY;
        prepareForMoving(directPredictive);
        if (parentActivity != null && parentActivity.getCurrentFocus() != null) {
            AndroidUtilities.hideKeyboard(parentActivity.getCurrentFocus());
        }
        currentFragment.onBeginSlide();
        return true;
    }

    public void onBackProgress(float t) {
        if (!predictiveInput) return;
        final float dx = dp(56) * CubicBezierInterpolator.StandardDecelerate.getInterpolation(t);
        predictiveBackHasProgress = t > 0;
        containerView.setTranslationX(dx);
        setInnerTranslationX(dx);
    }

    public void onBackCancelled() {
        if (!predictiveInput) return;
        predictiveInput = false;
        animateBackEndAnimation(true);
    }

    public void onBackInvoked() {
        if (!predictiveInput) {
            onBackPressed();
            return;
        }
        predictiveInput = false;
        animateBackEndAnimation(false);
    }

    private boolean newBackTransitions() {
        return predictiveBackInProgress && predictiveBackHasProgress;
    }

    private boolean backAnimatorIsBack;
    private AnimatorSet backAnimator;
    private void animateBackEndAnimation(boolean backAnimation) {
        cancelSwipeStartAnimation();
        final BaseFragment currentFragment = !fragmentsStack.isEmpty() ? fragmentsStack.get(fragmentsStack.size() - 1) : null;
        if (currentFragment == null) return;

        float x = containerView.getX();
        AnimatorSet animatorSet = new AnimatorSet();
        float distToMove;
        boolean overrideTransition = currentFragment.shouldOverrideSlideTransition(false, backAnimation);

        if (!backAnimation) {
            distToMove = Math.abs(containerView.getMeasuredWidth() - x);
            int duration = Math.max((int) (200.0f / containerView.getMeasuredWidth() * distToMove), 380);
            if (!overrideTransition) {
                animatorSet.playTogether(
                    ObjectAnimator.ofFloat(containerView, View.TRANSLATION_X, (containerView.getMeasuredWidth() + (predictiveBackInProgress ? dp(56) : 0))).setDuration(duration),
                    ObjectAnimator.ofFloat(this, "innerTranslationX", (float) containerView.getMeasuredWidth()).setDuration(duration)
                );
                animatorSet.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            }
        } else {
            distToMove = x;
            int duration = Math.max((int) (320.0f / containerView.getMeasuredWidth() * distToMove), 320);
            if (!overrideTransition) {
                animatorSet.playTogether(
                    ObjectAnimator.ofFloat(containerView, View.TRANSLATION_X, 0).setDuration(duration),
                    ObjectAnimator.ofFloat(this, "innerTranslationX", 0.0f).setDuration(duration)
                );
                animatorSet.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            }
        }

        Animator customTransition = currentFragment.getCustomSlideTransition(false, backAnimation, distToMove);
        if (customTransition != null) {
            animatorSet.playTogether(customTransition);
        }

        BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 2);
        if (lastFragment != null) {
            customTransition = lastFragment.getCustomSlideTransition(false, backAnimation, distToMove);
            if (customTransition != null) {
                animatorSet.playTogether(customTransition);
            }
        }

        animatorSet.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
                predictiveBackInProgress = false;
                containerView.setAlpha(1.0f);
                onSlideAnimationEnd(true);
                backAnimator = null;
            }
            @Override
            public void onAnimationEnd(Animator animator) {
                if (cancelled) return;
                predictiveBackInProgress = false;
                containerView.setAlpha(1.0f);
                onSlideAnimationEnd(backAnimation);
                backAnimator = null;
            }
        });
        backAnimator = animatorSet;
        backAnimatorIsBack = backAnimation;
        animatorSet.start();
        animationInProgress = true;
        layoutToIgnore = containerViewBack;
    }

    @Override
    public void onBackPressed() {
        if (transitionAnimationPreviewMode || startedTracking || checkTransitionAnimation() || fragmentsStack.isEmpty()) {
            return;
        }
        if (GroupCallPip.onBackPressed()) {
            return;
        }
        if (!storyViewerAttached() && currentActionBar != null && !currentActionBar.isActionModeShowed() && currentActionBar.isSearchFieldVisible) {
            currentActionBar.closeSearchField();
            return;
        }
        final BaseFragment lastFragmentForBar = fragmentsStack.get(fragmentsStack.size() - 1);
        if (!storyViewerAttached() && lastFragmentForBar.simpleActionBar != null && lastFragmentForBar.simpleActionBar.onBackPressed()) {
            return;
        }
        if (sheetFragment != null && !sheetFragment.onBackPressed(true)) {
            return;
        }
        BaseFragment lastFragment = fragmentsStack.get(fragmentsStack.size() - 1);
        if (lastFragment.onBackPressed(true)) {
            if (!fragmentsStack.isEmpty()) {
                closeLastFragment(true);
            }
        }
    }

    @Override
    public void onLowMemory() {
        for (BaseFragment fragment : fragmentsStack) {
            fragment.onLowMemory();
        }
    }

    private void onAnimationEndCheck(boolean byCheck) {
        android.os.Trace.beginSection("Navigation.animationEndCheck");
        try {
            onAnimationEndCheckImpl(byCheck);
        } finally {
            android.os.Trace.endSection();
        }
    }

    private void onAnimationEndCheckImpl(boolean byCheck) {
        onCloseAnimationEnd();
        onOpenAnimationEnd();
        if (waitingForKeyboardCloseRunnable != null) {
            AndroidUtilities.cancelRunOnUIThread(waitingForKeyboardCloseRunnable);
            waitingForKeyboardCloseRunnable = null;
        }
        if (currentAnimation != null) {
            if (byCheck) {
                currentAnimation.cancel();
            }
            currentAnimation = null;
        }
        if (animationRunnable != null) {
            Choreographer.getInstance().removeFrameCallback(animationRunnable);
            animationRunnable = null;
        }
        setAlpha(1.0f);
        // Both containers are reused after a swipe swaps front and back.
        containerView.setLayerType(LAYER_TYPE_NONE, null);
        containerViewBack.setLayerType(LAYER_TYPE_NONE, null);
        containerView.setAlpha(1.0f);
        containerView.setScaleX(1.0f);
        containerView.setScaleY(1.0f);
        containerView.setOutlineProvider(null);
        containerView.setClipToOutline(false);
        containerViewBack.setAlpha(1.0f);
        containerViewBack.setScaleX(1.0f);
        containerViewBack.setScaleY(1.0f);
        containerViewBack.setOutlineProvider(null);
        containerViewBack.setClipToOutline(false);
        if (aosp9TransitionActive) {
            containerView.setTranslationY(0f);
            containerViewBack.setTranslationY(0f);
            containerView.setClipBounds(null);
            containerViewBack.setClipBounds(null);
            aosp9TransitionActive = false;
        }
        aospTransitionActive = false;
        if (aospEdgeExtension != null) {
            aospEdgeExtension.release();
        }
        if (aospEdgeExtensionBack != null) {
            aospEdgeExtensionBack.release();
        }
    }

    public BaseFragment getLastFragment() {
        if (fragmentsStack.isEmpty()) {
            return null;
        }
        return fragmentsStack.get(fragmentsStack.size() - 1);
    }

    public BaseFragment getLastFragmentIncludeMainTabs() {
        BaseFragment lastFragment = getLastFragment();
        if (lastFragment instanceof MainTabsActivity) {
            return ((MainTabsActivity) lastFragment).getCurrentVisibleFragment();
        }
        return lastFragment;
    }

    public BaseFragment getNavigationHeaderFragment() {
        BaseFragment fragment = getLastFragment();
        if (fragmentsStack.size() > 1 && (onCloseAnimationEndRunnable != null || startedTracking
                || m3PredictiveActive || predictiveBackInProgress)) {
            fragment = fragmentsStack.get(fragmentsStack.size() - 2);
        }
        return fragment instanceof MainTabsActivity
                ? ((MainTabsActivity) fragment).getNavigationHeaderFragment() : fragment;
    }

    public void registerNavigationHeaderBar(ActionBar bar) {
        if (Build.VERSION.SDK_INT >= 31 && navigationHeaderButtons != null) navigationHeaderButtons.register(bar);
    }

    private boolean hasNavigationHeaderSheet() {
        BaseFragment last = getLastFragment();
        return sheetFragment != null && sheetFragment.getLastSheet() != null && sheetFragment.getLastSheet().attachedToParent()
                || last != null && last.getLastSheet() != null && last.getLastSheet().attachedToParent();
    }

    public void cancelAndResetAnimations() {
        if (predictiveBackFinishRunnable != null) {
            try {
                predictiveBackFinishRunnable.run();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        if (backAnimator != null) {
            try {
                backAnimator.end();
            } catch (Exception e) {
                FileLog.e(e);
            }
            backAnimator = null;
        }
        if (predictiveBackInProgress && startedTracking) {
            // A stock gesture can be interrupted before a settle animator exists.
            predictiveInput = false;
            predictiveBackInProgress = false;
            m3PredictiveActive = false;
            onSlideAnimationEnd(true);
        }
        if (currentAnimation != null) {
            try {
                currentAnimation.cancel();
            } catch (Exception e) {
                FileLog.e(e);
            }
            currentAnimation = null;
        }
        if (waitingForKeyboardCloseRunnable != null) {
            AndroidUtilities.cancelRunOnUIThread(waitingForKeyboardCloseRunnable);
            waitingForKeyboardCloseRunnable = null;
        }
        if (delayedOpenAnimationRunnable != null) {
            AndroidUtilities.cancelRunOnUIThread(delayedOpenAnimationRunnable);
            if (NekoConfig.removeChatDelay && containerView != null) {
                containerView.removeCallbacks(delayedOpenAnimationRunnable);
            }
            delayedOpenAnimationRunnable = null;
        }
        onAnimationEndCheck(true);

        transitionAnimationInProgress = false;
        predictiveInput = false;
        predictiveBackInProgress = false;
        animationInProgress = false;
        startedTracking = false;
        m3PredictiveActive = false;
        endSlideRows();
        finishChatSwipe();
    }

    @Override
    public boolean checkTransitionAnimation() {
        if (transitionAnimationPreviewMode) {
            return false;
        }
        if (transitionAnimationInProgress && (transitionAnimationStartTime < System.currentTimeMillis() - 1500 || inPreviewMode)) {
            onAnimationEndCheck(true);
        }
        // The Material3 predictive-back commit/cancel finish animation (see
        // zxc.iconic.xenon.helpers.Material3PredictiveBack) keeps predictiveBackInProgress set for
        // up to ~450ms while it plays its own AnimatorSet and holds a custom scrim/background on
        // containerViewBack. That window isn't covered by transitionAnimationInProgress, so a quick
        // presentFragment() (e.g. tapping a chat right after a back-swipe) used to slip through this
        // guard and get pushed mid-animation, leaving the stale scrim (dimming) or solid background
        // fill stuck on screen since the finish animation's cleanup targets the wrong/already-swapped
        // container. Block it here too.
        return transitionAnimationInProgress || predictiveBackInProgress;
    }

    @Override
    public boolean isPreviewOpenAnimationInProgress() {
        return previewOpenAnimationInProgress;
    }

    @Override
    public boolean isSwipeInProgress() {
        return startedTracking;
    }

    @Override
    public boolean isTransitionAnimationInProgress() {
        return transitionAnimationInProgress || animationInProgress;
    }

    private void presentFragmentInternalRemoveOld(boolean removeLast, final BaseFragment fragment) {
        if (fragment == null) {
            return;
        }
        fragment.onBecomeFullyHidden();
        fragment.onPause();
        if (removeLast) {
            fragment.onFragmentDestroy();
            fragment.setParentLayout(null);
            fragmentsStack.remove(fragment);
            onFragmentStackChanged("presentFragmentInternalRemoveOld");
        } else {
            if (fragment.fragmentView != null) {
                ViewGroup parent = (ViewGroup) fragment.fragmentView.getParent();
                if (parent != null) {
                    fragment.onRemoveFromParent();
                    try {
                        parent.removeViewInLayout(fragment.fragmentView);
                    } catch (Exception e) {
                        FileLog.e(e);
                        try {
                            parent.removeView(fragment.fragmentView);
                        } catch (Exception e2) {
                            FileLog.e(e2);
                        }
                    }
                }
            }
            if (fragment.actionBar != null && fragment.actionBar.shouldAddToContainer()) {
                ViewGroup parent = (ViewGroup) fragment.actionBar.getParent();
                if (parent != null) {
                    parent.removeViewInLayout(fragment.actionBar);
                }
            }
            fragment.detachSheets();
        }
        containerViewBack.setVisibility(View.INVISIBLE);
    }

    private View slideRows;

    // A RenderThread ripple keeps redrawing the entire rear layer even when
    // the UI thread is busy inflating the chat. End it before the first capture.
    private void finishChatOpenRipple(BaseFragment fragment, boolean preview, boolean animated) {
        if (!animated || preview || isSheet || isLayersLayout || !(fragment instanceof ChatActivity)
                || NekoConfig.openAnimationStyle != NekoConfig.ANIMATION_STYLE_IOS
                || !NekoConfig.ios27LiquidGlass || !SharedConfig.chatBlurEnabled()
                || !isHardwareAccelerated()) return;
        BaseFragment rear = getLastFragmentIncludeMainTabs();
        if (rear instanceof DialogsActivity dialogs) {
            View rows = dialogs.getStationaryRowsForChatSlide();
            if (rows instanceof DialogsActivity.DialogsRecyclerView list && list.isShown()) list.finishTapRipple();
        }
    }

    // Translations move the two containers, not the rows. Let HWUI reuse
    // the row pixels across animation frames and in the fade capture.
    // Descendant invalidations still update the layer during the slide.
    private void beginSlideRows(boolean open) {
        beginSlideRows(open ? newFragment : oldFragment, open ? oldFragment : newFragment);
    }

    private void beginSlideRows(BaseFragment front, BaseFragment rear) {
        endSlideRows();
        if (isSheet || isLayersLayout || !NekoConfig.ios27LiquidGlass
                || !isHardwareAccelerated() || !SharedConfig.chatBlurEnabled()
                || !(front instanceof ChatActivity)) return;
        if (rear instanceof MainTabsActivity) rear = ((MainTabsActivity) rear).getCurrentVisibleFragment();
        if (!(rear instanceof DialogsActivity)) return;
        View rows = ((DialogsActivity) rear).getStationaryRowsForChatSlide();
        if (rows == null || rows.getLayerType() != LAYER_TYPE_NONE || !rows.isShown()) return;
        slideRows = rows;
        rows.setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    private void endSlideRows() {
        if (slideRows == null) return;
        if (slideRows.getLayerType() == LAYER_TYPE_HARDWARE) slideRows.setLayerType(LAYER_TYPE_NONE, null);
        slideRows = null;
    }

    private final Rect slideClip = new Rect();
    private final Outline slideOutline = new Outline();

    private static boolean coversSlide(View view, int width, int height, Rect clip) {
        return view != null && view.getVisibility() == VISIBLE && view.getAlpha() == 1f
                && view.getY() == 0f && view.getWidth() >= width && view.getHeight() >= height
                && view.getScaleX() == 1f && view.getScaleY() == 1f
                && view.getRotation() == 0f && view.getRotationX() == 0f && view.getRotationY() == 0f
                && view.getAnimation() == null && !view.getClipBounds(clip);
    }

    // Both iOS slides invalidate the parent on each step. During predictive
    // back the containers stay in their original order until the gesture commits.
    private void clipBehindChat(Canvas canvas, View child) {
        if (currentAnimation != null || isSheet || isLayersLayout || inPreviewMode || transitionAnimationPreviewMode) return;
        BaseFragment page;
        View front;
        if (predictiveBackInProgress || m3PredictiveActive) {
            if (!predictiveBackInProgress || !m3PredictiveActive || child != containerViewBack
                    || NekoConfig.predictiveBackAnimationStyle != NekoConfig.ANIMATION_STYLE_IOS) return;
            page = getLastFragment();
            front = containerView;
        } else {
            boolean opening = onOpenAnimationEndRunnable != null;
            if (!transitionAnimationInProgress || opening == (onCloseAnimationEndRunnable != null)
                    || (opening ? NekoConfig.openAnimationStyle : NekoConfig.closeAnimationStyle) != NekoConfig.ANIMATION_STYLE_IOS
                    || child != (opening ? containerViewBack : containerView)) return;
            page = opening ? newFragment : oldFragment;
            front = opening ? containerView : containerViewBack;
        }
        if (!(page instanceof ChatActivity)) return;
        org.telegram.ui.Components.SizeNotifierFrameLayout chat = ((ChatActivity) page).getContentView();
        int w = getWidth(), h = getHeight();
        if (!coversSlide(front, w, h, slideClip) || front.getX() < 0f || front.getX() >= w
                || !coversSlide(chat, w, h, slideClip) || chat.getParent() != front
                || chat.getX() != 0f || chat.getClipToOutline() || !chat.hasCoveringWallpaper(slideClip)) return;
        float radius = 0f;
        if (front.getClipToOutline()) {
            if (front.getOutlineProvider() == null) return;
            slideOutline.setEmpty();
            front.getOutlineProvider().getOutline(front, slideOutline);
            if (!slideOutline.getRect(slideClip) || !slideClip.contains(0, 0, w, h)) return;
            radius = slideOutline.getRadius();
        }
        int right = (int) Math.ceil(front.getX() + radius) + 2;
        if (right < w) canvas.clipRect(0, 0, right, h);
    }

    private void setupRoundedCorners(View view) {
        // Display rounded corners are exposed only on Android 12+. Older
        // versions keep the transition's default radius without querying them.
        final WindowInsets insets = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? getRootWindowInsets() : null;
        final float cornerRadius;
        if (insets != null) {
            final RoundedCorner topLeft = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT);
            final RoundedCorner topRight = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT);
            final RoundedCorner bottomRight = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT);
            final RoundedCorner bottomLeft = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
            cornerRadius = Math.max(
                Math.max(topLeft == null ? 0 : topLeft.getRadius(), topRight == null ? 0 : topRight.getRadius()),
                Math.max(bottomRight == null ? 0 : bottomRight.getRadius(), bottomLeft == null ? 0 : bottomLeft.getRadius())
            );
        } else {
            cornerRadius = dp(28);
        }
        if (cornerRadius > 0) {
            view.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), cornerRadius);
                }
            });
            view.setClipToOutline(true);
        }
    }

    private void finishLayoutFrame(boolean open, boolean preview) {
        // This runs in Choreographer's animation phase, before traversal. Submit
        // the final chat position before detaching the previous screen and
        // delivering queued updates that can trigger another message layout.
        final Runnable end = onOpenAnimationEndRunnable;
        if (open && !preview && newFragment instanceof ChatActivity && end != null
                && transitionAnimationInProgress && isAttachedToWindow()) {
            if (post(() -> {
                // A forced finish or a new transition can supersede this callback.
                if (transitionAnimationInProgress && onOpenAnimationEndRunnable == end) {
                    android.os.Trace.beginSection("Chat.finishOpen");
                    try {
                        onAnimationEndCheck(false);
                    } finally {
                        android.os.Trace.endSection();
                    }
                }
            })) return;
        }
        onAnimationEndCheck(false);
    }

    private void startLayoutAnimation(final boolean open, final boolean first, final boolean preview) {
        boolean altOpen = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_IOS;
        boolean altClose = NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_IOS;
        boolean aospOpen = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP;
        boolean aospClose = NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP;
        boolean fadeOpen = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_FADE;
        boolean fadeClose = NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_FADE;
        int style = open ? NekoConfig.openAnimationStyle : NekoConfig.closeAnimationStyle;
        boolean slideOpen = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_SLIDE;
        boolean slideClose = NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_SLIDE;
        boolean legacyOpen = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP_LEGACY;
        boolean legacyClose = NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP_LEGACY;
        boolean pieOpen = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP_9;
        boolean pieClose = NekoConfig.closeAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP_9;
        boolean styledOpen = altOpen || aospOpen || fadeOpen || slideOpen || legacyOpen || pieOpen;
        boolean styledClose = altClose || aospClose || fadeClose || slideClose || legacyClose || pieClose;
        boolean aosp = !preview && (open ? aospOpen : aospClose);
        // Reuse the duration for this transition instead of querying Settings.Global
        // and parsing transition_animation_scale again on every UI frame.
        if (first) {
            layoutAnimationDuration = preview && open ? 190f
                    : (open ? styledOpen : styledClose) && !preview ? NavigationTransition.duration(style) : 150f;
            animationProgress = 0.0f;
            lastFrameTime = 0;
            if (aosp) {
                aospTransitionActive = true;
            }
            if ((open ? styledOpen : styledClose) && !preview) {
                aosp9TransitionActive = style == NekoConfig.ANIMATION_STYLE_AOSP_9;
                NavigationTransition.apply(containerView, containerViewBack, style, open, 0f);
                if (open ? altOpen : altClose) {
                    setupRoundedCorners(open ? containerView : containerViewBack);
                    beginSlideRows(open);
                }
            }
        }
        Choreographer.getInstance().postFrameCallback(animationRunnable = new Choreographer.FrameCallback() {
            @Override
            public void doFrame(long frameTimeNanos) {
                if (animationRunnable != this) {
                    return;
                }
                animationRunnable = null;
                if (first) {
                    transitionAnimationStartTime = System.currentTimeMillis();
                }
                // VSync time is stable even when UI work delays this callback.
                // Keep nanosecond precision on 90/120/144 Hz displays.
                long newTime = frameTimeNanos;
                float dt = lastFrameTime == 0 ? 0f : Math.max(0f, (newTime - lastFrameTime) / 1_000_000f);
                if (dt > 40 && first) {
                    dt = 0;
                } else if (dt > 18 && (preview || !(open ? styledOpen : styledClose))) {
                    dt = 18;
                }
                lastFrameTime = newTime;
                animationProgress += dt / layoutAnimationDuration;
                if (animationProgress > 1.0f) {
                    animationProgress = 1.0f;
                }
                if (newFragment != null) {
                    newFragment.onTransitionAnimationProgress(true, animationProgress);
                }
                if (oldFragment != null) {
                    oldFragment.onTransitionAnimationProgress(false, animationProgress);
                }
                Integer oldNavigationBarColor = oldFragment != null ? oldFragment.getNavigationBarColor() : null;
                Integer newNavigationBarColor = newFragment != null ? newFragment.getNavigationBarColor() : null;
                if (oldFragment != null && oldFragment.isSupportEdgeToEdge() && newNavigationBarColor != null) {
                    oldNavigationBarColor = newNavigationBarColor;
                }
                if (newFragment != null && newFragment.isSupportEdgeToEdge() && oldNavigationBarColor != null) {
                    newNavigationBarColor = oldNavigationBarColor;
                }

                if (newFragment != null && oldNavigationBarColor != null && newNavigationBarColor != null) {
                    float ratio = MathUtils.clamp(4f * animationProgress, 0f, 1f);
                    int color = ColorUtils.blendARGB(oldNavigationBarColor, newNavigationBarColor, ratio);
                    if (sheetFragment != null) {
                        if (sheetFragment.sheetsStack != null) {
                            for (int i = 0; i < sheetFragment.sheetsStack.size(); ++i) {
                                BaseFragment.AttachedSheet sheet = sheetFragment.sheetsStack.get(i);
                                if (sheet.attachedToParent()) {
                                    color = sheet.getNavigationBarColor(color);
                                }
                            }
                        }
                    }
                    newFragment.setNavigationBarColor(color);
                }
                float interpolated;
                if (preview) {
                    if (open) {
                        interpolated = overshootInterpolator.getInterpolation(animationProgress);
                    } else {
                        interpolated = CubicBezierInterpolator.EASE_OUT_QUINT.getInterpolation(animationProgress);
                    }
                } else if (open ? altOpen : altClose) {
                    interpolated = NavigationTransition.interpolator(style).getInterpolation(animationProgress);
                } else if (aosp) {
                    interpolated = animationProgress;
                } else if (open ? fadeOpen : fadeClose) {
                    interpolated = CubicBezierInterpolator.EASE_OUT_QUINT.getInterpolation(animationProgress);
                } else {
                    interpolated = decelerateInterpolator.getInterpolation(animationProgress);
                }
                if (open) {
                    float clampedInterpolated = MathUtils.clamp(interpolated, 0, 1);
                    if (!styledOpen || preview) {
                        containerView.setAlpha(clampedInterpolated);
                    }
                    if (preview) {
                        containerView.setScaleX(previewMenu != null && NekoConfig.iosPopups ? 1f : 0.7f + 0.3f * interpolated);
                        containerView.setScaleY(previewMenu != null && NekoConfig.iosPopups ? 1f : 0.7f + 0.3f * interpolated);
                        if (previewMenu != null) {
                            containerView.setTranslationY(NekoConfig.iosPopups ? 0f : dp(40) * (1f - interpolated));
                            previewMenu.setTranslationY(NekoConfig.iosPopups ? 0f : -dp(40 + 30) * (1f - interpolated));
                            previewMenu.setScaleX(NekoConfig.iosPopups ? 1f : 0.95f + 0.05f * interpolated);
                            previewMenu.setScaleY(NekoConfig.iosPopups ? 1f : 0.95f + 0.05f * interpolated);
                        }
                        previewBackgroundDrawable.setAlpha((int) (0x2e * clampedInterpolated));
                        Theme.moveUpDrawable.setAlpha((int) (255 * clampedInterpolated));
                        containerView.invalidate();
                        invalidate();
                    } else {
                        if (styledOpen) {
                            NavigationTransition.apply(containerView, containerViewBack, style, true, animationProgress);
                            invalidate();
                        } else {
                            containerView.setTranslationX(dp(48) * (1.0f - interpolated));
                        }
                    }
                } else {
                    float clampedReverseInterpolated = MathUtils.clamp(1f - interpolated, 0, 1);
                    if (!styledClose || preview) {
                        containerViewBack.setAlpha(clampedReverseInterpolated);
                    }
                    if (preview) {
                        containerViewBack.setScaleX(0.9f + 0.1f * (1.0f - interpolated));
                        containerViewBack.setScaleY(0.9f + 0.1f * (1.0f - interpolated));
                        previewBackgroundDrawable.setAlpha((int) (0x2e * clampedReverseInterpolated));
                        if (previewMenu == null) {
                            Theme.moveUpDrawable.setAlpha((int) (255 * clampedReverseInterpolated));
                        }
                        containerView.invalidate();
                        invalidate();
                    } else {
                        if (styledClose) {
                            NavigationTransition.apply(containerView, containerViewBack, style, false, animationProgress);
                            invalidate();
                        } else {
                            containerViewBack.setTranslationX(dp(48) * interpolated);
                        }
                    }
                }
                if (animationProgress < 1) {
                    startLayoutAnimation(open, false, preview);
                } else {
                    finishLayoutFrame(open, preview);
                }
            }
        });
    }

    @Override
    public void resumeDelayedFragmentAnimation() {
        delayedAnimationResumed = true;
        if (delayedOpenAnimationRunnable == null || waitingForKeyboardCloseRunnable != null) {
            return;
        }
        AndroidUtilities.cancelRunOnUIThread(delayedOpenAnimationRunnable);
        // When removeChatDelay is on the runnable may have been queued via containerView.post()
        // instead of runOnUIThread; cancelRunOnUIThread won't reach it, so remove it explicitly.
        if (NekoConfig.removeChatDelay && containerView != null) {
            containerView.removeCallbacks(delayedOpenAnimationRunnable);
        }
        delayedOpenAnimationRunnable.run();
        delayedOpenAnimationRunnable = null;
    }

    public boolean isInPreviewMode() {
        return inPreviewMode || transitionAnimationPreviewMode;
    }

    @Override
    public boolean isInPassivePreviewMode() {
        return (inPreviewMode && previewMenu == null) || transitionAnimationPreviewMode;
    }

    public boolean isInPreviewMenuMode() {
        return isInPreviewMode() && previewMenu != null;
    }

    @Override
    public boolean presentFragment(NavigationParams params) {
        // NOTE: do NOT cancel waitingForKeyboardCloseRunnable / delayedOpenAnimationRunnable
        // here. A pending keyboard-close continuation belongs to an in-flight close
        // transition (transitionAnimationInProgress is true while it pends), and the
        // checkTransitionAnimation() guard below already blocks presenting until that
        // transition fully completes. Cancelling it silently drops the close's second
        // half (startLayoutAnimation(false, ...) never runs) and, if the guard then
        // still refuses to present, leaves the UI frozen mid-transition: an empty box
        // with a stale scrim/background fill that never goes away.
        if (predictiveBackInProgress) {
            cancelAndResetAnimations();
        }

        BaseFragment fragment = params.fragment;
        boolean removeLast = params.removeLast;
        boolean forceWithoutAnimation = params.noAnimation;
        boolean check = params.checkPresentFromDelegate;
        boolean preview = params.preview;
        ActionBarPopupWindow.ActionBarPopupWindowLayout menu = params.menuView;

        if (fragment == null || checkTransitionAnimation() || delegate != null && check && !delegate.needPresentFragment(this, params) || !fragment.onFragmentCreate()) {
            return false;
        }
        final EdgeToEdgeSupportMode edgeToEdgeSupportMode = fragment.getEdgeToEdgeSupportMode();
        final boolean isSupportEdgeToEdge = edgeToEdgeSupportMode != EdgeToEdgeSupportMode.NONE;
        final boolean drawNavigationBar = fragment.drawEdgeNavigationBar();

        BaseFragment lastFragment = getLastFragment();
        Dialog dialog = lastFragment != null ? lastFragment.getVisibleDialog() : null;
        if (dialog == null && LaunchActivity.instance != null && LaunchActivity.instance.getVisibleDialog() != null) {
            dialog = LaunchActivity.instance.getVisibleDialog();
        }
        if (lastFragment != null && shouldOpenFragmentOverlay(dialog)) {
            BaseFragment.BottomSheetParams bottomSheetParams = new BaseFragment.BottomSheetParams();
            bottomSheetParams.transitionFromLeft = true;
            bottomSheetParams.allowNestedScroll = false;
            lastFragment.showAsSheet(fragment, bottomSheetParams);
            return true;
        }
        if (BuildVars.LOGS_ENABLED) {
            FileLog.d("present fragment " + fragment.getClass().getSimpleName() + " args=" + fragment.getArguments());
        }
        StoryViewer.closeGlobalInstances();
        if (bottomSheetTabs != null && !bottomSheetTabs.doNotDismiss) {
            LaunchActivity.dismissAllWeb();
        }
        if (inPreviewMode && transitionAnimationPreviewMode) {
            if (delayedOpenAnimationRunnable != null) {
                AndroidUtilities.cancelRunOnUIThread(delayedOpenAnimationRunnable);
                if (NekoConfig.removeChatDelay && containerView != null) {
                    containerView.removeCallbacks(delayedOpenAnimationRunnable);
                }
                delayedOpenAnimationRunnable = null;
            }
            closeLastFragment(false, true);
        }
        fragment.setInPreviewMode(preview);
        if (previewMenu != null) {
            if (previewMenu.getParent() != null) {
                ((ViewGroup) previewMenu.getParent()).removeView(previewMenu);
            }
            previewMenu = null;
        }
        previewMenu = menu;
        fragment.setInMenuMode(previewMenu != null);
        if (parentActivity.getCurrentFocus() != null && fragment.hideKeyboardOnShow() && !preview) {
            AndroidUtilities.hideKeyboard(parentActivity.getCurrentFocus());
        }
        boolean needAnimation = preview || !forceWithoutAnimation && MessagesController.getGlobalMainSettings().getBoolean("view_animations", true);

        final BaseFragment currentFragment = !fragmentsStack.isEmpty() ? fragmentsStack.get(fragmentsStack.size() - 1) : null;

        finishChatOpenRipple(fragment, preview, needAnimation);
        fragment.setParentLayout(this);
        View fragmentView = fragment.fragmentView;
        if (fragmentView == null) {
            fragmentView = fragment.performCreateView(parentActivity);
            if (fragmentView != null && fragment.isSupportEdgeToEdge() && fragment.drawEdgeNavigationBar()) {
                ViewCompat.setOnApplyWindowInsetsListener(fragmentView, fragment::onInsetsInternal);
                containerViewBack.invalidate();
            }
        } else {
            ViewGroup parent = (ViewGroup) fragmentView.getParent();
            if (parent != null) {
                fragment.onRemoveFromParent();
                parent.removeView(fragmentView);
            }
        }

        View wrappedView = fragmentView;
        containerViewBack.addView(wrappedView);
        containerViewBack.setShouldHandleBottomInsets(!preview ? edgeToEdgeSupportMode : EdgeToEdgeSupportMode.NONE);
        containerViewBack.setDrawNavigationBar(!preview && drawNavigationBar);
        int menuHeight = 0;
        if (menu != null) {
            if (NekoConfig.iosPopups) menu.enableIosMessageSurface(this, new android.graphics.RectF());
            containerViewBack.setClipChildren(false);
            containerViewBack.addView(menu);
            menu.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.AT_MOST));
            menuHeight = menu.getMeasuredHeight() + dp(24);
            FrameLayout.LayoutParams menuParams = (FrameLayout.LayoutParams) menu.getLayoutParams();
            menuParams.width = LayoutHelper.WRAP_CONTENT;
            menuParams.height = LayoutHelper.WRAP_CONTENT;
            if (NekoConfig.iosPopups) {
                menuParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                menuParams.leftMargin = menuParams.rightMargin = dp(8);
            }
            menuParams.topMargin = (getMeasuredHeight() - AndroidUtilities.navigationBarHeight)  - menuHeight - dp(6);
            menu.setLayoutParams(menuParams);
        }
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) wrappedView.getLayoutParams();
        layoutParams.width = LayoutHelper.MATCH_PARENT;
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        if (preview) {
            int height = fragment.getPreviewHeight();
            int statusBarHeight = AndroidUtilities.statusBarHeight;
            if (height > 0 && height < getMeasuredHeight() - statusBarHeight) {
                layoutParams.height = height;
                layoutParams.topMargin = statusBarHeight + (getMeasuredHeight() - statusBarHeight - height) / 2;
            } else {
                layoutParams.topMargin = layoutParams.bottomMargin = dp(menu != null ? 0 : 24);
                layoutParams.topMargin += AndroidUtilities.statusBarHeight;
                if (isSupportEdgeToEdge) {
                    layoutParams.topMargin += AndroidUtilities.statusBarHeight;
                }
            }
            if (menu != null) {
                layoutParams.bottomMargin += menuHeight + dp(8);
//                layoutParams.topMargin += AndroidUtilities.dp(32);
            }
            layoutParams.rightMargin = layoutParams.leftMargin = dp(8);
        } else {
            layoutParams.topMargin = layoutParams.bottomMargin = layoutParams.rightMargin = layoutParams.leftMargin = 0;
        }
        wrappedView.setLayoutParams(layoutParams);
        if (fragment.actionBar != null && fragment.actionBar.shouldAddToContainer()) {
            if (removeActionBarExtraHeight) {
                fragment.actionBar.setOccupyStatusBar(false);
            }
            AndroidUtilities.removeFromParent(fragment.actionBar);
            containerViewBack.addView(fragment.actionBar);
        }
        fragment.setTitleOverlayTextIfActionBarAttached(titleOverlayText, titleOverlayTextId, overlayAction);
        fragment.attachSheets(containerViewBack);
        fragmentsStack.add(fragment);

        onFragmentStackChanged("presentFragment");
        fragment.onResume();

        currentActionBar = fragment.actionBar;
        if (!fragment.hasOwnBackground && fragmentView.getBackground() == null) {
            ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundWhite);
        }

        LayoutContainer temp = containerView;
        containerView = containerViewBack;
        containerViewBack = temp;
        containerView.setVisibility(View.VISIBLE);
        setInnerTranslationX(0);
        containerView.setTranslationY(0);

        if (preview) {
            if (fragment instanceof ChatActivity) {
                if (menu != null) {
                    fragmentView.setOutlineProvider(new ViewOutlineProvider() {
                        private final Path path = new Path();

                        @Override
                        public void getOutline(View view, Outline outline) {
                            final float rTop = dp(29);
                            final float rBottom = dp(12);
                            final float[] radii = new float[] {
                                rTop, rTop, rTop, rTop,
                                rBottom, rBottom, rBottom, rBottom
                            };

                            path.rewind();
                            path.addRoundRect(0, 0, view.getWidth(), view.getHeight(), radii, Path.Direction.CW);
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                outline.setPath(path);
                            } else {
                                outline.setConvexPath(path);
                            }
                        }
                    });
                } else {
                    fragmentView.setOutlineProvider(ViewOutlineProviderImpl.boundsWithPaddingRoundRect(0, dp(29)));
                }
            } else {
                fragmentView.setOutlineProvider(ViewOutlineProviderImpl.boundsWithPaddingRoundRect(0, dp(menu == null ? 24 : 12)));
            }
            fragmentView.setClipToOutline(true);
            fragmentView.setElevation(dp(4));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                 fragmentView.setOutlineSpotShadowColor(0xB0000000);
                 fragmentView.setOutlineAmbientShadowColor(0xB0000000);
            }
            if (previewBackgroundDrawable == null) {
                previewBackgroundDrawable = new ColorDrawable(0x2e000000);
            }
            previewBackgroundDrawable.setAlpha(0);
            Theme.moveUpDrawable.setAlpha(0);
        }

        bringChildToFront(containerView);
        if (sheetContainer != null) {
            bringChildToFront(sheetContainer);
        }
        if (!needAnimation) {
            presentFragmentInternalRemoveOld(removeLast, currentFragment);
            if (backgroundView != null) {
                backgroundView.setVisibility(VISIBLE);
            }
        }

        if (themeAnimatorSet != null) {
            presentingFragmentDescriptions = fragment.getThemeDescriptions();
        }

        if (needAnimation || preview) {
            if (useAlphaAnimations && fragmentsStack.size() == 1) {
                presentFragmentInternalRemoveOld(removeLast, currentFragment);

                transitionAnimationStartTime = System.currentTimeMillis();
                transitionAnimationInProgress = true;
                layoutToIgnore = containerView;
                onOpenAnimationEndRunnable = () -> {
                    if (currentFragment != null) {
                        currentFragment.onTransitionAnimationEnd(false, false);
                    }
                    fragment.onTransitionAnimationEnd(true, false);
                    fragment.onBecomeFullyVisible();
                };
                ArrayList<Animator> animators = new ArrayList<>();
                animators.add(ObjectAnimator.ofFloat(this, View.ALPHA, 0.0f, 1.0f));
                animators.add(ObjectAnimator.ofFloat(this, View.SCALE_X, 0.9f, 1.0f));
                animators.add(ObjectAnimator.ofFloat(this, View.SCALE_Y, 0.9f, 1.0f));
                if (backgroundView != null) {
                    backgroundView.setVisibility(VISIBLE);
                    animators.add(ObjectAnimator.ofFloat(backgroundView, View.ALPHA, 0.0f, 1.0f));
                }
                if (currentFragment != null) {
                    currentFragment.onTransitionAnimationStart(false, false);
                }
                fragment.onTransitionAnimationStart(true, false);
                currentAnimation = new AnimatorSet();
                currentAnimation.playTogether(animators);
                currentAnimation.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                currentAnimation.setDuration(200);
                currentAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        onAnimationEndCheck(false);
                    }
                });
                currentAnimation.start();
            } else {
                transitionAnimationPreviewMode = preview;
                transitionAnimationStartTime = System.currentTimeMillis();
                transitionAnimationInProgress = true;
                layoutToIgnore = containerView;
                onOpenAnimationEndRunnable = () -> {
                    if (preview) {
                        inPreviewMode = true;
                        previewMenu = menu;
                        transitionAnimationPreviewMode = false;
                        containerView.setScaleX(1.0f);
                        containerView.setScaleY(1.0f);
                    } else {
                        android.os.Trace.beginSection("Navigation.detachPrevious");
                        try {
                            presentFragmentInternalRemoveOld(removeLast, currentFragment);
                        } finally {
                            android.os.Trace.endSection();
                        }
                        containerView.setTranslationX(0);
                        if (NekoConfig.openAnimationStyle != NekoConfig.ANIMATION_STYLE_DEFAULT) {
                            containerViewBack.setTranslationX(0);
                        }
                    }
                    if (currentFragment != null) {
                        currentFragment.onTransitionAnimationEnd(false, false);
                    }
                    fragment.onTransitionAnimationEnd(true, false);
                    fragment.onBecomeFullyVisible();
                };
                boolean noDelay;
                if (noDelay = !fragment.needDelayOpenAnimation()) {
                    if (currentFragment != null) {
                        currentFragment.onTransitionAnimationStart(false, false);
                    }
                    fragment.onTransitionAnimationStart(true, false);
                }

                delayedAnimationResumed = false;
                oldFragment = currentFragment;
                newFragment = fragment;
                AnimatorSet animation = null;
                if (!preview) {
                    animation = fragment.onCustomTransitionAnimation(true, () -> onAnimationEndCheck(false));
                }
                if (animation == null) {
                    if (NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_IOS && !preview) {
                        containerView.setAlpha(1.0f);
                    } else {
                        containerView.setAlpha(0.0f);
                    }
                    if (preview) {
                        containerView.setTranslationX(0.0f);
                        containerView.setScaleX(0.9f);
                        containerView.setScaleY(0.9f);
                    } else {
                        if (NekoConfig.openAnimationStyle != NekoConfig.ANIMATION_STYLE_DEFAULT) {
                            aosp9TransitionActive = NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_AOSP_9;
                            NavigationTransition.apply(containerView, containerViewBack, NekoConfig.openAnimationStyle, true, 0f);
                            if (NekoConfig.openAnimationStyle == NekoConfig.ANIMATION_STYLE_IOS) setupRoundedCorners(containerView);
                        } else {
                            containerView.setTranslationX(dp(48));
                        }
                        if (NekoConfig.openAnimationStyle != NekoConfig.ANIMATION_STYLE_AOSP_LEGACY) {
                            containerView.setScaleX(1.0f);
                            containerView.setScaleY(1.0f);
                        }
                    }
                    if (containerView.isKeyboardVisible || containerViewBack.isKeyboardVisible) {
                        if (currentFragment != null && !preview) {
                            currentFragment.saveKeyboardPositionBeforeTransition();
                        }
                        waitingForKeyboardCloseRunnable = new Runnable() {
                            @Override
                            public void run() {
                                if (waitingForKeyboardCloseRunnable != this) {
                                    return;
                                }
                                waitingForKeyboardCloseRunnable = null;
                                if (noDelay) {
                                    if (currentFragment != null) {
                                        currentFragment.onTransitionAnimationStart(false, false);
                                    }
                                    fragment.onTransitionAnimationStart(true, false);
                                    startLayoutAnimation(true, true, preview);
                                } else if (delayedOpenAnimationRunnable != null) {
                                    AndroidUtilities.cancelRunOnUIThread(delayedOpenAnimationRunnable);
                                    if (delayedAnimationResumed) {
                                        delayedOpenAnimationRunnable.run();
                                    } else if (NekoConfig.removeChatDelay) {
                                        // Use post() so the new fragment view gets at least
                                        // one layout pass before the animation starts.
                                        final Runnable r = delayedOpenAnimationRunnable;
                                        containerView.post(r);
                                    } else {
                                        AndroidUtilities.runOnUIThread(delayedOpenAnimationRunnable, 200);
                                    }
                                }
                            }
                        };
                        if (fragment.needDelayOpenAnimation()) {
                            delayedOpenAnimationRunnable = new Runnable() {
                                @Override
                                public void run() {
                                    if (delayedOpenAnimationRunnable != this) {
                                        return;
                                    }
                                    delayedOpenAnimationRunnable = null;
                                    if (currentFragment != null) {
                                        currentFragment.onTransitionAnimationStart(false, false);
                                    }
                                    fragment.onTransitionAnimationStart(true, false);
                                    startLayoutAnimation(true, true, preview);
                                }
                            };
                        }
                        AndroidUtilities.runOnUIThread(waitingForKeyboardCloseRunnable, 250);
                    } else if (fragment.needDelayOpenAnimation() && !NekoConfig.removeChatDelay) {
                        delayedOpenAnimationRunnable = new Runnable() {
                            @Override
                            public void run() {
                                if (delayedOpenAnimationRunnable != this) {
                                    return;
                                }
                                delayedOpenAnimationRunnable = null;
                                fragment.onTransitionAnimationStart(true, false);
                                startLayoutAnimation(true, true, preview);
                            }
                        };
                        AndroidUtilities.runOnUIThread(delayedOpenAnimationRunnable, 200);
                    } else if (fragment.needDelayOpenAnimation() && NekoConfig.removeChatDelay) {
                        // removeChatDelay: keep the runnable so resumeDelayedFragmentAnimation()
                        // can cancel it and start the animation the moment ChatActivity signals
                        // readiness (firstLoading=false). Use post() instead of delay=0 to
                        // guarantee the new fragment view has at least one layout pass before
                        // the animation starts, avoiding an empty/unmeasured first frame.
                        delayedOpenAnimationRunnable = new Runnable() {
                            @Override
                            public void run() {
                                if (delayedOpenAnimationRunnable != this) {
                                    return;
                                }
                                delayedOpenAnimationRunnable = null;
                                if (currentFragment != null) {
                                    currentFragment.onTransitionAnimationStart(false, false);
                                }
                                fragment.onTransitionAnimationStart(true, false);
                                startLayoutAnimation(true, true, preview);
                            }
                        };
                        containerView.post(delayedOpenAnimationRunnable);
                    } else {
                        startLayoutAnimation(true, true, preview);
                    }
                } else {
                    if (!preview && (containerView.isKeyboardVisible || containerViewBack.isKeyboardVisible) && currentFragment != null) {
                        currentFragment.saveKeyboardPositionBeforeTransition();
                    }
                    currentAnimation = animation;
                }
            }
        } else {
            if (backgroundView != null) {
                backgroundView.setAlpha(1.0f);
                backgroundView.setVisibility(VISIBLE);
            }
            if (currentFragment != null) {
                currentFragment.onTransitionAnimationStart(false, false);
                currentFragment.onTransitionAnimationEnd(false, false);
            }
            fragment.onTransitionAnimationStart(true, false);
            fragment.onTransitionAnimationEnd(true, false);
            fragment.onBecomeFullyVisible();
        }
        return true;
    }

    private boolean shouldOpenFragmentOverlay(Dialog visibleDialog) {
        return (visibleDialog != null && visibleDialog.isShowing()) && (visibleDialog instanceof ChatAttachAlert || visibleDialog instanceof BotWebViewSheet);
    }

    @Override
    public List<BaseFragment> getFragmentStack() {
        return fragmentsStack;
    }

    @Override
    public void setFragmentStackChangedListener(Runnable onFragmentStackChanged) {
        this.onFragmentStackChangedListener = onFragmentStackChanged;
    }

    private void onFragmentStackChanged(String action) {
        if (onFragmentStackChangedListener != null) {
            onFragmentStackChangedListener.run();
        }
        ImageLoader.getInstance().onFragmentStackChanged();
        checkBlackScreen(action);
    }

    @Override
    public boolean addFragmentToStack(BaseFragment fragment, int position) {
        if (delegate != null && !delegate.needAddFragmentToStack(fragment, this) || !fragment.onFragmentCreate()) {
            return false;
        }
        if (fragmentsStack.contains(fragment)) {
            return false;
        }
        fragment.setParentLayout(this);
        if (position == -1 || position == INavigationLayout.FORCE_NOT_ATTACH_VIEW) {
            if (!fragmentsStack.isEmpty()) {
                BaseFragment previousFragment = fragmentsStack.get(fragmentsStack.size() - 1);
                previousFragment.onPause();
                if (previousFragment.actionBar != null && previousFragment.actionBar.shouldAddToContainer()) {
                    ViewGroup parent = (ViewGroup) previousFragment.actionBar.getParent();
                    if (parent != null) {
                        parent.removeView(previousFragment.actionBar);
                    }
                }
                if (previousFragment.fragmentView != null) {
                    ViewGroup parent = (ViewGroup) previousFragment.fragmentView.getParent();
                    if (parent != null) {
                        previousFragment.onRemoveFromParent();
                        parent.removeView(previousFragment.fragmentView);
                    }
                }
                previousFragment.detachSheets();
            }
            fragmentsStack.add(fragment);
            if (position != INavigationLayout.FORCE_NOT_ATTACH_VIEW) {
                attachView(fragment);
                fragment.onResume();
                fragment.onTransitionAnimationEnd(false, true);
                fragment.onTransitionAnimationEnd(true, true);
                fragment.onBecomeFullyVisible();
            }
            onFragmentStackChanged("addFragmentToStack " + position);
        } else {
            if (position == INavigationLayout.FORCE_ATTACH_VIEW_AS_FIRST) {
                position = 0;
                attachViewTo(fragment, position);
            }
            fragmentsStack.add(position, fragment);
            onFragmentStackChanged("addFragmentToStack");
        }
        if (!useAlphaAnimations) {
            setVisibility(VISIBLE);
            if (backgroundView != null) {
                backgroundView.setVisibility(VISIBLE);
            }
        }
        return true;
    }

    private void attachView(BaseFragment fragment) {
        View fragmentView = fragment.fragmentView;
        if (fragmentView == null) {
            fragmentView = fragment.performCreateView(parentActivity);
            if (fragmentView != null && fragment.isSupportEdgeToEdge() && fragment.drawEdgeNavigationBar()) {
                ViewCompat.setOnApplyWindowInsetsListener(fragmentView, fragment::onInsetsInternal);
                containerView.invalidate();
            }
        } else {
            ViewGroup parent = (ViewGroup) fragmentView.getParent();
            if (parent != null) {
                fragment.onRemoveFromParent();
                parent.removeView(fragmentView);
            }
        }
        if (!fragment.hasOwnBackground && fragmentView.getBackground() == null) {
            ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundWhite);
        }
        containerView.addView(fragmentView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        containerView.setShouldHandleBottomInsets(fragment.getEdgeToEdgeSupportMode());
        containerView.setDrawNavigationBar(fragment.drawEdgeNavigationBar());
        if (fragment.actionBar != null && fragment.actionBar.shouldAddToContainer()) {
            if (removeActionBarExtraHeight) {
                fragment.actionBar.setOccupyStatusBar(false);
            }
            ViewGroup parent = (ViewGroup) fragment.actionBar.getParent();
            if (parent != null) {
                parent.removeView(fragment.actionBar);
            }
            containerView.addView(fragment.actionBar);
        }
        fragment.setTitleOverlayTextIfActionBarAttached(titleOverlayText, titleOverlayTextId, overlayAction);
        fragment.attachSheets(containerView);
    }

    private void attachViewTo(BaseFragment fragment, int position) {
        View fragmentView = fragment.fragmentView;
        if (fragmentView == null) {
            fragmentView = fragment.performCreateView(parentActivity);
            if (fragmentView != null && fragment.isSupportEdgeToEdge() && fragment.drawEdgeNavigationBar()) {
                ViewCompat.setOnApplyWindowInsetsListener(fragmentView, fragment::onInsetsInternal);
                containerView.invalidate();
            }
        } else {
            ViewGroup parent = (ViewGroup) fragmentView.getParent();
            if (parent != null) {
                fragment.onRemoveFromParent();
                parent.removeView(fragmentView);
            }
        }
        if (!fragment.hasOwnBackground && fragmentView.getBackground() == null) {
            ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundWhite);
        }
        containerView.addView(fragmentView, Utilities.clamp(position, containerView.getChildCount(), 0), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        containerView.setShouldHandleBottomInsets(fragment.getEdgeToEdgeSupportMode());
        containerView.setDrawNavigationBar(fragment.drawEdgeNavigationBar());
        if (fragment.actionBar != null && fragment.actionBar.shouldAddToContainer()) {
            if (removeActionBarExtraHeight) {
                fragment.actionBar.setOccupyStatusBar(false);
            }
            ViewGroup parent = (ViewGroup) fragment.actionBar.getParent();
            if (parent != null) {
                parent.removeView(fragment.actionBar);
            }
            containerView.addView(fragment.actionBar);
        }
        fragment.setTitleOverlayTextIfActionBarAttached(titleOverlayText, titleOverlayTextId, overlayAction);
        fragment.attachSheets(containerView);
    }

    private void closeLastFragmentInternalRemoveOld(BaseFragment fragment) {
        fragment.finishing = true;
        fragment.onPause();
        fragment.onFragmentDestroy();
        fragment.setParentLayout(null);
        fragmentsStack.remove(fragment);
        containerViewBack.setVisibility(View.INVISIBLE);
        containerViewBack.setTranslationY(0);
        bringChildToFront(containerView);
        if (sheetContainer != null) {
            bringChildToFront(sheetContainer);
        }
        onFragmentStackChanged("closeLastFragmentInternalRemoveOld");
    }

    @Override
    public void movePreviewFragment(float dy) {
        if (!inPreviewMode || previewMenu != null || transitionAnimationPreviewMode) {
            return;
        }
        float currentTranslation = containerView.getTranslationY();
        float nextTranslation = -dy;
        if (nextTranslation > 0) {
            nextTranslation = 0;
        } else if (nextTranslation < -dp(60)) {
            nextTranslation = 0;
            expandPreviewFragment();
        }
        if (currentTranslation != nextTranslation) {
            containerView.setTranslationY(nextTranslation);
            invalidate();
        }
    }

    @Override
    public void expandPreviewFragment() {
        previewOpenAnimationInProgress = true;
        inPreviewMode = false;

        BaseFragment prevFragment = fragmentsStack.get(fragmentsStack.size() - 2);
        BaseFragment fragment = fragmentsStack.get(fragmentsStack.size() - 1);

        fragment.fragmentView.setOutlineProvider(null);
        fragment.fragmentView.setClipToOutline(false);
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) fragment.fragmentView.getLayoutParams();
        layoutParams.topMargin = layoutParams.bottomMargin = layoutParams.rightMargin = layoutParams.leftMargin = 0;
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        fragment.fragmentView.setLayoutParams(layoutParams);

        presentFragmentInternalRemoveOld(false, prevFragment);

        AnimatorSet animatorSet = new AnimatorSet();
        animatorSet.playTogether(
                ObjectAnimator.ofFloat(fragment.fragmentView, View.SCALE_X, 1.0f, 1.05f, 1.0f),
                ObjectAnimator.ofFloat(fragment.fragmentView, View.SCALE_Y, 1.0f, 1.05f, 1.0f));
        animatorSet.setDuration(200);
        animatorSet.setInterpolator(new CubicBezierInterpolator(0.42, 0.0, 0.58, 1.0));
        animatorSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                previewOpenAnimationInProgress = false;
                fragment.onPreviewOpenAnimationEnd();
            }
        });
        animatorSet.start();
        try {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        } catch (Exception ignore) {}

        containerView.setShouldHandleBottomInsets(fragment.getEdgeToEdgeSupportMode());
        containerView.setDrawNavigationBar(fragment.drawEdgeNavigationBar());
        fragment.setInPreviewMode(false);
        fragment.setInMenuMode(false);

        try {
            AndroidUtilities.setLightStatusBar(parentActivity.getWindow(), fragment.isLightStatusBar(), fragment.hasForceLightStatusBar());
        } catch (Exception ignore) {}
    }

    @Override
    public void finishPreviewFragment() {
        if (!inPreviewMode && !transitionAnimationPreviewMode) {
            return;
        }
        if (transitionAnimationInProgress && onCloseAnimationEndRunnable != null) {
            // already closing: closing again would end that animation and then close the fragment below the preview
            return;
        }
        if (delayedOpenAnimationRunnable != null) {
            AndroidUtilities.cancelRunOnUIThread(delayedOpenAnimationRunnable);
            if (NekoConfig.removeChatDelay && containerView != null) {
                containerView.removeCallbacks(delayedOpenAnimationRunnable);
            }
            delayedOpenAnimationRunnable = null;
        }
        closeLastFragment(true);
    }

    public void closeLastFragment(boolean animated) {
        closeLastFragment(animated, false);
    }

    public void closeLastFragment(boolean animated, boolean forceNoAnimation) {
        BaseFragment fragment = getLastFragment();
        if (fragment != null && fragment.closeLastFragment()) {
            return;
        }
        if (delegate != null && !delegate.needCloseLastFragment(this) || checkTransitionAnimation() || fragmentsStack.isEmpty()) {
            return;
        }
        if (parentActivity.getCurrentFocus() != null) {
            AndroidUtilities.hideKeyboard(parentActivity.getCurrentFocus());
        }
        setInnerTranslationX(0);
        boolean needAnimation = !forceNoAnimation && (inPreviewMode || transitionAnimationPreviewMode || animated && MessagesController.getGlobalMainSettings().getBoolean("view_animations", true));
        final BaseFragment currentFragment = fragmentsStack.get(fragmentsStack.size() - 1);
        BaseFragment previousFragment = null;
        if (fragmentsStack.size() > 1) {
            previousFragment = fragmentsStack.get(fragmentsStack.size() - 2);
        }

        if (previousFragment != null) {
            AndroidUtilities.setLightStatusBar(parentActivity.getWindow(), previousFragment.isLightStatusBar(), previousFragment.hasForceLightStatusBar());
            LayoutContainer temp = containerView;
            containerView = containerViewBack;
            containerViewBack = temp;

            previousFragment.setParentLayout(this);
            View fragmentView = previousFragment.fragmentView;
            if (fragmentView == null) {
                fragmentView = previousFragment.performCreateView(parentActivity);
                if (fragmentView != null && previousFragment.isSupportEdgeToEdge() && previousFragment.drawEdgeNavigationBar()) {
                    ViewCompat.setOnApplyWindowInsetsListener(fragmentView, previousFragment::onInsetsInternal);
                    containerView.invalidate();
                }
            }

            if (!inPreviewMode) {
                containerView.setVisibility(View.VISIBLE);
                ViewGroup parent = (ViewGroup) fragmentView.getParent();
                if (parent != null) {
                    previousFragment.onRemoveFromParent();
                    try {
                        parent.removeView(fragmentView);
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                }
                containerView.addView(fragmentView);
                containerView.setShouldHandleBottomInsets(previousFragment.getEdgeToEdgeSupportMode());
                containerView.setDrawNavigationBar(previousFragment.drawEdgeNavigationBar());
                FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) fragmentView.getLayoutParams();
                layoutParams.width = LayoutHelper.MATCH_PARENT;
                layoutParams.height = LayoutHelper.MATCH_PARENT;
                layoutParams.topMargin = layoutParams.bottomMargin = layoutParams.rightMargin = layoutParams.leftMargin = 0;
                fragmentView.setLayoutParams(layoutParams);
                if (previousFragment.actionBar != null && previousFragment.actionBar.shouldAddToContainer()) {
                    if (removeActionBarExtraHeight) {
                        previousFragment.actionBar.setOccupyStatusBar(false);
                    }
                    AndroidUtilities.removeFromParent(previousFragment.actionBar);
                    containerView.addView(previousFragment.actionBar);
                }
                previousFragment.setTitleOverlayTextIfActionBarAttached(titleOverlayText, titleOverlayTextId, overlayAction);
                previousFragment.attachSheets(containerView);
            }

            newFragment = previousFragment;
            oldFragment = currentFragment;
            previousFragment.onTransitionAnimationStart(true, true);
            currentFragment.onTransitionAnimationStart(false, true);
            previousFragment.onResume();
            if (themeAnimatorSet != null) {
                presentingFragmentDescriptions = previousFragment.getThemeDescriptions();
            }
            currentActionBar = previousFragment.actionBar;
            if (!previousFragment.hasOwnBackground && fragmentView.getBackground() == null) {
                ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundWhite);
            }

            if (needAnimation) {
                transitionAnimationStartTime = System.currentTimeMillis();
                transitionAnimationInProgress = true;
                layoutToIgnore = containerView;
                final BaseFragment previousFragmentFinal = previousFragment;
                currentFragment.setRemovingFromStack(true);
                onCloseAnimationEndRunnable = () -> {
                    if (previewMenu != null) {
                        ViewGroup parent = (ViewGroup) previewMenu.getParent();
                        if (parent != null) {
                            //ViewGroup grandparent = (ViewGroup) parent.getParent();
                            parent.removeView(previewMenu);
                            /*if (grandparent != null) {
                                grandparent.removeView(parent);
                            }*/
                        }
                    }
                    if (inPreviewMode || transitionAnimationPreviewMode) {
                        containerViewBack.setScaleX(1.0f);
                        containerViewBack.setScaleY(1.0f);
                        inPreviewMode = false;
                        previewMenu = null;
                        transitionAnimationPreviewMode = false;
                    } else {
                        containerViewBack.setTranslationX(0);
                        containerView.setTranslationX(0);
                    }
                    closeLastFragmentInternalRemoveOld(currentFragment);
                    currentFragment.setRemovingFromStack(false);
                    currentFragment.onTransitionAnimationEnd(false, true);
                    previousFragmentFinal.onTransitionAnimationEnd(true, true);
                    previousFragmentFinal.onBecomeFullyVisible();
                };
                AnimatorSet animation = null;
                if (!inPreviewMode && !transitionAnimationPreviewMode) {
                    animation = currentFragment.onCustomTransitionAnimation(false, () -> onAnimationEndCheck(false));
                }
                if (animation == null) {
                    if (!inPreviewMode && (containerView.isKeyboardVisible || containerViewBack.isKeyboardVisible)) {
                        waitingForKeyboardCloseRunnable = new Runnable() {
                            @Override
                            public void run() {
                                if (waitingForKeyboardCloseRunnable != this) {
                                    return;
                                }
                                waitingForKeyboardCloseRunnable = null;
                                startLayoutAnimation(false, true, false);
                            }
                        };
                        AndroidUtilities.runOnUIThread(waitingForKeyboardCloseRunnable, 200);
                    } else {
                        startLayoutAnimation(false, true, inPreviewMode || transitionAnimationPreviewMode);
                    }
                } else {
                    currentAnimation = animation;
                    if (Bulletin.getVisibleBulletin() != null && Bulletin.getVisibleBulletin().isShowing()) {
                        Bulletin.getVisibleBulletin().hide();
                    }
                }
                onFragmentStackChanged("closeLastFragment");
            } else {
                closeLastFragmentInternalRemoveOld(currentFragment);
                currentFragment.onTransitionAnimationEnd(false, true);
                previousFragment.onTransitionAnimationEnd(true, true);
                previousFragment.onBecomeFullyVisible();
            }
        } else {
            if (useAlphaAnimations && !forceNoAnimation) {
                transitionAnimationStartTime = System.currentTimeMillis();
                transitionAnimationInProgress = true;
                layoutToIgnore = containerView;

                onCloseAnimationEndRunnable = () -> {
                    removeFragmentFromStackInternal(currentFragment, false);
                    setVisibility(GONE);
                    if (backgroundView != null) {
                        backgroundView.setVisibility(GONE);
                    }
                };

                ArrayList<Animator> animators = new ArrayList<>();
                animators.add(ObjectAnimator.ofFloat(this, View.ALPHA, 1.0f, 0.0f));
                animators.add(ObjectAnimator.ofFloat(this, View.SCALE_X, 1.0f, 0.9f));
                animators.add(ObjectAnimator.ofFloat(this, View.SCALE_Y, 1.0f, 0.9f));
                if (backgroundView != null) {
                    animators.add(ObjectAnimator.ofFloat(backgroundView, View.ALPHA, 1.0f, 0.0f));
                }

                currentAnimation = new AnimatorSet();
                currentAnimation.playTogether(animators);
                currentAnimation.setInterpolator(accelerateDecelerateInterpolator);
                currentAnimation.setDuration(200);
                currentAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationStart(Animator animation) {
                        transitionAnimationStartTime = System.currentTimeMillis();
                    }

                    @Override
                    public void onAnimationEnd(Animator animation) {
                        onAnimationEndCheck(false);
                    }
                });
                currentAnimation.start();
            } else {
                removeFragmentFromStackInternal(currentFragment, false);
                setVisibility(GONE);
                if (backgroundView != null) {
                    backgroundView.setVisibility(GONE);
                }
            }
        }
        currentFragment.onFragmentClosed();
    }

    @Override
    public void bringToFront(int i) {
        if (fragmentsStack.isEmpty() || !fragmentsStack.isEmpty() && fragmentsStack.size() - 1 == i && fragmentsStack.get(i).fragmentView != null) {
            return;
        }
        for (int a = 0; a < i; a++) {
            BaseFragment previousFragment = fragmentsStack.get(a);
            if (previousFragment.actionBar != null && previousFragment.actionBar.shouldAddToContainer()) {
                ViewGroup parent = (ViewGroup) previousFragment.actionBar.getParent();
                if (parent != null) {
                    parent.removeView(previousFragment.actionBar);
                }
            }
            if (previousFragment.fragmentView != null) {
                ViewGroup parent = (ViewGroup) previousFragment.fragmentView.getParent();
                if (parent != null) {
                    previousFragment.onPause();
                    previousFragment.onRemoveFromParent();
                    parent.removeView(previousFragment.fragmentView);
                }
            }
        }
        BaseFragment previousFragment = fragmentsStack.get(i);
        previousFragment.setParentLayout(this);
        View fragmentView = previousFragment.fragmentView;
        if (fragmentView == null) {
            fragmentView = previousFragment.performCreateView(parentActivity);
            if (fragmentView != null && previousFragment.isSupportEdgeToEdge() && previousFragment.drawEdgeNavigationBar()) {
                ViewCompat.setOnApplyWindowInsetsListener(fragmentView, previousFragment::onInsetsInternal);
                containerView.invalidate();
            }
        } else {
            ViewGroup parent = (ViewGroup) fragmentView.getParent();
            if (parent != null) {
                previousFragment.onRemoveFromParent();
                parent.removeView(fragmentView);
            }
        }
        containerView.addView(fragmentView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        containerView.setShouldHandleBottomInsets(previousFragment.getEdgeToEdgeSupportMode());
        containerView.setDrawNavigationBar(previousFragment.drawEdgeNavigationBar());
        if (previousFragment.actionBar != null && previousFragment.actionBar.shouldAddToContainer()) {
            if (removeActionBarExtraHeight) {
                previousFragment.actionBar.setOccupyStatusBar(false);
            }
            AndroidUtilities.removeFromParent(previousFragment.actionBar);
            containerView.addView(previousFragment.actionBar);
        }
        previousFragment.setTitleOverlayTextIfActionBarAttached(titleOverlayText, titleOverlayTextId, overlayAction);
        previousFragment.attachSheets(containerView);
        previousFragment.onResume();
        previousFragment.onBecomeFullyVisible();
        currentActionBar = previousFragment.actionBar;
        if (!previousFragment.hasOwnBackground && fragmentView.getBackground() == null) {
            ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundWhite);
        }
    }

    public void showLastFragment() {
        if (fragmentsStack.isEmpty()) {
            return;
        }
        bringToFront(fragmentsStack.size() - 1);
    }

    private void removeFragmentFromStackInternal(BaseFragment fragment, boolean allowFinishFragment) {
        if (!fragmentsStack.contains(fragment)) {
            return;
        }
        if (allowFinishFragment && fragmentsStack.get(fragmentsStack.size() - 1) == fragment) {
            fragment.finishFragment();
        } else {
            if (fragmentsStack.get(fragmentsStack.size() - 1) == fragment && fragmentsStack.size() > 1) {
                fragment.finishFragment(false);
            } else {
                fragment.onPause();
                fragment.onFragmentDestroy();
                fragment.setParentLayout(null);
                fragmentsStack.remove(fragment);
                onFragmentStackChanged("removeFragmentFromStackInternal " + allowFinishFragment);
            }
        }
    }

    @Override
    public void removeFragmentFromStack(BaseFragment fragment, boolean immediate) {
        if (((fragmentsStack.size() > 0 && fragmentsStack.get(fragmentsStack.size() - 1) == fragment) || (fragmentsStack.size() > 1 && fragmentsStack.get(fragmentsStack.size() - 2) == fragment))) {
            onOpenAnimationEnd();
            onCloseAnimationEnd();
        }
        checkBlackScreen("removeFragmentFromStack " + immediate);
        if (useAlphaAnimations && fragmentsStack.size() == 1 && AndroidUtilities.isTablet()) {
            closeLastFragment(true);
        } else {
            if (delegate != null && fragmentsStack.size() == 1 && AndroidUtilities.isTablet()) {
                delegate.needCloseLastFragment(this);
            }
            removeFragmentFromStackInternal(fragment, fragment.allowFinishFragmentInsteadOfRemoveFromStack() && !immediate);
        }
    }

    public void removeAllFragments() {
        finishChatSwipe();
        endSlideRows();
        for (int a = 0; a < fragmentsStack.size(); a++) {
            removeFragmentFromStackInternal(fragmentsStack.get(a), false);
            a--;
        }
        if (backgroundView != null) {
            backgroundView.animate().alpha(0.0f).setDuration(180).withEndAction(() -> {
                backgroundView.setVisibility(View.GONE);
            }).start();
        }
    }

    @Keep
    public void setThemeAnimationValue(float value) {
        themeAnimationValue = value;
        applyAnimatedThemeKeys(value);
        for (int j = 0, N = themeAnimatorDescriptions.size(); j < N; j++) {
            ArrayList<ThemeDescription> descriptions = themeAnimatorDescriptions.get(j);
            int[] startColors = animateStartColors.get(j);
            int[] endColors = animateEndColors.get(j);
            int rE, gE, bE, aE, rS, gS, bS, aS, a, r, g, b;
            for (int i = 0, N2 = descriptions.size(); i < N2; i++) {
                rE = Color.red(endColors[i]);
                gE = Color.green(endColors[i]);
                bE = Color.blue(endColors[i]);
                aE = Color.alpha(endColors[i]);

                rS = Color.red(startColors[i]);
                gS = Color.green(startColors[i]);
                bS = Color.blue(startColors[i]);
                aS = Color.alpha(startColors[i]);

                a = Math.min(255, (int) (aS + (aE - aS) * value));
                r = Math.min(255, (int) (rS + (rE - rS) * value));
                g = Math.min(255, (int) (gS + (gE - gS) * value));
                b = Math.min(255, (int) (bS + (bE - bS) * value));
                int color = Color.argb(a, r, g, b);
                ThemeDescription description = descriptions.get(i);
                description.setAnimatedColor(color);
                description.setColor(color, false, false);
            }
        }
        for (int j = 0, N = themeAnimatorDelegate.size(); j < N; j++) {
            ThemeDescription.ThemeDescriptionDelegate delegate = themeAnimatorDelegate.get(j);
            if (delegate != null) {
                delegate.didSetColor();
                delegate.onAnimationProgress(value);
            }
        }
        if (presentingFragmentDescriptions != null) {
            for (int i = 0, N = presentingFragmentDescriptions.size(); i < N; i++) {
                ThemeDescription description = presentingFragmentDescriptions.get(i);
                int key = description.getCurrentKey();
                description.setColor(Theme.getColor(key, description.resourcesProvider), false, false);
            }
        }
        if (animationProgressListener != null) {
            animationProgressListener.setProgress(value);
        }
        if (delegate != null) {
            delegate.onThemeProgress(value);
        }
        // Colorable views and ThemeBind bindings in every window (this layout, sheets, dialogs, popups, overlays)
        ThemeBind.updateAllForFrame(value, this);
        notifyFragmentsThemeColorsChanged();
    }

    public void notifyFragmentsThemeColorsChanged() {
        for (int i = 0; i < fragmentsStack.size(); ++i) {
            if (fragmentsStack.get(i).getFragmentView() == null) {
                continue; // views not created (or cleared): nothing to recolor
            }
            try {
                fragmentsStack.get(i).onThemeColorsChanged();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    @Keep
    @Override
    public float getThemeAnimationValue() {
        return themeAnimationValue;
    }

    private void addStartDescriptions(ArrayList<ThemeDescription> descriptions) {
        if (descriptions == null) {
            return;
        }
        themeAnimatorDescriptions.add(descriptions);
        int[] startColors = new int[descriptions.size()];
        animateStartColors.add(startColors);
        for (int a = 0, N = descriptions.size(); a < N; a++) {
            ThemeDescription description = descriptions.get(a);
            startColors[a] = description.getSetColor();
            ThemeDescription.ThemeDescriptionDelegate delegate = description.setDelegateDisabled();
            if (delegate != null && !themeAnimatorDelegate.contains(delegate)) {
                themeAnimatorDelegate.add(delegate);
            }
        }
    }

    private void addEndDescriptions(ArrayList<ThemeDescription> descriptions) {
        if (descriptions == null) {
            return;
        }
        int[] endColors = new int[descriptions.size()];
        animateEndColors.add(endColors);
        for (int a = 0, N = descriptions.size(); a < N; a++) {
            endColors[a] = descriptions.get(a).getSetColor();
        }
    }

    @Override
    public void animateThemedValues(ThemeAnimationSettings settings, Runnable onDone) {
        if (transitionAnimationInProgress || startedTracking) {
            animateThemeAfterAnimation = true;
            animateSetThemeAfterAnimation = settings.theme;
            animateSetThemeNightAfterAnimation = settings.nightTheme;
            animateSetThemeAccentIdAfterAnimation = settings.accentId;
            animateSetThemeAfterAnimationApply = settings.applyTrulyTheme;
            if (onDone != null) {
                onDone.run();
            }
            return;
        }
        if (themeAnimatorSet != null) {
            themeAnimatorSet.cancel();
            themeAnimatorSet = null;
        }
        final int fragmentCount = settings.onlyTopFragment ? 1 : fragmentsStack.size();
        Runnable next = () -> {
            boolean startAnimation = false;
            for (int i = 0; i < fragmentCount; i++) {
                BaseFragment fragment;
                if (i == 0) {
                    fragment = getLastFragment();
                } else {
                    if (!inPreviewMode && !transitionAnimationPreviewMode || fragmentsStack.size() <= 1) {
                        continue;
                    }
                    fragment = fragmentsStack.get(fragmentsStack.size() - 2);
                }
                if (fragment != null) {
                    startAnimation = true;
                    if (settings.resourcesProvider != null) {
                        if (messageDrawableOutStart == null) {
                            messageDrawableOutStart = new MessageDrawable(MessageDrawable.TYPE_TEXT, true, false, startColorsProvider);
                            messageDrawableOutStart.isCrossfadeBackground = true;
                            messageDrawableOutMediaStart = new MessageDrawable(MessageDrawable.TYPE_MEDIA, true, false, startColorsProvider);
                            messageDrawableOutMediaStart.isCrossfadeBackground = true;
                        }
                        startColorsProvider.saveColors(settings.resourcesProvider);
                    }
                    ArrayList<ThemeDescription> descriptions = fragment.getThemeDescriptions();
                    addStartDescriptions(descriptions);
                    if (fragment.visibleDialog instanceof BottomSheet) {
                        BottomSheet sheet = (BottomSheet) fragment.visibleDialog;
                        addStartDescriptions(sheet.getThemeDescriptions());
                    } else if (fragment.visibleDialog instanceof AttachSheetDialog) {
                        addStartDescriptions(((AttachSheetDialog) fragment.visibleDialog).getThemeDescriptions());
                    } else if (fragment.visibleDialog instanceof AlertDialog) {
                        AlertDialog dialog = (AlertDialog) fragment.visibleDialog;
                        addStartDescriptions(dialog.getThemeDescriptions());
                    }
                    if (i == 0) {
                        if (settings.afterStartDescriptionsAddedRunnable != null) {
                            if (settings.resourcesProvider != null) {
                                snapshotThemeKeysStart(settings.resourcesProvider);
                            }
                            settings.afterStartDescriptionsAddedRunnable.run();
                        }
                        // global theme: start snapshot was taken before Theme.applyTheme (see below)
                        snapshotThemeKeysEnd(settings.resourcesProvider);
                    }
                    addEndDescriptions(descriptions);
                    if (fragment.visibleDialog instanceof BottomSheet) {
                        addEndDescriptions(((BottomSheet) fragment.visibleDialog).getThemeDescriptions());
                    } else if (fragment.visibleDialog instanceof AttachSheetDialog) {
                        addEndDescriptions(((AttachSheetDialog) fragment.visibleDialog).getThemeDescriptions());
                    } else if (fragment.visibleDialog instanceof AlertDialog) {
                        addEndDescriptions(((AlertDialog) fragment.visibleDialog).getThemeDescriptions());
                    }
                }
            }
            if (startAnimation) {
                if (!settings.onlyTopFragment) {
                    int count = fragmentsStack.size() - (inPreviewMode || transitionAnimationPreviewMode ? 2 : 1);
                    for (int a = 0; a < count; a++) {
                        BaseFragment fragment = fragmentsStack.get(a);
                        fragment.clearViews();
                        fragment.setParentLayout(this);
                    }
                }
                if (settings.instant) {
                    setThemeAnimationValue(1.0f);
                    themeAnimatorDescriptions.clear();
                    animateStartColors.clear();
                    animateEndColors.clear();
                    themeAnimatorDelegate.clear();
                    clearAnimatedThemeKeys();
                    presentingFragmentDescriptions = null;
                    animationProgressListener = null;
                    if (settings.afterAnimationRunnable != null) {
                        settings.afterAnimationRunnable.run();
                    }
                    if (onDone != null) {
                        onDone.run();
                    }
                    return;
                }
                Theme.setAnimatingColor(true);
                setThemeAnimationValue(0f);
                if (settings.beforeAnimationRunnable != null) {
                    settings.beforeAnimationRunnable.run();
                }
                animationProgressListener = settings.animationProgress;
                if (animationProgressListener != null) {
                    animationProgressListener.setProgress(0);
                }
                notificationsLocker.lock();
                themeAnimatorSet = new AnimatorSet();
                themeAnimatorSet.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        notificationsLocker.unlock();
                        if (animation.equals(themeAnimatorSet)) {
                            themeAnimatorDescriptions.clear();
                            animateStartColors.clear();
                            animateEndColors.clear();
                            themeAnimatorDelegate.clear();
                            clearAnimatedThemeKeys();
                    clearAnimatedThemeKeys();
                            Theme.setAnimatingColor(false);
                            presentingFragmentDescriptions = null;
                            animationProgressListener = null;
                            themeAnimatorSet = null;
                            if (settings.afterAnimationRunnable != null) {
                                settings.afterAnimationRunnable.run();
                            }
                        }
                    }

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        if (animation.equals(themeAnimatorSet)) {
                            themeAnimatorDescriptions.clear();
                            animateStartColors.clear();
                            animateEndColors.clear();
                            themeAnimatorDelegate.clear();
                            clearAnimatedThemeKeys();
                    clearAnimatedThemeKeys();
                            Theme.setAnimatingColor(false);
                            presentingFragmentDescriptions = null;
                            animationProgressListener = null;
                            themeAnimatorSet = null;
                            if (settings.afterAnimationRunnable != null) {
                                settings.afterAnimationRunnable.run();
                            }
                        }
                    }
                });
                themeAnimatorSet.playTogether(ObjectAnimator.ofFloat(this, "themeAnimationValue", 0.0f, 1.0f));
                themeAnimatorSet.setDuration(settings.duration);
                themeAnimatorSet.start();
            }
            if (onDone != null) {
                onDone.run();
            }
        };
        if (fragmentCount >= 1 && settings.applyTheme && settings.applyTrulyTheme) {
            if (settings.resourcesProvider == null) {
                snapshotThemeKeysStart(null);
            }
            if (settings.accentId != -1 && settings.theme != null) {
                settings.theme.setCurrentAccentId(settings.accentId);
                Theme.saveThemeAccents(settings.theme, true, false, true, false);
            }
            if (onDone == null) {
                Theme.applyTheme(settings.theme, settings.nightTheme);
                next.run();
            } else {
                Theme.applyThemeInBackground(settings.theme, settings.nightTheme, () -> AndroidUtilities.runOnUIThread(next));
            }
        } else {
            next.run();
        }
    }

    @Override
    public void rebuildLogout() {
        containerView.removeAllViews();
        containerViewBack.removeAllViews();
        currentActionBar = null;
        newFragment = null;
        oldFragment = null;
    }

    @Override
    public void rebuildAllFragmentViews(boolean last, boolean showLastAfter) {
        if (transitionAnimationInProgress || startedTracking) {
            rebuildAfterAnimation = true;
            rebuildLastAfterAnimation = last;
            showLastAfterAnimation = showLastAfter;
            return;
        }
        int size = fragmentsStack.size();
        if (!last) {
            size--;
        }
        if (inPreviewMode) {
            size--;
        }
        for (int a = 0; a < size; a++) {
            fragmentsStack.get(a).clearViews();
            fragmentsStack.get(a).setParentLayout(this);
        }
        if (delegate != null) {
            delegate.onRebuildAllFragments(this, last);
        }
        if (showLastAfter) {
            showLastFragment();
        }
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU && !checkTransitionAnimation() && !startedTracking && currentActionBar != null) {
            currentActionBar.onMenuButtonPressed();
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onActionModeStarted(Object mode) {
        if (currentActionBar != null) {
            currentActionBar.setVisibility(GONE);
        }
        inActionMode = true;
    }

    @Override
    public void onActionModeFinished(Object mode) {
        if (currentActionBar != null) {
            currentActionBar.setVisibility(VISIBLE);
        }
        inActionMode = false;
    }

    private void onCloseAnimationEnd() {
        if (transitionAnimationInProgress && onCloseAnimationEndRunnable != null) {
            endSlideRows();
            if (currentAnimation != null) {
                AnimatorSet animatorSet = currentAnimation;
                currentAnimation = null;
                animatorSet.cancel();
            }
            transitionAnimationInProgress = false;
            layoutToIgnore = null;
            transitionAnimationPreviewMode = false;
            transitionAnimationStartTime = 0;
            newFragment = null;
            oldFragment = null;
            Runnable endRunnable = onCloseAnimationEndRunnable;
            onCloseAnimationEndRunnable = null;
            if (endRunnable != null) {
                endRunnable.run();
            }
            checkNeedRebuild();
            checkNeedRebuild();
        }
    }

    private void checkNeedRebuild() {
        if (rebuildAfterAnimation) {
            rebuildAllFragmentViews(rebuildLastAfterAnimation, showLastAfterAnimation);
            rebuildAfterAnimation = false;
        } else if (animateThemeAfterAnimation) {
            ThemeAnimationSettings settings = new ThemeAnimationSettings(animateSetThemeAfterAnimation, animateSetThemeAccentIdAfterAnimation, animateSetThemeNightAfterAnimation, true);
            if (!animateSetThemeAfterAnimationApply) {
                settings.applyTheme = settings.applyTrulyTheme = animateSetThemeAfterAnimationApply;
            }
            animateThemedValues(settings, null);
            animateSetThemeAfterAnimation = null;
            animateThemeAfterAnimation = false;
        }
    }

    private void onOpenAnimationEnd() {
        if (transitionAnimationInProgress && onOpenAnimationEndRunnable != null) {
            endSlideRows();
            transitionAnimationInProgress = false;
            layoutToIgnore = null;
            transitionAnimationPreviewMode = false;
            transitionAnimationStartTime = 0;
            newFragment = null;
            oldFragment = null;
            Runnable endRunnable = onOpenAnimationEndRunnable;
            onOpenAnimationEndRunnable = null;
            endRunnable.run();
            checkNeedRebuild();
        }
    }

    @Override
    public void startActivityForResult(final Intent intent, final int requestCode) {
        if (parentActivity == null) {
            return;
        }
        if (transitionAnimationInProgress) {
            if (currentAnimation != null) {
                currentAnimation.cancel();
                currentAnimation = null;
            }
            if (onCloseAnimationEndRunnable != null) {
                onCloseAnimationEnd();
            } else if (onOpenAnimationEndRunnable != null) {
                onOpenAnimationEnd();
            }
            containerView.invalidate();
        }
        if (intent != null) {
            parentActivity.startActivityForResult(intent, requestCode);
        }
    }

    @Override
    public MessageDrawable getMessageDrawableOutStart() {
        return messageDrawableOutStart;
    }

    @Override
    public MessageDrawable getMessageDrawableOutMediaStart() {
        return messageDrawableOutMediaStart;
    }

    @Override
    public List<BackButtonMenu.PulledDialog> getPulledDialogs() {
        return pulledDialogs;
    }

    @Override
    public void setPulledDialogs(List<BackButtonMenu.PulledDialog> pulledDialogs) {
        this.pulledDialogs = pulledDialogs;
    }

    @Override
    public void setUseAlphaAnimations(boolean value) {
        useAlphaAnimations = value;
    }

    @Override
    public void setBackgroundView(View view) {
        backgroundView = view;
    }

    @Override
    public void setDrawerLayoutContainer(DrawerLayoutContainer layout) {
        drawerLayoutContainer = layout;
    }

    public DrawerLayoutContainer getDrawerLayoutContainer() {
        return drawerLayoutContainer;
    }

    public void setFragmentPreviewWindow(FragmentPreviewWindow window) {
        fragmentPreviewWindow = window;
    }

    public void setRemoveActionBarExtraHeight(boolean value) {
        removeActionBarExtraHeight = value;
    }

    @Override
    public void setTitleOverlayText(String title, int titleId, Runnable action) {
        titleOverlayText = title;
        titleOverlayTextId = titleId;
        overlayAction = action;
        for (int a = 0; a < fragmentsStack.size(); a++) {
            BaseFragment fragment = fragmentsStack.get(a);
            fragment.setTitleOverlayText(titleOverlayText, titleOverlayTextId, action);
        }
    }

    @Override
    public boolean extendActionMode(Menu menu) {
        return !fragmentsStack.isEmpty() && fragmentsStack.get(fragmentsStack.size() - 1).extendActionMode(menu);
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    @Override
    public void setFragmentPanTranslationOffset(int offset) {
        if (containerView != null) {
            containerView.setFragmentPanTranslationOffset(offset);
        }
    }

    @Override
    public FrameLayout getOverlayContainerView() {
        return this;
    }

    @Override
    public List<FloatingDebugController.DebugItem> onGetDebugItems() {
        BaseFragment fragment = getLastFragment();
        if (fragment != null) {
            List<FloatingDebugController.DebugItem> items = new ArrayList<>();
            if (fragment instanceof FloatingDebugProvider) {
                items.addAll(((FloatingDebugProvider) fragment).onGetDebugItems());
            }
            observeDebugItemsFromView(items, fragment.getFragmentView());
            return items;
        }
        return Collections.emptyList();
    }

    private void observeDebugItemsFromView(List<FloatingDebugController.DebugItem> items, View v) {
        if (v instanceof FloatingDebugProvider) {
            items.addAll(((FloatingDebugProvider) v).onGetDebugItems());
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                observeDebugItemsFromView(items, vg.getChildAt(i));
            }
        }
    }

    public static View findScrollingChild(ViewGroup parent, float x, float y) {
        int n = parent.getChildCount();
        for (int i = 0; i < n; i++) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            child.getHitRect(AndroidUtilities.rectTmp2);
            if (AndroidUtilities.rectTmp2.contains((int) x, (int) y)) {
                if (child.canScrollHorizontally(-1)) {
                    return child;
                } else if (child instanceof ViewGroup) {
                    View v = findScrollingChild((ViewGroup) child, x - AndroidUtilities.rectTmp2.left, y - AndroidUtilities.rectTmp2.top);
                    if (v != null) {
                        return v;
                    }
                }
            }
        }
        return null;
    }


    ArrayList<String> lastActions = new ArrayList<>();
    Runnable debugBlackScreenRunnable = () -> {
        if (attached && getLastFragment() != null && containerView.getChildCount() == 0) {
            if (BuildVars.DEBUG_VERSION) {
                FileLog.e(new RuntimeException(TextUtils.join(", ", lastActions)));
            }
            rebuildAllFragmentViews(true, true);
        }
    };

    public void checkBlackScreen(String action) {
//        if (!BuildVars.DEBUG_VERSION) {
//            return;
//        }
        if (BuildVars.DEBUG_VERSION) {
            lastActions.add(0, action + " " + fragmentsStack.size());
            if (lastActions.size() > 20) {
                ArrayList<String> actions = new ArrayList<>();
                for (int i = 0; i < 10; i++) {
                    actions.add(lastActions.get(i));
                }
                lastActions = actions;
            }
        }
        AndroidUtilities.cancelRunOnUIThread(debugBlackScreenRunnable);
        AndroidUtilities.runOnUIThread(debugBlackScreenRunnable, 500);
    }
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
    }

    @Override
    protected void onDetachedFromWindow() {
        finishChatSwipe();
        endSlideRows();
        pageSnow.attach(null);
        super.onDetachedFromWindow();
        attached = false;
        if (Build.VERSION.SDK_INT >= 31 && navigationHeaderButtons != null) navigationHeaderButtons.release();
    }

    public int measureKeyboardHeight() {
        View rootView = getRootView();
        getWindowVisibleDisplayFrame(rect);
        if (rect.bottom == 0 && rect.top == 0) {
            return 0;
        }
        int usableViewHeight = rootView.getHeight() - (rect.top != 0 ? AndroidUtilities.statusBarHeight : 0) - AndroidUtilities.getViewInset(rootView);
        return Math.max(0, usableViewHeight - (rect.bottom - rect.top));
    }

    private boolean tabsEvents;
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ProfileTouchTrace.active() && getLastFragment() instanceof ProfileActivity) {
            ProfileTouchTrace.begin(ev);
            ProfileTouchTrace.stage(ev, "nav");
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && (animationInProgress || transitionAnimationInProgress)) {
                ProfileTouchTrace.mark("transition");
            }
        }
        final boolean tabs = ev.getY() > getHeight() - getBottomTabsHeight(true) - systemAndDisplayInsets.bottom;

        BaseFragment.AttachedSheet lastSheet = null;
        if (lastSheet == null && sheetFragment != null && sheetFragment.getLastSheet() != null) {
            lastSheet = sheetFragment.getLastSheet();
            if (!lastSheet.attachedToParent() || lastSheet.getWindowView() == null) lastSheet = null;
        }
        if (lastSheet == null && getLastFragment() != null && getLastFragment().getLastSheet() != null) {
            lastSheet = getLastFragment().getLastSheet();
            if (!lastSheet.attachedToParent() || lastSheet.getWindowView() == null) lastSheet = null;
        }
        if (lastSheet != null) {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                tabsEvents = tabs;
            }
            if (!tabsEvents) {
                if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                    tabsEvents = false;
                }
                return lastSheet.getWindowView().dispatchTouchEvent(ev);
            }
        }
        if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
            tabsEvents = false;
        }
        if (Build.VERSION.SDK_INT >= 31 && navigationHeaderButtons != null
                && navigationHeaderButtons.dispatchTouchEvent(ev, animationInProgress || transitionAnimationInProgress
                || m3PredictiveActive || predictiveBackInProgress || inPreviewMode || transitionAnimationPreviewMode)) return true;
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void setWindow(Window window) {
        this.window = window;
    }

    @Override
    public Window getWindow() {
        if (window != null) {
            return window;
        }
        if (getParentActivity() != null) {
            return getParentActivity().getWindow();
        }
        return null;
    }

    @Override
    public BottomSheetTabs getBottomSheetTabs() {
        return bottomSheetTabs;
    }

    private int currentNavigationBarColor;

    @Override
    public void setNavigationBarColor(int color) {
        if (currentNavigationBarColor != color) {
            currentNavigationBarColor = color;
            invalidate();
        }

        if (drawerLayoutContainer != null) {
            drawerLayoutContainer.setInternalNavigationBarColor(color);
        }
        if (bottomSheetTabs != null) {
            bottomSheetTabs.setNavigationBarColor(color, !(startedTracking || animationInProgress));
        }
    }

    public void relayout() {
        requestLayout();
        containerView.requestLayout();
        containerViewBack.requestLayout();
        sheetContainer.requestLayout();
    }

    @Override
    public int getBottomTabsHeight(boolean animated) {
        if (main && bottomSheetTabs != null)
            return bottomSheetTabs.getHeight(animated);
        return 0;
    }



    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        super.addView(child, index, params);
        if (lastWindowInsetsCompat != null) {
            dispatchApplyWindowInsetsInternal(child, lastWindowInsetsCompat);
        }
        // if (bottomSheetTabs != null && indexOfChild(bottomSheetTabs) < getChildCount() - 1) {
        //    bottomSheetTabs.bringToFront();
        // }
    }

    private @Nullable WindowInsetsCompat lastWindowInsetsCompat;
    private Insets systemAndDisplayInsets = Insets.NONE;
    private Insets systemAndDisplayAndImeInsets = Insets.NONE;

    private void dispatchApplyWindowInsetsInternal(View child, WindowInsetsCompat insets) {
        if (isLayersLayout) {
            if (child instanceof LayoutContainer && ((LayoutContainer) child).isSupportEdgeToEdge) {
                final int imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
                final View parent = getParent() instanceof View ? (View) getParent() : null;
                final int bottomGap = parent != null ? Math.max(0, parent.getHeight() - getBottom()) : 0;
                final int imeOverlap = Math.max(0, imeBottom - bottomGap);
                final WindowInsetsCompat layersInsets = new WindowInsetsCompat.Builder(WindowInsetsCompat.CONSUMED)
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imeOverlap))
                    .build();
                ViewCompat.dispatchApplyWindowInsets(child, layersInsets);
            } else {
                ViewCompat.dispatchApplyWindowInsets(child, WindowInsetsCompat.CONSUMED);
            }
            return;
        }

        final boolean isRightLayout = isRightLayout();
        final boolean isLeftLayout = !isLayersLayout() && !isRightLayout && getParent() instanceof RelativeLayout;

        final Insets systemInsets = systemAndDisplayInsets;
        final Insets systemWithImeInsets = systemAndDisplayAndImeInsets;

        if (child instanceof BottomSheetTabs) {
            AndroidUtilities.setViewLayoutMargins(child,
                isRightLayout ? 0 : systemInsets.left, 0,
                isLeftLayout ? 0 : systemInsets.right,
                systemInsets.bottom);
            return;
        }

        if (child instanceof LayoutContainer) {
            final MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            final LayoutContainer layoutContainer = (LayoutContainer) child;

            final int tabsHeight = getBottomTabsHeight(false);
            final int tabsInset = tabsHeight > 0 ? systemInsets.bottom + tabsHeight : 0;

            final boolean isFullSupportEdgeToEdge = layoutContainer.edgeToEdgeSupportMode == EdgeToEdgeSupportMode.FULL;

            final int paddingLeft = isFullSupportEdgeToEdge || isRightLayout ? 0 : systemWithImeInsets.left;
            final int paddingRight = isFullSupportEdgeToEdge || isLeftLayout ? 0 : systemWithImeInsets.right;
            final int paddingBottom;
            final int consumedLeft = !isFullSupportEdgeToEdge || isRightLayout ? systemWithImeInsets.left : 0;
            final int consumedRight = !isFullSupportEdgeToEdge || isLeftLayout ? systemWithImeInsets.right : 0;
            final int consumedBottom;

            if (layoutContainer.edgeToEdgeSupportMode == EdgeToEdgeSupportMode.NONE) {
                paddingBottom = Math.max(tabsInset, systemWithImeInsets.bottom);
                consumedBottom = paddingBottom;

                ViewCompat.dispatchApplyWindowInsets(child, WindowInsetsCompat.CONSUMED);
            } else {
                paddingBottom = tabsInset;
                consumedBottom = tabsInset;

                final WindowInsetsCompat consumed = insets.inset(consumedLeft, 0, consumedRight, consumedBottom);
                ViewCompat.dispatchApplyWindowInsets(child, consumed);
            }
            child.setPadding(paddingLeft, 0, paddingRight, paddingBottom);
        }
    }

    @NonNull
    private WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);
        final Insets systemAndImeInsets = AndroidUtilities.getDefaultWindowInsets(insets, true);

        this.systemAndDisplayInsets = systemInsets;
        this.systemAndDisplayAndImeInsets = systemAndImeInsets;
        this.lastWindowInsetsCompat = insets;

        for (int a = 0, N = getChildCount(); a < N; a++) {
            final View child = getChildAt(a);
            dispatchApplyWindowInsetsInternal(child, insets);
        }

        return WindowInsetsCompat.CONSUMED;
    }
}
