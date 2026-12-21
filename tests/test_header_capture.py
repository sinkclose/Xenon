"""Exercise the production header geometry without starting an Android build."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class HeaderCaptureTest(unittest.TestCase):
    def test_wide_header_stops_requesting_frames(self):
        source = (ROOT / 'org/telegram/ui/Components/HeaderButtonSpring.java').read_text()
        run_java(self, 'HeaderMotion', '''
public class HeaderMotion {
    static SPRING
    public static void main(String[] args) {
        for (int hz : new int[]{120, 144, 60, 90}) {
            HeaderButtonSpring spring = new HeaderButtonSpring(132);
            for (float target : new float[]{1040, 1025, 132}) {
                spring.target = target;
                int i = 0;
                while (i < hz * 5 && spring.advance(((i+1)*1000/hz - i*1000/hz)/1000f, true)) i++;
                if (i == 0 || i == hz * 5 || spring.value != target || spring.advance(1f/hz, true))
                    throw new AssertionError(hz + " Hz: " + spring.value + " -> " + target);
            }
        }
    }
}
'''.replace('SPRING', method(source, 'public final class HeaderButtonSpring')))

    def test_kernel_padding_and_progressive_profile(self):
        node = (ROOT / 'org/telegram/utils/glass/source/GlassSourceRenderNode.java').read_text()
        controller = (ROOT / 'org/telegram/ui/Components/ProgressiveFadeBlurController.java').read_text()
        run_java(self, 'HeaderGeometry', """
public class HeaderGeometry {
    static class AndroidUtilities { static int dp(int value) { return value * 3; } }
    static int fadeZoneTop = 470, progressiveBlurZoneTop = -1, ios27Bottom = 340;
    static boolean ios27Dimming;
    HEIGHT
    PROFILE
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        HeaderGeometry h = new HeaderGeometry();
        for (int p : new int[]{1, 2, 3, 5}) {
            for (int edge = 1; edge <= 2780; edge++) {
                int height = headerCaptureHeight(2780, edge, 9.5f, p);
                check(height <= 2780 && height >= Math.min(2780, edge + 29 + 2*p));
                check(height == 2780 || height % (32*p) == 0);
            }
            int crop = headerCaptureHeight(2780, fadeZoneTop, 9, p);
            check(crop < 700);
            for (boolean dim : new boolean[]{true, false}) {
                ios27Dimming = dim;
                check(Math.abs(h.progressiveTopFraction(crop)*crop
                        - h.progressiveTopFraction(2780)*2780) < .001f);
            }
        }
        check(headerCaptureHeight(2780, 0, 10, 2) == 2780);
    }
}
""".replace('HEIGHT', method(node, 'public static int headerCaptureHeight('))
    .replace('PROFILE', method(controller, 'private float progressiveTopFraction(')))

    def test_menu_replaces_rounded_lens_with_union_field(self):
        shader = (ROOT.parent / 'res/raw/ios27_liquid_glass.agsl').read_text()
        cache = (ROOT / 'org/telegram/ui/Components/blur3/GlassShaderCache.java').read_text()
        target, replacement = re.search(r'\.replace\("([^"]+// MENU_DISTANCE)",\s*"([^"]+)"', cache).groups()
        self.assertEqual(shader.count(target), 1)
        menu = shader.replace(target, replacement)
        self.assertIn('return liquidFieldGradient(coord);', method(menu, 'float3 glassField('))
        self.assertNotIn('roundedLensField(', method(menu, 'float3 glassField('))

    def test_header_filter_preserves_sharp_plane(self):
        node = (ROOT / 'org/telegram/utils/glass/source/GlassSourceRenderNode.java').read_text()
        methods = '\n'.join(method(node, name) for name in (
            'public void setHeaderBlur(', 'public void setPixelation(', 'private int captureSize(',
            'public RecordingCanvas beginRecording(', 'public void endRecording()'))
        methods = methods.replace('org.telegram.messenger.', '').replace('zxc.iconic.xenon.', '')
        run_java(self, 'HeaderPlanes', """
public class HeaderPlanes {
    static class NekoConfig {
        static boolean ios27LiquidGlass=true;
        static float radius;
        static float getGlassBlurRadiusDp(){return radius;}
    }
    static class AndroidUtilities {static float dpf2(float v){return v;} static int dp(int v){return v;}}
    static class SharedConfig {static boolean chatBlurEnabled(){return true;}}
    static class DownscaleScrollableNoiseSuppressor {static float downscaleRadius(float r,float s){return r/s;}}
    static class RecordingCanvas {
        float x=1,y=1;
        void scale(float a,float b){x*=a;y*=b;}
        void drawRenderNode(RenderNode r){}
    }
    static class RenderNode {
        int w,h; float x,y;
        RecordingCanvas canvas;
        RenderNode(String name){}
        void setPosition(int l,int t,int w,int h){this.w=w;this.h=h;}
        void setPivotX(float v){} void setPivotY(float v){}
        void setScaleX(float v){x=v;} void setScaleY(float v){y=v;}
        float getScaleX(){return x;} float getScaleY(){return y;}
        RecordingCanvas beginRecording(){return canvas=new RecordingCanvas();}
        RecordingCanvas beginRecording(int w,int h){return beginRecording();}
        void endRecording(){}
    }
    RenderNode renderNode=new RenderNode("blur"),sharpNode;
    boolean inRecording,fullSizeSharpPlane;
    float pixelationScale=1, radius;
    RecordingCanvas recordingCanvas;
    void setPlainBlur(float v){radius=v;}
    void setGlassBlur(float v){radius=-1;}
    void setElementBlur(){radius=-2;}
    METHODS
    static void check(boolean ok){if(!ok) throw new AssertionError();}
    public static void main(String[] args){
        HeaderPlanes p=new HeaderPlanes();
        for(int r:new int[]{43,10,0,20}){
            NekoConfig.radius=r;
            p.setHeaderBlur(true);
            int k=r>=16?4:r>=8?2:1;
            p.beginRecording(1264,663); p.endRecording();
            check(p.sharpNode.w==1264 && p.sharpNode.h==663 && p.sharpNode.canvas.y==1);
            check(p.renderNode.w==1264/k && p.renderNode.h==Math.round(663f/k));
            check(Math.abs(p.renderNode.y*p.renderNode.canvas.y-1)<.00001 && p.radius==r/(float)k);
        }
        p.setHeaderBlur(false);check(p.pixelationScale==1 && p.radius==-2);
        NekoConfig.ios27LiquidGlass=false;
        p.setHeaderBlur(true);check(p.radius==-1);
    }
}
""".replace('METHODS',methods))
