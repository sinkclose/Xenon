package org.telegram.messenger;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import androidx.annotation.RequiresApi;
import androidx.core.math.MathUtils;

import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.utils.glass.GlassEngine;

import java.util.ArrayList;
import java.util.HashSet;

import me.vkryl.core.BitwiseUtils;

public class LiteMode {

    public static final int FLAG_ANIMATED_STICKERS_KEYBOARD = 1;
    public static final int FLAG_ANIMATED_STICKERS_CHAT = 2;
    public static final int FLAGS_ANIMATED_STICKERS = FLAG_ANIMATED_STICKERS_KEYBOARD | FLAG_ANIMATED_STICKERS_CHAT;

    public static final int FLAG_ANIMATED_EMOJI_KEYBOARD_PREMIUM = 4;
    public static final int FLAG_ANIMATED_EMOJI_KEYBOARD_NOT_PREMIUM = 16384;
    public static final int FLAG_ANIMATED_EMOJI_KEYBOARD = FLAG_ANIMATED_EMOJI_KEYBOARD_PREMIUM | FLAG_ANIMATED_EMOJI_KEYBOARD_NOT_PREMIUM;
    public static final int FLAG_ANIMATED_EMOJI_REACTIONS_PREMIUM = 8;
    public static final int FLAG_ANIMATED_EMOJI_REACTIONS_NOT_PREMIUM = 8192;
    public static final int FLAG_ANIMATED_EMOJI_REACTIONS = FLAG_ANIMATED_EMOJI_REACTIONS_PREMIUM | FLAG_ANIMATED_EMOJI_REACTIONS_NOT_PREMIUM;
    public static final int FLAG_ANIMATED_EMOJI_CHAT_PREMIUM = 16;
    public static final int FLAG_ANIMATED_EMOJI_CHAT_NOT_PREMIUM = 4096;
    public static final int FLAG_ANIMATED_EMOJI_CHAT = FLAG_ANIMATED_EMOJI_CHAT_PREMIUM | FLAG_ANIMATED_EMOJI_CHAT_NOT_PREMIUM;
    public static final int FLAGS_ANIMATED_EMOJI = FLAG_ANIMATED_EMOJI_KEYBOARD | FLAG_ANIMATED_EMOJI_REACTIONS | FLAG_ANIMATED_EMOJI_CHAT;

    public static final int FLAG_CHAT_BACKGROUND = 32;
    public static final int FLAG_CHAT_FORUM_TWOCOLUMN = 64;
    public static final int FLAG_CHAT_SPOILER = 128;
    public static final int FLAG_CHAT_BLUR = 256;
    public static final int FLAG_CHAT_SCALE = 32768;
    public static final int FLAG_CHAT_THANOS = 65536;
    public static final int FLAG_LIQUID_GLASS = 1 << 18;
    public static final int FLAGS_CHAT = FLAG_CHAT_BACKGROUND | FLAG_CHAT_FORUM_TWOCOLUMN | FLAG_CHAT_SPOILER | FLAG_CHAT_BLUR | FLAG_CHAT_SCALE | FLAG_CHAT_THANOS | FLAG_LIQUID_GLASS;

    public static final int FLAG_CALLS_ANIMATIONS = 512;
    public static final int FLAG_AUTOPLAY_VIDEOS = 1024;
    public static final int FLAG_AUTOPLAY_GIFS = 2048;
    public static final int FLAG_PARTICLES = 1 << 17;

    public static int PRESET_LOW = (
        FLAG_ANIMATED_EMOJI_CHAT_PREMIUM |
        FLAG_ANIMATED_EMOJI_KEYBOARD_PREMIUM |
        FLAG_ANIMATED_EMOJI_REACTIONS_PREMIUM |
        FLAG_AUTOPLAY_GIFS |
        FLAG_CHAT_THANOS |
        FLAG_PARTICLES
    ); // 198684
    public static int PRESET_MEDIUM = (
        FLAGS_ANIMATED_STICKERS |
        FLAG_ANIMATED_EMOJI_KEYBOARD_PREMIUM |
        FLAG_ANIMATED_EMOJI_REACTIONS_PREMIUM |
        FLAG_ANIMATED_EMOJI_CHAT |
        FLAG_CHAT_FORUM_TWOCOLUMN |
        FLAG_CALLS_ANIMATIONS |
        FLAG_AUTOPLAY_VIDEOS |
        FLAG_AUTOPLAY_GIFS |
        FLAG_CHAT_THANOS |
        FLAG_PARTICLES
    ); // 204383
    public static int PRESET_HIGH = (
        FLAGS_ANIMATED_STICKERS |
        FLAGS_ANIMATED_EMOJI |
        FLAG_CHAT_BACKGROUND |
        FLAG_CHAT_FORUM_TWOCOLUMN |
        FLAG_CHAT_SPOILER |
        FLAG_CHAT_BLUR |
        FLAG_CHAT_SCALE |
        FLAG_CHAT_THANOS |
        FLAG_CALLS_ANIMATIONS |
        FLAG_AUTOPLAY_VIDEOS |
        FLAG_AUTOPLAY_GIFS |
        FLAG_PARTICLES
    ); // 262143
    public static int PRESET_POWER_SAVER = 0;

