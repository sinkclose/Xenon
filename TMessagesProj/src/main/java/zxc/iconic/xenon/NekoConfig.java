package zxc.iconic.xenon;

import android.app.Activity;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.ToNumberPolicy;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import app.nekogram.translator.DeepLTranslator;
import zxc.iconic.xenon.helpers.CloudSettingsHelper;
import zxc.iconic.xenon.helpers.LensHelper;
import zxc.iconic.xenon.translator.Translator;
import zxc.iconic.xenon.translator.TranslatorApps;

public class NekoConfig {
    //TODO: refactor

    public static final int TITLE_TYPE_TEXT = 0;
    public static final int TITLE_TYPE_ICON = 1;
    public static final int TITLE_TYPE_MIX = 2;

    public static final int ID_TYPE_HIDDEN = 0;
    public static final int ID_TYPE_API = 1;
    public static final int ID_TYPE_BOTAPI = 2;

    public static final int TRANS_TYPE_NEKO = 0;
    public static final int TRANS_TYPE_TG = 1;
    public static final int TRANS_TYPE_EXTERNAL = 2;

    public static final int DOUBLE_TAP_ACTION_NONE = 0;
    public static final int DOUBLE_TAP_ACTION_REACTION = 1;
    public static final int DOUBLE_TAP_ACTION_TRANSLATE = 2;
    public static final int DOUBLE_TAP_ACTION_REPLY = 3;
    public static final int DOUBLE_TAP_ACTION_SAVE = 4;
    public static final int DOUBLE_TAP_ACTION_REPEAT = 5;
    public static final int DOUBLE_TAP_ACTION_EDIT = 6;

    public static final int TABLET_AUTO = 0;
    public static final int TABLET_ENABLE = 1;
    public static final int TABLET_DISABLE = 2;

    public static final int BOOST_NONE = 0;
    public static final int BOOST_AVERAGE = 1;
    public static final int BOOST_EXTREME = 2;

    public static final int TRANSCRIBE_AUTO = 0;
    public static final int TRANSCRIBE_PREMIUM = 1;
    public static final int TRANSCRIBE_WORKERSAI = 2;

    public static final int CAMERA_FRONT = 0;
    public static final int CAMERA_REAR = 1;
    public static final int CAMERA_ASK = 2;
    public static final int CAMERA_LAST = 3;

    public static final int TEXT_SPOILER_DEFAULT = 0;
    public static final int TEXT_SPOILER_SIMPLE = 1;
    public static final int TEXT_SPOILER_EPSTEIN = 2;

    public static final int MEDIA_SPOILER_TELEGRAM = 0;
    public static final int MEDIA_SPOILER_PILL = 1;
    public static final int MEDIA_SPOILER_CIRCLE = 2;

    private static final Object sync = new Object();
    public static boolean preferIPv6 = false;
    public static boolean osuLogoSystemMusic = false;
    public static volatile boolean osuLogoKiaiSound = false;
    public static volatile boolean osuKeepHitsoundsPlaying = false;
    public static volatile int osuHitsoundVolume = 60, osuMapMusicVolume = 100;
    public static volatile boolean osuReplayVideoBackground=true;
    public static volatile int osuReplayBackgroundDim = 70, osuReplayBackgroundBlur, osuReplayBackgroundParallax;
    public static volatile int osuReplayHudOpacity=100,osuReplayObjectOpacity=100,osuReplayKiaiIntensity=100;
    public static volatile String osuReplaySkin = zxc.iconic.xenon.osu.OsuSkinStore.ARGON_PRO;

    public static boolean useSystemEmoji = false;
    public static boolean ignoreBlocked = false;
    public static boolean hideKeyboardOnChatScroll = false;
    public static boolean hideAllTab = false;
    public static boolean confirmAVMessage = false;
    public static boolean askBeforeCall = true;
    public static boolean disableNumberRounding = false;
    public static boolean disableGreetingSticker = false;
    public static boolean autoTranslate = true;
    public static boolean showRPCError = false;
    public static boolean enableSaveDeletedMessages = false;
    public static float stickerSize = 14.0f;
    public static String translationProvider = Translator.PROVIDER_GOOGLE;
    public static String translationTarget = "app";
    public static int tabsTitleType = TITLE_TYPE_MIX;
    public static int idType = ID_TYPE_API;
    public static int maxRecentStickers = 20;
    public static int transType = TRANS_TYPE_NEKO;
    public static int doubleTapInAction = DOUBLE_TAP_ACTION_REACTION;
    public static int doubleTapOutAction = DOUBLE_TAP_ACTION_REACTION;
    public static int downloadSpeedBoost = BOOST_NONE;
    public static Set<String> restrictedLanguages;
    public static String externalTranslationProvider;
    public static int transcribeProvider = TRANSCRIBE_PREMIUM;
    public static String cfAccountID = "";
    public static String cfApiToken = "";
    public static int cameraInVideoMessages = CAMERA_LAST;
    public static int textSpoilerMode = TEXT_SPOILER_DEFAULT;
    public static int mediaSpoilerMode = MEDIA_SPOILER_TELEGRAM;
    public static boolean spoilerExtendToLineEnd = false;

    public static boolean showAddToSavedMessages = true;
    public static boolean showAddToSavedMessagesInGroups = false;
    public static boolean showSetReminder = false;
    public static boolean showReport = false;
    public static boolean showPrPr = false;
    public static boolean showDeleteDownloadedFile = false;
    public static boolean showMessageDetails = false;
    public static boolean showTranslate = true;
    public static boolean showRepeat = true;
    public static boolean showNoQuoteForward = false;
    public static boolean showCopyPhoto = false;
    public static boolean showQrCode = false;
    public static boolean showOpenIn = false;

    public static int tabletMode = TABLET_AUTO;
    public static boolean openArchiveOnPull = false;
    public static int nameOrder = 1;
    public static boolean disableAppBarShadow = false;
    public static boolean hideRecordButton = false;
    public static boolean slowModeMessageQueue = false;
    public static boolean mediaPreview = true;
    public static boolean autoPauseVideo = true;
    public static boolean disableProximityEvents = false;
    public static boolean useCamera2Api = false;
    public static boolean voiceEnhancements = false;
    public static boolean disableInstantCamera = false;
    public static boolean hideCameraInMediaPicker = false;
    public static boolean experimentalMediaPicker = false;
    public static volatile boolean installBetaVersions = false;
    public static boolean tryToOpenAllLinksInIV = false;
    public static boolean formatTimeWithSeconds = false;
    public static boolean accentAsNotificationColor = false;
    public static boolean silenceNonContacts = false;
    public static boolean disableJumpToNextChannel = false;
    public static boolean autoDownloadUpdate = false;
    public static boolean autoCheckUpdate = true;
    public static boolean disableVoiceMessageAutoPlay = false;
    public static boolean unmuteVideosWithVolumeButtons = true;
    public static boolean disableMarkdownByDefault = false;
    public static boolean localCustomEmoji = false;
    public static boolean mapDriftingFix = false;
    public static boolean miniSenderAvatar = false;
    public static boolean hideBottomNavigationBar = false;
    public static boolean hideTimeOnSticker = false;
    public static boolean showOriginal = true;
    public static boolean newMarkdownParser = true;
    public static boolean markdownParseLinks = true;
    public static boolean hideStories = false;
    public static boolean hideNewsForYou = true;
    public static boolean hideNewsFromNav = false;
    public static boolean quickForward = false;
    public static boolean reducedColors = false;
    public static boolean ignoreContentRestriction = false;
    public static boolean showTimeHint = false;
    public static boolean preferOriginalQuality = false;
    public static boolean forceHttpStreaming = false;
    public static boolean forceFontWeightFallback = false;
    public static boolean minimizedStickerCreator = false;
    public static boolean hideChannelBottomButtons = false;
    public static boolean keepFormatting = true;
    public static boolean predictiveBackAnimation = false;
    public static boolean bottomFilterTabs = false;
    public static boolean strokeOnViews = true;
    public static boolean gooeyAvatarAnimation = true;
    public static int gooeyAvatarOffset = 0;
    public static boolean showMainTabs = true;
    public static boolean showMainTabsTitle = true;
    public static boolean dynamicTabSize = false;
    public static boolean telegaDetectorEnabled = false;
    public static boolean disableTypingIndicator = false;
    public static boolean ghostModeEnabled = false;
    private static final boolean BYPASS_BLOCKING_AVAILABLE = false;
    public static boolean bypassBlocking = false;
    public static boolean pluginsEnabled = false;
    /**
     * When true, {@code PluginManager.hasScope} short-circuits to true for every
     * scope, letting a plugin call any API regardless of its declared
     * {@code plugin_scopes}. This does NOT weaken the Lua sandbox — {@code io},
     * {@code os.execute} etc. stay blocked, so the session token and phone number
     * remain unreachable. Intended for trusted plugins that need full access.
     */
    public static boolean pluginGodMode = false;
    /**
     * When true (default), the plugin engine automatically enters Safe Mode —
     * i.e. disables plugins — after a crash, hang, watchdog timeout or plugin
     * failure. When false, automatic recovery is disabled: plugins stay enabled
     * no matter what the client does, and Safe Mode can only be started
     * manually (hold a volume button while the app is opening).
     */
    public static boolean pluginAutoSafeMode = true;
    public static boolean disableOpeningFailureBottomsheet = true;
    public static boolean hidePhoneNumber = false;
    public static boolean removeAds = false;
    private static final int DEFAULT_TEXT_ANIM_CURSOR_SPEED = 80;
    private static final int DEFAULT_TEXT_ANIM_FADE_DURATION = 300;
    private static final int DEFAULT_TEXT_ANIM_BLUR_STRENGTH = 20;
    private static final int DEFAULT_TEXT_ANIM_BLUR_DURATION = 350;
    public static boolean textAnimationEnabled = false;
    public static int textAnimCursorSpeed = DEFAULT_TEXT_ANIM_CURSOR_SPEED;
    public static int textAnimFadeDuration = DEFAULT_TEXT_ANIM_FADE_DURATION;
    public static int textAnimBlurStrength = DEFAULT_TEXT_ANIM_BLUR_STRENGTH;
    public static int textAnimBlurDuration = DEFAULT_TEXT_ANIM_BLUR_DURATION;
    public static final TextRemovalAnimationSettings textRemovalAnimation = new TextRemovalAnimationSettings();
    public static final int DEFAULT_IOS_DURATION = 450;
    public static final String DEFAULT_IOS_EASE = "0.3,0.5,0,1";
    public static final int DEFAULT_FADE_DURATION = 350;
    public static final String DEFAULT_FADE_EASE = "0.23,1,0.32,1";
    public static final int DEFAULT_SLIDE_DURATION = 300;
    public static final String DEFAULT_SLIDE_EASE = "0.25,0,0.25,1";
    public static int slideDuration = DEFAULT_SLIDE_DURATION;
    public static String slideEase = DEFAULT_SLIDE_EASE;
    public static String fadeEase = DEFAULT_FADE_EASE;
    public static int alternativeTransitionSpeed = DEFAULT_IOS_DURATION;
    public static String alternativeTransitionEase = DEFAULT_IOS_EASE;
    public static boolean material3Switches = false;
    public static boolean material3MessageBubbles = false;
    public static boolean monetBrighter = false;
    public static boolean iosSwitches = false;
    public static boolean iosListItems = false;
    public static boolean m3SectionsStyle = false;
    public static boolean materialListItemsInDialogs = false;
    public static boolean material3ChatHeaders = false;
    public static boolean chatHeadersCustomization = true;
    public static boolean materialChatElements = false;
    public static boolean materialSliders = false;
    public static boolean iosSliders = false;
    public static boolean iosBottomBar = false;
    public static boolean combinedPhotoViewer;
    public static boolean iosMediaPlayer;
    public static boolean iosPopups = false;
    public static boolean material3Popups = false;
    public static boolean chatBackIncludeMuted;
    public static boolean iosSegments;
    public static boolean chatBackShowUnread;
    public static boolean centerChatHeader = false;
    public static boolean centerTitle = false;
    public static boolean biggerAvatar = false;
    public static boolean blurredFadeView = false;
    public static int blurredFadeBlurStrength = 20;
    public static int blurredFadePixelation = 1;
    public static boolean blurredFadeDimming = false;
    public static int blurredFadeDimStrength = 50;
    public static boolean redesignedProfile = false;
    public static boolean adaptProfileColorsToAvatar = false;
    public static boolean progressiveFadeBlur = false;
    public static int progressiveFadeBlurMaxRadius = 20;
    public static int progressiveFadeBlurSamples = 11;
    public static int progressiveFadeBlurRefreshRate = 120;
    public static boolean materialActivityHeaders = false;
    public static boolean materialHeadersInDialogs = false;
    public static boolean ios27Dimming = false;
    public static boolean ios27DimmingInChat = false;
    public static boolean progressiveFadeBlurOtherActivities = false;
    public static final int AVATAR_PLACEMENT_LEFT = 0;
    public static final int AVATAR_PLACEMENT_CENTER = 1;
    public static final int AVATAR_PLACEMENT_RIGHT = 2;
    public static int avatarPlacement = AVATAR_PLACEMENT_LEFT;
    public static final int ANIMATION_STYLE_DEFAULT = 0;
    public static final int ANIMATION_STYLE_IOS = 1;
    public static final int ANIMATION_STYLE_AOSP = 2;
    public static final int ANIMATION_STYLE_AOSP_ALT = 3;
    public static final int ANIMATION_STYLE_FADE = 4;
    public static final int ANIMATION_STYLE_SLIDE = 5;
    public static final int ANIMATION_STYLE_AOSP_LEGACY = 6;
    public static final int ANIMATION_STYLE_AOSP_9 = 7;
    public static int openAnimationStyle = ANIMATION_STYLE_DEFAULT;
    public static int closeAnimationStyle = ANIMATION_STYLE_DEFAULT;
    public static int predictiveBackAnimationStyle = ANIMATION_STYLE_DEFAULT;
    public static int predictiveBackIntensity = 0;
    public static boolean predictiveBackDecelerate = false;
    public static int fadeDuration = DEFAULT_FADE_DURATION;
    public static boolean removeChatDelay = false;
    public static boolean showOnlineDotsInChat = false;
    public static final boolean OPTIMIZED_PUSH_AVAILABLE = false;
    public static boolean optimizedPushService = false;
    private static final String XRAY_DEFAULT_CHECK_URL = "https://www.gstatic.com/generate_204";

    public static boolean xrayAppProxyEnabled = false;
    public static boolean xrayVpnMode = false;
    public static int xrayAppProxyLocalPort = 10808;
    public static String xrayAppProxyConfigJson = "";
    public static String xrayAppProxyCheckUrl = XRAY_DEFAULT_CHECK_URL;

