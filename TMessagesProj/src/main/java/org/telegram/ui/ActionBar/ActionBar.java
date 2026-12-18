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
import static org.telegram.messenger.AndroidUtilities.find;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.getString;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.VectorDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.TextPaint;
import android.text.TextUtils;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.transition.TransitionValues;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.Adapters.FiltersView;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.ChatAvatarContainer;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EllipsizeSpanAnimator;
import org.telegram.ui.Components.FireworksEffect;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LiquidTouchEffect;
import org.telegram.ui.Components.LiquidTouchDispatcher;
import org.telegram.ui.Components.LiquidPressAnimationSuppressor;
import org.telegram.ui.Components.SectionsScrollView;
import org.telegram.ui.Components.SizeNotifierFrameLayout;
import org.telegram.ui.Components.SnowflakesEffect;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.source.GlassSourceCrossfade;
import org.telegram.ui.MainTabsLayout;

import java.util.ArrayList;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import me.vkryl.android.animator.ReplaceAnimator;
import java.util.HashSet;

public class ActionBar extends FrameLayout implements FactorAnimator.Target, Theme.Colorable, LiquidTouchDispatcher.Target, MenuOverlayHost {

    public static class ActionBarMenuOnItemClick {
        public void onItemClick(int id) {

        }

        public boolean canOpenMenu() {
            return true;
        }
    }

    private BlurredBackgroundDrawable glassDrawable;
    private BlurredBackgroundDrawable glassDrawableBack;
    private BlurredBackgroundDrawable glassDrawableMenu;
    public boolean nonIsland;
    public boolean materialChatHeader;
    private BlurredBackgroundDrawable materialChatCorners;
    private final android.graphics.Path materialChatCornerPath = new android.graphics.Path();

    public void drawMaterialChatCorners(Canvas canvas, float top) {
        if (!materialChatHeader || materialChatCorners == null || getAlpha() == 0f) return;
        float radius = dp(28);
        float width = getWidth();
        materialChatCornerPath.rewind();
        materialChatCornerPath.moveTo(0, top);
        materialChatCornerPath.lineTo(radius, top);
        materialChatCornerPath.quadTo(0, top, 0, top + radius);
        materialChatCornerPath.close();
        materialChatCornerPath.moveTo(width, top);
        materialChatCornerPath.lineTo(width - radius, top);
        materialChatCornerPath.quadTo(width, top, width, top + radius);
        materialChatCornerPath.close();
        int save = canvas.save();
        canvas.clipPath(materialChatCornerPath);
        materialChatCorners.setBounds(0, (int) top, getWidth(), (int) Math.ceil(top + radius));
        materialChatCorners.setAlpha(Math.round(255 * getAlpha()));
        materialChatCorners.draw(canvas);
        canvas.restoreToCount(save);
    }
    public boolean m3ChatHeader;
    public boolean centerChatHeader;
    public boolean textOnlyPill;
    public boolean avatarRightBigger;
    private INavigationLayout.BackButtonState backButtonState = INavigationLayout.BackButtonState.BACK;
    public ImageView backButtonImageView;
    private BackupImageView avatarSearchImageView;
    private Drawable backButtonDrawable;
    private final SimpleTextView[] titleTextView = new SimpleTextView[2];
    private SimpleTextView subtitleTextView;
    private SimpleTextView additionalSubtitleTextView;
    private View actionModeTop;
    private int actionModeColor;
    private int actionBarColor;
    private boolean isMenuOffsetSuppressed;
    public ActionBarMenu menu;
    private ActionBarMenu actionMode;
    private String actionModeTag;
    private boolean ignoreLayoutRequest;
    protected boolean occupyStatusBar = true;
    protected boolean actionModeVisible;
    private boolean addToContainer = true;
    private boolean clipContent;
    private boolean interceptTouches = true;
    private boolean forceSkipTouches;
    private int extraHeight;
    private AnimatorSet actionModeAnimation;
    private View actionModeExtraView;
    private View actionModeTranslationView;
    private View actionModeShowingView;
    private View[] actionModeHidingViews;

    private boolean supportsHolidayImage;
    private SnowflakesEffect snowflakesEffect;
    private FireworksEffect fireworksEffect;
    private Paint.FontMetricsInt fontMetricsInt;
    private Rect rect;

    private int titleRightMargin;

    private boolean allowOverlayTitle;
    private CharSequence lastTitle;
    private Drawable lastRightDrawable;
    private OnClickListener rightDrawableOnClickListener;
    private CharSequence lastOverlayTitle;
    private Object[] overlayTitleToSet = new Object[3];
    private Runnable lastRunnable;
    private boolean titleOverlayShown;
    private Runnable titleActionRunnable;
    private boolean castShadows = true;
    private int shadowAlpha = 0xFF;

    public boolean menuOccupyBack;
    protected boolean isSearchFieldVisible;
    public float searchFieldVisibleAlpha;
    public int itemsBackgroundColor;
    protected int itemsActionModeBackgroundColor;
    protected int itemsColor;
    protected int itemsActionModeColor;
    private boolean isBackOverlayVisible;
    protected BaseFragment parentFragment;
    public ActionBarMenuOnItemClick actionBarMenuOnItemClick;
    private int titleColorToSet = 0;
    private boolean overlayTitleAnimation;
    private boolean titleAnimationRunning;
    private boolean fromBottom;
    private boolean centerScale;
    private CharSequence subtitle;
    private boolean drawBackButton;
    private boolean attached;
    private boolean resumed;
    private boolean attachState;
    private FrameLayout titlesContainer;
    private boolean useContainerForTitles;
    private boolean centerTitleAndGlass;
    private boolean drawSectionsBackground;

    private View.OnTouchListener interceptTouchEventListener;
    private final Theme.ResourcesProvider resourcesProvider;

    SizeNotifierFrameLayout contentView;
    boolean blurredBackground;
    public Paint blurScrimPaint = new Paint();
    Rect rectTmp = new Rect();

    EllipsizeSpanAnimator ellipsizeSpanAnimator = new EllipsizeSpanAnimator(this);

    public ActionBar(Context context) {
        this(context, null);
    }

    public ActionBar(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setOnClickListener(v -> {
            if (isSearchFieldVisible()) {
                return;
            }
            if (titleActionRunnable != null) {
                titleActionRunnable.run();
            }
        });
    }

    private boolean glassMode;
    private boolean glassOnlyBack;

    private ChatAvatarContainer chatAvatarContainer;
    public boolean doNotDrawCenterGlass;

    public void setGlassOnlyBack() {
        glassOnlyBack = true;
    }

    // Plain circle behind the back button (settings "fade in other
    // activities"). No blur, no outline: same white as settings rows and
    // switch thumbs (key_windowBackgroundWhite), arrow shifted into center.
    private boolean materialActivityHeader;
    private boolean externalHeaderFade;
    private boolean externalHeaderTitleVisible = true;

    public void setExternalHeaderTitleVisible(boolean visible) {
        if (externalHeaderTitleVisible == visible) return;
        externalHeaderTitleVisible = visible;
        invalidate();
    }

    private boolean isExternalHeaderTitleChild(View child) {
        return child != null && (child == titlesContainer || child == titleTextView[0]
                || child == titleTextView[1] || child == subtitleTextView || child == additionalSubtitleTextView);
    }

    public void setExternalHeaderFade(boolean enabled) {
        if (externalHeaderFade == enabled) return;
        externalHeaderFade = enabled;
        invalidate();
    }
    private Drawable materialSavedBackground;
    private int materialHeaderFontGeneration = -1;

