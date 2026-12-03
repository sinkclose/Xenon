"""Run production capture geometry and optical profiles without an Android device."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java

RAW = ROOT.parent / "res/raw"


class GlassRegressionsTest(unittest.TestCase):
    def test_settings_generation_and_source_routing(self):
        engine = (ROOT / "org/telegram/utils/glass/GlassEngine.java").read_text()
        drawable = (ROOT / "org/telegram/ui/Components/blur3/drawable/BlurredBackgroundDrawable.java").read_text()
        methods = "\n".join(method(engine, signature) for signature in (
            "private static void checkGlassSettings()", "public static int getGlassSettingsGenerationId()"))
        methods += "\n" + method(drawable, "private GlassSource pickSource()")
        run_java(self, "SettingsRoutingHarness", r'''
public class SettingsRoutingHarness {
    static class LiteMode {
        static int FLAG_CHAT_BLUR=1,FLAG_LIQUID_GLASS=2; static int flags;
        static boolean isEnabled(int f) { return (flags&f)!=0; }
    }
    static class GlassSettings {
        boolean isBlurEnabled,isLiquidGlassEnabled;
        GlassSettings(boolean b,boolean g) { isBlurEnabled=b;isLiquidGlassEnabled=g; }
    }
    static class GlassSource {}
    static GlassSettings glassSettings;
    static int glassSettingsGenerationId;
    GlassSource glassSource=new GlassSource(),frostedSource=new GlassSource(),staticSource=new GlassSource();
    GlassSettings getGlassSettings() { return glassSettings; }
    boolean isLiquidGlassEffectEnabled() { return glassSettings.isLiquidGlassEnabled; }
    METHODS
    static void check(boolean ok) { if(!ok) throw new AssertionError("Stale settings/source"); }
    public static void main(String[] args) {
        SettingsRoutingHarness d=new SettingsRoutingHarness();
        int previous=-1;
        for(int flags:new int[]{3,1,0,2,3,0,1}) {
            LiteMode.flags=flags;
            int generation=getGlassSettingsGenerationId();
            check(generation>previous);
            check(getGlassSettingsGenerationId()==generation);
            GlassSource expected=(flags&1)==0?d.staticSource:(flags&2)==0?d.frostedSource:d.glassSource;
            check(d.pickSource()==expected);
            previous=generation;
        }
    }
}
'''.replace("METHODS", methods))

    def test_navigation_colors_follow_effect_settings(self):
        source = (ROOT / "org/telegram/ui/Components/blur3/drawable/color/impl/BlurredBackgroundProviderImpl.java").read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "public static BlurredBackgroundProvider mainTabs(Theme.ResourcesProvider resourcesProvider,",
            "public static BlurredBackgroundProvider topPanel(", "public static int solveSrcColor("))
        run_java(self, "NavigationColorHarness", r'''
public class NavigationColorHarness {
    static class Color {
        static int red(int c) { return c>>16&255; } static int green(int c) { return c>>8&255; }
        static int blue(int c) { return c&255; }
        static int argb(int a,int r,int g,int b) { return a<<24|r<<16|g<<8|b; }
    }
    static class ColorUtils { static int setAlphaComponent(int c,int a) { return c&0xffffff|a<<24; } }
    static class MathUtils {
        static float clamp(float x,float a,float b) { return Math.max(a,Math.min(x,b)); }
        static int clamp(int x,int a,int b) { return Math.max(a,Math.min(x,b)); }
    }
    static class Theme {
        static int key_windowBackgroundWhite=1,key_glass_targetMainTabs=2,key_glass_targetMainTopPanel=2;
        static class ResourcesProvider { boolean dark; }
        static int getColor(int key,ResourcesProvider r) { return key==1?(r.dark?0xff25354a:0xffe6edf5):(r.dark?0xff30445b:0xffd5e0eb); }
        static int multAlpha(int c,float a) { return c&0xffffff|Math.round((c>>>24)*a)<<24; }
    }
    static class SharedConfig { static boolean blur; static boolean chatBlurEnabled() { return blur; } }
    static class LiteMode { static int FLAG_LIQUID_GLASS=1;static boolean glass;static boolean isEnabled(int f) { return glass; } }
    static class MainTabsUiHelper {
        static boolean isMaterial3NavigationBar() { return false; }
        static class Colors { int surface; } static Colors getNavigationColors(Theme.ResourcesProvider r) { return new Colors(); }
    }
    interface Provider { int getColor(Theme.ResourcesProvider r,boolean dark); }
    interface BlurredBackgroundProvider { int getBackgroundColor(); }
    static class BlurredBackgroundProviderBuilder implements BlurredBackgroundProvider {
        Theme.ResourcesProvider r; Provider color;
        BlurredBackgroundProviderBuilder(Theme.ResourcesProvider r) { this.r=r; }
        BlurredBackgroundProviderBuilder setBackgroundColor(Provider p) { color=p;return this; }
        BlurredBackgroundProviderBuilder setStrokeColorTop(int a,int b) { return this; }
        BlurredBackgroundProviderBuilder setStrokeColorBottom(int a,int b) { return this; }
        BlurredBackgroundProviderBuilder setShadowColor(int a,int b) { return this; }
        BlurredBackgroundProviderBuilder setStrokeWidth(float a,float b) { return this; }
        BlurredBackgroundProviderBuilder setShadowLayer(float a,float b,float c) { return this; }
        BlurredBackgroundProvider build() { return this; }
        public int getBackgroundColor() { return color.getColor(r,r.dark); }
    }
    static boolean styled;
    static boolean usesStyledListSurface() { return styled; }
    static boolean useBlackWhiteTint() { return false; }
    static int blackWhiteBase(boolean dark,float a) { return Theme.multAlpha(dark?0xff000000:0xffffffff,a); }
    static float glassTintAlpha(float a) { return a; }
    static float dpf2(float a) { return a; }
    static int tintWithAccent(int c,Theme.ResourcesProvider r) { return c; }
    METHODS
    static void check(boolean ok) { if(!ok) throw new AssertionError("Inconsistent navigation surface"); }
    public static void main(String[] args) {
        Theme.ResourcesProvider r=new Theme.ResourcesProvider();
        for(boolean dark:new boolean[]{false,true}) for(boolean style:new boolean[]{false,true}) {
            r.dark=dark;styled=style;
            BlurredBackgroundProvider tabs=mainTabs(r,()->true), search=mainTabs(r,()->false), panel=topPanel(r);
            for(boolean blur:new boolean[]{true,false,true,false}) for(boolean glass:new boolean[]{true,false}) {
                SharedConfig.blur=blur;LiteMode.glass=glass;
                int color=tabs.getBackgroundColor();
                if(!blur) {
                    check(color==Theme.getColor(1,r));
                    check(color==search.getBackgroundColor() && color==panel.getBackgroundColor());
                } else if(!glass) {
                    check(color==search.getBackgroundColor() && color==panel.getBackgroundColor());
                    check((color&0xffffff)!=0 && (color>>>24)>0 && (color>>>24)<255);
                }
            }
        }
    }
}
'''.replace("METHODS", methods).replace("org.telegram.messenger.SharedConfig", "SharedConfig"))

    def test_original_optical_profiles_are_preserved(self):
        for filename, signature in (
            ("ios27_liquid_glass.agsl", "float rayDisplacement("),
            ("liquid_glass_input_union.agsl", "float rayDisplacement("),
            ("liquid_glass_shader_advanced.agsl", "float refractionDistance("),
            ("glasmio_menu_26.agsl", "float refractionDistance("),
        ):
            with self.subTest(shader=filename):
                source = (RAW / filename).read_text()
                profile = method(source, signature)
                if "refractionDistance" in profile:
                    profile = method(source, "float circleMap(") + "\n" + profile
                    call = "refractionDistance(-x, depth)"
                else:
                    call = "rayDisplacement(-x, depth, refractionAmount)"
                profile = re.sub(r"(?<![\w.])(\d+\.\d+)(?![\w.])", r"\1f", profile)
                profile = re.sub(r"(?m)^float (\w+)\(", r"static float \1(", profile)
                run_java(self, "OpticalProfileHarness", r'''
public class OpticalProfileHarness {
    static float refractionHeight, refractionAmount, chromaticAberration, dispersion;
    static float clamp(float x,float a,float b) { return Math.max(a,Math.min(b,x)); }
    static float min(float a,float b) { return Math.min(a,b); }
    static float max(float a,float b) { return Math.max(a,b); }
    static float sqrt(float x) { return (float)Math.sqrt(x); }
    static void check(boolean ok) { if(!ok) throw new AssertionError("Original lens profile changed"); }
    METHODS
    public static void main(String[] args) {
        for(float depth:new float[]{.5f,1,8,16,20,60,180})
        for(float amount:new float[]{.01f,1,16,32,60,240,1000})
        for(float spread:new float[]{0,.25f,.65f,1}) {
            refractionHeight=depth*2; refractionAmount=-amount;
            chromaticAberration=dispersion=spread;
            for(int i=0;i<=2000;i++) {
                float x=depth*i/2000f;
                float d=CALL;
                double u=x/depth;
                double expected=-amount*(1-Math.sqrt(Math.max(0,u*(2-u))));
                check(Float.isFinite(d) && Math.abs(d-expected)<Math.max(.002,amount*.00001));
            }
        }
    }
}
'''.replace("METHODS", profile).replace("CALL", call))

    def test_nested_capture_keeps_outer_bounds_and_restores_canvas(self):
        source = (ROOT / "org/telegram/ui/Components/blur3/utils/Blur3Utils.java").read_text()
        capture = method(source, "public static void captureRelativeParent(IBlur3Capture capture, Canvas canvas, RectF position, View view, ViewGroup parent, int alpha)")
        run_java(self, "NestedCaptureHarness", r'''
public class NestedCaptureHarness {
    static class RectF {
        float left,top,right,bottom;
        RectF() {} RectF(RectF r) { set(r); }
        void set(RectF r) { left=r.left;top=r.top;right=r.right;bottom=r.bottom; }
        void offset(float x,float y) { left+=x;right+=x;top+=y;bottom+=y; }
    }
    static class View { float x,y; View(float x,float y) { this.x=x;this.y=y; } }
    static class ViewGroup extends View { ViewGroup() { super(0,0); } }
    static class ViewPositionWatcher {
        static boolean computeRectInParent(View v,ViewGroup p,RectF r) {
            r.left=v.x;r.top=v.y;r.right=v.x+100;r.bottom=v.y+50;return true;
        }
    }
    interface IBlur3Capture { void capture(Canvas c,RectF r); }
    static class Canvas {
        int depth=1;
        int save() { return depth++; }
        void translate(float x,float y) {}
        void saveLayerAlpha(RectF r,int a) { depth++; }
        void restoreToCount(int count) { depth=count; }
    }
    static RectF captureTmpChildPos=new RectF();
    METHOD
    static void check(boolean ok) { if(!ok) throw new AssertionError("Capture geometry corrupted"); }
    public static void main(String[] args) {
        Canvas c=new Canvas(); RectF bounds=new RectF(); bounds.right=300;bounds.bottom=800;
        ViewGroup parent=new ViewGroup();
        captureRelativeParent((outerCanvas,outer)-> {
            check(outer.left==-10 && outer.top==-20 && outer.bottom==780);
            captureRelativeParent((innerCanvas,inner)-> {
                check(inner.left==-40 && inner.top==-60);
            },outerCanvas,outer,new View(30,40),parent,128);
            check(outer.left==-10 && outer.top==-20 && outer.bottom==780);
        },c,bounds,new View(10,20),parent,128);
        check(c.depth==1 && bounds.left==0 && bounds.top==0 && bounds.bottom==800);
        try {
            captureRelativeParent((cc,r)-> { throw new IllegalStateException(); },c,bounds,new View(10,20),parent,128);
        } catch(IllegalStateException expected) {}
        check(c.depth==1);
    }
}
'''.replace("METHOD", capture))


if __name__ == "__main__":
    unittest.main()
