"""Exercise independent live blur bindings with production Java methods."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class IndependentBlurTest(unittest.TestCase):
    def test_existing_value_migrates_once_and_persists_independently(self):
        config = (ROOT / 'zxc/iconic/xenon/NekoConfig.java').read_text()
        start = config.index('            blurStrength = preferences.getInt("blurStrength"')
        end = config.index('\n', config.index('if (!preferences.contains("glassBlurStrength"))', start))
        loading = config[start:end]
        setters = '\n'.join(method(config, sig) for sig in (
            'public static void setBlurStrength(', 'public static void setGlassBlurStrength('))
        run_java(self, 'BlurPersistenceHarness', r'''
public class BlurPersistenceHarness {
    static int blurStrength, glassBlurStrength, DEFAULT_BLUR_STRENGTH=30;
    static class Activity {static int MODE_PRIVATE=0;}
    static class SharedPreferences {
        java.util.Map<String,Integer> values=new java.util.HashMap<>();
        int getInt(String key,int fallback){return values.getOrDefault(key,fallback);}
        boolean contains(String key){return values.containsKey(key);}
        Editor edit(){return new Editor();}
        class Editor {
            Editor putInt(String key,int value){values.put(key,value);return this;}
            void apply(){}
        }
    }
    static class Context {
        SharedPreferences p=new SharedPreferences();
        SharedPreferences getSharedPreferences(String name,int mode){return p;}
    }
    static class ApplicationLoader {static Context applicationContext=new Context();}
    SETTERS
    static void load(){SharedPreferences preferences=ApplicationLoader.applicationContext.p;LOADING}
    static void check(int normal,int glass){
        load();if(blurStrength!=normal || glassBlurStrength!=glass) throw new AssertionError();
    }
    public static void main(String[] args){
        ApplicationLoader.applicationContext.p.edit().putInt("blurStrength",17).apply();
        check(17,17);
        setBlurStrength(4);check(4,17);
        setGlassBlurStrength(31);check(4,31);
        setBlurStrength(0);check(0,31);
        setGlassBlurStrength(0);check(0,0);
    }
}
'''.replace('SETTERS', setters).replace('LOADING', loading))

    def test_live_bindings_and_explicit_effect_radii(self):
        config = (ROOT / 'zxc/iconic/xenon/NekoConfig.java').read_text()
        source = (ROOT / 'org/telegram/utils/glass/source/GlassSourceRenderNode.java').read_text()
        config_methods = '\n'.join(method(config, sig) for sig in (
            'public static float getElementBlurRadiusDp()',
            'public static float getGlassBlurRadiusDp()',
            'public static float getIos27GlassBlurRadiusDp()'))
        source_methods = '\n'.join(method(source, sig) for sig in (
            'public void setPlainBlur(float radius)',
            'public void setPlainBlur(float radius, RenderEffect effect)',
            'public void setElementBlur()',
            'public void setElementBlur(RenderEffect effect)',
            'private void syncElementBlur()',
            'public void setGlassBlur(float standardRadius)',
            'public void setGlassBlur(float standardRadius, RenderEffect standardEffect)',
            'private void syncGlassBlur()',
            'private void applyBlur(float radius, RenderEffect effect)',
            'public void prepareToDraw()'))
        source_methods = re.sub(r'\s*@RequiresApi\([^\n]*\)', '', source_methods)
        for prefix in ('org.telegram.messenger.', 'zxc.iconic.xenon.'):
            source_methods = source_methods.replace(prefix, '')
        harness = r'''
public class IndependentBlurHarness {
    static void eq(float expected, float actual) {
        if (Math.abs(expected-actual)>0.001f) throw new AssertionError(expected+" != "+actual);
    }
    static class NekoConfig {
        static int blurStrength=30, glassBlurStrength=30, ios27GlassBlur=10;
        static boolean ios27LiquidGlass, advanced;
        static boolean isAdvancedGlassEnabled() { return advanced; }
        CONFIG
    }
    static class AndroidUtilities { static float dpf2(float v) { return v*2; } }
    static class SharedConfig { static boolean enabled=true; static boolean chatBlurEnabled() {return enabled;} }
    static class LiteMode { static int FLAG_LIQUID_GLASS=1; static boolean enabled=true; static boolean isEnabled(int f) {return enabled;} }
    static class Build { static class VERSION {static int SDK_INT=33;} static class VERSION_CODES {static int S=31;} }
    static class Shader {enum TileMode {CLAMP}}
    static class RenderEffect {
        float radius;
        static RenderEffect createBlurEffect(float x,float y,Shader.TileMode m) {
            if(x<=0 || y<=0) throw new AssertionError("invalid Gaussian");
            RenderEffect e=new RenderEffect(); e.radius=x; return e;
        }
        static RenderEffect createChainEffect(RenderEffect a,RenderEffect b) {return a;}
    }
    static class Node {
        RenderEffect effect;
        int changes;
        void setRenderEffect(RenderEffect e) {effect=e; changes++;}
    }
    static class Source {
        boolean glassBlurEnabled, elementBlurEnabled, progressiveEffectApplied;
        float lastBlurRadius=-1;
        RenderEffect lastBlurEffect,standardGlassBlurEffect,elementBlurEffect;
        Node renderNode=new Node(); int invalidations;
        void invalidateDisplayListForDrawables() {invalidations++;}
        METHODS
    }
    public static void main(String[] args) {
        Source glass=new Source(), normal=new Source(), material=new Source(), fade=new Source();
        glass.setGlassBlur(8); normal.setElementBlur();
        material.setPlainBlur(48); fade.setPlainBlur(17);
        eq(16,glass.lastBlurRadius); eq(80,normal.lastBlurRadius);
        for(boolean ios27:new boolean[]{false,true}) {
            NekoConfig.ios27LiquidGlass=ios27;
            for(boolean advanced:new boolean[]{false,true}) {
                NekoConfig.advanced=advanced;
                for(int ordinary:new int[]{0,1,30,40,100}) {
                    NekoConfig.blurStrength=ordinary;
                    glass.prepareToDraw(); normal.prepareToDraw();
                    eq(ordinary*8f/3,normal.lastBlurRadius);
                    eq(ios27?58:16,glass.lastBlurRadius);
                    material.prepareToDraw(); fade.prepareToDraw();
                    eq(48,material.lastBlurRadius); eq(17,fade.lastBlurRadius);
                }
            }
        }
        NekoConfig.ios27LiquidGlass=false;
        for(int v:new int[]{0,1,30,40,100}) {
            NekoConfig.glassBlurStrength=v; glass.prepareToDraw(); normal.prepareToDraw();
            eq(v*2f/3.75f,glass.lastBlurRadius); eq(100*8f/3,normal.lastBlurRadius);
        }
        NekoConfig.ios27LiquidGlass=true;
        for(int v:new int[]{0,1,10,40}) {
            NekoConfig.ios27GlassBlur=v; glass.prepareToDraw(); normal.prepareToDraw();
            eq(v*5.8f,glass.lastBlurRadius); eq(100*8f/3,normal.lastBlurRadius);
        }
        SharedConfig.enabled=false;
        glass.prepareToDraw(); normal.prepareToDraw();
        eq(0,glass.lastBlurRadius); eq(0,normal.lastBlurRadius);
        SharedConfig.enabled=true; LiteMode.enabled=false;
        glass.prepareToDraw(); eq(100*8f/3,glass.lastBlurRadius);
        int changes=glass.renderNode.changes; glass.prepareToDraw();
        if(changes!=glass.renderNode.changes || glass.invalidations==0) throw new AssertionError("cache");
        // Switching an existing source to an explicit effect must sever its settings binding.
        glass.setPlainBlur(23); NekoConfig.blurStrength=0; glass.prepareToDraw(); eq(23,glass.lastBlurRadius);
    }
}
'''
        run_java(self, 'IndependentBlurHarness', harness.replace('CONFIG', config_methods).replace('METHODS', source_methods))

    def test_both_settings_modes_expose_independent_controls(self):
        source = (ROOT / 'zxc/iconic/xenon/settings/NekoLiquidGlassSettingsActivity.java').read_text()
        self.assertLess(source.index('fillBlurStrengthItem(items);'), source.index('if (NekoConfig.ios27LiquidGlass)'))
        self.assertIn('NekoConfig.setBlurStrength(v)', method(source, 'private void fillBlurStrengthItem('))
        self.assertIn('NekoConfig.setIos27GlassBlur(Math.round(v))', method(source, 'private void fillIos27Items('))
        self.assertIn('NekoConfig.setGlassBlurStrength(Math.round(v))', source)

    def test_wallpaper_consumers_retain_their_own_radius(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text()
        production = method(source, 'private boolean drawBlurredWallpaperForGlass(')
        production = production.replace('android.graphics.', '')
        run_java(self, 'IndependentWallpaperHarness', r'''
public class IndependentWallpaperHarness {
    static void check(boolean v) {if(!v) throw new AssertionError();}
    static class NekoConfig {
        static float glass=8, normal=40;
        static float getGlassBlurRadiusDp(){return glass;}
        static float getElementBlurRadiusDp(){return normal;}
    }
    static class AndroidUtilities {static float dpf2(float v){return v*2;}}
    static class LiteMode {static int FLAG_LIQUID_GLASS=1;static boolean isEnabled(int f){return true;}}
    static class SharedConfig {static boolean chatBlurEnabled(){return true;}}
    static class DownscaleScrollableNoiseSuppressor {static float downscaleRadius(float v,float s){return v/s;}}
    static class Shader {enum TileMode{CLAMP}}
    static class RenderEffect {
        float radius;
        static RenderEffect createBlurEffect(float x,float y,Shader.TileMode m){RenderEffect e=new RenderEffect();e.radius=x;return e;}
    }
    static class Canvas {
        RenderNode node;
        int save(){return 1;} void restoreToCount(int s){}
        void clipRect(float a,float b,float c,float d){} void scale(float x,float y){}
        void drawRenderNode(RenderNode n){node=n;}
    }
    static class RenderNode {
        RenderEffect effect; boolean recorded; int recordings;
        RenderNode(String s){} void discardDisplayList(){recorded=false;}
        boolean hasDisplayList(){return recorded;}
        void setPosition(int a,int b,int c,int d){}
        Canvas beginRecording(int w,int h){recordings++;return new Canvas();}
        void endRecording(){recorded=true;} void setRenderEffect(RenderEffect e){effect=e;}
    }
    static class View {int getWidth(){return 360;}int getHeight(){return 800;}}
    static class Chat {Content contentView;}
    static class Content extends View {
        Chat parentChatActivity; Object backgroundView=new Object();
        RenderNode[] glassWallpaperNodes=new RenderNode[2];
        float[] glassWallpaperRadii={-1,-1};
        int[] glassWallpaperWidths=new int[2], glassWallpaperHeights=new int[2];
        boolean glassWallpaperDirty=true;
        void drawWallpaperForGlass(Canvas c,float l,float t,float r,float b){}
        METHOD
    }
    public static void main(String[] args) {
        Content c=new Content(); Canvas glass=new Canvas(), normal=new Canvas();
        check(c.drawBlurredWallpaperForGlass(glass,0,0,360,800,true));
        check(c.drawBlurredWallpaperForGlass(normal,0,0,360,800,false));
        check(glass.node!=normal.node && glass.node.effect.radius==8 && normal.node.effect.radius==40);
        NekoConfig.normal=12;
        c.drawBlurredWallpaperForGlass(normal,0,0,360,800,false);
        check(glass.node.effect.radius==8 && normal.node.effect.radius==12);
        NekoConfig.glass=23;
        c.drawBlurredWallpaperForGlass(glass,0,0,360,800,true);
        check(glass.node.effect.radius==23 && normal.node.effect.radius==12);
        c.glassWallpaperDirty=true;
        c.drawBlurredWallpaperForGlass(normal,0,0,360,800,false);
        check(!glass.node.recorded && normal.node.recordings==2);
        c.drawBlurredWallpaperForGlass(glass,0,0,360,800,true);
        check(glass.node.recordings==2);
        NekoConfig.glass=0;
        check(!c.drawBlurredWallpaperForGlass(glass,0,0,360,800,true));
        check(c.drawBlurredWallpaperForGlass(normal,0,0,360,800,false));
    }
}
'''.replace('METHOD', production))

    def test_material_navigation_keeps_fixed_blur(self):
        source = (ROOT / 'org/telegram/ui/MainTabsActivity.java').read_text()
        production = '\n'.join(method(source, sig) for sig in (
            'private boolean useFixedMaterialTabsBlur()', 'private void blur3_updateTabsBlur()'))
        production = production.replace('zxc.iconic.xenon.helpers.', '')
        run_java(self, 'MaterialBlurHarness', r'''
public class MaterialBlurHarness {
    static class Build {static class VERSION {static int SDK_INT=33;} static class VERSION_CODES {static int S=31;}}
    static class MainTabsUiHelper {static boolean material;static boolean isMaterial3NavigationBar(){return material;}}
    static class SharedConfig {static boolean enabled;static boolean chatBlurEnabled(){return enabled;}}
    static class Source {float radius;void setPlainBlur(float v){radius=v;}}
    Source iBlur3SourceTabGlass=new Source(),iBlur3SourceTabFrosted=new Source();
    int dp(int v){return v*2;}
    METHODS
    public static void main(String[] args){
        MaterialBlurHarness h=new MaterialBlurHarness();
        for(boolean material:new boolean[]{false,true}) for(boolean enabled:new boolean[]{false,true}){
            MainTabsUiHelper.material=material;SharedConfig.enabled=enabled;h.blur3_updateTabsBlur();
            float expected=material&&enabled?48:0;
            if(h.iBlur3SourceTabGlass.radius!=expected || h.iBlur3SourceTabFrosted.radius!=expected) throw new AssertionError();
        }
    }
}
'''.replace('METHODS', production))


if __name__ == '__main__':
    unittest.main()
