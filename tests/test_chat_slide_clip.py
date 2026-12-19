"""Exercise the actual page selection and clip geometry without an Android build."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatSlideClipTest(unittest.TestCase):
    def test_slide_occlusion(self):
        src = (ROOT / 'org/telegram/ui/ActionBar/ActionBarLayout.java').read_text()
        code = method(src, 'private static boolean coversSlide(') + method(src, 'private void clipBehindChat(')
        run_java(self, 'SlideClip', """
public class SlideClip {
    static final int VISIBLE=0;
    static class NekoConfig { static int ANIMATION_STYLE_IOS=1, openAnimationStyle=1, closeAnimationStyle=1; }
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
        predictiveBackInProgress=true;expect(rear,0);predictiveBackInProgress=false;
        front.x=-1;expect(rear,0);front.x=1263;expect(rear,0);
        front.x=100;currentAnimation=page;expect(rear,0);
    }
    public static void main(String[] args){new SlideClip().test(true);new SlideClip().test(false);}
}
""".replace('METHODS', code.replace('org.telegram.ui.Components.SizeNotifierFrameLayout', 'View')))
