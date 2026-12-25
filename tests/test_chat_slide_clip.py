"""Exercise the actual page selection and clip geometry without an Android build."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatSlideClipTest(unittest.TestCase):
    def test_share_only_idle_rows_and_release_owned_layer(self):
        src = (ROOT / 'org/telegram/ui/ActionBar/ActionBarLayout.java').read_text()
        dialogs = (ROOT / 'org/telegram/ui/DialogsActivity.java').read_text()
        code = (method(src, 'private void beginSlideRows(boolean open)')
                + method(src, 'private void beginSlideRows(BaseFragment front, BaseFragment rear)')
                + method(src, 'private void endSlideRows('))
        rows = method(dialogs, 'public View getStationaryRowsForChatSlide(')
        code += method(src, 'private void finishChatOpenRipple(').replace('DialogsActivity.DialogsRecyclerView', 'DialogsRecyclerView')
        ripple = method(dialogs, 'public void finishTapRipple(').replace('android.util.StateSet.NOTHING', 'new int[0]')
        present = method(src, 'public boolean presentFragment(NavigationParams params)')
        self.assertLess(present.index('finishChatOpenRipple(fragment, preview, needAnimation);'),
                        present.index('fragment.performCreateView(parentActivity)'))
        run_java(self, 'SlideRows', """
public class SlideRows {
    static final int LAYER_TYPE_NONE=0, LAYER_TYPE_HARDWARE=2;
    static class NekoConfig {
        static boolean ios27LiquidGlass=true;
        static final int ANIMATION_STYLE_IOS=2;
        static int openAnimationStyle=ANIMATION_STYLE_IOS;
    }
    static class SharedConfig { static boolean chatBlurEnabled(){return true;} }
    static class View {
        int type,changes;
        boolean isShown(){return true;}
        int getLayerType(){return type;}
        void setLayerType(int next,Object paint){type=next;changes++;}
    }
    static class RecyclerView extends View { static final int SCROLL_STATE_IDLE=0; }
    static class Selector {
        int jumps;
        boolean pressed=true,empty;
        boolean isEmpty(){return empty;}
        void setEmpty(){empty=true;}
        void setState(int[] state){pressed=state.length!=0;}
        void jumpToCurrentState(){check(!pressed);jumps++;}
    }
    static class DialogsRecyclerView extends RecyclerView {
        int scroll,redraws;
        Selector selectorDrawable=new Selector(),selectorRect=new Selector();
        void invalidate(){redraws++;}
        RIPPLE
        int getScrollState(){return scroll;}
        boolean isAnimating(){return false;}
    }
    static class ViewPage {
        DialogsRecyclerView listView=new DialogsRecyclerView();
        Object animationSupportListView;
    }
    static class BaseFragment {}
    static class ChatActivity extends BaseFragment {}
    static class MainTabsActivity extends BaseFragment {
        DialogsActivity dialogs=new DialogsActivity();
        BaseFragment getCurrentVisibleFragment(){return dialogs;}
    }
    static class DialogsActivity extends BaseFragment {
        ViewPage[] viewPages={new ViewPage()};
        boolean searching,searchIsShowed,tabsAnimationInProgress,isSlideBackTransition;
        float getRightSlidingProgress(){return 0f;}
        ROWS
    }
    BaseFragment newFragment,oldFragment;
    BaseFragment getLastFragmentIncludeMainTabs(){
        return oldFragment instanceof MainTabsActivity tabs ? tabs.getCurrentVisibleFragment() : oldFragment;
    }
    boolean isSheet,isLayersLayout;
    boolean isHardwareAccelerated(){return true;}
    View slideRows;
    METHODS
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    void test(boolean open){
        MainTabsActivity tabs=new MainTabsActivity();
        oldFragment=open?tabs:new ChatActivity();
        newFragment=open?new ChatActivity():tabs;
        DialogsRecyclerView list=tabs.dialogs.viewPages[0].listView;
        list.scroll=1;beginSlideRows(open);check(slideRows==null);
        finishChatOpenRipple(newFragment,false,true);
        list.scroll=0;
        finishChatOpenRipple(newFragment,true,true);
        finishChatOpenRipple(newFragment,false,false);
        NekoConfig.ios27LiquidGlass=false;finishChatOpenRipple(newFragment,false,true);
        NekoConfig.ios27LiquidGlass=true;
        tabs.dialogs.searching=true;finishChatOpenRipple(newFragment,false,true);
        tabs.dialogs.searching=false;
        check(list.redraws==0 && list.selectorDrawable.jumps==0);
        finishChatOpenRipple(newFragment,false,true);
        finishChatOpenRipple(newFragment,false,true);
        check(list.selectorRect.empty==open && list.redraws==(open?1:0));
        check(list.selectorDrawable.jumps==list.redraws);
        list.selectorDrawable=null;finishChatOpenRipple(newFragment,false,true);
        list.scroll=0;list.type=2;beginSlideRows(open);endSlideRows();check(list.changes==0);
        list.type=0;beginSlideRows(open);check(slideRows==list && list.type==2);
        endSlideRows();endSlideRows();check(list.type==0 && list.changes==2 && slideRows==null);
        tabs.dialogs.searching=true;beginSlideRows(open);check(slideRows==null);
        tabs.dialogs.searching=false;beginSlideRows(open);list.type=1;endSlideRows();check(list.type==1);
        beginSlideRows(!open);check(slideRows==null);
    }
    public static void main(String[] args){new SlideRows().test(true);new SlideRows().test(false);}
}
""".replace('ROWS', rows).replace('METHODS', code).replace('RIPPLE', ripple))

    def test_chat_finish_runs_once_after_the_last_traversal(self):
        src = (ROOT / 'org/telegram/ui/ActionBar/ActionBarLayout.java').read_text()
        code = method(src, 'private void finishLayoutFrame(')
        run_java(self, 'FinishFrame', """
