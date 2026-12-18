package zxc.iconic.xenon.settings;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ChatAvatarContainer;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ProfileGooeyView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

import zxc.iconic.xenon.NekoConfig;
import zxc.iconic.xenon.helpers.EmojiHelper;
import zxc.iconic.xenon.helpers.PopupHelper;

public class NekoAppearanceSettingsActivity extends BaseNekoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {

    private ProfileGooeyView gooeyOffsetPreview;
    private final int selectFontRow = rowId++;
    private ClientFontPicker fontPicker;
    private final int material3Row = rowId++;
    private final int monetThemeRow = rowId++;
    private final int material3MessageBubblesRow = rowId++;
    private boolean material3Expanded;
    private final int materialActivityHeadersRow = rowId++;
    private final int materialChatElementsRow = rowId++;
    private final int materialHeadersInDialogsRow = rowId++;
    private final int materialListItemsInDialogsRow = rowId++;
    private final int ios26Row = rowId++;
    private final int iosLikeInputFieldRow = rowId++;
    private final int liquidChatElementsRow = rowId++;
    private final int iosSwitchesRow = rowId++;
    private final int iosListItemsRow = rowId++;
    private final int iosSlidersRow = rowId++;
    private final int iosSegmentsRow = rowId++;
    private final int iosBottomBarRow = rowId++;
    private final int iosMediaPlayerRow = rowId++;
    private final int iosPopupsRow = rowId++;
    private final int material3PopupsRow = rowId++;
    private boolean ios26Expanded;

    @Override
    public void prepareLinkedScreen(String row) {
        super.prepareLinkedScreen(row);
        switch (row) {
            case "material3MessageBubbles", "materialChatElements", "materialActivityHeaders",
                    "materialHeadersInDialogs", "material3Switches", "m3SectionsStyle", "materialListItemsInDialogs",
                    "materialSliders", "material3BottomNavigationBar", "md3Folders", "loadingIndicators",
                    "wavyProgress", "material3Popups", "material3Dialogs" -> material3Expanded = true;
            case "iosMediaPlayer", "iosPopups", "iosLikeInputField", "liquidChatElements",
                    "iosSwitches", "iosListItems", "iosSliders", "iosSegments", "iosBottomBar" -> ios26Expanded = true;
        }
    }

