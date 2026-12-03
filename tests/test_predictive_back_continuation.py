"""Run actual predictive-back frame dispatch with a controllable animator."""
import re
import unittest

from test_glass_blur import ROOT
from test_glass_chat_refresh import run_java


class PredictiveBackContinuationTest(unittest.TestCase):
    def test_release_continues_current_frames_and_curve(self):
        sources = []
        for name in ('PredictiveBackProgress', 'PredictiveBackReturn'):
            source = (ROOT / f'zxc/iconic/xenon/helpers/{name}.java').read_text()
            source = re.sub(r'^(?:package|import) .*;\n', '', source, flags=re.M)
            sources.append(source.replace(f'public final class {name}', f'static final class {name}'))
        run_java(self, 'BackContinuationHarness', r'''
public class BackContinuationHarness {
    interface Interpolator { float getInterpolation(float p); }
    static class PathInterpolator implements Interpolator {
        PathInterpolator(float a,float b,float c,float d) {}
        public float getInterpolation(float p) { return 1f-(float)Math.cbrt(1f-p); }
    }
    static class CubicBezierInterpolator {
        static Interpolator StandardDecelerate=p->1-(1-p)*(1-p)*(1-p),EASE_BOTH=p->p;
    }
    static class NekoConfig { static boolean predictiveBackDecelerate=true; }
    interface OnBackAnimationCallback {
        void onBackStarted(BackEvent e);void onBackProgressed(BackEvent e);void onBackCancelled();void onBackInvoked();
    }
    static class BackEvent {
        float x,y,p;int edge;
        BackEvent(float x,float y,float p,int edge) {this.x=x;this.y=y;this.p=p;this.edge=edge;}
        float getTouchX(){return x;}float getTouchY(){return y;}float getProgress(){return p;}int getSwipeEdge(){return edge;}
    }
    static class Animator {}
    static class AnimatorListenerAdapter { public void onAnimationEnd(Animator a) {} }
    interface Update { void frame(ValueAnimator a); }
    static class ValueAnimator extends Animator {
        static int starts;static ValueAnimator latest;float from,to,value;Update update;AnimatorListenerAdapter listener;
        static ValueAnimator ofFloat(float from,float to){ValueAnimator a=new ValueAnimator();a.from=from;a.to=to;return a;}
        void setDuration(long n){}void setInterpolator(Interpolator i){}void addUpdateListener(Update u){update=u;}
        void addListener(AnimatorListenerAdapter l){listener=l;}void start(){starts++;latest=this;}
        Object getAnimatedValue(){return value;}void removeAllListeners(){listener=null;}void removeAllUpdateListeners(){update=null;}
        void cancel(){}void step(float p){value=from+(to-from)*p;update.frame(this);if(p==1&&listener!=null)listener.onAnimationEnd(this);}
    }
    SOURCES
    static class Delegate implements OnBackAnimationCallback {
        float p;int cancelled,invoked;
        public void onBackStarted(BackEvent e){}public void onBackProgressed(BackEvent e){p=e.p;}
        public void onBackCancelled(){cancelled++;}public void onBackInvoked(){invoked++;}
    }
    static BackEvent event(float p){return new BackEvent(100,200,p,0);}
    static void check(boolean ok){if(!ok)throw new AssertionError("Predictive animation restarted");}
    public static void main(String[] args) {
        Delegate d=new Delegate();PredictiveBackReturn back=new PredictiveBackReturn(d);
        back.onBackStarted(event(0));back.onBackProgressed(event(.7f));back.onBackProgressed(event(.65f));
        check(d.p==.65f && ValueAnimator.starts==0);
        back.onBackProgressed(event(.4f));back.onBackCancelled();check(ValueAnimator.starts==1);
        ValueAnimator a=ValueAnimator.latest;a.step(0);check(Math.abs(d.p-.4f)<.00001);
        a.step(.5f);check(d.p<.4f);back.onBackCancelled();check(ValueAnimator.starts==1);
        a.step(1);check(d.cancelled==1 && d.p==0);
        back.onBackStarted(event(0));back.onBackProgressed(event(.8f));back.onBackProgressed(event(0));back.onBackCancelled();
        check(d.cancelled==2 && ValueAnimator.starts==1); // Android already finished rollback.
        back.onBackStarted(event(0));back.onBackProgressed(event(.6f));back.onBackInvoked();check(d.invoked==1&&d.p==.6f);
        for(Interpolator curve:new Interpolator[]{p->p*p*p,CubicBezierInterpolator.StandardDecelerate,p->p})
        for(float start:new float[]{0,.1f,.5f,.8f,.99f}) {
            Interpolator rest=PredictiveBackProgress.continuation(curve,start);
            check(Math.abs(rest.getInterpolation(0))<.00002 && rest.getInterpolation(1)>.9999f);
            float previous=start;
            for(int i=1;i<=100;i++) {
                float current=start+(1-start)*rest.getInterpolation(i/100f);
                check(current>=previous && current<=1.00001f);previous=current;
            }
        }
        Interpolator rest=PredictiveBackProgress.continuation(p->p*p*p,.5f);
        check(rest.getInterpolation(.01f)>.005f); // Original ease-in restarted from zero would be .000001.
    }
}
'''.replace('SOURCES', '\n'.join(sources)))


if __name__ == '__main__':
    unittest.main()