    public static final int DEFAULT_ADVANCED_GLASS_ALPHA = 100;
    public static final int DEFAULT_ADVANCED_GLASS_BLUR = 3;

    public static final int DEFAULT_BLUR_STRENGTH = 30;
    public static int blurStrength = DEFAULT_BLUR_STRENGTH;
    public static int glassBlurStrength = DEFAULT_BLUR_STRENGTH;
    public static final float DEFAULT_ADVANCED_GLASS_DISPERSION = 1.0f;
    public static final float DEFAULT_ADVANCED_GLASS_FRESNEL = 1.0f;
    public static final float DEFAULT_ADVANCED_GLASS_GLARE = 1.0f;
    public static final float DEFAULT_ADVANCED_GLASS_GLARE_ANGLE = 45f;
    public static final int DEFAULT_ADVANCED_GLASS_TINT_PERCENT = 20;
    public static final boolean DEFAULT_ADVANCED_GLASS_TINT_BLACK_WHITE = false;

    public static final int GLASS_GLARE_FULL = 0;
    public static final int GLASS_GLARE_SOLID = 1;
    public static final int GLASS_GLARE_DISABLE = 2;

    public static boolean liquidChatElements = false;
    public static boolean iosLikeInputField = false;
    public static float liquidGlassIntensity = 0.75f;
    public static int liquidGlassThickness = 11;
    public static boolean useAdvancedLiquidGlass = false;
    public static boolean ios27LiquidGlass = false;
    public static int ios27GlassBlur = 5;
    public static float ios27GlassRefraction = .7f;
    public static float ios27GlassDispersion = 0f;
    public static int ios27GlassAlpha = 0; // 0 = native spatial iOS recipe; 1..100 = manual blur opacity.
    public static int ios27GlassTintPercent = 0;
    public static boolean ios27GlassTintBlackWhite = false;
    public static int ios27GlassGlareMode = GLASS_GLARE_FULL;
    public static float ios27GlassGlare = 1f;
    public static float ios27GlassGlareAngle = 0f;
    public static float ios27GlassLightIntensity = .25f;
    private static int ios27GlassRevision;
    
    // Advanced liquid glass parameters (separate from standard)
    public static int advancedGlassAlpha = DEFAULT_ADVANCED_GLASS_ALPHA;
    public static int advancedGlassBlur = DEFAULT_ADVANCED_GLASS_BLUR;
    public static float advancedGlassDispersion = DEFAULT_ADVANCED_GLASS_DISPERSION;
    public static float advancedGlassFresnel = DEFAULT_ADVANCED_GLASS_FRESNEL;
    public static float advancedGlassGlare = DEFAULT_ADVANCED_GLASS_GLARE;
    public static float advancedGlassGlareAngle = DEFAULT_ADVANCED_GLASS_GLARE_ANGLE;
    public static int advancedGlassTintPercent = DEFAULT_ADVANCED_GLASS_TINT_PERCENT;
    public static boolean advancedGlassTintBlackWhite = DEFAULT_ADVANCED_GLASS_TINT_BLACK_WHITE;
    public static int glassGlareMode = GLASS_GLARE_FULL;

    public static boolean forceBlurLiquidGlass = false;
    public static boolean blurOverlay = false;
    public static boolean blurPopupInChat = false;
    public static int blurOverlayRadius = 10;
    public static boolean blurOverlayRefresh = true;
    public static int blurOverlayRefreshInterval = 2;
    public static int blurAnimationDuration = 500;
    public static boolean blurSmoothly = false;
    // Change only this default when the seasonal rollout ends. A saved choice always wins.
    private static final boolean DEFAULT_SNOW_IN_CHATS = true;
    public static boolean snowBackground = true;
    public static boolean snowEverywhere = false;
    public static boolean snowAccumulation = false;
    public static boolean snowMessages = true;
    public static boolean snowPhysics = false;
    public static int snowDepth = 6;
    public static int snowDensity = 100;
    public static int snowMelt = 25;
    public static boolean snowInChats = DEFAULT_SNOW_IN_CHATS;
    public static boolean floatingBottomSheets;
    public static boolean glassBottomSheets;
    public static boolean glassSheetButtons;
    public static boolean disableBlurBs = false;
    public static int blurPixelation = 0;
    public static boolean replaceDialogsWithSheet = false;
    public static boolean material3Dialogs = false;
    public static boolean keepUnreadChatsOnTop = false;
    public static boolean keepUnreadArchivedOnTop = false;
    public static boolean smoothlyMoveChats = false;
    public static boolean roundedBulletin = false;
    public static boolean nonIslandTabBars = false;
    public static boolean nonIslandGlobalSearch = false;
    public static boolean nonIslandChatElements = false;
    public static boolean hideFadeView = false;
    public static boolean disableGlassGlare = true;
    public static boolean disableScrimBlur = false;
    public static boolean material3BottomNavigationBar = false;
    public static boolean md3Folders = false;
    public static int avatarShape = 0;
    public static boolean avatarShapeInChatList = true;
    public static boolean avatarShapeInChatMessages = true;
    public static boolean rotateAvatarShape = false;
    public static int avatarShapeRotationSpeed = 60;
    public static boolean avatarShapeSquareBase = false;
    public static boolean wavyEnabled = true;
    public static boolean wavyProgressEnabled = true;
    public static boolean wavySeekbar = false;
    public static boolean holdToOpenPopup = false;
    public static boolean showMessageAbovePopup = false;
    public static float popupHoldTime = 0.5f;
    public static boolean swipeOtherBubbles = false;
    public static boolean swipeBubbleShowNames = false;
    // New swipe actions system: ordered enabled keys, primary key
    public static ArrayList<String> swipeEnabledActions = new ArrayList<>(java.util.Arrays.asList("reply"));
    public static String swipePrimaryAction = "reply";
    public static float swipeSwitchStepMul = 1.4f;

    public static ArrayList<String> customMentionUsernames = new ArrayList<>();
    public static boolean hideCustomMentionButton = false;

    public static int userMcc = 0;

    private static final SharedPreferences.OnSharedPreferenceChangeListener listener = (preferences, key) -> {
        CloudSettingsHelper.getInstance().doAutoSync();
    };
    private static boolean configLoaded;

    static {
        loadConfig(false);
    }

