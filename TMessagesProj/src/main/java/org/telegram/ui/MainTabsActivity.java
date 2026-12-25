package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.Components.Premium.LimitReachedBottomSheet.TYPE_ACCOUNTS;

import org.telegram.messenger.FileLog;
import android.animation.Animator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ShapeDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextPaint;
import android.text.style.ReplacementSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.math.MathUtils;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.EdgeToEdgeSupportMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FolderDrawable;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.LimitReachedBottomSheet;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.RenderNodeWithHash;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.chat.ViewPositionWatcher;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Stories.recorder.HintView2;
import org.telegram.ui.Wallet.WalletActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collections;
import java.util.List;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import zxc.iconic.xenon.BackButtonMenuRecent;
import zxc.iconic.xenon.NekoConfig;
import zxc.iconic.xenon.folder.FolderIconHelper;
import zxc.iconic.xenon.helpers.AccountsHelper;
import zxc.iconic.xenon.helpers.PasscodeHelper;
import zxc.iconic.xenon.settings.MainTabsSettingsActivity;

public class MainTabsActivity extends ViewPagerActivity implements NotificationCenter.NotificationCenterDelegate, FactorAnimator.Target {

    public static final int TABS_COUNT = 4;
    private static final int POSITION_CHATS = 0;
    private static final int POSITION_CONTACTS = 1;
    private static final int POSITION_CALLS_OR_SETTINGS = 2;
    private static final int POSITION_PROFILE = 3;

    private static final int INDEX_CHATS = 0;
    private static final int INDEX_CONTACTS = 1;
    private static final int INDEX_SETTINGS = 2;
    private static final int INDEX_CALLS = 3;
    private static final int INDEX_PROFILE = 4;

    private static int indexToPosition(int index) {
        return index > 2 ? index - 1 : index;
    }

    private static final int ANIMATOR_ID_TABS_VISIBLE = 0;
    private final BoolAnimator animatorTabsVisible = new BoolAnimator(ANIMATOR_ID_TABS_VISIBLE,
        this, CubicBezierInterpolator.EASE_OUT_QUINT, 380, true);
    private static final int ANIMATOR_ID_IOS_SEARCH_VISIBLE = 1;
    private final BoolAnimator animatorIosSearchVisible = new BoolAnimator(ANIMATOR_ID_IOS_SEARCH_VISIBLE,
        this, CubicBezierInterpolator.EASE_OUT_QUINT, 300, false);


    private IUpdateLayout updateLayout;
    private UpdateLayoutWrapper updateLayoutWrapper;
    private FrameLayout tabsViewWrapper;
    private MainTabsLayout tabsView;
    private zxc.iconic.xenon.helpers.IosBottomSearchView iosBottomSearch;
    private DialogsActivity iosSearchOwner;
    private SettingsActivity settingsSearchOwner;
    private BlurredBackgroundDrawableViewFactory iosSearchFactory;
    private float lastIosSearchBlur = Float.NaN;
    private float lastTabsSearchBlur = Float.NaN;
    private int iosSearchImeInset;
    private final int[] searchWindowPosition = new int[2];
    private int iosSearchImeTargetInset;
    private int iosSearchImeAnimationCount;
    private android.animation.ValueAnimator iosSearchImeFallback;
    private boolean pendingIosSearchOpen;
    private BlurredBackgroundDrawable tabsViewBackground;
    private View fadeView;

    public MainTabsActivity() {
        super();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            iBlur3SourceTabGlass = createTabSource(false);
            iBlur3SourceTabFrosted = createTabSource(true);
            blur3_updateTabsBlur();
        } else {
            iBlur3SourceTabGlass = null;
            iBlur3SourceTabFrosted = null;
        }

        iBlur3SourceColor = new GlassSourceColor();

