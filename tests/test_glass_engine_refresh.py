"""Regressions for chat content refresh and glass in a separate popup window."""

import shutil
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class GlassEngineRefreshTest(unittest.TestCase):
    def test_base_shader_declares_capture_resolution(self):
        shader = (ROOT.parent / "res/raw/liquid_glass_shader.agsl").read_text(encoding="utf-8")
        self.assertIn("uniform float2 resolution;", shader)
        lens = (ROOT / "org/telegram/ui/Components/blur3/TelegramLiquidGlassEffect.java").read_text(encoding="utf-8")
        self.assertIn('shader.setFloatUniform("resolution", (float) nodeWidth, (float) nodeHeight)', lens)

    @unittest.skipUnless(shutil.which("java"), "Java 17+ is required")
    def test_chat_content_reaches_engine_without_scrolling(self):
        source = (ROOT / "org/telegram/ui/ChatActivity.java").read_text(encoding="utf-8")
        invalidation = method(source, "private void invalidateMergedVisibleBlurredPositionsAndSources(int flags)")
        run_java(self, "ChatEngineInvalidationHarness", r'''
public class ChatEngineInvalidationHarness {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static class BitwiseUtils { static boolean hasFlag(int f, int mask) { return (f & mask) != 0; } }
    static class Chat {
        static final int BLUR_INVALIDATE_FLAG_SCROLL=1, BLUR_INVALIDATE_FLAG_POSITIONS=2,
            BLUR_INVALIDATE_FLAG_CLIP=4, BLUR_INVALIDATE_FLAG_WALLPAPER=8, BLUR_INVALIDATE_FLAG_CONTENT_REGION=16;
        int glassSourceCaptureDepth, fades, wallpaperUpdates;
        boolean fadeWallpaperDirty;
        static class Engine {
            int updates; Object lastDirty;
            void invalidateContent(Object dirty) { updates++; lastDirty = dirty; }
        }
        Object glassMessageDirtyRect = new Object();
        Engine engine = new Engine();
        Engine getGlassEngine() { return engine; }
        void invalidateGlassSources() { wallpaperUpdates++; }
        void invalidateFadeBlur() { fades++; }
        METHOD
    }
    public static void main(String[] args) {
        for (int flag : new int[]{1, 2, 4, 8, 16}) {
            Chat chat = new Chat();
            chat.invalidateMergedVisibleBlurredPositionsAndSources(flag);
            check(chat.engine.updates > 0);
            // Only a single stationary row may be refreshed locally.
            check((chat.engine.lastDirty != null) == (flag == 16));
            int updates = chat.engine.updates;
            chat.glassSourceCaptureDepth++;
            chat.invalidateMergedVisibleBlurredPositionsAndSources(flag);
            check(chat.engine.updates == updates); // Capturing animated rows cannot feed back.
        }
    }
}
'''.replace("METHOD", invalidation))

    @unittest.skipUnless(shutil.which("java"), "Java 17+ is required")
    def test_animated_row_glass_refresh_is_collected_and_flushed(self):
        source = (ROOT / "org/telegram/ui/ChatActivity.java").read_text(encoding="utf-8")
        flush = method(source, "private void flushGlassRegion()")
        run_java(self, "GlassRegionFlushHarness", r'''
public class GlassRegionFlushHarness {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static class SystemClock { static long now = 1000; static long uptimeMillis() { return now; } }
    static class RectF {
        float left, top, right, bottom;
        RectF() {}
        RectF(float l, float t, float r, float b) { left=l; top=t; right=r; bottom=b; }
        boolean isEmpty() { return left >= right || top >= bottom; }
        void set(RectF o) { left=o.left; top=o.top; right=o.right; bottom=o.bottom; }
        void setEmpty() { left=top=right=bottom=0; }
        void union(RectF o) { left=Math.min(left,o.left); top=Math.min(top,o.top); right=Math.max(right,o.right); bottom=Math.max(bottom,o.bottom); }
    }
    static class Suppressor { RectF last; int calls; void invalidateSourceRegion(RectF r) { last = new RectF(r.left, r.top, r.right, r.bottom); calls++; } }
    static class Chat {
        RectF glassRegionPending = new RectF(), glassMessageDirtyRect = new RectF();
        long glassRegionLastRefresh; int merged;
        Object contentView = new Object(); Suppressor scrollableViewNoiseSuppressor = new Suppressor();
        static final int BLUR_INVALIDATE_FLAG_CONTENT_REGION = 16;
        void invalidateMergedVisibleBlurredPositionsAndSources(int flags) { merged += flags; }
        METHOD
    }
    public static void main(String[] args) {
        Chat chat = new Chat();
        chat.flushGlassRegion();
        check(chat.scrollableViewNoiseSuppressor.calls == 0 && chat.merged == 0); // Nothing pending.
        chat.glassRegionPending.set(new RectF(0, 10, 100, 20));
        chat.glassRegionPending.union(new RectF(0, 50, 100, 60));
        chat.flushGlassRegion();
        RectF r = chat.scrollableViewNoiseSuppressor.last;
        check(chat.scrollableViewNoiseSuppressor.calls == 1 && r.top == 10 && r.bottom == 60);
        check(chat.merged == 16 && chat.glassRegionPending.isEmpty() && chat.glassRegionLastRefresh == 1000);
        chat.flushGlassRegion();
        check(chat.scrollableViewNoiseSuppressor.calls == 1); // Collected rows are not refreshed twice.
    }
}
'''.replace("METHOD", flush))

    @unittest.skipUnless(shutil.which("java"), "Java 17+ is required")
    def test_capture_is_ready_before_draw_and_updates_stationary_glass(self):
        source = (ROOT / "org/telegram/utils/glass/GlassEngine.java").read_text(encoding="utf-8")
        methods = "\n".join(method(source, signature) for signature in (
            "public void invalidateContent(", "private void applyContentDirty()",
            "private void onDraw()", "private void onPostDraw()", "private boolean computeDrawablePosition("))
        run_java(self, "GlassEngineFrameHarness", r'''
import java.util.*;
public class GlassEngineFrameHarness {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static class Trace { static void beginSection(String s) {} static void endSection() {} }
    static class Build { static class VERSION { static int SDK_INT=33; } static class VERSION_CODES { static int S=31; } }
    static class Theme { static long getThemeGenerationId() { return 0; } }
    static class BitwiseUtils { static boolean hasFlag(int f, int mask) { return (f & mask) != 0; } }
    static class RectF {
        float left, top, right, bottom;
        RectF() {}
        RectF(float l, float t, float r, float b) { set(l, t, r, b); }
        void set(float l, float t, float r, float b) { left=l; top=t; right=r; bottom=b; }
        void set(RectF o) { set(o.left, o.top, o.right, o.bottom); }
        boolean isEmpty() { return left >= right || top >= bottom; }
        void setEmpty() { left=top=right=bottom=0; }
        void union(RectF o) { left=Math.min(left,o.left); top=Math.min(top,o.top); right=Math.max(right,o.right); bottom=Math.max(bottom,o.bottom); }
        static boolean intersects(RectF a, RectF b) { return a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom; }
    }
    static class View {
        int x, y, width=100, height=50; boolean attached=true;
        void invalidate() {} boolean isAttachedToWindow() { return attached; }
        void getLocationOnScreen(int[] out) { out[0]=x; out[1]=y; }
        int getWidth() { return width; } int getHeight() { return height; }
    }
    static class ViewPositionWatcher {
        static boolean commonAncestor;
        static boolean computeRectInParent(View v, View root, RectF r) {
            if (!commonAncestor) return false;
            r.set(5, 6, 105, 56); return true;
        }
    }
    static class Drawable {
        int recordings;
        void setGlassSettings(Object s) {} void updateColors() {} void invalidateSelf() {}
        boolean shouldHaveDisplayList() { return true; }
        void buildDisplayList() { recordings++; }
    }
    static class ViewPositionState { View view=new View(); Drawable drawable=new Drawable(); boolean visible=true, invalidated; RectF captureBoundsRelativeRootWithOutset=new RectF(); }
    static class ThemedSourceColorState {
        ColorDelegate colorDelegate=new ColorDelegate(); ColorSource sourceColor=new ColorSource();
    }
    static class ColorDelegate { int getThemedColor() { return 0; } }
    static class ColorSource { void setColor(int c) {} }
    @interface Nullable {}
    static class RecyclerListView { boolean isAnimating() { return false; } }
    static class DownscaleScrollableNoiseSuppressor { boolean hasLostDisplayLists; }
    interface Listener { void onGlassInvalidated(int flags); }
    static class Engine {
        static final int FLAG_INVALIDATED_SCROLL=1, FLAG_INVALIDATED_SCROLL_EDGES=2,
            FLAG_INVALIDATED_POSITIONS=4, FLAG_INVALIDATED_OTHER=8, FLAG_INVALIDATED_THEMED=16, FLAG_INVALIDATED_LITE_MODE=32, FLAG_INVALIDATED_CONTENT=64;
        long lastGlassSettingsGenerationId, glassSettingsGenerationId, lastThemeGenerationId;
        long lastOtherGenerationId, otherGenerationId, lastScrollGenerationId, scrollGenerationId;
        long contentGenerationId, lastContentGenerationId; boolean contentDirtyAll; RectF contentDirty=new RectF();
        long lastScrollEdgesGenerationId, scrollEdgesGenerationId;
        int onDrawUpdateFlags, captures;
        boolean hasInvalidatedDrawables, externalCapturePositionInvalidated, positionsDirty=true;
        Object glassSettings;
        View rootView=new View(); int[] viewLocationOnScreen=new int[2], rootLocationOnScreen=new int[2];
        ArrayList<ViewPositionState> viewPositionStates=new ArrayList<>();
        ArrayList<ThemedSourceColorState> themedSourceColorStates=new ArrayList<>();
        ArrayList<RecyclerListView> recyclerListViews=new ArrayList<>();
        ArrayList<DownscaleScrollableNoiseSuppressor> downscaleScrollableNoiseSuppressors=new ArrayList<>();
        Listener glassInvalidationListener=flags -> captures++;
        boolean checkDrawablePositionsIfNeeded() { boolean changed=positionsDirty; positionsDirty=false; return changed; }
        METHODS
    }
    public static void main(String[] args) {
        Engine e=new Engine(); ViewPositionState state=new ViewPositionState(); e.viewPositionStates.add(state);
        e.onDraw(); check(e.captures==1 && state.drawable.recordings==1); // First visible frame.
        e.onPostDraw(); check(e.captures==1 && state.drawable.recordings==1); // Idle pass stays cached.
        e.otherGenerationId++; e.onDraw();
        check(e.captures==2 && state.drawable.recordings==2); // Animated message, no scroll/geometry change.
        e.positionsDirty=true; e.onDraw(); check(e.captures==3 && state.drawable.recordings==3);
        // Content behind one glass: the listener refreshes its capture, only the covered glass records again.
        ViewPositionState far=new ViewPositionState(); e.viewPositionStates.add(far);
        state.captureBoundsRelativeRootWithOutset.set(0, 0, 100, 50); far.captureBoundsRelativeRootWithOutset.set(0, 500, 100, 550);
        e.onDraw(); int before=state.drawable.recordings, farBefore=far.drawable.recordings, captures=e.captures;
        e.invalidateContent(new RectF(0, 10, 100, 20)); e.onDraw();
        check(e.captures==captures+1 && state.drawable.recordings==before+1 && far.drawable.recordings==farBefore);
        e.invalidateContent(null); e.onDraw();
        check(e.captures==captures+2 && state.drawable.recordings==before+2 && far.drawable.recordings==farBefore+1);
        e.onDraw(); check(e.captures==captures+2 && state.drawable.recordings==before+2); // Cached again.
        View popup=new View(); popup.x=740; popup.y=300;
        e.rootView.x=400; e.rootView.y=100;
        RectF r=new RectF(); check(e.computeDrawablePosition(popup, r));
        check(r.left==340 && r.top==200 && r.right==440 && r.bottom==250);
        popup.y+=30; check(e.computeDrawablePosition(popup, r) && r.top==230);
        popup.attached=false; check(!e.computeDrawablePosition(popup, r));
        popup.attached=true; ViewPositionWatcher.commonAncestor=true;
        check(e.computeDrawablePosition(popup, r) && r.left==5 && r.top==6);
    }
}
'''.replace("METHODS", methods))


if __name__ == "__main__":
    unittest.main()
