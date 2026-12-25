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
            int updates, positions; Object lastDirty;
            void invalidatePositions() { positions++; }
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
            check(chat.engine.positions == (flag == 2 || flag == 4 ? 1 : 0));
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
    def test_capture_is_ready_before_draw_and_updates_stationary_glass(self):
        source = (ROOT / "org/telegram/utils/glass/GlassEngine.java").read_text(encoding="utf-8")
        methods = "\n".join(method(source, signature) for signature in (
            "public void invalidateContent(", "private void applyContentDirty()", "public long getFullCaptureGeneration()",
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
    static class GlassDrawable {
        int recordings;
        void setGlassSettings(Object s) {} void updateColors() {} void invalidateSelf() {}
        boolean shouldHaveDisplayList() { return true; }
        void buildDisplayList() { recordings++; }
    }
    static class ViewPositionState {
        View view=new View(); GlassDrawable drawable=new GlassDrawable();
        View getView() { return view; }
        GlassDrawable getDrawable() { return drawable; }
        boolean visible=true, invalidated; RectF captureBoundsRelativeRootWithOutset=new RectF();
    }
    static class ThemedSourceColorState {
        ColorDelegate colorDelegate=new ColorDelegate(); ColorSource sourceColor=new ColorSource();
    }
    static class ColorDelegate { int getThemedColor() { return 0; } }
    static class ColorSource { void setColor(int c) {} }
    @interface Nullable {}
    static class RecyclerListView { boolean isAnimating() { return false; } }
    static class DownscaleScrollableNoiseSuppressor { boolean hasLostDisplayLists; }
    interface Listener { void onGlassInvalidated(int flags); }
    static class GlassCaptureSignature {
        void begin() {}
        boolean end() { return false; }
        void reset() {}
    }
    interface CaptureSignatureWriter { void write(GlassCaptureSignature out); }
    static class Engine {
        CaptureSignatureWriter captureSignatureWriter;
        GlassCaptureSignature captureSignature;
        void checkGlassSettings() {}
        static final int FLAG_INVALIDATED_SCROLL=1, FLAG_INVALIDATED_SCROLL_EDGES=2,
            FLAG_INVALIDATED_POSITIONS=4, FLAG_INVALIDATED_OTHER=8, FLAG_INVALIDATED_THEMED=16, FLAG_INVALIDATED_LITE_MODE=32, FLAG_INVALIDATED_CONTENT=64;
        long lastGlassSettingsGenerationId, glassSettingsGenerationId, lastThemeGenerationId;
        long lastOtherGenerationId, otherGenerationId, lastScrollGenerationId, scrollGenerationId;
        long contentGenerationId, lastContentGenerationId, fullCaptureGeneration; boolean contentDirtyAll; RectF contentDirty=new RectF();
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
        long generation=e.getFullCaptureGeneration();
        e.invalidateContent(new RectF(0, 10, 100, 20)); e.onDraw();
        check(e.getFullCaptureGeneration()==generation);
        check(e.captures==captures+1 && state.drawable.recordings==before+1 && far.drawable.recordings==farBefore);
        e.invalidateContent(null); e.invalidateContent(new RectF(0, 10, 100, 20)); e.onDraw();
        check(e.getFullCaptureGeneration()!=generation);
        check(e.captures==captures+2 && state.drawable.recordings==before+2 && far.drawable.recordings==farBefore+1);
        e.onDraw(); check(e.captures==captures+2 && state.drawable.recordings==before+2); // Cached again.
        generation=e.getFullCaptureGeneration();
        e.invalidateContent(new RectF(0, 10, 100, 20)); e.scrollGenerationId++; e.onDraw();
        check(e.getFullCaptureGeneration()!=generation);
        generation=e.getFullCaptureGeneration();
        e.positionsDirty=true; e.onDraw(); check(e.getFullCaptureGeneration()==generation);
        e.positionsDirty=true; e.invalidateContent(new RectF(0, 10, 100, 20)); e.onDraw();
        check(e.getFullCaptureGeneration()==generation); // Independent region version and bounds are enough.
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


    @unittest.skipUnless(shutil.which("java"), "Java 17+ is required")
    def test_registrations_survive_detach_and_release_on_destruction(self):
        source = (ROOT / "org/telegram/utils/glass/GlassEngine.java").read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "public void registerDrawable(@NonNull View view, @NonNull GlassDrawable drawable, boolean multiwindow)",
            "public void unregisterDrawable(", "private boolean removeDrawableRegistration(",
            "public void clearDrawableRegistrations()", "public void setRoot(",
            "private boolean checkDrawablePositionsIfNeeded()", "private static class ViewPositionState"))
        run_java(self, "GlassRegistrationHarness", r'''
import java.util.*;
import java.lang.ref.WeakReference;
public class GlassRegistrationHarness {
    @interface NonNull {}
    @interface Nullable {}
    static void check(boolean b) { if (!b) throw new AssertionError(); }
    static class Rect { int left,top,right,bottom; }
    static class RectF {
        float left,top,right,bottom;
        void set(float l,float t,float r,float b) { left=l;top=t;right=r;bottom=b; }
        void set(RectF r) { set(r.left,r.top,r.right,r.bottom); }
        void set(Rect r) { set(r.left,r.top,r.right,r.bottom); }
        boolean isEmpty() { return left>=right || top>=bottom; }
        void offset(float x,float y) { left+=x;right+=x;top+=y;bottom+=y; }
        void inset(float x,float y) { left+=x;right-=x;top+=y;bottom-=y; }
        void union(float l,float t,float r,float b) { set(Math.min(l,left),Math.min(t,top),Math.max(r,right),Math.max(b,bottom)); }
        boolean intersects(float l,float t,float r,float b) { return l<right && t<bottom && r>left && b>top; }
        public boolean equals(Object o) { return o instanceof RectF r && left==r.left && top==r.top && right==r.right && bottom==r.bottom; }
    }
    static class View {
        boolean attached=true;
        int getWidth() { return 400; } int getHeight() { return 400; }
        boolean isAttachedToWindow() { return attached; }
        float getScaleX() { return 1; } float getScaleY() { return 1; }
        Set<OnPostDrawListener> listeners=new HashSet<>();
    }
    static class GlassDrawable {
        void getBoundsWithPaddingInset(Rect r) { r.right=r.bottom=20; }
        void setSourceOffset(float x,float y) {}
        int getOutsetX() { return 0; } int getOutsetY() { return 0; }
        int getAlpha() { return 255; }
        boolean getReservedBounds(Rect r) { return false; }
        boolean hasDisplayList() { return true; }
        boolean shouldHaveDisplayList() { return true; }
    }
    interface OnPostDrawListener { void onDraw(); void onPostDraw(); }
    static class ViewOnPostDrawListener {
        static void addListener(View v,OnPostDrawListener l) { check(v.listeners.add(l)); }
        static void removeListener(View v,OnPostDrawListener l) { check(v.listeners.remove(l)); }
    }
    static class GlassPositionsArray {
        int size;
        void clear() { size=0; }
        void add(RectF r) { size++; }
    }
    static class Merger {
        void merge(GlassPositionsArray src,GlassPositionsArray dst) { dst.size=src.size; }
    }
    static class GlassEngine {
        ArrayList<ViewPositionState> viewPositionStates=new ArrayList<>();
        GlassPositionsArray allVisibleDrawablesWithDisplayListPositions=new GlassPositionsArray(),
            allVisibleDrawablesWithDisplayListPositionsMerged=new GlassPositionsArray(),output=new GlassPositionsArray();
        Merger positionsMerger=new Merger();
        RectF externalCapturePosition=new RectF(),tmpPositionRect=new RectF();
        Rect tmpPositionRect2=new Rect(),tmpReservedRect=new Rect();
        boolean externalCapturePositionInvalidated,hasInvalidatedDrawables;
        int lastRootWidth,lastRootHeight;
        long otherGenerationId;
        View rootView;
        OnPostDrawListener onPostDrawListener=new OnPostDrawListener() {
            public void onDraw() {} public void onPostDraw() {}
        };
        void onDraw() {} void onPostDraw() {}
        boolean computeDrawablePosition(View v, RectF r) { if (!v.attached) return false; r.set(0,0,20,20); return true; }
        boolean isShownInRoot(View v) { return true; }
        METHODS
    }
    public static void main(String[] args) {
        GlassEngine engine=new GlassEngine();
        View root=new View(),view=new View();
        GlassDrawable glass=new GlassDrawable();
        engine.setRoot(root);
        for(int i=0;i<100;i++) engine.registerDrawable(view,glass,true);
        check(engine.viewPositionStates.size()==1 && view.listeners.size()==1);
        check(engine.checkDrawablePositionsIfNeeded());
        check(engine.allVisibleDrawablesWithDisplayListPositionsMerged.size==1);
        view.attached=false;
        check(engine.checkDrawablePositionsIfNeeded() && engine.viewPositionStates.size()==1);
        check(engine.allVisibleDrawablesWithDisplayListPositionsMerged.size==0);
        view.attached=true;
        check(engine.checkDrawablePositionsIfNeeded());
        check(engine.allVisibleDrawablesWithDisplayListPositionsMerged.size==1);
        for(int i=0;i<100;i++) {
            View popup=new View();
            GlassDrawable temporary=new GlassDrawable();
            engine.registerDrawable(popup,temporary,true);
            engine.checkDrawablePositionsIfNeeded();
            engine.unregisterDrawable(temporary);
            check(popup.listeners.isEmpty() && engine.viewPositionStates.size()==1);
            engine.checkDrawablePositionsIfNeeded();
        }
        // Simulate GC losing a drawable while its former host is still reachable.
        engine.viewPositionStates.get(0).drawable.clear();
        check(engine.checkDrawablePositionsIfNeeded());
        check(view.listeners.isEmpty() && engine.viewPositionStates.isEmpty());
        check(engine.allVisibleDrawablesWithDisplayListPositionsMerged.size==0);
        check(!engine.checkDrawablePositionsIfNeeded()); // No redundant refresh.
        engine.registerDrawable(view,glass,true);
        engine.checkDrawablePositionsIfNeeded();
        engine.clearDrawableRegistrations();
        check(root.listeners.isEmpty() && view.listeners.isEmpty());
        check(engine.rootView==null && engine.viewPositionStates.isEmpty());
        engine.registerDrawable(view,glass,true);
        engine.setRoot(root);
        check(engine.checkDrawablePositionsIfNeeded());
        check(engine.allVisibleDrawablesWithDisplayListPositionsMerged.size==1);
    }
}
'''.replace("METHODS", methods))


    def test_position_watcher_removes_expired_popup_subscriptions(self):
        source = (ROOT / "org/telegram/ui/Components/chat/ViewPositionWatcher.java").read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "private static final class Tracked",
            "public void subscribe(@NonNull View view,\n                          @NonNull ViewGroup parentView,\n                          @NonNull OnChangedListener listener,\n                          boolean multiwindow, @Nullable Object owner)",
            "public void unsubscribe(", "private void detachWindowListeners(",
            "public void clear()", "public void shutdown()", "private void attachIfPossible()",
            "private void ensureListening()", "private void detachIfListening()",
            "public boolean onPreDraw()", "private static class ViewOnPreDraw"))
        run_java(self, "PositionWatcherHarness", r'''
import java.lang.ref.WeakReference;
import java.util.*;
public class PositionWatcherHarness {
    @interface NonNull {}
    @interface Nullable {}
    static void check(boolean b) { if (!b) throw new AssertionError(); }
    static class RectF {
        float left,top,right,bottom;
        RectF() {}
        RectF(RectF r) { set(r); }
        void set(RectF r) { set(r.left,r.top,r.right,r.bottom); }
        void set(float l,float t,float r,float b) { left=l;top=t;right=r;bottom=b; }
        void offset(float x,float y) { left+=x;right+=x;top+=y;bottom+=y; }
        public boolean equals(Object o) { return o instanceof RectF r && left==r.left && top==r.top && right==r.right && bottom==r.bottom; }
    }
    static class ViewTreeObserver {
        interface OnPreDrawListener { boolean onPreDraw(); }
        ArrayList<OnPreDrawListener> listeners=new ArrayList<>();
        boolean isAlive() { return true; }
        void addOnPreDrawListener(OnPreDrawListener l) { listeners.add(l); }
        void removeOnPreDrawListener(OnPreDrawListener l) { check(listeners.remove(l)); }
    }
    static class View {
        interface OnAttachStateChangeListener {
            void onViewAttachedToWindow(View v);
            void onViewDetachedFromWindow(View v);
        }
        ArrayList<OnAttachStateChangeListener> listeners=new ArrayList<>();
        ViewTreeObserver observer=new ViewTreeObserver();
        boolean attached=true; int x;
        ViewTreeObserver getViewTreeObserver() { return observer; }
        boolean isAttachedToWindow() { return attached; }
        void addOnAttachStateChangeListener(OnAttachStateChangeListener l) { listeners.add(l); }
        void removeOnAttachStateChangeListener(OnAttachStateChangeListener l) { listeners.remove(l); }
        void getLocationOnScreen(int[] out) { out[0]=x; out[1]=0; }
        int getWidth() { return 50; } int getHeight() { return 30; }
        void setAttached(boolean value) {
            attached=value;
            for(OnAttachStateChangeListener l : new ArrayList<>(listeners)) {
                if(value) l.onViewAttachedToWindow(this); else l.onViewDetachedFromWindow(this);
            }
        }
    }
    static class ViewGroup extends View {}
    interface OnChangedListener { void onPositionChanged(View v,RectF r); }
    static class Watcher implements ViewTreeObserver.OnPreDrawListener,View.OnAttachStateChangeListener {
        View anchorView;
        ViewTreeObserver vto;
        boolean listening,stopped;
        WeakHashMap<View,List<Tracked>> tracked=new WeakHashMap<>();
        RectF tmpRect=new RectF();
        static int[] tmpCords=new int[2];
        Watcher(View anchor) { anchorView=anchor; anchor.addOnAttachStateChangeListener(this); attachIfPossible(); }
        boolean computeRectInParent(View v,View parent,RectF result) {
            result.set(v.x,0,v.x+50,30); return true;
        }
        public void onViewAttachedToWindow(View v) { attachIfPossible(); }
        public void onViewDetachedFromWindow(View v) { detachIfListening(); }
        METHODS
    }
    public static void main(String[] args) {
        ViewGroup anchor=new ViewGroup();
        View popup=new View();
        Watcher w=new Watcher(anchor);
        Object owner=new Object();
        int[] updates={0};
        w.subscribe(popup,anchor,(v,r)->updates[0]++,true,owner);
        check(popup.observer.listeners.size()==1);
        w.onPreDraw(); check(updates[0]==1);
        popup.setAttached(false); check(popup.observer.listeners.isEmpty());
        popup.setAttached(true); check(popup.observer.listeners.size()==1);
        popup.x=10; w.onPreDraw(); check(updates[0]==2);
        w.tracked.get(popup).get(0).owner.clear();
        w.onPreDraw();
        check(popup.listeners.isEmpty() && popup.observer.listeners.isEmpty() && w.tracked.get(popup).isEmpty());
        w.subscribe(popup,anchor,(v,r)->updates[0]++,true,owner);
        w.unsubscribe(popup); check(popup.observer.listeners.isEmpty());
        w.subscribe(popup,anchor,(v,r)->updates[0]++,true,owner);
        w.shutdown();
        check(popup.observer.listeners.isEmpty() && anchor.observer.listeners.isEmpty());
        w.onPreDraw(); w.subscribe(popup,anchor,(v,r)->updates[0]++,true,owner);
        check(popup.observer.listeners.isEmpty() && anchor.observer.listeners.isEmpty());
    }
}
'''.replace("METHODS", methods))


if __name__ == "__main__":
    unittest.main()