        Bulletin.Delegate delegate = new Bulletin.Delegate() {
            @Override
            public int getBottomOffset(int tag) {
                return navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT + DialogsActivity.MAIN_TABS_MARGIN);
            }
        };

        Bulletin.addDelegate(this, delegate);
        Bulletin.addDelegate(contentView, delegate);
    }

    /** The pages under the tabs: an intermediate node over one or two of them, their glass or their frosted glass. */
    @RequiresApi(api = Build.VERSION_CODES.S)
    private GlassSourceRenderNode createTabSource(boolean frosted) {
        final GlassSourceRenderNode source = new GlassSourceRenderNode(null);
        source.setupRenderer(new RenderNodeWithHash.Renderer() {
            @Override
            public void renderNodeCalculateHash(IBlur3Hash hash) {
                hash.add(getEstBackgroundColor());
                hash.add(SharedConfig.chatBlurEnabled());
                hash.add(useMaterialTabsBlur());
                hash.add(useFixedMaterialTabsBlur());
                hash.add(NekoConfig.blurStrength);
                if (fadeView != null) {
                    hash.add(fadeView.getVisibility());
                    hash.addF(fadeView.getAlpha());
                    hash.addF(fadeView.getY());
                    hash.add(fadeView.getHeight());
                    hash.add(fadeView.getWidth());
                }

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (viewPager != null && viewPager.getPageVisibility(fragmentsArr.keyAt(a)) <= 0f) continue;
                    if (!resolveTabPage(fragment.fragmentView)) continue;
                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            hash.addF(fragmentPosition.left);
                            hash.addF(fragmentPosition.top);
                            hash.addF(fragmentPosition.right);
                            hash.addF(fragmentPosition.bottom);
                            hash.add(fragment.getClassGuid());
                        }
                    }
                }
            }

            private android.graphics.RenderNode sharpScene;

            @Override
            public void renderNodeUpdateDisplayList(Canvas canvas) {
                // A drawable can retain its sharp plane long after the pager moves.
                // Keep a live node in that plane, just as in the filtered one.
                if (GlassSourceRenderNode.isUnblurredCanvas(canvas)) {
                    if (sharpScene == null) sharpScene = new android.graphics.RenderNode("Tab sharp scene");
                    if (!sharpScene.hasDisplayList()) recordSharpScene();
                    canvas.drawRenderNode(sharpScene);
                    return;
                }
                drawTabScene(canvas, frosted, false);
                if (sharpScene != null) recordSharpScene();
            }

            private void recordSharpScene() {
                sharpScene.setPosition(0, 0, fragmentView.getMeasuredWidth(), fragmentView.getMeasuredHeight());
                Canvas target = sharpScene.beginRecording();
                try {
                    drawTabScene(target, frosted, true);
                } finally {
                    sharpScene.endRecording();
                }
            }
        });
        return source;
    }

    // Only attached pager pages participate. Cached fragments can keep their last coordinates.
    private boolean resolveTabPage(View page) {
        if (page == null || page.getWidth() == 0 || page.getHeight() == 0) return false;
        for (View v = page; v != contentView; ) {
            if (v.getVisibility() != View.VISIBLE || !(v.getParent() instanceof View parent)) return false;
            v = parent;
        }
        return ViewPositionWatcher.computeRectInParent(page, contentView, fragmentPosition)
                && fragmentPosition.intersects(0, 0, contentView.getWidth(), contentView.getHeight());
    }

    private void drawTabScene(Canvas canvas, boolean frosted, boolean sharp) {
        final int width = fragmentView.getMeasuredWidth();
        final int height = fragmentView.getMeasuredHeight();
        canvas.drawColor(getEstBackgroundColor());
        canvas.save();
        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final FragmentState state = fragmentsArr.valueAt(a);
            final BaseFragment fragment = state.fragment;
            if (viewPager != null && viewPager.getPageVisibility(fragmentsArr.keyAt(a)) <= 0f) continue;
            if (!resolveTabPage(fragment.fragmentView)) continue;
            if (fragment instanceof TabFragmentDelegate) {
                TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                if (pageSource != null) {
                    canvas.save();
                    // The page's opaque base is drawn before its own source clip.
                    canvas.clipRect(fragmentPosition);
                    canvas.translate(fragmentPosition.left, fragmentPosition.top);
                    if (sharp || useMaterialTabsBlur()) {
                        pageSource.drawUnblurred(canvas, 0, 0, width, height);
                    } else {
                        pageSource.draw(canvas, 0, 0, width, height);
                    }
                    canvas.restore();
                    // Settings already captures the themed list surface. Exclude only its visible
                    // part from the extra navigation gradient, including mid-swipe.
                    if (NekoConfig.iosBottomBar && fragment instanceof SettingsActivity) {
                        canvas.clipOutRect(fragmentPosition);
                    }
                }
            }
        }
        org.telegram.ui.Components.ProgressiveFadeBlurController.drawGlassFades(canvas, contentView, null, fadeView);
        canvas.restore();
    }

    @Override
    protected FrameLayout createContentView(Context context) {
        return new FrameLayout(context) {
            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                checkUi_tabsPosition();
                checkUi_fadeView();
                // Newly rebuilt pages may attach after the window insets were dispatched.
                if (tabsView != null && !isTabsHidden()) {
                    int bar = tabsView.getHeight();
                    int inset = zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar() ? 0 : navigationBarHeight;
                    for (int i = 0; i < fragmentsArr.size(); i++) {
                        BaseFragment page = fragmentsArr.valueAt(i).fragment;
                        if (page.fragmentView == null || bar <= 0) continue;
                        if (page instanceof SettingsActivity settings) settings.syncTabsInset(bar, inset);
                        if (page instanceof ProfileActivity profile) profile.syncTabsInset(bar, inset);
                    }
                }
                blur3_updateFragmentsGlass();
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                final int color = getEstBackgroundColor();
                if (insetLeft != 0) {
                    canvas.drawRect(0, 0, insetLeft, getHeight(), Theme.fillingPaint(color));
                }
                if (insetRight != 0) {
                    canvas.drawRect(getWidth() - insetRight, 0, getWidth(), getHeight(), Theme.fillingPaint(color));
                }

                blur3_updateFadeColors();
                super.dispatchDraw(canvas);
            }

            @Override
            protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
                // Read the pager after its children have drawn, before the tab surfaces consume it.
                if (child == tabsViewWrapper) blur3_invalidateBlur();
                return super.drawChild(canvas, child, drawingTime);
            }
        };
    }

    @Override
    public int getNavigationBarColor() {
        if (zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            return super.getNavigationBarColor();
        }
        int color = getThemedColor(Theme.key_windowBackgroundGray);
        if (sheetsStack != null) {
            for (AttachedSheet sheet : sheetsStack) {
                if (sheet.attachedToParent()) color = sheet.getNavigationBarColor(color);
            }
        }
        return color;
    }

    private int getEstBackgroundColor() {
        final int dialogs = MainTabsManager.getPosition(MainTabsManager.TabType.CHATS);
        return ColorUtils.blendARGB(
                getThemedColor(Theme.key_windowBackgroundGray),
                getThemedColor(Theme.key_windowBackgroundWhite),
                viewPager != null && dialogs >= 0 ? viewPager.getPositionVisibility(dialogs) : 0);
    }

    /** The fade over the content behind the tabs; a menu's item lifted out of the content passes under it too. */
    private static class FadeView extends View implements ItemOptions.ScrimOverlay {
        FadeView(Context context) {
            super(context);
        }
    }

    private boolean tabletLayout;
    public void updateLayout() {
//        if (tabletLayout == AndroidUtilities.isTablet()) return;
//        tabletLayout = AndroidUtilities.isTablet();
//
//        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
//        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
//        int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
//        if (tabletLayout) {
//            bottomMargin = Math.max(bottomMargin, navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
//        }
//        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL);
//        if (tabletLayout) {
//            lp.leftMargin = dp(6);
//            lp.rightMargin = dp(6);
//            lp.topMargin = dp(6);
//        }
//        lp.bottomMargin = bottomMargin;
//
//        viewPager.setLayoutParams(lp);
//        viewPager.setTabletLayout(tabletLayout);
//        checkUi_fadeView();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateLayout();
    }

    @Override
    public void onResume() {
        super.onResume();
        blur3_updateColors();
        checkContactsTabBadge();
        checkUnreadCount(true);

        showAccountChangeHint();
    }

    private void checkContactsTabBadge() {
        int contactsPosition = MainTabsManager.getPosition(MainTabsManager.TabType.CONTACTS);
        GlassTabView contactsTab = getTabAt(contactsPosition);
        if (tabsView != null && contactsTab != null) {
            final boolean hasPermission = Build.VERSION.SDK_INT >= 23 && ContactsController.hasContactsPermission();
            if (hasPermission) {
                MessagesController.getGlobalNotificationsSettings().edit().putBoolean("askAboutContacts2", true).apply();
            }
            if (Build.VERSION.SDK_INT >= 23 && UserConfig.getInstance(currentAccount).syncContacts && !hasPermission && MessagesController.getGlobalNotificationsSettings().getBoolean("askAboutContacts2", true)) {
                contactsTab.setCounter("!", true, true);
            } else {
                contactsTab.setCounter(null, true, true);
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (accountSwitchHint != null) {
            accountSwitchHint.hide();
        }
    }

    @Override
    public View createView(Context context) {
        super.createView(context);
        tabletLayout = false;
        androidx.core.view.ViewCompat.setWindowInsetsAnimationCallback(contentView,
                new androidx.core.view.WindowInsetsAnimationCompat.Callback(
                        androidx.core.view.WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                    @Override
                    public void onPrepare(androidx.core.view.WindowInsetsAnimationCompat animation) {
                        if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0) {
                            iosSearchImeAnimationCount++;
                        }
                    }

                    @Override
                    public void onEnd(androidx.core.view.WindowInsetsAnimationCompat animation) {
                        if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0) {
                            finishIosSearchImeAnimation();
                        }
                    }

                    @Override
                    public WindowInsetsCompat onProgress(WindowInsetsCompat insets,
                            java.util.List<androidx.core.view.WindowInsetsAnimationCompat> running) {
                        if (iosSearchImeAnimationCount > 0) {
                            cancelIosSearchImeFallback();
                            iosSearchImeInset = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
                            checkUi_tabsPosition();
                        }
                        return insets;
                    }
                });

        tabsView = new MainTabsLayout(context, resourceProvider);
        lastTabsSearchBlur = Float.NaN;
        tabsView.setClipChildren(false);
        if (zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            tabsView.setPadding(0, 0, 0, 0);
            tabsView.setMaxWidth(0);
            tabsView.setSwipeSelectionEnabled(false);
        } else {
            int padding = zxc.iconic.xenon.NekoConfig.iosBottomBar ? dp(11) : dp(DialogsActivity.MAIN_TABS_MARGIN + 4);
            tabsView.setPadding(padding, padding, padding, padding);
            tabsView.setMaxWidth(dp(328 + DialogsActivity.MAIN_TABS_MARGIN * 2));
        }

        rebuildTabsViews(context);

        selectTab(viewPager.getCurrentPosition(), false);

        iBlur3SourceColor.setColor(getEstBackgroundColor());

        final ViewPositionWatcher viewPositionWatcher = new ViewPositionWatcher(contentView);

        BlurredBackgroundDrawableViewFactory iBlur3FactoryGlass = new BlurredBackgroundDrawableViewFactory(
            iBlur3SourceTabGlass != null ? iBlur3SourceTabGlass : iBlur3SourceColor,
            iBlur3SourceTabFrosted != null ? iBlur3SourceTabFrosted : iBlur3SourceColor,
            iBlur3SourceColor);
        iBlur3FactoryGlass.setSourceRootView(viewPositionWatcher, contentView);
        iBlur3FactoryGlass.setLiquidGlassEffectAllowed(!zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar());
        iosSearchFactory = iBlur3FactoryGlass;

        tabsViewBackground = iBlur3FactoryGlass.create(tabsView, BlurredBackgroundProviderImpl.mainTabs(resourceProvider));
        if (!zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            BlurredBackgroundDrawable lens = iBlur3FactoryGlass.create(tabsView, null);
            lens.setPadding(0);
            lens.setThickness(dp(14));
            lens.setIntensity(1f);
            tabsView.setLiquidLens(lens);
        }
        tabsViewBackground.setRadius(zxc.iconic.xenon.helpers.MainTabsUiHelper.getBackgroundRadius());
        tabsViewBackground.setPadding(zxc.iconic.xenon.helpers.MainTabsUiHelper.getBackgroundInset());
        if (zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            tabsView.setBackground(tabsViewBackground);
            tabsView.setElevation(dp(3));
        } else {
            tabsView.setBackground(tabsViewBackground);
        }

        BlurredBackgroundDrawableViewFactory iBlur3FactoryFade = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
        iBlur3FactoryFade.setSourceRootView(viewPositionWatcher, contentView);

        fadeView = new FadeView(context);
        BlurredBackgroundWithFadeDrawable fadeDrawable = new BlurredBackgroundWithFadeDrawable(iBlur3FactoryFade.create(fadeView, null));
        fadeDrawable.setFadeHeight(dp(60), true);
        fadeView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        fadeView.setBackground(fadeDrawable);
        fadeView.setVisibility(NekoConfig.showMainTabs ? View.VISIBLE : View.GONE);

        contentView.addView(fadeView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.BOTTOM));

        tabsViewWrapper = new FrameLayout(context);
        tabsViewWrapper.setOnClickListener(v -> {});
        tabsViewWrapper.addView(tabsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, zxc.iconic.xenon.helpers.MainTabsUiHelper.getTabsViewHeightDp(), Gravity.BOTTOM | (zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar() ? 0 : Gravity.CENTER_HORIZONTAL)));
        tabsViewWrapper.setClipToPadding(false);
        if (!zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            tabsViewWrapper.setClipChildren(false);
            contentView.setClipChildren(false);
            contentView.setClipToPadding(false);
        }
        tabsViewWrapper.setVisibility(NekoConfig.showMainTabs ? View.VISIBLE : View.GONE);
        contentView.addView(tabsViewWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        updateLayoutWrapper = new UpdateLayoutWrapper(context);
        contentView.addView(updateLayoutWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        updateLayout = ApplicationLoader.applicationLoaderInstance.takeUpdateLayout(getParentActivity(), updateLayoutWrapper);
        if (updateLayout != null) {
            updateLayout.updateAppUpdateViews(currentAccount, false);
        }

        updateLayout();
        checkUnreadCount(false);
        ensureIosSearchButton();
        return contentView;
    }

    private void checkUnreadCount(boolean animated) {
        if (tabsView == null) {
            return;
        }

        GlassTabView feedTab = getTabAt(MainTabsManager.getPosition(MainTabsManager.TabType.FEED));
        if (feedTab != null) {
            org.telegram.messenger.feed.FeedController feedController = org.telegram.messenger.feed.FeedController.getInstance(currentAccount);
            feedController.ensureUnreadCountLoaded();
            int feedUnreadCount = feedController.getUnreadCount();
            feedTab.setCounter(feedUnreadCount > 0 ? LocaleController.formatNumber(feedUnreadCount, ',') : null,
                    false, animated);
            feedTab.invalidate();
            tabsView.invalidate();
        }
        final int unreadCount = MessagesStorage.getInstance(currentAccount).getMainUnreadCount();
        int chatsPosition = MainTabsManager.getPosition(MainTabsManager.TabType.CHATS);
        GlassTabView chatsTab = getTabAt(chatsPosition);
        if (unreadCount > 0) {
            final String unreadCountFmt = LocaleController.formatNumber(unreadCount, ',');
            if (chatsTab != null) {
                chatsTab.setCounter(unreadCountFmt, false, animated);
            }
        } else {
            if (chatsTab != null) {
                chatsTab.setCounter(null, false, animated);
            }
        }
    }

    public boolean openContactsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.msg_contact_add, getString(R.string.NewContact), () -> {
            new NewContactBottomSheet(this, getContext()).show();
        });
        o.add(R.drawable.msg_calls, getString(R.string.VoipChatRecentCalls), () -> {
            Bundle args = new Bundle();
            args.putBoolean("needFinishFragment", false);
            presentFragment(new CallLogActivity(args));
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        o.setGravity(Gravity.LEFT);
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    public boolean openCallsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.menu_call_create, getString(R.string.GroupCallCreate2), () -> CallLogActivity.openCreateCall(this));
        if (getUserConfig().showCallsTab) {
            o.add(R.drawable.msg_archive_hide, getString(R.string.HideCallTab), () -> {
                getUserConfig().setShowCallsTab(false);
                onTabsConfigurationChanged();
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.callTabsVisibleToggled);
            });
        } else {
            o.add(R.drawable.menu_add_tab_24, getString(R.string.GroupCallShowInMainTabs), () -> {
                getUserConfig().setShowCallsTab(true);
                onTabsConfigurationChanged();
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.callTabsVisibleToggled);
            });
        }
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    private Integer pendingFolderId;

    private boolean openFoldersSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ArrayList<MessagesController.DialogFilter> filters = getMessagesController().getDialogFilters();
        if (filters == null || filters.size() <= 1) {
            BackButtonMenuRecent.show(this, anchor, true, null);
            return true;
        }

        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.msg_recent, getString(R.string.RecentChats), () -> {
            o.dismiss();
            BackButtonMenuRecent.show(this, anchor, false, null);
        });
        o.addGap();
        for (int i = 0; i < filters.size(); i++) {
            final MessagesController.DialogFilter folder = filters.get(i);
            if (folder.isDefault() && NekoConfig.hideAllTab) {
                continue;
            }
            final ActionBarMenuSubItem folderItem = new ActionBarMenuSubItem(getParentActivity(), 2, false, false, getResourceProvider());
            folderItem.setPadding(dp(18), 0, dp(18), 0);
            CharSequence title = folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name;
            title = Emoji.replaceEmoji(title, folderItem.getTextView().getPaint().getFontMetricsInt(), false);
            if (!folder.isDefault()) {
                title = MessageObject.replaceAnimatedEmoji(title, folder.entities, folderItem.getTextView().getPaint().getFontMetricsInt());
            }
            final int unreadCount = folder.isDefault()
                    ? MessagesStorage.getInstance(currentAccount).getMainUnreadCount()
                    : folder.unreadCount;
            if (unreadCount > 0) {
                final SpannableStringBuilder titleWithCounter = new SpannableStringBuilder(title);
                final int counterStart = titleWithCounter.length();
                titleWithCounter.append(String.valueOf(unreadCount));
                titleWithCounter.setSpan(
                        new FolderCounterSpan(unreadCount, hasUnmutedUnreadDialogs(folder)),
                        counterStart,
                        titleWithCounter.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                title = titleWithCounter;
                folderItem.setContentDescription(
                        TextUtils.concat(
                                folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name,
                                "\n",
                                LocaleController.formatPluralString("AccDescrUnreadCount", unreadCount)
                        )
                );
            }
            folderItem.setEmojiCacheType(folder.title_noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES);
            final int color = getMessagesController().folderTags ? folder.color : -1;
            folderItem.setTextAndIcon(title, 0, new FolderDrawable(getContext(), FolderIconHelper.getTabIcon(folder.emoticon), color));
            folderItem.getTextView().setEmojiColor(getThemedColor(Theme.key_featuredStickers_addButton));
            folderItem.setMinimumWidth(160);
            folderItem.setOnClickListener(e -> {
                o.dismiss();
                openFolder(folder.id);
            });
            o.addView(folderItem, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
//        o.setBlur(true);
        o.translate(-dp(8), -dp(4));
        o.setMaxHeight(dp(400));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.setGravity(Gravity.LEFT);
        o.show();

        return true;
    }

    private boolean hasUnmutedUnreadDialogs(MessagesController.DialogFilter folder) {
        final MessagesController messagesController = getMessagesController();
        final ArrayList<TLRPC.Dialog> dialogs = folder.isDefault()
                ? messagesController.getDialogs(0)
                : messagesController.getAllDialogs();
        for (int i = 0; i < dialogs.size(); i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (!folder.isDefault()) {
                long dialogId = dialog.id;
                if (DialogObject.isEncryptedDialog(dialogId)) {
                    final TLRPC.EncryptedChat encryptedChat = messagesController.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
                    if (encryptedChat != null) {
                        dialogId = encryptedChat.user_id;
                    }
                }
                if (!folder.includesDialog(getAccountInstance(), dialogId, dialog)) {
                    continue;
                }
            }
            if ((messagesController.getDialogUnreadCount(dialog) > 0 || dialog.unread_mark)
                    && !messagesController.isDialogMuted(dialog.id, 0)) {
                return true;
            }
        }
        return false;
    }

    private class FolderCounterSpan extends ReplacementSpan {

        private static final float HEIGHT_DP = 17.333f;
        private final String count;
        private final boolean hasUnmutedUnreadDialogs;
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float counterWidth;

        FolderCounterSpan(int count, boolean hasUnmutedUnreadDialogs) {
            this.count = String.valueOf(count);
            this.hasUnmutedUnreadDialogs = hasUnmutedUnreadDialogs;
            textPaint.setTextSize(AndroidUtilities.dpf2(11));
            textPaint.setTypeface(AndroidUtilities.bold());
            counterWidth = Math.max(dp(HEIGHT_DP - 10), textPaint.measureText(this.count)) + dp(10);
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
            return (int) Math.ceil(dp(5) + counterWidth);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            final float left = x + dp(5);
            final float centerY = (top + bottom) / 2f + dp(1);
            final float halfHeight = dp(HEIGHT_DP) / 2f;
            backgroundPaint.setColor(getThemedColor(
                hasUnmutedUnreadDialogs ?
                    Theme.key_featuredStickers_addButton :
                    Theme.key_chats_tabUnreadUnactiveBackground
            ));
            textPaint.setColor(getThemedColor(Theme.key_actionBarDefault));
            AndroidUtilities.rectTmp.set(left, centerY - halfHeight, left + counterWidth, centerY + halfHeight);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, halfHeight, halfHeight, backgroundPaint);
            final Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            final float baseline = centerY - (fontMetrics.ascent + fontMetrics.descent) / 2f;
            canvas.drawText(count, left + (counterWidth - textPaint.measureText(count)) / 2f, baseline, textPaint);
        }
    }

    private void openFolder(int folderId) {
        if (viewPager.getCurrentPosition() == POSITION_CHATS && dialogsActivity != null) {
            dialogsActivity.scrollToFolder(folderId);
        }
    }

    public void openAccountSelector(View button) {
        final ArrayList<Integer> accountNumbers = new ArrayList<>();

        accountNumbers.clear();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (PasscodeHelper.isAccountHidden(a)) continue;
            if (UserConfig.getInstance(a).isClientActivated()) {
                accountNumbers.add(a);
            }
        }
        Collections.sort(accountNumbers, (o1, o2) -> {
            long l1 = UserConfig.getInstance(o1).loginTime;
            long l2 = UserConfig.getInstance(o2).loginTime;
            if (l1 > l2) {
                return 1;
            } else if (l1 < l2) {
                return -1;
            }
            return 0;
        });

        ItemOptions o = ItemOptions.makeOptions(this, button);
        if (UserConfig.getActivatedAccountsCount() < UserConfig.MAX_ACCOUNT_COUNT) {
            o.add(R.drawable.msg_addbot, getString(R.string.AddAccount), () -> {
                int freeAccounts = 0;
                Integer availableAccount = null;
                for (int a = UserConfig.MAX_ACCOUNT_COUNT - 1; a >= 0; a--) {
                    if (!UserConfig.getInstance(a).isClientActivated()) {
                        freeAccounts++;
                        if (availableAccount == null) {
                            availableAccount = a;
                        }
                    }
                }
                if (!UserConfig.hasPremiumOnAccounts()) {
                    freeAccounts -= (UserConfig.MAX_ACCOUNT_COUNT - UserConfig.MAX_ACCOUNT_DEFAULT_COUNT);
                }
                if (freeAccounts > 0 && availableAccount != null) {
                    presentFragment(new LoginActivity(availableAccount));
                } else if (!UserConfig.hasPremiumOnAccounts()) {
                    showDialog(new LimitReachedBottomSheet(this, getContext(), TYPE_ACCOUNTS, currentAccount, null));
                }
            });
        }

        if (BuildConfig.DEBUG_PRIVATE_VERSION) {
            o.add(R.drawable.menu_download_round, "Dump Canvas", () -> AndroidUtilities.runOnUIThread(this::dumpCanvas, 1000));
        }

        AccountsHelper.fillAccountSelectorMenu(o, currentAccount, getContext(), resourceProvider, false);

        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.addGapIf(o.getItemsCount() > 0);
        o.add(R.drawable.msg_settings, getString(R.string.OpenBottomTabsSettings), () -> presentFragment(new MainTabsSettingsActivity()));
        o.show();

        MessagesController.getGlobalMainSettings().edit()
            .putInt("accountswitchhint", 3)
            .apply();
    }

    public void openTabSettingsPopup(View button) {
        ItemOptions o = ItemOptions.makeOptions(this, button);
        o.add(R.drawable.msg_settings, getString(R.string.OpenBottomTabsSettings), () -> presentFragment(new MainTabsSettingsActivity()));
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
    }

    public LinearLayout accountView(int account, boolean selected) {
        final LinearLayout btn = new LinearLayout(getContext());
        btn.setOrientation(LinearLayout.HORIZONTAL);
        ThemeBind.selectorBackground(btn, Theme.createRadSelectorDrawable(getThemedColor(Theme.key_listSelector), 0, 0), null, ThemeBind.of(Theme.key_listSelector), getResourceProvider());

        final TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();

        final AvatarDrawable avatarDrawable = new AvatarDrawable();
        avatarDrawable.setInfo(user);

        final FrameLayout avatarContainer = new FrameLayout(getContext()) {
            private final Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (selected) {
                    selectedPaint.setStyle(Paint.Style.STROKE);
                    selectedPaint.setStrokeWidth(dp(1.33f));
                    selectedPaint.setColor(getThemedColor(Theme.key_featuredStickers_addButton));
                    canvas.drawCircle(getWidth() / 2.0f, getHeight() / 2.0f, dp(16), selectedPaint);
                }
                super.dispatchDraw(canvas);
            }
        };
        btn.addView(avatarContainer, LayoutHelper.createLinear(34, 34, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));

        final BackupImageView avatarView = new BackupImageView(getContext());
        if (selected) {
            avatarView.setScaleX(0.833f);
            avatarView.setScaleY(0.833f);
        }
        avatarView.setRoundRadius(dp(16));
        avatarView.getImageReceiver().setCurrentAccount(account);
        avatarView.setForUserOrChat(user, avatarDrawable);
        avatarContainer.addView(avatarView, LayoutHelper.createLinear(32, 32, Gravity.CENTER, 1, 1, 1, 1));

        final TextView textView = new TextView(getContext());
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        ThemeBind.textColor(textView, Theme.key_dialogTextBlack, getResourceProvider());
        textView.setText(UserObject.getUserName(user));
        textView.setMaxLines(2);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        btn.addView(textView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 13, 0, 14, 0));

        return btn;
    }

    @Override
    protected void onViewPagerScrollEnd() {
        if (tabsView != null) {
            selectTab(viewPager.getCurrentPosition(), true);
            setGestureSelectedOverride(0, false);
        }
        blur3_invalidateBlur();
        // ViewPagerActivity resumes the destination after this callback. Sample its final layout too.
        if (tabsView != null) tabsView.postOnAnimation(this::blur3_onFragmentGlassCaptured);
        checkSystemBarColors();
        if (iosBottomSearch != null && getCurrentVisibleFragment() !=
                (settingsSearchOwner != null ? settingsSearchOwner : iosSearchOwner)) {
            iosBottomSearch.closeSearch();
        }
        checkUi_tabsPosition();
    }

    @Override
    protected void onViewPagerTabAnimationUpdate(boolean manual) {
        final boolean isDragByGesture = !manual;

        if (tabsView != null) {
            final float position = viewPager.getPositionAnimated();
            setGestureSelectedOverride(position, isDragByGesture);
            if (isDragByGesture) {
                selectTab(Math.round(position), true);
            }
        }

        checkUi_fadeView();
        blur3_invalidateBlur();
        refreshTabSurfaces();
        contentView.invalidate();
        checkUi_tabsPosition();
    }


    @Override
    protected int getFragmentsCount() {
        return MainTabsManager.getEnabledTabs().size();
    }

    @Override
    protected int getStartPosition() {
        if (false) {
            int settingsPosition = MainTabsManager.getPosition(MainTabsManager.TabType.SETTINGS);
            if (settingsPosition >= 0) {
                return settingsPosition;
            }
        }
        int chatsPosition = MainTabsManager.getPosition(MainTabsManager.TabType.CHATS);
        return chatsPosition >= 0 ? chatsPosition : 0;
    }

    private DialogsActivity dialogsActivity;

    public boolean canUseSystemBack() {
        return viewPager != null && !viewPager.isTouch() && !viewPager.isManualScrolling()
                && viewPager.getCurrentPosition() == getStartPosition();
    }

    public zxc.iconic.xenon.helpers.PredictiveTabBack.Target getPredictiveTabBackTarget() {
        if (viewPager != null && !viewPager.isTouch()) {
            viewPager.finishTabTransitionForPredictiveBack();
        }
        BaseFragment content = getCurrentVisibleFragment();
        if (viewPager == null || viewPager.isTouch() || viewPager.isManualScrolling() || hasShownSheet()
                || visibleDialog != null && visibleDialog.isShowing() || content == null
                || BaseFragment.hasSheets(content) || content.visibleDialog != null && content.visibleDialog.isShowing()
                || content.getActionBar() != null && content.getActionBar().isActionModeShowed()) return null;
        if (!(content instanceof DialogsActivity) && content.getActionBar() != null
                && content.getActionBar().isSearchFieldVisible()) return content.getActionBar().getPredictiveSearchBackTarget();
        if (content instanceof DialogsActivity) {
            zxc.iconic.xenon.helpers.PredictiveTabBack.Target folder = ((DialogsActivity) content).getPredictiveTabBackTarget();
            if (folder != null) return folder;
        }
        if (!content.onBackPressed(false) || viewPager.getCurrentPosition() == getStartPosition()) return null;
        return new zxc.iconic.xenon.helpers.PredictiveTabBack.Target() {
            @Override public boolean begin() { return viewPager.beginPredictiveBack(getStartPosition()); }
            @Override public void update(float progress) { viewPager.updatePredictiveBack(progress); }
            @Override public void end(boolean commit) { viewPager.endPredictiveBack(commit); }
        };
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        final boolean result = super.onBackPressed(invoked);
        if (result) {
            final int startPosition = getStartPosition();
            if (viewPager.getCurrentPosition() != startPosition) {
                if (invoked) {
                    viewPager.scrollToPosition(startPosition);
                }
                return false;
            }
        }
        return result;
    }

    public DialogsActivity prepareDialogsActivity(Bundle bundle) {
        if (bundle == null) {
            bundle = new Bundle();
        }

        bundle.putBoolean("hasMainTabs", !isTabsHidden());
        dialogsActivity = new DialogsActivity(bundle);
        dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
        int chatsPosition = MainTabsManager.getPosition(MainTabsManager.TabType.CHATS);
        if (chatsPosition >= 0) {
            putFragmentAtPosition(chatsPosition, dialogsActivity);
        }
        return dialogsActivity;
    }

    @Override
    protected BaseFragment createBaseFragmentAt(int position) {
        List<MainTabsManager.Tab> enabledTabs = MainTabsManager.getEnabledTabs();
        if (position < 0 || position >= enabledTabs.size()) {
            int fallback = MainTabsManager.getPosition(MainTabsManager.TabType.CHATS);
            if (fallback < 0) {
                fallback = MainTabsManager.getPosition(MainTabsManager.TabType.SETTINGS);
            }
            if (fallback >= 0 && fallback < enabledTabs.size()) {
                position = fallback;
            } else if (!enabledTabs.isEmpty()) {
                position = 0;
            } else {
                Bundle args = new Bundle();
                args.putBoolean("hasMainTabs", !isTabsHidden());
                return new DialogsActivity(args);
            }
        }
        MainTabsManager.TabType type = enabledTabs.get(position).type;
        final boolean hasMainTabs = !isTabsHidden();
        switch (type) {
            case CONTACTS: {
                Bundle args = new Bundle();
                args.putBoolean("needPhonebook", true);
                args.putBoolean("needFinishFragment", false);
                args.putBoolean("hasMainTabs", hasMainTabs);
                return new ContactsActivity(args);
            }
            case CALLS: {
                Bundle args = new Bundle();
                args.putBoolean("needFinishFragment", false);
                args.putBoolean("hasMainTabs", hasMainTabs);
                return new CallLogActivity(args);
            }
            case SETTINGS: {
                Bundle args = new Bundle();
                args.putBoolean("hasMainTabs", hasMainTabs);
                return new SettingsActivity(args);
            }
            case PROFILE: {
                Bundle args = new Bundle();
                args.putLong("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
                args.putBoolean("my_profile", true);
                args.putBoolean("hasMainTabs", hasMainTabs);
                return new ProfileActivity(args);
            }
            case FEED: {
                Bundle args = new Bundle();
                args.putBoolean("hasMainTabs", hasMainTabs);
                FeedActivity feedActivity = new FeedActivity(args);
                feedActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
                return feedActivity;
            }
            case CHATS:
            default: {
                Bundle args = new Bundle();
                args.putBoolean("hasMainTabs", hasMainTabs);
                dialogsActivity = new DialogsActivity(args);
                dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
                return dialogsActivity;
            }
        }
    }

    public DialogsActivity getDialogsActivity() {
        return dialogsActivity;
    }

    /* */

    public GlassTabView[] tabs;
    private List<MainTabsManager.Tab> currentTabsConfig = new ArrayList<>();
    public void selectTab(int position, boolean animated) {
        if (tabsView != null && position >= 0 && position < tabs.length) {
            tabsView.setTabSelected(tabs[position], animated);
            return;
        }
        for (int a = 0; a < tabs.length; a++) {
            GlassTabView tab = tabs[a];
            tab.setSelected(a == position, animated);
        }
    }

    public void setGestureSelectedOverride(float animatedPosition, boolean allow) {
        for (int a = 0; a < tabs.length; a++) {
            final float visibility = Math.max(0, 1f - Math.abs(a - animatedPosition));
            tabs[a].setGestureSelectedOverride(visibility, allow);
        }
        tabsView.invalidate();
    }


    /* * */

    /** [NEWS-PREVIEW] A tab (News) hides the tab bar while its preview stands over the blurred screen. */
    public void setTabsVisibleByTab(boolean visible) {
        animatorTabsVisible.setValue(visible, true);
    }

    public interface TabFragmentDelegate {
        default boolean canParentTabsSlide(MotionEvent ev, boolean forward) {
            return false;
        }

        default void onParentScrollToTop() {

        }

        default void onParentTabAppear() {

        }

        default GlassSourceRenderNode getGlassSource() {
            return null;
        }

        default GlassSourceRenderNode getFrostedGlassSource() {
            return null;
        }
    }

    @Override
    protected boolean canScrollForward(MotionEvent ev) {
        return canScrollInternal(ev, true);
    }

    @Override
    protected boolean canScrollBackward(MotionEvent ev) {
        return canScrollInternal(ev, false);
    }

    private boolean canScrollInternal(MotionEvent ev, boolean forward) {
        // Removed lockout: allow horizontal swiping even when tabs are hidden.
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment instanceof TabFragmentDelegate) {
            final TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
            return delegate.canParentTabsSlide(ev, forward);

        }

        return false;
    }


    /* * */

    private int navigationBarHeight;
    private int insetLeft;
    private int insetRight;

    @NonNull
    @Override
    protected WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);

        int bottomInset = systemInsets.bottom;
        insetLeft = systemInsets.left;
        insetRight = systemInsets.right;

        navigationBarHeight = systemInsets.bottom;
        updateIosSearchImeTarget(insets.getInsets(WindowInsetsCompat.Type.ime()).bottom);
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        updateLayoutWrapper.setPadding(0, 0, 0, bottomInset);

        ViewGroup.MarginLayoutParams lp;
        {
            final int height = navigationBarHeight + updateLayoutHeight + dp(isTabsHidden() ? 0 : DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS);
            lp = (ViewGroup.MarginLayoutParams) fadeView.getLayoutParams();
            if (lp.height != height) {
                lp.height = height;
                fadeView.setLayoutParams(lp);
            }
        }
        {
            int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
            if (tabletLayout) {
                bottomMargin = Math.max(bottomMargin, navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
            }
            lp = (ViewGroup.MarginLayoutParams) viewPager.getLayoutParams();
            if (lp.bottomMargin != bottomMargin || lp.leftMargin != systemInsets.left || lp.rightMargin != systemInsets.right) {
                lp.leftMargin = systemInsets.left;
                lp.rightMargin = systemInsets.right;
                lp.bottomMargin = bottomMargin;
                viewPager.setLayoutParams(lp);
            }
        }

        if (zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            tabsViewWrapper.setPadding(0, 0, 0, 0);
            tabsView.setPadding(systemInsets.left, 0, systemInsets.right, navigationBarHeight);
            ViewGroup.LayoutParams tabsLp = tabsView.getLayoutParams();
            if (tabsLp != null) {
                tabsLp.height = dp(zxc.iconic.xenon.helpers.MainTabsUiHelper.getTabsViewHeightDp()) + navigationBarHeight;
                tabsView.setLayoutParams(tabsLp);
            }
        } else {
            tabsViewWrapper.setPadding(systemInsets.left, 0, systemInsets.right, navigationBarHeight);
        }

        final WindowInsetsCompat consumed = isUpdateLayoutVisible ?
            insets.inset(0, 0, 0, navigationBarHeight) : insets;

        checkUi_tabsPosition();
        checkUi_fadeView();

        return super.onApplyWindowInsets(v, consumed);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.notificationsCountUpdated || id == NotificationCenter.updateInterfaces
                || id == NotificationCenter.dialogsNeedReload || id == NotificationCenter.feedNeedReload
                || id == NotificationCenter.feedUnreadCountChanged) {
            checkUnreadCount(fragmentView != null && fragmentView.isAttachedToWindow());
        } else if (id == NotificationCenter.appUpdateLoading) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(null);
                updateLayout.updateAppUpdateViews(currentAccount, true);
            }
        } else if (id == NotificationCenter.fileLoaded) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadFailed) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadProgressChanged) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(args);
            }
        } else if (id == NotificationCenter.appUpdateAvailable) {
            if (updateLayout != null) {
                updateLayout.updateAppUpdateViews(currentAccount, LaunchActivity.instance != null && LaunchActivity.instance.getMainFragmentsStackSize() == 1);
            }
        } else if (id == NotificationCenter.needSetDayNightTheme) {
            clearAllHiddenFragments();
        } else if (id == NotificationCenter.mainUserInfoChanged) {
            int profilePosition = MainTabsManager.getPosition(MainTabsManager.TabType.PROFILE);
            GlassTabView profileTab = getTabAt(profilePosition);
            if (profileTab != null) {
                profileTab.updateUserAvatar(currentAccount);
            }
        } else if (id == NotificationCenter.contactsPermissionBadgeCheck) {
            checkContactsTabBadge();
        } else if (id == NotificationCenter.mainTabsConfigUpdated) {
            onTabsConfigurationChanged();
        } else if (id == NotificationCenter.callTabsVisibleToggled) {
            onTabsConfigurationChanged();
        }
    }

    private NotificationCenter.ObserversGroup observersGroup;

    @Override
    public boolean onFragmentCreate() {
        observersGroup = NotificationCenter.getInstance(currentAccount)
            .createObserversGroup(this)
            .add(NotificationCenter.fileLoaded)
            .add(NotificationCenter.fileLoadProgressChanged)
            .add(NotificationCenter.fileLoadFailed)
            .add(NotificationCenter.notificationsCountUpdated)
            .add(NotificationCenter.updateInterfaces)
            .add(NotificationCenter.dialogsNeedReload)
            .add(NotificationCenter.feedNeedReload)
            .add(NotificationCenter.feedUnreadCountChanged)
            .add(NotificationCenter.callTabsVisibleToggled)
            .add(NotificationCenter.mainUserInfoChanged)
            .add(NotificationCenter.contactsPermissionBadgeCheck)
            .addGlobal(NotificationCenter.mainTabsConfigUpdated)
            .addGlobal(NotificationCenter.appUpdateAvailable)
            .addGlobal(NotificationCenter.appUpdateLoading)
            .addGlobal(NotificationCenter.needSetDayNightTheme);

        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        cancelIosSearchImeFallback();
        animatorIosSearchVisible.cancel();
        if (iosBottomSearch != null) {
            if (tabsView != null) tabsView.setSearchSurface(null);
            settingsSearchOwner = null;
            iosBottomSearch.dispose();
            iosBottomSearch = null;
            iosSearchOwner = null;
        }
        if (observersGroup != null) {
            observersGroup.removeAllObservers();
            observersGroup = null;
        }

        super.onFragmentDestroy();
    }

    @Override
    public void clearViews() {
        cancelIosSearchImeFallback();
        animatorIosSearchVisible.cancel();
        if (iosBottomSearch != null) {
            if (tabsView != null) tabsView.setSearchSurface(null);
            settingsSearchOwner = null;
            iosBottomSearch.dispose();
            iosBottomSearch = null;
            iosSearchOwner = null;
        }
        super.clearViews();
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_TABS_VISIBLE) {
            checkUi_tabsPosition();
            checkUi_fadeView();
        } else if (id == ANIMATOR_ID_IOS_SEARCH_VISIBLE) {
            checkUi_tabsPosition();
        }
    }

    private void checkUi_fadeView() {
        if (fadeView != null && zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()) {
            fadeView.setVisibility(View.GONE);
            return;
        }
        if (viewPager == null || fadeView == null || isTabsHidden()) {
            return;
        }

        int profilePosition = MainTabsManager.getPosition(MainTabsManager.TabType.PROFILE);
        if (profilePosition < 0) {
            fadeView.setVisibility(View.VISIBLE);
            fadeView.setAlpha(animatorTabsVisible.getFloatValue());
            fadeView.setTranslationY(0);
            return;
        }
        final float animatedPosition = viewPager.getPositionAnimated();
        final float isProfile = 1f - MathUtils.clamp(Math.abs(profilePosition - animatedPosition), 0, 1);
        final float hide = 1f - AndroidUtilities.getNavigationBarThirdButtonsFactor(0, 1f, navigationBarHeight);
        float alpha = (1f - isProfile * hide) * animatorTabsVisible.getFloatValue();
        if (tabletLayout) {
            alpha = 0.0f;
        }

        fadeView.setAlpha(alpha);
        fadeView.setTranslationY(isProfile * dp(48));
        fadeView.setVisibility(alpha > 0 ? View.VISIBLE : View.GONE);
    }

    private void checkUi_tabsPosition() {
        if (tabsView == null || updateLayoutWrapper == null) return;
        if (isTabsHidden()) {
            tabsView.setVisibility(View.GONE);
            if (iosBottomSearch != null) iosBottomSearch.setVisibility(View.GONE);
            return;
        }
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int normalY = -(updateLayoutHeight);
        final int hiddenY = normalY + dp(40);

        final float factor = animatorTabsVisible.getFloatValue();
        final float scale = lerp(0.85f, 1f, factor);

        tabsViewWrapper.setTranslationY(lerp(hiddenY, normalY, factor));
        tabsView.setScaleX(scale);
        tabsView.setScaleY(scale);
        tabsView.setClickable(factor >= 1f);
        tabsView.setEnabled(factor >= 1f);
        tabsView.setAlpha(factor);
        tabsView.setVisibility(factor > 0 ? View.VISIBLE : View.GONE);
        updateIosBottomSearchPosition(factor);
    }

    private void updateIosSearchImeTarget(int inset) {
        if (iosSearchImeTargetInset == inset && (iosSearchImeInset == inset || iosSearchImeFallback != null)) return;
        iosSearchImeTargetInset = inset;
        cancelIosSearchImeFallback();
        if (iosBottomSearch == null || !iosBottomSearch.isAttachedToWindow() || !NekoConfig.iosBottomBar) {
            iosSearchImeInset = inset;
            return;
        }
        // ActionBarLayout forwards insets manually, so some hosts deliver no IME animation frames.
        // Start from the current visual height; native frames take over when they are available.
        iosSearchImeFallback = android.animation.ValueAnimator.ofInt(iosSearchImeInset, inset);
        iosSearchImeFallback.setDuration(org.telegram.ui.ActionBar.AdjustPanLayoutHelper.keyboardDuration);
        iosSearchImeFallback.setInterpolator(org.telegram.ui.ActionBar.AdjustPanLayoutHelper.keyboardInterpolator);
        iosSearchImeFallback.addUpdateListener(animation -> {
            iosSearchImeInset = (int) animation.getAnimatedValue();
            checkUi_tabsPosition();
        });
        iosSearchImeFallback.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (iosSearchImeFallback == animation) iosSearchImeFallback = null;
            }
        });
        iosSearchImeFallback.start();
    }

    private void cancelIosSearchImeFallback() {
        if (iosSearchImeFallback == null) return;
        iosSearchImeFallback.removeAllListeners();
        iosSearchImeFallback.cancel();
        iosSearchImeFallback = null;
    }

    private void finishIosSearchImeAnimation() {
        iosSearchImeAnimationCount = Math.max(0, iosSearchImeAnimationCount - 1);
        if (iosSearchImeAnimationCount == 0) {
            updateIosSearchImeTarget(iosSearchImeTargetInset);
            checkUi_tabsPosition();
        }
    }

    private boolean isIosSearchDestinationDialogs() {
        if (viewPager == null) return getCurrentVisibleFragment() instanceof DialogsActivity || getCurrentVisibleFragment() instanceof SettingsActivity;
        FragmentState destination = fragmentsArr.get(viewPager.getTransitionTargetPosition());
        return destination != null && (destination.fragment instanceof DialogsActivity || destination.fragment instanceof SettingsActivity);
    }

    private float updateIosSearchVisibility(float visibility) {
        boolean enabled = NekoConfig.iosBottomBar && NekoConfig.showMainTabs;
        boolean onDialogs = isIosSearchDestinationDialogs();
        animatorIosSearchVisible.setValue(enabled && onDialogs, contentView.isAttachedToWindow());
        float presence = enabled ? animatorIosSearchVisible.getFloatValue() : 0f;
        float alpha = visibility * presence;
        iosBottomSearch.setAlpha(alpha);
        iosBottomSearch.setVisibility(alpha > 0f ? View.VISIBLE : View.GONE);
        iosBottomSearch.setEnabled(enabled && onDialogs && visibility >= 1f);
        if (Build.VERSION.SDK_INT >= 31) {
            float blur = dp(10) * (1f - presence);
            if (lastIosSearchBlur != blur) {
                iosBottomSearch.setRenderEffect(blur > .01f ? android.graphics.RenderEffect.createBlurEffect(
                        blur, blur, android.graphics.Shader.TileMode.CLAMP) : null);
                lastIosSearchBlur = blur;
            }
        }
        return presence;
    }

    private void updateIosBottomSearchPosition(float visibility) {
        if (iosBottomSearch == null) return;
        boolean enabled = NekoConfig.iosBottomBar && NekoConfig.showMainTabs;
        float presence = updateIosSearchVisibility(visibility);
        float p = enabled ? iosBottomSearch.getProgress() : 0f;
        float barProgress = p * presence;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tabsView.getLayoutParams();
        int reserved = enabled ? dp(52) : 0;
        int left = reserved;
        int right = reserved;
        int gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        if (lp.leftMargin != left || lp.rightMargin != right || lp.gravity != gravity) {
            lp.leftMargin = left; lp.rightMargin = right; lp.gravity = gravity;
            tabsView.setLayoutParams(lp);
        }
        tabsView.setPanelBaseTranslationX(zxc.iconic.xenon.helpers.IosBottomSearchView.barOffset(
                tabsView.getWidth(), p, presence, LocaleController.isRTL, AndroidUtilities.density));
        float collapsedWidth = contentView.getWidth() - insetLeft - insetRight - dp(40);
        iosBottomSearch.setCollapsedOffset(zxc.iconic.xenon.helpers.IosBottomSearchView.collapsedOffset(
                collapsedWidth, tabsView.getWidth(), LocaleController.isRTL, AndroidUtilities.density));
        float scale = lerp(.85f, 1f, visibility) * (1f - .3f * barProgress);
        tabsView.setScaleX(scale);
        tabsView.setScaleY(scale);
        tabsView.setAlpha(visibility * (1f - barProgress));
        tabsView.setEnabled(barProgress < .01f && visibility >= 1f);
        if (Build.VERSION.SDK_INT >= 31) {
            float blur = dp(10) * barProgress;
            if (lastTabsSearchBlur != blur) {
                tabsView.setRenderEffect(blur > .01f ? android.graphics.RenderEffect.createBlurEffect(
                        blur, blur, android.graphics.Shader.TileMode.CLAMP) : null);
                lastTabsSearchBlur = blur;
            }
        }
        FrameLayout.LayoutParams searchLp = (FrameLayout.LayoutParams) iosBottomSearch.getLayoutParams();
        int margin = navigationBarHeight + (int) lerp(0, dp(4), p);
        int sideMargin = (int) lerp(dp(20), dp(12), p);
        int searchLeft = sideMargin + insetLeft, searchRight = sideMargin + insetRight;
        if (searchLp.bottomMargin != margin || searchLp.leftMargin != searchLeft || searchLp.rightMargin != searchRight) {
            searchLp.leftMargin = searchLeft;
            searchLp.rightMargin = searchRight;
            searchLp.bottomMargin = margin;
            iosBottomSearch.setLayoutParams(searchLp);
        }
        int imeOverlap = iosSearchImeInset;
        if (settingsSearchOwner != null && imeOverlap > 0 && contentView.isLaidOut()) {
            // Some window layouts already shorten or pan the pager for the IME.
            contentView.getLocationInWindow(searchWindowPosition);
            int bottomGap = contentView.getRootView().getHeight() - searchWindowPosition[1] - contentView.getHeight();
            imeOverlap -= Math.max(0, bottomGap);
        }
        float keyboardOffset = Math.max(0, imeOverlap - navigationBarHeight) * p;
        int updateHeight = updateLayoutWrapper.isUpdateLayoutVisible() ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        iosBottomSearch.setTranslationY(-keyboardOffset - updateHeight * (1f - p));
        tabsView.setSearchSurface(enabled ? iosBottomSearch : null);
        tabsView.invalidate();
        if (settingsSearchOwner != null) {
            settingsSearchOwner.setSearchKeyboardInset(Math.round(keyboardOffset));
        } else if (iosSearchOwner != null) {
            iosSearchOwner.updateIosBottomSearchInset(navigationBarHeight + Math.round(keyboardOffset));
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = super.getThemeDescriptions();

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::blur3_updateColors;

        return themeDescriptions;
    }

    /* * */

    private void ensureIosSearchButton() {
        if (!NekoConfig.iosBottomBar || !NekoConfig.showMainTabs || iosBottomSearch != null
                || iosSearchFactory == null || contentView == null) return;
        new MainTabsActivityControllerImpl().attachIosBottomSearch(null,
                new org.telegram.ui.Components.FragmentSearchField(getContext(), resourceProvider), () -> {}, () -> {});
    }

    private class MainTabsActivityControllerImpl implements MainTabsActivityController {
        @Override
        public void attachIosBottomSearch(DialogsActivity owner, org.telegram.ui.Components.FragmentSearchField field, Runnable open, Runnable close) {
            if (!NekoConfig.iosBottomBar || iosSearchFactory == null || contentView == null) return;
            if (iosBottomSearch != null && iosBottomSearch.getField() == field) return;
            if (settingsSearchOwner != null && iosBottomSearch != null) iosBottomSearch.closeSearch();
            if (iosBottomSearch != null) {
                if (tabsView != null) tabsView.setSearchSurface(null);
                iosBottomSearch.dispose();
                AndroidUtilities.removeFromParent(iosBottomSearch);
            }
            iosSearchOwner = owner;
            lastIosSearchBlur = Float.NaN;
            iosBottomSearch = new zxc.iconic.xenon.helpers.IosBottomSearchView(getContext(), resourceProvider,
                    field, iosSearchFactory, () -> {
                        if (getCurrentVisibleFragment() instanceof SettingsActivity settings) {
                            settingsSearchOwner = settings;
                            var input = settings.openBottomSearch(iosBottomSearch::closeSearch);
                            iosBottomSearch.setActive(true, true);
                            iosBottomSearch.showField(input);
                            input.editText.requestFocus();
                            AndroidUtilities.showKeyboard(input.editText);
                            return;
                        }
                        iosBottomSearch.showField(null);
                        int chats = MainTabsManager.getPosition(MainTabsManager.TabType.CHATS);
                        if (owner == null) pendingIosSearchOpen = true;
                        if (chats >= 0 && getCurrentVisibleFragment() != owner) viewPager.setPosition(chats);
                        if (owner != null) open.run();
                    }, () -> {
                        if (settingsSearchOwner == null) {
                            close.run();
                        } else {
                            settingsSearchOwner.closeBottomSearch();
                            settingsSearchOwner = null;
                            iosBottomSearch.setActive(false, true);
                        }
                    }, progress -> checkUi_tabsPosition());
            iosBottomSearch.bindTabs(tabsView);
            contentView.addView(iosBottomSearch, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 72,
                    Gravity.BOTTOM, 20, 0, 20, 0));
            checkUi_tabsPosition();
            if (owner != null && pendingIosSearchOpen) {
                pendingIosSearchOpen = false;
                open.run();
            }
        }

        @Override
        public void setIosBottomSearchActive(boolean active, boolean animated) {
            if (iosBottomSearch != null && settingsSearchOwner == null) iosBottomSearch.setActive(active, animated);
        }

        @Override public void setIosBottomSearchBackProgress(float progress) {
            if (iosBottomSearch != null && settingsSearchOwner == null) iosBottomSearch.setPredictiveBackProgress(progress);
        }

        @Override
        public void detachIosBottomSearch(org.telegram.ui.Components.FragmentSearchField field) {
            if (iosBottomSearch != null && iosBottomSearch.getField() == field) {
                if (settingsSearchOwner != null) iosBottomSearch.closeSearch();
                if (tabsView != null) tabsView.setSearchSurface(null);
                iosBottomSearch.dispose();
                AndroidUtilities.removeFromParent(iosBottomSearch);
                iosBottomSearch = null;
                iosSearchOwner = null;
                if (tabsView != null) {
                    tabsView.setPanelBaseTranslationX(0);
                    if (Build.VERSION.SDK_INT >= 31) tabsView.setRenderEffect(null);
                    lastTabsSearchBlur = Float.NaN;
                }
                ensureIosSearchButton();
            }
        }
        @Override
        public void invalidateTabsBackground() {
            if (tabsView != null) {
                tabsView.invalidate();
            }
            if (contentView != null) {
                contentView.invalidate();
            }
        }

        @Override
        public void setTabsVisible(boolean visible) {
            animatorTabsVisible.setValue(visible, true);
        }
    }


    /* Slide */

    @Override
    public boolean canBeginSlide() {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null && fragment.canBeginSlide();
    }

    @Override
    public void onBeginSlide() {
        super.onBeginSlide();
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onBeginSlide();
        }
    }

    @Override
    public void onSlideProgress(boolean isOpen, float progress) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onSlideProgress(isOpen, progress);
        }
    }

    @Override
    public Animator getCustomSlideTransition(boolean topFragment, boolean backAnimation, float distanceToMove) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null ? fragment.getCustomSlideTransition(topFragment, backAnimation, distanceToMove) : null;
    }

    @Override
    public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.prepareFragmentToSlide(topFragment, beginSlide);
        }
    }

    @Override
    public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide, boolean directPredictive) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.prepareFragmentToSlide(topFragment, beginSlide, directPredictive);
        }
    }


    private HintView2 accountSwitchHint;
    private boolean accountSwitchHintShown;

    private void showAccountChangeHint() {
        if (accountSwitchHintShown || isTabsHidden()) return;
        int profilePosition = MainTabsManager.getPosition(MainTabsManager.TabType.PROFILE);
        if (profilePosition < 0) return;

        if (accountSwitchHint == null && MessagesController.getGlobalMainSettings().getInt("accountswitchhint", 0) < 2) {
            AndroidUtilities.runOnUIThread(() -> {
                if (getContext() == null || tabs == null) return;

                final View v = getTabAt(profilePosition);
                if (v == null) {
                    return;
                }
                final float translate = (contentView.getWidth() - ((tabsView.getX() + v.getX()) + v.getWidth()) + v.getWidth() / 2f) / AndroidUtilities.density;

                accountSwitchHint = new HintView2(getContext(), HintView2.DIRECTION_BOTTOM);
                accountSwitchHint.setTranslationY(-navigationBarHeight + dp(4));
                accountSwitchHint.setPadding(dp(7.33f), 0, dp(7.33f), 0);
                accountSwitchHint.setMultilineText(false);
                accountSwitchHint.setCloseButton(true);
                accountSwitchHint.setText(getString(R.string.SwitchAccountHint));
                accountSwitchHint.setJoint(1, -translate + 7.33f);
                contentView.addView(accountSwitchHint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 100, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL, 0, 0, 0, DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
                accountSwitchHint.setOnHiddenListener(() -> AndroidUtilities.removeFromParent(accountSwitchHint));
                accountSwitchHint.setDuration(8000);
                accountSwitchHint.show();
            }, 1500);

            MessagesController.getGlobalMainSettings().edit()
                .putInt("accountswitchhint", MessagesController.getGlobalMainSettings()
                .getInt("accountswitchhint", 0) + 1)
                .apply();
        }

        accountSwitchHintShown = true;
    }


    /* * */

    private final @NonNull GlassSourceColor iBlur3SourceColor;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabGlass;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabFrosted;

    /** The one the tabs draw now; null with the blur off, they are on the color then. */
    @Nullable
    private GlassSourceRenderNode getActiveTabSource() {
        final GlassSettings settings = GlassEngine.getCurrentGlassSettings();
        if (!settings.isBlurEnabled) {
            return null;
        }
        // Material navigation draws no liquid glass (its factory does not allow it), so its drawables use the frosted source.
        final boolean glass = settings.isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33
                && !zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar();
        return glass ? iBlur3SourceTabGlass : iBlur3SourceTabFrosted;
    }

    private final RectF fragmentPosition = new RectF();
    private boolean useMaterialTabsBlur() {
        return zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()
                && SharedConfig.chatBlurEnabled();
    }

    private boolean useFixedMaterialTabsBlur() {
        return zxc.iconic.xenon.helpers.MainTabsUiHelper.isMaterial3NavigationBar()
                && SharedConfig.chatBlurEnabled();
    }


    private final RectF tabsCapturePosition = new RectF();
    private final Runnable onFragmentGlassCaptured = this::blur3_onFragmentGlassCaptured;

    private void blur3_onFragmentGlassCaptured() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && iBlur3SourceTabGlass != null) {
            iBlur3SourceTabGlass.invalidateRenderer();
            iBlur3SourceTabFrosted.invalidateRenderer();
            blur3_invalidateBlur();
            refreshTabSurfaces();
        }
    }

    private void refreshTabSurfaces() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !NekoConfig.iosBottomBar) return;
        GlassSourceRenderNode source = getActiveTabSource();
        if (source == null) return;
        // The panel, lens and search button cache their own display lists outside the page's GlassEngine.
        source.invalidateDisplayListForDrawables();
        if (tabsView != null) tabsView.invalidate();
        if (iosBottomSearch != null) iosBottomSearch.invalidate();
    }

    /** The tabs go to the capture of the page under them: the full width, the place of the shown tabs whatever they do. */
    private void blur3_updateFragmentsGlass() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || contentView == null) {
            return;
        }

        final int updateLayoutHeight = updateLayoutWrapper != null && updateLayoutWrapper.isUpdateLayoutVisible() ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int bottom = contentView.getHeight() - navigationBarHeight - updateLayoutHeight - dp(DialogsActivity.MAIN_TABS_MARGIN);
        final int top = bottom - dp(DialogsActivity.MAIN_TABS_HEIGHT);

        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            final View view = fragment.fragmentView;
            if (view == null || view.getWidth() <= 0 || !(fragment instanceof TabFragmentDelegate)) {
                continue;
            }
            if (!ViewPositionWatcher.computeRectInParent(view, contentView, fragmentPosition)
                    || top >= fragmentPosition.bottom || bottom <= fragmentPosition.top) {
                fragment.setParentGlass(null, null);
            } else {
                final int padding = dp(NekoConfig.iosBottomBar ? 16 : 1);
                tabsCapturePosition.set(0, Math.max(0, top - fragmentPosition.top - padding),
                        view.getWidth(), Math.min(view.getHeight(), bottom - fragmentPosition.top + padding));
                fragment.setParentGlass(tabsCapturePosition, onFragmentGlassCaptured);
            }
        }
    }

    private void blur3_updateTabsBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null) {
            return;
        }
        // Material navigation captures the sharp scene and owns its blur pass:
        // Material keeps its own 24dp radius, independent of both element sliders.
        // Other bottom bars continue to use their delegates' filtered sources.
        final float radius = useFixedMaterialTabsBlur() ? dp(24) : 0f;
        iBlur3SourceTabGlass.setPlainBlur(radius);
        iBlur3SourceTabFrosted.setPlainBlur(radius);
    }

    private void blur3_invalidateBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || fragmentView == null) {
            return;
        }

        blur3_updateTabsBlur();

        final int width = fragmentView.getMeasuredWidth();
        final int height = fragmentView.getMeasuredHeight();

        blur3_updateFragmentsGlass();
        final GlassSourceRenderNode source = getActiveTabSource();
        if (source != null) {
            source.setSize(width, height);
            source.updateDisplayListIfNeeded();
        }
    }

    private void blur3_updateFadeColors() {
        iBlur3SourceColor.setColor(getEstBackgroundColor());
        if (fadeView != null) {
            fadeView.invalidate();
        }
    }

    private void blur3_updateColors() {
        blur3_updateFadeColors();
        if (tabsViewBackground != null) {
            tabsViewBackground.updateColors();
        }
        blur3_invalidateBlur();
        if (fadeView != null) {
            fadeView.invalidate();
        }
        if (tabsView != null) {
            tabsView.invalidate();
        }
        if (tabs != null) {
            for (GlassTabView tabView : tabs) {
                tabView.updateColorsLottie();
            }
        }
    }

    private void rebuildTabsViews(Context context) {
        currentTabsConfig = new ArrayList<>(MainTabsManager.getEnabledTabs());
        tabs = new GlassTabView[currentTabsConfig.size()];
        tabsView.releaseLiquidPressForPopup();
        tabsView.removeAllViews();
        for (int position = 0; position < currentTabsConfig.size(); position++) {
            final int tabPosition = position;
            final MainTabsManager.TabType type = currentTabsConfig.get(position).type;
            final GlassTabView view = MainTabsManager.createTabView(context, resourceProvider, currentAccount, type);
            view.setShowTitle(zxc.iconic.xenon.NekoConfig.showMainTabsTitle);
            view.setMainTabStyle();
            tabs[position] = view;
            if (type == MainTabsManager.TabType.PROFILE || type == MainTabsManager.TabType.SETTINGS) {
                view.setOnLongClickListener(v -> {
                    openAccountSelector(v);
                    return true;
                });
            } else if (type == MainTabsManager.TabType.CHATS) {
                view.setOnLongClickListener(v -> {
                    BackButtonMenuRecent.show(this, v, false, null);
                    return true;
                });
            } else if (type == MainTabsManager.TabType.CONTACTS || type == MainTabsManager.TabType.CALLS || type == MainTabsManager.TabType.FEED) {
                view.setOnLongClickListener(v -> {
                    openTabSettingsPopup(v);
                    return true;
                });
            }
            view.setOnClickListener(v -> {
                if (viewPager.isManualScrolling() || viewPager.isTouch()) {
                    return;
                }
                if (viewPager.getCurrentPosition() == tabPosition) {
                    final BaseFragment fragment = getCurrentVisibleFragment();
                    if (fragment instanceof MainTabsActivity.TabFragmentDelegate) {
                        ((MainTabsActivity.TabFragmentDelegate) fragment).onParentScrollToTop();
                    }
                    return;
                }
                selectTab(tabPosition, true);
                viewPager.scrollToPosition(tabPosition);
            });
            tabsView.addView(view);
            tabsView.setViewVisible(view, true, false);
        }
        tabsView.requestLayout();
    }

    private void onTabsConfigurationChanged() {
        if (tabsView == null) {
            return;
        }

        // Hide tabs visually, but keep swipes working.
        if (tabsViewWrapper != null) {
            tabsViewWrapper.setVisibility(NekoConfig.showMainTabs ? View.VISIBLE : View.GONE);
        }
        if (fadeView != null) {
            fadeView.setVisibility(NekoConfig.showMainTabs ? View.VISIBLE : View.GONE);
        }

        // Capture the active tab type so we can restore the same tab after the rebuild,
        // even if its index changed (because tabs were reordered or some were disabled).
        MainTabsManager.TabType currentType = null;
        if (viewPager != null && currentTabsConfig != null) {
            int current = viewPager.getCurrentPosition();
            if (current >= 0 && current < currentTabsConfig.size()) {
                currentType = currentTabsConfig.get(current).type;
            }
        }

        if (settingsSearchOwner != null && iosBottomSearch != null) iosBottomSearch.closeSearch();
        // Drop the fragment cache. ViewPagerFixed.rebuild(...) below will ask the adapter
        // for a fresh view at the new currentPosition, which will lazily call
        // createBaseFragmentAt(...) for any missing entry in fragmentsArr.
        while (fragmentsArr.size() > 0) {
            dropFragmentAtPosition(fragmentsArr.keyAt(0));
        }

        Context context = getContext() != null ? getContext() : tabsView.getContext();
        rebuildTabsViews(context);

        int count = getFragmentsCount();
        if (count <= 0 || viewPager == null) {
            return;
        }

        int target = currentType != null ? MainTabsManager.getPosition(currentType) : -1;
        if (target < 0) {
            target = getStartPosition();
        }
        int safeTarget = Math.max(0, Math.min(target, count - 1));

        // Snap to the new index without any cross-fade animation between the stale page
        // and the new one. setPosition(...) is a no-op if the index is unchanged.
        viewPager.setPosition(safeTarget);

        // Tell ViewPagerFixed to recreate viewPages[0] from the adapter so the page
        // contents reflect the new fragment set. Without this, the old (already destroyed)
        // fragmentView stays attached to the pager and shows up as a black screen.
        viewPager.rebuild(false);
        viewPager.requestApplyInsets();
        tabsView.requestLayout();
        tabsView.invalidate();
        ensureIosSearchButton();
        checkUi_tabsPosition();
        selectTab(safeTarget, false);

        checkUnreadCount(false);
        checkContactsTabBadge();
        checkUi_fadeView();
        showAccountChangeHint();
    }

    private GlassTabView getTabAt(int position) {
        if (tabs == null || position < 0 || position >= tabs.length) {
            return null;
        }
        return tabs[position];
    }

    private boolean isTabsHidden() {
        return false || !NekoConfig.showMainTabs;
    }

    @Override
    public EdgeToEdgeSupportMode getEdgeToEdgeSupportMode() {
        return EdgeToEdgeSupportMode.FULL;
    }

    @Override
    public void onThemeColorsChanged() {
        try {
            super.onThemeColorsChanged();
            blur3_updateColors();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhite);
    }
}
