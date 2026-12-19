"""The first nonzero predictive-back frame must not be discarded or rebased."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class PredictiveBackStartTest(unittest.TestCase):
    def test_first_positive_frame_in_both_fragment_callbacks(self):
        ios = (ROOT / 'zxc/iconic/xenon/helpers/IosPredictiveBack.java').read_text()
        material = (ROOT / 'zxc/iconic/xenon/helpers/Material3PredictiveBack.java').read_text()
        callbacks = []
        for name, source in [('Ios', ios), ('Material', material)]:
            callbacks.append('static class ' + name + ' extends State {\n'
                             + method(source, 'public void onBackProgressed(') + '\n}')
        callbacks[0] = callbacks[0][:-1] + '\n'.join(method(ios, signature) for signature in (
            'public void onBackStarted(', 'public void onBackCancelled(', 'public void onBackInvoked(',
            'private void undoStockPrep(')) + '}'
        run_java(self, 'PredictiveStartHarness', r'''
public class PredictiveStartHarness {
    interface Interpolator { float getInterpolation(float p); }
    static class PredictiveBackProgress {
        static Interpolator FULL_SCREEN=p->1-(1-p)*(1-p)*(1-p);
        static float interpolate(float p) { return FULL_SCREEN.getInterpolation(p); }
    }
    static class NekoConfig {
        static boolean predictiveBackDecelerate;
        static int predictiveBackIntensity=10;
        static int ANIMATION_STYLE_IOS=1,ANIMATION_STYLE_AOSP_ALT=2,ANIMATION_STYLE_AOSP_LEGACY=3,ANIMATION_STYLE_AOSP_9=4;
    }
    static class BackEvent {
        static final int EDGE_LEFT=0,EDGE_RIGHT=1;
        float progress,y=100;int edge;
        BackEvent(float p){progress=p;}
        float getTouchX(){return 0;}int getSwipeEdge(){return edge;}
        float getProgress(){return progress;}float getTouchY(){return y;}
    }
    static class View {
        Object getOutlineProvider(){return null;}boolean getClipToOutline(){return false;}
        Object getClipBounds(){return null;}float getTranslationY(){return 0;}
    }
    static class Layout {
        boolean predictiveInput=true,m3PredictiveActive,predictiveBackInProgress;
        int starts,undos;
        void onBackStarted(float x,float y){starts++;predictiveInput=true;}
        void onSlideAnimationEnd(boolean cancel){undos++;}
        View containerView=new View(),containerViewBack=new View();
        void setAospPredictiveTransitionActive(boolean b){}void invalidate(){}
    }
    static float clamp(float p,float lo,float hi){return Math.max(lo,Math.min(p,hi));}
    static class State {
        static Interpolator BACK_GESTURE=PredictiveBackProgress.FULL_SCREEN;
        boolean invoked,attached,deferredStart;Object runningAnim;
        int backs;float progress;Runnable plainBack=()->backs++;
        void finishPreviousAnimation(){}void runFinishAnim(boolean cancel){}void finalizeStock(boolean cancel){}
        int style=NekoConfig.ANIMATION_STYLE_IOS,frames;
        float lastRawProgress,lastTouchY,savedTranslationY,savedBackTranslationY,drawn;
        Object savedOutlineProvider,savedBackOutlineProvider,savedClipBounds,savedBackClipBounds;
        boolean savedClipToOutline,savedBackClipToOutline;
        Layout layout=new Layout();
        boolean usesGuidelineFadeThrough(){return false;}
        void attachRoundedCorners(){}void attachOverlays(){}void prepareRects(){}
        void applyFrame(float p){frames++;drawn=p;}
        void onGestureProgress(float p,float y){applyFrame(p);}
    }
    CALLBACKS
    static void check(boolean ok){if(!ok)throw new AssertionError("Predictive preview starts late");}
    public static void main(String[] args) {
        for(boolean decelerate:new boolean[]{false,true}) for(int intensity:new int[]{1,10,20}) {
            NekoConfig.predictiveBackDecelerate=decelerate;NekoConfig.predictiveBackIntensity=intensity;
            for(float p:new float[]{.0001f,.001f,.005f,.014f,.015f,.02f,.2f}) {
                Ios ios=new Ios();Material material=new Material();
                ios.onBackProgressed(new BackEvent(p));material.onBackProgressed(new BackEvent(p));
                check(ios.attached&&material.attached&&ios.frames==1&&material.frames==1);
                check(ios.drawn>0&&material.drawn>0);
                float expected=(decelerate?PredictiveBackProgress.interpolate(p):p)*intensity/10f;
                check(Math.abs(ios.drawn-expected)<.00001f);
            }
        }
        BackEvent key=new BackEvent(0);key.y=0;
        Ios button=new Ios();button.layout.predictiveInput=false;
        button.onBackStarted(key);button.onBackProgressed(key);button.onBackInvoked();
        check(button.layout.starts==0 && button.layout.undos==0 && button.backs==1);
        Ios swipe=new Ios();swipe.layout.predictiveInput=false;
        swipe.onBackStarted(new BackEvent(0));check(swipe.layout.starts==1);
        swipe.onBackProgressed(new BackEvent(.1f));check(swipe.frames==1 && swipe.layout.starts==1);
        Ios deferred=new Ios();deferred.layout.predictiveInput=false;
        deferred.onBackStarted(key);deferred.onBackProgressed(new BackEvent(.1f));
        deferred.onBackProgressed(new BackEvent(.2f));
        check(deferred.frames==2 && deferred.layout.starts==1);
        Ios aborted=new Ios();aborted.layout.predictiveInput=false;
        key.edge=2;key.y=100;aborted.onBackStarted(key);aborted.onBackCancelled();
        aborted.onBackProgressed(new BackEvent(.1f));
        check(aborted.layout.starts==0 && aborted.frames==0 && aborted.backs==0);
        Ios zero=new Ios();zero.onBackProgressed(new BackEvent(0));check(!zero.attached&&zero.frames==0);
        Material zeroM=new Material();zeroM.onBackProgressed(new BackEvent(0));check(!zeroM.attached&&zeroM.frames==0);
    }
}
'''.replace('CALLBACKS', '\n'.join(callbacks)))


if __name__ == '__main__':
    unittest.main()
