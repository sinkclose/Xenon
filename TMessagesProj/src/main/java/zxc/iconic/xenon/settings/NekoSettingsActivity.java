package zxc.iconic.xenon.settings;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.Toast;
import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import android.content.Intent;
import android.net.Uri;

import androidx.appcompat.content.res.AppCompatResources;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LauncherIconController;
import org.telegram.ui.Cells.SettingsSearchCell;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FragmentFloatingButton;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ProfileTouchTrace;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UpdateAppAlertDialog;
import org.telegram.ui.ProfileActivity.SearchAdapter.SearchResult;

import java.io.File;
import java.util.ArrayList;
import java.util.Locale;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import zxc.iconic.xenon.NekoConfig;
import zxc.iconic.xenon.accessibility.AccessibilitySettingsActivity;
import zxc.iconic.xenon.helpers.ApkInstaller;
import zxc.iconic.xenon.helpers.CloudSettingsHelper;
import zxc.iconic.xenon.helpers.PasscodeHelper;
import zxc.iconic.xenon.triangles.OsuCatLogoView;
import zxc.iconic.xenon.triangles.LogoAudioVisualizer;
import androidx.recyclerview.widget.RecyclerView;


public class NekoSettingsActivity extends BaseNekoSettingsActivity implements FactorAnimator.Target {

    private static final int ANIMATOR_ID_SEARCH_PAGE_VISIBLE = 0;
    private static final String CREATOR_URL = "https://t.me/thinkaboutrue";
    private static final String CHANNEL_URL = "https://t.me/xenongram";
    private static final String SOURCE_CODE_URL = "https://github.com/sinkclose/Xenon";

    private final BoolAnimator animatorSearchPageVisible = new BoolAnimator(ANIMATOR_ID_SEARCH_PAGE_VISIBLE,
            this, CubicBezierInterpolator.EASE_OUT_QUINT, 350);

    private final int generalRow = rowId++;
    private final int appearanceRow = rowId++;
    private final int chatRow = rowId++;
    private final int passcodeRow = rowId++;
    private final int experimentRow = rowId++;
    private final int pluginsRow = rowId++;
    private final int accessibilityRow = rowId++;

    private final int checkUpdateRow = rowId++;
    private final int forceUpdateRow = rowId++;

    private final int aboutHeaderRow = rowId++;
    private final int creatorRow = rowId++;
    private final int channelRow = rowId++;
    private final int sourceCodeRow = rowId++;

    private final int commitRow = rowId++;
    private final int logoMusicRow = rowId++;
    private final int profileTraceRow = rowId++;
    private static final int REQUEST_LOGO_AUDIO = 9821;
    private boolean musicPermissionPending, ownsMusicCapture;
    private boolean musicStartPending;
    private final LogoAudioVisualizer.Listener musicCaptureListener = this::refreshMusicCapture;

    private ActionBarMenuItem syncItem;
    private final ArrayList<SearchResult> searchArray = createSearchArray();
    private final ArrayList<CharSequence> resultNames = new ArrayList<>();
    private final ArrayList<SearchResult> searchResults = new ArrayList<>();
    private boolean searchWas;
    private Runnable searchRunnable;
    private String lastSearchString;

    private FrameLayout topView;
    private TextView titleView;
    private TextView subtitleView;
    private FrameLayout logoContainer;
    private OsuCatLogoView osuLogo;
    private int headerLogoType = -1;
    private boolean headerActive;

