"""Cold-cache compilation and lazy interaction allocation regressions."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatOpeningPerformanceTest(unittest.TestCase):
    def test_history_measures_height_only_when_positioning_unread_marker(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text()
        condition = re.search(r'boolean measureUnreadHeight = ([^;]+);', source).group(1)
        run_java(self, 'UnreadHeightHarness', r"""
public class UnreadHeightHarness {
    static final int MODE_SAVED=2;
    int chatMode, first_unread_id, load_type;
    boolean thread, quick;
    boolean isThreadChat(){return thread;}
    boolean isQuickRepliesOrWelcomeMessagesMode(){return quick;}
    boolean measure(){return CONDITION;}
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        var h=new UnreadHeightHarness();
        for(int type=0;type<5;type++){
            h.load_type=type;
            h.first_unread_id=0;check(!h.measure());
            h.first_unread_id=3;check(h.measure()==(type==2));
        }
        h.load_type=2;check(h.measure());
        h.thread=true;check(!h.measure());h.thread=false;
        h.quick=true;check(!h.measure());h.quick=false;
        h.chatMode=MODE_SAVED;check(!h.measure());
    }
}
""".replace('CONDITION', condition))
        self.assertIn('if (measureUnreadHeight && approximateHeightSum', source)
        self.assertIn('measureUnreadHeight = false;\n                if ((approximateHeightSum', source)

    def test_reply_layouts_are_created_only_on_demand(self):
        source = (ROOT / 'org/telegram/ui/Components/ChatReplyContainer.java').read_text()
        code = '\n'.join(method(source, sig) for sig in (
            'public ChatReplyContainer(Context context, Theme.ResourcesProvider resourcesProvider)',
            'private Layout ensureLayout(int index)', 'public Layout current()'))
        run_java(self, 'ReplyLazyHarness', r"""
public class ReplyLazyHarness {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static class Context {}
    static class Theme {static class ResourcesProvider {}}
    static class View {static final int VISIBLE=0,GONE=8;}
    static class Gravity {static final int FILL=0;}
    static class LayoutHelper {
        static final int MATCH_PARENT=-1;
        static Object createFrame(int w,int h,int g){return null;}
    }
    static class FrameLayout {
        Context context; int children;
        FrameLayout(Context c){context=c;}
        Context getContext(){return context;}
        void addView(Layout view,Object p){children++;}
    }
    static class Layout {
        static int created;
        int visibility;
        Layout(Context c,Theme.ResourcesProvider p){created++;}
        void setVisibility(int v){visibility=v;}
    }
    static class ChatReplyContainer extends FrameLayout {
        final Theme.ResourcesProvider resourcesProvider;
        final Layout[] layouts=new Layout[2];
        METHODS
    }
    public static void main(String[] args){
        var c=new ChatReplyContainer(new Context(),new Theme.ResourcesProvider());
        check(Layout.created==0 && c.children==0);
        var first=c.current();check(first.visibility==View.VISIBLE && Layout.created==1);
        check(c.current()==first && c.children==1);
        var second=c.ensureLayout(1);check(second!=first && second.visibility==View.GONE);
        check(c.ensureLayout(1)==second && c.children==2);
    }
}
""".replace('METHODS', code))

    def test_preallocated_cells_are_single_use_and_bound_to_context_account_theme(self):
        source = (ROOT / 'org/telegram/ui/Cells/ChatMessageCellPool.java').read_text()
        pool = source[source.index('public final class ChatMessageCellPool'):]
        run_java(self, 'ChatCellPoolHarness', r"""
