"""Cold-cache compilation and lazy interaction allocation regressions."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatOpeningPerformanceTest(unittest.TestCase):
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
