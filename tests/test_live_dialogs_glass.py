"""Regression checks for the live dialogs backdrop and the stationary lens."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


UI = ROOT / 'org/telegram/ui'


class LiveGlassTest(unittest.TestCase):
    def test_resting_tint_matches_shader(self):
        source = (UI / 'Components/NativeTabLens.java').read_text()
        shader = method(source, 'float3 bodyColor(')
        rows = re.findall(r'dot\(v,float4\(([^)]+)\)', shader)
        self.assertEqual(len(rows), 6)
        reference = ','.join(rows).replace(' ', '')
        run_java(self, 'TintTest', """
public class TintTest {
    record ColorMatrixColorFilter(float[] matrix) {}
    TINT
    public static void main(String[] args) {
        double[] reference = {REF};
        for (int mode = 0; mode < 2; mode++) {
            float[] values = restingTint(mode == 0).matrix();
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 5; col++) {
                    int i = 12 * mode + 4 * row;
                    double expected = col == 4 ? reference[i+3]*255 : col == 3 ? 0 : reference[i+col];
                    if (Math.abs(values[row*5+col] - expected) > .00001) throw new AssertionError();
                }
            }
            for (int i = 15; i < 20; i++) if (values[i] != (i == 18 ? 1 : 0)) throw new AssertionError();
        }
    }
}
""".replace('TINT', method(source, 'private static ColorMatrixColorFilter restingTint('))
    .replace('REF', reference))

    def test_resting_lens_does_not_compile_or_depend_on_lifted_shader(self):
        source = (UI / 'Components/NativeTabLens.java').read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "private static void record(", "public boolean draw("))
        run_java(self, "RestingLens", """
public class RestingLens {
    interface Layer { void draw(Canvas c); }
    static class NekoConfig { static boolean ios27LiquidGlass=true; }
    static class Theme { static boolean isCurrentThemeDark() { return false; } }
    static class org { static class telegram { static class messenger { static class FileLog {
        static void e(Exception error) {}
    } } } }
    static class Shader { enum TileMode { CLAMP } }
    static class RuntimeShader {
        static int compilations; static boolean fail;
        RuntimeShader(String src) { compilations++; if (fail) throw new IllegalArgumentException(); }
    }
    static class RenderEffect {
        static Object createColorFilterEffect(Object tint, Object effect) { return new Object(); }
        static Object createBlurEffect(float x,float y,Shader.TileMode mode) { return new Object(); }
    }
    static class RectF {
        boolean isEmpty() { return false; } float width() { return 100; } float height() { return 50; }
        float centerX() { return 50; } float centerY() { return 25; }
    }
    static class Path {}
    static class Canvas {
        void translate(float x,float y) {}
        int save() { return 1; }
        void restore() {}
        void restoreToCount(int n) {}
        void clipPath(Path path) {}
        void clipRect(int a,int b,int c,int d) {}
        void drawRenderNode(RenderNode node) {}
    }
    static class RenderNode {
        int w,h; boolean recorded;
        RenderNode(String n) {}
        void setPosition(int l,int t,int r,int b) { w=r-l; h=b-t; }
        Canvas beginRecording() { return new Canvas(); }
        void endRecording() { recorded=true; }
        void setRenderEffect(Object e) {}
        boolean hasDisplayList() { return recorded; }
        int getWidth() { return w; } int getHeight() { return h; }
    }
    static class ControlLensMotion { static float restingWeight(float lift) { return .5f; } }
    static float density=2;
    static final String SOURCE="";
    RenderNode atlas=new RenderNode("atlas"),surface=new RenderNode("surface"),idle=new RenderNode("idle"),restingLens;
    RuntimeShader shader;
    float blurDensity,restingDensity;
    boolean restingDark,failed;
    int backgrounds,foregrounds;
    Object restingTint(boolean dark) { return new Object(); }
    void updateOptics(int w,int h,float width,float height,float lift,float resting) {}
    METHODS
    boolean frame(float lift) {
        return draw(new Canvas(),new RectF(),new Path(),lift,c -> backgrounds++,c -> foregrounds++);
    }
    static void check(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) {
        RestingLens lens=new RestingLens();
        for(int n=0;n<100;n++) check(lens.frame(0));
        check(RuntimeShader.compilations==0 && lens.backgrounds==100 && lens.foregrounds==100);
        check(lens.frame(.5f) && RuntimeShader.compilations==1);
        check(lens.frame(0) && RuntimeShader.compilations==1);
        RuntimeShader.fail=true;
        RestingLens failed=new RestingLens();
        check(!failed.frame(.5f));
        check(failed.frame(0)); // Resting glass can still use its own blur.
        check(RuntimeShader.compilations==2 && failed.backgrounds==1 && failed.foregrounds==1);
    }
}
""".replace("METHODS", methods))

    def test_live_page_reuse_and_recovery(self):
        source = (UI / 'Components/ProgressiveFadeBlurController.java').read_text()
        listener = source[source.index('    private final ViewTreeObserver.OnPreDrawListener'):source.index('    private boolean updatePending;')]
        run_java(self, 'LivePage', """
import java.util.ArrayList;
public class LivePage {
    static class ViewTreeObserver { interface OnPreDrawListener { boolean onPreDraw(); } }
    static class View { boolean isDirty() { return true; } }
    View captureView = new View();
    ArrayList<View> additionalCaptureViews = new ArrayList<>();
    boolean captureOnDraw=true, dialogsBlurAllowed=true, continuousUpdating=true;
    boolean capturePending, lastCaptureHadEdgeEffects, lost;
    int recordedWidth=1264, recordedHeight=576, records, drawTraversal;
    long transform, lastCaptureTransform;
    Object contentCapture = this;
    LivePage source=this;
    boolean needUpdateDisplayList(int w,int h) { return lost; }
    boolean hasActiveEdgeEffects() { throw new AssertionError(); }
    void scheduleUpdate(long delay) { throw new AssertionError(); }
    long captureTransform() { return transform; }
    void invalidate() { records++; capturePending=false; lastCaptureTransform=transform; lost=false; }
    LIVE
    LISTENER
    public static void main(String[] args) {
        LivePage p=new LivePage();
        for(int i=0;i<120;i++) p.drawCountListener.onPreDraw();
        if (p.records!=0) throw new AssertionError();
        p.transform++; p.drawCountListener.onPreDraw();
        p.capturePending=true; p.drawCountListener.onPreDraw();
        p.lost=true; p.drawCountListener.onPreDraw();
        p.drawCountListener.onPreDraw();
        if (p.records!=3) throw new AssertionError();
        p.dialogsBlurAllowed=false; p.drawCountListener.onPreDraw();
        if (p.records!=4) throw new AssertionError();
    }
}
""".replace('LIVE', method(source, 'private boolean usesLivePages(')).replace('LISTENER', listener))