import java.util.ArrayDeque;
public class ChatCellPoolHarness {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static class Context {}
    static class Trace { static int depth; static void beginSection(String s){depth++;} static void endSection(){depth--;} }
    static class Theme {
        static int generation;
        static int getThemeGenerationId(){return generation;}
        static class ResourcesProvider {}
    }
    static class ChatMessageSharedResources { ChatMessageSharedResources(Context c){} }
    static class ChatMessageCell {
        static int created;
        final Context context; final int account;
        ChatMessageSharedResources resources; Theme.ResourcesProvider provider;
        ChatMessageCell(Context c,int a,boolean parent,ChatMessageSharedResources r,Theme.ResourcesProvider p){
            created++;context=c;account=a;resources=r;provider=p;
        }
        void setSharedResources(ChatMessageSharedResources r){resources=r;}
        void setResourcesProvider(Theme.ResourcesProvider p){provider=p;}
    }
    POOL
    public static void main(String[] args){
        Context context=new Context(),other=new Context();
        ChatMessageCellPool pool=new ChatMessageCellPool(context);
        for(int i=0;i<19;i++)check(pool.prewarmOne(1));
        check(!pool.prewarmOne(1));check(!pool.prewarmOne(1));
        check(ChatMessageCell.created==20 && Trace.depth==0);
        ChatMessageSharedResources resources=new ChatMessageSharedResources(context);
        Theme.ResourcesProvider provider=new Theme.ResourcesProvider();
        var first=pool.obtain(context,1,resources,provider);
        check(first.resources==resources && first.provider==provider && ChatMessageCell.created==20);
        check(pool.obtain(context,1,resources,provider)!=first && ChatMessageCell.created==20);
        check(pool.obtain(other,1,resources,provider).context==other && ChatMessageCell.created==21);
        check(pool.obtain(context,2,resources,provider).account==2 && ChatMessageCell.created==22);
        Theme.generation++;
        check(pool.obtain(context,1,resources,provider).provider==provider && ChatMessageCell.created==23);
        pool.prewarmOne(2);check(ChatMessageCell.created==24);
        check(pool.obtain(context,2,resources,provider).account==2 && ChatMessageCell.created==24);
        pool.clear();pool.obtain(context,2,resources,provider);check(ChatMessageCell.created==25);
    }
}
""".replace('POOL', pool.replace('public final class', 'static final class', 1)))

    def test_empty_chat_contents_are_created_only_when_shown(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text()
        code = (method(source, 'private void createEmptyView(boolean recreate)')
                + method(source, 'private void ensureEmptyViewContent()'))
        run_java(self, 'LazyEmptyChatHarness', r"""
public class LazyEmptyChatHarness {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static class Trace { static void beginSection(String s){} static void endSection(){} }
    static class View { static final int VISIBLE=0, INVISIBLE=4, GONE=8; }
    static class Gravity { static final int CENTER=1; }
    static class LayoutHelper {
        static final int MATCH_PARENT=-1,WRAP_CONTENT=-2;
        static Object createFrame(int w,int h,int g){return null;}
    }
    static class FrameLayout extends View {
        int children,visibility=VISIBLE;
        FrameLayout(Object c){}
        void setVisibility(int v){visibility=v;}
        int getVisibility(){return visibility;}
        int getChildCount(){return children;}
        void addView(FrameLayout v,int index,Object p){children++;}
        void removeAllViews(){children=0;}
        void setTranslationX(float x){}
    }
    FrameLayout emptyViewContainer;
    Object currentEncryptedChat,emptyViewContent,emptyView,greetingsViewContainer,quickRepliesEmptyView,businessLinksEmptyView,bigEmptyView;
    FrameLayout contentView=new FrameLayout(this);
    int builds;
    Object getContext(){return this;}
    int getSideMenuWidth(){return 0;}
    void createEmptyViewContent(){builds++;emptyViewContainer.children++;}
    METHODS
    public static void main(String[] args){
        var chat=new LazyEmptyChatHarness();
        chat.createEmptyView(false);check(chat.builds==0);
        chat.emptyViewContainer.setVisibility(View.GONE);check(chat.builds==0);
        chat.emptyViewContainer.setVisibility(View.VISIBLE);check(chat.builds==1);
        chat.emptyViewContainer.setVisibility(View.VISIBLE);check(chat.builds==1);
        chat.createEmptyView(true);check(chat.builds==2);
        chat.emptyViewContainer.setVisibility(View.GONE);
        chat.createEmptyView(true);check(chat.builds==2);
        chat.emptyViewContainer.setVisibility(View.VISIBLE);check(chat.builds==3);
        var encrypted=new LazyEmptyChatHarness();encrypted.currentEncryptedChat=new Object();
        encrypted.createEmptyView(false);check(encrypted.builds==1);
    }
}
""".replace('METHODS', code.replace('android.os.Trace', 'Trace')))

    def test_header_blur_preserves_bounds_and_returns_to_sharp_source(self):
        src = (ROOT / 'org/telegram/ui/Components/NavigationHeaderButtons.java').read_text()
        code = method(src, 'private final class ForegroundBlur') + method(src, 'private RenderEffect foregroundBlurEffect(')
        run_java(self, 'TitleBlur', """