    private static int BATTERY_LOW = 10;
    private static int BATTERY_MEDIUM = 10;
    private static int BATTERY_HIGH = 10;

    private static int powerSaverLevel;
    private static volatile boolean lastPowerSaverApplied;
    private static volatile boolean syncWithSystemBatterySaver;
    private static boolean notifiedPowerSaver;

    private static int value;
    private static boolean loaded;

    public static int getValue() {
        return getValue(false);
    }

    public static int getValue(boolean ignorePowerSaving) {
        if (!loaded) {
            loadPreference();
        }
        if (ignorePowerSaving) return value;
        boolean applied = syncWithSystemBatterySaver ? isSystemBatterySaverEnabled()
                : powerSaverLevel > 0 && isBatteryLow(getBatteryLevel());
        if (applied != lastPowerSaverApplied) {
            lastPowerSaverApplied = applied;
            // Rendering and background workers also query flags. Deliver only
            // the latest transition on the UI thread, in both directions.
            AndroidUtilities.runOnUIThread(LiteMode::dispatchPowerSaverChange);
        }
        return applied ? PRESET_POWER_SAVER : value;
    }

    private static final long BATTERY_LEVEL_QUERY_INTERVAL = 60 * 1000;

    private static volatile int lastBatteryLevel = -1;
    private static volatile long lastBatteryLevelChecked;
    private static volatile boolean batteryLevelQueryRunning;

    private static boolean isBatteryLow(int batteryLevel) {
        return powerSaverLevel >= 100 || batteryLevel >= 0 && batteryLevel <= powerSaverLevel;
    }

    // returns the cached level (-1 if unknown); BatteryReceiver is the main source, BatteryManager is only queried in background
    public static int getBatteryLevel() {
        final long time = SystemClock.elapsedRealtime();
        if (!batteryLevelQueryRunning && (lastBatteryLevelChecked == 0 || time - lastBatteryLevelChecked > BATTERY_LEVEL_QUERY_INTERVAL)) {
            batteryLevelQueryRunning = true;
            lastBatteryLevelChecked = time;
            Utilities.globalQueue.postRunnable(LiteMode::queryBatteryLevel);
        }
        return lastBatteryLevel;
    }

