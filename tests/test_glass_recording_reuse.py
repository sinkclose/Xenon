"""Exercise the production glass recording paths with live child nodes and counting shader stubs."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


COMPONENTS = ROOT / "org/telegram/ui/Components"
DRAWABLE = COMPONENTS / "blur3/drawable"


class GlassRecordingReuseTest(unittest.TestCase):
    def test_local_program_fallback_and_press_reset(self):
        effect = (COMPONENTS / "blur3/LiquidGlassEffect.java").read_text()
        run_java(self, "LocalProgram", """
public class LocalProgram {
    static class RuntimeShader {}
    static class GlassShaderCache {
        static RuntimeShader ready;
        static RuntimeShader acquireLocalLens() { return ready; }
    }
    static class Build { static class VERSION { static int SDK_INT=33; } }
    RuntimeShader fullIos27Shader=new RuntimeShader(), shader=fullIos27Shader, localIos27Shader;
    boolean clearControl, pressUniformsDirty;
    float localBlurSigma=4;
    int backdropWidth;
    SELECT
    void check(float dispersion, RuntimeShader expected, boolean press) {
        pressUniformsDirty=false;
        selectIos27Program(dispersion);
        if (shader!=expected || pressUniformsDirty!=press) throw new AssertionError();
    }
    void run() {
        check(0,fullIos27Shader,false);
        RuntimeShader local=GlassShaderCache.ready=new RuntimeShader();
        check(0,local,true); check(0,local,false);
        check(.01f,fullIos27Shader,true);
        backdropWidth=88; check(0,fullIos27Shader,false);
        backdropWidth=0; clearControl=true; check(0,fullIos27Shader,false);
        clearControl=false; check(0,local,true);
        localBlurSigma=0; check(0,fullIos27Shader,true);
        Build.VERSION.SDK_INT=36; localBlurSigma=1; check(0,local,false);
    }
    public static void main(String[] args) { new LocalProgram().run(); }
}
""".replace("SELECT", method(effect, "private void selectIos27Program(").replace("android.os.", "")))

    def test_popup_warp_and_material_change_independently(self):
        popup = (COMPONENTS / "GlasmioPopupRenderer.java").read_text()
        material = (COMPONENTS / "blur3/Ios27GlassMaterial.java").read_text()
        run_java(self, "Popup", """
