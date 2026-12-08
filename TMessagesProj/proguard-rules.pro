-keepnames @com.google.android.gms.common.annotation.KeepName class *
-keepclassmembernames class * {
    @com.google.android.gms.common.annotation.KeepName *;
}

-keep @interface androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keep class zxc.iconic.xenon.osu.OsuDifficulty { *; }
-keepclasseswithmembers class * { @androidx.annotation.Keep *; }

# R8 removes the constructor call of an unused library object but keeps its new-instance.
# ART registers the finalizer at allocation, so such a Path is finalized with mNativePath == 0,
# and on Android 6-7.1 the native Path finalizer dereferences it (SIGSEGV in FinalizerDaemon).
# Calls to kept constructors are never dropped, and kept Path fields keep their constructed values.
-keepclassmembers class * extends android.graphics.Path {
    <init>(...);
}
-keepclassmembers,allowobfuscation class * {
    android.graphics.Path *;
    android.graphics.Path[] *;
}

# org.webrtc and org.jni_zero: TMessagesProj_Modules/webrtc/consumer-rules.pro
# org.telegram.messenger: only the names that native code and reflection resolve at runtime.
# Before changing these rules see TMessagesProj/proguard-checklist.md and run Tools/r8_keep_check.py.
# Static JNI exports Java_org_telegram_messenger_<Class>_<method> (Utilities, Intro, MediaController, MrzRecognizer).
-keepclasseswithmembers,includedescriptorclasses class org.telegram.messenger.* {
    native <methods>;
}
# gifvideo.cpp: FindClass + GetMethodID, called from the native reader.
-keep class org.telegram.messenger.AnimatedFileDrawableStream {
    int read(int, int);
    void cancel();
    boolean isFinishedLoadingFile();
    boolean isCanceled();
    java.lang.String getFinishedFilePath();
}
# NotificationBadge.BADGERS holds class literals, instances are made with Class.newInstance().
-keep class org.telegram.messenger.NotificationBadge$* implements org.telegram.messenger.NotificationBadge$Badger {
    <init>();
}
-keep class org.telegram.messenger.voip.* { *; }
-keep class org.telegram.SQLite.SQLiteException { <methods>; }
-keep class org.telegram.tgnet.ConnectionsManager { <methods>; }
-keep class org.telegram.tgnet.NativeByteBuffer { *; }
-keep class org.telegram.tgnet.RequestTimeDelegate { *; }
-keep class org.telegram.ui.Stories.recorder.FfmpegAudioWaveformLoader { *; }
-keep class androidx.mediarouter.app.MediaRouteButton { *; }
-keepclassmembers class ** {
    @android.webkit.JavascriptInterface <methods>;
}

# https://developers.google.com/ml-kit/known-issues#android_issues
-keep class com.google.mlkit.nl.languageid.internal.LanguageIdentificationJni { *; }

# WidgetSandbox: JNI_OnLoad uses RegisterNatives; backend methods are called by native workers.
-keep class org.telegram.utils.twidget.WidgetSandboxNative { *; }
# The client's share (filters, gesture arbiter) in the client library: static Java_* exports, resolved by name.
-keepclasseswithmembers,includedescriptorclasses class org.telegram.utils.twidget.WidgetClientNative {
    native <methods>;
}
-keep class org.telegram.utils.twidget.WidgetSandboxBackend { *; }
# The isolated engine process's backend (WidgetEngineService): the same JNI callbacks.
-keep class org.telegram.utils.twidget.WidgetEngineBackend { *; }
# The app zygote instantiates it by the name in the manifest (android:zygotePreloadName).
-keep class org.telegram.utils.twidget.WidgetEnginePreload { *; }

# Huawei Services
-keep class com.huawei.hianalytics.**{ *; }
-keep class com.huawei.updatesdk.**{ *; }
-keep class com.huawei.hms.**{ *; }

# Don't warn about checkerframework and Kotlin annotations
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**

-keep class io.nano.tex.** {*;}

# JLatexMath: macro/atom classes are loaded reflectively by Class.forName
-keep class org.scilab.forge.jlatexmath.** { *; }
-dontwarn org.scilab.forge.jlatexmath.**

# Use -keep to explicitly keep any other classes shrinking would remove
#-dontoptimize
#-dontobfuscate

-keepnames class ** extends org.telegram.ui.ActionBar.BaseFragment
-keepclassmembernames,allowshrinking class org.telegram.ui.* { <fields>; }
-keepclassmembernames,allowshrinking class org.telegram.ui.Cells.* { <fields>; }
-keepclassmembernames,allowshrinking class org.telegram.ui.Components.* { <fields>; }
-keepclassmembernames,allowshrinking class zxc.iconic.xenon.MessageDetailsActivity$TextDetailSimpleCell { <fields>; }
-keepclassmembernames,allowshrinking class zxc.iconic.xenon.settings.AccountCell { <fields>; }
-keepclassmembernames,allowshrinking class zxc.iconic.xenon.settings.EmojiSetCell { <fields>; }
-keepclassmembernames,allowshrinking class zxc.iconic.xenon.settings.NekoChatSettingsActivity$StickerSizeCell { <fields>; }

-keepclassmembernames class androidx.core.widget.NestedScrollView {
    private android.widget.OverScroller mScroller;
    private void abortAnimatedScroll();
}

-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

-keepclassmembers enum * {
     public static **[] values();
     public static ** valueOf(java.lang.String);
}

-keepnames class androidx.recyclerview.widget.RecyclerView
-keepclassmembers class androidx.recyclerview.widget.RecyclerView {
    public void suppressLayout(boolean);
    public boolean isLayoutSuppressed();
}

-dontobfuscate
-allowaccessmodification
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-dontwarn android.support.annotation.*
-dontwarn androidx.compose.**

# Plugin system: Lua scripts access ANY Telegram class via luajava reflection.
# Without this, R8 strips methods/fields that appear unused from Java but are
# called from Lua via bindClass/bindClassMember/field access.
-keep class org.telegram.** { *; }

# luaj-jse: the Lua platform loads its standard libraries (Bit32Lib, BaseLib,
# MathLib, etc. and their inner classes like Bit32LibV) via reflection from
# JsePlatform.standardGlobals(). R8 sees no static references to those classes
# and strips them, causing NoClassDefFoundError at runtime when a plugin runs.
# Keep the entire luaj package so reflection-based loading keeps working.
-keep class org.luaj.vm2.** { *; }
-keepclassmembers class org.luaj.vm2.** { *; }
-dontwarn org.luaj.vm2.**

# R8: Missing classes when minifying release build
-dontwarn com.google.android.gms.internal.location.**
-keep class com.google.android.gms.internal.location.** { *; }
-dontwarn android.support.v4.app.NotificationCompat$Builder
-keep class android.support.v4.app.NotificationCompat$Builder { *; }
-dontwarn javax.script.**
-keep class javax.script.** { *; }
-dontwarn org.apache.commons.text.**
-keep class org.apache.commons.text.** { *; }

# Preserve Xenon reflection and Gson configuration during release minification.
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclasseswithmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class ru.noties.jlatexmath.** { *; }
-dontoptimize

-keep class org.telegram.utils.code.highlight.PrismaHighlighter {
    private static native <methods>;
}

# ktor (app.nekogram.translator): its IntelliJ debugger detector is JVM-only.
-dontwarn java.lang.management.**