    public static void loadConfig(boolean force) {
        synchronized (sync) {
            if (configLoaded && !force) {
                return;
            }
            userMcc = ApplicationLoader.applicationContext.getResources().getConfiguration().mcc;

            SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
            preferIPv6 = preferences.getBoolean("preferIPv6", false);
            osuLogoSystemMusic = preferences.getBoolean("osuLogoSystemMusic", false);
            osuLogoKiaiSound = preferences.getBoolean("osuLogoKiaiSound", false);
            osuReplayVideoBackground=preferences.getBoolean("osuReplayVideoBackground",true);
            osuReplayBackgroundDim = Math.max(0,Math.min(100,preferences.getInt("osuReplayBackgroundDim",70)));
            osuReplayBackgroundParallax = Math.max(-200,Math.min(200,preferences.getInt("osuReplayBackgroundParallax",0)));
            osuReplayBackgroundBlur = Math.max(0,Math.min(100,preferences.getInt("osuReplayBackgroundBlur",0)));
            osuReplayHudOpacity=Math.max(0,Math.min(100,preferences.getInt("osuReplayHudOpacity",100)));
            osuReplayObjectOpacity=Math.max(0,Math.min(100,preferences.getInt("osuReplayObjectOpacity",100)));
            osuReplayKiaiIntensity=Math.max(0,Math.min(200,preferences.getInt("osuReplayKiaiIntensity",100)));
            osuReplaySkin = preferences.getString("osuReplaySkin", zxc.iconic.xenon.osu.OsuSkinStore.ARGON_PRO);
            osuKeepHitsoundsPlaying = preferences.getBoolean("osuKeepHitsoundsPlaying", false);
            osuHitsoundVolume = Math.max(0, Math.min(100, preferences.getInt("osuHitsoundVolume", 60)));
            osuMapMusicVolume = Math.max(0, Math.min(100, preferences.getInt("osuMapMusicVolume", 100)));
            ignoreBlocked = preferences.getBoolean("ignoreBlocked2", false);
            tabletMode = preferences.getInt("tabletMode", TABLET_AUTO);
            nameOrder = preferences.getInt("nameOrder", 1);
            showAddToSavedMessages = preferences.getBoolean("showAddToSavedMessages", true);
            showAddToSavedMessagesInGroups = preferences.getBoolean("showAddToSavedMessagesInGroups", false);
            showSetReminder = preferences.getBoolean("showSetReminder", false);
            showReport = preferences.getBoolean("showReport", false);
            showPrPr = preferences.getBoolean("showPrPr", false);
            showDeleteDownloadedFile = preferences.getBoolean("showDeleteDownloadedFile", false);
            showMessageDetails = preferences.getBoolean("showMessageDetails", false);
            showTranslate = preferences.getBoolean("showTranslate", true);
            showRepeat = preferences.getBoolean("showRepeat", true);
            stickerSize = preferences.getFloat("stickerSize", 14.0f);
            translationProvider = preferences.getString("translationProvider2", Translator.PROVIDER_GOOGLE);
            openArchiveOnPull = preferences.getBoolean("openArchiveOnPull", false);
            hideKeyboardOnChatScroll = preferences.getBoolean("hideKeyboardOnChatScroll", false);
            useSystemEmoji = preferences.getBoolean("useSystemEmoji", false);
            hideAllTab = preferences.getBoolean("hideAllTab", false);
            tabsTitleType = preferences.getInt("tabsTitleType2", TITLE_TYPE_MIX);
            confirmAVMessage = preferences.getBoolean("confirmAVMessage", false);
            askBeforeCall = preferences.getBoolean("askBeforeCall", true);
            forceBlurLiquidGlass = preferences.getBoolean("forceBlurLiquidGlass", false);
            blurOverlay = preferences.getBoolean("blurOverlay", false);
            blurPopupInChat = preferences.getBoolean("blurPopupInChat", false);
            blurOverlayRadius = preferences.getInt("blurOverlayRadius", 10);
            blurOverlayRefresh = preferences.getBoolean("blurOverlayRefresh", true);
            blurOverlayRefreshInterval = preferences.getInt("blurOverlayRefreshInterval", 2);
            blurAnimationDuration = preferences.getInt("blurAnimationDuration", 500);
            blurSmoothly = preferences.getBoolean("blurSmoothly", false);
            snowBackground = preferences.getBoolean("snowBackground", true);
            snowEverywhere = preferences.getBoolean("snowEverywhere", false);
            snowAccumulation = preferences.getBoolean("snowAccumulation", false);
            snowMessages = preferences.getBoolean("snowMessages", true);
            snowPhysics = preferences.getBoolean("snowPhysics", false);
            snowDepth = preferences.getInt("snowDepth", 6);
            snowDensity = preferences.getInt("snowDensity", 100);
            snowMelt = preferences.getInt("snowMelt", 25);
            snowInChats = preferences.getBoolean("snowInChats", DEFAULT_SNOW_IN_CHATS);
            floatingBottomSheets = preferences.getBoolean("floatingBottomSheets", false);
            glassBottomSheets = preferences.getBoolean("glassBottomSheets", false);
            glassSheetButtons = preferences.getBoolean("glassSheetButtons", false);
            disableBlurBs = preferences.getBoolean("disableBlurBs", false);
            blurPixelation = preferences.getInt("blurPixelation", 0);
            replaceDialogsWithSheet = preferences.getBoolean("replaceDialogsWithSheet", false);
            material3Dialogs = preferences.getBoolean("material3Dialogs", false);
            keepUnreadChatsOnTop = preferences.getBoolean("keepUnreadChatsOnTop", false);
            keepUnreadArchivedOnTop = preferences.getBoolean("keepUnreadArchivedOnTop", false);
            smoothlyMoveChats = preferences.getBoolean("smoothlyMoveChats", false);
            disableNumberRounding = preferences.getBoolean("disableNumberRounding", false);
            disableAppBarShadow = preferences.getBoolean("disableAppBarShadow", false);
            hideRecordButton = preferences.getBoolean("hideRecordButton", false);
            slowModeMessageQueue = preferences.getBoolean("slowModeMessageQueue", false);
            mediaPreview = preferences.getBoolean("mediaPreview", true);
            idType = preferences.getInt("idType", ID_TYPE_API);
            autoPauseVideo = preferences.getBoolean("autoPauseVideo", true);
            disableProximityEvents = preferences.getBoolean("disableProximityEvents", false);
            useCamera2Api = preferences.getBoolean("useCamera2Api", false);
            voiceEnhancements = preferences.getBoolean("voiceEnhancements", false);
            disableInstantCamera = preferences.getBoolean("disableInstantCamera", false);
            hideCameraInMediaPicker = preferences.getBoolean("hideCameraInMediaPicker", false);
            experimentalMediaPicker = preferences.getBoolean("experimentalMediaPicker", false);
            installBetaVersions = preferences.getBoolean("installBetaVersions", false);
            tryToOpenAllLinksInIV = preferences.getBoolean("tryToOpenAllLinksInIV", false);
            formatTimeWithSeconds = preferences.getBoolean("formatTimeWithSeconds", false);
            accentAsNotificationColor = preferences.getBoolean("accentAsNotificationColor", false);
            silenceNonContacts = preferences.getBoolean("silenceNonContacts", false);
            showNoQuoteForward = preferences.getBoolean("showNoQuoteForward", false);
            translationTarget = preferences.getString("translationTarget", "app");
            maxRecentStickers = preferences.getInt("maxRecentStickers", 20);
            disableJumpToNextChannel = preferences.getBoolean("disableJumpToNextChannel", false);
            autoDownloadUpdate = preferences.getBoolean("autoDownloadUpdate", false);
            autoCheckUpdate = preferences.getBoolean("autoCheckUpdate", true);
            disableGreetingSticker = preferences.getBoolean("disableGreetingSticker", false);
            autoTranslate = preferences.getBoolean("autoTranslate", true);
            disableVoiceMessageAutoPlay = preferences.getBoolean("disableVoiceMessageAutoPlay", false);
            unmuteVideosWithVolumeButtons = preferences.getBoolean("unmuteVideosWithVolumeButtons", true);
            transType = preferences.getInt("transType", TRANS_TYPE_NEKO);
            showCopyPhoto = preferences.getBoolean("showCopyPhoto", false);
            doubleTapInAction = preferences.getInt("doubleTapAction", DOUBLE_TAP_ACTION_REACTION);
            doubleTapOutAction = preferences.getInt("doubleTapOutAction", doubleTapInAction);
            restrictedLanguages = preferences.getStringSet("restrictedLanguages", null);
            disableMarkdownByDefault = preferences.getBoolean("disableMarkdownByDefault", false);
            localCustomEmoji = preferences.getBoolean("localCustomEmoji", false);
            mapDriftingFix = preferences.getBoolean("mapDriftingFix", userMcc == 460);
            miniSenderAvatar = preferences.getBoolean("miniSenderAvatar", false);
            hideBottomNavigationBar = preferences.getBoolean("hideBottomNavigationBar", false);
            showRPCError = preferences.getBoolean("showRPCError", false);
            enableSaveDeletedMessages = preferences.getBoolean("enableSaveDeletedMessages", false);
            hideTimeOnSticker = preferences.getBoolean("hideTimeOnSticker", false);
            showOriginal = preferences.getBoolean("showOriginal", true);
            newMarkdownParser = preferences.getBoolean("newMarkdownParser", true);
            markdownParseLinks = preferences.getBoolean("markdownParseLinks", true);
            downloadSpeedBoost = preferences.getInt("downloadSpeedBoost2", BOOST_NONE);
            showQrCode = preferences.getBoolean("showQrCode", false);
            showOpenIn = preferences.getBoolean("showOpenIn", false);
            hideStories = preferences.getBoolean("hideStories", false);
            hideNewsForYou = preferences.getBoolean("hideNewsForYou", true);
            hideNewsFromNav = preferences.getBoolean("hideNewsFromNav", false);
            quickForward = preferences.getBoolean("quickForward", false);
            reducedColors = preferences.getBoolean("reducedColors", false);
            ignoreContentRestriction = preferences.getBoolean("ignoreContentRestriction", false);
            externalTranslationProvider = preferences.getString("externalTranslationProvider", "");
            TranslatorApps.loadTranslatorAppsAsync();
            showTimeHint = preferences.getBoolean("showTimeHint", false);
            transcribeProvider = preferences.getInt("transcribeProvider", TRANSCRIBE_PREMIUM);
            cfAccountID = preferences.getString("cfAccountID", "");
            cfApiToken = preferences.getString("cfApiToken", "");
            if (transcribeProvider == 3) {
                transcribeProvider = TRANSCRIBE_PREMIUM;
            }
            preferOriginalQuality = preferences.getBoolean("preferOriginalQuality", false);
            forceHttpStreaming = preferences.getBoolean("forceHttpStreaming", false);
            forceFontWeightFallback = preferences.getBoolean("forceFontWeightFallback", false);
            minimizedStickerCreator = preferences.getBoolean("minimizedStickerCreator", false);
            hideChannelBottomButtons = preferences.getBoolean("hideChannelBottomButtons", false);
            keepFormatting = preferences.getBoolean("keepFormatting", true);
            predictiveBackAnimation = preferences.getBoolean("predictiveBackAnimation", false);
            bottomFilterTabs = preferences.getBoolean("bottomFilterTabs", false);
            strokeOnViews = preferences.getBoolean("strokeOnViews", true);
            if (preferences.contains("disableGooeyAvatarAnimation")) {
                // migrated: the old inverted key
                gooeyAvatarAnimation = !preferences.getBoolean("disableGooeyAvatarAnimation", false);
                preferences.edit().remove("disableGooeyAvatarAnimation")
                        .putBoolean("gooeyAvatarAnimation", gooeyAvatarAnimation).apply();
            } else {
                gooeyAvatarAnimation = preferences.getBoolean("gooeyAvatarAnimation", true);
            }
            gooeyAvatarOffset = preferences.getInt("gooeyAvatarOffset", 0);
            showMainTabs = preferences.getBoolean("showMainTabs", true);
            showMainTabsTitle = preferences.getBoolean("showMainTabsTitle", true);
            dynamicTabSize = preferences.getBoolean("dynamicTabSize", false);
            telegaDetectorEnabled = preferences.getBoolean("telegaDetectorEnabled", false);
            disableTypingIndicator = preferences.getBoolean("disableTypingIndicator", false);
            ghostModeEnabled = preferences.getBoolean("ghostModeEnabled", false);
            bypassBlocking = BYPASS_BLOCKING_AVAILABLE && preferences.getBoolean("bypassBlocking", false);
            if (!BYPASS_BLOCKING_AVAILABLE && preferences.contains("bypassBlocking")) {
                preferences.edit().remove("bypassBlocking").apply();
            }
            pluginsEnabled = preferences.getBoolean("pluginsEnabled", false);
            pluginGodMode = preferences.getBoolean("pluginGodMode", false);
            pluginAutoSafeMode = preferences.getBoolean("pluginAutoSafeMode", true);
            disableOpeningFailureBottomsheet = preferences.getBoolean("disableOpeningFailureBottomsheet", true);
            hidePhoneNumber = preferences.getBoolean("hidePhoneNumber", false);
            xrayAppProxyEnabled = preferences.getBoolean("xrayAppProxyEnabled", false);
            xrayVpnMode = preferences.getBoolean("xrayVpnMode", false);
            xrayAppProxyLocalPort = preferences.getInt("xrayAppProxyLocalPort", 10808);
            xrayAppProxyConfigJson = preferences.getString("xrayAppProxyConfigJson", "");
            xrayAppProxyCheckUrl = normalizeXrayCheckUrl(preferences.getString("xrayAppProxyCheckUrl", XRAY_DEFAULT_CHECK_URL));
            liquidChatElements = preferences.getBoolean("liquidChatElements", false);
            iosLikeInputField = preferences.getBoolean("iosLikeInputField", false);
            liquidGlassIntensity = preferences.getFloat("liquidGlassIntensity", 0.75f);
            liquidGlassThickness = preferences.getInt("liquidGlassThickness", 11);
            useAdvancedLiquidGlass = preferences.getBoolean("useAdvancedLiquidGlass", false);
            ios27LiquidGlass = preferences.getBoolean("ios27LiquidGlass", false);
            if (preferences.getInt("ios27GlasmioRecipeVersion", 0) < 1) {
                // Replace the previous fitted recipe once; subsequent custom settings persist.
                preferences.edit().putInt("ios27GlasmioRecipeVersion", 1)
                        .putInt("ios27GlassBlur", 5).putFloat("ios27GlassRefraction", .7f)
                        .putFloat("ios27GlassDispersion", 0f).putInt("ios27GlassAlpha", 0)
                        .putInt("ios27GlassTintPercent", 0).putBoolean("ios27GlassTintBlackWhite", false)
                        .putInt("ios27GlassGlareMode", GLASS_GLARE_FULL).putFloat("ios27GlassGlare", 1f)
                        .putFloat("ios27GlassGlareAngle", 0f).putFloat("ios27GlassLightIntensity", .25f).apply();
            }
            if (preferences.getInt("ios27NativeBlurCalibrationVersion", 0) < 1) {
                android.content.SharedPreferences.Editor calibration = preferences.edit()
                        .putInt("ios27NativeBlurCalibrationVersion", 1);
                if (preferences.getInt("ios27GlassBlurScaleVersion", 0) >= 1
                        && preferences.getInt("ios27GlassBlur", 5) == 20) calibration.putInt("ios27GlassBlur", 5);
                calibration.apply();
            }
            ios27GlassBlur = Math.max(0, Math.min(40, preferences.getInt("ios27GlassBlur", 5)));
            ios27GlassRefraction = Math.max(0f, Math.min(2f, preferences.getFloat("ios27GlassRefraction", .7f)));
            ios27GlassDispersion = Math.max(0f, Math.min(1f, preferences.getFloat("ios27GlassDispersion", 0f)));
            ios27GlassAlpha = Math.max(0, Math.min(100, preferences.getInt("ios27GlassAlpha", 0)));
            ios27GlassTintPercent = Math.max(0, Math.min(100, preferences.getInt("ios27GlassTintPercent", 0)));
            ios27GlassTintBlackWhite = preferences.getBoolean("ios27GlassTintBlackWhite", false);
            ios27GlassGlareMode = Math.max(0, Math.min(2, preferences.getInt("ios27GlassGlareMode", GLASS_GLARE_FULL)));
            ios27GlassGlare = Math.max(.1f, Math.min(2f, preferences.getFloat("ios27GlassGlare", 1f)));
            ios27GlassGlareAngle = Math.max(0f, Math.min(360f, preferences.getFloat("ios27GlassGlareAngle", 0f)));
            ios27GlassLightIntensity = Math.max(0f, Math.min(1f, preferences.getFloat("ios27GlassLightIntensity", .25f)));
            advancedGlassAlpha = preferences.getInt("advancedGlassAlpha", DEFAULT_ADVANCED_GLASS_ALPHA);
            advancedGlassBlur = preferences.getInt("advancedGlassBlur", DEFAULT_ADVANCED_GLASS_BLUR);
            blurStrength = preferences.getInt("blurStrength", DEFAULT_BLUR_STRENGTH);
            // Preserve the old appearance on upgrade, then store the two controls independently.
            glassBlurStrength = Math.max(0, Math.min(100, preferences.getInt("glassBlurStrength", blurStrength)));
            if (!preferences.contains("glassBlurStrength")) preferences.edit().putInt("glassBlurStrength", glassBlurStrength).apply();
            advancedGlassDispersion = preferences.getFloat("advancedGlassDispersion", DEFAULT_ADVANCED_GLASS_DISPERSION);
            advancedGlassFresnel = preferences.getFloat("advancedGlassFresnel", DEFAULT_ADVANCED_GLASS_FRESNEL);
            advancedGlassGlare = preferences.getFloat("advancedGlassGlare", DEFAULT_ADVANCED_GLASS_GLARE);
            advancedGlassGlareAngle = preferences.getFloat("advancedGlassGlareAngle", DEFAULT_ADVANCED_GLASS_GLARE_ANGLE);
            advancedGlassTintPercent = preferences.getInt("advancedGlassTintPercent", DEFAULT_ADVANCED_GLASS_TINT_PERCENT);
            advancedGlassTintBlackWhite = preferences.getBoolean("advancedGlassTintBlackWhite", DEFAULT_ADVANCED_GLASS_TINT_BLACK_WHITE);
            cameraInVideoMessages = preferences.getInt("cameraInVideoMessages", CAMERA_LAST);
            textSpoilerMode = preferences.getInt("textSpoilerMode", TEXT_SPOILER_DEFAULT);
            mediaSpoilerMode = preferences.getInt("mediaSpoilerMode", MEDIA_SPOILER_TELEGRAM);
            spoilerExtendToLineEnd = preferences.getBoolean("spoilerExtendToLineEnd", false);
            removeAds = preferences.getBoolean("removeAds", false);
            textAnimationEnabled = preferences.getBoolean("textAnimationEnabled", false);
            textAnimCursorSpeed = preferences.getInt("textAnimCursorSpeed", DEFAULT_TEXT_ANIM_CURSOR_SPEED);
            textAnimFadeDuration = preferences.getInt("textAnimFadeDuration", DEFAULT_TEXT_ANIM_FADE_DURATION);
            textAnimBlurStrength = preferences.getInt("textAnimBlurStrength", DEFAULT_TEXT_ANIM_BLUR_STRENGTH);
            textAnimBlurDuration = preferences.getInt("textAnimBlurDuration", DEFAULT_TEXT_ANIM_BLUR_DURATION);
            textRemovalAnimation.load(preferences);
            alternativeTransitionSpeed = preferences.getInt("alternativeTransitionSpeed", DEFAULT_IOS_DURATION);
            alternativeTransitionEase = preferences.getString("alternativeTransitionEase", DEFAULT_IOS_EASE);
            iosSwitches = preferences.getBoolean("iosSwitches", false);
            material3Switches = preferences.getBoolean("material3Switches", false) && !iosSwitches;
            material3MessageBubbles = preferences.getBoolean("material3MessageBubbles", false);
            monetBrighter = preferences.getBoolean("monetBrighter", preferences.getBoolean("monetVibrant", false));
            iosListItems = preferences.getBoolean("iosListItems", false);
            materialListItemsInDialogs = preferences.getBoolean("materialListItemsInDialogs", false);
            m3SectionsStyle = preferences.getBoolean("m3SectionsStyle", false) && !iosListItems;
            material3ChatHeaders = preferences.getBoolean("material3ChatHeaders", false);
            chatHeadersCustomization = preferences.getBoolean("chatHeadersCustomization", true);
            materialChatElements = preferences.getBoolean("materialChatElements", false);
            iosSliders = preferences.getBoolean("iosSliders", false);
            materialSliders = preferences.getBoolean("materialSliders", false) && !iosSliders;
            chatBackIncludeMuted = preferences.getBoolean("chatBackIncludeMuted", false);
            iosSegments = preferences.getBoolean("iosSegments", false);
            chatBackShowUnread = preferences.getBoolean("chatBackShowUnread", true);
            centerChatHeader = preferences.getBoolean("centerChatHeader", false);
            centerTitle = preferences.getBoolean("centerTitle", false);
            avatarPlacement = preferences.getInt("avatarPlacement", AVATAR_PLACEMENT_LEFT);
            biggerAvatar = preferences.getBoolean("biggerAvatar", false);
            blurredFadeView = preferences.getBoolean("blurredFadeView", false);
            blurredFadeBlurStrength = preferences.getInt("blurredFadeBlurStrength", 20);
            blurredFadePixelation = preferences.getInt("blurredFadePixelation", 1);
            blurredFadeDimming = preferences.getBoolean("blurredFadeDimming", false);
            blurredFadeDimStrength = preferences.getInt("blurredFadeDimStrength", 50);
            redesignedProfile = preferences.getBoolean("redesignedProfile", false);
            adaptProfileColorsToAvatar = preferences.getBoolean("adaptProfileColorsToAvatar", false);
            progressiveFadeBlur = preferences.getBoolean("progressiveFadeBlur", false);
            progressiveFadeBlurMaxRadius = preferences.getInt("progressiveFadeBlurMaxRadius", 20);
            progressiveFadeBlurSamples = preferences.getInt("progressiveFadeBlurSamples", 11);
            progressiveFadeBlurRefreshRate = preferences.getInt("progressiveFadeBlurRefreshRate", 120);
            materialActivityHeaders = preferences.getBoolean("materialActivityHeaders", false);
            materialHeadersInDialogs = preferences.getBoolean("materialHeadersInDialogs", false);
            ios27Dimming = preferences.getBoolean("ios27Dimming", false);
            ios27DimmingInChat = preferences.getBoolean("ios27DimmingInChat", false);
            progressiveFadeBlurOtherActivities = preferences.getBoolean("progressiveFadeBlurOtherActivities", false);
            openAnimationStyle = preferences.getInt("openAnimationStyle", ANIMATION_STYLE_DEFAULT);
            closeAnimationStyle = preferences.getInt("closeAnimationStyle", ANIMATION_STYLE_DEFAULT);
            predictiveBackAnimationStyle = preferences.getInt("predictiveBackAnimationStyle", ANIMATION_STYLE_DEFAULT);
            predictiveBackIntensity = preferences.getInt("predictiveBackIntensity", 0);
            predictiveBackDecelerate = preferences.getBoolean("predictiveBackDecelerate", false);
            slideDuration = preferences.getInt("slideDuration", DEFAULT_SLIDE_DURATION);
            slideEase = preferences.getString("slideEase", DEFAULT_SLIDE_EASE);
            fadeEase = preferences.getString("fadeEase", DEFAULT_FADE_EASE);
            fadeDuration = preferences.getInt("fadeDuration", DEFAULT_FADE_DURATION);
            predictiveBackAnimation = predictiveBackIntensity > 0;
            removeChatDelay = preferences.getBoolean("removeChatDelay", false);
            showOnlineDotsInChat = preferences.getBoolean("showOnlineDotsInChat", false);
            optimizedPushService = OPTIMIZED_PUSH_AVAILABLE && preferences.getBoolean("optimizedPushService", false);
            if (!OPTIMIZED_PUSH_AVAILABLE && preferences.contains("optimizedPushService")) {
                preferences.edit().remove("optimizedPushService").apply();
            }
            roundedBulletin = preferences.getBoolean("roundedBulletin", false);
            nonIslandTabBars = preferences.getBoolean("nonIslandTabBars", false);
            nonIslandGlobalSearch = preferences.getBoolean("nonIslandGlobalSearch", false);
            nonIslandChatElements = preferences.getBoolean("nonIslandChatElements", false);
            if (materialChatElements) {
                nonIslandChatElements = false;
                iosLikeInputField = false;
                chatHeadersCustomization = false;
            } else if (nonIslandChatElements) {
                chatHeadersCustomization = false;
            }
            hideFadeView = preferences.getBoolean("hideFadeView", false);
            disableGlassGlare = preferences.getBoolean("disableGlassGlare", true);
            // The Telegram stroke glare is always disabled in favor of the shader glare.
            disableGlassGlare = true;
            if (preferences.contains("glassGlareMode")) {
                glassGlareMode = preferences.getInt("glassGlareMode", GLASS_GLARE_FULL);
            } else {
                // The shader glare is the only glare and is on by default.
                glassGlareMode = GLASS_GLARE_FULL;
            }
            disableScrimBlur = preferences.getBoolean("disableScrimBlur", false);
            iosBottomBar = preferences.getBoolean("iosBottomBar", false);
            combinedPhotoViewer = preferences.getBoolean("combinedPhotoViewer", false);
            iosMediaPlayer = preferences.getBoolean("iosMediaPlayer", false);
            iosPopups = preferences.getBoolean("iosPopups", false);
            material3Popups = preferences.getBoolean("material3Popups", false) && !iosPopups;
            material3BottomNavigationBar = preferences.getBoolean("material3BottomNavigationBar", false) && !iosBottomBar;
            md3Folders = preferences.getBoolean("md3Folders", false);
            avatarShape = preferences.getInt("avatarShape", 0);
            avatarShapeInChatList = preferences.getBoolean("avatarShapeInChatList", true);
            avatarShapeInChatMessages = preferences.getBoolean("avatarShapeInChatMessages", true);
            rotateAvatarShape = preferences.getBoolean("rotateAvatarShape", false);
            avatarShapeRotationSpeed = preferences.getInt("avatarShapeRotationSpeed", 60);
            avatarShapeSquareBase = preferences.getBoolean("avatarShapeSquareBase", false);
            wavyEnabled = preferences.getBoolean("wavyEnabled", true);
            wavyProgressEnabled = preferences.getBoolean("wavyProgressEnabled", true);
            wavySeekbar = preferences.getBoolean("wavySeekbar", false);
            holdToOpenPopup = preferences.getBoolean("holdToOpenPopup", false);
            showMessageAbovePopup = preferences.getBoolean("showMessageAbovePopup", false);
            popupHoldTime = preferences.getFloat("popupHoldTime", 0.5f);
            swipeOtherBubbles = preferences.getBoolean("swipeOtherBubbles", false);
            swipeBubbleShowNames = preferences.getBoolean("swipeBubbleShowNames", false);
            String swipeEnabledRaw = preferences.getString("swipeEnabledActions", "reply");
            swipeEnabledActions.clear();
            if (!TextUtils.isEmpty(swipeEnabledRaw)) {
                for (String s : swipeEnabledRaw.split(",")) {
                    String t = s.trim();
                    if (!TextUtils.isEmpty(t)) swipeEnabledActions.add(t);
                }
            }
            if (swipeEnabledActions.isEmpty()) swipeEnabledActions.add("reply");
            swipePrimaryAction = preferences.getString("swipePrimaryAction", "reply");
            if (TextUtils.isEmpty(swipePrimaryAction)) swipePrimaryAction = "reply";
            if (!swipeEnabledActions.contains(swipePrimaryAction)) swipePrimaryAction = swipeEnabledActions.get(0);
            swipeSwitchStepMul = Math.max(1f, Math.min(3f, preferences.getFloat("swipeSwitchStepMul", 1.4f)));
            String customMentionRaw = preferences.getString("customMentionUsernames", "");
            customMentionUsernames.clear();
            if (!TextUtils.isEmpty(customMentionRaw)) {
                for (String s : customMentionRaw.split(",")) {
                    String t = s.trim().replace("@", "");
                    if (!TextUtils.isEmpty(t)) {
                        customMentionUsernames.add(t);
                    }
                }
            }
            hideCustomMentionButton = preferences.getBoolean("hideCustomMentionButton", false);

            LensHelper.checkLensSupportAsync();
            preferences.registerOnSharedPreferenceChangeListener(listener);

            if (!configLoaded) {
                configLoaded = true;
            }
        }
    }

