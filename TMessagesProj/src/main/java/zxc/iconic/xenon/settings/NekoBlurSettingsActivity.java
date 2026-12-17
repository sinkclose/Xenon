package zxc.iconic.xenon.settings;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;

import zxc.iconic.xenon.NekoConfig;

public class NekoBlurSettingsActivity extends BaseNekoSettingsActivity {

    private boolean advancedSettings;

    private final int floatingSheetsRow = rowId++;
    private final int glassSheetsRow = rowId++;
    private final int glassSheetButtonsRow = rowId++;
    private final int testBottomSheetRow = rowId++;
    private final int blurOverlayRow = rowId++;
    private final int replaceDialogsWithSheetRow = rowId++;
    private final int blurPopupInChatRow = rowId++;
    private final int blurOverlayRadiusRow = rowId++;
    private final int blurSmoothlyRow = rowId++;
    private final int blurAnimationDurationRow = rowId++;

    @Override
    public View createView(android.content.Context context) {
        advancedSettings = org.telegram.messenger.ApplicationLoader.applicationContext
                .getSharedPreferences("nekoconfig", android.app.Activity.MODE_PRIVATE)
                .getBoolean("sheetBlurAdvanced", false);
        View result = super.createView(context);
        org.telegram.ui.ActionBar.ActionBarMenuItem more = actionBar.createMenu().addItem(900, R.drawable.ic_ab_other);
        more.setOnClickListener(org.telegram.ui.Components.IosPopupOpener.listener(more, v -> {
            ItemOptions options = ItemOptions.makeOptions(this, more);
            options.add(0, LocaleController.getString(advancedSettings
                    ? R.string.HideAdvancedSettings : R.string.ShowAdvancedSettings), () -> {
                advancedSettings = !advancedSettings;
                saveAdvancedSettings(advancedSettings);
                listView.adapter.update(true);
            });
            options.show();
        }));
        return result;
    }

    private void saveAdvancedSettings(boolean advanced) {
        org.telegram.messenger.ApplicationLoader.applicationContext
                .getSharedPreferences("nekoconfig", android.app.Activity.MODE_PRIVATE)
                .edit().putBoolean("sheetBlurAdvanced", advanced).apply();
    }