    private static void queryBatteryLevel() {
        int level = -1;
        try {
            BatteryManager batteryManager = (BatteryManager) ApplicationLoader.applicationContext.getSystemService(Context.BATTERY_SERVICE);
            if (batteryManager != null) {
                level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        lastBatteryLevelChecked = SystemClock.elapsedRealtime();
        batteryLevelQueryRunning = false;
        if (level >= 0 && level <= 100) {
            setBatteryLevel(level);
        }
    }

    private static void setBatteryLevel(int level) {
        lastBatteryLevelChecked = SystemClock.elapsedRealtime();
        if (lastBatteryLevel == level) {
            return;
        }
        lastBatteryLevel = level;
        // check power saver applied
        AndroidUtilities.runOnUIThread(() -> getValue(false));
    }

    private static void onBatteryChanged(Intent intent) {
        if (intent == null) {
            return;
        }
        final int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        final int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level >= 0 && scale > 0) {
            setBatteryLevel(MathUtils.clamp(Math.round(level * 100f / scale), 0, 100));
        }
    }

    public static void registerBatteryReceiver() {
        try {
            // ACTION_BATTERY_CHANGED is sticky, the current state is returned right away
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            }
            final Intent intent = ApplicationLoader.applicationContext.registerReceiver(new BatteryReceiver(), filter);
            onBatteryChanged(intent);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        try {
            ApplicationLoader.applicationContext.getContentResolver().registerContentObserver(
                    Settings.Global.getUriFor(LOW_POWER), false, new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange) {
                            refreshSystemSaver();
                        }
                    });
        } catch (RuntimeException e) {
            FileLog.e(e);
        }
    }

    private static int preprocessFlag(int flag) {
        if ((flag & FLAG_ANIMATED_EMOJI_KEYBOARD) > 0) {
            flag = flag & ~FLAG_ANIMATED_EMOJI_KEYBOARD | (UserConfig.hasPremiumOnAccounts() ? FLAG_ANIMATED_EMOJI_KEYBOARD_PREMIUM : FLAG_ANIMATED_EMOJI_KEYBOARD_NOT_PREMIUM);
        }
        if ((flag & FLAG_ANIMATED_EMOJI_REACTIONS) > 0) {
            flag = flag & ~FLAG_ANIMATED_EMOJI_REACTIONS | (UserConfig.hasPremiumOnAccounts() ? FLAG_ANIMATED_EMOJI_REACTIONS_PREMIUM : FLAG_ANIMATED_EMOJI_REACTIONS_NOT_PREMIUM);
        }
        if ((flag & FLAG_ANIMATED_EMOJI_CHAT) > 0) {
            flag = flag & ~FLAG_ANIMATED_EMOJI_CHAT | (UserConfig.hasPremiumOnAccounts() ? FLAG_ANIMATED_EMOJI_CHAT_PREMIUM : FLAG_ANIMATED_EMOJI_CHAT_NOT_PREMIUM);
        }
        return flag;
    }

    public static boolean isEnabled(int flag) {
        if (flag == FLAG_CHAT_FORUM_TWOCOLUMN && AndroidUtilities.isTablet()) {
            // always enabled for tablets
            return true;
        }
        return (getValue() & preprocessFlag(flag)) > 0;
    }

    public static boolean isEnabledSetting(int flag) {
        return (getValue(true) & flag) > 0;
    }

    public static void toggleFlag(int flag) {
        toggleFlag(flag, !isEnabled(flag));
    }

    public static void toggleFlag(int flag, boolean enabled) {
        setAllFlags(enabled ? getValue(true) | flag : getValue(true) & ~flag);
    }

    public static void setAllFlags(int flags) {
        // in settings it is already handled. would you handle it? 🫵
        // onFlagsUpdate(value, flags);
        value = flags;
        savePreference();
    }

    public static void updatePresets(TLRPC.TL_jsonObject json) {
        for (int i = 0; i < json.value.size(); ++i) {
            TLRPC.TL_jsonObjectValue kv = json.value.get(i);
            if ("settings_mask".equals(kv.key) && kv.value instanceof TLRPC.TL_jsonArray) {
                ArrayList<TLRPC.JSONValue> array = ((TLRPC.TL_jsonArray) kv.value).value;
                try {
                    PRESET_LOW = (int) ((TLRPC.TL_jsonNumber) array.get(0)).value;
                    PRESET_MEDIUM = (int) ((TLRPC.TL_jsonNumber) array.get(1)).value;
                    PRESET_HIGH = (int) ((TLRPC.TL_jsonNumber) array.get(2)).value;
                } catch (Exception e) {
                    FileLog.e(e);
                }
            } else if ("battery_low".equals(kv.key) && kv.value instanceof TLRPC.TL_jsonArray) {
                ArrayList<TLRPC.JSONValue> array = ((TLRPC.TL_jsonArray) kv.value).value;
                try {
                    BATTERY_LOW = (int) ((TLRPC.TL_jsonNumber) array.get(0)).value;
                    BATTERY_MEDIUM = (int) ((TLRPC.TL_jsonNumber) array.get(1)).value;
                    BATTERY_HIGH = (int) ((TLRPC.TL_jsonNumber) array.get(2)).value;
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        }
        loadPreference();
    }

    public static void loadPreference() {
        int defaultValue = PRESET_HIGH, batteryDefaultValue = BATTERY_HIGH;
        if (SharedConfig.getDevicePerformanceClass() == SharedConfig.PERFORMANCE_CLASS_LOW) {
            defaultValue = PRESET_LOW;
            batteryDefaultValue = BATTERY_LOW;
        } else if (SharedConfig.getDevicePerformanceClass() == SharedConfig.PERFORMANCE_CLASS_AVERAGE) {
            defaultValue = PRESET_MEDIUM;
            batteryDefaultValue = BATTERY_MEDIUM;
        }

        final SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        if (!preferences.contains("lite_mode6")) {
            if (preferences.contains("lite_mode5")) {
                defaultValue = preferences.getInt("lite_mode5", defaultValue);
                defaultValue &=~ FLAG_LIQUID_GLASS;
                preferences.edit().putInt("lite_mode6", defaultValue).apply();
            } else if (preferences.contains("lite_mode4")) {
                defaultValue = preferences.getInt("lite_mode4", defaultValue);
                preferences.edit().putInt("lite_mode5", defaultValue).apply();
            } else if (preferences.contains("lite_mode3")) {
                defaultValue = preferences.getInt("lite_mode3", defaultValue);
                defaultValue |= FLAG_PARTICLES;
                preferences.edit().putInt("lite_mode5", defaultValue).apply();
            } else if (preferences.contains("lite_mode2")) {
                defaultValue = preferences.getInt("lite_mode2", defaultValue);
                defaultValue |= FLAG_CHAT_THANOS;
                preferences.edit().putInt("lite_mode3", defaultValue).apply();
            } else if (preferences.contains("lite_mode")) {
                defaultValue = preferences.getInt("lite_mode", defaultValue);
                if (defaultValue == 4095) {
                    defaultValue = PRESET_HIGH;
                }
            } else {
                if (preferences.contains("light_mode")) {
                    boolean prevLiteModeEnabled = (preferences.getInt("light_mode", SharedConfig.getDevicePerformanceClass() == SharedConfig.PERFORMANCE_CLASS_LOW ? 1 : 0) & 1) > 0;
                    if (prevLiteModeEnabled) {
                        defaultValue = PRESET_LOW;
                    } else {
                        defaultValue = PRESET_HIGH;
                    }
                }
                // migrate settings
                if (preferences.contains("loopStickers")) {
                    boolean loopStickers = preferences.getBoolean("loopStickers", true);
                    if (loopStickers) {
                        defaultValue |= FLAG_ANIMATED_STICKERS_CHAT;
                    } else {
                        defaultValue &= ~FLAG_ANIMATED_STICKERS_CHAT;
                    }
                }
                if (preferences.contains("autoplay_video")) {
                    boolean autoplayVideo = preferences.getBoolean("autoplay_video", true) || preferences.getBoolean("autoplay_video_liteforce", false);
                    if (autoplayVideo) {
                        defaultValue |= FLAG_AUTOPLAY_VIDEOS;
                    } else {
                        defaultValue &= ~FLAG_AUTOPLAY_VIDEOS;
                    }
                }
                if (preferences.contains("autoplay_gif")) {
                    boolean autoplayGif = preferences.getBoolean("autoplay_gif", true);
                    if (autoplayGif) {
                        defaultValue |= FLAG_AUTOPLAY_GIFS;
                    } else {
                        defaultValue &= ~FLAG_AUTOPLAY_GIFS;
                    }
                }
                if (preferences.contains("chatBlur")) {
                    boolean chatBlur = preferences.getBoolean("chatBlur", true);
                    if (chatBlur) {
                        defaultValue |= FLAG_CHAT_BLUR;
                    } else {
                        defaultValue &= ~FLAG_CHAT_BLUR;
                    }
                }
            }
        }

        int prevValue = value;
        value = preferences.getInt("lite_mode6", defaultValue);
        if (loaded) {
            onFlagsUpdate(prevValue, value);
        }
        powerSaverLevel = preferences.getInt("lite_mode_battery_level", batteryDefaultValue);
        syncWithSystemBatterySaver = preferences.getBoolean("lite_mode_sync_system_battery_saver", false);
        loaded = true;
    }

    public static void savePreference() {
        MessagesController.getGlobalMainSettings().edit().putInt("lite_mode6", value).putInt("lite_mode_battery_level", powerSaverLevel).apply();
    }

    public static int getPowerSaverLevel() {
        if (!loaded) {
            loadPreference();
        }
        return powerSaverLevel;
    }

    public static void setPowerSaverLevel(int value) {
        powerSaverLevel = MathUtils.clamp(value, 0, 100);
        savePreference();

        // check power saver applied
        getValue(false);
    }

    public static boolean isSyncWithSystemBatterySaverEnabled() {
        if (!loaded) {
            loadPreference();
        }
        return syncWithSystemBatterySaver;
    }

    public static void setSyncWithSystemBatterySaverEnabled(boolean enabled) {
        if (!loaded) {
            loadPreference();
        }
        systemSaverValidUntil = 0;
        syncWithSystemBatterySaver = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("lite_mode_sync_system_battery_saver", enabled).apply();
        getValue();
        scheduleSystemSaverCheck();
    }

    // Some OEMs omit or delay the broadcast while the app stays visible.
    // Keep a single fallback check, only for the foreground and only in sync mode.
    private static boolean monitoringSystemSaver;
    private static final Runnable systemSaverCheck = () -> {
        if (monitoringSystemSaver && syncWithSystemBatterySaver) {
            refreshSystemSaver();
            scheduleSystemSaverCheck();
        }
    };

    private static void scheduleSystemSaverCheck() {
        AndroidUtilities.cancelRunOnUIThread(systemSaverCheck);
        if (monitoringSystemSaver && syncWithSystemBatterySaver) {
            AndroidUtilities.runOnUIThread(systemSaverCheck, 3000);
        }
    }

    public static void setPowerSaverMonitoring(boolean foreground) {
        monitoringSystemSaver = foreground;
        if (foreground) refreshSystemSaver();
        scheduleSystemSaverCheck();
    }

    // Only the active mode counts. low_power_sticky is a request for a future unplug.
    private static final String LOW_POWER = "low_power";
    private static volatile long systemSaverValidUntil;
    private static volatile boolean systemSaverEnabled;

    public static void refreshSystemSaver() {
        if (!isSyncWithSystemBatterySaverEnabled()) return;
        synchronized (LiteMode.class) {
            systemSaverValidUntil = 0;
        }
        getValue();
    }

    public static boolean isSystemBatterySaverEnabled() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return false;
        }
        // This is on the drawing hot path. Events invalidate the snapshot immediately,
        // and the short expiry covers missed callbacks on vendor builds.
        long now = SystemClock.elapsedRealtime();
        if (now < systemSaverValidUntil) return systemSaverEnabled;
        synchronized (LiteMode.class) {
            if (now < systemSaverValidUntil) return systemSaverEnabled;
            Context context = ApplicationLoader.applicationContext;
            if (context == null) return false;
            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            boolean enabled = powerManager != null && powerManager.isPowerSaveMode();
            if (!enabled) {
                try {
                    enabled = Settings.Global.getInt(context.getContentResolver(), LOW_POWER, 0) == 1;
                } catch (SecurityException ignored) {
                    // A restricted settings provider leaves PowerManager authoritative.
                }
            }
            systemSaverEnabled = enabled;
            systemSaverValidUntil = now + 1000;
            return enabled;
        }
    }

    public static boolean isPowerSaverApplied() {
        getValue(false);
        return lastPowerSaverApplied;
    }

    private static void dispatchPowerSaverChange() {
        boolean applied = lastPowerSaverApplied;
        if (notifiedPowerSaver == applied) return;
        notifiedPowerSaver = applied;
        int normal = getValue(true);
        onFlagsUpdate(applied ? normal : PRESET_POWER_SAVER, applied ? PRESET_POWER_SAVER : normal);
        if (onPowerSaverAppliedListeners != null) {
            for (Utilities.Callback<Boolean> callback : new ArrayList<>(onPowerSaverAppliedListeners)) {
                if (callback != null) callback.run(applied);
            }
        }
    }

    private static void onFlagsUpdate(int oldValue, int newValue) {
        int changedFlags = oldValue ^ newValue;
        if ((changedFlags & FLAGS_ANIMATED_EMOJI) > 0) {
            AnimatedEmojiDrawable.updateAll();
        }
        if ((changedFlags & FLAG_CHAT_BACKGROUND) > 0) {
            SvgHelper.SvgDrawable.updateLiteValues();
        }
        if ((changedFlags & FLAG_CHAT_BACKGROUND) > 0) {
            Theme.reloadWallpaper(true);
        }
        if (BitwiseUtils.hasFlag(changedFlags, FLAG_CHAT_BLUR) || BitwiseUtils.hasFlag(changedFlags, FLAG_LIQUID_GLASS)) {
            GlassEngine.getCurrentGlassSettings();
        }
    }

    private static HashSet<Utilities.Callback<Boolean>> onPowerSaverAppliedListeners;
    public static void addOnPowerSaverAppliedListener(Utilities.Callback<Boolean> listener) {
        if (onPowerSaverAppliedListeners == null) {
            onPowerSaverAppliedListeners = new HashSet<>();
        }
        onPowerSaverAppliedListeners.add(listener);
    }

    public static void removeOnPowerSaverAppliedListener(Utilities.Callback<Boolean> listener) {
        if (onPowerSaverAppliedListeners != null) {
            onPowerSaverAppliedListeners.remove(listener);
        }
    }

    private static class BatteryReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(intent.getAction())) {
                if (isSyncWithSystemBatterySaverEnabled()) {
                    refreshSystemSaver();
                    // Some devices update PowerManager after sending the broadcast.
                    AndroidUtilities.runOnUIThread(LiteMode::refreshSystemSaver, 350);
                }
            } else {
                onBatteryChanged(intent);
            }
        }
    }
}