    public void setMaterialActivityHeader(boolean enabled) {
        int generation = zxc.iconic.xenon.helpers.ClientFonts.generation();
        if (materialActivityHeader == enabled && (!enabled || materialHeaderFontGeneration == generation)) return;
        boolean changed = materialActivityHeader != enabled;
        materialHeaderFontGeneration = generation;
        materialActivityHeader = enabled;
        if (changed) {
            if (enabled) {
                materialSavedBackground = getBackground();
                setBackground(null);
            } else setBackground(materialSavedBackground);
        }
        setPlainBackCircle(enabled);
        if (menu != null) menu.setGlassMode(!enabled && glassMode && !nonIsland);
        for (SimpleTextView title : titleTextView) {
            if (title != null) title.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.getActivityHeaderTypeface(enabled));
        }
        requestLayout();
        invalidate();
    }

    private boolean plainBackCircle;
    private org.telegram.ui.Components.FadeHeaderButtonGlass fadeButtonGlass;
    public boolean ownsDialogsSelection() {
        return parentFragment instanceof org.telegram.ui.DialogsActivity && actionMode != null && isActionModeShowed();
    }

    private boolean navigationButtonsOwned;
    private boolean drawingNavigationButton;

    public void setNavigationButtonsOwned(boolean owned) {
        if (navigationButtonsOwned == owned) return;
        navigationButtonsOwned = owned;
        invalidate();
        if (liquidAvatar != null) liquidAvatar.invalidate();
        if (menu != null) {
            menu.invalidate();
            menu.requestLayout();
        }
    }

    public boolean areNavigationButtonsOwned() { return navigationButtonsOwned; }

    public boolean isChatHeader() {
        return parentFragment instanceof org.telegram.ui.ChatActivity
                || parentFragment instanceof org.telegram.ui.ChannelAdminLogActivity;
    }

    private boolean chatSidebarOpen;

    public void setChatSidebarOpen(boolean open) {
        if (chatSidebarOpen == open) return;
        chatSidebarOpen = open;
        invalidate();
    }

    public boolean isChatSidebarOpen() {
        return chatSidebarOpen;
    }

    @Override
    public void setTranslationX(float translationX) {
        if (getTranslationX() == translationX) return;
        super.setTranslationX(translationX);
        if (Build.VERSION.SDK_INT >= 31) {
            org.telegram.ui.Components.NavigationHeaderButtons.invalidateBarPosition(this);
        }
    }

    public void setDialogsNavigationTitleAlpha(float alpha) {
        if (parentFragment instanceof org.telegram.ui.DialogsActivity) {
            ((org.telegram.ui.DialogsActivity) parentFragment).setNavigationTitleAlpha(alpha);
        }
    }

    public boolean hasChatNavigationSurface(boolean leading) {
        return !nonIsland && (leading || !doNotDrawGlassMenu && !glassOnlyBack);
    }

    public boolean isChatNavigationAvatar(View action) {
        return liquidAvatar != null && liquidAvatar.getParent() == this && liquidAvatar.isRightAvatarPopupAnchor(action)
                && action instanceof ActionBarMenuItem && ((ActionBarMenuItem) action).getIconView() != null
                && ((ActionBarMenuItem) action).getIconView().getVisibility() == INVISIBLE;
    }

    public boolean ownsChatNavigationAvatar(View action) {
        return navigationButtonsOwned && action != null && action.isShown()
                && action.getWidth() > 0 && action.getAlpha() > 0f && isChatNavigationAvatar(action);
    }

    /** The right-hand avatar is painted over the menu action; use its actual button as the popup origin. */
    public View getChatNavigationPopupAnchor(View action) {
        if (liquidAvatar == null || !liquidAvatar.isRightAvatarPopupAnchor(action)) return action;
        liquidAvatar.prepareAvatarPopupAnchor();
        return liquidAvatar.getAvatarImageView();
    }

    private boolean isChatNavigationTitleChild(View child) {
        return child == liquidAvatar || externalHeaderTitleVisible && isExternalHeaderTitleChild(child)
                || child == additionalSubTitleOverlayContainer;
    }

    private boolean ownsChatNavigationTitle() {
        return navigationButtonsOwned && isChatHeader();
    }

    public void getChatNavigationTitleBounds(RectF bounds) {
        prepareLiquidGlassSurfaces();
        bounds.set(liquidGlassLeft, liquidGlassTop, liquidGlassRight, liquidGlassBottom);
    }

    public BlurredBackgroundDrawable createChatNavigationTitleSurface(BlurredBackgroundDrawableViewFactory factory) {
        if (glassDrawable == null || nonIsland) return null;
        BlurredBackgroundDrawable surface = factory.create(null, glassDrawable.getColorProvider())
                .setRadius(dp(23)).setPadding(dp(6));
        if (Build.VERSION.SDK_INT >= 33) {
            surface.setLiquidGlassEffectAllowed();
        }
        return surface;
    }

    public void drawChatNavigationTitleSurface(Canvas canvas, BlurredBackgroundDrawable surface, RectF bounds,
                                               float scaleX, float scaleY, float translationX, float translationY) {
        if (nonIsland) return;
        if (surface == null) {
            drawTitleSurface(canvas);
            return;
        }
        final int radius = dp(23);
        surface.setBounds((int) bounds.left, (int) bounds.top, (int) bounds.right, (int) bounds.bottom);
        surface.setRadius(radius);
        surface.updateColors();
        drawTitleSurface(canvas, surface, scaleX, scaleY, translationX, translationY);
    }

    public void getChatNavigationForegroundBounds(RectF bounds, RectF childBounds) {
        bounds.setEmpty();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!isChatNavigationTitleChild(child) || child.getVisibility() != VISIBLE || child.getAlpha() <= 0f) {
                continue;
            }
            childBounds.set(0, 0, child.getWidth(), child.getHeight());
            child.getMatrix().mapRect(childBounds);
            childBounds.offset(child.getLeft(), child.getTop());
            bounds.union(childBounds);
        }
    }

    public void drawChatNavigationTitle(Canvas canvas) {
        if (doNotDrawChild) return;
        final long drawingTime = getDrawingTime();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (isChatNavigationTitleChild(child) && child.getVisibility() == VISIBLE && child.getAlpha() > 0f) {
                super.drawChild(canvas, child, drawingTime);
            }
        }
    }

    public Theme.ResourcesProvider getResourcesProvider() { return resourcesProvider; }

    private View navigationButtonOverlayAnchor, navigationButtonOverlay;

    /** Media search/options morph with their button, rather than the toolbar's right edge. */
    public void setNavigationButtonOverlay(View anchor, View overlay) {
        navigationButtonOverlayAnchor = anchor;
        navigationButtonOverlay = overlay;
        requestLayout();
        invalidate();
    }

    private boolean hasNavigationButtonOverlay() {
        return navigationButtonOverlayAnchor != null && navigationButtonOverlay != null
                && navigationButtonOverlay.getParent() == this
                && navigationButtonOverlayAnchor.getVisibility() == VISIBLE
                && navigationButtonOverlayAnchor.getAlpha() > 0f
                && navigationButtonOverlay.getVisibility() == VISIBLE;
    }

    /** Record only the action's contents in the navigation host's display list. */
    public void drawNavigationButton(Canvas canvas, View action) {
        drawingNavigationButton = true;
        try {
            action.draw(canvas);
            if (!doNotDrawChild && ownsChatNavigationAvatar(action)) {
                liquidAvatar.drawNavigationAvatar(canvas, action.getWidth() / 2f, action.getHeight() / 2f);
            }
            if (action == navigationButtonOverlayAnchor && hasNavigationButtonOverlay()) {
                View overlay = navigationButtonOverlay;
                int save = canvas.saveLayerAlpha(0, 0, action.getWidth(), action.getHeight(), Math.round(255 * overlay.getAlpha()));
                canvas.translate((action.getWidth() - overlay.getWidth()) / 2f, (action.getHeight() - overlay.getHeight()) / 2f);
                canvas.scale(overlay.getScaleX(), overlay.getScaleY(), overlay.getWidth() / 2f, overlay.getHeight() / 2f);
                overlay.draw(canvas);
                canvas.restoreToCount(save);
            }
        }
        finally { drawingNavigationButton = false; }
    }

    public void setFadeButtonGlass(org.telegram.ui.Components.FadeHeaderButtonGlass glass) {
        if (fadeButtonGlass == glass) return;
        if (fadeButtonGlass != null) fadeButtonGlass.release();
        fadeButtonGlass = glass;
        if (glass != null) {
            setClipChildren(false);
            setClipToPadding(false);
            if (menu != null) {
                menu.setClipChildren(false);
                menu.setClipToPadding(false);
            }
        }
        invalidate();
        if (menu != null) menu.invalidate();
    }
    private final Paint plainBackCirclePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public boolean hasPlainButtonCircles() {
        return (plainBackCircle || materialActivityHeader) && (!nonIsland || materialActivityHeader);
    }

    public void setPlainBackCircle(boolean enabled) {
        if (plainBackCircle == enabled) {
            return;
        }
        plainBackCircle = enabled;
        if (backButtonImageView != null) {
            backButtonImageView.setTranslationX(enabled ? dp(materialActivityHeader ? 17 : 8) : 0);
        }
        if (menu != null) {
            // The menu can retain its measured size when only the bar requests
            // layout. Circle mode changes the children's margins as well.
            menu.requestLayout();
            for (int i = 0; i < menu.getChildCount(); i++) {
                menu.getChildAt(i).invalidate();
            }
        }
        requestLayout();
        invalidate();
    }

    public int beginFadeButtonContent(Canvas canvas, View child, boolean localCanvas) {
        if (navigationButtonsOwned || drawingNavigationButton) return -1;
        return fadeButtonGlass != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? fadeButtonGlass.beginChild(canvas, child, localCanvas) : -1;
    }

    void drawPlainButtonCircle(Canvas canvas, float cx, float cy) {
        drawPlainButtonCircle(canvas, this, cx, cy);
    }

    void drawPlainButtonCircle(Canvas canvas, View host, float cx, float cy) {
        if (navigationButtonsOwned || drawingNavigationButton) return;
        if ((!plainBackCircle && !materialActivityHeader) || nonIsland && !materialActivityHeader) {
            return;
        }
        if (!materialActivityHeader && fadeButtonGlass != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && fadeButtonGlass.draw(canvas, host, cx, cy)) return;
        plainBackCirclePaint.setColor(materialActivityHeader
                ? ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundGray, resourcesProvider),
                    Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), 0.08f)
                : Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));
        canvas.drawCircle(cx, cy, dp(materialActivityHeader ? 20 : 23), plainBackCirclePaint);
    }

    public void setChatAvatarContainer(ChatAvatarContainer chatAvatarContainer) {
        this.chatAvatarContainer = chatAvatarContainer;
    }

    private int chatPillWidth;
    private int lastContainerLayoutPillWidth = -1;

    public void setupGlass(BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider colorProvider) {
        setupGlass(factory, colorProvider, false);
    }

    public void setupGlass(BlurredBackgroundDrawableViewFactory factory,
                           BlurredBackgroundColorProvider colorProvider,
                           boolean isForum) {
        setBackground(null);
        setClipChildren(false);
        glassMode = true;
        glassFactory = factory;
        glassColorProvider = colorProvider;

        final int glassRadius = nonIsland ? 0 : 23;
        final int glassPadding = nonIsland ? 0 : 6;
        if (materialChatHeader) {
            materialChatCorners = factory.create(this, colorProvider).setRadius(0).setPadding(0);
            materialChatCorners.setStrokeWidth(0, 0);
        }

        glassDrawable = factory.create(this)
            .setColorProvider(colorProvider)
            .setRadius(dp(glassRadius))
            .setPadding(dp(glassPadding));
        if (!nonIsland) {
            glassDrawable.setRadius(dp(23));
        }

        glassDrawableBack = factory.create(this)
            .setColorProvider(colorProvider)
            .setRadius(dp(glassRadius))
            .setPadding(dp(glassPadding));

        glassDrawableMenu = factory.create(this)
            .setColorProvider(colorProvider)
            .setRadius(dp(glassRadius))
            .setPadding(dp(glassPadding));

        if (menu != null) {
            menu.setTranslationX(nonIsland ? 0 : -dp(10));
            menu.setGlassMode(!nonIsland);
        }
        if (actionMode != null) {
            actionMode.setTranslationX(nonIsland ? 0 : -dp(10));
            actionMode.setGlassMode(!nonIsland);
        }
        if (backButtonImageView != null) {
            backButtonImageView.setTranslationX(dp(2));
        }
    }

    /* Menus in the overlay of the screen (see ActionBarMenuItem#setSubMenuOverlayProvider) */

    private BlurredBackgroundDrawableViewFactory glassFactory;
    private BlurredBackgroundColorProvider glassColorProvider;
    private BlurredBackgroundDrawableViewFactory menuGlassFactory;
    private GlassSourceCrossfade menuGlassSource;
    private int menuRise;
    private SimpleActionBarMenuOverlay openMenuOverlay;
    private ActionBarMenuItem openMenuItem;
    private final RectF menuItemRect = new RectF();

    /**
     * The glass of the menus in the overlay: the glass of the buttons going over to frosted glass by {@code source}'s
     * progress; without a factory the menus are on the glass of the buttons.
     */
    public void setMenuGlass(BlurredBackgroundDrawableViewFactory factory, GlassSourceCrossfade source) {
        menuGlassFactory = factory;
        menuGlassSource = source;
    }

    @Override
    public boolean placeMenuBelowAnchor() {
        return chatAvatarContainer != null;
    }

    public void setMenuRise(int rise) {
        menuRise = rise;
    }

    @Override
    public int getMenuRise() {
        return menuRise;
    }

    @Override
    public BlurredBackgroundDrawable createMenuGlass(View owner) {
        final BlurredBackgroundDrawableViewFactory factory = menuGlassFactory != null ? menuGlassFactory : glassFactory;
        if (factory == null) {
            return null;
        }
        return factory.create(owner).setColorProvider(glassColorProvider).setRadius(dp(23)).setPadding(dp(6));
    }

    @Override
    public BlurredBackgroundColorProvider getMenuGlassColorProvider() {
        return glassColorProvider;
    }

    @Override
    public int getButtonsGlassBackgroundColor() {
        return glassColorProvider != null ? glassColorProvider.getBackgroundColor() : 0;
    }

    @Override
    public BlurredBackgroundColorProvider getButtonsGlassColorProvider() {
        return glassColorProvider;
    }

    @Override
    public boolean hasMenuGlassStroke() {
        return true;
    }

    @Override
    public void setMenuGlassFrostedProgress(float progress) {
        if (menuGlassSource != null) {
            menuGlassSource.setProgress(progress);
        }
    }

    @Override
    public boolean getMenuItemGlassRect(ActionBarMenuItem item, RectF out) {
        final int p = dp(6);
        if (item.getParent() == menu && glassDrawableMenu != null && !doNotDrawGlassMenu && !glassOnlyBack
                && searchFactor == 0 && getActionModeFactor() == 0 && !glassDrawableMenu.getBounds().isEmpty()) {
            out.set(glassDrawableMenu.getBounds());
            out.inset(p, p);
            return true;
        }
        final int s = dp(46);
        final float half = s / 2f;
        final View itemMenu = (View) item.getParent();
        final float cx = (itemMenu != null ? itemMenu.getX() : 0) + item.getX() + item.getWidth() / 2f;
        final float cy = getHeight() - extraHeight - (getCurrentActionBarHeight() + s) / 2f + half;
        out.set(cx - half, cy - half, cx + half, cy + half);
        return false;
    }

    @Override
    public View getMenuView() {
        return menu;
    }

    @Override
    public void setMenuOverlay(SimpleActionBarMenuOverlay overlay, ActionBarMenuItem item) {
        openMenuOverlay = overlay;
        openMenuItem = item;
        invalidate();
    }

    @Override
    public SimpleActionBarMenuOverlay getOpenMenuOverlay() {
        return openMenuOverlay;
    }

    @Override
    public Theme.ResourcesProvider getMenuResourcesProvider() {
        return resourcesProvider;
    }

    /** A menu growing out of the pill of the buttons takes over its glass and its buttons. */
    private boolean isMenuPillInOverlay() {
        return openMenuItem != null && openMenuItem.getParent() == menu && getMenuItemGlassRect(openMenuItem, menuItemRect);
    }

    public boolean isMenuOverlayOpened() {
        return openMenuOverlay != null && openMenuOverlay.isOpened();
    }

    public void closeMenuOverlay(boolean animated) {
        if (openMenuOverlay != null) {
            openMenuOverlay.close(animated);
        }
    }

    public INavigationLayout.BackButtonState getBackButtonState() {
        if (backButtonDrawable instanceof INavigationLayout.IBackButtonDrawable) {
            return ((INavigationLayout.IBackButtonDrawable) backButtonDrawable).getBackButtonState();
        }
        return backButtonState;
    }

    private void createBackButtonImage() {
        if (backButtonImageView != null) {
            return;
        }
        backButtonImageView = new ImageView(getContext()) {
            @Override
            protected void onDraw(Canvas canvas) {
                boolean plainArrow = navigationArrow != null && getDrawable() == navigationArrow && BackDrawable.useChevron();
                if ((!chatBackChevron && !plainArrow) || actionModeVisible || isSearchFieldVisible) {
                    super.onDraw(canvas);
                    return;
                }
                ensureBackPaint();
                float cy = getHeight() / 2f, radius = dp(9);
                float left = dp(35);
                int color = Color.alpha(itemsColor) == 0 ? getThemedColor(Theme.key_actionBarDefaultIcon) : itemsColor;
                backBadgePaint.setColor(color);
                backBadgePaint.setStyle(Paint.Style.STROKE);
                backBadgePaint.setStrokeWidth(AndroidUtilities.dpf2(2.4f));
                backBadgePaint.setStrokeCap(Paint.Cap.ROUND);
                backBadgePaint.setStrokeJoin(Paint.Join.ROUND);
                backChevron.rewind();
                if (backUnreadLabel == null) {
                    canvas.save();
                    float cx = getWidth() / 2f;
                    // Match the surface coordinates instead of rounding the ImageView's
                    // padding, intrinsic size and translation independently.
                    if (!navigationButtonsOwned && !drawingNavigationButton && !nonIsland
                            && liquidGlassBottom > liquidGlassTop && (hasPlainButtonCircles() || glassDrawableBack != null)) {
                        float center = hasPlainButtonCircles() ? dp(materialActivityHeader ? 44 : 35)
                                : dp(6) + dp(46) / 2f;
                        cx = center - getX();
                        cy = (liquidGlassTop + liquidGlassBottom) / 2f - getY();
                    }
                    canvas.translate(cx, cy);
                    BackDrawable.drawChevron(canvas, backBadgePaint, backChevron);
                    canvas.restore();
                    return;
                }
                float tip = dp(20);
                backChevron.moveTo(tip + dp(8), cy - dp(8));
                backChevron.lineTo(tip, cy);
                backChevron.lineTo(tip + dp(8), cy + dp(8));
                canvas.drawPath(backChevron, backBadgePaint);
                backBadgePaint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(left, cy - radius, left + backBadgeWidth, cy + radius,
                        radius, radius, backBadgePaint);
                backBadgePaint.setColor(ColorUtils.calculateLuminance(color) > .4 ? Color.BLACK : Color.WHITE);
                canvas.drawText(backUnreadLabel, left + backBadgeWidth / 2f,
                        cy - (backBadgePaint.ascent() + backBadgePaint.descent()) / 2f, backBadgePaint);
            }
        };
        backButtonImageView.setScaleType(ImageView.ScaleType.CENTER);
        backButtonImageView.setBackgroundDrawable(Theme.createSelectorDrawable(itemsBackgroundColor));
        backButtonImageView.setPadding(dp(1), 0, 0, 0);
        addView(backButtonImageView, LayoutHelper.createFrame(54, 54, Gravity.LEFT | Gravity.TOP));

        backButtonImageView.setOnClickListener(v -> {
            if (!actionModeVisible && isSearchFieldVisible) {
                closeSearchField();
                return;
            }
            if (actionBarMenuOnItemClick != null) {
                actionBarMenuOnItemClick.onItemClick(-1);
            }
        });
        backButtonImageView.setContentDescription(LocaleController.getString(R.string.AccDescrGoBack));
    }

    private Drawable navigationArrow;
    private boolean chatBackChevron;
    private String backUnreadLabel;
    private Paint backBadgePaint;
    private Path backChevron;
    private int backBadgeWidth;

    public int getChatBackExtraWidth() {
        return backUnreadLabel == null ? 0 : backBadgeWidth - dp(3);
    }

    private void ensureBackPaint() {
        if (backBadgePaint == null) {
            backChevron = new Path();
            backBadgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            backBadgePaint.setTextSize(dp(13));
            backBadgePaint.setTextAlign(Paint.Align.CENTER);
        }
    }

    public void setChatBackUnreadCount(boolean enabled, int count) {
        if (!enabled) count = 0;
        String label = count <= 0 ? null : count > 999 ? LocaleController.formatShortNumber(count, null) : Integer.toString(count);
        if (chatBackChevron == enabled && android.text.TextUtils.equals(label, backUnreadLabel)) return;
        chatBackChevron = enabled;
        backUnreadLabel = label;
        ensureBackPaint();
        backBadgeWidth = label == null ? 0 : label.length() == 1 ? dp(18)
                : (int) Math.ceil(backBadgePaint.measureText(label)) + dp(11);
        if (backButtonImageView != null) {
            backButtonImageView.setPadding(dp(1), 0, label == null ? 0 : getChatBackExtraWidth() + dp(6), 0);
            String back = LocaleController.getString(R.string.AccDescrGoBack);
            backButtonImageView.setContentDescription(label == null ? back : back + ", " + count);
            backButtonImageView.invalidate();
        }
        requestLayout();
        invalidate();
    }

    public Drawable getBackButtonDrawable() {
        return backButtonDrawable;
    }

    public void setBackButtonDrawable(Drawable drawable) {
        if (backButtonImageView == null) {
            createBackButtonImage();
        }
        backButtonImageView.setVisibility(drawable == null ? GONE : VISIBLE);
        backButtonImageView.setImageDrawable(backButtonDrawable = drawable);
        if (drawable instanceof BackDrawable) {
            BackDrawable backDrawable = (BackDrawable) drawable;
            backDrawable.setRotation(isActionModeShowed() ? 1 : 0, false);
            backDrawable.setRotatedColor(itemsActionModeColor);
            backDrawable.setColor(itemsColor);
        } else if (drawable instanceof MenuDrawable) {
            MenuDrawable menuDrawable = (MenuDrawable) drawable;
            menuDrawable.setBackColor(actionBarColor);
            menuDrawable.setIconColor(itemsColor);
        } else if (drawable instanceof BitmapDrawable || drawable instanceof VectorDrawable) {
            backButtonImageView.setColorFilter(new PorterDuffColorFilter(itemsColor, PorterDuff.Mode.SRC_IN));
        }
        if (mAlwaysApplyColorFilterToBackButton) {
            backButtonImageView.setColorFilter(new PorterDuffColorFilter(itemsColor, PorterDuff.Mode.SRC_IN));
        }

        checkBackButtonLayerType();
    }

    private void checkBackButtonLayerType() {
        if (backButtonImageView == null) {
            return;
        }

        // BackDrawable is expensive for render thread because it uses PathStencilCoverOp

        final Drawable drawable = backButtonImageView.getDrawable();
        final int layerToSet = (drawable instanceof BackDrawable || drawable instanceof MenuDrawable) ?
                View.LAYER_TYPE_HARDWARE :
                View.LAYER_TYPE_NONE;

        if (backButtonImageView.getLayerType() != layerToSet) {
            backButtonImageView.setLayerType(layerToSet, null);
            backButtonImageView.invalidate();
        }
    }

    public void setBackButtonContentDescription(CharSequence description) {
        if (backButtonImageView != null) {
            backButtonImageView.setContentDescription(description);
        }
    }

    public void setSupportsHolidayImage(boolean value) {
        supportsHolidayImage = value;
        if (supportsHolidayImage) {
            fontMetricsInt = new Paint.FontMetricsInt();
            rect = new Rect();
        }
        invalidate();
    }

    public BackupImageView getSearchAvatarImageView() {
        return avatarSearchImageView;
    }

    public void setSearchAvatarImageView(BackupImageView backupImageView) {
        if (avatarSearchImageView == backupImageView) {
            return;
        }
        if (avatarSearchImageView != null) {
            removeView(avatarSearchImageView);
        }
        avatarSearchImageView = backupImageView;
        if (avatarSearchImageView != null) {
            addView(avatarSearchImageView);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (supportsHolidayImage && !titleOverlayShown && !LocaleController.isRTL && ev.getAction() == MotionEvent.ACTION_DOWN) {
            Drawable drawable = Theme.getCurrentHolidayDrawable();
            if (drawable != null && drawable.getBounds().contains((int) ev.getX(), (int) ev.getY())) {
                // The holiday badge may launch fireworks, but never changes the snow preference.
                fireworksEffect = fireworksEffect == null ? new FireworksEffect() : null;
                invalidate();
            }
        }
        return interceptTouchEventListener != null && interceptTouchEventListener.onTouch(this, ev) || super.onInterceptTouchEvent(ev);
    }

    protected boolean shouldClipChild(View child) {
        if (fadeButtonGlass != null && (child == menu || child == backButtonImageView)) return false;
        return clipContent && (child == titleTextView[0] || child == titleTextView[1] || child == subtitleTextView || child == menu || child == backButtonImageView || child == additionalSubtitleTextView || child == titlesContainer);
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (navigationButtonsOwned && child == backButtonImageView) return true;
        if (navigationButtonsOwned && !isSearchFieldVisible && child == navigationButtonOverlay && hasNavigationButtonOverlay()) return true;
        if (ownsChatNavigationTitle() && isChatNavigationTitleChild(child)) return true;
        if (!externalHeaderTitleVisible && isExternalHeaderTitleChild(child)) return true;
        if (parentFragment != null && parentFragment.getParentLayout() != null && parentFragment.getParentLayout().isActionBarInCrossfade()) {
            return false;
        }
        if (drawBackButton && child == backButtonImageView) {
            return true;
        }
        if (child == menu && openMenuItem != null && isMenuPillInOverlay()) {
            return true;
        }

        int fadeSave = child == backButtonImageView ? beginFadeButtonContent(canvas, child, false) : -1;
        LiquidTouchEffect liquid = child == backButtonImageView ? liquidBack
                : child == menu ? liquidMenu : null;
        final int liquidSave = beginLiquid(canvas, liquid);
        boolean clip = shouldClipChild(child);
        if (clip) {
            canvas.save();
            canvas.clipRect(0, -getTranslationY() + (occupyStatusBar ? getStatusBarInset() : 0), getMeasuredWidth(), getMeasuredHeight());
        }
        // Draw once behind the dialogs title, independent of the seasonal badge.
        if (supportsHolidayImage && !titleOverlayShown && child == (useContainerForTitles ? titlesContainer : titleTextView[0])) {
            if (zxc.iconic.xenon.NekoConfig.showSnowBackground()
                    && !zxc.iconic.xenon.NekoConfig.showSnowEverywhere()) {
                if (snowflakesEffect == null) snowflakesEffect = new SnowflakesEffect(0);
                snowflakesEffect.onDraw(this, canvas);
            } else {
                snowflakesEffect = null;
            }
        }
        boolean result = super.drawChild(canvas, child, drawingTime);
        if (supportsHolidayImage && !titleOverlayShown && !LocaleController.isRTL && (child == titleTextView[0] || child == titleTextView[1] || child == titlesContainer && useContainerForTitles)) {
            Drawable drawable = Theme.getCurrentHolidayDrawable();
            if (drawable != null) {
                SimpleTextView titleView = child == titlesContainer ? titleTextView[0] : (SimpleTextView) child;
                if (titleView != null && titleView.getVisibility() == View.VISIBLE && titleView.getText() instanceof String) {
                    TextPaint textPaint = titleView.getTextPaint();
                    textPaint.getFontMetricsInt(fontMetricsInt);
                    textPaint.getTextBounds((String) titleView.getText(), 0, 1, rect);
                    int x = titleView.getTextStartX() + Theme.getCurrentHolidayDrawableXOffset() + (rect.width() - (drawable.getIntrinsicWidth() + Theme.getCurrentHolidayDrawableXOffset())) / 2;
                    int y = titleView.getTextStartY() + Theme.getCurrentHolidayDrawableYOffset() + (int) Math.ceil((titleView.getTextHeight() - rect.height()) / 2.0f) + (int) (dp(8) * (1f - titlesContainer.getScaleY()));
                    drawable.setBounds(x, y - drawable.getIntrinsicHeight(), x + drawable.getIntrinsicWidth(), y);
                    drawable.setAlpha((int) (255 * titlesContainer.getAlpha() * titleView.getAlpha()));
                    drawable.setColorFilter(textPaint.getColor(), PorterDuff.Mode.MULTIPLY);
                    drawable.draw(canvas);
                    if (overlayTitleAnimationInProgress) {
                        child.invalidate();
                        invalidate();
                    }
                }

                if (fireworksEffect != null) fireworksEffect.onDraw(this, canvas);
            }
        }
        if (clip) {
            canvas.restore();
        }
        if (liquidSave != -1) canvas.restoreToCount(liquidSave);
        if (fadeSave != -1) canvas.restoreToCount(fadeSave);
        return result;
    }

    @Override
    public void setTranslationY(float translationY) {
        super.setTranslationY(translationY);
        if (clipContent) {
            invalidate();
        }
    }

    public void setBackButtonImage(int resource) {
        if (backButtonImageView == null) {
            createBackButtonImage();
        }
        backButtonImageView.setVisibility(resource == 0 ? GONE : VISIBLE);
        backButtonImageView.setImageResource(resource);
        navigationArrow = resource == R.drawable.ic_ab_back ? backButtonImageView.getDrawable() : null;
        backButtonImageView.setColorFilter(new PorterDuffColorFilter(itemsColor, PorterDuff.Mode.SRC_IN));
        checkBackButtonLayerType();
    }

    private boolean mAlwaysApplyColorFilterToBackButton;

    public void alwaysApplyColorFilterToBackButton() {
        mAlwaysApplyColorFilterToBackButton = true;
    }

    private void createSubtitleTextView() {
        if (subtitleTextView != null) {
            return;
        }
        subtitleTextView = new SimpleTextView(getContext());
        subtitleTextView.setGravity(Gravity.LEFT);
        subtitleTextView.setVisibility(GONE);
        ThemeBind.textColor(subtitleTextView, Theme.key_actionBarDefaultSubtitle, resourcesProvider);
        addView(subtitleTextView, 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
    }

    public void createAdditionalSubtitleTextView() {
        if (additionalSubtitleTextView != null) {
            return;
        }
        additionalSubtitleTextView = new SimpleTextView(getContext());
        additionalSubtitleTextView.setGravity(Gravity.LEFT);
        additionalSubtitleTextView.setVisibility(GONE);
        ThemeBind.textColor(additionalSubtitleTextView, Theme.key_actionBarDefaultSubtitle, resourcesProvider);
        addView(additionalSubtitleTextView, 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
    }

    public SimpleTextView getAdditionalSubtitleTextView() {
        return additionalSubtitleTextView;
    }

    public void setAddToContainer(boolean value) {
        addToContainer = value;
    }

    public boolean shouldAddToContainer() {
        return addToContainer;
    }

    public void setClipContent(boolean value) {
        clipContent = value;
    }

    public void setSubtitle(CharSequence value) {
        if (value != null && subtitleTextView == null) {
            createSubtitleTextView();
        }
        if (subtitleTextView != null) {
            boolean isEmpty = TextUtils.isEmpty(value);
            subtitleTextView.setVisibility(!isEmpty && !isSearchFieldVisible ? VISIBLE : GONE);
            subtitleTextView.setAlpha(1f);
            if (!isEmpty) {
                subtitleTextView.setText(value);
            }
            subtitle = value;
        }
    }

    private void createTitleTextView(int i) {
        if (titleTextView[i] != null) {
            return;
        }
        titleTextView[i] = new SimpleTextView(getContext());
        titleTextView[i].setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        if (titleColorToSet != 0) {
            titleTextView[i].setTextColor(titleColorToSet);
        } else {
            ThemeBind.textColor(titleTextView[i], Theme.key_actionBarDefaultTitle, resourcesProvider);
        }
        titleTextView[i].setEmojiColor(titleTextView[i].getTextColor());
        titleTextView[i].setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.getActivityHeaderTypeface(materialActivityHeader));
        titleTextView[i].setDrawablePadding(dp(4));
        titleTextView[i].setPadding(0, dp(8), 0, dp(8));
        titleTextView[i].setRightDrawableTopPadding(-dp(1));
        if (useContainerForTitles) {
            titlesContainer.addView(titleTextView[i], 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
        } else {
            addView(titleTextView[i], 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
        }
    }

    private boolean isCenterTitle;
    private boolean centerTitleFreeSpace;
    private boolean centeredTitleLaidOut;
    private boolean centeredOverlayTitleLayoutPending;
    private ValueAnimator centerTitleAnimator;
    private float[] centerTitleAnimationTargets;

    public boolean isCenterTitleActive() {
        return isCenterTitle;
    }

    public void centerTitle() {
        setCenteredTitle(false, false);
    }

    public void centerTitleAnimated() {
        setCenteredTitle(false, true);
    }

    public void centerTitleInFreeSpace(boolean animate) {
        setCenteredTitle(true, animate);
    }

    private void setCenteredTitle(boolean freeSpace, boolean animate) {
        isCenterTitle = true;
        centerTitleFreeSpace = freeSpace;
        updateCenteredTitle(animate);
    }

    public void cancelCenterTitle(boolean animate) {
        isCenterTitle = false;
        centerTitleFreeSpace = false;
        updateTitleTranslations(new float[titleTextView.length], animate);
    }

    private void updateCenteredTitle(boolean animate) {
        // Overlay titles already slide vertically. Position the incoming text before drawing
        // rather than adding a second animation from its previous horizontal position.
        animate &= !overlayTitleAnimationInProgress;
        if (getWidth() == 0) {
            return;
        }
        float[] targets = new float[titleTextView.length];
        for (int i = 0; i < titleTextView.length; i++) {
            SimpleTextView titleView = titleTextView[i];
            if (titleView == null || titleView.getMeasuredWidth() == 0) {
                continue;
            }
            float origin = titleView.getLeft();
            if (titleView.getParent() != this && titleView.getParent() instanceof View) {
                View parent = (View) titleView.getParent();
                origin += parent.getLeft() + parent.getTranslationX();
            }
            float leftBoundary = backButtonImageView != null
                    && backButtonImageView.getVisibility() == VISIBLE && backButtonImageView.getAlpha() > 0f
                    ? backButtonImageView.getRight() + backButtonImageView.getTranslationX() : 0f;
            float center = centerTitleFreeSpace ? getCenteredTitlePosition(leftBoundary, titleView.getTextWidth()) : getWidth() / 2f;
            // Use glyph bounds: the view also reserves space for status icons and hidden drawables.
            targets[i] = center - origin - titleView.getTextCenterX();
        }
        updateTitleTranslations(targets, animate);
    }

    /** Keep the screen center whenever the visible text fits between the controls. */
    public float getCenteredTitlePosition(float leftBoundary, float textWidth) {
        float rightBoundary = getTitleRightBoundary();
        leftBoundary = Math.max(0f, Math.min(leftBoundary, rightBoundary));
        float halfWidth = Math.max(0f, textWidth) / 2f + AndroidUtilities.dp(8);
        float screenCenter = getWidth() / 2f;
        if (screenCenter - halfWidth >= leftBoundary && screenCenter + halfWidth <= rightBoundary) {
            return screenCenter;
        }
        return (leftBoundary + rightBoundary) / 2f;
    }

    public float getTitleAvailableWidth(float leftBoundary) {
        return Math.max(0f, getTitleRightBoundary() - leftBoundary - AndroidUtilities.dp(16));
    }

    private float getTitleRightBoundary() {
        float rightBoundary = getWidth();
        if (menu != null && menu.getVisibility() == VISIBLE && menu.getAlpha() > 0f && !isSearchFieldVisible) {
            for (int i = 0; i < menu.getChildCount(); i++) {
                View item = menu.getChildAt(i);
                if (!(item instanceof ActionBarMenuItem) || item.getVisibility() != VISIBLE
                        || item.getAlpha() <= 0f || item.getMeasuredWidth() == 0) {
                    continue;
                }
                rightBoundary = Math.min(rightBoundary,
                        menu.getLeft() + menu.getTranslationX() + item.getLeft() + item.getTranslationX());
            }
        }
        for (int i = 0; i < getChildCount(); i++) {
            View item = getChildAt(i);
            if (item instanceof ActionBarMenuItem && item.getVisibility() == VISIBLE && item.getAlpha() > 0f
                    && item.getMeasuredWidth() > 0 && item.getLayoutParams() instanceof FrameLayout.LayoutParams
                    && (((FrameLayout.LayoutParams) item.getLayoutParams()).gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT) {
                rightBoundary = Math.min(rightBoundary, item.getLeft() + item.getTranslationX());
            }
        }
        // Service containers are not controls, even when they cover the whole action bar.
        return rightBoundary;
    }

    private void updateTitleTranslations(float[] targets, boolean animate) {
        if (centerTitleAnimator != null && centerTitleAnimator.isRunning()
                && centerTitleAnimationTargets != null) {
            boolean sameTarget = true;
            for (int i = 0; i < targets.length; i++) {
                sameTarget &= Math.abs(targets[i] - centerTitleAnimationTargets[i]) < 0.5f;
            }
            if (sameTarget) {
                return; // A layout during the toggle must not snap or restart its ease-out.
            }
        }
        if (centerTitleAnimator != null) {
            centerTitleAnimator.cancel();
            centerTitleAnimator = null;
        }
        float[] from = new float[titleTextView.length];
        boolean changed = false;
        for (int i = 0; i < titleTextView.length; i++) {
            if (titleTextView[i] != null) {
                from[i] = titleTextView[i].getTranslationX();
                changed |= Math.abs(from[i] - targets[i]) > 0.5f;
            }
        }
        centerTitleAnimationTargets = targets;
        if (!animate || !changed) {
            for (int i = 0; i < titleTextView.length; i++) {
                if (titleTextView[i] != null) {
                    titleTextView[i].setTranslationX(targets[i]);
                }
            }
            return;
        }
        centerTitleAnimator = ValueAnimator.ofFloat(0f, 1f);
        centerTitleAnimator.addUpdateListener(animation -> {
            float progress = (float) animation.getAnimatedValue();
            for (int i = 0; i < titleTextView.length; i++) {
                if (titleTextView[i] != null) {
                    titleTextView[i].setTranslationX(from[i] + (targets[i] - from[i]) * progress);
                }
            }
        });
        centerTitleAnimator.setDuration(300);
        centerTitleAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        centerTitleAnimator.start();
    }

    public void setSectionsBackground() {
        this.drawSectionsBackground = true;
    }

    public void setCenterTitleAndGlass(boolean value) {
        if (centerTitleAndGlass == value) {
            return;
        }
        centerTitleAndGlass = value;
        for (SimpleTextView title : titleTextView) {
            if (title != null) {
                title.setGravity(isCenterTitle || value ? Gravity.CENTER : Gravity.LEFT | Gravity.CENTER_VERTICAL);
            }
        }
        if (subtitleTextView != null) {
            subtitleTextView.setGravity(isCenterTitle || value ? Gravity.CENTER : Gravity.LEFT | Gravity.CENTER_VERTICAL);
        }
        requestLayout();
        invalidate();
    }

    public void setTitleRightMargin(int value) {
        titleRightMargin = value;
    }

    public void setTitle(CharSequence value) {
        setTitle(value, null);
    }

    public void setTitle(CharSequence value, Drawable rightDrawable) {
        if (value != null && titleTextView[0] == null) {
            createTitleTextView(0);
        }
        if (titleTextView[0] != null) {
            titleTextView[0].setVisibility(value != null && !isSearchFieldVisible ? VISIBLE : INVISIBLE);
            titleTextView[0].setText(lastTitle = value);
            if (attached && lastRightDrawable instanceof AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) {
                ((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) lastRightDrawable).setParentView(null);
            }
            titleTextView[0].setRightDrawable(lastRightDrawable = rightDrawable);
            if (attached && lastRightDrawable instanceof AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) {
                ((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) lastRightDrawable).setParentView(titleTextView[0]);
            }
            titleTextView[0].setRightDrawableOnClick(rightDrawableOnClickListener);
        }
        fromBottom = false;
    }

    public void setRightDrawableOnClick(OnClickListener onClickListener) {
        rightDrawableOnClickListener = onClickListener;
        if (titleTextView[0] != null) {
            titleTextView[0].setRightDrawableOnClick(rightDrawableOnClickListener);
        }
        if (titleTextView[1] != null) {
            titleTextView[1].setRightDrawableOnClick(rightDrawableOnClickListener);
        }
    }

    public void setTitleColor(int color) {
        if (titleTextView[0] == null) {
            createTitleTextView(0);
        }
        titleColorToSet = color;
        // the caller owns the title color now: drop the default key binding so a theme switch does not overwrite it
        ThemeBind.clear(titleTextView[0]);
        titleTextView[0].setTextColor(color);
        titleTextView[0].setEmojiColor(color);
        if (titleTextView[1] != null) {
            ThemeBind.clear(titleTextView[1]);
            titleTextView[1].setTextColor(color);
            titleTextView[1].setEmojiColor(color);
        }
    }

    int getTitleColorToSet() {
        return titleColorToSet;
    }

    int getSubtitleColorInternal() {
        return subtitleTextView != null ? subtitleTextView.getTextColor() : 0;
    }

    public void setSubtitleColor(int color) {
        if (subtitleTextView == null) {
            createSubtitleTextView();
        }
        ThemeBind.clear(subtitleTextView);
        subtitleTextView.setTextColor(color);
    }

    public void setTitleScrollNonFitText(boolean b) {
        titleTextView[0].setScrollNonFitText(b);
    }

    public void setPopupItemsColor(int color, boolean icon, boolean forActionMode) {
        if (forActionMode && actionMode != null) {
            actionMode.setPopupItemsColor(color, icon);
        } else if (!forActionMode && menu != null) {
            menu.setPopupItemsColor(color, icon);
        }
    }

    public void setPopupItemsSelectorColor(int color, boolean forActionMode) {
        if (forActionMode && actionMode != null) {
            actionMode.setPopupItemsSelectorColor(color);
        } else if (!forActionMode && menu != null) {
            menu.setPopupItemsSelectorColor(color);
        }
    }

    public void setPopupBackgroundColor(int color, boolean forActionMode) {
        if (forActionMode && actionMode != null) {
            actionMode.redrawPopup(color);
        } else if (!forActionMode && menu != null) {
            menu.redrawPopup(color);
        }
    }

    public SimpleTextView getSubtitleTextView() {
        return subtitleTextView;
    }

    public SimpleTextView getTitleTextView() {
        return titleTextView[0];
    }

    public Paint.FontMetricsInt getTitleFontMetricsInt() {
        if (titleTextView[0] == null) {
            TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            paint.setTextSize(dp(!AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 18 : 20));
            return paint.getFontMetricsInt();
        }
        return titleTextView[0].getPaint().getFontMetricsInt();
    }

    public SimpleTextView getTitleTextView2() {
        return titleTextView[1];
    }

    public String getTitle() {
        if (titleTextView[0] == null) {
            return null;
        }
        return titleTextView[0].getText().toString();
    }

    public String getSubtitle() {
        if (subtitleTextView == null || subtitle == null) {
            return null;
        }
        return subtitle.toString();
    }

    public ActionBarMenu createMenu() {
        if (menu != null) {
            return menu;
        }
        menu = new ActionBarMenu(getContext(), this);
        addView(menu, 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.RIGHT));
        return menu;
    }

    public void setActionBarMenuOnItemClick(ActionBarMenuOnItemClick listener) {
        actionBarMenuOnItemClick = listener;
    }

    public ActionBarMenuOnItemClick getActionBarMenuOnItemClick() {
        return actionBarMenuOnItemClick;
    }

    public ImageView getBackButton() {
        return backButtonImageView;
    }

    public ActionBarMenu createActionMode() {
        return createActionMode(true, null);
    }

    public boolean actionModeIsExist(String tag) {
        if (actionMode != null && ((actionModeTag == null && tag == null) || (actionModeTag != null && actionModeTag.equals(tag)))) {
            return true;
        }
        return false;
    }

    private Runnable doOnActionModeFactorChanged;

    public void setOnActionModeFactorChangeListener(Runnable listener) {
        doOnActionModeFactorChanged = listener;
    }

    public float getActionModeFactor() {
        return actionMode != null ? actionMode.getAlpha() : 0;
    }

    public ActionBarMenu createActionMode(boolean needTop, String tag) {
        if (actionModeIsExist(tag)) {
            return actionMode;
        }
        if (actionMode != null) {
            removeView(actionMode);
            actionMode = null;
        }
        actionModeTag = tag;
        actionMode = new ActionBarMenu(getContext(), this) {
            @Override
            public void setBackgroundColor(int color) {
                actionModeColor = color;
                if (!blurredBackground) {
                    super.setBackgroundColor(actionModeColor);
                }
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                if (blurredBackground && drawBlur && actionModeColor != 0) {
                    rectTmp.set(0, 0, getMeasuredWidth(), getMeasuredHeight());
                    blurScrimPaint.setColor(actionModeColor);
                    contentView.drawBlurRect(canvas, 0, rectTmp, blurScrimPaint, true);
                }
                super.dispatchDraw(canvas);
            }

            @Override
            public void setAlpha(float alpha) {
                super.setAlpha(alpha);
                ActionBar.this.invalidate();
                if (doOnActionModeFactorChanged != null) {
                    doOnActionModeFactorChanged.run();
                }
            }

            @Override
            protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                if (contentView != null) {
                    contentView.blurBehindViews.add(this);
                }
            }

            @Override
            protected void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                if (contentView != null) {
                    contentView.blurBehindViews.remove(this);
                }
            }
        };
        actionMode.setTranslationX(glassMode && !nonIsland ? -dp(10) : 0);
        actionMode.setGlassMode(glassMode);
        actionMode.setLiquidTouchEnabled(liquidTouchEnabled);
        actionMode.isActionMode = true;
        actionMode.setClickable(true);
        if (!glassMode) {
            ThemeBind.backgroundColor(actionMode, Theme.key_actionBarActionModeDefault, resourcesProvider);
        }
        addView(actionMode, indexOfChild(backButtonImageView));
        actionMode.setPadding(0, occupyStatusBar ? getStatusBarInset() : 0, 0, 0);
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) actionMode.getLayoutParams();
        layoutParams.height = LayoutHelper.MATCH_PARENT;
        layoutParams.width = LayoutHelper.MATCH_PARENT;
        layoutParams.bottomMargin = extraHeight;
        layoutParams.gravity = Gravity.RIGHT;
        actionMode.setLayoutParams(layoutParams);
        actionMode.setVisibility(INVISIBLE);

//        if (occupyStatusBar && needTop && actionModeTop == null && !blurredBackground) {
//            actionModeTop = new View(getContext());
//            actionModeTop.setBackgroundColor(getThemedColor(Theme.key_actionBarActionModeDefaultTop));
//            addView(actionModeTop);
//            layoutParams = (FrameLayout.LayoutParams) actionModeTop.getLayoutParams();
//            layoutParams.height = AndroidUtilities.statusBarHeight;
//            layoutParams.width = LayoutHelper.MATCH_PARENT;
//            layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
//            actionModeTop.setLayoutParams(layoutParams);
//            actionModeTop.setVisibility(INVISIBLE);
//        }

        return actionMode;
    }

    public void onDrawCrossfadeContent(Canvas canvas, boolean front, boolean hideBackDrawable, float progress) {
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            if ((!hideBackDrawable || ch != backButtonImageView) && ch.getVisibility() == View.VISIBLE && ch instanceof ActionBarMenu) {
                canvas.save();
                canvas.translate(ch.getX(), ch.getY());
                ch.draw(canvas);
                canvas.restore();
            }
        }

        canvas.save();
        canvas.translate(front ? getWidth() * progress * 0.5f : -getWidth() * 0.4f * (1f - progress), 0);
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            if ((!hideBackDrawable || ch != backButtonImageView) && ch.getVisibility() == View.VISIBLE && !(ch instanceof ActionBarMenu)) {
                canvas.save();
                canvas.translate(ch.getX(), ch.getY());
                ch.draw(canvas);
                canvas.restore();
            }
        }
        canvas.restore();
    }

    public void showActionMode() {
        showActionMode(true, null, null, null, null, null, 0);
    }

    public void showActionMode(boolean animated) {
        showActionMode(animated, null, null, null, null, null, 0);
    }

    public void showActionMode(boolean animated, View extraView, View showingView, View[] hidingViews, boolean[] hideView, View translationView, int translation) {
        if (actionMode == null || actionModeVisible) {
            return;
        }
        actionModeVisible = true;
        checkMenuItemsWidth();
        if (animated) {
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(actionMode, View.ALPHA, 0.0f, 1.0f));
            if (hidingViews != null) {
                for (int a = 0; a < hidingViews.length; a++) {
                    if (hidingViews[a] != null) {
                        animators.add(ObjectAnimator.ofFloat(hidingViews[a], View.ALPHA, 1.0f, 0.0f));
                    }
                }
            }
            if (showingView != null) {
                animators.add(ObjectAnimator.ofFloat(showingView, View.ALPHA, 0.0f, 1.0f));
            }
            if (translationView != null) {
                animators.add(ObjectAnimator.ofFloat(translationView, View.TRANSLATION_Y, translation));
                actionModeTranslationView = translationView;
            }
            actionModeExtraView = extraView;
            actionModeShowingView = showingView;
            actionModeHidingViews = hidingViews;
            if (occupyStatusBar && actionModeTop != null && !SharedConfig.noStatusBar) {
                animators.add(ObjectAnimator.ofFloat(actionModeTop, View.ALPHA, 0.0f, 1.0f));
            }
            if (actionModeExtraView != null) {
                animators.add(ObjectAnimator.ofFloat(actionModeExtraView, View.TRANSLATION_Y, 0));
            }
            if (actionModeColor == 0) {
                if (!isSearchFieldVisible) {
                    if (titleTextView[0] != null) {
                        animators.add(ObjectAnimator.ofFloat(titleTextView[0], View.ALPHA, 0));
                    }
                    if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) {
                        animators.add(ObjectAnimator.ofFloat(subtitleTextView, View.ALPHA, 0));
                    }
                }
                if (menu != null) {
                    animators.add(ObjectAnimator.ofFloat(menu, View.ALPHA, 0));
                }
            }
            if (SharedConfig.noStatusBar) {
                final int color = actionModeColor == 0 ? actionBarColor : actionModeColor;
                if (color == 0) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needCheckSystemBarColors);
                } else if (ColorUtils.calculateLuminance(color) < 0.7f) {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), false);
                } else {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), true);
                }
            }
            if (actionModeAnimation != null) {
                actionModeAnimation.cancel();
            }
            actionModeAnimation = new AnimatorSet();
            actionModeAnimation.playTogether(animators);
            if (backgroundUpdateListener != null) {
                ValueAnimator alphaUpdate = ValueAnimator.ofFloat(0, 1);
                alphaUpdate.addUpdateListener(anm -> {
                    if (backgroundUpdateListener != null) {
                        backgroundUpdateListener.run();
                    }
                });
                actionModeAnimation.playTogether(alphaUpdate);
            }
            actionModeAnimation.setDuration(200);
            actionModeAnimation.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationStart(Animator animation) {
                    actionMode.setVisibility(VISIBLE);
                    if (occupyStatusBar && actionModeTop != null && !SharedConfig.noStatusBar) {
                        actionModeTop.setVisibility(VISIBLE);
                    }
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    if (actionModeAnimation != null && actionModeAnimation.equals(animation)) {
                        actionModeAnimation = null;
                        if (titleTextView[0] != null) {
                            titleTextView[0].setVisibility(INVISIBLE);
                        }
                        if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) {
                            subtitleTextView.setVisibility(INVISIBLE);
                        }
                        if (menu != null) {
                            menu.setVisibility(INVISIBLE);
                        }
                        if (actionModeHidingViews != null) {
                            for (int a = 0; a < actionModeHidingViews.length; a++) {
                                if (actionModeHidingViews[a] != null) {
                                    if (hideView == null || a >= hideView.length || hideView[a]) {
                                        actionModeHidingViews[a].setVisibility(INVISIBLE);
                                    }
                                }
                            }
                        }
                    }
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    if (actionModeAnimation != null && actionModeAnimation.equals(animation)) {
                        actionModeAnimation = null;
                    }
                }
            });
            actionModeAnimation.start();
            if (backButtonImageView != null) {
                Drawable drawable = backButtonImageView.getDrawable();
                if (drawable instanceof BackDrawable) {
                    ((BackDrawable) drawable).setRotation(1, true);
                }
                backButtonImageView.setBackgroundDrawable(Theme.createSelectorDrawable(itemsActionModeBackgroundColor));
            }
        } else {
            actionMode.setAlpha(1.0f);
            if (hidingViews != null) {
                for (int a = 0; a < hidingViews.length; a++) {
                    if (hidingViews[a] != null) {
                        hidingViews[a].setAlpha(0.0f);
                    }
                }
            }
            if (showingView != null) {
                showingView.setAlpha(1.0f);
            }
            if (translationView != null) {
                translationView.setTranslationY(translation);
                actionModeTranslationView = translationView;
            }
            actionModeExtraView = extraView;
            if (actionModeExtraView != null) {
                actionModeExtraView.setTranslationY(0);
            }
            actionModeShowingView = showingView;
            actionModeHidingViews = hidingViews;
            if (occupyStatusBar && actionModeTop != null && !SharedConfig.noStatusBar) {
                actionModeTop.setAlpha(1.0f);
            }
            if (SharedConfig.noStatusBar) {
                final int color = actionModeColor == 0 ? actionBarColor : actionModeColor;
                if (color == 0) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needCheckSystemBarColors);
                } else if (ColorUtils.calculateLuminance(color) < 0.7f) {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), false);
                } else {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), true);
                }
            }
            actionMode.setVisibility(VISIBLE);
            if (occupyStatusBar && actionModeTop != null && !SharedConfig.noStatusBar) {
                actionModeTop.setVisibility(VISIBLE);
            }
            if (titleTextView[0] != null) {
                titleTextView[0].setVisibility(INVISIBLE);
            }
            if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) {
                subtitleTextView.setVisibility(INVISIBLE);
            }
            if (menu != null) {
                menu.setVisibility(INVISIBLE);
            }
            if (actionModeHidingViews != null) {
                for (int a = 0; a < actionModeHidingViews.length; a++) {
                    if (actionModeHidingViews[a] != null) {
                        if (hideView == null || a >= hideView.length || hideView[a]) {
                            actionModeHidingViews[a].setVisibility(INVISIBLE);
                        }
                    }
                }
            }
            if (backButtonImageView != null) {
                Drawable drawable = backButtonImageView.getDrawable();
                if (drawable instanceof BackDrawable) {
                    ((BackDrawable) drawable).setRotation(1, false);
                }
                backButtonImageView.setBackgroundDrawable(Theme.createSelectorDrawable(itemsActionModeBackgroundColor));
            }
        }
    }

    public void hideActionMode() {
        if (actionMode == null || !actionModeVisible) {
            return;
        }
        actionMode.hideAllPopupMenus();
        actionModeVisible = false;
        checkMenuItemsWidth();
        ArrayList<Animator> animators = new ArrayList<>();
        animators.add(ObjectAnimator.ofFloat(actionMode, View.ALPHA, 0.0f));
        if (actionModeHidingViews != null) {
            for (int a = 0; a < actionModeHidingViews.length; a++) {
                if (actionModeHidingViews[a] != null) {
                    actionModeHidingViews[a].setVisibility(VISIBLE);
                    animators.add(ObjectAnimator.ofFloat(actionModeHidingViews[a], View.ALPHA, 1.0f));
                }
            }
        }
        if (actionModeTranslationView != null) {
            animators.add(ObjectAnimator.ofFloat(actionModeTranslationView, View.TRANSLATION_Y, 0.0f));
            actionModeTranslationView = null;
        }
        if (actionModeShowingView != null) {
            animators.add(ObjectAnimator.ofFloat(actionModeShowingView, View.ALPHA, 0.0f));
        }
        if (occupyStatusBar && actionModeTop != null && !SharedConfig.noStatusBar) {
            animators.add(ObjectAnimator.ofFloat(actionModeTop, View.ALPHA, 0.0f));
        }
        if (actionModeExtraView != null) {
            animators.add(ObjectAnimator.ofFloat(actionModeExtraView, View.TRANSLATION_Y, actionModeExtraView.getMeasuredHeight()));
        }
        if (!isSearchFieldVisible) {
            if (titleTextView[0] != null) {
                animators.add(ObjectAnimator.ofFloat(titleTextView[0], View.ALPHA, 1));
            }
            if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) {
                animators.add(ObjectAnimator.ofFloat(subtitleTextView, View.ALPHA, 1));
            }
        }
        if (menu != null) {
            animators.add(ObjectAnimator.ofFloat(menu, View.ALPHA, 1));
        }
        if (SharedConfig.noStatusBar) {
            if (actionBarColor == 0) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needCheckSystemBarColors);
            } else {
                if (ColorUtils.calculateLuminance(actionBarColor) < 0.7f) {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), false);
                } else {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), true);
                }
            }
        }
        if (actionModeAnimation != null) {
            actionModeAnimation.cancel();
        }
        actionModeAnimation = new AnimatorSet();
        actionModeAnimation.playTogether(animators);
        if (backgroundUpdateListener != null) {
            ValueAnimator alphaUpdate = ValueAnimator.ofFloat(0, 1);
            alphaUpdate.addUpdateListener(anm -> {
                if (backgroundUpdateListener != null) {
                    backgroundUpdateListener.run();
                }
            });
            actionModeAnimation.playTogether(alphaUpdate);
        }
        actionModeAnimation.setDuration(200);
        actionModeAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (actionModeAnimation != null && actionModeAnimation.equals(animation)) {
                    actionModeAnimation = null;
                    actionMode.setVisibility(INVISIBLE);
                    if (occupyStatusBar && actionModeTop != null && !SharedConfig.noStatusBar) {
                        actionModeTop.setVisibility(INVISIBLE);
                    }
                    if (actionModeExtraView != null) {
                        actionModeExtraView.setVisibility(INVISIBLE);
                    }
                }
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                if (actionModeAnimation != null && actionModeAnimation.equals(animation)) {
                    actionModeAnimation = null;
                }
            }
        });
        actionModeAnimation.start();
        if (!isSearchFieldVisible) {
            if (titleTextView[0] != null) {
                titleTextView[0].setVisibility(VISIBLE);
            }
            if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) {
                subtitleTextView.setVisibility(VISIBLE);
            }
        }
        if (menu != null) {
            menu.setVisibility(VISIBLE);
        }
        if (backButtonImageView != null) {
            Drawable drawable = backButtonImageView.getDrawable();
            if (drawable instanceof BackDrawable) {
                ((BackDrawable) drawable).setRotation(0, true);
            }
            backButtonImageView.setBackgroundDrawable(Theme.createSelectorDrawable(itemsBackgroundColor));
        }
    }

    public void showActionModeTop() {
        if (occupyStatusBar && actionModeTop == null) {
            actionModeTop = new View(getContext());
            ThemeBind.backgroundColor(actionModeTop, Theme.key_actionBarActionModeDefaultTop, resourcesProvider);
            addView(actionModeTop);
            FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) actionModeTop.getLayoutParams();
            layoutParams.height = getStatusBarInset();
            layoutParams.width = LayoutHelper.MATCH_PARENT;
            layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
            actionModeTop.setLayoutParams(layoutParams);
        }
    }

    public void setActionModeTopColor(int color) {
        if (actionModeTop != null) {
            ThemeBind.clear(actionModeTop);
            actionModeTop.setBackgroundColor(color);
        }
    }

    public void setSearchTextColor(int color, boolean placeholder) {
        if (menu != null) {
            menu.setSearchTextColor(color, placeholder);
        }
    }

    public void setSearchCursorColor(int color) {
        if (menu != null) {
            menu.setSearchCursorColor(color);
        }
    }

    public void setActionModeColor(int color) {
        if (actionMode != null) {
            ThemeBind.clear(actionMode);
            actionMode.setBackgroundColor(color);
        }
    }

    public void setActionModeOverrideColor(int color) {
        actionModeColor = color;
    }

    @Override
    public void setBackgroundColor(int color) {
        actionBarColor = color;
        if (!blurredBackground) {
            super.setBackgroundColor(materialActivityHeader || externalHeaderFade ? Color.TRANSPARENT : actionBarColor);
        }
        if (backButtonImageView != null) {
            Drawable drawable = backButtonImageView.getDrawable();
            if (drawable instanceof MenuDrawable) {
                ((MenuDrawable) drawable).setBackColor(color);
            }
        }
    }

    public int getBackgroundColor() {
        return actionBarColor;
    }

    /** ThemeBind: the color an action mode view keeps (it is not a real background while the bar is blurred) */
    int getActionModeColorFor(View view) {
        return actionMode != null && actionMode == view ? actionModeColor : 0;
    }

    boolean isActionModeView(View view) {
        return actionMode != null && actionMode == view;
    }

    public boolean isActionModeShowed() {
        return actionMode != null && actionModeVisible;
    }

    public boolean isActionModeShowed(String tag) {
        return actionMode != null && actionModeVisible && ((actionModeTag == null && tag == null) || (actionModeTag != null && actionModeTag.equals(tag)));
    }

    Runnable backgroundUpdateListener;
    AnimatorSet searchVisibleAnimator;

    public void listenToBackgroundUpdate(Runnable invalidate) {
        backgroundUpdateListener = invalidate;
    }

    protected boolean onSearchChangedIgnoreTitles() {
        return false;
    }

    public void onSearchFieldVisibilityChanged(boolean visible) {
        isSearchFieldVisible = visible;
        checkMenuItemsWidth();
        if (searchVisibleAnimator != null) {
            searchVisibleAnimator.cancel();
        }
        searchVisibleAnimator = new AnimatorSet();
        final ArrayList<View> viewsToHide = new ArrayList<>();

        final boolean ignoreTitles = onSearchChangedIgnoreTitles();
        if (!ignoreTitles) {
            if (titleTextView[0] != null) {
                viewsToHide.add(titleTextView[0]);
            }

            if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) {
                viewsToHide.add(subtitleTextView);
                subtitleTextView.setVisibility(visible ? INVISIBLE : VISIBLE);
            }
        }

        ValueAnimator alphaUpdate = ValueAnimator.ofFloat(searchFieldVisibleAlpha, visible ? 1f : 0f);
        alphaUpdate.addUpdateListener(anm -> {
            searchFieldVisibleAlpha = (float) anm.getAnimatedValue();

            if (glassMode && menu != null) {
                menu.setTranslationX(-lerp((float) dp(10), dp(5), searchFieldVisibleAlpha));
            }
            if (backgroundUpdateListener != null) {
                backgroundUpdateListener.run();
            }
        });
        searchVisibleAnimator.playTogether(alphaUpdate);

        for (int i = 0; i < viewsToHide.size(); i++) {
            View view = viewsToHide.get(i);
            if (!visible) {
                view.setVisibility(View.VISIBLE);
                view.setAlpha(0);
                view.setScaleX(0.95f);
                view.setScaleY(0.95f);
            }
            searchVisibleAnimator.playTogether(ObjectAnimator.ofFloat(view, View.ALPHA, visible ? 0f : 1f));
            searchVisibleAnimator.playTogether(ObjectAnimator.ofFloat(view, View.SCALE_Y, visible ? 0.95f : 1f));
            searchVisibleAnimator.playTogether(ObjectAnimator.ofFloat(view, View.SCALE_X, visible ? 0.95f : 1f));
        }
        if (avatarSearchImageView != null) {
            avatarSearchImageView.setVisibility(View.VISIBLE);
            searchVisibleAnimator.playTogether(ObjectAnimator.ofFloat(avatarSearchImageView, View.ALPHA, visible ? 1f : 0f));
        }
        centerScale = true;
        requestLayout();
        searchVisibleAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                for (int i = 0; i < viewsToHide.size(); i++) {
                    View view = viewsToHide.get(i);
                    if (visible) {
                        view.setVisibility(View.INVISIBLE);
                        view.setAlpha(0);
                    } else {
                        view.setAlpha(1f);
                    }
                }

                if (visible && !ignoreTitles) {
                    if (titleTextView[0] != null) {
                        titleTextView[0].setVisibility(View.GONE);
                    }
                    if (titleTextView[1] != null) {
                        titleTextView[1].setVisibility(View.GONE);
                    }
                }

                if (avatarSearchImageView != null) {
                    if (!visible) {
                        avatarSearchImageView.setVisibility(View.GONE);
                    }
                }
            }
        });

        searchVisibleAnimator.setDuration(150).start();

        if (backButtonImageView != null) {
            Drawable drawable = backButtonImageView.getDrawable();
            if (drawable instanceof MenuDrawable) {
                MenuDrawable menuDrawable = (MenuDrawable) drawable;
                menuDrawable.setRotateToBack(true);
                menuDrawable.setRotation(visible ? 1 : 0, true);
            }
        }
    }

    public void setInterceptTouches(boolean value) {
        interceptTouches = value;
    }

    public void setInterceptTouchEventListener(View.OnTouchListener listener) {
        interceptTouchEventListener = listener;
    }

    public void setExtraHeight(int value) {
        extraHeight = value;
        if (actionMode != null) {
            FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) actionMode.getLayoutParams();
            layoutParams.bottomMargin = extraHeight;
            actionMode.setLayoutParams(layoutParams);
        }
    }

    public int getExtraHeight() {
        return extraHeight;
    }

    public int getMeasuredHeightNoExtra() {
        return getMeasuredHeight() - extraHeight;
    }

    public void closeSearchField() {
        closeSearchField(true);
    }

    public zxc.iconic.xenon.helpers.PredictiveTabBack.Target getPredictiveSearchBackTarget() {
        if (!isSearchFieldVisible || menu == null || isActionModeShowed()
                || searchVisibleAnimator != null && searchVisibleAnimator.isRunning()) return null;
        ActionBarMenuItem search = null;
        for (int i = 0; i < menu.getChildCount(); i++) {
            View child = menu.getChildAt(i);
            if (child instanceof ActionBarMenuItem && ((ActionBarMenuItem) child).isSearchFieldVisible()) {
                search = (ActionBarMenuItem) child;
                break;
            }
        }
        if (search == null || search.getSearchContainer() == null
                || search.listener != null && (!search.listener.canCollapseSearch() || !search.listener.canToggleSearch())) return null;
        final ActionBarMenuItem item = search;
        final View field = item.getSearchContainer();
        final ArrayList<View> titles = new ArrayList<>();
        if (!onSearchChangedIgnoreTitles()) {
            if (titleTextView[0] != null) titles.add(titleTextView[0]);
            if (subtitleTextView != null && !TextUtils.isEmpty(subtitle)) titles.add(subtitleTextView);
        }
        final float originalAlpha = field.getAlpha(), originalSearch = searchFieldVisibleAlpha;
        final int[] visibility = new int[titles.size()];
        final float[] alpha = new float[titles.size()], scaleX = new float[titles.size()], scaleY = new float[titles.size()];
        for (int i = 0; i < titles.size(); i++) {
            View title = titles.get(i);
            visibility[i] = title.getVisibility();
            alpha[i] = title.getAlpha(); scaleX[i] = title.getScaleX(); scaleY[i] = title.getScaleY();
        }
        return new zxc.iconic.xenon.helpers.PredictiveTabBack.Target() {
            private boolean active;
            @Override public boolean begin() { active = true; return true; }
            @Override public void update(float progress) {
                if (!active) return;
                float p = Math.max(0, Math.min(1, progress));
                field.setAlpha(originalAlpha * (1 - p));
                searchFieldVisibleAlpha = originalSearch * (1 - p);
                for (View title : titles) {
                    title.setVisibility(View.VISIBLE);
                    title.setAlpha(p);
                    title.setScaleX(.95f + .05f * p);
                    title.setScaleY(.95f + .05f * p);
                }
                if (backgroundUpdateListener != null) backgroundUpdateListener.run();
                invalidate();
            }
            @Override public void end(boolean commit) {
                if (!active) return;
                active = false;
                if (commit) closeSearchField();
                if (commit && !isSearchFieldVisible) {
                    if (searchVisibleAnimator != null) searchVisibleAnimator.end();
                    if (item.searchContainerAnimator != null) item.searchContainerAnimator.end();
                } else {
                    field.setAlpha(originalAlpha);
                    searchFieldVisibleAlpha = originalSearch;
                    for (int i = 0; i < titles.size(); i++) {
                        View title = titles.get(i);
                        title.setVisibility(visibility[i]); title.setAlpha(alpha[i]);
                        title.setScaleX(scaleX[i]); title.setScaleY(scaleY[i]);
                    }
                }
                if (backgroundUpdateListener != null) backgroundUpdateListener.run();
                requestLayout();
                invalidate();
            }
        };
    }

    public void closeSearchField(boolean closeKeyboard) {
        if (!isSearchFieldVisible || menu == null) {
            return;
        }
        menu.closeSearchField(closeKeyboard);
    }

    public void openSearchField(String text, boolean animated) {
        if (menu == null || text == null) {
            return;
        }
        menu.openSearchField(!isSearchFieldVisible, !isSearchFieldVisible, text, animated);
    }

    public void openSearchField(boolean animated) {
        if (menu == null) {
            return;
        }
        menu.openSearchField(!isSearchFieldVisible, false, "", animated);
    }

    public void setSearchFilter(FiltersView.MediaFilterData filter) {
        if (menu != null) {
            menu.setFilter(filter);
        }
    }

    public void clearSearchFilters() {
        if (menu != null) {
            menu.clearSearchFilters();
        }
    }

    public void setSearchFieldText(String text) {
        menu.setSearchFieldText(text);
    }

    public void onSearchPressed() {
        menu.onSearchPressed();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (backButtonImageView != null) {
            backButtonImageView.setEnabled(enabled);
        }
        if (menu != null) {
            menu.setEnabled(enabled);
        }
        if (actionMode != null) {
            actionMode.setEnabled(enabled);
        }
    }

    @Override
    public void requestLayout() {
        if (ignoreLayoutRequest) {
            return;
        }
        super.requestLayout();
    }

    @Override
    public void onViewAdded(View child) {
        super.onViewAdded(child);
    }

    private int additionalTextLeft;

    public void setAdditionalTextLeft(int x) {
        additionalTextLeft = x;
    }


    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int actionBarHeight = getCurrentActionBarHeight();
        int actionBarHeightSpec = MeasureSpec.makeMeasureSpec(actionBarHeight, MeasureSpec.EXACTLY);

        ignoreLayoutRequest = true;
        if (actionModeTop != null) {
            FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) actionModeTop.getLayoutParams();
            layoutParams.height = getStatusBarInset();
        }
        if (actionMode != null) {
            actionMode.setPadding(0, occupyStatusBar ? getStatusBarInset() : 0, 0, 0);
        }
        ignoreLayoutRequest = false;

        setMeasuredDimension(width, actionBarHeight + (occupyStatusBar ? getStatusBarInset() : 0) + extraHeight);

        int textLeft;
        if (backButtonImageView != null && backButtonImageView.getVisibility() != GONE) {
            backButtonImageView.measure(MeasureSpec.makeMeasureSpec(dp(54) + getChatBackExtraWidth(), MeasureSpec.EXACTLY), actionBarHeightSpec);
            textLeft = dp(materialActivityHeader ? 80 : AndroidUtilities.isTablet() ? 80 : 72);
        } else {
            textLeft = dp(AndroidUtilities.isTablet() ? 26 : 18);
        }
        // textLeft += additionalTextLeft;

        if (menu != null && menu.getVisibility() != GONE) {
            int menuWidth;
            boolean searchFieldIsVisible = menu.searchFieldVisible();
            if (searchFieldIsVisible && !this.isSearchFieldVisible) {
                menuWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST);
                menu.measure(menuWidth, actionBarHeightSpec);
                int itemsWidth = menu.getItemsMeasuredWidth(true);
                menuWidth = MeasureSpec.makeMeasureSpec(width - dp(menuOccupyBack ? 0 : AndroidUtilities.isTablet() ? 74 : 66) + menu.getItemsMeasuredWidth(true), MeasureSpec.EXACTLY);
                if (!isMenuOffsetSuppressed) {
                    menu.translateXItems(-itemsWidth);
                }
            } else if (isSearchFieldVisible) {
                menuWidth = MeasureSpec.makeMeasureSpec(width - dp(menuOccupyBack ? 0 : AndroidUtilities.isTablet() ? 74 : 66), MeasureSpec.EXACTLY);
                if (!isMenuOffsetSuppressed) {
                    menu.translateXItems(0);
                }
            } else {
                menuWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST);
                if (!isMenuOffsetSuppressed) {
                    menu.translateXItems(0);
                }
            }
            menu.measure(menuWidth, actionBarHeightSpec);

        }

        for (int i = 0; i < 2; i++) {
            if (titleTextView[0] != null && titleTextView[0].getVisibility() != GONE || subtitleTextView != null && subtitleTextView.getVisibility() != GONE) {
                int menuWidth = menu != null ? menu.getMeasuredWidth() : 0;
                int availableWidth;
                if (centerTitleAndGlass) {
                    int sideInset = Math.max(textLeft, menuWidth + dp(16) + titleRightMargin);
                    availableWidth = width - sideInset * 2;
                } else {
                    availableWidth = width - menuWidth - dp(16) - textLeft - titleRightMargin;
                }
                availableWidth = Math.max(availableWidth, 0);

                if (((fromBottom && i == 0) || (!fromBottom && i == 1)) && overlayTitleAnimation && titleAnimationRunning) {
                    titleTextView[i].setTextSize(glassMode ? 17 : !AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 18 : 20);
                } else {
                    if (titleTextView[0] != null && titleTextView[0].getVisibility() != GONE && subtitleTextView != null && subtitleTextView.getVisibility() != GONE) {
                        if (titleTextView[i] != null) {
                            titleTextView[i].setTextSize(glassMode ? 17 : AndroidUtilities.isTablet() ? 20 : 18);
                        }
                        subtitleTextView.setTextSize(AndroidUtilities.isTablet() ? 16 : 14);
                        if (additionalSubtitleTextView != null) {
                            additionalSubtitleTextView.setTextSize(AndroidUtilities.isTablet() ? 16 : 14);
                        }
                    } else {
                        if (titleTextView[i] != null && titleTextView[i].getVisibility() != GONE) {
                            titleTextView[i].setTextSize(glassMode ? 17 : !AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 18 : 20);
                        }
                        if (subtitleTextView != null && subtitleTextView.getVisibility() != GONE) {
                            subtitleTextView.setTextSize(!AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 14 : 16);
                        }
                        if (additionalSubtitleTextView != null) {
                            additionalSubtitleTextView.setTextSize(!AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 14 : 16);
                        }
                    }
                }

                if (titleTextView[i] != null && titleTextView[i].getVisibility() != GONE) {
                    if (materialActivityHeader) titleTextView[i].setTextSize(24);
                    titleTextView[i].measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(dp(materialActivityHeader ? 32 : 24) + titleTextView[i].getPaddingTop() + titleTextView[i].getPaddingBottom(), MeasureSpec.AT_MOST));
                    if (centerScale) {
                        CharSequence text = titleTextView[i].getText();
                        titleTextView[i].setPivotX(titleTextView[i].getTextPaint().measureText(text, 0, text.length()) / 2f);
                        titleTextView[i].setPivotY((dp(24) >> 1));
                    } else {
                        titleTextView[i].setPivotX(0);
                        titleTextView[i].setPivotY(0);
                    }
                }
                if (subtitleTextView != null && subtitleTextView.getVisibility() != GONE) {
                    subtitleTextView.measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(dp(20), MeasureSpec.AT_MOST));
                }
                if (additionalSubTitleOverlayContainer != null) {
                    additionalSubTitleOverlayContainer.measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
                }
                if (additionalSubtitleTextView != null && additionalSubtitleTextView.getVisibility() != GONE) {
                    additionalSubtitleTextView.measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(dp(20), MeasureSpec.AT_MOST));
                }
            }
        }

        if (avatarSearchImageView != null) {
            avatarSearchImageView.measure(
                    MeasureSpec.makeMeasureSpec(dp(42), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(dp(42), MeasureSpec.EXACTLY)
            );
        }

        int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE || child == titleTextView[0] || child == titleTextView[1] || child == additionalSubTitleOverlayContainer || child == subtitleTextView || child == menu || child == backButtonImageView || child == additionalSubtitleTextView || child == avatarSearchImageView) {
                continue;
            }
            int badgeSpace = child instanceof ChatAvatarContainer && chatAvatarContainer == null ? getChatBackExtraWidth() : 0;
            measureChildWithMargins(child, widthMeasureSpec, badgeSpace, MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY), 0);
        }
    }

    public void setMenuOffsetSuppressed(boolean menuOffsetSuppressed) {
        isMenuOffsetSuppressed = menuOffsetSuppressed;
    }

    int prevWidth;

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int additionalTop = occupyStatusBar ? getStatusBarInset() : 0;
        if (prevWidth != getMeasuredWidth()) {
            prevWidth = getMeasuredWidth();
            checkAvatarContainerWidth(animatorAvatarContainerWidth.isAnimating());
        }

        int textLeft;
        if (backButtonImageView != null && backButtonImageView.getVisibility() != GONE) {
            backButtonImageView.layout(0, additionalTop, backButtonImageView.getMeasuredWidth(), additionalTop + backButtonImageView.getMeasuredHeight());
            textLeft = materialActivityHeader ? dp(80) : glassMode ? dp(76) : dp(AndroidUtilities.isTablet() ? 80 : 72);
        } else {
            textLeft = glassMode ? dp(24) : dp(AndroidUtilities.isTablet() ? 26 : 18);
        }
        textLeft += additionalTextLeft;

        if (menu != null && menu.getVisibility() != GONE) {
            int menuLeft = menu.searchFieldVisible() ? dp(menuOccupyBack ? 0 : AndroidUtilities.isTablet() ? 74 : 66) : (getMeasuredWidth()) - menu.getMeasuredWidth();
            menu.layout(menuLeft, additionalTop, menuLeft + menu.getMeasuredWidth(), additionalTop + menu.getMeasuredHeight());
            if (hasPlainButtonCircles() && !menu.searchFieldVisible()) {
                float rightmostCenter = Float.NEGATIVE_INFINITY;
                for (int i = 0; i < menu.getChildCount(); i++) {
                    View item = menu.getChildAt(i);
                    if (item instanceof ActionBarMenuItem && item.getVisibility() == VISIBLE && item.getAlpha() > 0f) {
                        rightmostCenter = Math.max(rightmostCenter, item.getX() + item.getWidth() / 2f);
                    }
                }
                if (rightmostCenter != Float.NEGATIVE_INFINITY) {
                    menu.offsetLeftAndRight(Math.round(getWidth() - dp(materialActivityHeader ? 44 : 35) - menu.getX() - rightmostCenter));
                }
            }
        }

        for (int i = 0; i < 2; i++) {
            if (titleTextView[i] != null && titleTextView[i].getVisibility() != GONE) {
                int textTop;
                if (((fromBottom && i == 0) || (!fromBottom && i == 1)) && overlayTitleAnimation && titleAnimationRunning) {
                    textTop = (getCurrentActionBarHeight() - titleTextView[i].getTextHeight()) / 2;
                } else {
                    if ((subtitleTextView != null && subtitleTextView.getVisibility() != GONE)) {
                        textTop = (getCurrentActionBarHeight() / 2 - titleTextView[i].getTextHeight()) / 2 + dp(2) + dp(!AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 2 : 3);
                    } else {
                        textTop = (getCurrentActionBarHeight() - titleTextView[i].getTextHeight()) / 2;
                    }
                }
                int titleLeft = centerTitleAndGlass ? (getMeasuredWidth() - titleTextView[i].getMeasuredWidth()) / 2 : textLeft;
                titleTextView[i].layout(titleLeft, additionalTop + textTop - titleTextView[i].getPaddingTop(), titleLeft + titleTextView[i].getMeasuredWidth(), additionalTop + textTop + titleTextView[i].getTextHeight() - titleTextView[i].getPaddingTop() + titleTextView[i].getPaddingBottom());
            }
        }
        if (additionalSubTitleOverlayContainer != null) {
            int textTop = getCurrentActionBarHeight() / 2 + (getCurrentActionBarHeight() / 2 - additionalSubTitleOverlayContainer.getMeasuredHeight()) / 2 - dp(2);
            additionalSubTitleOverlayContainer.layout(textLeft, additionalTop + textTop, textLeft + additionalSubTitleOverlayContainer.getMeasuredWidth(), additionalTop + textTop + additionalSubTitleOverlayContainer.getMeasuredHeight());
        }
        if (subtitleTextView != null && subtitleTextView.getVisibility() != GONE) {
            int textTop = getCurrentActionBarHeight() / 2 + (getCurrentActionBarHeight() / 2 - subtitleTextView.getTextHeight()) / 2 - dp(2);
            int titleLeft = centerTitleAndGlass ? (getMeasuredWidth() - subtitleTextView.getMeasuredWidth()) / 2 : textLeft;
            subtitleTextView.layout(titleLeft, additionalTop + textTop, titleLeft + subtitleTextView.getMeasuredWidth(), additionalTop + textTop + subtitleTextView.getTextHeight());
        }

        if (additionalSubtitleTextView != null && additionalSubtitleTextView.getVisibility() != GONE) {
            int textTop = getCurrentActionBarHeight() / 2 + (getCurrentActionBarHeight() / 2 - additionalSubtitleTextView.getTextHeight()) / 2 - dp(!AndroidUtilities.isTablet() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? 1 : 1);
            additionalSubtitleTextView.layout(textLeft, additionalTop + textTop, textLeft + additionalSubtitleTextView.getMeasuredWidth(), additionalTop + textTop + additionalSubtitleTextView.getTextHeight());
        }

        if (avatarSearchImageView != null) {
            avatarSearchImageView.layout(
                    dp(56 + 8),
                    additionalTop + (getCurrentActionBarHeight() - avatarSearchImageView.getMeasuredHeight()) / 2,
                    dp(56 + 8) + avatarSearchImageView.getMeasuredWidth(),
                    additionalTop + (getCurrentActionBarHeight() + avatarSearchImageView.getMeasuredHeight()) / 2
            );
        }

        int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE || child == titleTextView[0] || child == titleTextView[1] || child == additionalSubTitleOverlayContainer || child == subtitleTextView || child == menu || child == backButtonImageView || child == additionalSubtitleTextView || child == avatarSearchImageView) {
                continue;
            }

            LayoutParams lp = (LayoutParams) child.getLayoutParams();

            int width = child.getMeasuredWidth();
            int height = child.getMeasuredHeight();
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
                    childLeft = (getMeasuredWidth() - width) / 2 + lp.leftMargin - lp.rightMargin;
                    break;
                case Gravity.RIGHT:
                    childLeft = getMeasuredWidth() - width - lp.rightMargin;
                    if (hasPlainButtonCircles() && !isSearchFieldVisible
                            && child instanceof android.widget.ImageView) {
                        // Media's search/options icons overlay a menu placeholder.
                        // Align them to that circle, not the old 24dp edge inset.
                        childLeft = getMeasuredWidth() - dp(35) - width / 2;
                    }
                    break;
                case Gravity.LEFT:
                default:
                    childLeft = lp.leftMargin;
                    if (child instanceof ChatAvatarContainer && chatAvatarContainer == null) childLeft += getChatBackExtraWidth();
            }

            if (child == navigationButtonOverlay && hasPlainButtonCircles() && !isSearchFieldVisible
                    && navigationButtonOverlayAnchor != null) {
                float center = navigationButtonOverlayAnchor.getX() + navigationButtonOverlayAnchor.getWidth() / 2f;
                View ancestor = navigationButtonOverlayAnchor;
                while (ancestor.getParent() instanceof View && ancestor.getParent() != this) {
                    ancestor = (View) ancestor.getParent();
                    center += ancestor.getX();
                }
                childLeft = Math.round(center - width / 2f);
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
            child.layout(childLeft, childTop, childLeft + width, childTop + height);
        }
        if (isCenterTitle) {
            updateCenteredTitle(centeredTitleLaidOut && !centeredOverlayTitleLayoutPending
                    && (centerTitleFreeSpace || centerTitleAnimator != null && centerTitleAnimator.isRunning()));
        }
        centeredOverlayTitleLayoutPending = false;
        centeredTitleLaidOut = true;
    }

    public void onMenuButtonPressed() {
        if (isActionModeShowed()) {
            return;
        }
        if (menu != null) {
            menu.onMenuButtonPressed();
        }
    }

    public void onResume() {
        resumed = true;
        updateAttachState();
    }

    protected void onPause() {
        resumed = false;
        updateAttachState();
        if (menu != null) {
            menu.hideAllPopupMenus();
        }
    }

    public void setAllowOverlayTitle(boolean value) {
        allowOverlayTitle = value;
    }

    public void setTitleActionRunnable(Runnable action) {
        lastRunnable = titleActionRunnable = action;
    }

    boolean overlayTitleAnimationInProgress;

    public void setTitleOverlayText(String title, int titleId, Runnable action) {
        if (!allowOverlayTitle || parentFragment.parentLayout == null) {
            return;
        }
        overlayTitleToSet[0] = title;
        overlayTitleToSet[1] = titleId;
        overlayTitleToSet[2] = action;
        if (overlayTitleAnimationInProgress) {
            return;
        }
        if (lastOverlayTitle == null && title == null || (lastOverlayTitle != null && lastOverlayTitle.equals(title))) {
            return;
        }
        lastOverlayTitle = title;

        if (additionalSubTitleOverlayContainer != null) {
            final CharSequence textToSet;
            if (titleId == R.string.ConnectingToProxyWithDots) {
                textToSet = AndroidUtilities.replaceArrows(getString(R.string.TitleSetupProxy), true, dp(8f / 3f), dp(2));
            } else {
                textToSet = null;
            }
            additionalSubTitleOverlayContainer.setText(textToSet, true);
        }


        CharSequence textToSet = title != null ? LocaleController.getString(title, titleId) : lastTitle;
        Drawable rightDrawableToSet = title != null ? null : lastRightDrawable;
        boolean ellipsize = false;
        if (title != null) {
            int index = TextUtils.indexOf(textToSet, "...");
            if (index >= 0) {
                SpannableString spannableString = SpannableString.valueOf(textToSet);
                ellipsizeSpanAnimator.wrap(spannableString, index);
                textToSet = spannableString;
                ellipsize = true;
            }
        }
        titleOverlayShown = title != null;
        if ((textToSet != null && titleTextView[0] == null) || getMeasuredWidth() == 0 || (titleTextView[0] != null && titleTextView[0].getVisibility() != View.VISIBLE)) {
            createTitleTextView(0);
            if (supportsHolidayImage) {
                titleTextView[0].invalidate();
                invalidate();
            }
            titleTextView[0].setText(textToSet);
            titleTextView[0].setDrawablePadding(dp(4));
            titleTextView[0].setRightDrawable(rightDrawableToSet);
            titleTextView[0].setRightDrawableOnClick(rightDrawableOnClickListener);
            if (rightDrawableToSet instanceof AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) {
                ((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) rightDrawableToSet).setParentView(titleTextView[0]);
            }
            if (ellipsize) {
                ellipsizeSpanAnimator.addView(titleTextView[0]);
            } else {
                ellipsizeSpanAnimator.removeView(titleTextView[0]);
            }
        } else if (titleTextView[0] != null) {
            titleTextView[0].animate().cancel();
            if (titleTextView[1] != null) {
                titleTextView[1].animate().cancel();
            }
            if (titleTextView[1] == null) {
                createTitleTextView(1);
            }
            titleTextView[1].setText(textToSet);
            titleTextView[1].setDrawablePadding(dp(4));
            titleTextView[1].setRightDrawable(rightDrawableToSet);
            titleTextView[1].setRightDrawableOnClick(rightDrawableOnClickListener);
            if (rightDrawableToSet instanceof AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) {
                ((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) rightDrawableToSet).setParentView(titleTextView[1]);
            }
            if (ellipsize) {
                ellipsizeSpanAnimator.addView(titleTextView[1]);
            }
            overlayTitleAnimationInProgress = true;
            if (centerTitleAnimator != null) {
                centerTitleAnimator.cancel();
                centerTitleAnimator = null;
            }
            // the new title keeps the alpha the title had, e.g. hidden under the topics opened in the side panel
            final float titleAlpha = adaptiveBackgroundHideTitle ? 1.0f - onTopAnimated : titleTextView[0].getAlpha();
            SimpleTextView tmp = titleTextView[1];
            titleTextView[1] = titleTextView[0];
            titleTextView[0] = tmp;
            titleTextView[0].setAlpha(0);
            titleTextView[0].setTranslationY(-dp(20));
            titleTextView[0].animate()
                    .alpha(titleAlpha)
                    .translationY(0)
                    .setDuration(220).start();
            ViewPropertyAnimator animator = titleTextView[1].animate()
                    .alpha(0);
            if (subtitleTextView == null) {
                animator.translationY(dp(20));
            } else {
                animator.scaleY(0.7f).scaleX(0.7f);
            }
            requestLayout();
            centerScale = true;
            animator.setDuration(220).setListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (titleTextView[1] != null && titleTextView[1].getParent() != null) {
                        ViewGroup viewGroup = (ViewGroup) titleTextView[1].getParent();
                        viewGroup.removeView(titleTextView[1]);
                    }
                    ellipsizeSpanAnimator.removeView(titleTextView[1]);
                    titleTextView[1] = null;
                    overlayTitleAnimationInProgress = false;
                    setTitleOverlayText((String) overlayTitleToSet[0], (int) overlayTitleToSet[1], (Runnable) overlayTitleToSet[2]);
                }
            }).start();
        }
        titleActionRunnable = action != null ? action : lastRunnable;
        // Keep this pending until layout, even if the overlay animation finishes in the background.
        centeredOverlayTitleLayoutPending = true;
        requestLayout();
    }

    public boolean isSearchFieldVisible() {
        return isSearchFieldVisible;
    }

    /** The status bar's height of the bar's own window (a sheet's) when it has insets of its own; -1: the app's. */
    private int statusBarInsetOverride = -1;

    public void setStatusBarInsetOverride(int inset) {
        if (statusBarInsetOverride != inset) {
            statusBarInsetOverride = inset;
            if (actionMode != null) {
                actionMode.setPadding(0, occupyStatusBar ? getStatusBarInset() : 0, 0, 0);
            }
            requestLayout();
        }
    }

    protected int getStatusBarInset() {
        return statusBarInsetOverride >= 0 ? statusBarInsetOverride : AndroidUtilities.statusBarHeight;
    }

    public void setOccupyStatusBar(boolean value) {
        occupyStatusBar = value;
        if (actionMode != null) {
            actionMode.setPadding(0, occupyStatusBar ? getStatusBarInset() : 0, 0, 0);
        }
    }

    public boolean getOccupyStatusBar() {
        return occupyStatusBar;
    }

    public void setItemsBackgroundColor(int color, boolean isActionMode) {
        if (isActionMode) {
            itemsActionModeBackgroundColor = color;
            if (actionModeVisible) {
                if (backButtonImageView != null) {
                    backButtonImageView.setBackgroundDrawable(Theme.createSelectorDrawable(itemsActionModeBackgroundColor));
                }
            }
            if (actionMode != null) {
                actionMode.updateItemsBackgroundColor();
            }
        } else {
            itemsBackgroundColor = color;
            if (backButtonImageView != null) {
                backButtonImageView.setBackgroundDrawable(Theme.createSelectorDrawable(itemsBackgroundColor));
            }
            if (menu != null) {
                menu.updateItemsBackgroundColor();
            }
        }
    }

    public void setItemsColor(int color, boolean isActionMode) {
        if (isActionMode) {
            itemsActionModeColor = color;
            if (actionMode != null) {
                actionMode.updateItemsColor();
            }
            if (backButtonImageView != null) {
                Drawable drawable = backButtonImageView.getDrawable();
                if (drawable instanceof BackDrawable) {
                    ((BackDrawable) drawable).setRotatedColor(color);
                } else if (drawable instanceof BitmapDrawable || drawable instanceof VectorDrawable) {
                    backButtonImageView.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
                }
            }
        } else {
            itemsColor = color;
            if (backButtonImageView != null) {
                if (itemsColor != 0) {
                    Drawable drawable = backButtonImageView.getDrawable();
                    if (drawable instanceof BackDrawable) {
                        ((BackDrawable) drawable).setColor(color);
                    } else if (drawable instanceof MenuDrawable) {
                        ((MenuDrawable) drawable).setIconColor(color);
                    } else if (drawable instanceof BitmapDrawable || drawable instanceof VectorDrawable) {
                        backButtonImageView.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
                    }
                }
            }
            if (menu != null) {
                menu.updateItemsColor();
            }
        }

        if (backButtonImageView != null && mAlwaysApplyColorFilterToBackButton) {
            backButtonImageView.setColorFilter(new PorterDuffColorFilter(itemsColor, PorterDuff.Mode.SRC_IN));
        }
    }

    public void setCastShadows(boolean value) {
        if (castShadows != value && getParent() instanceof View) {
            ((View) getParent()).invalidate();
            invalidate();
        }
        castShadows = value;
    }

    public void setShadowAlpha(int alpha) {
        if (this.shadowAlpha == alpha) return;
        if (getParent() instanceof View) {
            ((View) getParent()).invalidate();
            invalidate();
        }
        this.shadowAlpha = alpha;
    }

    public int getShadowAlpha() {
        return shadowAlpha;
    }

    public boolean getCastShadows() {
        return castShadows;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (fadeButtonGlass != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) fadeButtonGlass.observeTouch(ev);
        // Custom glass pill only gates touches while it is actually on screen.
        // When search / action mode is open, stock hides the avatar container and
        // the pill geometry changes, so the bounds check must not swallow touches
        // meant for the search field, menu or back button (e.g. taps on the chat
        // title area while searching were silently dropped).
        if (!materialActivityHeader && !externalHeaderFade && !hasPlainButtonCircles()
                && chatAvatarContainer != null && glassMode && chatAvatarContainer.getVisibility() == VISIBLE && !isSearchFieldVisible && !actionModeVisible && searchFactor <= 0f && getActionModeFactor() <= 0f) {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                final int x = (int) ev.getX();
                final int y = (int) ev.getY();
                View child = findChildUnder(this, x, y, chatAvatarContainer);
                if (child == null) {
                    child = findChildUnder(this, x, y, null);
                }
                if (child == chatAvatarContainer) {
                    if (!LiquidTouchDispatcher.isDispatchingControls()) observeLiquidTouch(ev);
                    boolean handled = super.dispatchTouchEvent(ev);
                    if (!LiquidTouchDispatcher.isDispatchingControls() && !handled) resetLiquidTouch();
                    return handled;
                }

                boolean contains = false;
                contains |= glassDrawable != null && glassDrawable.getBounds().contains(x, y);
                if (child != null && child != chatAvatarContainer) {
                    contains |= glassDrawableBack != null && glassDrawableBack.getBounds().contains(x, y);
                    contains |= glassDrawableMenu != null && glassDrawableMenu.getBounds().contains(x, y);
                }

                if (!contains) {
                    return false;
                }
            }
        }

        if (!LiquidTouchDispatcher.isDispatchingControls()) observeLiquidTouch(ev);
        boolean handled = super.dispatchTouchEvent(ev);
        if (!LiquidTouchDispatcher.isDispatchingControls() && !handled) resetLiquidTouch();
        return handled;
    }

    public static View findChildUnder(ViewGroup parent, float x, float y, View exclude) {
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View child = parent.getChildAt(i);

            if (child.getVisibility() != View.VISIBLE || child == exclude) continue;

            if (x >= child.getX() && x <= (child.getX() + child.getWidth())
                    && y >= child.getTop() && y <= child.getBottom()) {
                return child;
            }
        }
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (forceSkipTouches) {
            return false;
        }
        return super.onTouchEvent(event) || interceptTouches;
    }

    public static int getCurrentActionBarHeight() {
        if (AndroidUtilities.isTablet()) {
            // not lower in the landscape: the glass buttons (46dp) are as far from the top as from the side (6dp)
            return dp(46 + 6 * 2);
        } else if (AndroidUtilities.displaySize.x > AndroidUtilities.displaySize.y) {
            return dp(48);
        } else {
            return dp(56);
        }
    }

    public void setTitleAnimated(CharSequence title, boolean fromBottom, long duration) {
        setTitleAnimated(title, fromBottom, duration, null);
    }

    public void setTitleAnimated(CharSequence title, boolean fromBottom, long duration, Interpolator interpolator) {
        if (titleTextView[0] == null || title == null) {
            setTitle(title);
            return;
        }
        boolean crossfade = overlayTitleAnimation && !TextUtils.isEmpty(subtitle);
        if (crossfade) {
            if (subtitleTextView.getVisibility() != View.VISIBLE) {
                subtitleTextView.setVisibility(View.VISIBLE);
                subtitleTextView.setAlpha(0);
            }
            subtitleTextView.animate().alpha(fromBottom ? 0 : 1f).setDuration(220).start();
        }
        if (titleTextView[1] != null) {
            if (titleTextView[1].getParent() != null) {
                ViewGroup viewGroup = (ViewGroup) titleTextView[1].getParent();
                viewGroup.removeView(titleTextView[1]);
            }
            titleTextView[1] = null;
        }
        titleTextView[1] = titleTextView[0];
        titleTextView[0] = null;
        setTitle(title);
        this.fromBottom = fromBottom;
        titleTextView[0].setAlpha(0);
        if (!crossfade) {
            titleTextView[0].setTranslationY(fromBottom ? dp(20) : -dp(20));
        }
        ViewPropertyAnimator a1 = titleTextView[0].animate().alpha(1f).translationY(0).setDuration(duration);
        if (interpolator != null) {
            a1.setInterpolator(interpolator);
        }
        a1.start();

        titleAnimationRunning = true;
        ViewPropertyAnimator a = titleTextView[1].animate().alpha(0);
        if (!crossfade) {
            a.translationY(fromBottom ? -dp(20) : dp(20));
        }
        if (interpolator != null) {
            a.setInterpolator(interpolator);
        }
        a.setDuration(duration).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (titleTextView[1] != null && titleTextView[1].getParent() != null) {
                    ViewGroup viewGroup = (ViewGroup) titleTextView[1].getParent();
                    viewGroup.removeView(titleTextView[1]);
                }
                titleTextView[1] = null;
                titleAnimationRunning = false;

                if (crossfade && fromBottom) {
                    subtitleTextView.setVisibility(View.GONE);
                }

                requestLayout();
            }
        }).start();
        requestLayout();
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        updateAttachState();
        if (SharedConfig.noStatusBar && actionModeVisible) {
            final int color = actionModeColor == 0 ? actionBarColor : actionModeColor;
            if (color == 0) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needCheckSystemBarColors);
            } else if (ColorUtils.calculateLuminance(color) < 0.7f) {
                AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), false);
            } else {
                AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), true);
            }
        }
        if (lastRightDrawable instanceof AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) {
            ((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) lastRightDrawable).setParentView(titleTextView[0]);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        resetLiquidTouch();
        liquidPressAnimations.restore();
        super.onDetachedFromWindow();
        if (centerTitleAnimator != null) {
            centerTitleAnimator.cancel();
            centerTitleAnimator = null;
        }
        attached = false;
        updateAttachState();
        if (SharedConfig.noStatusBar && actionModeVisible) {
            if (actionBarColor == 0 || actionModeColor == 0) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needCheckSystemBarColors);
            } else {
                if (ColorUtils.calculateLuminance(actionBarColor) < 0.7f) {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), false);
                } else {
                    AndroidUtilities.setLightStatusBar(((Activity) getContext()).getWindow(), true);
                }
            }
        }
        if (lastRightDrawable instanceof AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) {
            ((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) lastRightDrawable).setParentView(null);
        }
    }

    private void updateAttachState() {
        boolean attachState = attached && resumed;
        if (this.attachState != attachState) {
            this.attachState = attachState;
            if (attachState) {
                ellipsizeSpanAnimator.onAttachedToWindow();
            } else {
                ellipsizeSpanAnimator.onDetachedFromWindow();
            }
        }
    }

    public ActionBarMenu getActionMode() {
        return actionMode;
    }

    public void setOverlayTitleAnimation(boolean ovelayTitleAnimation) {
        this.overlayTitleAnimation = ovelayTitleAnimation;
    }

    public void beginDelayedTransition() {
        if (!LocaleController.isRTL) {
            TransitionSet transitionSet = new TransitionSet();
            transitionSet.setOrdering(TransitionSet.ORDERING_TOGETHER);
            transitionSet.addTransition(new Fade());
            transitionSet.addTransition(new ChangeBounds() {


                public void captureStartValues(TransitionValues transitionValues) {
                    super.captureStartValues(transitionValues);
                    if (transitionValues.view instanceof SimpleTextView) {
                        float textSize = ((SimpleTextView) transitionValues.view).getTextPaint().getTextSize();
                        transitionValues.values.put("text_size", textSize);
                    }
                }

                public void captureEndValues(TransitionValues transitionValues) {
                    super.captureEndValues(transitionValues);
                    if (transitionValues.view instanceof SimpleTextView) {
                        float textSize= ((SimpleTextView) transitionValues.view).getTextPaint().getTextSize();
                        transitionValues.values.put("text_size", textSize);
                    }
                }

                @Override
                public Animator createAnimator(ViewGroup sceneRoot, TransitionValues startValues, TransitionValues endValues) {
                    if (startValues != null && startValues.view instanceof SimpleTextView) {
                        AnimatorSet animatorSet = new AnimatorSet();
                        if (startValues != null && endValues != null) {
                            Animator animator = super.createAnimator(sceneRoot, startValues, endValues);
                            float s = (float) startValues.values.get("text_size") / (float) endValues.values.get("text_size");
                            startValues.view.setScaleX(s);
                            startValues.view.setScaleY(s);
                            if (animator != null) {
                                animatorSet.playTogether(animator);
                            }
                        }
                        animatorSet.playTogether(ObjectAnimator.ofFloat(startValues.view, SCALE_X, 1f));
                        animatorSet.playTogether(ObjectAnimator.ofFloat(startValues.view, SCALE_Y, 1f));
                        animatorSet.addListener(new AnimatorListenerAdapter() {

                            @Override
                            public void onAnimationStart(Animator animation) {
                                super.onAnimationStart(animation);
                                startValues.view.setLayerType(LAYER_TYPE_HARDWARE, null);
                            }

                            @Override
                            public void onAnimationEnd(Animator animation) {
                                super.onAnimationEnd(animation);
                                startValues.view.setLayerType(LAYER_TYPE_NONE, null);
                            }
                        });
                        return animatorSet;
                    } else {
                        return super.createAnimator(sceneRoot, startValues, endValues);
                    }
                }
            });
            centerScale = false;
            transitionSet.setDuration(220);
            transitionSet.setInterpolator(CubicBezierInterpolator.DEFAULT);
            TransitionManager.beginDelayedTransition(this, transitionSet);
        }
    }

    private int getThemedColor(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    public void setDrawBlurBackground(SizeNotifierFrameLayout contentView) {
        blurredBackground = true;
        this.contentView = contentView;
        contentView.blurBehindViews.add(this);
        setBackground(null);
    }

    private boolean doNotDrawChild;

    /**
     * The visible glass pill of the title (the chat's avatar and name) as last drawn, in this bar's coordinates: what a
     * screen opened from the title grows out of (BotProfileWidgetActivity). False when the bar draws none.
     */
    public boolean getCenterGlassRect(Rect out) {
        if (glassDrawable == null || glassOnlyBack || !drawGlassTitle) {
            return false;
        }
        glassDrawable.getBoundsWithPaddingInset(out);
        return out.width() > 0 && out.height() > 0;
    }

    public void setSkipDrawChild(boolean skip) {
        if (doNotDrawChild != skip) {
            doNotDrawChild = skip;
            invalidate();
        }
    }

    private float searchFactor;

    public void setSearchFactor(float factor) {
        if (searchFactor != factor) {
            searchFactor = factor;
            // Child display lists also depend on search state (spring transforms
            // and detached avatar anchoring), not only on this parent alpha.
            if (liquidAvatar != null) liquidAvatar.invalidate();
            invalidate();
        }
    }

    public float getSearchFactor() {
        return searchFactor;
    }

    public void checkAvatarContainerWidth(boolean animated) {
        if (chatAvatarContainer == null) {
            return;
        }

        final boolean hasAvatar = chatAvatarContainer.hasVisibleAvatar();
        int visualWidth = chatAvatarContainer.getVisualWidth();
        if (hasAvatar && !centerChatHeader && !textOnlyPill) {
            visualWidth = Math.max(visualWidth, dp(192));
        }

        final int width = Math.min(getCenteredPillMaxWidth() - dp(12), (int) (visualWidth * 1.05f) + dp(8));
        if (animated) {
            if (animatorAvatarContainerWidth.getToFactor() != width) {
                animatorAvatarContainerWidth.animateTo(width);
            }
        } else {
            animatorAvatarContainerWidth.forceFactor(width);
        }
        animatorAvatarContainerHasAvatar.setValue(hasAvatar, animated);
    }

    public int getCenteredPillMaxWidth() {
        final int menuWidth = getChatTitleTrailingWidth();
        return Math.max(0, getMeasuredWidth() - getChatTitleLeadingInset(dp(6 + 46 + 6)) - dp(6) - Math.max(dp(52), menuWidth));
    }

    private int getChatTitleLeadingInset(int fallback) {
        fallback += getChatBackExtraWidth();
        if (textOnlyPill && chatAvatarContainer != null) {
            final int avatarEnd = chatAvatarContainer.getAvatarRightEdge();
            if (avatarEnd > 0) return Math.max(fallback, avatarEnd + dp(8) + getChatBackExtraWidth());
        }
        return fallback;
    }

    private int getChatTitleTrailingWidth() {
        return hasForcedMenuWidth ? forcedMenuWidth : Math.max(
                (int) animatorMenuItemsWidth.getToFactor(), hasForcedMenuMinWidth ? forcedMenuMinWidth : 0);
    }

    private final org.telegram.ui.Components.AnimatedFloat chatTitleOffset =
            new org.telegram.ui.Components.AnimatedFloat(this, 300, CubicBezierInterpolator.EASE_OUT_QUINT);
    private final FactorAnimator animatorAvatarContainerWidth = new FactorAnimator(0, this, CubicBezierInterpolator.EASE_OUT_QUINT, 300);
    private final BoolAnimator animatorAvatarContainerHasAvatar = new BoolAnimator(0, this, CubicBezierInterpolator.EASE_OUT_QUINT, 380);

    private final FactorAnimator animatorMenuItemsWidth = new FactorAnimator(0, this, CubicBezierInterpolator.EASE_OUT_QUINT, 320);
    private final BoolAnimator animatorHasMenuItems = new BoolAnimator(0, this, CubicBezierInterpolator.EASE_OUT_QUINT, 320);

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (chatAvatarContainer != null && (animatorAvatarContainerWidth.isAnimating() || animatorMenuItemsWidth.isAnimating() || animatorAvatarContainerHasAvatar.isAnimating() || animatorHasMenuItems.isAnimating())) {
            // The centered pill width or its available space is animating
            // (status text changed, menu items width or avatar presence morphed):
            // re-layout every frame so avatar/title/subtitle track the live width and
            // stay glued to the screen center while the pill breathes around them.
            chatAvatarContainer.requestLayout();
        }
        invalidate();
    }

    @Override
    public void onFactorChangeFinished(int id, float finalFactor, FactorAnimator callee) {
        if (chatAvatarContainer != null) {
            chatAvatarContainer.requestLayout();
        }
    }

    public boolean isChatAvatarContainerWidthAnimating() {
        return animatorAvatarContainerWidth.isAnimating();
    }

    public float getChatAvatarContainerWidthTarget() {
        return animatorAvatarContainerWidth.getToFactor();
    }

    public void setContainerLayoutPillWidth(int pillWidth) {
        lastContainerLayoutPillWidth = pillWidth;
    }

    private int forcedMenuWidth;
    private int forcedMenuMinWidth;
    private boolean hasForcedMenuWidth;
    private boolean hasForcedMenuMinWidth;

    // A custom navigation title first yields to the trailing controls. If the
    // leading controls still collide, use the midpoint of the remaining band.
    static int chatTitleOrigin(int barWidth, int insetLeft, int insetRight, int width, int left, int right) {
        int centered = insetLeft + (barWidth - insetLeft - insetRight - width) / 2;
        int x = Math.min(centered, right - width);
        return x < left ? left + Math.max(0, right - left - width) / 2 : x;
    }

    private int getChatMenuWidth() {
        int width = hasForcedMenuWidth ? forcedMenuWidth : (int) animatorMenuItemsWidth.getFactor();
        return hasForcedMenuMinWidth ? Math.max((int) (forcedMenuMinWidth * (1f - searchFactor)), width) : width;
    }

    public int getCurrentChatPillWidth() {
        if (chatAvatarContainer == null) {
            return 0;
        }
        final int p = dp(6);
        final int s = dp(46);
        final int menuWidth = getChatMenuWidth();
        final int menuWidthWithPadding = menuWidth + ((hasForcedMenuWidth || hasForcedMenuMinWidth) ? (menuWidth > 0 ? p : 0) : (int) (p * animatorHasMenuItems.getFloatValue()));
        final int rightOffset = lerp(menuWidthWithPadding, Math.max(menuWidthWithPadding, p + s), 1f - animatorAvatarContainerHasAvatar.getFloatValue());
        final int leftDefault = lerp(backButtonImageView != null && backButtonImageView.getVisibility() == View.VISIBLE ? s + p : 0, s + p, 1f - animatorAvatarContainerHasAvatar.getFloatValue());
        final int rightDefault = getWidth() - rightOffset;
        final int widthDefault = Math.max(0, rightDefault - getChatTitleLeadingInset(leftDefault));
        int result = lerp(Math.min(widthDefault, (int) animatorAvatarContainerWidth.getFactor() + p * 2), widthDefault, Math.max(searchFactor, getActionModeFactor()));
        return Math.max(0, result);
    }

    public void setForcedMenuWidth(int width) {
        hasForcedMenuWidth = true;
        if (forcedMenuWidth != width) {
            forcedMenuWidth = width;
            invalidate();
        }
    }

    public void setForcedMenuMinWidth(int width) {
        hasForcedMenuMinWidth = true;
        if (forcedMenuMinWidth != width) {
            forcedMenuMinWidth = width;
            invalidate();
        }
    }

    private boolean isAnimationsAllowed;

    public void checkMenuItemsWidth() {
        final int defaultMenuWidth = Math.max(0, menu != null ? (int) menu.getItemsWidth() - dp(1) - dp(1) : 0);
        final int actionMenuWidth = Math.max(0, actionMode != null ? actionMode.getItemsWidth() - dp(1) - dp(1) : 0);
        final int searchMenuWidth = dp(46);
        final int width = /*isSearchFieldVisible ? searchMenuWidth :*/ (actionModeVisible ? actionMenuWidth : defaultMenuWidth);

        animatorHasMenuItems.setValue(width > 0, isAnimationsAllowed);
        if (animatorMenuItemsWidth.getToFactor() != width) {
            if (isAnimationsAllowed) {
                animatorMenuItemsWidth.animateTo(width);
            } else {
                animatorMenuItemsWidth.forceFactor(width);
            }
        }
    }

    private final LiquidPressAnimationSuppressor liquidPressAnimations = new LiquidPressAnimationSuppressor();
    private boolean liquidTouchEnabled;
    private ChatAvatarContainer liquidAvatar;
    private LiquidTouchEffect liquidBack, liquidMenu, liquidTitle;

    public void setLiquidTouchAvatar(ChatAvatarContainer avatar) {
        liquidAvatar = avatar;
        setLiquidTouchEnabled(zxc.iconic.xenon.NekoConfig.liquidChatElementsEnabled());
        if (liquidBack == null) {
            liquidBack = new LiquidTouchEffect(this);
            liquidMenu = new LiquidTouchEffect(this);
            liquidTitle = new LiquidTouchEffect(this);
        }
        avatar.setLiquidTitleEffect(liquidTitle);
        liquidTitle.setContentView(avatar);
        liquidMenu.setContentView(avatar);
        avatar.setLiquidMenuEffect(liquidMenu);
    }

    public void setLiquidTouchEnabled(boolean enabled) {
        liquidTouchEnabled = enabled;
        if (liquidAvatar != null) liquidAvatar.setLiquidTouchEnabled(enabled);
        if (actionMode != null) actionMode.setLiquidTouchEnabled(enabled);
        if (!enabled) {
            resetLiquidTouch();
            liquidPressAnimations.restore();
        }
        invalidate();
    }

    private void resetLiquidTouch() {
        if (liquidBack != null) {
            liquidBack.reset();
            liquidMenu.reset();
            liquidTitle.reset();
        }
    }

    private boolean liquidTouchAllowed() {
        return liquidTouchEnabled && liquidBack != null && glassMode && !nonIsland;
    }

    private boolean liquidTitleTouchAllowed() {
        return liquidTouchAllowed() && !isSearchFieldVisible && !actionModeVisible
                && searchFactor <= 0f && getActionModeFactor() <= 0f;
    }

    private int beginLiquid(Canvas canvas, LiquidTouchEffect effect) {
        return liquidTouchAllowed() && effect != null && (effect != liquidTitle || liquidTitleTouchAllowed())
                ? effect.begin(canvas) : -1;
    }

    private boolean drawGlassTitle = true;

    public void setDrawGlassTitle(boolean draw) {
        if (drawGlassTitle != draw) {
            drawGlassTitle = draw;
            invalidate();
        }
    }

    private Path sectionsPath;

    @Override
    public void draw(@NonNull Canvas canvas) {


        super.draw(canvas);
    }

    @Override
    public void observeLiquidTouch(MotionEvent event) {
        if (liquidBack == null) return;
        boolean enabled = liquidTouchAllowed();
        liquidPressAnimations.sync(this, enabled);
        if (liquidAvatar != null) {
            MotionEvent local = MotionEvent.obtain(event);
            local.offsetLocation(-liquidAvatar.getX(), -liquidAvatar.getY());
            liquidAvatar.observeLiquidAvatarTouch(local, liquidTitleTouchAllowed());
            local.recycle();
        }
        boolean avatarHit = false;
        if (liquidAvatar != null && liquidAvatar.getVisibility() == VISIBLE) {
            View avatar = liquidAvatar.getAvatarImageView();
            if (avatar != null && avatar.getVisibility() == VISIBLE) {
                float x = event.getX() - liquidAvatar.getX() - avatar.getX();
                float y = event.getY() - liquidAvatar.getY() - avatar.getY();
                avatarHit = x >= 0 && x < avatar.getWidth() && y >= 0 && y < avatar.getHeight();
            }
        }
        liquidBack.onTouchEvent(event, enabled && backButtonImageView != null
                && backButtonImageView.getVisibility() == VISIBLE && backButtonImageView.isEnabled(),
                !avatarHit && liquidBack.contains(event.getX(), event.getY()));
        boolean avatarOnMenu = liquidAvatar != null && liquidAvatar.isLiquidAvatarOnMenu();
        liquidMenu.onTouchEvent(event, enabled && menu != null && menu.getVisibility() == VISIBLE && !actionModeVisible,
                avatarHit && avatarOnMenu || !avatarHit && liquidMenu.contains(event.getX(), event.getY()));
        boolean separateAvatar = liquidAvatar != null && liquidAvatar.hasSeparateLiquidAvatar();
        liquidTitle.onTouchEvent(event, liquidTitleTouchAllowed() && liquidAvatar != null && liquidAvatar.getVisibility() == VISIBLE,
                !avatarHit && liquidTitle.contains(event.getX(), event.getY()) || avatarHit && !separateAvatar);
    }

    public boolean doNotDrawGlassMenu;

    private boolean liquidGlassGroupDrawn;
    private int liquidGlassLeft, liquidGlassRight, liquidGlassTop, liquidGlassBottom;
    private int liquidGlassMenuWidth;
    private boolean liquidGlassHasBack;

    public void setLiquidGlassGroupDrawn(boolean drawn) {
        if (liquidGlassGroupDrawn == drawn) return;
        liquidGlassGroupDrawn = drawn;
        invalidate();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (liquidGlassGroupDrawn && getParent() instanceof View) ((View) getParent()).invalidate();
    }

    public boolean prepareLiquidGlassHeader(BlurredBackgroundDrawable[] members, LiquidTouchEffect[] effects) {
        if (navigationButtonsOwned || materialActivityHeader || externalHeaderFade || !glassMode || nonIsland || glassOnlyBack || plainBackCircle
                || liquidAvatar == null || actionModeVisible || searchFactor > 0f
                || glassDrawable == null || glassDrawableBack == null || isMenuPillInOverlay()) return false;
        prepareLiquidGlassSurfaces();
        members[0] = glassDrawableBack;
        members[1] = glassDrawable;
        members[3] = glassDrawableMenu;
        effects[3] = liquidTouchAllowed() ? liquidMenu : null;
        effects[0] = liquidTouchAllowed() ? liquidBack : null;
        effects[1] = liquidTitleTouchAllowed() ? liquidTitle : null;
        return true;
    }

    public float getChatAvatarCenterX(View avatar, float anchorX) {
        if (menu == null || avatar.getParent() != menu || nonIsland || glassOnlyBack || doNotDrawGlassMenu || avatarRightBigger) {
            return anchorX;
        }
        boolean grouped = false;
        for (int i = 0; i < menu.getChildCount(); i++) {
            View child = menu.getChildAt(i);
            if (child == avatar || child.getVisibility() != VISIBLE) continue;
            if (child.getX() > avatar.getX()) return anchorX;
            grouped = true;
        }
        // The end cap follows the glass bounds, independently of the wider touch target.
        return grouped ? getWidth() - dp(6) - dp(46) / 2f : anchorX;
    }

    private void setMenuGlassBounds(int menuWidth, int top, int bottom) {
        if (!actionModeVisible && getSearchFactor() == 0f && menu != null) {
            if (avatarRightBigger) {
                float first = Float.POSITIVE_INFINITY, last = Float.NEGATIVE_INFINITY;
                for (int i = 0; i < menu.getChildCount(); i++) {
                    View child = menu.getChildAt(i);
                    if (child.getVisibility() != VISIBLE || isChatNavigationAvatar(child)) continue;
                    float center = menu.getX() + child.getX() + child.getWidth() / 2f;
                    first = Math.min(first, center);
                    last = Math.max(last, center);
                }
                int radius = (bottom - top) / 2;
                if (first > last) glassDrawableMenu.setBounds(0, 0, 0, 0);
                else glassDrawableMenu.setBounds(Math.round(first) - radius, top, Math.round(last) + radius, bottom);
                return;
            }
            View onlyAction = null;
            for (int i = 0; i < menu.getChildCount(); i++) {
                View child = menu.getChildAt(i);
                if (child.getVisibility() != VISIBLE) continue;
                if (onlyAction != null) {
                    onlyAction = null;
                    break;
                }
                onlyAction = child;
            }
            if (onlyAction != null && isChatNavigationAvatar(onlyAction)) {
                // The avatar's 56dp touch target is wider than its 46dp surface.
                // Keep the glass circular and centered on the avatar anchor.
                int diameter = bottom - top;
                float centerX = menu.getX() + onlyAction.getX() + onlyAction.getWidth() / 2f;
                int left = Math.round(centerX - diameter / 2f);
                glassDrawableMenu.setBounds(left, top, left + diameter, bottom);
                return;
            }
        }
        glassDrawableMenu.setBounds(getWidth() - Math.max(dp(46), menuWidth) - dp(6) * 2,
                top, getWidth(), bottom);
    }

    private void prepareLiquidGlassSurfaces() {
        if (isCenterTitle && centerTitleFreeSpace && centeredTitleLaidOut && !centeredOverlayTitleLayoutPending) {
            updateCenteredTitle(true);
        }
        liquidPressAnimations.sync(this, liquidTouchAllowed());
        final int p = dp(6);
        final int s = dp(46);

        final float actionModeFactor = getActionModeFactor();
        final int menuWidth = getChatMenuWidth();

        final boolean hasBackButton = backButtonImageView != null && backButtonImageView.getVisibility() == View.VISIBLE;

        final int t = getHeight() - extraHeight - (getCurrentActionBarHeight() + s) / 2 - p;
        final int b = t + s + p * 2;
        if (actionMode != null) {
            actionMode.setLiquidSurfaceBounds(getWidth() - Math.max(s, menuWidth) - p * 2, t, getWidth(), b);
        }

        final int menuWidthWithPadding = menuWidth + ((hasForcedMenuWidth || hasForcedMenuMinWidth) ? (menuWidth > 0 ? p : 0) : (int) (p * animatorHasMenuItems.getFloatValue()));
        final int rightOffset = lerp(menuWidthWithPadding, Math.max(menuWidthWithPadding, p + s), chatAvatarContainer == null ? 0f : 1f - animatorAvatarContainerHasAvatar.getFloatValue());

        final int leftDefault = lerp(hasBackButton ? s + p : 0, s + p, chatAvatarContainer == null? 0f : 1f - animatorAvatarContainerHasAvatar.getFloatValue());
        final int rightDefault = getWidth() - rightOffset;
        final int widthDefault = rightDefault - leftDefault;
        final int left, right;
        if (centerTitleAndGlass && titleTextView[0] != null && titleTextView[0].getVisibility() == View.VISIBLE) {
            final int titleWidth = (int) Math.ceil(titleTextView[0].getTextWidth()) + p * 2 + dp(48);
            left = (getWidth() - titleWidth) / 2 + Math.round(titleTextView[0].getTranslationX());
            right = left + titleWidth;
        } else if (chatAvatarContainer != null) {
            final int width = getCurrentChatPillWidth();
            if (centerChatHeader || textOnlyPill) {
                final int screenLeft = (getWidth() - width) / 2;
                final int leftBound = getChatTitleLeadingInset(leftDefault);
                final boolean rightAvatarLayout = textOnlyPill && chatAvatarContainer.getAvatarPlacement()
                        == zxc.iconic.xenon.NekoConfig.AVATAR_PLACEMENT_RIGHT;
                final int targetLeft = rightAvatarLayout
                        ? leftBound + Math.max(0, rightDefault - leftBound - width) / 2
                        : chatTitleOrigin(getWidth(), getPaddingLeft(), getPaddingRight(), width, leftBound, rightDefault);
                left = screenLeft + Math.round(chatTitleOffset.set(targetLeft - screenLeft));
            } else {
                left = (rightDefault + leftDefault + getChatBackExtraWidth() - width) / 2;
            }
            right = left + width;
            // The header can be drawn before the avatar container is attached
            // (for example while opening a report). LayoutParams may be null.
            final ViewGroup.LayoutParams containerParams = chatAvatarContainer.getLayoutParams();
            final int containerLeft = containerParams instanceof MarginLayoutParams
                    ? ((MarginLayoutParams) containerParams).leftMargin
                    : chatAvatarContainer.getLeft();
            final float containerTrans = left
                - containerLeft
                - chatAvatarContainer.getLeftPadding()
                + p + dp(3);
            chatPillWidth = width;
            chatAvatarContainer.setTranslationX(containerTrans);
            final boolean separateAvatar = textOnlyPill || chatAvatarContainer.getAvatarPlacement() == zxc.iconic.xenon.NekoConfig.AVATAR_PLACEMENT_RIGHT;
            if (chatAvatarContainer.getAvatarPlacement() == zxc.iconic.xenon.NekoConfig.AVATAR_PLACEMENT_RIGHT) {
                chatAvatarContainer.prepareAvatarPopupAnchor();
            } else {
                chatAvatarContainer.setAvatarOffset(separateAvatar ? getChatBackExtraWidth() - containerTrans : 0);
            }
            if (!animatorAvatarContainerWidth.isAnimating() && chatPillWidth != lastContainerLayoutPillWidth) {
                chatAvatarContainer.requestLayout();
            }
        } else {
            left = leftDefault + getChatBackExtraWidth();
            right = rightDefault;
        }

        if (liquidBack != null) {
            liquidBack.setBounds(0, t, s + p * 2 + getChatBackExtraWidth(), b);
            liquidMenu.setBounds(getWidth() - Math.max(s, menuWidth) - p * 2, t, getWidth(), b);
            // Touch optics must use the visible pill, not the avatar container
            // (which also includes the status bar and a detached right avatar).
            liquidTitle.setBounds(left, t, right, b);
        }

        liquidGlassLeft = left; liquidGlassRight = right;
        liquidGlassTop = t; liquidGlassBottom = b;
        liquidGlassMenuWidth = menuWidth; liquidGlassHasBack = hasBackButton;
        if (glassDrawable != null) {
            glassDrawable.setBounds(nonIsland ? 0 : left, nonIsland ? 0 : t,
                    nonIsland ? getWidth() : right, nonIsland ? getHeight() : b);
            // Remove header pill suppresses this surface in the shared union too.
            glassDrawable.setAlpha(m3ChatHeader || !drawGlassTitle ? 0 : chatAvatarContainer != null && !nonIsland
                    ? (int) (255 * (1f - searchFactor)) : 255);
        }
        if (glassDrawableBack != null) {
            glassDrawableBack.setBounds(0, t, s + p * 2 + getChatBackExtraWidth(), b);
            glassDrawableBack.setAlpha(hasBackButton ? 255 : 0);
        }
        if (glassDrawableMenu != null) {
            setMenuGlassBounds(menuWidth, t, b);
            if (liquidMenu != null && avatarRightBigger) {
                android.graphics.Rect bounds = glassDrawableMenu.getBounds();
                liquidMenu.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom);
            }
            glassDrawableMenu.setAlpha(menuWidth > 0 && !doNotDrawGlassMenu && !glassDrawableMenu.getBounds().isEmpty()
                    ? (hasForcedMenuWidth ? 255 : (int) (255 * animatorHasMenuItems.getFloatValue())) : 0);
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (canvas.isHardwareAccelerated() && !org.telegram.ui.Components.IosPopupMorph.isCapturingBackdrop()
                && !org.telegram.ui.Components.SizeNotifierFrameLayout.drawingBlur
                && parentFragment != null && parentFragment.getParentLayout() instanceof ActionBarLayout) {
            ((ActionBarLayout) parentFragment.getParentLayout()).registerNavigationHeaderBar(this);
        }
        if (drawSectionsBackground) {
            final int color = Theme.multAlpha(getThemedColor(Theme.key_windowBackgroundGray), customHeaderAlpha / 255f);

            final int t = getHeight() - extraHeight;
            final int s = dp(12) + dp(16);

            if (sectionsPath == null) {
                sectionsPath = new Path();
                sectionsPath.addRect(-s, -s, s, s, Path.Direction.CW);
                sectionsPath.addCircle(0, 0, dp(16), Path.Direction.CCW);
            }

            canvas.drawRect(0, 0, getWidth(), t, Theme.fillingPaint(color));
            canvas.save();
            canvas.translate(0, t);

            canvas.save();
            canvas.clipRect(0, 0, s, dp(16));
            canvas.translate(s, dp(16));
            canvas.drawPath(sectionsPath, Theme.fillingPaint(color));
            canvas.restore();

            canvas.save();
            canvas.clipRect(getWidth() - s, 0, getWidth(), dp(16));
            canvas.translate(getWidth() - s, dp(16));
            canvas.drawPath(sectionsPath, Theme.fillingPaint(color));
            canvas.restore();

            canvas.restore();
        }
        prepareLiquidGlassSurfaces();
        final int p = dp(6), s = dp(46);
        final int left = liquidGlassLeft, right = liquidGlassRight;
        final int t = liquidGlassTop, b = liquidGlassBottom;
        final int menuWidth = liquidGlassMenuWidth;
        final boolean hasBackButton = liquidGlassHasBack;
        if (!navigationButtonsOwned && !materialActivityHeader && fadeButtonGlass != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fadeButtonGlass.drawToolbar(canvas, this, dp(35), (t + b) / 2f);
        }

        if (!liquidGlassGroupDrawn && (nonIsland || !ownsChatNavigationTitle())) {
            drawTitleSurface(canvas);
        }
        if (!navigationButtonsOwned && !materialActivityHeader && !externalHeaderFade && glassDrawableBack != null && hasBackButton && !nonIsland && !liquidGlassGroupDrawn) {
            glassDrawableBack.setBounds(0, t, s + p * 2 + getChatBackExtraWidth(), b);
            int save = beginLiquid(canvas, liquidBack);
            LiquidTouchEffect.updateBackground(glassDrawableBack, liquidTouchAllowed() ? liquidBack : null, 0f, 0f);
            glassDrawableBack.draw(canvas);
            if (liquidTouchAllowed()) liquidBack.drawHighlight(canvas, dp(23), dp(6));
            if (save != -1) canvas.restoreToCount(save);
        }
        if (!navigationButtonsOwned && plainBackCircle && hasBackButton && !nonIsland) {
            int save = beginLiquid(canvas, liquidBack);
            drawPlainButtonCircle(canvas, dp(materialActivityHeader ? 44 : 35), (t + b) / 2f);
            if (liquidTouchAllowed()) liquidBack.drawHighlight(canvas, dp(23), dp(6));
            if (save != -1) canvas.restoreToCount(save);
        }
        if (!navigationButtonsOwned && !materialActivityHeader && !externalHeaderFade && glassDrawableMenu != null && menuWidth > 0 && !nonIsland && !glassOnlyBack && !doNotDrawGlassMenu && !glassDrawableMenu.getBounds().isEmpty() && !liquidGlassGroupDrawn && !isMenuPillInOverlay()) {
            setMenuGlassBounds(menuWidth, t, b);
            glassDrawableMenu.setAlpha(hasForcedMenuWidth ? 255 : (int) (255 * animatorHasMenuItems.getFloatValue()));
            boolean liquidSelection = actionModeVisible && actionMode != null && liquidTouchAllowed();
            int save = liquidSelection ? actionMode.beginLiquidBackground(canvas) : beginLiquid(canvas, liquidMenu);
            if (liquidSelection) {
                actionMode.updateLiquidBackground(glassDrawableMenu);
            } else {
                LiquidTouchEffect.updateBackground(glassDrawableMenu, liquidTouchAllowed() ? liquidMenu : null, 0f, 0f);
            }
            glassDrawableMenu.draw(canvas);
            if (liquidSelection) {
                actionMode.drawLiquidHighlight(canvas);
            } else if (liquidTouchAllowed()) {
                liquidMenu.drawHighlight(canvas, dp(23), dp(6));
            }
            if (save != -1) canvas.restoreToCount(save);
        }

        if (!materialActivityHeader && !externalHeaderFade && blurredBackground && actionBarColor != Color.TRANSPARENT) {
            rectTmp.set(0, 0, getMeasuredWidth(), getMeasuredHeight());
            blurScrimPaint.setColor(actionBarColor);
            if (adaptiveBackground) {
                contentView.drawBlurRect(canvas, getY(), rectTmp, blurScrimPaint, true, 1.0f - adaptive_backgroundFactor());
            } else {
                contentView.drawBlurRect(canvas, getY(), rectTmp, blurScrimPaint, true);
            }
        }

        isAnimationsAllowed = true;
        if (doNotDrawChild) {
            // the back button stays until the header of the next screen comes in over it
            if (backButtonImageView != null && backButtonImageView.getVisibility() == VISIBLE) {
                drawChild(canvas, backButtonImageView, getDrawingTime());
            }
            return;
        }

        super.dispatchDraw(canvas);
    }

    private final RectF snowTitleBounds = new RectF();
    private int customHeaderAlpha = 255;

    public void setGlassCenterAlpha(int alpha) {
        if (customHeaderAlpha != alpha) {
            customHeaderAlpha = alpha;
            invalidate();
        }

        if (glassDrawable != null && glassDrawable.getAlpha() != alpha) {
            glassDrawable.setAlpha(alpha);
            invalidate();
        }
    }

    private void drawTitleSurface(Canvas canvas) {
        drawTitleSurface(canvas, glassDrawable, 1f, 1f, 0f, 0f);
    }

    private void drawTitleSurface(Canvas canvas, BlurredBackgroundDrawable surface,
                                  float scaleX, float scaleY, float translationX, float translationY) {
        if (materialActivityHeader || externalHeaderFade || surface == null || glassOnlyBack || !drawGlassTitle || m3ChatHeader || doNotDrawCenterGlass) {
            return;
        }
        surface.setAlpha(Math.round((chatAvatarContainer != null && !nonIsland
                ? (int) (255 * (1f - searchFactor)) : 255) * customHeaderAlpha / 255f));
        int save = beginLiquid(canvas, liquidTitle);
        LiquidTouchEffect.updateBackground(surface, liquidTitleTouchAllowed() ? liquidTitle : null, 0f, 0f,
                scaleX, scaleY, translationX, translationY);
        surface.draw(canvas);
        // The separated navigation title records this same surface in its own RenderNode.
        if (!nonIsland && parentFragment instanceof org.telegram.ui.ChatActivity chat && chat.contentView != null) {
            snowTitleBounds.set(surface.getPaddedBounds());
            chat.contentView.drawTitleSnow(canvas, snowTitleBounds, surface.getAlpha() / 255f);
        }
        if (liquidTitleTouchAllowed()) {
            int glowSave = canvas.save();
            canvas.clipPath(surface.getPath());
            liquidTitle.drawHighlight(canvas, dp(23), dp(6));
            canvas.restoreToCount(glowSave);
        }
        if (save != -1) canvas.restoreToCount(save);
    }

    public void setForceSkipTouches(boolean forceSkipTouches) {
        this.forceSkipTouches = forceSkipTouches;
    }

    public void setDrawBackButton(boolean b) {
        this.drawBackButton = b;
        if (backButtonImageView != null) {
            backButtonImageView.invalidate();
        }
    }

    public void setUseContainerForTitles() {
        this.useContainerForTitles = true;
        if (titlesContainer == null) {
            titlesContainer = new FrameLayout(getContext()) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
                }

                @Override
                protected void onLayout(boolean changed, int left, int top, int right, int bottom) {

                }
            };
            addView(titlesContainer);
        }
    }

    public FrameLayout getTitlesContainer() {
        return titlesContainer;
    }

    @Override
    public void updateColors() {
        adaptive_updateColor();
        if (glassDrawable != null) {
            glassDrawable.updateColors();
        }
        if (glassDrawableMenu != null) {
            glassDrawableMenu.updateColors();
        }
        if (glassDrawableBack != null) {
            glassDrawableBack.updateColors();
        }
        if (additionalSubTitleOverlayContainer != null) {
            additionalSubTitleOverlayContainer.updateColors();
        }
    }
    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(adaptive_lowerColorKey);
        colors.add(adaptive_topColorKey);
    }

    private ActionBarAnimatedSubtitleOverlayContainer additionalSubTitleOverlayContainer;
    public FrameLayout createAdditionalSubTitleOverlayContainer() {
        if (additionalSubTitleOverlayContainer == null) {
            additionalSubTitleOverlayContainer = new ActionBarAnimatedSubtitleOverlayContainer(getContext(), resourcesProvider, ellipsizeSpanAnimator) {
                @Override
                public void onItemChanged(ReplaceAnimator<?> animator) {
                    super.onItemChanged(animator);
                    final float overlayVisibility = getTotalVisibility();
                    if (titlesContainer != null) {
                        titlesContainer.setTranslationY(overlayVisibility * dp(-11));
                    }
                }
            };
            additionalSubTitleOverlayContainer.setClipChildren(false);
            addView(additionalSubTitleOverlayContainer);
        }
        return additionalSubTitleOverlayContainer;
    }
    public FrameLayout getAdditionalSubTitleOverlayContainer() {
        return additionalSubTitleOverlayContainer;
    }

    private boolean adaptiveBackground, adaptiveBackgroundHideTitle;
    // on tablets background stays in its top (gray) state regardless of scroll
    private boolean adaptiveBackgroundStatic;
    private float adaptive_backgroundFactor() {
        return adaptiveBackgroundStatic ? 1.0f : onTopAnimated;
    }
    private int adaptive_topColorKey;
    private int adaptive_lowerColorKey;
    private boolean onTop = true;
    private float onTopAnimated = 1.0f;
    private ValueAnimator adaptive_animator;
    public void setAdaptiveBackground(RecyclerView list) {
        setAdaptiveBackground(list, false, Theme.key_windowBackgroundGray, Theme.key_actionBarDefault);
    }
    public void setAdaptiveBackground(RecyclerView list, boolean hideTitle) {
        setAdaptiveBackground(list, hideTitle, Theme.key_windowBackgroundGray, Theme.key_actionBarDefault);
    }
    private void setAdaptiveBackground(RecyclerView list, boolean hideTitle, final int topColorKey, final int lowerColorKey) {
        this.adaptive_topColorKey = topColorKey;
        this.adaptive_lowerColorKey = lowerColorKey;
        this.adaptiveBackgroundStatic = AndroidUtilities.isTablet();
        final Runnable checkScroll = () -> {
            final boolean onTop = !list.canScrollVertically(-1);
            if (ActionBar.this.onTop == onTop) return;
            if (adaptive_animator != null)
                adaptive_animator.cancel();
            adaptive_animator = ValueAnimator.ofFloat(onTopAnimated, (ActionBar.this.onTop = onTop) ? 1.0f : 0.0f);
            adaptive_animator.addUpdateListener(anm -> {
                onTopAnimated = (float) anm.getAnimatedValue();
                adaptive_updateColor();
            });
            adaptive_animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    onTopAnimated = onTop ? 1.0f : 0.0f;
                    adaptive_updateColor();
                }
            });
            adaptive_animator.setDuration(320);
            adaptive_animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            adaptive_animator.start();
        };
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                checkScroll.run();
            }
        });
        this.adaptiveBackgroundHideTitle = hideTitle;
        if (this.adaptiveBackground) {
            checkScroll.run();
        } else {
            this.adaptiveBackground = true;
            this.onTopAnimated = (this.onTop = !list.canScrollVertically(-1)) ? 1 : 0;
            adaptive_updateColor();
        }
    }

    public void setAdaptiveBackground(SectionsScrollView list) {
        setAdaptiveBackground(list, Theme.key_windowBackgroundGray, Theme.key_actionBarDefault);
    }
    private void setAdaptiveBackground(SectionsScrollView list, final int topColorKey, final int lowerColorKey) {
        this.adaptive_topColorKey = topColorKey;
        this.adaptive_lowerColorKey = lowerColorKey;
        this.adaptiveBackgroundStatic = AndroidUtilities.isTablet();
        adaptive_updateColor();
        final Runnable checkScroll = () -> {
            final boolean onTop = !list.canScrollVertically(-1);
            if (ActionBar.this.onTop == onTop) return;
            if (adaptive_animator != null)
                adaptive_animator.cancel();
            adaptive_animator = ValueAnimator.ofFloat(onTopAnimated, (ActionBar.this.onTop = onTop) ? 1.0f : 0.0f);
            adaptive_animator.addUpdateListener(anm -> {
                onTopAnimated = (float) anm.getAnimatedValue();
                adaptive_updateColor();
            });
            adaptive_animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    onTopAnimated = onTop ? 1.0f : 0.0f;
                    adaptive_updateColor();
                }
            });
            adaptive_animator.setDuration(320);
            adaptive_animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            adaptive_animator.start();
        };
        list.onScroll(checkScroll);
        if (this.adaptiveBackground) {
            checkScroll.run();
        } else {
            this.adaptiveBackground = true;
            this.onTopAnimated = (this.onTop = !list.canScrollVertically(-1)) ? 1 : 0;
            adaptive_updateColor();
        }
    }
    private void adaptive_updateColor() {
        if (!adaptiveBackground) return;
        if (adaptiveBackgroundHideTitle) {
            if (titlesContainer != null) {
                titlesContainer.setAlpha(1.0f - onTopAnimated);
            } else if (titleTextView[0] != null) {
                titleTextView[0].setAlpha(1.0f - onTopAnimated);
            }
        }

        final float factor = adaptive_backgroundFactor();
        int lowerColor = adaptive_lowerColorKey == -1 ? 0 : Theme.getColor(adaptive_lowerColorKey, resourcesProvider);
        int topColor = adaptive_topColorKey == -1 ? 0 : Theme.getColor(adaptive_topColorKey, resourcesProvider);

        if (topColor == 0) {
            topColor = ColorUtils.setAlphaComponent(lowerColor, 0);
        }
        if (lowerColor == 0) {
            lowerColor = ColorUtils.setAlphaComponent(topColor, 0);
        }

        setBackgroundColor(ColorUtils.blendARGB(lowerColor, topColor, factor));
        setShadowAlpha((int) ((1.0f - factor) * 0xFF));
        if (blurredBackground) {
            invalidate();
        }
    }
}
