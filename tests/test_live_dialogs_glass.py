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
