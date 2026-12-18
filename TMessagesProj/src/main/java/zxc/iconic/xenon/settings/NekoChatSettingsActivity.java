package zxc.iconic.xenon.settings;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextCheckbox2Cell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

import zxc.iconic.xenon.NekoConfig;
import zxc.iconic.xenon.helpers.EntitiesHelper;
import zxc.iconic.xenon.helpers.PopupHelper;
import zxc.iconic.xenon.helpers.VoiceEnhancementsHelper;
import zxc.iconic.xenon.helpers.WhisperHelper;

public class NekoChatSettingsActivity extends BaseNekoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {

    private final int stickerSizeRow = rowId++;
    private final int triangleBackgroundRow = rowId++;
    private final int stickerPreviewRow = rowId++;
    private final int hideTimeOnStickerRow = rowId++;
    private final int showTimeHintRow = rowId++;
    private final int reducedColorsRow = rowId++;

    private final int liquidChatElementsRow = rowId++;
    private final int iosLikeInputFieldRow = rowId++;
    private final int disableRecordButtonRow = rowId++;
    private final int slowModeMessageQueueRow = rowId++;
    private final int ignoreBlockedRow = rowId++;
    private final int quickForwardRow = rowId++;
    private final int otherSwipeActionsRow = rowId++;
    private final int hideKeyboardOnChatScrollRow = rowId++;
    private final int tryToOpenAllLinksInIVRow = rowId++;
    private final int disableJumpToNextRow = rowId++;
    private final int disableGreetingStickerRow = rowId++;
    private final int hideChannelBottomButtonsRow = rowId++;
    private final int removeAdsRow = rowId++;
    private final int showOnlineDotsInChatRow = rowId++;
    private final int doubleTapActionRow = rowId++;
    private final int maxRecentStickersRow = rowId++;

    private final int blurPopupInChatRow = rowId++;
    private final int holdToOpenPopupRow = rowId++;
    private final int popupHoldTimeRow = rowId++;
    private final int showMessageAbovePopupRow = rowId++;

    private final int transcribeProviderRow = rowId++;
    private final int cfCredentialsRow = rowId++;

    private final int markdownEnableRow = rowId++;
    private final int markdownParserRow = rowId++;
    private final int markdownParseLinksRow = rowId++;
    private final int markdown2Row = rowId++;

    private final int voiceEnhancementsRow = rowId++;
    private final int confirmAVRow = rowId++;
    private final int disableProximityEventsRow = rowId++;
    private final int disableVoiceMessageAutoPlayRow = rowId++;
    private final int unmuteVideosWithVolumeButtonsRow = rowId++;
    private final int autoPauseVideoRow = rowId++;
    private final int preferOriginalQualityRow = rowId++;
    private final int cameraInVideoMessagesRow = rowId++;
    private final int hideCameraInMediaPickerRow = rowId++;

    private final int messageMenuRow = 100;

    private ActionBarMenuItem resetItem;

    private final int customizeMentionMenuRow = rowId++;

