"""Exercise sidebar capture coordinates and the search-independent dimming edge."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class SidebarGlassCoordinatesTest(unittest.TestCase):
    def test_capture_covers_optical_sampling_margin(self):
        drawable = (ROOT / 'org/telegram/ui/Components/blur3/drawable/BlurredBackgroundDrawable.java').read_text()
        config = (ROOT / 'zxc/iconic/xenon/NekoConfig.java').read_text()
        methods = '\n'.join(method(drawable, signature) for signature in (
            'public int getOutsetX()', 'public int getOutsetY()', 'private int getOpticalCapturePadding()'))
        methods = methods.replace('org.telegram.messenger.AndroidUtilities.density', 'density')
        methods = methods.replace('zxc.iconic.xenon.NekoConfig.', 'Config.')
        run_java(self, 'OpticalCaptureHarness', r'''
public class OpticalCaptureHarness {
    static float density=1;
    static int dp(float v){return (int)Math.ceil(v*density);}
    static class Config {
        static float ios27GlassRefraction,ios27GlassDispersion;
        CONFIG
    }
    static class Rect { int w,h;int width(){return w;}int height(){return h;} }
    static class Bounds { Rect boundsWithPadding=new Rect(); }
    Bounds boundProps=new Bounds();int outsetX=3,outsetY=5,requestedLiquidGlassSamplePadding;
    boolean ios27=true;boolean usesIos27Glass(){return ios27;}
    METHODS
    static void check(boolean ok){if(!ok)throw new AssertionError("Optical ray leaves captured pixels");}
    public static void main(String[] args) {
        OpticalCaptureHarness glass=new OpticalCaptureHarness();
        for(float scale:new float[]{1,2.75f,4})for(float refraction:new float[]{.7f,2,4})
        for(float dispersion:new float[]{0,.5f,1})for(int height:new int[]{44,66,100}) {
            density=scale;Config.ios27GlassRefraction=refraction;Config.ios27GlassDispersion=dispersion;
            glass.boundProps.boundsWithPadding.w=dp(300);glass.boundProps.boundsWithPadding.h=dp(height);
            int sampled=dp(Config.getIos27GlassSamplePaddingDp(glass.boundProps.boundsWithPadding.h/density));
            check(glass.getOutsetX()>=sampled && glass.getOutsetY()>=sampled);
        }
        glass.ios27=false;check(glass.getOutsetX()==3 && glass.getOutsetY()==5);
        glass.requestedLiquidGlassSamplePadding=90;
        check(glass.getOutsetX()>=90 && glass.getOutsetY()>=90);
    }
}
'''.replace('CONFIG', method(config, 'public static int getIos27GlassSamplePaddingDp(float'))
           .replace('METHODS', methods))

    def test_sidebar_updates_real_coordinates_without_accumulating_offsets(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text()
        bar = (ROOT / 'org/telegram/ui/ActionBar/ActionBar.java').read_text()
        navigation = (ROOT / 'org/telegram/ui/Components/NavigationHeaderButtons.java').read_text()
        methods = '\n'.join(method(source, signature) for signature in (
            'private boolean movesWithTopicsPanel(', 'private void updateTopicsPanelPosition('))
        run_java(self, 'SidebarCoordinatesHarness', r'''
import java.util.*;
public class SidebarCoordinatesHarness {
    static class View {
        int left; float translation;
        void offsetLeftAndRight(int delta) { left+=delta; }
        void setTranslationX(float x) { translation=x; }
        float getTranslationX() { return translation; }
        float getX() { return left+translation; }
    }
    static class Build { static class VERSION { static int SDK_INT=31; } }
    static class ActionBar extends View {
        boolean areNavigationButtonsOwned(){return true;}
        BAR_METHOD
    }
    static class ActionBarLayout extends View {
        boolean dirty=true;float retainedHeader;
        void invalidate(){dirty=true;}
        float drawHeader(ActionBar bar){if(dirty){retainedHeader=bar.getX();dirty=false;}return retainedHeader;}
    }
    static class NavigationHeaderButtons {
        static WeakHashMap<ActionBarLayout,java.lang.ref.WeakReference<NavigationHeaderButtons>> owners=new WeakHashMap<>();
        boolean enabled=true;List<ActionBar> managed=new ArrayList<>();ActionBarLayout host=new ActionBarLayout();
        OWNER_METHOD
    }
    static class FirstViewPage extends View {}
    static class SimpleActionBarMenuOverlay extends View {}
    static class Chat {
        final WeakHashMap<View,Integer> topicsPanelOffsets=new WeakHashMap<>();
        ActionBar actionBar=new ActionBar();
        View topicsPanel=new View(),backgroundView=new View(),chatActivityFadeView=new View();
        List<View> children=new ArrayList<>(Arrays.asList(actionBar,topicsPanel,backgroundView,chatActivityFadeView,
            new FirstViewPage(),new SimpleActionBarMenuOverlay()));
        float push;
        int getChildCount(){return children.size();} View getChildAt(int i){return children.get(i);}
        float getTopicsPanelPush(){return push;}
        METHODS
    }
    static void check(boolean ok) { if(!ok)throw new AssertionError("Sidebar capture and drawing diverged"); }
    public static void main(String[] args) {
        Chat chat=new Chat();View list=new View(),input=new View(),pinned=new View();
        NavigationHeaderButtons nav=new NavigationHeaderButtons();nav.managed.add(chat.actionBar);
        NavigationHeaderButtons.owners.put(nav.host,new java.lang.ref.WeakReference<>(nav));
        check(nav.host.drawHeader(chat.actionBar)==0);
        list.left=7;list.translation=3;input.left=0;pinned.left=12;
        chat.children.addAll(Arrays.asList(list,input,pinned));
        for(float push:new float[]{.1f,32.4f,120.8f,120.8f,64.1f,0,180,0}) {
            chat.push=push;chat.updateTopicsPanelPosition();
            check(list.getX()==10-Math.round(push) && input.getX()==-Math.round(push));
            check(pinned.getX()==12-Math.round(push) && chat.actionBar.getX()==-push);
            // Correct native coordinates alone are insufficient: the parent
            // must re-record its separately retained title and button layer.
            check(nav.host.drawHeader(chat.actionBar)==-push);
            for(int i=1;i<6;i++)check(chat.children.get(i).getX()==0);
        }
        chat.push=125;chat.updateTopicsPanelPosition();
        // A layout restores normal child bounds before the panel offset is reapplied.
        list.left=7;chat.topicsPanelOffsets.remove(list);chat.updateTopicsPanelPosition();
        check(list.getX()==-115 && input.getX()==-125);
        View newlyAttached=new View();newlyAttached.left=9;chat.children.add(newlyAttached);
        chat.updateTopicsPanelPosition();check(newlyAttached.getX()==-116);
        chat.push=0;chat.updateTopicsPanelPosition();
        check(list.getX()==10 && newlyAttached.getX()==9 && chat.topicsPanelOffsets.isEmpty());
    }
}
'''.replace('METHODS', methods)
           .replace('BAR_METHOD', method(bar, 'public void setTranslationX(')
                    .replace('org.telegram.ui.Components.NavigationHeaderButtons.', 'NavigationHeaderButtons.'))
           .replace('OWNER_METHOD', method(navigation, 'public static void invalidateBarPosition(')))

    def test_search_does_not_drag_dimming_separator(self):
        source = (ROOT / 'org/telegram/ui/DialogsActivity.java').read_text()
        run_java(self, 'DimmingBoundaryHarness', r'''
public class DimmingBoundaryHarness {
    float ios27SearchDividerBottom=Float.NaN; boolean searchIsShowed;float searchAnimationProgress;
    METHOD
    static void check(boolean ok){if(!ok)throw new AssertionError("Search moved the dimming divider");}
    public static void main(String[] args) {
        DimmingBoundaryHarness screen=new DimmingBoundaryHarness();
        check(screen.getIos27DimmingBottom(200,0)==200);
        screen.searchIsShowed=true;
        for(float p:new float[]{0,.1f,.5f,1}) {
            screen.searchAnimationProgress=p;
            check(screen.getIos27DimmingBottom(Math.round(200-100*p),0)==200);
        }
        // Keyboard pan changes the local coordinate, preserving the screen edge.
        for(float pan:new float[]{-80,-20,0,30})check(screen.getIos27DimmingBottom(100,pan)+pan==200);
        screen.searchIsShowed=false;
        for(float p:new float[]{.9f,.4f,.1f}) {
            screen.searchAnimationProgress=p;check(screen.getIos27DimmingBottom(150,0)==200);
        }
        screen.searchAnimationProgress=0;
        check(screen.getIos27DimmingBottom(180,0)==180); // normal header collapse still works
        screen.ios27SearchDividerBottom=Float.NaN;
        check(screen.getIos27DimmingBottom(160,0)==160); // recreated viewport
    }
}
'''.replace('METHOD', method(source, 'private int getIos27DimmingBottom(')))