    @Override
    public View createView(Context context) {
        if (parentLayout != null && parentLayout.isRightLayout()) {
            actionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }
        topView = new FrameLayout(context);
        topView.setClipChildren(false);
        topView.setClipToPadding(false);

        logoContainer = new FrameLayout(context);
        logoContainer.setClipChildren(false);
        logoContainer.setClipToPadding(false);
        headerLogoType = -1;
        updateHeaderLogo();
        topView.addView(logoContainer, LayoutHelper.createFrame(120, 120, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 23 - 12, 0, 0));

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        titleView.setTypeface(zxc.iconic.xenon.helpers.TypefaceHelper.createRoundedTypeface(700, false));
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine();
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setText(LocaleController.getString(R.string.Nekogram));
        titleView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
        topView.addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 138.333f - 12, 0, 0));

        subtitleView = new TextView(context);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        subtitleView.setGravity(Gravity.CENTER);
        subtitleView.setSingleLine();
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setText(String.format(Locale.US, "%s (%d)", BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE));
        subtitleView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        topView.addView(subtitleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 168 - 12, 0, 0));

        var fragmentView = super.createView(context);
        if (isLinkedSetting()) return fragmentView;
        actionBar.setExternalHeaderTitleVisible(false);
        actionBarBackground.setVisibility(View.GONE);
        listView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                if (osuLogo != null) osuLogo.updateAnimationVisibility();
            }
        });

        var menu = actionBar.createMenu();
        createSearchItem(menu, new ActionBarMenuItem.ActionBarMenuItemSearchListener() {

            @Override
            public void onSearchCollapse() {
                animatorSearchPageVisible.setValue(false, true);
                updateActionBarVisible();
                listView.adapter.update(true);
            }

            @Override
            public void onSearchExpand() {
                animatorSearchPageVisible.setValue(true, true);
                updateActionBarVisible();
                search("");
                listView.adapter.update(true);
            }

            @Override
            public void onTextChanged(EditText editText) {
                search(editText.getText().toString());
            }
        });
        searchItem.setPlainButtonCircle(true);
        syncItem = menu.addItem(1, R.drawable.cloud_sync);
        syncItem.setPlainButtonCircle(true);
        syncItem.setContentDescription(LocaleController.getString(R.string.CloudConfig));
        syncItem.setOnClickListener(v -> CloudSettingsHelper.getInstance().showDialog(this));
        updateHeaderButtonSpacing();

        return fragmentView;
    }

    private void updateHeaderButtonSpacing() {
        if (searchItem == null) return;
        android.view.ViewGroup.MarginLayoutParams params =
                (android.view.ViewGroup.MarginLayoutParams) searchItem.getLayoutParams();
        int margin = 0;
        if (materialHeaderEnabled() || NekoConfig.fadeViewOtherActivities()) {
            int radius = AndroidUtilities.dp(materialHeaderEnabled() ? 20 : 23);
            int edge = AndroidUtilities.dp(materialHeaderEnabled() ? 24 : 12);
            int searchWidth = params.width > 0 ? params.width : searchItem.getMeasuredWidth();
            android.view.ViewGroup.MarginLayoutParams syncParams =
                    (android.view.ViewGroup.MarginLayoutParams) syncItem.getLayoutParams();
            int syncWidth = syncParams.width > 0 ? syncParams.width : syncItem.getMeasuredWidth();
            margin = Math.max(0, edge + radius * 2 - (searchWidth + syncWidth) / 2 - syncParams.leftMargin);
        }
        if (params.rightMargin != margin) {
            params.rightMargin = margin;
            searchItem.setLayoutParams(params);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        headerActive = true;
        updateHeaderLogo();
        if (osuLogo != null) osuLogo.setScreenActive(true);
        LogoAudioVisualizer.setListener(musicCaptureListener);
        if (NekoConfig.osuLogoSystemMusic && osuLogo != null && !ownsMusicCapture) {
            if (getParentActivity().checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startMusicVisualizer();
        }
        if (listView != null) listView.adapter.update(false);
        updateHeaderButtonSpacing();
    }

    private void updateHeaderLogo() {
        if (logoContainer == null) return;
        int type = LauncherIconController.isEnabled(LauncherIconController.LauncherIcon.OSU) ? 1
                : LauncherIconController.isEnabled(LauncherIconController.LauncherIcon.OSU_OLD) ? 2 : 0;
        if (type == headerLogoType) return;
        if (osuLogo != null) osuLogo.setScreenActive(false);
        logoContainer.removeAllViews();
        osuLogo = null;
        View logo;
        if (type != 0) {
            osuLogo = new OsuCatLogoView(logoContainer.getContext(), type == 2);
            osuLogo.setScreenActive(headerActive);
            logo = osuLogo;
        } else {
            BackupImageView image = new BackupImageView(logoContainer.getContext());
            image.setImageDrawable(AppCompatResources.getDrawable(logoContainer.getContext(), R.mipmap.ic_launcher));
            logo = image;
        }
        logoContainer.addView(logo, LayoutHelper.createFrame(type == 0 ? 90 : 120, type == 0 ? 90 : 120,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, type == 0 ? 15 : 0, 0, 0));
        headerLogoType = type;
    }

    @Override public void onPause() {
        headerActive = false;
        stopMusicCapture();
        if (osuLogo != null) osuLogo.setScreenActive(false);
        super.onPause();
    }

    @Override public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        if (osuLogo != null) osuLogo.updateAnimationVisibility();
    }

    @Override public void onFragmentDestroy() {
        headerActive = false;
        musicPermissionPending = false;
        musicStartPending = false;
        stopMusicCapture();
        if (osuLogo != null) osuLogo.setScreenActive(false);
        super.onFragmentDestroy();
    }

    private void refreshMusicCapture(boolean error) {
        boolean enabled = ownsMusicCapture && LogoAudioVisualizer.isRequested();
        if (!LogoAudioVisualizer.isRequested()) ownsMusicCapture = false;
        if (osuLogo != null) osuLogo.setMusicReactive(enabled);
        if (listView != null) listView.adapter.update(false);
        if (error && getParentActivity() != null) Toast.makeText(getParentActivity(),
                LocaleController.getString(R.string.OsuLogoMusicFailed), Toast.LENGTH_LONG).show();
    }

    private void stopMusicCapture() {
        LogoAudioVisualizer.clearListener(musicCaptureListener);
        if (osuLogo != null) osuLogo.setMusicReactive(false);
        if (ownsMusicCapture) {
            ownsMusicCapture = false;
            LogoAudioVisualizer.stop();
        }
    }

    private void toggleMusicCapture() {
        Activity activity = getParentActivity();
        if (activity == null || osuLogo == null) return;
        if (NekoConfig.osuLogoSystemMusic) {
            NekoConfig.setOsuLogoSystemMusic(false);
            musicPermissionPending = false;
            musicStartPending = false;
            stopMusicCapture();
            refreshMusicCapture(false);
            return;
        }
        NekoConfig.setOsuLogoSystemMusic(true);
        LogoAudioVisualizer.setListener(musicCaptureListener);
        musicPermissionPending = true;
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_LOGO_AUDIO);
        } else { musicPermissionPending = false; startMusicVisualizer(); }
        refreshMusicCapture(false);
    }

    private void startMusicVisualizer() {
        if (!headerActive) { musicStartPending = true; return; }
        musicStartPending = false;
        if (osuLogo == null || !NekoConfig.osuLogoSystemMusic || ownsMusicCapture) return;
        ownsMusicCapture = true;
        LogoAudioVisualizer.setListener(musicCaptureListener);
        LogoAudioVisualizer.start();
        refreshMusicCapture(false);
    }

    @Override public void onRequestPermissionsResultFragment(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResultFragment(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_LOGO_AUDIO || !musicPermissionPending) return;
        musicPermissionPending = false;
        if (NekoConfig.osuLogoSystemMusic && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startMusicVisualizer();
        else { NekoConfig.setOsuLogoSystemMusic(false); refreshMusicCapture(false); }
    }

    @Override
    protected boolean needActionBarPadding() {
        return materialHeaderEnabled();
    }

    @Override
    protected boolean progressiveBlurEnabled() {
        return false;
    }

    // The logo header keeps its own surface when Material Headers are off.
    @Override
    protected boolean fadeViewEnabled() {
        return false;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (isSearchFieldVisible()) {
            items.add(UItem.asSpace(ActionBar.getCurrentActionBarHeight()));
            fillSearchItems(items);
            return;
        }

        boolean materialHeader = materialHeaderEnabled();
        titleView.setVisibility(materialHeader ? View.GONE : View.VISIBLE);
        subtitleView.setVisibility(materialHeader ? View.GONE : View.VISIBLE);
        if (!materialHeader || osuLogo != null) {
            // Keep the osu logo in the list below both expanded and collapsed Material titles.
            items.add(UItem.asCustomShadow(topView, materialHeader ? 142 : 200 - 12).setChecked(true));
        }
        if (osuLogo != null) {
            items.add(UItem.asCheck(logoMusicRow, LocaleController.getString(R.string.OsuLogoMusic))
                    .setChecked(NekoConfig.osuLogoSystemMusic));
            items.add(UItem.asShadow(LocaleController.getString(R.string.OsuLogoMusicHint)));
        }

        items.add(UItem.asButton(generalRow, R.drawable.msg_media, LocaleController.getString(R.string.General)).slug("general"));
        items.add(UItem.asButton(appearanceRow, R.drawable.msg_theme, LocaleController.getString(R.string.ChangeChannelNameColor2)).slug("appearance"));
        items.add(UItem.asButton(chatRow, R.drawable.msg_discussion, LocaleController.getString(R.string.Chat)).slug("chat"));
        if (!PasscodeHelper.isSettingsHidden()) {
            items.add(UItem.asButton(passcodeRow, R.drawable.msg_secret, LocaleController.getString(R.string.PasscodeNeko)).slug("passcode"));
        }
        items.add(UItem.asButton(experimentRow, R.drawable.msg_fave, LocaleController.getString(R.string.NotificationsOther)).slug("experiment"));
        items.add(UItem.asButton(pluginsRow, R.drawable.msg_edit, LocaleController.getString(R.string.Plugins)).slug("plugins"));
        AccessibilityManager am = (AccessibilityManager) ApplicationLoader.applicationContext.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isTouchExplorationEnabled()) {
            items.add(UItem.asButton(accessibilityRow, LocaleController.getString(R.string.AccessibilitySettings)).slug("accessibility"));
        }
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.About)));
        items.add(UItem.asButton(creatorRow, R.drawable.msg_contacts, LocaleController.getString(R.string.XenonCreator), LocaleController.getString(R.string.XenonCreatorUsername)).slug("creator"));
        items.add(UItem.asButton(channelRow, R.drawable.msg_channel, LocaleController.getString(R.string.XenonChannel), LocaleController.getString(R.string.XenonTitle)).slug("channel"));
        items.add(UItem.asButton(sourceCodeRow, R.drawable.msg_link, LocaleController.getString(R.string.ViewSourceCode), LocaleController.getString(R.string.XenonGitHub)).slug("sourceCode"));
        items.add(UItem.asButton(checkUpdateRow, R.drawable.msg_repeat, LocaleController.getString(R.string.CheckUpdate)).slug("checkUpdate"));
        items.add(UItem.asButton(forceUpdateRow, R.drawable.msg_download, LocaleController.getString(R.string.ForceUpdate)).slug("forceUpdate"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asButton(profileTraceRow, LocaleController.getString(R.string.ProfileTouchDiagnostics)));
        items.add(TextDetailSettingsCellFactory.of(commitRow, "Build commit", BuildConfig.GIT_COMMIT_SHORT));
    }

    private void showProfileTrace() {
        var activity = getParentActivity();
        if (activity == null) return;
        var dialog = new org.telegram.ui.ActionBar.AlertDialog.Builder(activity);
        dialog.setTitle(LocaleController.getString(R.string.ProfileTouchDiagnostics));
        String trace = ProfileTouchTrace.report();
        if (!trace.isEmpty()) {
            String report = "Xenon " + BuildConfig.GIT_COMMIT_SHORT + " / API " + android.os.Build.VERSION.SDK_INT
                    + "\n" + trace;
            dialog.setMessage(report);
            dialog.setPositiveButton(LocaleController.getString(R.string.Copy), (d, w) -> {
                if (AndroidUtilities.addToClipboard(report)) {
                    ProfileTouchTrace.clear();
                    Toast.makeText(activity, LocaleController.getString(R.string.TextCopied), Toast.LENGTH_SHORT).show();
                }
            });
        } else if (ProfileTouchTrace.active()) {
            dialog.setMessage(LocaleController.getString(R.string.ProfileTouchRecording));
        } else {
            dialog.setMessage(LocaleController.getString(R.string.ProfileTouchHint));
            dialog.setPositiveButton(LocaleController.getString(R.string.Start), (d, w) -> {
                ProfileTouchTrace.start();
                Toast.makeText(activity, LocaleController.getString(R.string.ProfileTouchRecording), Toast.LENGTH_LONG).show();
            });
        }
        if (!trace.isEmpty() || ProfileTouchTrace.active()) {
            dialog.setNeutralButton(LocaleController.getString(R.string.Clear), (d, w) -> ProfileTouchTrace.clear());
        }
        dialog.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(dialog.create());
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        if (item.instanceOf(SettingsSearchCell.Factory.class)) {
            if (item.object instanceof SearchResult r) {
                r.open(null);
            }
            return;
        }
        var id = item.id;
        if (id == logoMusicRow) {
            toggleMusicCapture();
        } else if (id == profileTraceRow) {
            showProfileTrace();
        } else if (id == chatRow) {
            presentFragment(new NekoChatSettingsActivity());
        } else if (id == generalRow) {
            presentFragment(new NekoGeneralSettingsActivity());
        } else if (id == appearanceRow) {
            presentFragment(new NekoAppearanceSettingsActivity());
        } else if (id == passcodeRow) {
            presentFragment(new NekoPasscodeSettingsActivity());
        } else if (id == experimentRow) {
            presentFragment(new NekoExperimentalSettingsActivity());
        } else if (id == pluginsRow) {
            presentFragment(new NekoPluginsActivity());
        } else if (id == accessibilityRow) {
            presentFragment(new AccessibilitySettingsActivity());
        } else if (id == creatorRow) {
            Browser.openUrl(getParentActivity(), CREATOR_URL);
        } else if (id == channelRow) {
            Browser.openUrl(getParentActivity(), CHANNEL_URL);
        } else if (id == sourceCodeRow) {
            Browser.openUrl(getParentActivity(), SOURCE_CODE_URL);
        } else if (id == checkUpdateRow) {
            if (getParentActivity() instanceof org.telegram.ui.LaunchActivity la) {
                var spinner = new org.telegram.ui.ActionBar.AlertDialog(getParentActivity(), org.telegram.ui.ActionBar.AlertDialog.ALERT_TYPE_SPINNER);
                spinner.setCanCancel(true);
                spinner.show();
                la.checkAppUpdate(true, new Browser.Progress(null, () -> {
                    try { spinner.dismiss(); } catch (Throwable ignored) {}
                }));
            }
        } else if (id == forceUpdateRow) {
            var activity = getParentActivity();
            if (activity == null) return;
            var impl = ApplicationLoader.applicationLoaderInstance;
            if (impl != null && (impl.isDownloadingUpdate() || impl.getDownloadedUpdateFile() != null)) {
                impl.showUpdateDownload(activity, currentAccount);
                return;
            }
            var spinner = new org.telegram.ui.ActionBar.AlertDialog(activity, org.telegram.ui.ActionBar.AlertDialog.ALERT_TYPE_SPINNER);
            spinner.setCanCancel(true);
            spinner.show();
            zxc.iconic.xenon.helpers.remote.GitHubUpdateHelper.checkForUpdates(new zxc.iconic.xenon.helpers.remote.GitHubUpdateHelper.UpdateCallback() {
                @Override
                public void onUpdateAvailable(zxc.iconic.xenon.helpers.remote.GitHubUpdateHelper.GitHubRelease release) {
                    try { spinner.dismiss(); } catch (Throwable ignored) {}
                    var updater = ApplicationLoader.applicationLoaderInstance;
                    updater.setGitHubUpdate(release);
                    updater.showUpdateDownload(activity, currentAccount);
                    if (NekoConfig.autoDownloadUpdate) updater.downloadUpdate();
                }

                @Override
                public void onNoUpdate() {
                    try { spinner.dismiss(); } catch (Throwable ignored) {}
                }

                @Override
                public void onError(String error) {
                    try { spinner.dismiss(); } catch (Throwable ignored) {}
                    BulletinFactory.of(NekoSettingsActivity.this).createErrorBulletin(error).show();
                }
            }, true);
        }
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.NekoSettings);
    }

    @Override
    protected String getKey() {
        return "";
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_SEARCH_PAGE_VISIBLE) {
            FragmentFloatingButton.setAnimatedVisibility(syncItem, 1f - factor);
        }
    }

    @Override
    public boolean isSwipeBackEnabled(MotionEvent event) {
        return !animatorSearchPageVisible.getValue();
    }

    private static BaseNekoSettingsActivity createFragment(int icon) {
        if (icon == R.drawable.msg_media) {
            return new NekoGeneralSettingsActivity();
        } else if (icon == R.drawable.msg_theme) {
            return new NekoAppearanceSettingsActivity();
        } else if (icon == R.drawable.msg_discussion) {
            return new NekoChatSettingsActivity();
        } else if (icon == R.drawable.msg_fave) {
            return new NekoExperimentalSettingsActivity();
        }
        return new NekoSettingsActivity();
    }

    private ArrayList<SearchResult> createSearchArray() {
        var searchResultList = new ArrayList<SearchResult>();
        var icons = new int[]{
                R.drawable.msg_media,
                R.drawable.msg_theme,
                R.drawable.msg_discussion,
                R.drawable.msg_fave,
        };
        for (var i = 0; i < icons.length; i++) {
            var icon = icons[i];
            var fragment = createFragment(icon);
            var items = new ArrayList<UItem>();
            fragment.fillItems(items, null);
            var fragmentTitle = fragment.getActionBarTitle();
            String headerText = null;
            for (var item : items) {
                if (item.viewType == UniversalAdapter.VIEW_TYPE_HEADER) {
                    headerText = item.text.toString();
                    continue;
                } else if (item.viewType == UniversalAdapter.VIEW_TYPE_SHADOW) {
                    headerText = null;
                    continue;
                }
                if (TextUtils.isEmpty(item.slug)) continue;
                searchResultList.add(new SearchResult(i * 1000 + item.id, item.text.toString(), null, fragmentTitle, fragmentTitle.equals(headerText) ? null : headerText, icon, () -> {
                    var fragment1 = createFragment(icon);
                    presentFragment(fragment1);
                    fragment1.scrollToRow(item.slug, null);
                }));
            }
            searchResultList.add(new SearchResult(10000 + i, fragmentTitle, icon, () -> presentFragment(createFragment(icon))));
        }
        searchResultList.add(new SearchResult(8000, LocaleController.getString(R.string.EmojiUseDefault), null, LocaleController.getString(R.string.Chat), LocaleController.getString(R.string.EmojiSets), R.drawable.msg_theme, () -> {
            var fragment = new NekoEmojiSettingsActivity();
            presentFragment(fragment);
            fragment.scrollToRow("useSystemEmoji", null);
        }));

        searchResultList.add(new SearchResult(20002, LocaleController.getString(R.string.XenonCreator), LocaleController.getString(R.string.XenonCreatorUsername), R.drawable.msg_contacts, () -> Browser.openUrl(getParentActivity(), CREATOR_URL)));
        searchResultList.add(new SearchResult(20003, LocaleController.getString(R.string.XenonChannel), LocaleController.getString(R.string.XenonTitle), R.drawable.msg_channel, () -> Browser.openUrl(getParentActivity(), CHANNEL_URL)));
        searchResultList.add(new SearchResult(20004, LocaleController.getString(R.string.ViewSourceCode), LocaleController.getString(R.string.XenonGitHub), R.drawable.msg_link, () -> Browser.openUrl(getParentActivity(), SOURCE_CODE_URL)));

        return searchResultList;
    }

    private void fillSearchItems(ArrayList<UItem> items) {
        if (searchWas) {
            for (int i = 0; i < searchResults.size(); i++) {
                items.add(SettingsSearchCell.Factory.of(resultNames.get(i), searchResults.get(i)));
            }
            if (!searchResults.isEmpty()) items.add(UItem.asShadow(null));
        }
    }

    private void search(String text) {
        lastSearchString = text;
        if (searchRunnable != null) {
            Utilities.searchQueue.cancelRunnable(searchRunnable);
            searchRunnable = null;
        }
        if (TextUtils.isEmpty(text)) {
            searchWas = false;
            searchResults.clear();
            resultNames.clear();
            listView.adapter.update(true);
            return;
        }
        Utilities.searchQueue.postRunnable(searchRunnable = () -> {
            var results = new ArrayList<SearchResult>();
            var names = new ArrayList<CharSequence>();
            var lowerQuery = text.toLowerCase();
            for (var result : searchArray) {
                var title = result.searchTitle.toLowerCase();
                var index = title.indexOf(lowerQuery);
                var matchLen = lowerQuery.length();
                if (index < 0) continue;
                var ssb = new SpannableStringBuilder(result.searchTitle);
                ssb.setSpan(new ForegroundColorSpan(getThemedColor(Theme.key_windowBackgroundWhiteBlueText4)), index, Math.min(index + matchLen, ssb.length()), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                results.add(result);
                names.add(ssb);
            }

            AndroidUtilities.runOnUIThread(() -> {
                if (!text.equals(lastSearchString)) {
                    return;
                }
                searchWas = true;
                searchResults.clear();
                resultNames.clear();
                searchResults.addAll(results);
                resultNames.addAll(names);
                listView.adapter.update(true);
            });
        }, 300);
    }

    private static final int REQUEST_CODE_LOAD_SETTINGS = 2001;

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_CODE_LOAD_SETTINGS && resultCode == android.app.Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    StringBuilder sb = new StringBuilder();
                    try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(getParentActivity().getContentResolver().openInputStream(uri), "UTF-8"))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            sb.append(line);
                        }
                    }
                    NekoConfig.importConfigs(sb.toString());
                    BulletinFactory.global().createSimpleBulletin(R.raw.chats_infotip, LocaleController.getString(R.string.ImportSettingsSuccess)).show();
                } catch (Exception e) {
                    FileLog.e(e);
                    BulletinFactory.global().createSimpleBulletin(R.raw.chats_infotip, LocaleController.getString(R.string.ImportSettingsFailed)).show();
                }
            }
        }
    }

}
