"""Exercise the production union cache with live RenderNode references instead of bitmap snapshots."""

import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


BASE = ROOT / "org/telegram"
BLUR = BASE / "ui/Components/blur3"


class GlassGroupCacheTest(unittest.TestCase):
    def test_group_members_still_supply_bounds_and_recover_on_first_draw(self):
        drawable = (BLUR / "drawable/BlurredBackgroundDrawable.java").read_text()
        methods = "\n".join(method(drawable, signature) for signature in (
            "void onDrawnInGroup()", "public boolean shouldHaveDisplayList()", "public boolean hasDisplayList()",
            "public void buildDisplayList()", "public void updateDisplayList()", "public void invalidateDisplayList()",
            "public void draw(@NonNull Canvas canvas)"))
        run_java(self, "GroupMember", r"""
public class GroupMember {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static class Canvas { boolean isHardwareAccelerated() { return true; } }
    static class GlassSource { int frame; }
    static class Impl {
        int recordings, pixels;
        boolean dirty;
        boolean hasDisplayList() { return recordings != 0; }
        void invalidate() { dirty=true; }
        void record() { dirty=false; pixels=source.frame; recordings++; }
        void draw(Canvas c,GlassSource source) { if (dirty || !hasDisplayList()) record(); }
    }
    boolean drawnInGroup;
    static GlassSource source=new GlassSource();
    Impl renderNodeImpl=new Impl();
    Impl resolveImpl() { return renderNodeImpl; }
    Impl directImpl(GlassSource source) { throw new AssertionError(); }
    GroupMember boundProps=this, boundsWithPadding=this;
    boolean isEmpty() { return false; }
    void checkThemeColors() {} void checkGlassSettings() {}
    boolean usesIos27Glass() { return true; }
    void drawRim(Canvas c,float alpha) {} int getAlpha() { return 255; }
    GlassSource getUnwrappedSource() { return source; }
    GlassSource softwareSource(GlassSource s) { return s; }
    METHODS
    public static void main(String[] args) {
        for (boolean previous : new boolean[]{false,true}) {
            GroupMember m=new GroupMember();
            source.frame=0;
            if (previous) m.buildDisplayList();
            int initial=m.renderNodeImpl.recordings;
            for (int frame=1;frame<=120;frame++) {
                source.frame=frame;
                m.onDrawnInGroup();
                check(m.shouldHaveDisplayList() && m.hasDisplayList());
                m.buildDisplayList();
            }
            check(m.renderNodeImpl.recordings==initial);
            m.draw(new Canvas());
            check(m.renderNodeImpl.pixels==120 && m.renderNodeImpl.recordings==initial+1);
            source.frame++;
            m.buildDisplayList();
            check(m.renderNodeImpl.pixels==121);
            m.onDrawnInGroup();
            source.frame++;
            m.updateDisplayList();
            check(m.renderNodeImpl.pixels==122);
        }
    }
}
""".replace("METHODS", methods.replace("@NonNull ", "")))

    def test_live_backdrop_and_loss_of_recordings(self):
        group = (BLUR / "drawable/LiquidGlassInputGroup.java").read_text()
        chat = (BASE / "ui/ChatActivity.java").read_text()
        source = (BASE / "utils/glass/source/GlassSource.java").read_text()
        node = (BASE / "utils/glass/source/GlassSourceRenderNode.java").read_text()
        strips = (BLUR / "DownscaleScrollableNoiseSuppressor.java").read_text()
        material = (BLUR / "Ios27GlassMaterial.java").read_text()
        run_java(self, "UnionCache", r"""
public class UnionCache {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static class Build { static class VERSION { static int SDK_INT=33; } static class VERSION_CODES { static int S=31; } }
    static class Color { static int BLACK; }
    static class Canvas {
        Node child;
        void drawRenderNode(Node n) { child=n; }
        void save() {} void restore() {} void restoreToCount(int n) {} void drawColor(int c) {}
        void clipRect(int l,int t,int r,int b) {} void translate(float x,float y) {} void scale(float x,float y) {}
        int saveLayerAlpha(float l,float t,float r,float b,int a) { return 0; }
    }
    static class Node {
        static int ids;
        int id=++ids, recordings, pixels;
        Canvas list;
        long getUniqueId() { return id; }
        boolean hasDisplayList() { return list != null; }
        Canvas beginRecording() { recordings++; return list=new Canvas(); }
        void endRecording() {} void setPosition(int l,int t,int r,int b) {}
    }
    static class Ios27GlassMaterial { PACKED }
    static class TriangleSettings {
        enum Flag { ENABLED }
        static final TriangleSettings instance=new TriangleSettings();
        static boolean enabled;
        static TriangleSettings get() { return instance; }
        boolean flag(Flag flag) { return enabled; }
    }
    SOURCE
    static class Strips {
        boolean isLiquidGlassEnabled=true;
        static int DRAW_GLASS=-2, DRAW_FROSTED_GLASS=-3;
        Node[] resultRenderNodes={new Node(),new Node(),new Node()};
        SCENE_KEY
    }
    static class Source implements GlassSource {
        boolean inRecording, noClip, fullSizeSharpPlane=true;
        Object glassCaptureSourceCanvas, renderNodeWithHash;
        Strips scrollableNoiseSuppressor;
        int scrollableNoiseSuppressorIndex=-2;
        GlassSource underSource;
        Node renderNode=new Node(), sharpNode=new Node();
        public void draw(Canvas c,float l,float t,float r,float b) { c.drawRenderNode(renderNode); }
        public void drawUnblurred(Canvas c,float l,float t,float r,float b) {
            c.drawRenderNode(scrollableNoiseSuppressor==null?sharpNode:scrollableNoiseSuppressor.resultRenderNodes[2]);
        }
        SOURCE_KEY
    }
    Node node=new Node();
    FIELDS
    RECORD
    public static void main(String[] args) {
        Source s=new Source(); s.sharpNode.beginRecording(); s.renderNode.beginRecording();
        UnionCache g=new UnionCache();
        for(int i=0;i<120;i++) {
            s.sharpNode.pixels=i;
            g.recordBackdrop(s,0,0,900,180,false,0);
            check(g.node.list.child.pixels==i);
        }
        check(g.node.recordings==1);
        g.node.list=null;
        g.recordBackdrop(s,0,0,900,180,false,0);
        g.recordBackdrop(s,0,0,900,180,true,1);
        g.recordBackdrop(s,0,0,900,180,true,1);
        check(g.node.recordings==3);
        for(int i=1;i<=120;i++) g.recordBackdrop(s,i,0,900,180,true,1);
        check(g.node.recordings==123);
        s.sharpNode.list=null; check(s.retainedDrawCommandsKey(true)<0);
        s.scrollableNoiseSuppressor=new Strips();
        Node scene=s.scrollableNoiseSuppressor.resultRenderNodes[2];
        check(s.retainedDrawCommandsKey(true)<0);
        scene.beginRecording();
        class Drawable {}
        class ColorDrawable extends Drawable {}
        class BitmapDrawable extends Drawable {}
        class MotionBackgroundDrawable extends Drawable { boolean isStatic() { return false; } }
        class Wallpaper implements GlassSource {
            long glassWallpaperGeneration;
            boolean snow, covering=true;
            Object glassWallpaperClip, parentChatActivity;
            Wallpaper contentView=this;
            Drawable wallpaper=new ColorDrawable();
            Drawable getBackgroundImage() { return wallpaper; }
            boolean hasCoveringWallpaper(Object clip) { return covering; }
            boolean hasAnimatedWallpaperOverlay() { return snow; }
            public void draw(Canvas c,float l,float t,float r,float b) {}
            WALLPAPER_CHECK
            WALLPAPER_KEY
        }
        Wallpaper w=new Wallpaper(); s.underSource=w;
        for(int i=0;i<120;i++) {
            scene.pixels=i; g.recordBackdrop(s,0,0,900,180,false,0);
            check(g.node.list.child.pixels==i);
        }
        check(g.node.recordings==124);
        w.glassWallpaperGeneration++; g.recordBackdrop(s,0,0,900,180,false,0);
        check(g.node.recordings==125 && s.retainedDrawCommandsKey(false)<0);
        w.snow=true; check(s.retainedDrawCommandsKey(true)<0); w.snow=false;
        TriangleSettings.enabled=true; check(s.retainedDrawCommandsKey(true)<0); TriangleSettings.enabled=false;
        w.covering=false; check(s.retainedDrawCommandsKey(true)<0); w.covering=true;
        w.wallpaper=new MotionBackgroundDrawable(); check(s.retainedDrawCommandsKey(true)<0);
        s.underSource=(c,l,t,r,b)->{};
        for(int i=0;i<3;i++) g.recordBackdrop(s,0,0,900,180,false,0);
        check(g.node.recordings==128);
    }
}
""".replace("PACKED", method(material, "public static int packedBackdropWidth("))
            .replace("WALLPAPER_CHECK", method(chat, "private boolean canRetainGlassWallpaper()"))
            .replace("WALLPAPER_KEY", method(chat, "public long retainedDrawCommandsKey("))
            .replace("SOURCE_KEY", method(node, "public long retainedDrawCommandsKey("))
            .replace("SCENE_KEY", method(strips, "public long retainedSharpSceneKey(").replace("RenderNode scene", "Node scene"))
            .replace("SOURCE", method(source, "public interface GlassSource").replace("@NonNull ", ""))
            .replace("FIELDS", group[group.index("private GlassSource recordedSource;"):group.index("private static final class ScalarUniform")])
            .replace("RECORD", method(group, "private void recordBackdrop(")))
