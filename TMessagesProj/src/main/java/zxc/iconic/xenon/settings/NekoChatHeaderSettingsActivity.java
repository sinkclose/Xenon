package zxc.iconic.xenon.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.ChatAvatarContainer;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.source.GlassSource;
import org.telegram.utils.glass.source.GlassSourceBitmap;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

import java.util.ArrayList;

import zxc.iconic.xenon.NekoConfig;
import zxc.iconic.xenon.helpers.NonIslandHelper;

public class NekoChatHeaderSettingsActivity extends BaseNekoSettingsActivity {

    private boolean advancedSettings;
    private final int ios27DimmingRow = rowId++;
    private final int ios27DimmingInChatRow = rowId++;
    private final int customizationRow = rowId++;

    private final int removeHeaderPillRow = rowId++;
    private final int mutedRow = rowId++;
    private final int showUnreadRow = rowId++;
    private final int centerHeaderRow = rowId++;
    private final int avatarPlacementRow = rowId++;
    private final int biggerAvatarRow = rowId++;
    private final int blurredFadeViewRow = rowId++;
    private final int progressiveFadeBlurRow = rowId++;
    private final int progressiveFadeBlurSamplesRow = rowId++;
    private final int progressiveFadeBlurRefreshRateRow = rowId++;
    private final int progressiveFadeBlurOtherActivitiesRow = rowId++;
    private final int blurredFadeBlurAmountRow = rowId++;
    private final int blurredFadePixelationRow = rowId++;
    private final int blurredFadeDimmingRow = rowId++;
    private final int blurredFadeDimStrengthRow = rowId++;

    private ActionBar previewActionBar;
    private ChatAvatarContainer previewAvatar;
    private FrameLayout previewContainer;
    private boolean previewM3 = false;
    private boolean previewCenter = false;
    private ActionBarMenuItem previewMoreItem;
    private GlassSource wallpaperSource;
    private GlassSourceRenderNode wallpaperRenderSource;
    private GlassSourceBitmap wallpaperBitmapSource;
    private boolean wallpaperCaptured;

    @Override
    public View createView(android.content.Context context) {
        advancedSettings = isLinkedSetting() || screenRow != null || org.telegram.messenger.ApplicationLoader.applicationContext
                .getSharedPreferences("nekoconfig", android.app.Activity.MODE_PRIVATE)
                .getBoolean("headerBlurAdvanced", false);
        View result = super.createView(context);
        org.telegram.ui.ActionBar.ActionBarMenuItem more = actionBar.createMenu().addItem(900, R.drawable.ic_ab_other);
        more.setOnClickListener(org.telegram.ui.Components.IosPopupOpener.listener(more, v -> {
            ItemOptions options = ItemOptions.makeOptions(this, more);
            options.add(0, LocaleController.getString(advancedSettings
                    ? R.string.HideAdvancedSettings : R.string.ShowAdvancedSettings), () -> {
                advancedSettings = !advancedSettings;
                if (!advancedSettings) {
                    saveAdvancedSettings(false);
                    applySimpleIntensity((NekoConfig.progressiveFadeBlur ? NekoConfig.progressiveFadeBlurMaxRadius : NekoConfig.blurredFadeBlurStrength));
                }
                listView.adapter.update(true);
            });
            options.show();
        }));
        return result;
    }

    private void saveAdvancedSettings(boolean advanced) {
        org.telegram.messenger.ApplicationLoader.applicationContext
                .getSharedPreferences("nekoconfig", android.app.Activity.MODE_PRIVATE)
                .edit().putBoolean("headerBlurAdvanced", advanced).apply();
    }

    private void markAdvancedChange() {
        saveAdvancedSettings(true);
    }