public class Popup {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static class Shader { enum TileMode { DECAL } }
    static class RuntimeShader {
        int settings, geometry;
        void setFloatUniform(String name, float... values) {
            if (name.equals("chromaticAberration")) settings++;
        }
    }
    static class RenderEffect {
        static int warps;
        static RenderEffect createRuntimeShaderEffect(RuntimeShader shader, String name) {
            warps++; return new RenderEffect();
        }
        static RenderEffect createBlurEffect(float x,float y,Shader.TileMode mode) { return new RenderEffect(); }
        static RenderEffect createChainEffect(RenderEffect warp,RenderEffect blur) { return new RenderEffect(); }
    }
    static class RenderNode {
        int updates;
        void setRenderEffect(RenderEffect e) { updates++; }
    }
    static class NekoConfig {
        static float ios27GlassGlare=1, dispersion;
        static int GLASS_GLARE_SOLID=1, ios27GlassGlareMode, ios27GlassAlpha, revision;
        static int getIos27GlassRevision() { return revision; }
        static float getGlassDispersion() { return dispersion; }
        static float getGlassRefraction() { return .7f; }
        static float getIos27BlurFillWeight() { return 1; }
        static float getIos27GlassBlurOpacity() { return 1; }
        static float getGlassGlareAngle() { return 45; }
        static float getIos27GlassLightIntensity() { return .25f; }
    }
    static class AndroidUtilities { static float density=2; static float dpf2(float x) { return density*x; } }
    static class Theme { static boolean dark; static boolean isCurrentThemeDark() { return dark; } }
    static class Color {
        static int alpha(int c) { return c>>>24; }
        static int red(int c) { return c>>16&255; } static int green(int c) { return c>>8&255; }
        static int blue(int c) { return c&255; }
    }
    static class Ios27GlassMaterial { LENS }
    static class GlasmioMenuMotion {
        GlasmioMenuMotion bounds=this; float radiusX=34;
        float width(){return 180;} float height(){return 230;}
    }
    static class Field {
        int version=1; int generation() { return version; }
        void bind(RuntimeShader shader) { shader.geometry++; }
        void bindOutputBounds(RuntimeShader shader) {}
    }
    Field field = new Field();
    RenderNode materialSurface=new RenderNode(), portal=new RenderNode();
    RuntimeShader optics=new RuntimeShader(), content=new RuntimeShader();
    GlasmioMenuMotion f=new GlasmioMenuMotion();
    float[] ios27Lens=new float[4];
    FIELDS
    WARP
    MATERIAL
    void frame(int left,float height,float blur) {
        foregroundEffect.apply(portal,content,left,7,340,410,false,height,-height,blur);
        updateOptics(optics,f,340,410,true,true,0xff226699,.1f);
    }
    void run() {
        for(int i=0;i<120;i++) frame(3,12,2);
        check(RenderEffect.warps==2 && portal.updates==1 && materialSurface.updates==1);
        frame(3,12,1); frame(3,12,0);
        check(RenderEffect.warps==2 && portal.updates==3);
        frame(4,12,0); frame(4,0,0);
        check(RenderEffect.warps==4 && content.geometry==1 && optics.geometry==1);
        field.version++; frame(4,0,0);
        check(RenderEffect.warps==6 && optics.settings==1 && optics.geometry==2 && content.geometry==2);
        Theme.dark=true; frame(4,0,0);
        NekoConfig.revision++; frame(4,0,0);
        NekoConfig.dispersion=.5f; frame(4,0,0);
        check(optics.settings==4 && portal.updates==6 && materialSurface.updates==5);
        updateOptics(null,f,340,410,false,false,0,0);
        frame(4,0,0);
        check(optics.settings==5 && materialSurface.updates==7);
        RuntimeShader legacy=new RuntimeShader();
        updateOptics(legacy,f,340,410,false,false,0,0);
        check(legacy.geometry==1 && legacy.settings==1);
        frame(4,0,0); check(optics.geometry==4 && optics.settings==6);
    }
    public static void main(String[] args) { new Popup().run(); }
}
""".replace("FIELDS", popup[popup.index("private RuntimeShader appliedOptics"):popup.index("private final float[] ios27Lens")])
    .replace("WARP", method(popup, "private final class PortalEffect"))
    .replace("MATERIAL", method(popup, "private void updateOptics("))
    .replace("LENS", method(material, "public static void renderLens("))
    .replace("org.telegram.ui.ActionBar.", "").replace("android.graphics.", ""))

    def test_live_fill_and_menu_layers(self):
        drawable = (DRAWABLE / "BlurredBackgroundDrawable.java").read_text()
        popup = (COMPONENTS / "GlasmioPopupRenderer.java").read_text()
        material = (COMPONENTS / "blur3/Ios27GlassMaterial.java").read_text()
        run_java(self, "Layers", """