public class FinishFrame {
    static class ChatActivity {}
    static class Trace {
        static int depth;
        static void beginSection(String name){depth++;}
        static void endSection(){depth--;}
    }
    boolean transitionAnimationInProgress=true, attached=true, accept=true;
    Object newFragment=new ChatActivity();
    Runnable onOpenAnimationEndRunnable=()->{}, pending;
    int finishes;
    boolean isAttachedToWindow(){return attached;}
    boolean post(Runnable work){if(!accept)return false;pending=work;return true;}
    void onAnimationEndCheck(boolean forced){
        transitionAnimationInProgress=false;
        onOpenAnimationEndRunnable=null;
        finishes++;
    }
    METHOD
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        FinishFrame normal=new FinishFrame();
        normal.finishLayoutFrame(true,false);
        check(normal.finishes==0 && normal.transitionAnimationInProgress);
        normal.pending.run();normal.pending.run();
        check(normal.finishes==1 && Trace.depth==0);
        FinishFrame interrupted=new FinishFrame();
        interrupted.finishLayoutFrame(true,false);
        interrupted.onAnimationEndCheck(true);
        interrupted.pending.run();
        check(interrupted.finishes==1);
        interrupted.transitionAnimationInProgress=true;
        interrupted.onOpenAnimationEndRunnable=()->{};
        interrupted.pending.run();
        check(interrupted.finishes==1 && interrupted.transitionAnimationInProgress);
        for(int i=0;i<5;i++){
            FinishFrame f=new FinishFrame();
            if(i==2)f.attached=false;
            if(i==3)f.accept=false;
            if(i==4)f.newFragment=new Object();
            f.finishLayoutFrame(i!=0,i==1);
            check(f.finishes==1 && f.pending==null);
        }
    }
}
""".replace('METHOD', code.replace('android.os.Trace.', 'Trace.')))

    def test_swipe_layer_and_media_lifecycle(self):
        src = (ROOT / 'org/telegram/ui/ActionBar/ActionBarLayout.java').read_text()
        code = '\n'.join(method(src, signature) for signature in (
            'private boolean useSharedChatSwipe(', 'private void prepareSwipeLayer(',
            'private void finishChatSwipe(', 'public void onSlideAnimationEnd('))
        run_java(self, 'SwipeLayer', """