    private void applySimpleIntensity(int blur) {
        NekoConfig.setBlurredFadeBlurStrength(blur);
        NekoConfig.setProgressiveFadeBlurMaxRadius(blur);
        NekoConfig.setProgressiveFadeBlurSamples(BlurIntensity.samples(blur));
        NekoConfig.setBlurredFadePixelation(BlurIntensity.headerPixelation(blur));
        NekoConfig.setProgressiveFadeBlurRefreshRate(120);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        includeChild(NekoConfig.chatHeadersCustomizationEnabled(), "chatHeadersCustomization",
                "removeHeaderPill", "showUnread", "includeMuted", "centerHeader", "biggerAvatar");
        items.add(UItem.asCheck(customizationRow, "Chat headers customization")
                .setChecked(NekoConfig.chatHeadersCustomization).slug("chatHeadersCustomization"));
        items.add(UItem.asShadow(null));
        items.add(UItem.asHeader("Preview"));
        items.add(UItem.asCustom(getOrCreatePreviewContainer()));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader("Header"));
        items.add(UItem.asCheck(removeHeaderPillRow, "Remove header pill").setEnabled(NekoConfig.chatHeadersCustomizationEnabled()).setChecked(NekoConfig.material3ChatHeaders).slug("removeHeaderPill"));
        items.add(UItem.asCheck(showUnreadRow, LocaleController.getString(R.string.ChatBackShowUnread)).setEnabled(NekoConfig.chatHeadersCustomizationEnabled()).setChecked(NekoConfig.chatBackShowUnread).slug("showUnread"));
        if (includeChild(NekoConfig.chatBackShowUnread, "showUnread", "includeMuted")) {
            items.add(UItem.asCheck(mutedRow, LocaleController.getString(R.string.ChatBackIncludeMuted))
                    .setEnabled(NekoConfig.chatHeadersCustomizationEnabled()).setChecked(NekoConfig.chatBackIncludeMuted).slug("includeMuted"));
        }
        items.add(UItem.asCheck(centerHeaderRow, LocaleController.getString(R.string.CenterChatHeader)).setEnabled(NekoConfig.chatHeadersCustomizationEnabled()).setChecked(NekoConfig.centerChatHeader).slug("centerHeader"));
        items.add(UItem.asCheck(biggerAvatarRow, "Bigger avatar").setEnabled(NekoConfig.chatHeadersCustomizationEnabled()).setChecked(NekoConfig.biggerAvatar).slug("biggerAvatar"));
        items.add(UItem.asCheck(blurredFadeViewRow, LocaleController.getString(R.string.BlurredFadeView)).setChecked(NekoConfig.blurredFadeView).slug("blurredFadeView"));
        items.add(UItem.asCheck(progressiveFadeBlurOtherActivitiesRow,
                LocaleController.getString(R.string.ProgressiveFadeBlurOtherActivities),
                LocaleController.getString(R.string.ProgressiveFadeBlurOtherActivitiesInfo))
                .setChecked(NekoConfig.progressiveFadeBlurOtherActivities).slug("progressiveFadeBlurOtherActivities"));
        if (includeChild(NekoConfig.fadeViewOtherActivities(), "progressiveFadeBlurOtherActivities", "ios27Dimming", "ios27DimmingInChat")) {
            items.add(UItem.asCheck(ios27DimmingRow, "iOS 27 dimming")
                    .setChecked(NekoConfig.ios27Dimming).slug("ios27Dimming"));
            if (includeChild(NekoConfig.ios27Dimming, "ios27Dimming", "ios27DimmingInChat")) {
                items.add(UItem.asCheck(ios27DimmingInChatRow, "Apply in chat activity")
                        .setChecked(NekoConfig.ios27DimmingInChat).slug("ios27DimmingInChat"));
            }
        }
        if (includeChild(NekoConfig.blurredFadeView, "blurredFadeView", "progressiveFadeBlur", "progressiveFadeBlurSamples", "progressiveFadeBlurRefreshRate", "blurredFadeBlurAmount", "blurredFadePixelation")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                items.add(UItem.asCheck(progressiveFadeBlurRow, LocaleController.getString(R.string.ProgressiveFadeBlur)).setChecked(NekoConfig.progressiveFadeBlur).slug("progressiveFadeBlur"));
                if (includeChild(NekoConfig.progressiveFadeBlur && advancedSettings, "progressiveFadeBlur", "progressiveFadeBlurSamples", "progressiveFadeBlurRefreshRate")) {
                    items.add(SeekbarCellFactory.of(progressiveFadeBlurSamplesRow,
                            new SeekbarConfig(LocaleController.getString(R.string.ProgressiveFadeBlurSamples),
                                    "3", "25", 3, 25, 2,
                                    progress -> {
                                        int v = Math.max(3, Math.min(25, Math.round(progress)));
                                        if (v != NekoConfig.progressiveFadeBlurSamples) {
                                            markAdvancedChange();
                                            NekoConfig.setProgressiveFadeBlurSamples(v);
                                        }
                                    }),
                            NekoConfig.progressiveFadeBlurSamples).slug("progressiveFadeBlurSamples"));
                    items.add(SeekbarCellFactory.of(progressiveFadeBlurRefreshRateRow,
                            new SeekbarConfig(LocaleController.getString(R.string.ProgressiveFadeBlurRefreshRate),
                                    "15", "120", 15, 120, 1,
                                    progress -> {
                                        int v = Math.max(15, Math.min(120, Math.round(progress)));
                                        if (v != NekoConfig.progressiveFadeBlurRefreshRate) {
                                            markAdvancedChange();
                                            NekoConfig.setProgressiveFadeBlurRefreshRate(v);
                                        }
                                    }),
                            NekoConfig.progressiveFadeBlurRefreshRate).slug("progressiveFadeBlurRefreshRate"));
                }
            }
            items.add(SeekbarCellFactory.of(blurredFadeBlurAmountRow,
                    new SeekbarConfig(LocaleController.getString(!advancedSettings && NekoConfig.progressiveFadeBlur ? R.string.ProgressiveIntensity : R.string.BlurredFadeBlurAmount),
                            "0", "40", 0, 40,
                            progress -> {
                                int v = Math.max(0, Math.min(40, Math.round(progress)));
                                if (!advancedSettings) {
                                    applySimpleIntensity(v);
                                    return;
                                }
                                markAdvancedChange();
                                if (v != NekoConfig.blurredFadeBlurStrength || v != NekoConfig.progressiveFadeBlurMaxRadius) {
                                    NekoConfig.setBlurredFadeBlurStrength(v);
                                    NekoConfig.setProgressiveFadeBlurMaxRadius(v);
                                }
                            }),
                    NekoConfig.progressiveFadeBlur ? NekoConfig.progressiveFadeBlurMaxRadius : NekoConfig.blurredFadeBlurStrength).slug("blurredFadeBlurAmount"));
            if (advancedSettings) {
            items.add(SeekbarCellFactory.of(blurredFadePixelationRow,
                    new SeekbarConfig(LocaleController.getString(R.string.BlurredFadePixelation),
                            "1", "16", 1, 16,
                            progress -> {
                                int v = Math.max(1, Math.min(16, Math.round(progress)));
                                if (v != NekoConfig.blurredFadePixelation) {
                                            markAdvancedChange();
                                    NekoConfig.setBlurredFadePixelation(v);
                                }
                            }),
                    NekoConfig.blurredFadePixelation).slug("blurredFadePixelation"));
            }
        }
        items.add(UItem.asCheck(blurredFadeDimmingRow, LocaleController.getString(R.string.BlurredFadeDimming)).setChecked(NekoConfig.blurredFadeDimming).slug("blurredFadeDimming"));
        if (includeChild(NekoConfig.blurredFadeDimming && advancedSettings, "blurredFadeDimming", "blurredFadeDimStrength")) {
            items.add(SeekbarCellFactory.of(blurredFadeDimStrengthRow,
                    new SeekbarConfig(LocaleController.getString(R.string.BlurredFadeDimStrength),
                            "0", "100", 0, 100,
                            progress -> {
                                int v = Math.max(0, Math.min(100, Math.round(progress)));
                                if (v != NekoConfig.blurredFadeDimStrength) {
                                    markAdvancedChange();
                                    NekoConfig.setBlurredFadeDimStrength(v);
                                }
                            }),
                    NekoConfig.blurredFadeDimStrength).slug("blurredFadeDimStrength"));
        }
        items.add(TextSettingsCellFactory.of(avatarPlacementRow, LocaleController.getString(R.string.AvatarPlacement), placementName(effectivePlacement())).setEnabled(NekoConfig.chatHeadersCustomizationEnabled()));
        items.add(UItem.asShadow(null));
    }

    private int effectivePlacement() {
        int placement = NekoConfig.getChatAvatarPlacement();
        return placement == NekoConfig.AVATAR_PLACEMENT_CENTER && !NekoConfig.useCenteredChatHeader()
                ? NekoConfig.AVATAR_PLACEMENT_LEFT : placement;
    }

    private String placementName(int placement) {
        if (placement == NekoConfig.AVATAR_PLACEMENT_CENTER) {
            return LocaleController.getString(R.string.AvatarPlacementCenter);
        } else if (placement == NekoConfig.AVATAR_PLACEMENT_RIGHT) {
            return LocaleController.getString(R.string.AvatarPlacementRight);
        }
        return LocaleController.getString(R.string.AvatarPlacementLeft);
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        var id = item.id;
        if (id == ios27DimmingRow) {
            NekoConfig.setIos27Dimming(!NekoConfig.ios27Dimming);
            listView.adapter.update(true);
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == ios27DimmingInChatRow) {
            NekoConfig.setIos27DimmingInChat(!NekoConfig.ios27DimmingInChat);
            listView.adapter.update(true);
        } else if (id == customizationRow) {
            NekoConfig.setChatHeadersCustomization(!NekoConfig.chatHeadersCustomization);
            listView.adapter.update(true);
            updatePreview();
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == removeHeaderPillRow) {
            NekoConfig.toggleMaterial3ChatHeaders();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.material3ChatHeaders);
            }
            updatePreview();
        } else if (id == showUnreadRow) {
            NekoConfig.toggleChatBackShowUnread();
            if (actionBar.backButtonImageView != null) actionBar.backButtonImageView.invalidate();
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
            listView.adapter.update(true);
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.chatBackShowUnread);
            }
            updatePreview();
        } else if (id == mutedRow) {
            NekoConfig.toggleChatBackIncludeMuted();
            updatePreview();
            listView.adapter.update(true);
        } else if (id == centerHeaderRow) {
            NekoConfig.toggleCenterChatHeader();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.centerChatHeader);
            }
            if (!NekoConfig.centerChatHeader && NekoConfig.avatarPlacement == NekoConfig.AVATAR_PLACEMENT_CENTER) {
                NekoConfig.setAvatarPlacement(NekoConfig.AVATAR_PLACEMENT_LEFT);
            }
            notifyItemChanged(avatarPlacementRow);
            updatePreview();
        } else if (id == biggerAvatarRow) {
            NekoConfig.toggleBiggerAvatar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.biggerAvatar);
            }
            updatePreview();
        } else if (id == blurredFadeViewRow) {
            final boolean otherWasActive = NekoConfig.progressiveFadeBlurOtherActivitiesEnabled();
            NekoConfig.toggleBlurredFadeView();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.blurredFadeView);
            }
            if (!NekoConfig.materialActivityHeaders && !otherWasActive && NekoConfig.progressiveFadeBlurOtherActivitiesEnabled()) {
                showRestartBulletin();
            }
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
            }
        } else if (id == progressiveFadeBlurRow) {
            // Enabling the master blur can newly activate the blur fade in
            // other activities whose controller is created in createView:
            // restart is required, otherwise Dialogs keeps an opaque rect
            // with no fade view (controller null).
            final boolean otherWasActive = NekoConfig.progressiveFadeBlurOtherActivitiesEnabled();
            NekoConfig.toggleProgressiveFadeBlur();
            if (NekoConfig.progressiveFadeBlur && !advancedSettings) applySimpleIntensity(NekoConfig.progressiveFadeBlurMaxRadius);
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.progressiveFadeBlur);
            }
            if (!NekoConfig.materialActivityHeaders && !otherWasActive && NekoConfig.progressiveFadeBlurOtherActivitiesEnabled()) {
                showRestartBulletin();
            }
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
            }
            notifyItemChanged(blurredFadeBlurAmountRow);
        } else if (id == progressiveFadeBlurOtherActivitiesRow) {
            NekoConfig.toggleProgressiveFadeBlurOtherActivities();
            listView.adapter.update(true);
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.progressiveFadeBlurOtherActivities);
            }
            // The blur controller is created in createView: restart when it
            // needs to be created now. The plain fade appears live regardless.
            if (!NekoConfig.materialActivityHeaders && NekoConfig.progressiveFadeBlurOtherActivitiesEnabled()) {
                showRestartBulletin();
            }
        } else if (id == blurredFadeDimmingRow) {
            NekoConfig.toggleBlurredFadeDimming();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.blurredFadeDimming);
            }
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
            }
        } else if (id == avatarPlacementRow) {
            int current = effectivePlacement();
            ItemOptions options = ItemOptions.makeOptions(this, view).setMinWidth(190);
            options.addText(LocaleController.getString(R.string.AvatarPlacement), 14);
            options.addChecked(current == NekoConfig.AVATAR_PLACEMENT_LEFT, LocaleController.getString(R.string.AvatarPlacementLeft), () -> setPlacement(NekoConfig.AVATAR_PLACEMENT_LEFT));
            options.addCheckedIf(NekoConfig.centerChatHeader, current == NekoConfig.AVATAR_PLACEMENT_CENTER, LocaleController.getString(R.string.AvatarPlacementCenter), () -> setPlacement(NekoConfig.AVATAR_PLACEMENT_CENTER));
            options.addChecked(current == NekoConfig.AVATAR_PLACEMENT_RIGHT, LocaleController.getString(R.string.AvatarPlacementRight), () -> setPlacement(NekoConfig.AVATAR_PLACEMENT_RIGHT));
            options.show();
        }
    }

    private void setPlacement(int placement) {
        NekoConfig.setAvatarPlacement(placement);
        notifyItemChanged(avatarPlacementRow);
        updatePreview();
    }

    private FrameLayout getOrCreatePreviewContainer() {
        if (previewContainer != null) return previewContainer;
        if (getContext() == null) return new FrameLayout(getContext() == null ? null : getContext());

        int currentAccount = UserConfig.selectedAccount;
        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(UserConfig.getInstance(currentAccount).clientUserId);
        if (user == null) user = UserConfig.getInstance(currentAccount).getCurrentUser();
        String userName = user != null ? UserObject.getUserName(user) : "User";
        String onlineText = LocaleController.getString(R.string.Online);

        previewContainer = new FrameLayout(getContext()) {
            private Paint scrimPaint = new Paint();
            private final NotificationCenter notifications = NotificationCenter.getInstance(currentAccount);
            private final NotificationCenter.NotificationCenterDelegate unreadObserver =
                    (id, account, args) -> updateUnreadPreview();

            @Override
            protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                notifications.addObserver(unreadObserver, NotificationCenter.dialogsUnreadCounterChanged);
                notifications.addObserver(unreadObserver, NotificationCenter.dialogsNeedReload);
                updateUnreadPreview();
            }

            @Override
            protected void onDetachedFromWindow() {
                notifications.removeObserver(unreadObserver, NotificationCenter.dialogsUnreadCounterChanged);
                notifications.removeObserver(unreadObserver, NotificationCenter.dialogsNeedReload);
                super.onDetachedFromWindow();
            }

            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                captureWallpaperSource();
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                Drawable wallpaper = Theme.getCachedWallpaperNonBlocking();
                if (wallpaper == null) wallpaper = Theme.getCachedWallpaper();
                if (wallpaper != null) {
                    wallpaper.setBounds(0, 0, getWidth(), getHeight());
                    wallpaper.draw(canvas);
                } else {
                    canvas.drawColor(Theme.getColor(Theme.key_chat_wallpaper, resourcesProvider));
                }
                scrimPaint.setColor(0x33000000);
                canvas.drawRect(0, 0, getWidth(), getHeight(), scrimPaint);
                if (!wallpaperCaptured) {
                    captureWallpaperSource();
                }
                super.dispatchDraw(canvas);
                if (previewActionBar != null) {
                    previewActionBar.drawMaterialChatCorners(canvas, previewActionBar.getHeight());
                }
            }

            private boolean drawWallpaperInto(Canvas canvas) {
                Drawable wallpaper = Theme.getCachedWallpaperNonBlocking();
                if (wallpaper == null) wallpaper = Theme.getCachedWallpaper();
                if (wallpaper == null) return false;
                wallpaper.setAlpha(255);
                wallpaper.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
                wallpaper.draw(canvas);
                return true;
            }

            private void captureWallpaperSource() {
                if (wallpaperSource == null || previewActionBar == null || getMeasuredWidth() <= 0 || getMeasuredHeight() <= 0) return;
                boolean recorded = false;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wallpaperRenderSource != null) {
                    if (wallpaperRenderSource.inRecording()) return;
                    Canvas c = wallpaperRenderSource.beginRecording(getMeasuredWidth(), getMeasuredHeight());
                    recorded = drawWallpaperInto(c);
                    wallpaperRenderSource.endRecording();
                    wallpaperRenderSource.setGlassBlur(AndroidUtilities.dpf2(8f));
                } else if (wallpaperBitmapSource != null) {
                    Canvas c = wallpaperBitmapSource.beginRecording(getMeasuredWidth(), getMeasuredHeight());
                    recorded = drawWallpaperInto(c);
                    wallpaperBitmapSource.endRecording();
                    wallpaperBitmapSource.setParentSize(getMeasuredWidth(), getMeasuredHeight(), 0);
                }
                if (!recorded) return;
                wallpaperCaptured = true;
                previewActionBar.invalidate();
            }
        };
        previewContainer.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.displaySize.y / 2 + AndroidUtilities.dp(80)));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            wallpaperRenderSource = new GlassSourceRenderNode(null);
            wallpaperSource = wallpaperRenderSource;
        } else {
            wallpaperBitmapSource = new GlassSourceBitmap();
            wallpaperSource = wallpaperBitmapSource;
        }
        BlurredBackgroundDrawableViewFactory factory = new BlurredBackgroundDrawableViewFactory(wallpaperSource);
        factory.setLiquidGlassEffectAllowed(!NonIslandHelper.chatHeader() && LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS));
        BlurredBackgroundProvider colorProvider = BlurredBackgroundProviderImpl.topPanelChatActivity(resourcesProvider);

        previewActionBar = new ActionBar(getContext(), resourcesProvider);
        previewActionBar.setOccupyStatusBar(false);
        previewActionBar.setTitle("");
        previewActionBar.nonIsland = NonIslandHelper.chatHeader();
        previewActionBar.materialChatHeader = NekoConfig.materialChatElements;
        previewM3 = NekoConfig.useCustomHeaderPill();
        previewCenter = NekoConfig.useCenteredChatHeader();
        previewActionBar.m3ChatHeader = previewM3;
        previewActionBar.setupGlass(factory, colorProvider, false);

        previewAvatar = new ChatAvatarContainer(getContext(), null, false, resourcesProvider) {
            @Override
            public int getVisualWidth() {
                return previewCenter ? super.getVisualWidth() : Integer.MAX_VALUE;
            }
        };
        previewAvatar.setOccupyStatusBar(false);
        previewAvatar.setUserAvatar(user, true);
        previewAvatar.setTitle(userName, false, false, false, false, null, false);
        previewAvatar.setSubtitle(onlineText);
        previewAvatar.setGlassMode();
        previewAvatar.setM3HeaderMode(previewM3);
        previewAvatar.setBiggerAvatar(NekoConfig.useBiggerChatAvatar());

        BackDrawable backDrawable = new BackDrawable(false);
        backDrawable.setColor(0xFFFFFFFF);
        previewActionBar.setItemsColor(0xFFFFFFFF, false);
        previewActionBar.setBackButtonDrawable(backDrawable);
        backDrawable.setColor(0xFFFFFFFF);
        previewActionBar.addView(previewAvatar, 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT, 52, 0, 52, 0));
        ActionBarMenu menu = previewActionBar.createMenu();
        previewMoreItem = menu.addItem(999, R.drawable.ic_ab_other);
        menu.setGlassMode(!NonIslandHelper.chatHeader());
        menu.setTranslationX(NonIslandHelper.chatHeader() ? 0 : -AndroidUtilities.dp(10));
        previewActionBar.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(56)));

        previewContainer.addView(previewActionBar);
        previewContainer.post(() -> previewActionBar.checkAvatarContainerWidth(false));
        applyPreviewPlacement();
        return previewContainer;
    }

    private void updateUnreadPreview() {
        if (previewActionBar == null) return;
        boolean showUnread = NekoConfig.chatHeadersCustomizationEnabled() && NekoConfig.chatBackShowUnread;
        boolean includeMuted = NekoConfig.chatBackIncludeMuted;
        int unread = showUnread ? org.telegram.ui.ChatActivity.countChatBackUnread(getMessagesController(), 0, includeMuted, false) : 0;
        previewActionBar.setChatBackUnreadCount(showUnread, unread > 0 ? unread : (includeMuted ? 2 : 1));
    }

    private void applyPreviewPlacement() {
        if (previewActionBar == null || previewAvatar == null) return;
        int placement = effectivePlacement();
        boolean textOnlyPill = previewCenter && placement != NekoConfig.AVATAR_PLACEMENT_CENTER;
        boolean avatarRight = placement == NekoConfig.AVATAR_PLACEMENT_RIGHT;
        updateUnreadPreview();
        previewActionBar.centerChatHeader = previewCenter && placement == NekoConfig.AVATAR_PLACEMENT_CENTER;
        previewActionBar.textOnlyPill = textOnlyPill;
        previewAvatar.setAvatarPlacement(placement);
        previewAvatar.setTextOnlyPill(textOnlyPill);
        previewActionBar.setChatAvatarContainer(previewCenter ? previewAvatar : null);
        if (previewAvatar.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) previewAvatar.getLayoutParams();
            lp.rightMargin = avatarRight ? AndroidUtilities.dp(6) : AndroidUtilities.dp(52);
            previewAvatar.setLayoutParams(lp);
        }
        if (avatarRight) {
            previewAvatar.setRightTextInset(AndroidUtilities.dp(16));
            previewAvatar.setRightAnchorView(previewMoreItem);
        } else if (textOnlyPill) {
            previewAvatar.setRightTextInset(AndroidUtilities.dp(16));
            previewAvatar.setRightAnchorView(null);
        } else {
            previewAvatar.setRightTextInset(0);
            previewAvatar.setRightAnchorView(null);
        }
        if (previewMoreItem != null && previewMoreItem.getIconView() != null) {
            previewMoreItem.getIconView().setVisibility(avatarRight ? View.INVISIBLE : View.VISIBLE);
        }
        if (previewMoreItem != null) {
            previewActionBar.avatarRightBigger = avatarRight && NekoConfig.useBiggerChatAvatar();
        }
        previewAvatar.setTranslationX(0);
        previewAvatar.setAvatarOffset(0);
        previewActionBar.requestLayout();
        previewAvatar.requestLayout();
        previewContainer.post(() -> {
            previewActionBar.checkAvatarContainerWidth(false);
            previewAvatar.requestLayout();
            previewContainer.invalidate();
            previewActionBar.invalidate();
            previewAvatar.invalidate();
        });
    }

    private void updatePreview() {
        if (previewActionBar == null || previewAvatar == null || previewContainer == null) return;
        if (previewActionBar.nonIsland != NonIslandHelper.chatHeader()) {
            previewContainer = null;
            previewAvatar = null;
            previewActionBar = null;
            wallpaperCaptured = false;
            listView.adapter.update(true);
            return;
        }
        previewM3 = NekoConfig.useCustomHeaderPill();
        previewCenter = NekoConfig.useCenteredChatHeader();
        previewActionBar.m3ChatHeader = previewM3;
        previewAvatar.setM3HeaderMode(previewM3);
        previewAvatar.setBiggerAvatar(NekoConfig.useBiggerChatAvatar());
        applyPreviewPlacement();
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.ChatHeaderSettings);
    }

    @Override
    protected String getKey() {
        return "ch";
    }
}