public class Layers {
    static void check(boolean v) { if (!v) throw new AssertionError(); }
    static class Color { static int alpha(int color) { return color >>> 24; } }
    static class Theme {
        static int multAlpha(int color, float a) { return (color & 0xffffff) | ((int)(Color.alpha(color)*a) << 24); }
    }
    static class BlurredBackgroundProviderImpl { static float tintStrength() { return .5f; } }
    static class Ios27GlassMaterial { PACKED }
    static class Paint { int tint; int getColor() { return tint; } }
    static class Canvas {
        int tint, offset;
        Node first, second;
        void drawRenderNode(Node n) { if (first==null) first=n; else second=n; }
        void drawColor(int c) { tint=c; }
        void drawRect(int l,int t,int w,int h,Paint p) { tint=p.tint; }
        int save() { return 1; }
        void translate(int x,int y) { offset=x; }
        void scale(float x,float y) { check(x==.5f && y==.5f); }
        void restoreToCount(int save) {}
    }
    static class Node {
        Canvas list; int records,frame,w,h;
        boolean hasDisplayList() { return list!=null; }
        int getWidth() { return w; } int getHeight() { return h; }
        void setPosition(int x,int y,int width,int height) { w=width; h=height; }
        Canvas beginRecording() { records++; return list=new Canvas(); }
        void endRecording() {}
    }
    Node renderNode=new Node(), renderNodeFill=new Node();
    Node materialSurface=new Node(), sampled=new Node(), filteredSample=new Node();
    Paint paint=new Paint();
    boolean liquidGlassEnabled=true, fixedIos26Lens, followGlassStyleLens, advanced, ready=true;
    Layers liquidGlassEffect=this;
    boolean hasRefractionShader() { return ready; }
    boolean usesAdvancedTintOverlay() { return advanced; }
    boolean usesIos27Glass() { return !advanced; }
    int backgroundColor=0x80402010;
    SURFACE_FIELDS
    MENU_FIELDS
    SURFACE
    MENU
    void run() {
        for (int i=1;i<=120;i++) {
            renderNodeFill.frame=sampled.frame=filteredSample.frame=i;
            recordSurface(200,70);
            recordMaterial(201,70,true,true,true,false);
            check(renderNode.list.first.frame==i && renderNode.list.tint==0);
            check(materialSurface.list.first.frame==i && materialSurface.list.second.frame==i);
            check(materialSurface.list.offset==203 && materialSurface.w==304);
        }
        check(renderNode.records==1 && materialSurface.records==1);
        ready=false; recordSurface(200,70); check(renderNode.list.tint==0x40402010);
        ready=true; recordSurface(200,70); check(renderNode.list.tint==0);
        advanced=true; recordSurface(200,70); check(renderNode.list.tint==0x40402010);
        backgroundColor=0xffabcdef; advanced=liquidGlassEnabled=false;
        recordSurface(200,70); check(renderNode.list.first==null && renderNode.list.tint==backgroundColor);
        liquidGlassEnabled=true; recordSurface(200,70); check(renderNode.list.first==renderNodeFill);
        recordSurface(200,71); check(renderNode.records==7);
        renderNode.list=null; recordSurface(200,71); check(renderNode.records==8);

        // Same physical width as the previous packed layout, now a single sharp plane.
        recordMaterial(304,70,true,false,false,false);
        check(materialSurface.list.first==sampled && materialSurface.list.second==null);
        paint.tint=15; recordMaterial(304,70,false,true,false,true);
        check(materialSurface.list.first==filteredSample && materialSurface.list.tint==15);
        paint.tint=16; recordMaterial(304,70,false,true,false,true);
        check(materialSurface.list.tint==16);
        recordMaterial(304,71,false,true,false,true); check(materialSurface.records==5);
        materialSurface.list=null; recordMaterial(304,71,false,true,false,true);
        check(materialSurface.list.first==filteredSample && materialSurface.records==6);
    }
    public static void main(String[] args) { new Layers().run(); }
}
""".replace("PACKED", method(material, "public static int packedBackdropWidth("))
    .replace("SURFACE_FIELDS", drawable[drawable.index("private int surfaceWidth"):drawable.index("private int ios27Revision", drawable.index("private int surfaceWidth"))])
    .replace("MENU_FIELDS", popup[popup.index("private boolean recordedSharp"):popup.index("private final RectF requiredViewport")])
    .replace("SURFACE", method(drawable, "private void recordSurface(").replace("org.telegram.ui.Components.blur3.drawable.color.impl.", ""))
    .replace("MENU", method(popup, "private void recordMaterial(")))

    def test_uniform_changes_and_stationary_draws(self):
        tabs = (COMPONENTS / "NativeTabLens.java").read_text()
        rim = (DRAWABLE / "GlassRimRenderer.java").read_text()
        run_java(self, "Uniforms", """