    private final int textSpoilerModeRow = rowId++;
    private final int mediaSpoilerModeRow = rowId++;
    private final int spoilerExtendToLineEndRow = rowId++;

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();

        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.emojiLoaded);

        return true;
    }

    @Override
    public View createView(Context context) {
        var fragmentView = super.createView(context);

        var menu = actionBar.createMenu();
        resetItem = menu.addItem(0, R.drawable.msg_reset);
        resetItem.setPlainButtonCircle(true);
        resetItem.setContentDescription(LocaleController.getString(R.string.ResetStickerSize));
        resetItem.setTag(null);
        resetItem.setOnClickListener(v -> {
            AndroidUtilities.updateViewVisibilityAnimated(resetItem, false, 0.5f, true);
            var item = listView.findItemByItemId(stickerSizeRow);
            var stickerCell = (StickerSizeCell) listView.findViewByItemId(stickerSizeRow);
            if (stickerCell != null) {
                ValueAnimator animator = ValueAnimator.ofFloat(NekoConfig.stickerSize, 14.0f);
                animator.setDuration(150);
                animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                animator.addUpdateListener(valueAnimator -> {
                    var floatValue = (float) valueAnimator.getAnimatedValue();
                    NekoConfig.setStickerSize(floatValue);
                    stickerCell.setValue(floatValue);
                });
                animator.start();
            } else {
                NekoConfig.setStickerSize(14.0f);
            }
            item.floatValue = 14.0f;
        });
        AndroidUtilities.updateViewVisibilityAnimated(resetItem, Float.compare(NekoConfig.stickerSize, 14.0f) != 0, 1f, false);

        return fragmentView;
    }

    public String getDoubleTapActionText(int action) {
        return switch (action) {
            case NekoConfig.DOUBLE_TAP_ACTION_REACTION ->
                    LocaleController.getString(R.string.Reactions);
            case NekoConfig.DOUBLE_TAP_ACTION_TRANSLATE ->
                    LocaleController.getString(R.string.TranslateMessage);
            case NekoConfig.DOUBLE_TAP_ACTION_REPLY -> LocaleController.getString(R.string.Reply);
            case NekoConfig.DOUBLE_TAP_ACTION_SAVE ->
                    LocaleController.getString(R.string.AddToSavedMessages);
            case NekoConfig.DOUBLE_TAP_ACTION_REPEAT -> LocaleController.getString(R.string.Repeat);
            case NekoConfig.DOUBLE_TAP_ACTION_EDIT -> LocaleController.getString(R.string.Edit);
            default -> LocaleController.getString(R.string.Disable);
        };
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(TextSettingsCellFactory.of(triangleBackgroundRow, LocaleController.getString(R.string.TriangleBackground)).slug("triangleBackground"));
        items.add(StickerSizeCellFactory.of(stickerSizeRow, LocaleController.getString(R.string.StickerSize), NekoConfig.stickerSize, progress -> {
            NekoConfig.setStickerSize(progress);
            updateStickerCell();
        }).slug("stickerSize"));
        items.add(StickerPreviewCellFactory.of(stickerPreviewRow));
        items.add(UItem.asCheck(hideTimeOnStickerRow, LocaleController.getString(R.string.HideTimeOnSticker)).slug("hideTimeOnSticker").setChecked(NekoConfig.hideTimeOnSticker));
        items.add(UItem.asCheck(showTimeHintRow, LocaleController.getString(R.string.ShowTimeHint), LocaleController.getString(R.string.ShowTimeHintDesc)).slug("showTimeHint").setChecked(NekoConfig.showTimeHint));
        items.add(UItem.asCheck(reducedColorsRow, LocaleController.getString(R.string.ReducedColors)).slug("reducedColors").setChecked(NekoConfig.reducedColors));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Chat)));
        items.add(UItem.asCheck(iosLikeInputFieldRow, LocaleController.getString(R.string.IosLikeInputField)).slug("iosLikeInputField").setChecked(NekoConfig.iosLikeInputField));
        items.add(UItem.asCheck(disableRecordButtonRow, LocaleController.getString(R.string.DisableRecordButton)).slug("hideRecordButton").setChecked(NekoConfig.hideRecordButton));
        items.add(UItem.asCheck(slowModeMessageQueueRow, LocaleController.getString(R.string.SlowModeMessageQueue), LocaleController.getString(R.string.SlowModeMessageQueueDescription)).slug("slowModeMessageQueue").setChecked(NekoConfig.slowModeMessageQueue));
        items.add(UItem.asCheck(liquidChatElementsRow, LocaleController.getString(R.string.LiquidChatElements)).slug("liquidChatElements").setChecked(NekoConfig.liquidChatElements));
        items.add(UItem.asCheck(ignoreBlockedRow, LocaleController.getString(R.string.IgnoreBlocked), LocaleController.getString(R.string.IgnoreBlockedAbout)).slug("ignoreBlocked").setChecked(NekoConfig.ignoreBlocked));
        items.add(UItem.asCheck(quickForwardRow, LocaleController.getString(R.string.QuickForward)).slug("quickForward").setChecked(NekoConfig.quickForward));
        items.add(TextSettingsCellFactory.of(otherSwipeActionsRow, LocaleController.getString(R.string.OtherSwipeActions)).slug("otherSwipeActions"));
        items.add(UItem.asCheck(hideKeyboardOnChatScrollRow, LocaleController.getString(R.string.HideKeyboardOnChatScroll)).slug("hideKeyboardOnChatScroll").setChecked(NekoConfig.hideKeyboardOnChatScroll));
        items.add(UItem.asCheck(tryToOpenAllLinksInIVRow, LocaleController.getString(R.string.OpenAllLinksInInstantView)).slug("tryToOpenAllLinksInIV").setChecked(NekoConfig.tryToOpenAllLinksInIV));
        items.add(UItem.asCheck(disableJumpToNextRow, LocaleController.getString(R.string.DisableJumpToNextChannel)).slug("disableJumpToNext").setChecked(NekoConfig.disableJumpToNextChannel));
        items.add(UItem.asCheck(disableGreetingStickerRow, LocaleController.getString(R.string.DisableGreetingSticker)).slug("disableGreetingSticker").setChecked(NekoConfig.disableGreetingSticker));
        items.add(UItem.asCheck(hideChannelBottomButtonsRow, LocaleController.getString(R.string.HideChannelBottomButtons)).slug("hideChannelBottomButtons").setChecked(NekoConfig.hideChannelBottomButtons));
        items.add(UItem.asCheck(removeAdsRow, LocaleController.getString(R.string.RemoveAds)).slug("removeAds").setChecked(NekoConfig.removeAds));
        items.add(UItem.asCheck(showOnlineDotsInChatRow, LocaleController.getString(R.string.ShowOnlineDotsInChat)).setChecked(NekoConfig.showOnlineDotsInChat).slug("showOnlineDotsInChat"));
        items.add(TextSettingsCellFactory.of(doubleTapActionRow, LocaleController.getString(R.string.DoubleTapAction), NekoConfig.doubleTapInAction == NekoConfig.doubleTapOutAction ?
                getDoubleTapActionText(NekoConfig.doubleTapInAction) :
                getDoubleTapActionText(NekoConfig.doubleTapInAction) + ", " + getDoubleTapActionText(NekoConfig.doubleTapOutAction)).slug("doubleTapAction"));
        items.add(TextSettingsCellFactory.of(maxRecentStickersRow, LocaleController.getString(R.string.MaxRecentStickers), String.valueOf(NekoConfig.maxRecentStickers)).slug("maxRecentStickers"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ChatPopupSection)));
        items.add(UItem.asCheck(blurPopupInChatRow, LocaleController.getString(R.string.BlurPopupInChat)).setChecked(NekoConfig.blurPopupInChat).slug("blurPopupInChat"));
        items.add(UItem.asCheck(holdToOpenPopupRow, LocaleController.getString(R.string.HoldToOpenPopup)).setChecked(NekoConfig.holdToOpenPopup).slug("holdToOpenPopup"));
        items.add(UItem.asCheck(showMessageAbovePopupRow, LocaleController.getString(R.string.ShowMessageAbovePopup)).setChecked(NekoConfig.showMessageAbovePopup).slug("showMessageAbovePopup"));
        if (includeChild(NekoConfig.holdToOpenPopup, "holdToOpenPopup", "popupHoldTime")) {
            SeekbarConfig holdTimeConfig = new SeekbarConfig(
                    LocaleController.getString(R.string.PopupHoldTime),
                    "0.1s", "2.0s", 1, 20, 1,
                    progress -> NekoConfig.setPopupHoldTime(progress / 10f));
            holdTimeConfig.valueFormatter = v -> String.format(java.util.Locale.ROOT, "%.1fs", v / 10f);
            items.add(SeekbarCellFactory.of(popupHoldTimeRow, holdTimeConfig, (int) (NekoConfig.popupHoldTime * 10)).slug("popupHoldTime"));
        }
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.SpeechToTextTranscriptionHeader)));
        items.add(TextSettingsCellFactory.of(transcribeProviderRow, LocaleController.getString(R.string.TranscribeProviderShort), switch (NekoConfig.transcribeProvider) {
            case NekoConfig.TRANSCRIBE_AUTO ->
                    LocaleController.getString(R.string.TranscribeProviderAuto);
            case NekoConfig.TRANSCRIBE_WORKERSAI ->
                    LocaleController.getString(R.string.TranscribeProviderWorkersAI);
            default -> "Telegram";
        }).slug("transcribeProvider"));
        items.add(TextSettingsCellFactory.of(cfCredentialsRow, LocaleController.getString(R.string.CloudflareCredentials), "").slug("cfCredentials"));
        items.add(UItem.asShadow(LocaleController.formatString(R.string.TranscribeProviderDesc, LocaleController.getString(R.string.TranscribeProviderWorkersAI))));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Markdown)));
        items.add(UItem.asCheck(markdownEnableRow, LocaleController.getString(R.string.MarkdownEnableByDefault)).slug("markdownEnable").setChecked(!NekoConfig.disableMarkdownByDefault));
        items.add(TextSettingsCellFactory.of(markdownParserRow, LocaleController.getString(R.string.MarkdownParser), NekoConfig.newMarkdownParser ? LocaleController.getString(R.string.MarkdownParserXenon) : LocaleController.getString(R.string.MarkdownParserTelegram)).slug("markdownParser"));
        if (includeChild(NekoConfig.newMarkdownParser, "markdownParser", "markdownParseLinks")) {
            items.add(UItem.asCheck(markdownParseLinksRow, LocaleController.getString(R.string.MarkdownParseLinks)).slug("markdownParseLinks").setChecked(NekoConfig.markdownParseLinks));
        }
        items.add(UItem.asShadow(markdown2Row, TextUtils.expandTemplate(EntitiesHelper.parseMarkdown(NekoConfig.newMarkdownParser && NekoConfig.markdownParseLinks ? LocaleController.getString(R.string.MarkdownAbout) : LocaleController.getString(R.string.MarkdownAbout2)), "**", "__", "~~", "`", "||", "[", "](", ")")));

        items.add(UItem.asHeader(LocaleController.getString(R.string.SharedMediaTab2)));
        if (VoiceEnhancementsHelper.isAvailable()) {
            items.add(UItem.asCheck(voiceEnhancementsRow, LocaleController.getString(R.string.VoiceEnhancements), LocaleController.getString(R.string.VoiceEnhancementsAbout)).slug("voiceEnhancements").setChecked(NekoConfig.voiceEnhancements));
        }
        items.add(UItem.asCheck(confirmAVRow, LocaleController.getString(R.string.ConfirmAVMessage)).slug("confirmAV").setChecked(NekoConfig.confirmAVMessage));
        items.add(UItem.asCheck(disableProximityEventsRow, LocaleController.getString(R.string.DisableProximityEvents)).slug("disableProximityEvents").setChecked(NekoConfig.disableProximityEvents));
        items.add(UItem.asCheck(disableVoiceMessageAutoPlayRow, LocaleController.getString(R.string.DisableVoiceMessagesAutoPlay)).slug("disableVoiceMessageAutoPlay").setChecked(NekoConfig.disableVoiceMessageAutoPlay));
        items.add(UItem.asCheck(unmuteVideosWithVolumeButtonsRow, LocaleController.getString(R.string.UnmuteVideosWithVolumeButtons)).slug("unmuteVideosWithVolumeButtons").setChecked(NekoConfig.unmuteVideosWithVolumeButtons));
        items.add(UItem.asCheck(autoPauseVideoRow, LocaleController.getString(R.string.AutoPauseVideo), LocaleController.getString(R.string.AutoPauseVideoAbout)).slug("autoPauseVideo").setChecked(NekoConfig.autoPauseVideo));
        items.add(UItem.asCheck(preferOriginalQualityRow, LocaleController.getString(R.string.PreferOriginalQuality), LocaleController.getString(R.string.PreferOriginalQualityDesc)).slug("preferOriginalQuality").setChecked(NekoConfig.preferOriginalQuality));
        items.add(TextSettingsCellFactory.of(cameraInVideoMessagesRow, LocaleController.getString(R.string.CameraInVideoMessages), switch (NekoConfig.cameraInVideoMessages) {
            case NekoConfig.CAMERA_ASK -> LocaleController.getString(R.string.AskCamera);
            case NekoConfig.CAMERA_REAR -> LocaleController.getString(R.string.RearCamera);
            case NekoConfig.CAMERA_FRONT -> LocaleController.getString(R.string.FrontCamera);
            default -> LocaleController.getString(R.string.LastUsedCamera);
        }).slug("cameraInVideoMessages"));
        items.add(UItem.asCheck(hideCameraInMediaPickerRow, LocaleController.getString(R.string.HideCameraInMediaPicker)).slug("hideCameraInMediaPicker").setChecked(NekoConfig.hideCameraInMediaPicker));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Spoilers)));
        items.add(TextSettingsCellFactory.of(textSpoilerModeRow, LocaleController.getString(R.string.TextSpoilerMode), textSpoilerModeLabel()).slug("textSpoilerMode"));
        items.add(TextSettingsCellFactory.of(mediaSpoilerModeRow, LocaleController.getString(R.string.MediaSpoilerMode), mediaSpoilerModeLabel()).slug("mediaSpoilerMode"));
        items.add(UItem.asCheck(spoilerExtendToLineEndRow, LocaleController.getString(R.string.SpoilerExtendToLineEnd), LocaleController.getString(R.string.SpoilerExtendToLineEndInfo)).slug("spoilerExtendToLineEnd").setChecked(NekoConfig.spoilerExtendToLineEnd));
        items.add(UItem.asShadow(LocaleController.getString(R.string.SpoilerExtendToLineEndInfoExtra)));
        items.add(UItem.asShadow(null));

        items.add(TextSettingsCellFactory.of(customizeMentionMenuRow, LocaleController.getString(R.string.CustomizeMentionMenu)).slug("customizeMentionMenu"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.MessageMenu)));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 1, LocaleController.getString(R.string.DeleteDownloadedFile)).slug("showDeleteDownloadedFile").setChecked(NekoConfig.showDeleteDownloadedFile));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 2, LocaleController.getString(R.string.NoQuoteForward)).slug("showNoQuoteForward").setChecked(NekoConfig.showNoQuoteForward));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 3, LocaleController.getString(R.string.AddToSavedMessages)).slug("showAddToSavedMessages").setChecked(NekoConfig.showAddToSavedMessages));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 4, LocaleController.getString(R.string.AddToSavedMessagesInGroups)).slug("showAddToSavedMessagesInGroups").setChecked(NekoConfig.showAddToSavedMessagesInGroups));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 5, LocaleController.getString(R.string.Repeat)).slug("showRepeat").setChecked(NekoConfig.showRepeat));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 6, LocaleController.getString(R.string.Prpr)).slug("showPrPr").setChecked(NekoConfig.showPrPr));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 7, LocaleController.getString(R.string.TranslateMessage)).slug("showTranslate").setChecked(NekoConfig.showTranslate));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 8, LocaleController.getString(R.string.ReportChat)).slug("showReport").setChecked(NekoConfig.showReport));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 9, LocaleController.getString(R.string.MessageDetails)).slug("showMessageDetails").setChecked(NekoConfig.showMessageDetails));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 10, LocaleController.getString(R.string.CopyPhoto)).slug("showCopyPhoto").setChecked(NekoConfig.showCopyPhoto));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 11, LocaleController.getString(R.string.SetReminder)).slug("showSetReminder").setChecked(NekoConfig.showSetReminder));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 12, LocaleController.getString(R.string.QrCode)).slug("showQrCode").setChecked(NekoConfig.showQrCode));
        items.add(TextCheckbox2CellFactory.of(messageMenuRow + 13, LocaleController.getString(R.string.OpenInExternalApp)).slug("showOpenIn").setChecked(NekoConfig.showOpenIn));
        items.add(UItem.asShadow(null));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        var id = item.id;
        if (id == triangleBackgroundRow) {
            presentFragment(new NekoTriangleSettingsActivity());
        } else if (id == iosLikeInputFieldRow) {
            NekoConfig.toggleIosLikeInputField();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.iosLikeInputField);
            }
        } else if (id == disableRecordButtonRow) {
            NekoConfig.toggleHideRecordButton();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideRecordButton);
            }
        } else if (id == slowModeMessageQueueRow) {
            NekoConfig.toggleSlowModeMessageQueue();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.slowModeMessageQueue);
            }
        } else if (id == liquidChatElementsRow) {
            NekoConfig.toggleLiquidChatElements();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.liquidChatElements);
            }
        } else if (id == ignoreBlockedRow) {
            NekoConfig.toggleIgnoreBlocked();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.ignoreBlocked);
            }
        } else if (id == hideKeyboardOnChatScrollRow) {
            NekoConfig.toggleHideKeyboardOnChatScroll();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideKeyboardOnChatScroll);
            }
        } else if (id == cameraInVideoMessagesRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.LastUsedCamera));
            types.add(NekoConfig.CAMERA_LAST);
            arrayList.add(LocaleController.getString(R.string.AskCamera));
            types.add(NekoConfig.CAMERA_ASK);
            arrayList.add(LocaleController.getString(R.string.RearCamera));
            types.add(NekoConfig.CAMERA_REAR);
            arrayList.add(LocaleController.getString(R.string.FrontCamera));
            types.add(NekoConfig.CAMERA_FRONT);
            showPopup(arrayList, types.indexOf(NekoConfig.cameraInVideoMessages), item, view, i -> {
                NekoConfig.setCameraInVideoMessages(types.get(i));
                listView.adapter.notifyItemChanged(position, PARTIAL);
            }, resourcesProvider);
        } else if (id == hideCameraInMediaPickerRow) {
            NekoConfig.toggleHideCameraInMediaPicker();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideCameraInMediaPicker);
            }
            showRestartBulletin();
        } else if (id == confirmAVRow) {
            NekoConfig.toggleConfirmAVMessage();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.confirmAVMessage);
            }
        } else if (id == disableProximityEventsRow) {
            NekoConfig.toggleDisableProximityEvents();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.disableProximityEvents);
            }
            showRestartBulletin();
        } else if (id == tryToOpenAllLinksInIVRow) {
            NekoConfig.toggleTryToOpenAllLinksInIV();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.tryToOpenAllLinksInIV);
            }
        } else if (id == autoPauseVideoRow) {
            NekoConfig.toggleAutoPauseVideo();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.autoPauseVideo);
            }
        } else if (id == disableJumpToNextRow) {
            NekoConfig.toggleDisableJumpToNextChannel();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.disableJumpToNextChannel);
            }
        } else if (id == disableGreetingStickerRow) {
            NekoConfig.toggleDisableGreetingSticker();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.disableGreetingSticker);
            }
        } else if (id == disableVoiceMessageAutoPlayRow) {
            NekoConfig.toggleDisableVoiceMessageAutoPlay();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.disableVoiceMessageAutoPlay);
            }
        } else if (id == unmuteVideosWithVolumeButtonsRow) {
            NekoConfig.toggleUnmuteVideosWithVolumeButtons();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.unmuteVideosWithVolumeButtons);
            }
        } else if (id == doubleTapActionRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.Disable));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_NONE);
            arrayList.add(LocaleController.getString(R.string.Reactions));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_REACTION);
            arrayList.add(LocaleController.getString(R.string.TranslateMessage));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_TRANSLATE);
            arrayList.add(LocaleController.getString(R.string.Reply));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_REPLY);
            arrayList.add(LocaleController.getString(R.string.AddToSavedMessages));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_SAVE);
            arrayList.add(LocaleController.getString(R.string.Repeat));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_REPEAT);
            arrayList.add(LocaleController.getString(R.string.Edit));
            types.add(NekoConfig.DOUBLE_TAP_ACTION_EDIT);

            var context = getParentActivity();
            var builder = new AlertDialog.Builder(context, resourcesProvider);
            builder.setTitle(LocaleController.getString(R.string.DoubleTapAction));

            var linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(LinearLayout.VERTICAL);
            builder.setView(linearLayout);

            var messagesCell = new ThemePreviewMessagesCell(context, parentLayout, 0);
            messagesCell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            linearLayout.addView(messagesCell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            var hLayout = new LinearLayout(context);
            hLayout.setOrientation(LinearLayout.HORIZONTAL);
            hLayout.setPadding(0, AndroidUtilities.dp(8), 0, 0);
            linearLayout.addView(hLayout);

            for (int i = 0; i < 2; i++) {
                var out = i == 1;
                var layout = new LinearLayout(context);
                layout.setOrientation(LinearLayout.VERTICAL);
                hLayout.addView(layout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, .5f));

                for (int a = 0; a < arrayList.size(); a++) {

                    var cell = new RadioColorCell(context, resourcesProvider);
                    cell.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
                    cell.setTag(a);
                    cell.setTextAndValue(arrayList.get(a), a == types.indexOf(out ? NekoConfig.doubleTapOutAction : NekoConfig.doubleTapInAction));
                    cell.setBackground(Theme.createRadSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider), out ? AndroidUtilities.dp(6) : 0, out ? 0 : AndroidUtilities.dp(6), out ? 0 : AndroidUtilities.dp(6), out ? AndroidUtilities.dp(6) : 0));
                    layout.addView(cell);
                    cell.setOnClickListener(v -> {
                        var which = (Integer) v.getTag();
                        var old = out ? NekoConfig.doubleTapOutAction : NekoConfig.doubleTapInAction;
                        if (types.get(which) == old) {
                            return;
                        }
                        if (out) {
                            NekoConfig.setDoubleTapOutAction(types.get(which));
                        } else {
                            NekoConfig.setDoubleTapInAction(types.get(which));
                        }
                        ((RadioColorCell) layout.getChildAt(types.indexOf(old))).setChecked(false, true);
                        cell.setChecked(true, true);
                        item.textValue = NekoConfig.doubleTapInAction == NekoConfig.doubleTapOutAction ?
                                getDoubleTapActionText(NekoConfig.doubleTapInAction) :
                                getDoubleTapActionText(NekoConfig.doubleTapInAction) + ", " + getDoubleTapActionText(NekoConfig.doubleTapOutAction);
                        listView.adapter.notifyItemChanged(position, PARTIAL);
                    });
                }
            }

            builder.setOnPreDismissListener(dialog -> listView.adapter.notifyItemChanged(position, PARTIAL));
            builder.setNegativeButton(LocaleController.getString(R.string.OK), null);
            builder.show();
        } else if (id == markdownEnableRow) {
            NekoConfig.toggleDisableMarkdownByDefault();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(!NekoConfig.disableMarkdownByDefault);
            }
        } else if (id > messageMenuRow) {
            TextCheckbox2Cell cell = ((TextCheckbox2Cell) view);
            int menuPosition = id - messageMenuRow - 1;
            if (menuPosition == 0) {
                NekoConfig.toggleShowDeleteDownloadedFile();
                cell.setChecked(NekoConfig.showDeleteDownloadedFile);
            } else if (menuPosition == 1) {
                NekoConfig.toggleShowNoQuoteForward();
                cell.setChecked(NekoConfig.showNoQuoteForward);
            } else if (menuPosition == 2) {
                NekoConfig.toggleShowAddToSavedMessages();
                cell.setChecked(NekoConfig.showAddToSavedMessages);
            } else if (menuPosition == 3) {
                NekoConfig.toggleShowAddToSavedMessagesInGroups();
                cell.setChecked(NekoConfig.showAddToSavedMessagesInGroups);
            } else if (menuPosition == 4) {
                NekoConfig.toggleShowRepeat();
                cell.setChecked(NekoConfig.showRepeat);
            } else if (menuPosition == 4) {
                NekoConfig.toggleShowRepeat();
                cell.setChecked(NekoConfig.showRepeat);
            } else if (menuPosition == 5) {
                NekoConfig.toggleShowPrPr();
                cell.setChecked(NekoConfig.showPrPr);
            } else if (menuPosition == 6) {
                NekoConfig.toggleShowTranslate();
                cell.setChecked(NekoConfig.showTranslate);
            } else if (menuPosition == 7) {
                NekoConfig.toggleShowReport();
                cell.setChecked(NekoConfig.showReport);
            } else if (menuPosition == 8) {
                NekoConfig.toggleShowMessageDetails();
                cell.setChecked(NekoConfig.showMessageDetails);
            } else if (menuPosition == 9) {
                NekoConfig.toggleShowCopyPhoto();
                cell.setChecked(NekoConfig.showCopyPhoto);
            } else if (menuPosition == 10) {
                NekoConfig.toggleShowSetReminder();
                cell.setChecked(NekoConfig.showSetReminder);
            } else if (menuPosition == 11) {
                NekoConfig.toggleShowQrCode();
                cell.setChecked(NekoConfig.showQrCode);
            } else if (menuPosition == 12) {
                NekoConfig.toggleShowOpenIn();
                cell.setChecked(NekoConfig.showOpenIn);
            }
        } else if (id == voiceEnhancementsRow) {
            NekoConfig.toggleVoiceEnhancements();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.voiceEnhancements);
            }
        } else if (id == maxRecentStickersRow) {
            int[] counts = {20, 30, 40, 50, 80, 100, 120, 150, 180, 200};
            ArrayList<String> types = new ArrayList<>();
            for (int count : counts) {
                if (count <= getMessagesController().maxRecentStickersCount) {
                    types.add(String.valueOf(count));
                }
            }
            showPopup(types, types.indexOf(String.valueOf(NekoConfig.maxRecentStickers)), item, view, i -> {
                NekoConfig.setMaxRecentStickers(Integer.parseInt(types.get(i)));
                listView.adapter.notifyItemChanged(position, PARTIAL);
            }, resourcesProvider);
        } else if (id == blurPopupInChatRow) {
            NekoConfig.toggleBlurPopupInChat();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.blurPopupInChat);
            }
        } else if (id == showMessageAbovePopupRow) {
            NekoConfig.toggleShowMessageAbovePopup();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.showMessageAbovePopup);
            }
        } else if (id == holdToOpenPopupRow) {
            NekoConfig.toggleHoldToOpenPopup();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.holdToOpenPopup);
            }
            listView.adapter.update(true);
        } else if (id == hideTimeOnStickerRow) {
            NekoConfig.toggleHideTimeOnSticker();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideTimeOnSticker);
            }
            updateStickerCell();
        } else if (id == markdownParserRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.MarkdownParserXenon));
            arrayList.add(LocaleController.getString(R.string.MarkdownParserTelegram));
            boolean oldParser = NekoConfig.newMarkdownParser;
            showPopup(arrayList, NekoConfig.newMarkdownParser ? 0 : 1, item, view, i -> {
                NekoConfig.setNewMarkdownParser(i == 0);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                if (oldParser != NekoConfig.newMarkdownParser) {
                    if (oldParser) {
                        notifyItemRemoved(markdownParseLinksRow);
                        updateRows();
                    } else {
                        updateRows();
                        notifyItemInserted(markdownParseLinksRow);
                    }
                    notifyItemChanged(markdown2Row);
                }
            });
        } else if (id == markdownParseLinksRow) {
            NekoConfig.toggleMarkdownParseLinks();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.markdownParseLinks);
            }
            notifyItemChanged(markdown2Row);
        } else if (id == quickForwardRow) {
            NekoConfig.toggleQuickForward();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.quickForward);
            }
        } else if (id == otherSwipeActionsRow) {
            presentFragment(new SwipeActionsSettingsActivity());
        } else if (id == reducedColorsRow) {
            NekoConfig.toggleReducedColors();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.reducedColors);
            }
            updateStickerCell();
        } else if (id == showTimeHintRow) {
            NekoConfig.toggleShowTimeHint();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.showTimeHint);
            }
        } else if (id == transcribeProviderRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TranscribeProviderAuto));
            types.add(NekoConfig.TRANSCRIBE_AUTO);
            arrayList.add("Telegram");
            types.add(NekoConfig.TRANSCRIBE_PREMIUM);
            arrayList.add(LocaleController.getString(R.string.TranscribeProviderWorkersAI));
            types.add(NekoConfig.TRANSCRIBE_WORKERSAI);
            showPopup(arrayList, types.indexOf(NekoConfig.transcribeProvider), item, view, i -> {
                NekoConfig.setTranscribeProvider(types.get(i));
                listView.adapter.notifyItemChanged(position, PARTIAL);
            });
        } else if (id == cfCredentialsRow) {
            WhisperHelper.showCfCredentialsDialog(this);
        } else if (id == preferOriginalQualityRow) {
            NekoConfig.togglePreferOriginalQuality();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.preferOriginalQuality);
            }
        } else if (id == hideChannelBottomButtonsRow) {
            NekoConfig.toggleHideChannelBottomButtons();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.hideChannelBottomButtons);
            }
        } else if (id == removeAdsRow) {
            NekoConfig.toggleRemoveAds();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.removeAds);
            }
        } else if (id == showOnlineDotsInChatRow) {
            NekoConfig.toggleShowOnlineDotsInChat();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.showOnlineDotsInChat);
            }
        } else if (id == textSpoilerModeRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TextSpoilerModeDefault));
            types.add(NekoConfig.TEXT_SPOILER_DEFAULT);
            arrayList.add(LocaleController.getString(R.string.TextSpoilerModeSimple));
            types.add(NekoConfig.TEXT_SPOILER_SIMPLE);
            arrayList.add(LocaleController.getString(R.string.TextSpoilerModeEpstein));
            types.add(NekoConfig.TEXT_SPOILER_EPSTEIN);
            PopupHelper.show(arrayList, LocaleController.getString(R.string.TextSpoilerMode), types.indexOf(NekoConfig.textSpoilerMode), getParentActivity(), view, i -> {
                NekoConfig.setTextSpoilerMode(types.get(i));
                item.textValue = textSpoilerModeLabel();
                listView.adapter.notifyItemChanged(position, PARTIAL);
            }, resourcesProvider);
        } else if (id == mediaSpoilerModeRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.MediaSpoilerModeTelegram));
            types.add(NekoConfig.MEDIA_SPOILER_TELEGRAM);
            arrayList.add(LocaleController.getString(R.string.MediaSpoilerModePill));
            types.add(NekoConfig.MEDIA_SPOILER_PILL);
            arrayList.add(LocaleController.getString(R.string.MediaSpoilerModeCircle));
            types.add(NekoConfig.MEDIA_SPOILER_CIRCLE);
            PopupHelper.show(arrayList, LocaleController.getString(R.string.MediaSpoilerMode), types.indexOf(NekoConfig.mediaSpoilerMode), getParentActivity(), view, i -> {
                NekoConfig.setMediaSpoilerMode(types.get(i));
                item.textValue = mediaSpoilerModeLabel();
                listView.adapter.notifyItemChanged(position, PARTIAL);
            }, resourcesProvider);
        } else if (id == spoilerExtendToLineEndRow) {
            NekoConfig.toggleSpoilerExtendToLineEnd();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.spoilerExtendToLineEnd);
            }
        } else if (id == customizeMentionMenuRow) {
            presentFragment(new NekoMentionSettingsActivity());
        }
    }

    private String textSpoilerModeLabel() {
        return switch (NekoConfig.textSpoilerMode) {
            case NekoConfig.TEXT_SPOILER_SIMPLE -> LocaleController.getString(R.string.TextSpoilerModeSimple);
            case NekoConfig.TEXT_SPOILER_EPSTEIN -> LocaleController.getString(R.string.TextSpoilerModeEpstein);
            default -> LocaleController.getString(R.string.TextSpoilerModeDefault);
        };
    }

    private String mediaSpoilerModeLabel() {
        return switch (NekoConfig.mediaSpoilerMode) {
            case NekoConfig.MEDIA_SPOILER_PILL -> LocaleController.getString(R.string.MediaSpoilerModePill);
            case NekoConfig.MEDIA_SPOILER_CIRCLE -> LocaleController.getString(R.string.MediaSpoilerModeCircle);
            default -> LocaleController.getString(R.string.MediaSpoilerModeTelegram);
        };
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.Chat);
    }

    @Override
    protected String getKey() {
        return "c";
    }

    private void updateStickerCell() {
        var previewCell = listView.findViewByItemId(stickerPreviewRow);
        if (previewCell != null) {
            previewCell.invalidate();
        }
    }

    private static class StickerPreviewCellFactory extends UItem.UItemFactory<StickerSizePreviewMessagesCell> {
        static {
            setup(new StickerPreviewCellFactory());
        }

        @Override
        public StickerSizePreviewMessagesCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new StickerSizePreviewMessagesCell(context, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            var messagesCell = (StickerSizePreviewMessagesCell) view;
            android.view.ViewParent parent = listView.getParent();
            // Material headers insert a CoordinatorLayout between the list and its host.
            while (parent != null && !(parent instanceof FrameLayout)) {
                parent = parent.getParent();
            }
            var frameLayout = parent instanceof FrameLayout ? (FrameLayout) parent : null;
            messagesCell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            messagesCell.setFragmentView(frameLayout);
        }

        public static UItem of(int id) {
            var item = UItem.ofFactory(StickerPreviewCellFactory.class);
            item.id = id;
            return item;
        }

        @Override
        public boolean isClickable() {
            return false;
        }
    }

    private static class StickerSizeCellFactory extends UItem.UItemFactory<StickerSizeCell> {
        static {
            setup(new StickerSizeCellFactory());
        }

        @Override
        public StickerSizeCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new StickerSizeCell(context, 14.0f, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            var cell = (StickerSizeCell) view;
            cell.setValue(item.floatValue);
            cell.setOnDragListener(progress -> {
                item.floatValue = progress;
                if (item.object instanceof AltSeekbar.OnDrag) {
                    ((AltSeekbar.OnDrag) item.object).run(progress);
                }
            });
        }

        public static UItem of(int id, String title, float value, AltSeekbar.OnDrag onDrag) {
            var item = UItem.ofFactory(StickerSizeCellFactory.class);
            item.id = id;
            item.text = title;
            item.object = onDrag;
            item.floatValue = value;
            return item;
        }

        @Override
        public boolean isClickable() {
            return false;
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.emojiLoaded) {
            if (listView != null) {
                listView.invalidateViews();
            }
        }
    }

    private static class StickerSizeCell extends FrameLayout {

        private final float defaultValue;
        private final AltSeekbar sizeBar;
        private final ImageView resetButton;

        private AltSeekbar.OnDrag onDrag;

        public StickerSizeCell(Context context, float defaultValue, Theme.ResourcesProvider resourcesProvider) {
            super(context);

            this.defaultValue = defaultValue;

            sizeBar = new AltSeekbar(context, progress -> {
                setValue(progress);
                if (onDrag != null) onDrag.run(progress);
            }, 2, 20, LocaleController.getString(R.string.StickerSize), LocaleController.getString(R.string.StickerSizeLeft), LocaleController.getString(R.string.StickerSizeRight), resourcesProvider);
            sizeBar.setValue(NekoConfig.stickerSize);
            sizeBar.setDefaultValue(Math.round(NekoConfig.stickerSize));
            addView(sizeBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            resetButton = new ImageView(context);
            resetButton.setContentDescription(LocaleController.getString(R.string.Reset));
            resetButton.setImageResource(R.drawable.msg_reset);
            ThemeBind.colorFilter(resetButton, Theme.key_windowBackgroundWhiteBlueHeader, resourcesProvider, PorterDuff.Mode.MULTIPLY);
            resetButton.setScaleType(ImageView.ScaleType.FIT_XY);
            resetButton.setPadding(AndroidUtilities.dp(7), AndroidUtilities.dp(7), AndroidUtilities.dp(7), AndroidUtilities.dp(7));
            resetButton.setBackground(Theme.AdaptiveRipple.createRect(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider), Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, resourcesProvider), .1f), 16));
            resetButton.setOnClickListener(v -> {
                AndroidUtilities.updateViewVisibilityAnimated(resetButton, false, 0.5f, true);
                var animator = ValueAnimator.ofFloat(sizeBar.getCurrentValue(), defaultValue);
                animator.setDuration(150);
                animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                animator.addUpdateListener(valueAnimator -> {
                    var floatValue = (float) valueAnimator.getAnimatedValue();
                    if (onDrag != null) onDrag.run(floatValue);
                    sizeBar.setValue(floatValue);
                });
                animator.start();
            });
            ScaleStateListAnimator.apply(resetButton);
            addView(resetButton, LayoutHelper.createFrame(40 - 7, 40 - 7, Gravity.TOP | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT), 11, 7, 11, 0));
        }

        public void setOnDragListener(AltSeekbar.OnDrag onDrag) {
            this.onDrag = onDrag;
        }

        public void setValue(float value) {
            sizeBar.setValue(value);
            AndroidUtilities.updateViewVisibilityAnimated(resetButton, Float.compare(value, defaultValue) != 0, 0.5f, false);
        }

        public void run(float progress) {
            if (onDrag != null) onDrag.run(progress);
            AndroidUtilities.updateViewVisibilityAnimated(resetButton, Float.compare(progress, defaultValue) != 0, 0.5f, true);
        }
    }

}