public class TitleBlur {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static class NekoConfig { static boolean ios27LiquidGlass=true; }
    static class AndroidUtilities { static float dpf2(float dp){return dp*3;} }
    static class DownscaleScrollableNoiseSuppressor { static float downscaleRadius(float r,float s){return r/s;} }
    static class Shader { static class TileMode { static int DECAL=0; } }
    static class RenderEffect {
        float radius;
        static RenderEffect createBlurEffect(float x,float y,int mode){
            RenderEffect e=new RenderEffect();e.radius=x;return e;
        }
    }
    static class Canvas {
        RenderNode node;float sx,sy,tx,ty;
        void drawRenderNode(RenderNode n){node=n;}
        void scale(float x,float y){sx=x;sy=y;}
        void translate(float x,float y){tx=x;ty=y;}
    }
    static class RenderNode {
        int l,t,w,h,records;float sx,sy,px,py,alpha;
        RenderEffect effect; Canvas recording;
        RenderNode(String name){}
        int getLeft(){return l;} int getTop(){return t;}
        int getWidth(){return w;} int getHeight(){return h;}
        void setPivotX(float x){px=x;} void setPivotY(float y){py=y;}
        void setScaleX(float x){sx=x;} void setScaleY(float y){sy=y;}
        void setRenderEffect(RenderEffect e){effect=e;}
        void setAlpha(float a){alpha=a;}
        boolean setPosition(int x,int y,int r,int b){
            boolean changed=x!=l || y!=t || r!=l+w || b!=t+h;
            l=x;t=y;w=r-x;h=b-y;return changed;
        }
        boolean hasDisplayList(){return recording!=null;}
        Canvas beginRecording(){records++;return recording=new Canvas();}
        void endRecording(){} void discardDisplayList(){recording=null;}
    }
    float FOREGROUND_BLUR_STEP_DP=.5f;
    RenderEffect[] foregroundBlurs=new RenderEffect[21],reducedBlurs=new RenderEffect[21];
    METHODS
    void test(){
        ForegroundBlur blur=new ForegroundBlur();Canvas out=new Canvas();
        RenderNode src=new RenderNode("title");src.setPosition(-30,20,1205,471);
        blur.draw(out,src,.8f,2);check(out.node==src && src.effect.radius==3);
        blur.draw(out,src,.4f,8);RenderNode low=out.node;
        check(low!=src && low.w==618 && low.h==226 && low.l==-30 && low.t==20);
        check(low.recording.node==src && low.recording.tx==30 && low.recording.ty==-20);
        check(low.recording.sx*low.sx==1 && low.recording.sy*low.sy==1);
        check(low.alpha==.4f && low.effect.radius==6 && src.alpha==1 && src.effect==null);
        blur.draw(out,src,.3f,9);check(low.records==1);
        src.setPosition(0,0,323,323);blur.draw(out,src,.2f,9);
        check(low.records==2 && low.w==162 && low.h==162 && low.recording.tx==0);
        blur.draw(out,src,1,0);check(out.node==src && src.effect==null && src.alpha==1);
        NekoConfig.ios27LiquidGlass=false;blur.draw(out,src,.4f,8);
        check(out.node==src && src.effect.radius==12);
        blur.release();check(!low.hasDisplayList());
    }
    public static void main(String[] args){new TitleBlur().test();}
}
""".replace('METHODS', code))

    def test_history_during_navigation_updates_glass_without_row_animations(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text()
        code = method(source, 'private void updateChatItemAnimator(')
        start = method(source, 'public void onTransitionAnimationStart(')
        self.assertIn('updateChatItemAnimator(false);', start)
        adapter = source[source.index('class ChatActivityAdapter'):]
        for signature in ('public void notifyDataSetChanged(boolean animated)',
                          'public void notifyItemChanged(int position)', 'public void notifyItemRangeChanged(',
                          'public void notifyItemInserted(', 'public void notifyItemMoved(',
                          'public void notifyItemRangeInserted(', 'public void notifyItemRemoved(int position)',
                          'public void notifyItemRemoved(int position, boolean thanos)', 'public void notifyItemRangeRemoved('):
            self.assertIn('updateChatItemAnimator(', method(adapter, signature))
        run_java(self, 'ChatNavigationRows', r'''
public class ChatNavigationRows {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static class RecyclerView {
        static class ItemAnimator {}
        ItemAnimator animator;int changes;
        ItemAnimator getItemAnimator(){return animator;}
        void setItemAnimator(ItemAnimator next){animator=next;changes++;}
    }
    RecyclerView chatListView=new RecyclerView();
    RecyclerView.ItemAnimator chatListItemAnimator=new RecyclerView.ItemAnimator();
    boolean fadeBlurNavigationGesture;
    int navigationGlassWidth,navigationGlassHeight,fadeBlurSnapshotWidth,fadeBlurSnapshotHeight;
    int glassRefreshes,fadeRefreshes;
    ChatNavigationRows getGlassEngine(){return this;}
    void invalidateContent(Object area){check(area==null);glassRefreshes++;}
    void invalidateFadeBlur(){fadeRefreshes++;}
    METHOD
    public static void main(String[] args){
        ChatNavigationRows c=new ChatNavigationRows();
        c.updateChatItemAnimator(true);
        check(c.chatListView.animator==c.chatListItemAnimator && c.chatListView.changes==1);
        c.fadeBlurNavigationGesture=true;
        for(int i=0;i<50;i++){
            c.navigationGlassWidth=c.fadeBlurSnapshotWidth=1080;
            c.navigationGlassHeight=c.fadeBlurSnapshotHeight=2400;
            c.updateChatItemAnimator(true);
            check(c.chatListView.animator==null && c.chatListView.changes==2);
            check(c.navigationGlassWidth==0 && c.navigationGlassHeight==0);
            check(c.fadeBlurSnapshotWidth==0 && c.fadeBlurSnapshotHeight==0);
        }
        check(c.glassRefreshes==50 && c.fadeRefreshes==50);
        c.fadeBlurNavigationGesture=false;
        c.updateChatItemAnimator(true);
        check(c.chatListView.animator==c.chatListItemAnimator && c.chatListView.changes==3);
        check(c.glassRefreshes==50 && c.fadeRefreshes==50);
        c.updateChatItemAnimator(false);check(c.chatListView.animator==null);
        c.chatListView=null;c.updateChatItemAnimator(true);
    }
}
'''.replace('METHOD',code))

    def test_shader_cache_misses_never_compile_on_the_caller(self):
        source = (ROOT / 'org/telegram/ui/Components/blur3/GlassShaderCache.java').read_text()
        imports = '\n'.join(re.findall(r'^import java\..*;', source, re.M))
        worker = source[source.index('private static final ThreadPoolExecutor worker ='):source.index('static void prewarm(')]
        source = ('static final class GlassShaderCache {' + worker + method(source, 'private static final class Pool<T>')
                  + 'static final Pool<RuntimeShader> standard = new Pool<>(() -> "plain", RuntimeShader::new, 2);'
                  + method(source, 'static RuntimeShader acquireTelegramLens(') + '}')
        harness = r'''
IMPORTS
public class CacheHarness {
    static void check(boolean v) { if (!v) throw new AssertionError(); }
    static final java.util.concurrent.ConcurrentLinkedQueue<Runnable> ui = new java.util.concurrent.ConcurrentLinkedQueue<>();
    static final java.util.concurrent.CountDownLatch compileGate = new java.util.concurrent.CountDownLatch(1);
    static class RuntimeShader {
        final String code;
        RuntimeShader(String code) {
            check(Thread.currentThread().getName().equals("GlassShaderWarmup"));
            this.code = code;
            if (code.equals("bad")) throw new IllegalArgumentException();
            if (code.equals("blocked")) try { compileGate.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
        }
    }
    static class Process { static int THREAD_PRIORITY_BACKGROUND; static void setThreadPriority(int p) {} }
    static class AndroidUtilities {
        static String readRes(int id) { return "resource:" + id; }
        static void runOnUIThread(Runnable r) { ui.add(r); }
    }
    static class FileLog { static void e(Throwable t) {} }
    CACHE
    interface Condition { boolean get(); }
    static void await(Condition c) throws Exception {
        long until = System.nanoTime() + 5_000_000_000L;
        while (!c.get()) {
            if (System.nanoTime() > until) throw new AssertionError("Worker stalled");
            Thread.sleep(1);
        }
    }
    public static void main(String[] args) throws Exception {
        try {
            GlassShaderCache.Pool<RuntimeShader> p = new GlassShaderCache.Pool<>(() -> "blocked", RuntimeShader::new, 2);
            int[] callbacks = {0}; Runnable ready = () -> callbacks[0]++;
            check(p.acquire(ready) == null);
            check(p.acquire(ready) == null); // one callback per consumer
            check(ui.isEmpty());
            compileGate.countDown();
            await(() -> { synchronized (p) { return p.ready.size() == 2; } });
            Runnable r; while ((r = ui.poll()) != null) r.run();
            check(callbacks[0] == 1);
            RuntimeShader a = p.acquire(null), b = p.acquire(null);
            check(a != null && b != null && a != b); // mutable uniforms never shared
            GlassShaderCache.Pool<RuntimeShader> standard = GlassShaderCache.standard;
            standard.refill();
            await(() -> { synchronized (standard) { return standard.ready.size() == 2; } });
            a = GlassShaderCache.acquireTelegramLens();
            b = GlassShaderCache.acquireTelegramLens();
            check(a != b && a.code.equals("plain") && b.code.equals("plain"));
            GlassShaderCache.Pool<RuntimeShader> failed = new GlassShaderCache.Pool<>(() -> "bad", RuntimeShader::new, 1);
            check(failed.acquire(ready) == null);
            await(failed::hasFailed);
            await(() -> !ui.isEmpty());
            while ((r = ui.poll()) != null) r.run();
            check(callbacks[0] == 2 && failed.acquire(ready) == null);
            synchronized (failed) { check(failed.waiting.isEmpty()); }
        } finally { compileGate.countDown(); GlassShaderCache.worker.shutdownNow(); }
    }
}
'''.replace('IMPORTS', imports).replace('CACHE', source)
        run_java(self, 'CacheHarness', harness)

    def test_untouched_liquid_controls_allocate_no_springs(self):
        source = (ROOT / 'org/telegram/ui/Components/LiquidTouchEffect.java').read_text()
        methods = '\n'.join(method(source, s) for s in (
            'public LiquidTouchEffect(View host)', 'private void ensureSprings()',
            'private SpringAnimation spring(Update update)', 'public void reset()'))
        methods = methods.replace('public LiquidTouchEffect(View host)', 'Effect(View host)')
        harness = r'''
public class SpringHarness {
    static void check(boolean v) { if (!v) throw new AssertionError(); }
    static class View { int invalidations; void invalidate() { invalidations++; } }
    static class AndroidUtilities { static void cancelRunOnUIThread(Runnable r) {} }
    static class PorterDuff { static class Mode { static int ADD; } }
    static class PorterDuffXfermode { PorterDuffXfermode(int mode) {} }
    static class Paint { void setXfermode(Object mode) {} }
    static class FloatValueHolder {}
    static class SpringForce {
        SpringForce(float v) {} SpringForce setDampingRatio(float v) { return this; }
        SpringForce setStiffness(float v) { return this; }
    }
    interface Listener { void update(Object a, float v, float velocity); }
    static class SpringAnimation {
        static int creations;
        SpringForce force;
        SpringAnimation(FloatValueHolder h) { creations++; }
        void setSpring(SpringForce f) { force=f; } SpringForce getSpring() { return force; }
        void setMinimumVisibleChange(float v) {}
        void addUpdateListener(Listener l) {} void cancel() {} void setStartValue(float v) {}
    }
    static class Effect {
        View host; Paint glowPaint = new Paint();
        SpringAnimation press, returnX, returnY, glowAnimation, dissipationAnimation;
        float glowProgress, dissipationProgress; boolean glowReleased;
        float progress, offsetX, offsetY; int pointerId=-1;
        float pressDamping=.5f,pressStiffness=300f;
        boolean releasePending; long minimumPressDuration;
        Runnable releasePress = () -> {};
        interface Update { void set(float v); }
        void invalidateHost() { host.invalidate(); }
        METHODS
    }
    public static void main(String[] args) {
        View host = new View(); Effect[] effects = new Effect[100];
        for (int i=0; i<effects.length; i++) { effects[i]=new Effect(host); effects[i].reset(); }
        check(SpringAnimation.creations == 0 && host.invalidations == 0);
        Effect active=effects[0]; active.ensureSprings(); active.ensureSprings();
        check(SpringAnimation.creations == 5);
        check(active.glowAnimation != null && active.dissipationAnimation != null);
        active.progress=.5f; active.reset();
        check(host.invalidations == 1 && active.progress == 0);
        active.reset(); check(host.invalidations == 1);
    }
}
'''.replace('METHODS', methods)
        run_java(self, 'SpringHarness', harness)


if __name__ == '__main__':
    unittest.main()