public class Uniforms {
    static void check(boolean v) { if (!v) throw new AssertionError(); }
    static class NekoConfig {
        static boolean ios27LiquidGlass=true;
        static int ios27GlassGlareMode, GLASS_GLARE_DISABLE=1, GLASS_GLARE_SOLID=2;
        static int getGlassRimMode() { return ios27GlassGlareMode; }
        static float strength=1, angle=45;
        static float getGlassGlare() { return strength; }
        static float getGlassGlareAngle() { return angle; }
        static float getGlassRimStrength() { return .5f; }
    }
    static class Build { static class VERSION { static int SDK_INT=36; } }
    static class Theme { static boolean dark; static boolean isCurrentThemeDark() { return dark; } }
    static class RenderEffect { static Object createRuntimeShaderEffect(Object shader,String input) { return shader; } }
    static class GlassShaderCache { static Uniforms acquireFlatRim(Runnable ready) { return new Uniforms(); } }
    static class BlendMode { static int PLUS; }
    static class Canvas {
        int draws;
        boolean isHardwareAccelerated() { return true; }
        void drawRect(float l,float t,float r,float b,Uniforms p) { draws++; }
    }
    Uniforms shader=this, atlas=this, flatPaint=this, flatShader;
    float[] radii=new float[8];
    static float density=2;
    int uploads,effects,alpha;
    void setFloatUniform(String name,float... v) { uploads++; }
    void setRenderEffect(Object o) { effects++; }
    void setShader(Object o) {} void setBlendMode(int m) {}
    void setAlpha(int a) { alpha=a; }
    FIELDS
    METHODS
    void run() {
        Canvas c=new Canvas(); float[] corners={40,40,40,40,40,40,40,40};
        for(int i=1;i<=120;i++) {
            updateOptics(200,160,120,80,.5f,.45f);
            drawFlatEdge(c,0,0,120,80,corners,i/120f,null);
            check(alpha==Math.round(255f*(i/120f)*.5f));
        }
        check(effects==1 && uploads==4 && flatShader.uploads==8 && c.draws==120);
        corners[4]=39; drawFlatEdge(c,0,0,120,80,corners,1,null);
        check(flatShader.uploads==11);
        updateOptics(200,160,120.25f,80,.5f,.45f);
        Theme.dark=true; updateOptics(200,160,120.25f,80,.5f,.45f);
        updateOptics(200,160,120.25f,80,.6f,.3f);
        NekoConfig.angle=12; updateOptics(200,160,120.25f,80,.6f,.3f);
        NekoConfig.ios27GlassGlareMode=2; updateOptics(200,160,120.25f,80,.6f,.3f);
        drawFlatEdge(c,0,0,120,80,corners,1,null); check(flatShader.uploads==16);
        density=3; updateOptics(200,160,120.25f,80,.6f,.3f);
        drawFlatEdge(c,0,0,120,80,corners,1,null);
        check(flatShader.uploads==21 && effects==7);
    }
    public static void main(String[] args) { new Uniforms().run(); }
}
""".replace("FIELDS", tabs[tabs.index("private int planeWidth"):tabs.index("// At zero lift")]
            + rim[rim.index("private float flatX"):rim.index("boolean drawFlatEdge")])
    .replace("METHODS", method(tabs, "private void updateOptics(") + method(rim, "boolean drawFlatEdge(")
            + method(rim, "private static void fitRadii(") + method(rim, "private static float fit("))
    .replace("org.telegram.ui.Components.blur3.", "").replace("android.graphics.", "")
    .replace("org.telegram.messenger.AndroidUtilities.", "Uniforms."))