public class SwipeLayer {
    static class Build { static class VERSION { static int SDK_INT=36; } }
    static class NekoConfig {
        static int ANIMATION_STYLE_IOS=1, ANIMATION_STYLE_AOSP=2, predictiveBackAnimationStyle;
        static boolean ios27LiquidGlass=true;
    }
    static class LiteMode { static int FLAG_LIQUID_GLASS; static boolean isEnabled(int f){return true;} }
    static class SharedConfig { static boolean chatBlurEnabled(){return true;} }
    static class NavigationHeaderButtons { static boolean enabled=true; static boolean modeEnabled(){return enabled;} }
    static class NotificationCenter {
        int starts, ends;
        int setAnimationInProgress(int previous,int[] ids){starts++;return 42;}
        void onAnimationFinish(int index){check(index==42);ends++;}
    }
    static class BaseFragment {
        NotificationCenter center=new NotificationCenter();
        NotificationCenter getNotificationCenter(){return center;}
    }
    static class ChatActivity extends BaseFragment {}
    boolean predictiveBackInProgress=true,isSheet,isLayersLayout,inPreviewMode;
    boolean isHardwareAccelerated(){return true;}
    int LAYER_TYPE_HARDWARE=2, layers;
    SwipeLayer containerView=this;
    void setLayerType(int type,Object paint){layers++;}
    NotificationCenter chatSwipeCenter;
    int chatSwipeIndex;
    int releasedRows;
    void endSlideRows(){releasedRows++;}
    void completeSlide(boolean cancel){check(chatSwipeCenter!=null);if(cancel) return;}
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    METHODS
    void test(int style,boolean cancel){
        NekoConfig.predictiveBackAnimationStyle=style;
        ChatActivity chat=new ChatActivity();
        prepareSwipeLayer(chat);prepareSwipeLayer(chat);
        check(layers==0 && chat.center.starts==1 && chat.center.ends==0);
        onSlideAnimationEnd(cancel);finishChatSwipe();
        check(chatSwipeCenter==null && chat.center.ends==1 && releasedRows==1);
        prepareSwipeLayer(new BaseFragment());
        NavigationHeaderButtons.enabled=false;prepareSwipeLayer(chat);NavigationHeaderButtons.enabled=true;
        predictiveBackInProgress=false;prepareSwipeLayer(chat);
        check(layers==3 && chat.center.starts==1);
    }
    public static void main(String[] args){new SwipeLayer().test(1,true);new SwipeLayer().test(2,false);}
}
""".replace('METHODS', code.replace('org.telegram.ui.Components.NavigationHeaderButtons', 'NavigationHeaderButtons')))

    def test_direct_predictive_does_not_prepare_stock_list_effects(self):
        classes = []
        for name in ('DialogsActivity','TopicsFragment'):
            source = (ROOT / f'org/telegram/ui/{name}.java').read_text()
            code = (method(source, 'public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide)')
                    + method(source, 'public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide, boolean directPredictive)'))
            classes.append(f'static class {name} extends State {{ {code} }}')
        run_java(self, 'DirectPredictiveSlide', r'''
public class DirectPredictiveSlide {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static class State {
        boolean isSlideBackTransition;
        Object slideBackTransitionAnimator;
        float slideFragmentProgress=1;
        int starts,ends,progressChanges;
        void setFragmentIsSliding(boolean sliding){if(sliding)starts++;else ends++;}
        void setSlideTransitionProgress(float p){slideFragmentProgress=p;progressChanges++;}
        public void prepareFragmentToSlide(boolean top,boolean begin){}
        public void prepareFragmentToSlide(boolean top,boolean begin,boolean direct){}
    }
    CLASSES
    static void exercise(State s){
        for(int i=0;i<100;i++){
            s.prepareFragmentToSlide(false,true,true); // direct iOS/M3
            check(!s.isSlideBackTransition);
            s.prepareFragmentToSlide(false,false);
        }
        check(s.starts==0 && s.ends==0 && s.progressChanges==0);
        s.prepareFragmentToSlide(false,true,false); // stock swipe
        s.prepareFragmentToSlide(false,true,false);
        check(s.starts==1 && s.isSlideBackTransition);
        s.slideFragmentProgress=.3f;
        s.prepareFragmentToSlide(false,false);
        s.prepareFragmentToSlide(false,false);
        check(!s.isSlideBackTransition && s.ends==1 && s.progressChanges==1 && s.slideFragmentProgress==1);
    }
    public static void main(String[] args){exercise(new DialogsActivity());exercise(new TopicsFragment());}
}
'''.replace('CLASSES','\n'.join(classes)))

    def test_slide_occlusion(self):
        src = (ROOT / 'org/telegram/ui/ActionBar/ActionBarLayout.java').read_text()
        code = method(src, 'private static boolean coversSlide(') + method(src, 'private void clipBehindChat(')
        run_java(self, 'SlideClip', """