    private void markAdvancedChange() {
        saveAdvancedSettings(true);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asButton(testBottomSheetRow, R.drawable.msg_settings, LocaleController.getString(R.string.TestBottomSheet)).slug("testBottomSheet"));
        items.add(UItem.asShadow(null));
        items.add(UItem.asCheck(floatingSheetsRow, LocaleController.getString(R.string.FloatingBottomSheets))
                .setChecked(NekoConfig.floatingBottomSheets).slug("floatingBottomSheets"));
        if (advancedSettings) {
            items.add(UItem.asCheck(glassSheetsRow, LocaleController.getString(R.string.GlassBottomSheets))
                    .setChecked(NekoConfig.glassBottomSheets).slug("glassBottomSheets"));
        }
        items.add(UItem.asCheck(glassSheetButtonsRow, LocaleController.getString(R.string.ApplyGlassToButtons))
                .setChecked(NekoConfig.glassSheetButtons).slug("glassSheetButtons"));
        items.add(UItem.asCheck(blurOverlayRow, LocaleController.getString(R.string.BlurOverlay)).setChecked(NekoConfig.blurOverlay).slug("blurOverlay"));
        items.add(UItem.asCheck(replaceDialogsWithSheetRow, LocaleController.getString(R.string.ReplaceDialogsWithSheet)).setChecked(NekoConfig.replaceDialogsWithSheet).slug("replaceDialogsWithSheet"));
        items.add(UItem.asCheck(blurPopupInChatRow, LocaleController.getString(R.string.BlurPopupInChat)).setChecked(NekoConfig.blurPopupInChat).slug("blurPopupInChat"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.BlurSettingsHeader)));
        SeekbarConfig radiusConfig = new SeekbarConfig(
                LocaleController.getString(R.string.BlurOverlayRadius),
                "2", "20", 2, 20, 1,
                progress -> {
                    int blur = Math.round(progress);
                    NekoConfig.setBlurOverlayRadius(blur);
                });
        items.add(SeekbarCellFactory.of(blurOverlayRadiusRow, radiusConfig, NekoConfig.blurOverlayRadius).slug("blurOverlayRadius"));
        items.add(UItem.asCheck(blurSmoothlyRow, LocaleController.getString(R.string.BlurSmoothly)).setChecked(NekoConfig.blurSmoothly).slug("blurSmoothly"));
        if (NekoConfig.blurSmoothly && advancedSettings) {
            SeekbarConfig animDurationConfig = new SeekbarConfig(
                    LocaleController.getString(R.string.BlurAnimationDuration),
                    "100", "1000", 100, 1000, 10,
                    progress -> { markAdvancedChange(); NekoConfig.setBlurAnimationDuration(Math.round(progress / 10f) * 10); });
            items.add(SeekbarCellFactory.of(blurAnimationDurationRow, animDurationConfig, NekoConfig.blurAnimationDuration).slug("blurAnimationDuration"));
        }
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        var id = item.id;
        if (id == testBottomSheetRow) {
            BottomSheet.Builder builder = new BottomSheet.Builder(getParentActivity(), false, null);
            FrameLayout content = new FrameLayout(getParentActivity());
            TextView textView = new TextView(getParentActivity());
            textView.setText(LocaleController.getString(R.string.TestBottomSheetText));
            textView.setTextSize(16);
            textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
            textView.setGravity(android.view.Gravity.LEFT | android.view.Gravity.CENTER_VERTICAL);
            textView.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(16), AndroidUtilities.dp(24), AndroidUtilities.dp(16));
            android.widget.LinearLayout preview = new android.widget.LinearLayout(getParentActivity());
            preview.setOrientation(android.widget.LinearLayout.VERTICAL);
            preview.addView(textView);
            org.telegram.ui.Stories.recorder.ButtonWithCounterView button =
                    new org.telegram.ui.Stories.recorder.ButtonWithCounterView(getParentActivity(), null);
            button.setText(LocaleController.getString(R.string.OK), false);
            preview.addView(button, org.telegram.ui.Components.LayoutHelper.createLinear(-1, 48, 16, 0, 16, 16));
            content.addView(preview);
            builder.setCustomView(content);
            BottomSheet sheet = builder.show();
            button.setOnClickListener(v -> sheet.dismiss());
        } else if (id == floatingSheetsRow || id == glassSheetsRow) {
            if (id == floatingSheetsRow) NekoConfig.toggleFloatingBottomSheets();
            else NekoConfig.toggleGlassBottomSheets();
            item.checked = id == floatingSheetsRow ? NekoConfig.floatingBottomSheets : NekoConfig.glassBottomSheets;
            if (view instanceof TextCheckCell cell) cell.setChecked(item.checked);
        } else if (id == glassSheetButtonsRow) {
            NekoConfig.toggleGlassSheetButtons();
            item.checked = NekoConfig.glassSheetButtons;
            if (view instanceof TextCheckCell cell) cell.setChecked(item.checked);
        } else if (id == blurOverlayRow) {
            NekoConfig.toggleBlurOverlay();
            item.checked = NekoConfig.blurOverlay;
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.blurOverlay);
            }
            listView.adapter.update(true);
            if (NekoConfig.blurOverlay && !NekoConfig.replaceDialogsWithSheet) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip,
                        LocaleController.getString(R.string.BlurOverlayBulletinText),
                        LocaleController.getString(R.string.BlurOverlayBulletinButton),
                        () -> {
                            NekoConfig.toggleReplaceDialogsWithSheet();
                            listView.adapter.update(true);
                        }).show();
            }
        } else if (id == replaceDialogsWithSheetRow) {
            if (!NekoConfig.replaceDialogsWithSheet && NekoConfig.material3Dialogs) {
                showReplaceDialogsConflictBulletin();
                return;
            }
            NekoConfig.toggleReplaceDialogsWithSheet();
            item.checked = NekoConfig.replaceDialogsWithSheet;
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.replaceDialogsWithSheet);
            }
        } else if (id == blurPopupInChatRow) {
            NekoConfig.toggleBlurPopupInChat();
            item.checked = NekoConfig.blurPopupInChat;
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.blurPopupInChat);
            }
        } else if (id == blurSmoothlyRow) {
            NekoConfig.toggleBlurSmoothly();
            item.checked = NekoConfig.blurSmoothly;
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NekoConfig.blurSmoothly);
            }
            listView.adapter.update(true);
        }
    }

    private void showReplaceDialogsConflictBulletin() {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip,
                LocaleController.formatString(R.string.Material3DialogsConflict,
                        LocaleController.getString(R.string.Material3Dialogs),
                        LocaleController.getString(R.string.ReplaceDialogsWithSheet)),
                LocaleController.getString(R.string.Disable),
                () -> {
                    NekoConfig.toggleMaterial3Dialogs();
                    NekoConfig.toggleReplaceDialogsWithSheet();
                    listView.adapter.update(true);
                }).show();
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.BlurSettings);
    }
}