    private static Gson gson;

    private static Map<String, Object> textAnimationConfigDefaults() {
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("textAnimationEnabled", false);
        defaults.put("textAnimCursorSpeed", DEFAULT_TEXT_ANIM_CURSOR_SPEED);
        defaults.put("textAnimFadeDuration", DEFAULT_TEXT_ANIM_FADE_DURATION);
        defaults.put("textAnimBlurStrength", DEFAULT_TEXT_ANIM_BLUR_STRENGTH);
        defaults.put("textAnimBlurDuration", DEFAULT_TEXT_ANIM_BLUR_DURATION);
        TextRemovalAnimationSettings.addConfigDefaults(defaults);
        return defaults;
    }

    public static String exportConfigs() {
        if (gson == null) {
            gson = new GsonBuilder()
                    .setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE)
                    .create();
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        Map<String, Object> config = textAnimationConfigDefaults();
        config.putAll(preferences.getAll());
        return gson.toJson(config);
    }

    public static void importConfigs(String config) {
        if (gson == null) {
            gson = new GsonBuilder()
                    .setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE)
                    .create();
        }
        //noinspection unchecked
        Map<String, Object> map = gson.fromJson(config, Map.class);
        if (map == null) throw new IllegalArgumentException("Missing configuration");
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        Map<String, ?> previous = preferences.getAll();
        // Older backups may predate some text animation settings.
        for (String key : textAnimationConfigDefaults().keySet()) {
            if (!map.containsKey(key) && previous.containsKey(key)) {
                map.put(key, previous.get(key));
            }
        }
        preferences.unregisterOnSharedPreferenceChangeListener(listener);
        var editor = preferences.edit();
        editor.clear();
        map.forEach((BiConsumer<String, Object>) (s, o) -> {
            try {
                if (o instanceof Integer) {
                    editor.putInt(s, (Integer) o);
                } else if (o instanceof String) {
                    editor.putString(s, (String) o);
                } else if (o instanceof Boolean) {
                    editor.putBoolean(s, (Boolean) o);
                } else if (o instanceof Long) {
                    if ("stickerSize".equals(s)) {
                        editor.putFloat(s, ((Long) o).floatValue());
                    } else {
                        editor.putInt(s, ((Long) o).intValue());
                    }
                } else if (o instanceof Float) {
                    editor.putFloat(s, (Float) o);
                } else if (o instanceof Double) {
                    editor.putFloat(s, ((Double) o).floatValue());
                } else if (o instanceof ArrayList) {
                    //noinspection unchecked
                    editor.putStringSet(s, new HashSet<>((ArrayList<String>) o));
                } else {
                    FileLog.e("error putting " + s + " " + o.getClass().getName());
                }
            } catch (Exception e) {
                FileLog.e("error putting " + s, e);
            }
        });
        editor.apply();
        loadConfig(true);
        zxc.iconic.xenon.triangles.TriangleSettings.reloadFromConfig();
    }

    public static void setCameraInVideoMessages(int camera) {
        cameraInVideoMessages = camera;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("cameraInVideoMessages", cameraInVideoMessages);
        editor.apply();
    }

    public static void setTextSpoilerMode(int mode) {
        textSpoilerMode = mode;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textSpoilerMode", textSpoilerMode);
        editor.apply();
    }

    public static void setMediaSpoilerMode(int mode) {
        mediaSpoilerMode = mode;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("mediaSpoilerMode", mediaSpoilerMode);
        editor.apply();
    }

    public static void toggleSpoilerExtendToLineEnd() {
        spoilerExtendToLineEnd = !spoilerExtendToLineEnd;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("spoilerExtendToLineEnd", spoilerExtendToLineEnd);
        editor.apply();
    }

    public static void setTranscribeProvider(int provider) {
        transcribeProvider = provider;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("transcribeProvider", transcribeProvider);
        editor.apply();
    }

    public static void setCfAccountID(String accountID) {
        cfAccountID = accountID;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("cfAccountID", cfAccountID);
        editor.apply();
    }

    public static void setCfApiToken(String apiToken) {
        cfApiToken = apiToken;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("cfApiToken", cfApiToken);
        editor.apply();
    }

    public static void setExternalTranslationProvider(String provider) {
        externalTranslationProvider = provider;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("externalTranslationProvider", externalTranslationProvider);
        editor.apply();
    }

    public static void setNewMarkdownParser(boolean newParser) {
        newMarkdownParser = newParser;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("newMarkdownParser", newMarkdownParser);
        editor.apply();
    }

    public static void saveRestrictedLanguages(Set<String> languages) {
        restrictedLanguages = languages;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putStringSet("restrictedLanguages", languages);
        editor.apply();
    }

    public static void setDoubleTapInAction(int action) {
        doubleTapInAction = action;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("doubleTapAction", doubleTapInAction);
        editor.apply();
    }

    public static void setDoubleTapOutAction(int action) {
        doubleTapOutAction = action;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("doubleTapOutAction", doubleTapOutAction);
        editor.apply();
    }

    public static void setTransType(int type) {
        transType = type;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("transType", transType);
        editor.apply();
    }

    public static void setDownloadSpeedBoost(int boost) {
        downloadSpeedBoost = boost;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("downloadSpeedBoost2", boost);
        editor.apply();
    }

    public static void setBottomFilterTabs(boolean bottom) {
        bottomFilterTabs = bottom;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("bottomFilterTabs", bottomFilterTabs);
        editor.apply();
    }

    public static void toggleRedesignedProfile() {
        redesignedProfile = !redesignedProfile;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("redesignedProfile", redesignedProfile).apply();
    }

    public static void toggleAdaptProfileColorsToAvatar() {
        adaptProfileColorsToAvatar = !adaptProfileColorsToAvatar;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("adaptProfileColorsToAvatar", adaptProfileColorsToAvatar).apply();
    }

    public static void toggleGooeyAvatarAnimation() {
        gooeyAvatarAnimation = !gooeyAvatarAnimation;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("gooeyAvatarAnimation", gooeyAvatarAnimation);
        editor.apply();
    }

    public static void toggleMapDriftingFix() {
        mapDriftingFix = !mapDriftingFix;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("mapDriftingFix", mapDriftingFix);
        editor.apply();
    }

    public static void setGooeyAvatarOffset(int value) {
        gooeyAvatarOffset = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("gooeyAvatarOffset", gooeyAvatarOffset);
        editor.apply();
    }

    public static void setAlternativeTransitionSpeed(int value) {
        alternativeTransitionSpeed = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("alternativeTransitionSpeed", alternativeTransitionSpeed);
        editor.apply();
    }

    public static void setAlternativeTransitionEase(String value) {
        alternativeTransitionEase = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("alternativeTransitionEase", alternativeTransitionEase);
        editor.apply();
    }

    public static void setSlideDuration(int value) {
        slideDuration = value;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putInt("slideDuration", value).apply();
    }

    public static void setSlideEase(String value) {
        slideEase = value;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putString("slideEase", value).apply();
    }

    public static void setFadeEase(String value) {
        fadeEase = value;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putString("fadeEase", value).apply();
    }

    public static void setFadeDuration(int value) {
        fadeDuration = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("fadeDuration", fadeDuration);
        editor.apply();
    }

    public static void setMonetBrighter(boolean enabled) {
        monetBrighter = enabled;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("monetBrighter", enabled).apply();
    }

    public static void toggleMaterial3MessageBubbles() {
        material3MessageBubbles = !material3MessageBubbles;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("material3MessageBubbles", material3MessageBubbles).apply();
    }

    public static void toggleMaterial3Switches() {
        material3Switches = !material3Switches;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        if (material3Switches) iosSwitches = false;
        editor.putBoolean("material3Switches", material3Switches);
        editor.putBoolean("iosSwitches", iosSwitches);
        editor.apply();
    }

    public static void toggleIosSwitches() {
        iosSwitches = !iosSwitches;
        if (iosSwitches) material3Switches = false;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("iosSwitches", iosSwitches)
                .putBoolean("material3Switches", material3Switches).apply();
    }

    public static void toggleM3SectionsStyle() {
        m3SectionsStyle = !m3SectionsStyle;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        if (m3SectionsStyle) iosListItems = false;
        editor.putBoolean("iosListItems", iosListItems);
        editor.putBoolean("m3SectionsStyle", m3SectionsStyle);
        editor.apply();
    }

    public static void toggleIosListItems() {
        iosListItems = !iosListItems;
        if (iosListItems) m3SectionsStyle = false;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("iosListItems", iosListItems)
                .putBoolean("m3SectionsStyle", m3SectionsStyle).apply();
    }

    public static void toggleMaterial3ChatHeaders() {
        material3ChatHeaders = !material3ChatHeaders;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("material3ChatHeaders", material3ChatHeaders);
        editor.apply();
    }

    public static void toggleMaterialSliders() {
        materialSliders = !materialSliders;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        if (materialSliders) iosSliders = false;
        editor.putBoolean("iosSliders", iosSliders);
        editor.putBoolean("materialSliders", materialSliders);
        editor.apply();
    }

    public static void toggleIosSliders() {
        iosSliders = !iosSliders;
        if (iosSliders) materialSliders = false;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("iosSliders", iosSliders)
                .putBoolean("materialSliders", materialSliders).apply();
    }

    public static void toggleMaterial3Popups() {
        material3Popups = !material3Popups;
        if (material3Popups) iosPopups = false;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("material3Popups", material3Popups).putBoolean("iosPopups", iosPopups).apply();
    }

    public static void toggleCombinedPhotoViewer() {
        combinedPhotoViewer = !combinedPhotoViewer;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("combinedPhotoViewer", combinedPhotoViewer).apply();
    }

    public static void toggleIosMediaPlayer() {
        iosMediaPlayer = !iosMediaPlayer;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("iosMediaPlayer", iosMediaPlayer).apply();
    }

    public static void toggleIosPopups() {
        iosPopups = !iosPopups;
        if (iosPopups) material3Popups = false;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("iosPopups", iosPopups).putBoolean("material3Popups", material3Popups).apply();
    }

    public static void toggleChatBackIncludeMuted() {
        chatBackIncludeMuted = !chatBackIncludeMuted;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("chatBackIncludeMuted", chatBackIncludeMuted).apply();
    }

    public static void toggleChatBackShowUnread() {
        chatBackShowUnread = !chatBackShowUnread;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("chatBackShowUnread", chatBackShowUnread).apply();
    }

    public static void toggleCenterChatHeader() {
        centerChatHeader = !centerChatHeader;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("centerChatHeader", centerChatHeader);
        editor.apply();
    }

    public static void toggleCenterTitle() {
        centerTitle = !centerTitle;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("centerTitle", centerTitle);
        editor.apply();
    }

    public static void toggleBiggerAvatar() {
        biggerAvatar = !biggerAvatar;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("biggerAvatar", biggerAvatar);
        editor.apply();
    }

    public static void toggleBlurredFadeView() {
        blurredFadeView = !blurredFadeView;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("blurredFadeView", blurredFadeView);
        editor.apply();
    }

    public static void setBlurredFadeBlurStrength(int value) {
        blurredFadeBlurStrength = Math.max(0, Math.min(40, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurredFadeBlurStrength", blurredFadeBlurStrength);
        editor.apply();
    }

    public static void setBlurredFadePixelation(int value) {
        blurredFadePixelation = Math.max(1, Math.min(16, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurredFadePixelation", blurredFadePixelation);
        editor.apply();
    }

    public static void toggleBlurredFadeDimming() {
        blurredFadeDimming = !blurredFadeDimming;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("blurredFadeDimming", blurredFadeDimming);
        editor.apply();
    }

    public static void setBlurredFadeDimStrength(int value) {
        blurredFadeDimStrength = Math.max(0, Math.min(100, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurredFadeDimStrength", blurredFadeDimStrength);
        editor.apply();
    }

    public static void toggleProgressiveFadeBlur() {
        progressiveFadeBlur = !progressiveFadeBlur;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("progressiveFadeBlur", progressiveFadeBlur);
        editor.apply();
    }

    public static void setProgressiveFadeBlurMaxRadius(int value) {
        progressiveFadeBlurMaxRadius = Math.max(0, Math.min(40, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("progressiveFadeBlurMaxRadius", progressiveFadeBlurMaxRadius);
        editor.apply();
    }

    public static void setProgressiveFadeBlurSamples(int value) {
        progressiveFadeBlurSamples = Math.max(3, Math.min(25, value | 1));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("progressiveFadeBlurSamples", progressiveFadeBlurSamples);
        editor.apply();
    }

    public static void setProgressiveFadeBlurRefreshRate(int value) {
        progressiveFadeBlurRefreshRate = Math.max(15, Math.min(120, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("progressiveFadeBlurRefreshRate", progressiveFadeBlurRefreshRate);
        editor.apply();
    }

    public static boolean useMaterialDialogListItems() {
        return m3SectionsStyle && materialListItemsInDialogs;
    }

    public static void toggleMaterialListItemsInDialogs() {
        materialListItemsInDialogs = !materialListItemsInDialogs;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("materialListItemsInDialogs", materialListItemsInDialogs).apply();
    }

    public static void toggleMaterialHeadersInDialogs() {
        materialHeadersInDialogs = !materialHeadersInDialogs;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("materialHeadersInDialogs", materialHeadersInDialogs).apply();
    }

    public static void toggleMaterialActivityHeaders() {
        materialActivityHeaders = !materialActivityHeaders;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("materialActivityHeaders", materialActivityHeaders).apply();
    }

    public static void toggleProgressiveFadeBlurOtherActivities() {
        setProgressiveFadeBlurOtherActivities(!progressiveFadeBlurOtherActivities);
    }

    public static void setProgressiveFadeBlurOtherActivities(boolean value) {
        progressiveFadeBlurOtherActivities = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("progressiveFadeBlurOtherActivities", progressiveFadeBlurOtherActivities);
        editor.apply();
    }

    // Effective states: progressive/blurred fades are hard-gated on the master
    // blur switch (SharedConfig.chatBlurEnabled covers the manual toggle, low-end
    // devices and the power-saver preset). Config values are NOT modified here.
    public static boolean blurredFadeViewEnabled() {
        return blurredFadeView && SharedConfig.chatBlurEnabled();
    }

    public static boolean progressiveFadeBlurEnabled() {
        return progressiveFadeBlur && blurredFadeViewEnabled();
    }

    public static boolean progressiveFadeBlurOtherActivitiesEnabled() {
        return progressiveFadeBlurOtherActivities && progressiveFadeBlurEnabled();
    }

    // Raw toggle state: fade view in other activities, without the progressive
    // blur requirement. When the progressive path is off, callers show the
    // same fade as a plain (non-blurred) gradient instead.
    public static boolean ios27DimmingEnabled() {
        return ios27Dimming && fadeViewOtherActivities();
    }

    public static void setIos27Dimming(boolean enabled) {
        ios27Dimming = enabled;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("ios27Dimming", enabled).apply();
    }

    public static void setIos27DimmingInChat(boolean enabled) {
        ios27DimmingInChat = enabled;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("ios27DimmingInChat", enabled).apply();
    }

    public static boolean fadeViewOtherActivities() {
        return progressiveFadeBlurOtherActivities;
    }

    public static void setOsuLogoSystemMusic(boolean enabled) {
        osuLogoSystemMusic = enabled;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("osuLogoSystemMusic", enabled).apply();
    }

    public static void setOsuLogoKiaiSound(boolean enabled) {
        osuLogoKiaiSound = enabled;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("osuLogoKiaiSound", enabled).apply();
    }
    public static void setOsuHitsoundVolume(int percent) {
        osuHitsoundVolume = Math.max(0, Math.min(100, percent));
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putInt("osuHitsoundVolume", osuHitsoundVolume).apply();
    }
    public static void setOsuKeepHitsoundsPlaying(boolean enabled) {
        osuKeepHitsoundsPlaying = enabled;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("osuKeepHitsoundsPlaying", enabled).apply();
        zxc.iconic.xenon.osu.OsuLogoSounds.keepPlayingChanged();
    }
    public static void setOsuReplayVideoBackground(boolean value){osuReplayVideoBackground=value;ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putBoolean("osuReplayVideoBackground",value).apply();}
    public static void setOsuReplayBackgroundDim(int value) {
        osuReplayBackgroundDim=Math.max(0,Math.min(100,value));
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putInt("osuReplayBackgroundDim",osuReplayBackgroundDim).apply();
    }
    public static void setOsuReplayBackgroundParallax(int value){osuReplayBackgroundParallax=Math.max(-200,Math.min(200,value));ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putInt("osuReplayBackgroundParallax",osuReplayBackgroundParallax).apply();}
    public static void setOsuReplayBackgroundBlur(int value) {
        osuReplayBackgroundBlur=Math.max(0,Math.min(100,value));
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putInt("osuReplayBackgroundBlur",osuReplayBackgroundBlur).apply();
    }
    public static void setOsuReplayHudOpacity(int value){osuReplayHudOpacity=Math.max(0,Math.min(100,value));ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putInt("osuReplayHudOpacity",osuReplayHudOpacity).apply();}
    public static void setOsuReplayKiaiIntensity(int value){osuReplayKiaiIntensity=Math.max(0,Math.min(200,value));ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putInt("osuReplayKiaiIntensity",osuReplayKiaiIntensity).apply();}
    public static void setOsuReplayObjectOpacity(int value){osuReplayObjectOpacity=Math.max(0,Math.min(100,value));ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putInt("osuReplayObjectOpacity",osuReplayObjectOpacity).apply();}
    public static void setOsuReplaySkin(String key) {
        osuReplaySkin=key;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig",Activity.MODE_PRIVATE).edit().putString("osuReplaySkin",key).apply();
    }
    public static void setOsuMapMusicVolume(int percent) {
        osuMapMusicVolume = Math.max(0, Math.min(100, percent));
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putInt("osuMapMusicVolume", osuMapMusicVolume).apply();
    }

    public static void setAvatarPlacement(int placement) {
        avatarPlacement = placement;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("avatarPlacement", avatarPlacement);
        editor.apply();
    }

    public static void setOpenAnimationStyle(int style) {
        openAnimationStyle = style;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("openAnimationStyle", openAnimationStyle);
        editor.apply();
    }

    public static void setCloseAnimationStyle(int style) {
        closeAnimationStyle = style;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("closeAnimationStyle", closeAnimationStyle);
        editor.apply();
    }

    public static void setPredictiveBackAnimationStyle(int style) {
        predictiveBackAnimationStyle = style;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("predictiveBackAnimationStyle", predictiveBackAnimationStyle);
        editor.apply();
    }

    public static void setPredictiveBackDecelerate(boolean enabled) {
        predictiveBackDecelerate = enabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("predictiveBackDecelerate", enabled).apply();
    }

    public static void setPredictiveBackIntensity(int value) {
        predictiveBackIntensity = value;
        predictiveBackAnimation = value > 0;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("predictiveBackIntensity", predictiveBackIntensity);
        editor.putBoolean("predictiveBackAnimation", predictiveBackAnimation);
        editor.apply();
    }

    public static void setShowMainTabs(boolean show) {
        showMainTabs = show;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showMainTabs", showMainTabs);
        editor.apply();
    }

    public static void setShowMainTabsTitle(boolean show) {
        showMainTabsTitle = show;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showMainTabsTitle", showMainTabsTitle);
        editor.apply();
    }

    public static void toggleDynamicTabSize() {
        dynamicTabSize = !dynamicTabSize;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("dynamicTabSize", dynamicTabSize);
        editor.apply();
    }

    public static void setTelegaDetectorEnabled(boolean enabled) {
        telegaDetectorEnabled = enabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("telegaDetectorEnabled", telegaDetectorEnabled);
        editor.apply();
    }

    public static void toggleDisableTypingIndicator() {
        disableTypingIndicator = !disableTypingIndicator;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableTypingIndicator", disableTypingIndicator);
        editor.apply();
    }

    public static void toggleGhostMode() {
        ghostModeEnabled = !ghostModeEnabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("ghostModeEnabled", ghostModeEnabled);
        editor.apply();
    }

    public static void setBypassBlocking(boolean enabled) {
        bypassBlocking = BYPASS_BLOCKING_AVAILABLE && enabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("bypassBlocking", bypassBlocking);
        editor.apply();
    }

    public static void toggleBypassBlocking() {
        setBypassBlocking(!bypassBlocking);
    }

    public static void togglePluginsEnabled() {
        pluginsEnabled = !pluginsEnabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("pluginsEnabled", pluginsEnabled);
        editor.apply();
        // Apply immediately: load/unload the plugin engine so the change is
        // visible without a restart.
        zxc.iconic.xenon.plugins.PluginManager.getInstance().onEnabledChanged();
    }

    public static void togglePluginGodMode() {
        pluginGodMode = !pluginGodMode;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("pluginGodMode", pluginGodMode);
        editor.apply();
        // Remove the actual luajava library and captured objects on revocation.
        zxc.iconic.xenon.plugins.PluginManager.getInstance().reloadAll();
    }

    public static void togglePluginAutoSafeMode() {
        pluginAutoSafeMode = !pluginAutoSafeMode;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("pluginAutoSafeMode", pluginAutoSafeMode);
        editor.apply();
    }

    public static void toggleDisableOpeningFailureBottomsheet() {
        disableOpeningFailureBottomsheet = !disableOpeningFailureBottomsheet;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("disableOpeningFailureBottomsheet", disableOpeningFailureBottomsheet).apply();
    }

    public static void toggleKeepFormatting() {
        keepFormatting = !keepFormatting;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("keepFormatting", keepFormatting);
        editor.apply();
    }

    public static void toggleHideChannelBottomButtons() {
        hideChannelBottomButtons = !hideChannelBottomButtons;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideChannelBottomButtons", hideChannelBottomButtons);
        editor.apply();
    }

    public static void toggleMinimizedStickerCreator() {
        minimizedStickerCreator = !minimizedStickerCreator;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("minimizedStickerCreator", minimizedStickerCreator);
        editor.apply();
    }

    public static void toggleForceFontWeightFallback() {
        forceFontWeightFallback = !forceFontWeightFallback;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("forceFontWeightFallback", forceFontWeightFallback);
        editor.apply();
    }

    public static void togglePreferOriginalQuality() {
        preferOriginalQuality = !preferOriginalQuality;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("preferOriginalQuality", preferOriginalQuality);
        editor.apply();
    }

    public static void toggleShowTimeHint() {
        showTimeHint = !showTimeHint;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showTimeHint", showTimeHint);
        editor.apply();
    }

    public static void toggleIgnoreContentRestriction() {
        ignoreContentRestriction = !ignoreContentRestriction;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("ignoreContentRestriction", ignoreContentRestriction);
        editor.apply();
    }

    public static void toggleReducedColors() {
        reducedColors = !reducedColors;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("reducedColors", reducedColors);
        editor.apply();
    }

    public static void toggleQuickForward() {
        quickForward = !quickForward;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("quickForward", quickForward);
        editor.apply();
    }

    public static void toggleHideStories() {
        hideStories = !hideStories;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideStories", hideStories);
        editor.apply();
    }

    public static void toggleHideNewsForYou() {
        hideNewsForYou = !hideNewsForYou;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideNewsForYou", hideNewsForYou);
        editor.apply();
    }

    public static void toggleHideNewsFromNav() {
        hideNewsFromNav = !hideNewsFromNav;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideNewsFromNav", hideNewsFromNav);
        editor.apply();
    }

    public static void toggleShowQrCode() {
        showQrCode = !showQrCode;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showQrCode", showQrCode);
        editor.apply();
    }

    public static void toggleShowOpenIn() {
        showOpenIn = !showOpenIn;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showOpenIn", showOpenIn);
        editor.apply();
    }

    public static void toggleShowOriginal() {
        showOriginal = !showOriginal;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showOriginal", showOriginal);
        editor.apply();
    }

    public static void toggleMarkdownParseLinks() {
        markdownParseLinks = !markdownParseLinks;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("markdownParseLinks", markdownParseLinks);
        editor.apply();
    }

    public static void toggleDisableMarkdownByDefault() {
        disableMarkdownByDefault = !disableMarkdownByDefault;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableMarkdownByDefault", disableMarkdownByDefault);
        editor.apply();
    }

    public static void toggleLocalCustomEmoji() {
        localCustomEmoji = !localCustomEmoji;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("localCustomEmoji", localCustomEmoji);
        editor.apply();
    }

    public static void toggleMiniSenderAvatar() {
        miniSenderAvatar = !miniSenderAvatar;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("miniSenderAvatar", miniSenderAvatar);
        editor.apply();
    }

    public static void toggleHideBottomNavigationBar() {
        hideBottomNavigationBar = !hideBottomNavigationBar;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideBottomNavigationBar", hideBottomNavigationBar);
        editor.apply();
    }

    public static void toggleHideTimeOnSticker() {
        hideTimeOnSticker = !hideTimeOnSticker;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideTimeOnSticker", hideTimeOnSticker);
        editor.apply();
    }

    public static void toggleShowRPCError() {
        showRPCError = !showRPCError;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showRPCError", showRPCError);
        editor.apply();
    }

    public static void toggleEnableSaveDeletedMessages() {
        enableSaveDeletedMessages = !enableSaveDeletedMessages;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("enableSaveDeletedMessages", enableSaveDeletedMessages);
        editor.apply();
    }

    public static void toggleShowAddToSavedMessages() {
        showAddToSavedMessages = !showAddToSavedMessages;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showAddToSavedMessages", showAddToSavedMessages);
        editor.apply();
    }

    public static void toggleShowAddToSavedMessagesInGroups() {
        showAddToSavedMessagesInGroups = !showAddToSavedMessagesInGroups;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showAddToSavedMessagesInGroups", showAddToSavedMessagesInGroups);
        editor.apply();
    }

    public static void toggleShowSetReminder() {
        showSetReminder = !showSetReminder;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showSetReminder", showSetReminder);
        editor.apply();
    }

    public static void toggleShowReport() {
        showReport = !showReport;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showReport", showReport);
        editor.apply();
    }

    public static void toggleShowPrPr() {
        showPrPr = !showPrPr;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showPrPr", showPrPr);
        editor.apply();
    }

    public static void toggleShowDeleteDownloadedFile() {
        showDeleteDownloadedFile = !showDeleteDownloadedFile;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showDeleteDownloadedFile", showDeleteDownloadedFile);
        editor.apply();
    }

    public static void toggleShowMessageDetails() {
        showMessageDetails = !showMessageDetails;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showMessageDetails", showMessageDetails);
        editor.apply();
    }

    public static void toggleShowRepeat() {
        showRepeat = !showRepeat;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showRepeat", showRepeat);
        editor.apply();
    }

    public static void toggleIPv6() {
        preferIPv6 = !preferIPv6;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("preferIPv6", preferIPv6);
        editor.apply();
    }

    public static void toggleIgnoreBlocked() {
        ignoreBlocked = !ignoreBlocked;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("ignoreBlocked2", ignoreBlocked);
        editor.apply();
    }

    public static void setTabletMode(int mode) {
        tabletMode = mode;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("tabletMode", tabletMode);
        editor.apply();
    }

    public static void setNameOrder(int order) {
        nameOrder = order;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("nameOrder", nameOrder);
        editor.apply();
    }

    public static void toggleShowTranslate() {
        showTranslate = !showTranslate;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showTranslate", showTranslate);
        editor.apply();
    }

    public static void setStickerSize(float size) {
        stickerSize = size;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("stickerSize", stickerSize);
        editor.apply();
    }

    public static void setTranslationProvider(String provider) {
        translationProvider = provider;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("translationProvider2", translationProvider);
        editor.apply();
    }

    public static void setTranslationTarget(String target) {
        translationTarget = target;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("translationTarget", translationTarget);
        editor.apply();
    }

    public static void toggleOpenArchiveOnPull() {
        openArchiveOnPull = !openArchiveOnPull;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("openArchiveOnPull", openArchiveOnPull);
        editor.apply();
    }

    public static void toggleHideKeyboardOnChatScroll() {
        hideKeyboardOnChatScroll = !hideKeyboardOnChatScroll;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideKeyboardOnChatScroll", hideKeyboardOnChatScroll);
        editor.apply();
    }

    public static void toggleUseSystemEmoji() {
        useSystemEmoji = !useSystemEmoji;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("useSystemEmoji", useSystemEmoji);
        editor.apply();
    }

    public static void toggleHideAllTab() {
        hideAllTab = !hideAllTab;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideAllTab", hideAllTab);
        editor.apply();
    }

    public static void setTabsTitleType(int type) {
        tabsTitleType = type;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("tabsTitleType2", tabsTitleType);
        editor.apply();
    }

    public static void toggleConfirmAVMessage() {
        confirmAVMessage = !confirmAVMessage;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("confirmAVMessage", confirmAVMessage);
        editor.apply();
    }

    public static void toggleAskBeforeCall() {
        askBeforeCall = !askBeforeCall;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("askBeforeCall", askBeforeCall);
        editor.apply();
    }

    public static void toggleDisableNumberRounding() {
        disableNumberRounding = !disableNumberRounding;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableNumberRounding", disableNumberRounding);
        editor.apply();
    }

    public static void toggleDisableGreetingSticker() {
        disableGreetingSticker = !disableGreetingSticker;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableGreetingSticker", disableGreetingSticker);
        editor.apply();
    }

    public static void toggleDisableAppBarShadow() {
        disableAppBarShadow = !disableAppBarShadow;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableAppBarShadow", disableAppBarShadow);
        editor.apply();
    }

    public static void toggleHideRecordButton() {
        hideRecordButton = !hideRecordButton;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideRecordButton", hideRecordButton);
        editor.apply();
    }

    public static void toggleSlowModeMessageQueue() {
        slowModeMessageQueue = !slowModeMessageQueue;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("slowModeMessageQueue", slowModeMessageQueue).apply();
    }

    public static void toggleForceBlurLiquidGlass() {
        forceBlurLiquidGlass = !forceBlurLiquidGlass;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("forceBlurLiquidGlass", forceBlurLiquidGlass);
        editor.apply();
    }

    public static void toggleBlurOverlay() {
        blurOverlay = !blurOverlay;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("blurOverlay", blurOverlay);
        editor.apply();
    }

    public static void toggleBlurPopupInChat() {
        blurPopupInChat = !blurPopupInChat;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("blurPopupInChat", blurPopupInChat);
        editor.apply();
    }

    public static void setBlurOverlayRadius(int value) {
        blurOverlayRadius = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurOverlayRadius", blurOverlayRadius);
        editor.apply();
    }

    public static void toggleBlurOverlayRefresh() {
        blurOverlayRefresh = !blurOverlayRefresh;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("blurOverlayRefresh", blurOverlayRefresh);
        editor.apply();
    }

    public static void setBlurOverlayRefreshInterval(int value) {
        blurOverlayRefreshInterval = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurOverlayRefreshInterval", blurOverlayRefreshInterval);
        editor.apply();
    }

    public static void toggleBlurSmoothly() {
        blurSmoothly = !blurSmoothly;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("blurSmoothly", blurSmoothly);
        editor.apply();
    }

    // Keep the original preference key so upgrades respect the user's master switch.
    public static boolean showSnowBackground() {
        return snowInChats && snowBackground;
    }

    public static boolean showSnowEverywhere() {
        return showSnowBackground() && snowEverywhere;
    }

    public static boolean animateChatSnow() {
        return snowInChats && (snowBackground || snowAccumulation);
    }

    public static void saveSnowSettings() {
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE).edit()
                .putBoolean("snowBackground", snowBackground)
                .putBoolean("snowEverywhere", snowEverywhere)
                .putBoolean("snowAccumulation", snowAccumulation)
                .putBoolean("snowMessages", snowMessages)
                .putBoolean("snowPhysics", snowPhysics)
                .putInt("snowDepth", snowDepth)
                .putInt("snowDensity", snowDensity)
                .putInt("snowMelt", snowMelt).apply();
    }

    public static void toggleSnowInChats() {
        snowInChats = !snowInChats;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("snowInChats", snowInChats).apply();
    }

    public static void toggleFloatingBottomSheets() {
        floatingBottomSheets = !floatingBottomSheets;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("floatingBottomSheets", floatingBottomSheets).apply();
    }

    public static void toggleGlassBottomSheets() {
        glassBottomSheets = !glassBottomSheets;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("glassBottomSheets", glassBottomSheets).apply();
    }

    public static void toggleGlassSheetButtons() {
        glassSheetButtons = !glassSheetButtons;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("glassSheetButtons", glassSheetButtons).apply();
    }

    public static void toggleDisableBlurBs() {
        disableBlurBs = !disableBlurBs;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableBlurBs", disableBlurBs);
        editor.apply();
    }

    public static void setBlurAnimationDuration(int value) {
        blurAnimationDuration = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurAnimationDuration", blurAnimationDuration);
        editor.apply();
    }

    public static void setBlurPixelation(int value) {
        blurPixelation = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurPixelation", blurPixelation);
        editor.apply();
    }

    public static void toggleReplaceDialogsWithSheet() {
        replaceDialogsWithSheet = !replaceDialogsWithSheet;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("replaceDialogsWithSheet", replaceDialogsWithSheet);
        editor.apply();
    }

    public static void toggleMaterial3Dialogs() {
        material3Dialogs = !material3Dialogs;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("material3Dialogs", material3Dialogs);
        editor.apply();
    }

    public static void toggleKeepUnreadChatsOnTop() {
        keepUnreadChatsOnTop = !keepUnreadChatsOnTop;
        if (!keepUnreadChatsOnTop) {
            keepUnreadArchivedOnTop = false;
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("keepUnreadChatsOnTop", keepUnreadChatsOnTop);
        editor.putBoolean("keepUnreadArchivedOnTop", keepUnreadArchivedOnTop);
        editor.apply();
    }

    public static void toggleKeepUnreadArchivedOnTop() {
        keepUnreadArchivedOnTop = !keepUnreadArchivedOnTop;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("keepUnreadArchivedOnTop", keepUnreadArchivedOnTop);
        editor.apply();
    }

    public static void toggleSmoothlyMoveChats() {
        smoothlyMoveChats = !smoothlyMoveChats;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("smoothlyMoveChats", smoothlyMoveChats);
        editor.apply();
    }

    public static void toggleMediaPreview() {
        mediaPreview = !mediaPreview;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("mediaPreview", mediaPreview);
        editor.apply();
    }

    public static void setIdType(int type) {
        idType = type;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("idType", idType);
        editor.apply();
    }

    public static void toggleAutoPauseVideo() {
        autoPauseVideo = !autoPauseVideo;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("autoPauseVideo", autoPauseVideo);
        editor.apply();
    }

    public static void toggleDisableProximityEvents() {
        disableProximityEvents = !disableProximityEvents;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableProximityEvents", disableProximityEvents);
        editor.apply();
    }

    public static void toggleUseCamera2Api() {
        useCamera2Api = !useCamera2Api;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("useCamera2Api", useCamera2Api);
        editor.apply();
    }

    public static void toggleExperimentalMediaPicker() {
        experimentalMediaPicker = !experimentalMediaPicker;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("experimentalMediaPicker", experimentalMediaPicker).apply();
    }

    public static void toggleInstallBetaVersions() {
        installBetaVersions = !installBetaVersions;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("installBetaVersions", installBetaVersions).apply();
    }

    public static void toggleVoiceEnhancements() {
        voiceEnhancements = !voiceEnhancements;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("voiceEnhancements", voiceEnhancements);
        editor.apply();
    }

    public static void toggleDisabledInstantCamera() {
        disableInstantCamera = !disableInstantCamera;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableInstantCamera", disableInstantCamera);
        editor.apply();
    }

    public static void toggleTryToOpenAllLinksInIV() {
        tryToOpenAllLinksInIV = !tryToOpenAllLinksInIV;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("tryToOpenAllLinksInIV", tryToOpenAllLinksInIV);
        editor.apply();
    }

    public static void setForceHttpStreaming(boolean value) {
        forceHttpStreaming = value;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("forceHttpStreaming", value).apply();
    }

    public static void toggleFormatTimeWithSeconds() {
        formatTimeWithSeconds = !formatTimeWithSeconds;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("formatTimeWithSeconds", formatTimeWithSeconds);
        editor.apply();
    }

    public static void toggleAccentAsNotificationColor() {
        accentAsNotificationColor = !accentAsNotificationColor;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("accentAsNotificationColor", accentAsNotificationColor);
        editor.apply();
    }

    public static void toggleSilenceNonContacts() {
        silenceNonContacts = !silenceNonContacts;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("silenceNonContacts", silenceNonContacts);
        editor.apply();
    }

    public static void toggleDisableJumpToNextChannel() {
        disableJumpToNextChannel = !disableJumpToNextChannel;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableJumpToNextChannel", disableJumpToNextChannel);
        editor.apply();
    }

    public static void toggleAutoDownloadUpdate() {
        autoDownloadUpdate = !autoDownloadUpdate;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("autoDownloadUpdate", autoDownloadUpdate);
        editor.apply();
    }

    public static void toggleAutoCheckUpdate() {
        autoCheckUpdate = !autoCheckUpdate;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("autoCheckUpdate", autoCheckUpdate);
        editor.apply();
    }

    public static void toggleShowNoQuoteForward() {
        showNoQuoteForward = !showNoQuoteForward;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showNoQuoteForward", showNoQuoteForward);
        editor.apply();
    }

    public static void toggleShowCopyPhoto() {
        showCopyPhoto = !showCopyPhoto;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showCopyPhoto", showCopyPhoto);
        editor.apply();
    }

    public static void toggleAutoTranslate() {
        autoTranslate = !autoTranslate;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("autoTranslate", autoTranslate);
        editor.apply();
    }

    public static void toggleDisableVoiceMessageAutoPlay() {
        disableVoiceMessageAutoPlay = !disableVoiceMessageAutoPlay;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableVoiceMessageAutoPlay", disableVoiceMessageAutoPlay);
        editor.apply();
    }

    public static void toggleUnmuteVideosWithVolumeButtons() {
        unmuteVideosWithVolumeButtons = !unmuteVideosWithVolumeButtons;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("unmuteVideosWithVolumeButtons", unmuteVideosWithVolumeButtons);
        editor.apply();
    }

    public static void setMaxRecentStickers(int size) {
        maxRecentStickers = size;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("maxRecentStickers", maxRecentStickers);
        editor.apply();
    }

    public static void toggleHidePhoneNumber() {
        hidePhoneNumber = !hidePhoneNumber;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hidePhoneNumber", hidePhoneNumber);
        editor.apply();
    }

    public static void setXrayAppProxyEnabled(boolean enabled) {
        xrayAppProxyEnabled = enabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("xrayAppProxyEnabled", enabled);
        editor.apply();
    }

    public static void setXrayVpnMode(boolean enabled) {
        xrayVpnMode = enabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("xrayVpnMode", enabled);
        editor.apply();
    }

    public static void setXrayAppProxyLocalPort(int localPort) {
        xrayAppProxyLocalPort = localPort;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("xrayAppProxyLocalPort", xrayAppProxyLocalPort);
        editor.apply();
    }

    public static void setXrayAppProxyConfigJson(String configJson) {
        xrayAppProxyConfigJson = configJson == null ? "" : configJson;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("xrayAppProxyConfigJson", xrayAppProxyConfigJson);
        editor.apply();
    }

    public static void setXrayAppProxyCheckUrl(String checkUrl) {
        xrayAppProxyCheckUrl = normalizeXrayCheckUrl(checkUrl);
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("xrayAppProxyCheckUrl", xrayAppProxyCheckUrl);
        editor.apply();
    }

    private static String normalizeXrayCheckUrl(String checkUrl) {
        if (checkUrl == null) {
            return XRAY_DEFAULT_CHECK_URL;
        }
        String value = checkUrl.trim();
        return value.isEmpty() ? XRAY_DEFAULT_CHECK_URL : value;
    }

    public static void setLiquidGlassIntensity(float intensity) {
        liquidGlassIntensity = intensity;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("liquidGlassIntensity", liquidGlassIntensity);
        editor.apply();
    }

    public static void setLiquidGlassThickness(int thickness) {
        liquidGlassThickness = thickness;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("liquidGlassThickness", liquidGlassThickness);
        editor.apply();
    }

    // Fixed material from Apple UI kit: Regular / Small. Keep user tuning intact.
    public static boolean isAdvancedGlassEnabled() { return ios27LiquidGlass || useAdvancedLiquidGlass; }
    public static float getGlassRefraction() { return ios27LiquidGlass ? ios27GlassRefraction : advancedGlassFresnel; }
    public static float getGlassDispersion() { return ios27LiquidGlass ? ios27GlassDispersion : advancedGlassDispersion; }
    public static int getGlassTintPercent() { return ios27LiquidGlass ? ios27GlassTintPercent : advancedGlassTintPercent; }
    public static int getGlassAlphaPercent() { return ios27LiquidGlass ? ios27GlassAlpha : advancedGlassAlpha; }
    public static float getGlassGlare() { return ios27LiquidGlass ? ios27GlassGlare : advancedGlassGlare; }
    public static int getGlassRimMode() {
        return ios27LiquidGlass ? ios27GlassGlareMode : glassGlareMode;
    }

    // Shared by flat surfaces and the outer edge of a merged group.
    public static float getGlassRimStrength() {
        if (!strokeOnViews || getGlassRimMode() == GLASS_GLARE_DISABLE) return 0f;
        return ios27LiquidGlass ? getIos27GlassLightIntensity() : .165f;
    }

    public static float getGlassGlareAngle() { return ios27LiquidGlass ? ios27GlassGlareAngle : advancedGlassGlareAngle; }
    public static int getIos27GlassRevision() { return ios27GlassRevision; }
    /** Radius of the shared filtered backdrop used to approximate the wider optical blur. */
    public static float getIos27GlassBlurRadiusDp() { return ios27GlassBlur * 2.9f; }
    // Fade the diffuse fill below the default blur without changing ray geometry.
    public static float getIos27BlurFillWeight() { return Math.min(1f, ios27GlassBlur / 5f); }
    public static float getIos27GlassBlurOpacity() {
        // Automatic opacity is resolved per pixel by the optical shader. Use a full blur in the fallback.
        return ios27GlassAlpha == 0 ? 1f : ios27GlassAlpha / 100f;
    }

    public static float getIos27GlassLightIntensity() {
        return ios27GlassGlareMode == GLASS_GLARE_DISABLE ? 0f : ios27GlassLightIntensity;
    }
    public static int getIos27GlassSamplePaddingDp() {
        return getIos27GlassSamplePaddingDp(60f);
    }
    public static int getIos27GlassSamplePaddingDp(float minimumDimensionDp) {
        float extent = Math.max(1f, minimumDimensionDp);
        // The blur source is already filtered. This margin only covers the longest optical ray.
        float ray = Math.max(Math.min(extent * .5f, 60f), Math.max(16f, extent * .25f));
        return Math.max(20, (int) Math.ceil(ray * ios27GlassRefraction / .7f
                * (1f + ios27GlassDispersion) + 4f));
    }

    /** Save only the iOS 27 namespace. Manual/legacy glass values stay independent. */
    private static void saveIos27GlassSettings() {
        ios27GlassRevision++;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE).edit()
                .putInt("ios27GlassBlur", ios27GlassBlur)
                .putFloat("ios27GlassRefraction", ios27GlassRefraction)
                .putFloat("ios27GlassDispersion", ios27GlassDispersion)
                .putInt("ios27GlassAlpha", ios27GlassAlpha)
                .putInt("ios27GlassTintPercent", ios27GlassTintPercent)
                .putBoolean("ios27GlassTintBlackWhite", ios27GlassTintBlackWhite)
                .putInt("ios27GlassGlareMode", ios27GlassGlareMode)
                .putFloat("ios27GlassGlare", ios27GlassGlare)
                .putFloat("ios27GlassGlareAngle", ios27GlassGlareAngle)
                .putFloat("ios27GlassLightIntensity", ios27GlassLightIntensity).apply();
    }
    public static void setIos27GlassRefraction(float value) {
        ios27GlassRefraction = Math.max(0f, Math.min(2f, value)); saveIos27GlassSettings();
    }
    public static void setIos27GlassDispersion(float value) {
        ios27GlassDispersion = Math.max(0f, Math.min(1f, value)); saveIos27GlassSettings();
    }
    public static void setIos27GlassAlpha(int value) {
        ios27GlassAlpha = Math.max(0, Math.min(100, value)); saveIos27GlassSettings();
    }
    public static void setIos27GlassTintPercent(int value) {
        ios27GlassTintPercent = Math.max(0, Math.min(100, value)); saveIos27GlassSettings();
    }
    public static void toggleIos27GlassTintBlackWhite() {
        ios27GlassTintBlackWhite = !ios27GlassTintBlackWhite; saveIos27GlassSettings();
    }
    public static void setIos27GlassGlareMode(int value) {
        ios27GlassGlareMode = Math.max(0, Math.min(2, value)); saveIos27GlassSettings();
    }
    public static void setIos27GlassGlare(float value) {
        ios27GlassGlare = Math.max(.1f, Math.min(2f, value)); saveIos27GlassSettings();
    }
    public static void setIos27GlassGlareAngle(float value) {
        ios27GlassGlareAngle = Math.max(0f, Math.min(360f, value)); saveIos27GlassSettings();
    }
    public static void setIos27GlassLightIntensity(float value) {
        ios27GlassLightIntensity = Math.max(0f, Math.min(1f, value)); saveIos27GlassSettings();
    }
    public static void resetIos27GlassToDefaults() {
        ios27GlassBlur = 5;
        ios27GlassRefraction = .7f; ios27GlassDispersion = 0f;
        ios27GlassAlpha = 0; ios27GlassTintPercent = 0; ios27GlassTintBlackWhite = false;
        ios27GlassGlareMode = GLASS_GLARE_FULL; ios27GlassGlare = 1f;
        ios27GlassGlareAngle = 0f; ios27GlassLightIntensity = .25f;
        saveIos27GlassSettings();
    }

    public static void toggleIos27LiquidGlass() {
        ios27LiquidGlass = !ios27LiquidGlass;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("ios27LiquidGlass", ios27LiquidGlass).apply();
        if (ios27LiquidGlass) {
            org.telegram.messenger.LiteMode.toggleFlag(org.telegram.messenger.LiteMode.FLAG_CHAT_BLUR, true);
            org.telegram.messenger.LiteMode.toggleFlag(org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS, true);
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            org.telegram.ui.Components.blur3.LiquidGlassEffect.prewarmShaders();
        }
    }

    public static void toggleUseAdvancedLiquidGlass() {
        useAdvancedLiquidGlass = !useAdvancedLiquidGlass;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("useAdvancedLiquidGlass", useAdvancedLiquidGlass);
        editor.apply();
    }

    public static void setAdvancedGlassAlpha(int value) {
        advancedGlassAlpha = Math.max(0, Math.min(100, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("advancedGlassAlpha", advancedGlassAlpha);
        editor.apply();
    }

    /** Glass source blur in dp, shared by full-size and downscaled renderers. */
    public static float getGlassBlurRadiusDp() {
        return ios27LiquidGlass ? getIos27GlassBlurRadiusDp() : Math.max(0, Math.min(100, glassBlurStrength)) / 3.75f;
    }

    public static float getElementBlurRadiusDp() {
        return Math.max(0, Math.min(100, blurStrength)) * 4f / 3f;
    }

    public static void setGlassBlurStrength(int value) {
        glassBlurStrength = Math.max(0, Math.min(100, value));
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putInt("glassBlurStrength", glassBlurStrength).apply();
    }

    public static void setIos27GlassBlur(int value) {
        ios27GlassBlur = Math.max(0, Math.min(40, value));
        saveIos27GlassSettings();
    }

    public static void setBlurStrength(int value) {
        blurStrength = Math.max(0, Math.min(100, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("blurStrength", blurStrength);
        editor.apply();
    }

    public static void setAdvancedGlassDispersion(float value) {
        advancedGlassDispersion = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("advancedGlassDispersion", advancedGlassDispersion);
        editor.apply();
    }

    public static void setAdvancedGlassFresnel(float value) {
        advancedGlassFresnel = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("advancedGlassFresnel", advancedGlassFresnel);
        editor.apply();
    }

    public static void setAdvancedGlassGlare(float value) {
        advancedGlassGlare = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("advancedGlassGlare", advancedGlassGlare);
        editor.apply();
    }

    public static void setAdvancedGlassGlareAngle(float value) {
        advancedGlassGlareAngle = Math.max(0f, Math.min(360f, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("advancedGlassGlareAngle", advancedGlassGlareAngle);
        editor.apply();
    }

    public static void setAdvancedGlassTintPercent(int value) {
        advancedGlassTintPercent = Math.max(0, Math.min(100, value));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("advancedGlassTintPercent", advancedGlassTintPercent);
        editor.apply();
    }

    public static void toggleAdvancedGlassTintBlackWhite() {
        advancedGlassTintBlackWhite = !advancedGlassTintBlackWhite;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("advancedGlassTintBlackWhite", advancedGlassTintBlackWhite);
        editor.apply();
    }

    public static void setGlassGlareMode(int mode) {
        glassGlareMode = mode;
        // The Telegram stroke glare is always disabled; the shader glare
        // (advancedGlassGlare) is the only glare and is controlled here.
        if (mode == GLASS_GLARE_SOLID) {
            advancedGlassGlare = 0.1f;
        } else if (mode == GLASS_GLARE_DISABLE) {
            advancedGlassGlare = 0f;
        } else if (mode == GLASS_GLARE_FULL) {
            if (advancedGlassGlare < 0.1f) {
        advancedGlassGlare = DEFAULT_ADVANCED_GLASS_GLARE;
        advancedGlassGlareAngle = DEFAULT_ADVANCED_GLASS_GLARE_ANGLE;
            }
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("glassGlareMode", glassGlareMode);
        editor.putFloat("advancedGlassGlare", advancedGlassGlare);
        editor.apply();
    }

    public static void resetAdvancedGlassToDefaults() {
        advancedGlassAlpha = DEFAULT_ADVANCED_GLASS_ALPHA;
        advancedGlassBlur = DEFAULT_ADVANCED_GLASS_BLUR;
        glassBlurStrength = DEFAULT_BLUR_STRENGTH;
        advancedGlassDispersion = DEFAULT_ADVANCED_GLASS_DISPERSION;
        advancedGlassFresnel = DEFAULT_ADVANCED_GLASS_FRESNEL;
        advancedGlassGlare = DEFAULT_ADVANCED_GLASS_GLARE;
        advancedGlassTintPercent = DEFAULT_ADVANCED_GLASS_TINT_PERCENT;
        advancedGlassTintBlackWhite = DEFAULT_ADVANCED_GLASS_TINT_BLACK_WHITE;
        glassGlareMode = GLASS_GLARE_FULL;
        disableGlassGlare = true;
        strokeOnViews = true;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("advancedGlassAlpha", advancedGlassAlpha);
        editor.putInt("advancedGlassBlur", advancedGlassBlur);
        editor.putInt("glassBlurStrength", glassBlurStrength);
        editor.putFloat("advancedGlassDispersion", advancedGlassDispersion);
        editor.putFloat("advancedGlassFresnel", advancedGlassFresnel);
        editor.putFloat("advancedGlassGlare", advancedGlassGlare);
        editor.putFloat("advancedGlassGlareAngle", advancedGlassGlareAngle);
        editor.putInt("advancedGlassTintPercent", advancedGlassTintPercent);
        editor.putBoolean("advancedGlassTintBlackWhite", advancedGlassTintBlackWhite);
        editor.putInt("glassGlareMode", glassGlareMode);
        editor.putBoolean("disableGlassGlare", disableGlassGlare);
        editor.putBoolean("strokeOnViews", strokeOnViews);
        editor.apply();
    }

    public static void toggleRemoveAds() {
        removeAds = !removeAds;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("removeAds", removeAds);
        editor.apply();
    }

    public static void toggleTextAnimation() {
        textAnimationEnabled = !textAnimationEnabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("textAnimationEnabled", textAnimationEnabled);
        editor.apply();
    }

    public static void toggleRemoveChatDelay() {
        removeChatDelay = !removeChatDelay;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("removeChatDelay", removeChatDelay);
        editor.apply();
    }

    public static void toggleRoundedBulletin() {
        roundedBulletin = !roundedBulletin;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("roundedBulletin", roundedBulletin);
        editor.apply();
    }

    public static void toggleOptimizedPushService() {
        optimizedPushService = !optimizedPushService;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("optimizedPushService", optimizedPushService);
        editor.apply();
        try {
            ApplicationLoader.startPushService();
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                if (UserConfig.getInstance(a).isClientActivated()) {
                    ConnectionsManager connectionsManager = ConnectionsManager.getInstance(a);
                    connectionsManager.setPushConnectionEnabled(connectionsManager.isPushConnectionEnabled());
                }
            }
        } catch (Exception ignore) {
        }
    }

    public static void toggleNonIslandTabBars() {
        nonIslandTabBars = !nonIslandTabBars;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("nonIslandTabBars", nonIslandTabBars);
        editor.apply();
    }

    public static void toggleNonIslandGlobalSearch() {
        nonIslandGlobalSearch = !nonIslandGlobalSearch;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("nonIslandGlobalSearch", nonIslandGlobalSearch);
        editor.apply();
    }

    public static void toggleNonIslandChatElements() {
        nonIslandChatElements = !nonIslandChatElements;
        if (nonIslandChatElements) {
            setMaterialChatElements(false);
            setChatHeadersCustomization(false);
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("nonIslandChatElements", nonIslandChatElements);
        editor.apply();
    }

    public static void toggleHideFadeView() {
        hideFadeView = !hideFadeView;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideFadeView", hideFadeView);
        editor.apply();
    }

    public static void toggleDisableScrimBlur() {
        disableScrimBlur = !disableScrimBlur;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableScrimBlur", disableScrimBlur);
        editor.apply();
    }

    public static void toggleMaterial3BottomNavigationBar() {
        material3BottomNavigationBar = !material3BottomNavigationBar;
        if (material3BottomNavigationBar) iosBottomBar = false;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("material3BottomNavigationBar", material3BottomNavigationBar);
        editor.putBoolean("iosBottomBar", iosBottomBar);
        editor.apply();
    }

    public static void toggleIosBottomBar() {
        iosBottomBar = !iosBottomBar;
        if (iosBottomBar) material3BottomNavigationBar = false;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("iosBottomBar", iosBottomBar)
                .putBoolean("material3BottomNavigationBar", material3BottomNavigationBar).apply();
    }

    public static void toggleIosSegments() {
        iosSegments = !iosSegments;
        if (iosSegments) md3Folders = false;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("iosSegments", iosSegments).putBoolean("md3Folders", md3Folders).apply();
    }

    public static void toggleMd3Folders() {
        md3Folders = !md3Folders;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        if (md3Folders) iosSegments = false;
        editor.putBoolean("iosSegments", iosSegments);
        editor.putBoolean("md3Folders", md3Folders);
        editor.apply();
    }

    public static void setAvatarShape(int value) {
        avatarShape = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("avatarShape", avatarShape);
        editor.apply();
    }

    public static void toggleAvatarShapeInChatList() {
        avatarShapeInChatList = !avatarShapeInChatList;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("avatarShapeInChatList", avatarShapeInChatList);
        editor.apply();
    }

    public static void toggleAvatarShapeInChatMessages() {
        avatarShapeInChatMessages = !avatarShapeInChatMessages;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("avatarShapeInChatMessages", avatarShapeInChatMessages);
        editor.apply();
    }

    public static void toggleRotateAvatarShape() {
        rotateAvatarShape = !rotateAvatarShape;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("rotateAvatarShape", rotateAvatarShape);
        editor.apply();
    }

    public static void setAvatarShapeRotationSpeed(int value) {
        avatarShapeRotationSpeed = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("avatarShapeRotationSpeed", avatarShapeRotationSpeed);
        editor.apply();
    }

    public static void toggleAvatarShapeSquareBase() {
        avatarShapeSquareBase = !avatarShapeSquareBase;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("avatarShapeSquareBase", avatarShapeSquareBase);
        editor.apply();
    }

    public static void toggleIosLikeInputField() {
        iosLikeInputField = !iosLikeInputField;
        if (iosLikeInputField) setMaterialChatElements(false);
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("iosLikeInputField", iosLikeInputField).apply();
    }

    public static void toggleLiquidChatElements() {
        liquidChatElements = !liquidChatElements;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        preferences.edit().putBoolean("liquidChatElements", liquidChatElements).apply();
    }

    public static boolean chatHeadersCustomizationEnabled() {
        return chatHeadersCustomization && !nonIslandChatElements && !materialChatElements;
    }

    public static boolean useCustomHeaderPill() {
        return chatHeadersCustomizationEnabled() && material3ChatHeaders;
    }

    public static boolean useCenteredChatHeader() {
        return chatHeadersCustomizationEnabled() && centerChatHeader;
    }

    public static boolean useBiggerChatAvatar() {
        return chatHeadersCustomizationEnabled() && biggerAvatar;
    }

    public static int getChatAvatarPlacement() {
        return chatHeadersCustomizationEnabled() ? avatarPlacement : AVATAR_PLACEMENT_LEFT;
    }

    public static boolean liquidChatElementsEnabled() {
        return liquidChatElements && !materialChatElements;
    }

    public static void setChatHeadersCustomization(boolean enabled) {
        chatHeadersCustomization = enabled;
        SharedPreferences.Editor editor = ApplicationLoader.applicationContext
                .getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE).edit();
        editor.putBoolean("chatHeadersCustomization", enabled);
        if (enabled) {
            materialChatElements = false;
            nonIslandChatElements = false;
            editor.putBoolean("materialChatElements", false).putBoolean("nonIslandChatElements", false);
        }
        editor.apply();
    }

    public static void setMaterialChatElements(boolean enabled) {
        materialChatElements = enabled;
        SharedPreferences.Editor editor = ApplicationLoader.applicationContext
                .getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE).edit();
        editor.putBoolean("materialChatElements", enabled);
        if (enabled) {
            iosLikeInputField = false;
            chatHeadersCustomization = false;
            nonIslandChatElements = false;
            editor.putBoolean("iosLikeInputField", false)
                    .putBoolean("chatHeadersCustomization", false).putBoolean("nonIslandChatElements", false);
        }
        editor.apply();
    }

    public static void toggleShowOnlineDotsInChat() {
        showOnlineDotsInChat = !showOnlineDotsInChat;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("showOnlineDotsInChat", showOnlineDotsInChat);
        editor.apply();
    }

    public static void toggleHideCameraInMediaPicker() {
        hideCameraInMediaPicker = !hideCameraInMediaPicker;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideCameraInMediaPicker", hideCameraInMediaPicker);
        editor.apply();
    }

    public static void setTextAnimCursorSpeed(int value) {
        textAnimCursorSpeed = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textAnimCursorSpeed", textAnimCursorSpeed);
        editor.apply();
    }

    public static void setTextAnimFadeDuration(int value) {
        textAnimFadeDuration = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textAnimFadeDuration", textAnimFadeDuration);
        editor.apply();
    }

    public static void setTextAnimBlurStrength(int value) {
        textAnimBlurStrength = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textAnimBlurStrength", textAnimBlurStrength);
        editor.apply();
    }

    public static void setTextAnimBlurDuration(int value) {
        textAnimBlurDuration = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textAnimBlurDuration", textAnimBlurDuration);
        editor.apply();
    }

    public static void toggleWavyEnabled() {
        wavyEnabled = !wavyEnabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("wavyEnabled", wavyEnabled);
        editor.apply();
    }

    public static void toggleWavySeekbar() {
        wavySeekbar = !wavySeekbar;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("wavySeekbar", wavySeekbar).apply();
    }

    public static void toggleWavyProgressEnabled() {
        wavyProgressEnabled = !wavyProgressEnabled;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("wavyProgressEnabled", wavyProgressEnabled);
        editor.apply();
    }

    public static void toggleHoldToOpenPopup() {
        holdToOpenPopup = !holdToOpenPopup;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("holdToOpenPopup", holdToOpenPopup);
        editor.apply();
    }

    public static void toggleShowMessageAbovePopup() {
        showMessageAbovePopup = !showMessageAbovePopup;
        ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE)
                .edit().putBoolean("showMessageAbovePopup", showMessageAbovePopup).apply();
    }

    public static void toggleSwipeOtherBubbles() {
        swipeOtherBubbles = !swipeOtherBubbles;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("swipeOtherBubbles", swipeOtherBubbles);
        editor.apply();
    }

    public static void toggleSwipeBubbleShowNames() {
        swipeBubbleShowNames = !swipeBubbleShowNames;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("swipeBubbleShowNames", swipeBubbleShowNames);
        editor.apply();
    }

    public static boolean isSwipeOtherBubblesEnabled() {
        return swipeEnabledActions.size() > 1;
    }

    public static void setSwipeSwitchStepMul(float v) {
        swipeSwitchStepMul = Math.max(1f, Math.min(3f, v));
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("swipeSwitchStepMul", swipeSwitchStepMul);
        editor.apply();
    }

    private static void saveSwipeActions() {
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("swipeEnabledActions", TextUtils.join(",", swipeEnabledActions));
        editor.putString("swipePrimaryAction", swipePrimaryAction);
        editor.apply();
        // keep legacy boolean for compatibility
        swipeOtherBubbles = isSwipeOtherBubblesEnabled();
        editor.putBoolean("swipeOtherBubbles", swipeOtherBubbles);
        editor.apply();
    }

    public static void setSwipeEnabledActions(ArrayList<String> list) {
        swipeEnabledActions.clear();
        if (list != null) for (String s : list) if (!TextUtils.isEmpty(s)) swipeEnabledActions.add(s);
        if (swipeEnabledActions.isEmpty()) swipeEnabledActions.add("reply");
        if (!swipeEnabledActions.contains(swipePrimaryAction)) swipePrimaryAction = swipeEnabledActions.get(0);
        saveSwipeActions();
    }

    public static void setSwipePrimaryAction(String key) {
        if (TextUtils.isEmpty(key) || !swipeEnabledActions.contains(key)) return;
        swipePrimaryAction = key;
        saveSwipeActions();
    }

    public static void addSwipeAction(String key, int position) {
        if (swipeEnabledActions.contains(key)) return;
        if (position < 0 || position > swipeEnabledActions.size()) position = swipeEnabledActions.size();
        swipeEnabledActions.add(position, key);
        saveSwipeActions();
    }

    public static void removeSwipeAction(String key) {
        if (!swipeEnabledActions.contains(key)) return;
        int idx = swipeEnabledActions.indexOf(key);
        boolean wasPrimary = key.equals(swipePrimaryAction);
        swipeEnabledActions.remove(idx);
        if (swipeEnabledActions.isEmpty()) swipeEnabledActions.add("reply");
        if (wasPrimary) {
            // transfer primary to neighbour above or below
            int newIdx = Math.max(0, Math.min(idx, swipeEnabledActions.size() - 1));
            if (idx > 0) newIdx = idx - 1;
            else newIdx = 0;
            swipePrimaryAction = swipeEnabledActions.get(newIdx);
        }
        saveSwipeActions();
    }

    public static void moveSwipeAction(int from, int to) {
        if (from < 0 || from >= swipeEnabledActions.size() || to < 0 || to >= swipeEnabledActions.size()) return;
        String v = swipeEnabledActions.remove(from);
        swipeEnabledActions.add(to, v);
        saveSwipeActions();
    }

    // All possible keys for disabled section (excluding dynamic reaction: placeholder)
    public static java.util.List<String> getAllSwipeActionKeys() {
        return java.util.Arrays.asList("reply","edit","delete","copy","forward","save","pin","select","translate","report","details","copyphoto","qr","openin","reaction");
    }

    public static String getSwipeActionTitle(String key) {
        if (key.startsWith("reaction:")) {
            return LocaleController.getString(R.string.SwipeActionReaction);
        }
        switch (key) {
            case "reply": return LocaleController.getString(R.string.SwipeActionReply);
            case "edit": return LocaleController.getString(R.string.SwipeActionEdit);
            case "delete": return LocaleController.getString(R.string.SwipeActionDelete);
            case "copy": return LocaleController.getString(R.string.SwipeActionCopy);
            case "forward": return LocaleController.getString(R.string.SwipeActionForward);
            case "save": return LocaleController.getString(R.string.SwipeActionSave);
            case "pin": return LocaleController.getString(R.string.SwipeActionPin);
            case "select": return LocaleController.getString(R.string.SwipeActionSelect);
            case "translate": return LocaleController.getString(R.string.SwipeActionTranslate);
            case "report": return LocaleController.getString(R.string.SwipeActionReport);
            case "details": return LocaleController.getString(R.string.SwipeActionDetails);
            case "copyphoto": return LocaleController.getString(R.string.SwipeActionCopyPhoto);
            case "qr": return LocaleController.getString(R.string.SwipeActionQr);
            case "openin": return LocaleController.getString(R.string.SwipeActionOpenIn);
            case "reaction": return LocaleController.getString(R.string.SwipeActionReaction);
            default: return key;
        }
    }

    public static void setPopupHoldTime(float value) {
        popupHoldTime = value;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putFloat("popupHoldTime", popupHoldTime);
        editor.apply();
    }

    public static void setCustomMentionUsernames(ArrayList<String> list) {
        customMentionUsernames.clear();
        if (list != null) {
            for (String s : list) {
                if (s == null) continue;
                String t = s.trim().replace("@", "");
                if (!TextUtils.isEmpty(t) && t.length() <= 32) {
                    customMentionUsernames.add(t);
                }
            }
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("customMentionUsernames", TextUtils.join(",", customMentionUsernames));
        editor.apply();
    }

    public static void setHideCustomMentionButton(boolean hide) {
        hideCustomMentionButton = hide;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("nekoconfig", Activity.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("hideCustomMentionButton", hideCustomMentionButton);
        editor.apply();
    }

    public static void toggleHideCustomMentionButton() {
        setHideCustomMentionButton(!hideCustomMentionButton);
    }

    public static int getNotificationColor() {
        if (accentAsNotificationColor) {
            int color = 0;
            if (Theme.getActiveTheme().hasAccentColors()) {
                color = Theme.getActiveTheme().getAccentColor(Theme.getActiveTheme().currentAccentId);
            }
            if (color == 0) {
                color = Theme.getColor(Theme.key_actionBarDefault) | 0xff000000;
            }
            float brightness = AndroidUtilities.computePerceivedBrightness(color);
            if (brightness >= 0.721f || brightness <= 0.279f) {
                color = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader) | 0xff000000;
            }
            return color;
        } else {
            return 0xff11acfa;
        }
    }

    public static String getChannelLabel() {
        return "";
    }

    public static String getChannelName() {
        return "";
    }
}