    @Override
    public View createView(Context context) {
        View view = super.createView(context);
        gooeyOffsetPreview = new ProfileGooeyView(context) {
            private final int[] screenLocation = new int[2];

            @Override
            public void draw(Canvas canvas) {
                getLocationOnScreen(screenLocation);
                canvas.save();
                canvas.translate(-screenLocation[0], -screenLocation[1]);
                drawEndTarget(canvas);
                canvas.restore();
            }
        };
        gooeyOffsetPreview.setGooeyEndOffsetDp(NekoConfig.gooeyAvatarOffset);
        gooeyOffsetPreview.setAlpha(0f);
        contentView.addView(gooeyOffsetPreview, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        return view;
    }

    private void setGooeyOffsetPreviewVisible(boolean visible) {
        if (gooeyOffsetPreview == null) return;
        gooeyOffsetPreview.animate().cancel();
        if (visible) {
            gooeyOffsetPreview.setGooeyEndOffsetDp(NekoConfig.gooeyAvatarOffset);
            gooeyOffsetPreview.setAlpha(1f);
        } else {
            gooeyOffsetPreview.animate().alpha(0f).setDuration(250)
                    .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (gooeyOffsetPreview != null) {
            gooeyOffsetPreview.animate().cancel();
            gooeyOffsetPreview.setAlpha(0f);
        }
    }

    private final int emojiSetsRow = rowId++;
    private final int navigationSettingsRow = rowId++;
    private final int appBarShadowRow = rowId++;
    private final int formatTimeWithSecondsRow = rowId++;
    private final int disableNumberRoundingRow = rowId++;

    private final int hideStoriesRow = rowId++;
    private final int mediaPreviewRow = rowId++;

    private final int hideAllTabRow = rowId++;
    private final int tabsTitleTypeRow = rowId++;
    private final int tabsPositionRow = rowId++;

    private final int blurSettingsRow = rowId++;
    private final int redesignedProfileRow = rowId++;
    private final int adaptProfileColorsToAvatarRow = rowId++;
    private final int disableGooeyAvatarAnimationRow = rowId++;
    private final int gooeyAvatarOffsetRow = rowId++;
    private final int keepUnreadChatsOnTopRow = rowId++;
    private final int miniSenderAvatarRow = rowId++;
    private final int keepUnreadArchivedOnTopRow = rowId++;
    private final int smoothlyMoveChatsRow = rowId++;
    private final int material3SwitchesRow = rowId++;
    private final int m3SectionsStyleRow = rowId++;
    private final int materialSlidersRow = rowId++;
    private final int material3ChatHeadersRow = rowId++;
    private final int loadingIndicatorsRow = rowId++;
    private final int wavyProgressRow = rowId++;
    private final int seekbarRow = rowId++;
    private final int chatHeaderSettingsRow = rowId++;
    private final int centeredTitleRow = rowId++;
    private final int nonIslandTabBarsRow = rowId++;
    private final int nonIslandGlobalSearchRow = rowId++;
    private final int material3BottomNavigationBarRow = rowId++;
    private final int md3FoldersRow = rowId++;
    private final int material3DialogsRow = rowId++;
    private final int avatarShapeRow = rowId++;
    private final int nonIslandChatElementsRow = rowId++;

    private final int textAnimationSettingsRow = rowId++;
    private final int roundedBulletinRow = rowId++;

    private final int liquidGlassRow = rowId++;

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.emojiLoaded);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        if (gooeyOffsetPreview != null) {
            gooeyOffsetPreview.animate().cancel();
            gooeyOffsetPreview = null;
        }
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.emojiLoaded && listView != null) {
            notifyItemChanged(emojiSetsRow, PARTIAL);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(LocaleController.getString(R.string.BlurAndLiquidGlass)));
        items.add(TextSettingsCellFactory.of(blurSettingsRow, LocaleController.getString(R.string.BlurSettings), "\u203A").slug("blurSettings"));
        items.add(TextSettingsCellFactory.of(liquidGlassRow, LocaleController.getString(R.string.BlurAndLiquidGlass), "\u203A").slug("liquidGlass"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Navigation)));
        items.add(TextSettingsCellFactory.of(navigationSettingsRow, LocaleController.getString(R.string.NavigationSettings), "\u203A").slug("navigationSettings"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ChangeChannelNameColor2)));
        items.add(EmojiSetCellFactory.of(emojiSetsRow, LocaleController.getString(R.string.EmojiSets)).slug("emojiSets"));
        items.add(UItem.asCheck(redesignedProfileRow, LocaleController.getString(R.string.RedesignedProfile)).setChecked(NekoConfig.redesignedProfile).slug("redesignedProfile"));
        items.add(UItem.asCheck(adaptProfileColorsToAvatarRow, LocaleController.getString(R.string.AdaptProfileColorsToAvatar)).setChecked(NekoConfig.adaptProfileColorsToAvatar).slug("adaptProfileColorsToAvatar"));
        items.add(UItem.asCheck(disableGooeyAvatarAnimationRow, LocaleController.getString(R.string.DisableGooeyAvatarAnimation)).setChecked(!NekoConfig.gooeyAvatarAnimation).slug("disableGooeyAvatarAnimation"));
        SeekbarConfig offsetConfig = new SeekbarConfig(
                LocaleController.getString(R.string.GooeyAvatarOffset),
                LocaleController.getString(R.string.GooeyAvatarOffsetLeft),
                LocaleController.getString(R.string.GooeyAvatarOffsetRight),
                -100, 100, 1,
                progress -> {
                    NekoConfig.setGooeyAvatarOffset(Math.round(progress));
                    if (gooeyOffsetPreview != null) {
                        gooeyOffsetPreview.setGooeyEndOffsetDp(NekoConfig.gooeyAvatarOffset);
                    }
                });
        offsetConfig.onDragStateChanged = this::setGooeyOffsetPreviewVisible;
        items.add(SeekbarCellFactory.of(gooeyAvatarOffsetRow, offsetConfig, NekoConfig.gooeyAvatarOffset).slug("gooeyAvatarOffset"));
        items.add(UItem.asCheck(keepUnreadChatsOnTopRow, LocaleController.getString(R.string.KeepUnreadChatsOnTop)).setChecked(NekoConfig.keepUnreadChatsOnTop).slug("keepUnreadChatsOnTop"));
        items.add(UItem.asCheck(miniSenderAvatarRow, LocaleController.getString(R.string.MiniSenderAvatar)).setChecked(NekoConfig.miniSenderAvatar).slug("miniSenderAvatar"));
        if (includeChild(NekoConfig.keepUnreadChatsOnTop, "keepUnreadChatsOnTop", "keepUnreadArchivedOnTop")) {
            items.add(UItem.asCheck(keepUnreadArchivedOnTopRow, LocaleController.getString(R.string.KeepUnreadArchivedOnTop)).setChecked(NekoConfig.keepUnreadArchivedOnTop).slug("keepUnreadArchivedOnTop"));
        }
        items.add(UItem.asCheck(smoothlyMoveChatsRow, LocaleController.getString(R.string.SmoothlyMoveChats)).setChecked(NekoConfig.smoothlyMoveChats).slug("smoothlyMoveChats"));
        items.add(UItem.asCheck(roundedBulletinRow, LocaleController.getString(R.string.RoundedBulletin)).setChecked(NekoConfig.roundedBulletin).slug("roundedBulletin"));
        items.add(UItem.asCheck(appBarShadowRow, LocaleController.getString(R.string.DisableAppBarShadow)).slug("appBarShadow").setChecked(NekoConfig.disableAppBarShadow));
        items.add(UItem.asCheck(formatTimeWithSecondsRow, LocaleController.getString(R.string.FormatWithSeconds)).slug("formatTimeWithSeconds").setChecked(NekoConfig.formatTimeWithSeconds));
        items.add(UItem.asCheck(disableNumberRoundingRow, LocaleController.getString(R.string.DisableNumberRounding), "4.8K -> 4777").slug("disableNumberRounding").setChecked(NekoConfig.disableNumberRounding));
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            items.add(TextSettingsCellFactory.of(monetThemeRow, LocaleController.getString(R.string.MonetTheme),
                    LocaleController.getString(NekoConfig.monetBrighter ? R.string.MonetThemeBrighter : R.string.MonetThemeSystem)).slug("monetTheme"));
        }
        items.add(UItem.asExpandableSwitch(material3Row, "Material Design 3", material3Count() + "/15")
                .setChecked(material3Count() > 0).setCollapsed(!material3Expanded)
                .setClickCallback(v -> setMaterial3Enabled(material3Count() == 0)).slug("material3"));
        if (material3Expanded || isLinkedSetting()) {
        items.add(UItem.asRoundCheckbox(material3MessageBubblesRow, LocaleController.getString(R.string.Material3MessageBubbles))
                .setChecked(NekoConfig.material3MessageBubbles).slug("material3MessageBubbles"));
        items.add(UItem.asRoundCheckbox(materialChatElementsRow, "Chat elements")
                .setChecked(NekoConfig.materialChatElements).slug("materialChatElements"));
        items.add(UItem.asRoundCheckbox(materialActivityHeadersRow, "Headers")
                .setChecked(NekoConfig.materialActivityHeaders).slug("materialActivityHeaders"));
        if (includeChild(NekoConfig.materialActivityHeaders, "materialActivityHeaders", "materialHeadersInDialogs")) {
            items.add(UItem.asRoundCheckbox(materialHeadersInDialogsRow, "Apply in dialogs activity too")
                    .setChecked(NekoConfig.materialHeadersInDialogs).slug("materialHeadersInDialogs"));
        }
        items.add(UItem.asRoundCheckbox(material3SwitchesRow, LocaleController.getString(R.string.Switches)).setChecked(NekoConfig.material3Switches).slug("material3Switches"));
        items.add(UItem.asRoundCheckbox(m3SectionsStyleRow, LocaleController.getString(R.string.ListItems)).setChecked(NekoConfig.m3SectionsStyle).slug("m3SectionsStyle"));
        if (includeChild(NekoConfig.m3SectionsStyle, "m3SectionsStyle", "materialListItemsInDialogs")) {
            items.add(UItem.asRoundCheckbox(materialListItemsInDialogsRow, "List items for dialogs activity")
                    .setChecked(NekoConfig.materialListItemsInDialogs).slug("materialListItemsInDialogs"));
        }
        items.add(UItem.asRoundCheckbox(materialSlidersRow, LocaleController.getString(R.string.MaterialSliders)).setChecked(NekoConfig.materialSliders).slug("materialSliders"));
        items.add(UItem.asRoundCheckbox(material3BottomNavigationBarRow, LocaleController.getString(R.string.BottomNavigationBar)).setChecked(NekoConfig.material3BottomNavigationBar).slug("material3BottomNavigationBar"));
        items.add(UItem.asRoundCheckbox(md3FoldersRow, LocaleController.getString(R.string.Md3Folders)).setChecked(NekoConfig.md3Folders).slug("md3Folders"));
        items.add(InfoCheckboxCellFactory.of(loadingIndicatorsRow, LocaleController.getString(R.string.LoadingIndicators), NekoConfig.wavyEnabled, this::showLoadingIndicatorsInfo).slug("loadingIndicators"));
        if (includeChild(NekoConfig.wavyEnabled, "loadingIndicators", "wavyProgress")) {
            items.add(UItem.asRoundCheckbox(wavyProgressRow, LocaleController.getString(R.string.WavyProgressIndicator)).setChecked(NekoConfig.wavyProgressEnabled).slug("wavyProgress"));
        }
        items.add(UItem.asRoundCheckbox(seekbarRow, "Seekbar").setChecked(NekoConfig.wavySeekbar).slug("seekbar"));
        items.add(UItem.asRoundCheckbox(material3PopupsRow, LocaleController.getString(R.string.Material3Popups)).setChecked(NekoConfig.material3Popups).slug("material3Popups"));
        items.add(InfoCheckboxCellFactory.of(material3DialogsRow, LocaleController.getString(R.string.Material3Dialogs), NekoConfig.material3Dialogs, this::showDialogsInfo).slug("material3Dialogs"));
        }
        items.add(UItem.asExpandableSwitch(ios26Row, "iOS design", ios26Count() + "/9")
                .setChecked(ios26Count() > 0).setCollapsed(!ios26Expanded)
                .setClickCallback(v -> setIos26Enabled(ios26Count() == 0)).slug("ios26"));
        if (ios26Expanded || isLinkedSetting()) {
            items.add(UItem.asRoundCheckbox(iosMediaPlayerRow, "Media player").setChecked(NekoConfig.iosMediaPlayer).slug("iosMediaPlayer"));
            items.add(UItem.asRoundCheckbox(iosPopupsRow, "Popups").setChecked(NekoConfig.iosPopups).slug("iosPopups"));
            items.add(UItem.asRoundCheckbox(iosLikeInputFieldRow, LocaleController.getString(R.string.IosLikeInputField)).setChecked(NekoConfig.iosLikeInputField).slug("iosLikeInputField"));
            items.add(UItem.asRoundCheckbox(liquidChatElementsRow, LocaleController.getString(R.string.LiquidChatElements)).setChecked(NekoConfig.liquidChatElements).slug("liquidChatElements"));
            items.add(UItem.asRoundCheckbox(iosSwitchesRow, LocaleController.getString(R.string.Switches)).setChecked(NekoConfig.iosSwitches).slug("iosSwitches"));
            items.add(UItem.asRoundCheckbox(iosListItemsRow, LocaleController.getString(R.string.ListItems)).setChecked(NekoConfig.iosListItems).slug("iosListItems"));
            items.add(UItem.asRoundCheckbox(iosSlidersRow, LocaleController.getString(R.string.MaterialSliders)).setChecked(NekoConfig.iosSliders).slug("iosSliders"));
            items.add(UItem.asRoundCheckbox(iosSegmentsRow, LocaleController.getString(R.string.Md3Folders)).setChecked(NekoConfig.iosSegments).slug("iosSegments"));
            items.add(UItem.asRoundCheckbox(iosBottomBarRow, LocaleController.getString(R.string.BottomNavigationBar)).setChecked(NekoConfig.iosBottomBar).slug("iosBottomBar"));
        }
        items.add(TextSettingsCellFactory.of(avatarShapeRow, LocaleController.getString(R.string.Avatars), "\u203A").slug("avatarShape"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader("Chat Header"));
        items.add(TextSettingsCellFactory.of(chatHeaderSettingsRow, LocaleController.getString(R.string.ChatHeaderSettings), "\u203A").slug("chatHeaderSettings"));
        items.add(InfoCheckCellFactory.of(centeredTitleRow, LocaleController.getString(R.string.CenteredTitle), NekoConfig.centerTitle, () -> showCenteredTitleInfo()).slug("centeredTitle"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.NonIslandUI)));
        items.add(UItem.asCheck(nonIslandTabBarsRow, LocaleController.getString(R.string.NonIslandTabBars)).setChecked(NekoConfig.nonIslandTabBars).slug("nonIslandTabBars"));
        items.add(UItem.asCheck(nonIslandGlobalSearchRow, LocaleController.getString(R.string.NonIslandGlobalSearch)).setChecked(NekoConfig.nonIslandGlobalSearch).slug("nonIslandGlobalSearch"));
        items.add(UItem.asCheck(nonIslandChatElementsRow, LocaleController.getString(R.string.NonIslandChatElements)).setChecked(NekoConfig.nonIslandChatElements).slug("nonIslandChatElements"));
        items.add(UItem.asShadow(LocaleController.getString(R.string.InuNonIslandHint)));

        items.add(UItem.asHeader(LocaleController.getString(R.string.TextAnimation)));
        items.add(TextSettingsCellFactory.of(textAnimationSettingsRow, LocaleController.getString(R.string.TextAnimation), "\u203A").slug("textAnimationSettings"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.SavedDialogsTab)));
        items.add(UItem.asCheck(hideStoriesRow, LocaleController.getString(R.string.HideStories)).slug("hideStories").setChecked(NekoConfig.hideStories));
        items.add(UItem.asCheck(mediaPreviewRow, LocaleController.getString(R.string.MediaPreview)).slug("mediaPreview").setChecked(NekoConfig.mediaPreview));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Filters)));
        items.add(UItem.asCheck(hideAllTabRow, LocaleController.getString(R.string.HideAllTab)).slug("hideAllTab").setChecked(NekoConfig.hideAllTab));
        items.add(TextSettingsCellFactory.of(tabsTitleTypeRow, LocaleController.getString(R.string.TabTitleType), switch (NekoConfig.tabsTitleType) {
            case NekoConfig.TITLE_TYPE_TEXT ->
                    LocaleController.getString(R.string.TabTitleTypeText);
            case NekoConfig.TITLE_TYPE_ICON ->
                    LocaleController.getString(R.string.TabTitleTypeIcon);
            default -> LocaleController.getString(R.string.TabTitleTypeMix);
        }).slug("tabsTitleType"));
        items.add(TextSettingsCellFactory.of(tabsPositionRow, LocaleController.getString(R.string.TabsPosition), LocaleController.getString(NekoConfig.bottomFilterTabs ? R.string.TabsPositionBottom : R.string.TabsPositionTop)).slug("tabsPosition"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ClientFont)));
        items.add(TextSettingsCellFactory.of(selectFontRow, LocaleController.getString(R.string.ClientSelectFont), selectedFontName()).slug("selectFont"));
        items.add(UItem.asShadow(LocaleController.getString(R.string.ClientFontHint)));

    }

    private void refreshActivitySwitches() {
        View root = getParentActivity() != null ? getParentActivity().getWindow().getDecorView() : fragmentView;
        if (root == null) return;
        org.telegram.ui.Components.Switch.invalidateAllSwitches(root);
        zxc.iconic.xenon.helpers.SliderStyleHelper.invalidateAll(root);
        // Also catch rows attached by the pending adapter/layout update.
        root.post(() -> {
            org.telegram.ui.Components.Switch.invalidateAllSwitches(root);
            zxc.iconic.xenon.helpers.SliderStyleHelper.invalidateAll(root);
        });
    }

    private void refreshListStyle() {
        listView.adapter.update(false);
        listView.adapter.notifyDataSetChanged();
        listView.invalidateItemDecorations();
        parentLayout.rebuildAllFragmentViews(false, false);
        refreshActivitySwitches();
    }

    private int ios26Count() {
        return (NekoConfig.iosMediaPlayer ? 1 : 0) + (NekoConfig.iosPopups ? 1 : 0) + (NekoConfig.iosLikeInputField ? 1 : 0) + (NekoConfig.liquidChatElements ? 1 : 0) + (NekoConfig.iosSwitches ? 1 : 0) + (NekoConfig.iosListItems ? 1 : 0) + (NekoConfig.iosSliders ? 1 : 0) + (NekoConfig.iosBottomBar ? 1 : 0) + (NekoConfig.iosSegments ? 1 : 0);
    }

    private void setIos26Enabled(boolean enabled) {
        if (NekoConfig.iosMediaPlayer != enabled) NekoConfig.toggleIosMediaPlayer();
        if (NekoConfig.iosPopups != enabled) NekoConfig.toggleIosPopups();
        if (NekoConfig.iosLikeInputField != enabled) NekoConfig.toggleIosLikeInputField();
        if (NekoConfig.liquidChatElements != enabled) NekoConfig.toggleLiquidChatElements();
        if (NekoConfig.iosSwitches != enabled) NekoConfig.toggleIosSwitches();
        if (NekoConfig.iosListItems != enabled) NekoConfig.toggleIosListItems();
        if (NekoConfig.iosSliders != enabled) NekoConfig.toggleIosSliders();
        if (NekoConfig.iosSegments != enabled) NekoConfig.toggleIosSegments();
        if (NekoConfig.iosBottomBar != enabled) NekoConfig.toggleIosBottomBar();
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainTabsConfigUpdated);
        refreshListStyle();
    }

    private int material3Count() {
        return (NekoConfig.material3MessageBubbles ? 1 : 0) + (NekoConfig.materialChatElements ? 1 : 0) + (NekoConfig.wavySeekbar ? 1 : 0) + (NekoConfig.material3Switches ? 1 : 0) + (NekoConfig.m3SectionsStyle ? 1 : 0) + (NekoConfig.materialSliders ? 1 : 0) + (NekoConfig.material3BottomNavigationBar ? 1 : 0) + (NekoConfig.md3Folders ? 1 : 0) + (NekoConfig.wavyEnabled ? 1 : 0) + (NekoConfig.wavyProgressEnabled ? 1 : 0) + (NekoConfig.material3Dialogs ? 1 : 0) + (NekoConfig.material3Popups ? 1 : 0) + (NekoConfig.materialActivityHeaders ? 1 : 0) + (NekoConfig.materialActivityHeaders && NekoConfig.materialHeadersInDialogs ? 1 : 0) + (NekoConfig.m3SectionsStyle && NekoConfig.materialListItemsInDialogs ? 1 : 0);
    }

    private void setMaterial3Enabled(boolean enabled) {
        NekoConfig.setMaterialChatElements(enabled);
        if (NekoConfig.material3MessageBubbles != enabled) NekoConfig.toggleMaterial3MessageBubbles();
        if (enabled && NekoConfig.replaceDialogsWithSheet) NekoConfig.toggleReplaceDialogsWithSheet();
        if (NekoConfig.material3Switches != enabled) NekoConfig.toggleMaterial3Switches();
        if (NekoConfig.m3SectionsStyle != enabled) NekoConfig.toggleM3SectionsStyle();
        if (NekoConfig.materialSliders != enabled) NekoConfig.toggleMaterialSliders();
        if (NekoConfig.material3BottomNavigationBar != enabled) NekoConfig.toggleMaterial3BottomNavigationBar();
        if (NekoConfig.md3Folders != enabled) NekoConfig.toggleMd3Folders();
        if (NekoConfig.wavyEnabled != enabled) NekoConfig.toggleWavyEnabled();
        if (NekoConfig.wavyProgressEnabled != enabled) NekoConfig.toggleWavyProgressEnabled();
        if (NekoConfig.wavySeekbar != enabled) NekoConfig.toggleWavySeekbar();
        if (NekoConfig.material3Dialogs != enabled) NekoConfig.toggleMaterial3Dialogs();
        if (NekoConfig.material3Popups != enabled) NekoConfig.toggleMaterial3Popups();
        if (NekoConfig.materialHeadersInDialogs != enabled) NekoConfig.toggleMaterialHeadersInDialogs();
        if (NekoConfig.materialListItemsInDialogs != enabled) NekoConfig.toggleMaterialListItemsInDialogs();
        setMaterialActivityHeadersEnabled(enabled);
        refreshListStyle();
        showRestartBulletin();
    }

    private void setMaterialActivityHeadersEnabled(boolean enabled) {
        if (NekoConfig.materialActivityHeaders != enabled) NekoConfig.toggleMaterialActivityHeaders();
        syncMaterialHeader();
        listView.adapter.update(true);
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        var id = item.id;
        if (id == selectFontRow) {
            fontPicker().show();
        } else if (id == monetThemeRow && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            ArrayList<String> options = new ArrayList<>();
            options.add(LocaleController.getString(R.string.MonetThemeSystem));
            options.add(LocaleController.getString(R.string.MonetThemeBrighter));
            PopupHelper.show(options, LocaleController.getString(R.string.MonetTheme), NekoConfig.monetBrighter ? 1 : 0,
                    getParentActivity(), view, i -> {
                        if (NekoConfig.monetBrighter == (i == 1)) return;
                        NekoConfig.setMonetBrighter(i == 1);
                        zxc.iconic.xenon.helpers.MonetHelper.refreshPalette();
                        if (Theme.getActiveTheme().isMonet()) {
                            Theme.applyTheme(Theme.getActiveTheme(), false, Theme.isCurrentThemeNight());
                            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(true, true);
                        } else {
                            listView.adapter.update(true);
                        }
                    }, resourcesProvider);
        } else if (id == material3MessageBubblesRow) {
            NekoConfig.toggleMaterial3MessageBubbles();
            listView.adapter.update(true);
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == material3Row) {
            material3Expanded = !material3Expanded;
            listView.adapter.update(true);
        } else if (id == materialActivityHeadersRow) {
            setMaterialActivityHeadersEnabled(!NekoConfig.materialActivityHeaders);
        } else if (id == materialChatElementsRow) {
            NekoConfig.setMaterialChatElements(!NekoConfig.materialChatElements);
            listView.adapter.update(true);
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == materialListItemsInDialogsRow) {
            NekoConfig.toggleMaterialListItemsInDialogs();
            refreshListStyle();
        } else if (id == materialHeadersInDialogsRow) {
            NekoConfig.toggleMaterialHeadersInDialogs();
            listView.adapter.update(true);
        } else if (id == ios26Row) {
            ios26Expanded = !ios26Expanded;
            listView.adapter.update(true);
        } else if (id == iosLikeInputFieldRow) {
            NekoConfig.toggleIosLikeInputField();
            listView.adapter.update(true);
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == liquidChatElementsRow) {
            NekoConfig.toggleLiquidChatElements();
            listView.adapter.update(true);
        } else if (id == iosSwitchesRow) {
            NekoConfig.toggleIosSwitches();
            listView.adapter.update(true);
            parentLayout.rebuildAllFragmentViews(false, false);
            refreshActivitySwitches();
        } else if (id == iosListItemsRow) {
            NekoConfig.toggleIosListItems();
            refreshListStyle();
        } else if (id == iosSlidersRow) {
            NekoConfig.toggleIosSliders();
            listView.adapter.update(true);
            parentLayout.rebuildAllFragmentViews(false, false);
            refreshActivitySwitches();
        } else if (id == iosMediaPlayerRow) {
            NekoConfig.toggleIosMediaPlayer();
            listView.adapter.update(true);
        } else if (id == iosPopupsRow) {
            NekoConfig.toggleIosPopups();
            listView.adapter.update(true);
        } else if (id == material3PopupsRow) {
            NekoConfig.toggleMaterial3Popups();
            listView.adapter.update(true);
        } else if (id == iosSegmentsRow) {
            NekoConfig.toggleIosSegments();
            listView.adapter.update(true);
            refreshListStyle();
        } else if (id == iosBottomBarRow) {
            NekoConfig.toggleIosBottomBar();
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainTabsConfigUpdated);
            refreshListStyle();
        } else if (id == textAnimationSettingsRow) {
            presentFragment(new NekoTextAnimationSettingsActivity());
        } else if (id == navigationSettingsRow) {
            presentFragment(new NekoNavigationSettingsActivity());
        } else if (id == emojiSetsRow) {
            presentFragment(new NekoEmojiSettingsActivity());
        } else if (id == disableNumberRoundingRow) {
            NekoConfig.toggleDisableNumberRounding();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.disableNumberRounding);
            }
        } else if (id == appBarShadowRow) {
            NekoConfig.toggleDisableAppBarShadow();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.disableAppBarShadow);
            }
            if (actionBarBackground != null) actionBarBackground.invalidate();
        } else if (id == mediaPreviewRow) {
            NekoConfig.toggleMediaPreview();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.mediaPreview);
            }
        } else if (id == hideStoriesRow) {
            NekoConfig.toggleHideStories();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideStories);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.storiesEnabledUpdate);
        } else if (id == formatTimeWithSecondsRow) {
            NekoConfig.toggleFormatTimeWithSeconds();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.formatTimeWithSeconds);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == hideAllTabRow) {
            NekoConfig.toggleHideAllTab();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideAllTab);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
            getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged);
        } else if (id == md3FoldersRow) {
            NekoConfig.toggleMd3Folders();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.md3Folders);
            }
            showRestartBulletin();
        } else if (id == tabsTitleTypeRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeText));
            types.add(NekoConfig.TITLE_TYPE_TEXT);
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeIcon));
            types.add(NekoConfig.TITLE_TYPE_ICON);
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeMix));
            types.add(NekoConfig.TITLE_TYPE_MIX);
            PopupHelper.show(arrayList, LocaleController.getString(R.string.TabTitleType), types.indexOf(NekoConfig.tabsTitleType), getParentActivity(), view, i -> {
                NekoConfig.setTabsTitleType(types.get(i));
                item.textValue = arrayList.get(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
            }, resourcesProvider);
        } else if (id == tabsPositionRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabsPositionTop));
            arrayList.add(LocaleController.getString(R.string.TabsPositionBottom));
            PopupHelper.show(arrayList, LocaleController.getString(R.string.TabsPosition), NekoConfig.bottomFilterTabs ? 1 : 0, getParentActivity(), view, i -> {
                NekoConfig.setBottomFilterTabs(i == 1);
                item.textValue = arrayList.get(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(false, false);
            }, resourcesProvider);
        } else if (id == blurSettingsRow) {
            presentFragment(new NekoBlurSettingsActivity());
        } else if (id == redesignedProfileRow) {
            NekoConfig.toggleRedesignedProfile();
            listView.adapter.update(true);
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == adaptProfileColorsToAvatarRow) {
            NekoConfig.toggleAdaptProfileColorsToAvatar();
            listView.adapter.update(true);
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == disableGooeyAvatarAnimationRow) {
            NekoConfig.toggleGooeyAvatarAnimation();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(!NekoConfig.gooeyAvatarAnimation);
            }
            showRestartBulletin();
        } else if (id == keepUnreadChatsOnTopRow) {
            NekoConfig.toggleKeepUnreadChatsOnTop();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.keepUnreadChatsOnTop);
            }
            showRestartBulletin();
            listView.adapter.update(true);
        } else if (id == miniSenderAvatarRow) {
            NekoConfig.toggleMiniSenderAvatar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.miniSenderAvatar);
            }
        } else if (id == keepUnreadArchivedOnTopRow) {
            NekoConfig.toggleKeepUnreadArchivedOnTop();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.keepUnreadArchivedOnTop);
            }
        } else if (id == smoothlyMoveChatsRow) {
            NekoConfig.toggleSmoothlyMoveChats();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.smoothlyMoveChats);
            }
        } else if (id == material3SwitchesRow) {
            NekoConfig.toggleMaterial3Switches();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.material3Switches);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
            refreshActivitySwitches();
        } else if (id == m3SectionsStyleRow) {
            NekoConfig.toggleM3SectionsStyle();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.m3SectionsStyle);
            }
            refreshListStyle();
        } else if (id == materialSlidersRow) {
            NekoConfig.toggleMaterialSliders();
            refreshActivitySwitches();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.materialSliders);
            }
            listView.adapter.update(true);
        } else if (id == nonIslandTabBarsRow) {
            NekoConfig.toggleNonIslandTabBars();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.nonIslandTabBars);
            }
        } else if (id == nonIslandGlobalSearchRow) {
            NekoConfig.toggleNonIslandGlobalSearch();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.nonIslandGlobalSearch);
            }
        } else if (id == nonIslandChatElementsRow) {
            if (!NekoConfig.nonIslandChatElements && (NekoConfig.chatHeadersCustomization || NekoConfig.materialChatElements)) {
                showHeaderConflictBulletin(NekoConfig.materialChatElements ? "Material Chat elements" : "Chat headers customization", LocaleController.getString(R.string.NonIslandChatElements), () -> {
                    NekoConfig.toggleNonIslandChatElements();
                    listView.adapter.update(true);
                    if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
                });
                return;
            }
            NekoConfig.toggleNonIslandChatElements();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.nonIslandChatElements);
            }
            if (parentLayout != null) parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == material3ChatHeadersRow) {
            if (!NekoConfig.material3ChatHeaders && NekoConfig.nonIslandChatElements) {
                showHeaderConflictBulletin(LocaleController.getString(R.string.NonIslandChatElements), LocaleController.getString(R.string.Material3ChatHeaders), () -> {
                    NekoConfig.toggleNonIslandChatElements();
                    NekoConfig.toggleMaterial3ChatHeaders();
                    listView.adapter.update(true);
                });
                return;
            }
            NekoConfig.toggleMaterial3ChatHeaders();
            if (view instanceof InfoCheckCell) {
                ((InfoCheckCell) view).setChecked(NekoConfig.material3ChatHeaders);
            }
        } else if (id == loadingIndicatorsRow) {
            NekoConfig.toggleWavyEnabled();
            if (view instanceof InfoCheckCell) {
                ((InfoCheckCell) view).setChecked(NekoConfig.wavyEnabled);
            }
            listView.adapter.update(true);
        } else if (id == seekbarRow) {
            NekoConfig.toggleWavySeekbar();
            listView.adapter.update(true);
        } else if (id == wavyProgressRow) {
            NekoConfig.toggleWavyProgressEnabled();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.wavyProgressEnabled);
            }
        } else if (id == material3BottomNavigationBarRow) {
            NekoConfig.toggleMaterial3BottomNavigationBar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.material3BottomNavigationBar);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == material3DialogsRow) {
            if (!NekoConfig.material3Dialogs && NekoConfig.replaceDialogsWithSheet) {
                showMaterial3DialogsConflictBulletin();
                return;
            }
            NekoConfig.toggleMaterial3Dialogs();
            if (view instanceof InfoCheckCell) {
                ((InfoCheckCell) view).setChecked(NekoConfig.material3Dialogs);
            }
            listView.adapter.update(true);
        } else if (id == avatarShapeRow) {
            presentFragment(new NekoAvatarShapeSettingsActivity());
        } else if (id == roundedBulletinRow) {
            NekoConfig.toggleRoundedBulletin();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.roundedBulletin);
            }
        } else if (id == liquidGlassRow) {
            presentFragment(new NekoLiquidGlassSettingsActivity());
        } else if (id == chatHeaderSettingsRow) {
            presentFragment(new NekoChatHeaderSettingsActivity());
        } else if (id == centeredTitleRow) {
            NekoConfig.toggleCenterTitle();
            item.checked = NekoConfig.centerTitle;
            if (view instanceof InfoCheckCell) {
                ((InfoCheckCell) view).setChecked(NekoConfig.centerTitle);
            }
            syncCenterTitle(true);
            // Live-apply with a 300ms ease-out on every screen in the stack
            // instead of rebuilding views (which would snap, not glide).
            if (parentLayout != null) {
                for (BaseFragment fragment : parentLayout.getFragmentStack()) {
                    if (fragment == this) {
                        continue;
                    }
                    if (fragment instanceof BaseNekoSettingsActivity) {
                        ((BaseNekoSettingsActivity) fragment).syncCenterTitle(true);
                    } else if (fragment instanceof org.telegram.ui.SettingsActivity) {
                        ((org.telegram.ui.SettingsActivity) fragment).syncCenterTitle(true);
                    } else if (fragment instanceof org.telegram.ui.MainTabsActivity) {
                        BaseFragment visible = ((org.telegram.ui.MainTabsActivity) fragment).getCurrentVisibleFragment();
                        if (visible instanceof org.telegram.ui.SettingsActivity) {
                            ((org.telegram.ui.SettingsActivity) visible).syncCenterTitle(true);
                        }
                    } else if (fragment instanceof DialogsActivity) {
                        ((DialogsActivity) fragment).syncCenterTitle(true);
                    }
                }
            }
        }
        if (id == material3SwitchesRow || id == m3SectionsStyleRow || id == materialSlidersRow
                || id == material3BottomNavigationBarRow || id == md3FoldersRow
                || id == loadingIndicatorsRow || id == wavyProgressRow || id == material3DialogsRow || id == material3PopupsRow) {
            listView.adapter.update(true);
        }
    }

    private void showLoadingIndicatorsInfo() {
        if (getParentActivity() == null) return;
        org.telegram.ui.ActionBar.BottomSheet sheet = new org.telegram.ui.ActionBar.BottomSheet(getParentActivity(), false, resourcesProvider);
        sheet.setTitle(LocaleController.getString(R.string.LoadingIndicators));

        LinearLayout container = new LinearLayout(getParentActivity());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(16), AndroidUtilities.dp(24), AndroidUtilities.dp(24));

        org.telegram.ui.Components.MediaActionDrawable[] previewMads = new org.telegram.ui.Components.MediaActionDrawable[2];

        View previewView = new View(getParentActivity()) {
            private final org.telegram.ui.Components.CircularProgressDrawable defaultCpd;
            private final org.telegram.ui.Components.CircularProgressDrawable md3Cpd;
            private final org.telegram.ui.Components.MediaActionDrawable defaultMad;
            private final org.telegram.ui.Components.MediaActionDrawable md3Mad;
            {
                int color = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider);
                defaultCpd = new org.telegram.ui.Components.CircularProgressDrawable(color);
                defaultCpd.size = AndroidUtilities.dp(36);
                defaultCpd.thickness = AndroidUtilities.dp(3);
                defaultCpd.setCallback(this);
                md3Cpd = new org.telegram.ui.Components.CircularProgressDrawable(color);
                md3Cpd.size = AndroidUtilities.dp(36);
                md3Cpd.thickness = AndroidUtilities.dp(3);
                md3Cpd.setCallback(this);
                defaultMad = new org.telegram.ui.Components.MediaActionDrawable();
                defaultMad.setColor(color);
                defaultMad.setCallback(this);
                defaultMad.setIcon(org.telegram.ui.Components.MediaActionDrawable.ICON_CANCEL, false);
                defaultMad.setProgress(0, false);
                md3Mad = new org.telegram.ui.Components.MediaActionDrawable();
                md3Mad.setColor(color);
                md3Mad.setCallback(this);
                md3Mad.setIcon(org.telegram.ui.Components.MediaActionDrawable.ICON_CANCEL, false);
                md3Mad.setProgress(0, false);
                previewMads[0] = defaultMad;
                previewMads[1] = md3Mad;
                setWillNotDraw(false);
            }
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                int w = getWidth();
                int halfW = w / 2;
                int cpdSize = AndroidUtilities.dp(60);
                int madSize = AndroidUtilities.dp(48);
                int cy1 = getHeight() / 4;
                int cy2 = 3 * getHeight() / 4;
                int leftCenterX = halfW / 2;
                int rightCenterX = halfW + halfW / 2;
                boolean savedWavy = zxc.iconic.xenon.NekoConfig.wavyEnabled;

                zxc.iconic.xenon.NekoConfig.wavyEnabled = false;
                defaultCpd.setBounds(leftCenterX - cpdSize / 2, cy1 - cpdSize / 2, leftCenterX + cpdSize / 2, cy1 + cpdSize / 2);
                defaultCpd.draw(canvas);
                defaultMad.setBounds(leftCenterX - madSize / 2, cy2 - madSize / 2, leftCenterX + madSize / 2, cy2 + madSize / 2);
                defaultMad.draw(canvas);

                zxc.iconic.xenon.NekoConfig.wavyEnabled = true;
                md3Cpd.setBounds(rightCenterX - cpdSize / 2, cy1 - cpdSize / 2, rightCenterX + cpdSize / 2, cy1 + cpdSize / 2);
                md3Cpd.draw(canvas);
                md3Mad.setBounds(rightCenterX - madSize / 2, cy2 - madSize / 2, rightCenterX + madSize / 2, cy2 + madSize / 2);
                md3Mad.draw(canvas);

                zxc.iconic.xenon.NekoConfig.wavyEnabled = savedWavy;
                invalidate();
            }
        };
        previewView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(140)));
        container.addView(previewView);

        LinearLayout labelsLayout = new LinearLayout(getParentActivity());
        labelsLayout.setOrientation(LinearLayout.HORIZONTAL);
        labelsLayout.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView leftLabel = new TextView(getParentActivity());
        leftLabel.setText("Telegram");
        leftLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        leftLabel.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        leftLabel.setGravity(Gravity.CENTER);
        leftLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        labelsLayout.addView(leftLabel);

        TextView rightLabel = new TextView(getParentActivity());
        rightLabel.setText(LocaleController.getString(R.string.MaterialDesign3));
        rightLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        rightLabel.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        rightLabel.setGravity(Gravity.CENTER);
        rightLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        labelsLayout.addView(rightLabel);

        container.addView(labelsLayout);

        AltSeekbar progressSeekbar = new AltSeekbar(getParentActivity(),
                progress -> {
                    for (org.telegram.ui.Components.MediaActionDrawable mad : previewMads) {
                        if (mad != null) {
                            mad.setProgress(progress / 100f, true);
                        }
                    }
                }, 0, 100, "Progress", "0%", "100%", resourcesProvider, null);
        progressSeekbar.setValueFormatter(v -> v + "%");
        progressSeekbar.setDefaultValue(0);
        container.addView(progressSeekbar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        sheet.setCustomView(container);
        sheet.show();
    }

    private void showCenteredTitleInfo() {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourcesProvider);
        builder.setTitle(LocaleController.getString(R.string.CenteredTitle));
        builder.setMessage(LocaleController.getString(R.string.CenteredTitleInfo));
        builder.setPositiveButton(LocaleController.getString(R.string.Close), null);
        builder.show();
    }

    private void showDialogsInfo() {
        Context context = getParentActivity();
        if (context == null) return;

        boolean savedReplace = NekoConfig.replaceDialogsWithSheet;
        boolean savedMaterial = NekoConfig.material3Dialogs;
        NekoConfig.replaceDialogsWithSheet = false;
        NekoConfig.material3Dialogs = false;

        AlertDialog.Builder builder = new AlertDialog.Builder(context, resourcesProvider);
        builder.setTitle(LocaleController.getString(R.string.AppNameNeko));
        builder.setMessage(LocaleController.getString(R.string.TelegramDefaultDialog));
        builder.setNegativeButton(LocaleController.getString(R.string.Close), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Next), (dialog, which) -> showMaterial3DialogPreview());
        builder.setOnDismissListener(dialog -> {
            NekoConfig.replaceDialogsWithSheet = savedReplace;
            NekoConfig.material3Dialogs = savedMaterial;
        });
        builder.show();

        NekoConfig.replaceDialogsWithSheet = savedReplace;
        NekoConfig.material3Dialogs = savedMaterial;
    }

    private void showMaterial3DialogPreview() {
        Context context = getParentActivity();
        if (context == null) return;

        Context themedContext = new ContextThemeWrapper(context, com.google.android.material.R.style.Theme_Material3_DayNight);
        com.google.android.material.dialog.MaterialAlertDialogBuilder builder = new com.google.android.material.dialog.MaterialAlertDialogBuilder(
                themedContext,
                com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog);
        builder.setTitle("Xenon");
        builder.setMessage(LocaleController.getString(R.string.Material3DialogPreview));
        builder.setNegativeButton(LocaleController.getString(R.string.Close), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Enable), (d, w) -> {
            if (!NekoConfig.material3Dialogs) {
                if (NekoConfig.replaceDialogsWithSheet) {
                    showMaterial3DialogsConflictBulletin();
                } else {
                    NekoConfig.toggleMaterial3Dialogs();
                    if (listView != null) {
                        listView.adapter.update(true);
                    }
                }
            }
        });

        androidx.appcompat.app.AlertDialog dialog = builder.show();

        int bgColor = Theme.getColor(Theme.key_dialogBackground, resourcesProvider);
        int textColor = Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider);
        int buttonColor = Theme.getColor(Theme.key_dialogButton, resourcesProvider);

        if (dialog.getWindow() != null) {
            com.google.android.material.shape.MaterialShapeDrawable bg = new com.google.android.material.shape.MaterialShapeDrawable();
            bg.setShapeAppearanceModel(com.google.android.material.shape.ShapeAppearanceModel.builder()
                    .setAllCornerSizes(new com.google.android.material.shape.AbsoluteCornerSize(AndroidUtilities.dp(28)))
                    .build());
            bg.setFillColor(android.content.res.ColorStateList.valueOf(bgColor));
            dialog.getWindow().setBackgroundDrawable(bg);
        }

        int titleId = context.getResources().getIdentifier("alertTitle", "id", "android");
        TextView titleView = titleId != 0 ? dialog.findViewById(titleId) : null;
        if (titleView != null) titleView.setTextColor(textColor);
        int messageId = context.getResources().getIdentifier("message", "id", "android");
        TextView messageView = messageId != 0 ? dialog.findViewById(messageId) : null;
        if (messageView != null) messageView.setTextColor(textColor);

        int[] btnIds = {DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL};
        for (int btnId : btnIds) {
            TextView button = dialog.getButton(btnId);
            if (button == null) continue;
            button.setTextColor(buttonColor);
        }
    }

    private void showChatHeadersInfo() {
        if (getParentActivity() == null) return;
        org.telegram.ui.ActionBar.BottomSheet sheet = new org.telegram.ui.ActionBar.BottomSheet(getParentActivity(), false, resourcesProvider);
        sheet.setTitle(LocaleController.getString(R.string.Material3ChatHeaders));

        LinearLayout container = new LinearLayout(getParentActivity());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(0, 0, 0, 0);

        int currentAccount = UserConfig.selectedAccount;
        TLRPC.User user = org.telegram.messenger.MessagesController.getInstance(currentAccount).getUser(UserConfig.getInstance(currentAccount).clientUserId);
        if (user == null) user = UserConfig.getInstance(currentAccount).getCurrentUser();
        String userName = user != null ? UserObject.getUserName(user) : "User";
        String onlineText = LocaleController.getString(R.string.Online);

        org.telegram.utils.glass.source.GlassSourceBitmap wallpaperSource = new org.telegram.utils.glass.source.GlassSourceBitmap();

        org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory factory = new org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory(wallpaperSource);
        org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider colorProvider = org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.topPanelChatActivity(resourcesProvider);

        org.telegram.ui.ActionBar.ActionBar normalActionBar = new org.telegram.ui.ActionBar.ActionBar(getParentActivity(), resourcesProvider);
        normalActionBar.setOccupyStatusBar(false);
        normalActionBar.setTitle("");
        normalActionBar.setupGlass(factory, colorProvider, false);
        ChatAvatarContainer normalAvatar = new ChatAvatarContainer(getParentActivity(), null, false, resourcesProvider);
        normalAvatar.setOccupyStatusBar(false);
        normalAvatar.setUserAvatar(user, true);
        normalAvatar.setTitle(userName, false, false, false, false, null, false);
        normalAvatar.setSubtitle(onlineText);
        normalAvatar.setGlassMode();
        normalAvatar.setM3HeaderMode(false);
        normalActionBar.setChatAvatarContainer(normalAvatar);
        normalActionBar.setBackButtonDrawable(new org.telegram.ui.ActionBar.BackDrawable(false));
        normalActionBar.addView(normalAvatar, 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT, 52, 0, 52, 0));
        normalActionBar.createMenu().addItem(999, R.drawable.ic_ab_other);
        normalActionBar.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(56)));
        container.addView(normalActionBar);

        TextView normalLabel = new TextView(getParentActivity());
        normalLabel.setText("Telegram");
        normalLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        normalLabel.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        normalLabel.setGravity(Gravity.CENTER);
        normalLabel.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(16));
        container.addView(normalLabel);

        org.telegram.ui.ActionBar.ActionBar m3ActionBar = new org.telegram.ui.ActionBar.ActionBar(getParentActivity(), resourcesProvider);
        m3ActionBar.setOccupyStatusBar(false);
        m3ActionBar.setTitle("");
        m3ActionBar.m3ChatHeader = true;
        m3ActionBar.setupGlass(factory, colorProvider, false);
        ChatAvatarContainer m3Avatar = new ChatAvatarContainer(getParentActivity(), null, false, resourcesProvider);
        m3Avatar.setOccupyStatusBar(false);
        m3Avatar.setUserAvatar(user, true);
        m3Avatar.setTitle(userName, false, false, false, false, null, false);
        m3Avatar.setSubtitle(onlineText);
        m3Avatar.setM3HeaderMode(true);
        m3ActionBar.setChatAvatarContainer(m3Avatar);
        m3ActionBar.setBackButtonDrawable(new org.telegram.ui.ActionBar.BackDrawable(false));
        m3ActionBar.addView(m3Avatar, 0, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT, 52, 0, 52, 0));
        m3ActionBar.createMenu().addItem(999, R.drawable.ic_ab_other);
        m3ActionBar.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(56)));
        container.addView(m3ActionBar);

        TextView m3Label = new TextView(getParentActivity());
        m3Label.setText(LocaleController.getString(R.string.MaterialDesign3));
        m3Label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        m3Label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        m3Label.setGravity(Gravity.CENTER);
        m3Label.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(24));
        container.addView(m3Label);

        sheet.setCustomView(container);
        sheet.show();
    }

    private void showHeaderConflictBulletin(String disableWhat, String enableWhat, Runnable onDisable) {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip,
                LocaleController.formatString(R.string.Material3ChatHeadersConflict, disableWhat, enableWhat),
                LocaleController.getString(R.string.Disable),
                onDisable).show();
    }

    private void showMaterial3DialogsConflictBulletin() {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip,
                LocaleController.formatString(R.string.Material3DialogsConflict,
                        LocaleController.getString(R.string.ReplaceDialogsWithSheet),
                        LocaleController.getString(R.string.Material3Dialogs)),
                LocaleController.getString(R.string.Disable),
                () -> {
                    NekoConfig.toggleReplaceDialogsWithSheet();
                    NekoConfig.toggleMaterial3Dialogs();
                    listView.adapter.update(true);
                }).show();
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.ChangeChannelNameColor2);
    }

    @Override
    protected String getKey() {
        return "a";
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView == null) return;
        listView.adapter.update(true);
        notifyItemChanged(emojiSetsRow);
        refreshActivitySwitches();
    }

    private static class EmojiSetCellFactory extends UItem.UItemFactory<EmojiSetCell> {
        static {
            setup(new EmojiSetCellFactory());
        }

        @Override
        public EmojiSetCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new EmojiSetCell(context, false, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            var cell = (EmojiSetCell) view;
            var pack = cell.getPack();
            var newPack = EmojiHelper.getInstance().getCurrentEmojiPackInfo();
            cell.setData(newPack, pack != null && !pack.getPackId().equals(newPack.getPackId()), divider);
        }

        public static UItem of(int id, String title) {
            var item = UItem.ofFactory(EmojiSetCellFactory.class);
            item.id = id;
            item.text = title;
            return item;
        }
    }
    private String selectedFontName() {
        String selected = zxc.iconic.xenon.helpers.ClientFonts.selectedId();
        for (var font : zxc.iconic.xenon.helpers.ClientFonts.list()) if (font.id.equals(selected)) return font.name;
        return LocaleController.getString(R.string.Default);
    }

    private ClientFontPicker fontPicker() {
        if (fontPicker == null) fontPicker = new ClientFontPicker(this, () -> {
            if (getParentActivity() instanceof org.telegram.ui.LaunchActivity activity) activity.rebuildAllFragments(false);
            if (listView != null) listView.adapter.update(false);
        });
        return fontPicker;
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode == ClientFontPicker.REQUEST_FONT) fontPicker().onResult(resultCode, data);
    }

}