public class SlideClip {
    static final int VISIBLE=0;
    static class NekoConfig { static int ANIMATION_STYLE_IOS=1, openAnimationStyle=1, closeAnimationStyle=1, predictiveBackAnimationStyle=1; }
    static class Rect { boolean contains(int l,int t,int r,int b){return true;} }
    static class Outline {
        void setEmpty(){} boolean getRect(Rect r){return true;} float getRadius(){return 94;}
        void getOutline(View v, Outline o){}
    }
    static class Canvas {
        int right;
        void clipRect(int l,int t,int r,int b){right=r;}
    }
    static class View {
        float x, alpha=1; View parent; boolean rounded, clipped, wallpaper=true;
        int getVisibility(){return 0;} float getAlpha(){return alpha;}
        float getX(){return x;} float getY(){return 0;}
        int getWidth(){return 1264;} int getHeight(){return 2780;}
        float getScaleX(){return 1;} float getScaleY(){return 1;}
        float getRotationX(){return 0;} float getRotationY(){return 0;} float getRotation(){return 0;}
        Object getAnimation(){return null;} boolean getClipBounds(Rect r){return clipped;}
        View getParent(){return parent;} boolean getClipToOutline(){return rounded;}
        Outline getOutlineProvider(){return new Outline();}
        boolean hasCoveringWallpaper(Rect clip){return wallpaper;}
    }
    static class BaseFragment {}
    static class ChatActivity extends BaseFragment {
        View chat=new View();
        View getContentView(){return chat;}
    }
    int getWidth(){return 1264;} int getHeight(){return 2780;}
    Object onOpenAnimationEndRunnable,onCloseAnimationEndRunnable,currentAnimation;
    boolean transitionAnimationInProgress=true,isSheet,isLayersLayout,inPreviewMode,transitionAnimationPreviewMode,
            m3PredictiveActive,predictiveBackInProgress;
    BaseFragment newFragment,oldFragment;
    BaseFragment getLastFragment(){return newFragment;}
    View containerView=new View(),containerViewBack=new View();
    Rect slideClip=new Rect(); Outline slideOutline=new Outline();
    METHODS
    void expect(View v,int right){
        Canvas c=new Canvas();clipBehindChat(c,v);
        if(c.right!=right)throw new AssertionError(c.right+" != "+right);
    }
    void test(boolean opening){
        ChatActivity page=new ChatActivity();
        if(opening){newFragment=page;onOpenAnimationEndRunnable=page;}
        else{oldFragment=page;onCloseAnimationEndRunnable=page;}
        View front=opening?containerView:containerViewBack,rear=opening?containerViewBack:containerView;
        page.chat.parent=front;
        front.x=300.25f;front.rounded=true;
        expect(front,0);expect(rear,397);
        front.rounded=false;expect(rear,303);
        front.alpha=.9f;expect(rear,0);front.alpha=1;
        page.chat.wallpaper=false;expect(rear,0);page.chat.wallpaper=true;
        page.chat.clipped=true;expect(rear,0);page.chat.clipped=false;
        predictiveBackInProgress=true;expect(rear,0);
        if(opening){
            transitionAnimationInProgress=false;onOpenAnimationEndRunnable=null;m3PredictiveActive=true;
            front.rounded=true;expect(front,0);expect(rear,397);
            front.x=600;expect(rear,696);
            page.chat.wallpaper=false;expect(rear,0);page.chat.wallpaper=true;
            NekoConfig.predictiveBackAnimationStyle=2;expect(rear,0);NekoConfig.predictiveBackAnimationStyle=1;
            m3PredictiveActive=false;expect(rear,0);
            transitionAnimationInProgress=true;onOpenAnimationEndRunnable=page;
        }
        predictiveBackInProgress=false;
        front.x=-1;expect(rear,0);front.x=1263;expect(rear,0);
        front.x=100;currentAnimation=page;expect(rear,0);
    }
    public static void main(String[] args){new SlideClip().test(true);new SlideClip().test(false);}
}
""".replace('METHODS', code.replace('org.telegram.ui.Components.SizeNotifierFrameLayout', 'View')))
