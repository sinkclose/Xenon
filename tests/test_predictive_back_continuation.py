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
        // Sample an actual cubic path, including the near-zero singularity of
        // StandardDecelerate. A polynomial ease-out hides the Android snap.
        final float[] x=new float[2001],y=new float[2001];
        PathInterpolator(float a,float b,float c,float d) {
            for(int i=0;i<x.length;i++) {
                float t=i/2000f,u=1-t;
                x[i]=3*u*u*t*a+3*u*t*t*c+t*t*t;
                y[i]=3*u*u*t*b+3*u*t*t*d+t*t*t;
            }
        }
        public float getInterpolation(float p) {
            if(p<=0)return 0;if(p>=1)return 1;
            int low=0,high=x.length-1;
            while(high-low>1){int mid=(low+high)/2;if(x[mid]<p)low=mid;else high=mid;}
            return y[low]+(y[high]-y[low])*(p-x[low])/(x[high]-x[low]);
        }
    }
    static class CubicBezierInterpolator {
        static Interpolator StandardDecelerate=new PathInterpolator(0,0,0,1),
            EASE_OUT=new PathInterpolator(0,0,.58f,1),EASE_BOTH=new PathInterpolator(.42f,0,.58f,1);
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
        Interpolator interpolator=p->p;
        static ValueAnimator ofFloat(float from,float to){ValueAnimator a=new ValueAnimator();a.from=from;a.to=to;return a;}
        void setDuration(long n){}void setInterpolator(Interpolator i){interpolator=i;}void addUpdateListener(Update u){update=u;}
        void addListener(AnimatorListenerAdapter l){listener=l;}void start(){starts++;latest=this;}
        Object getAnimatedValue(){return value;}void removeAllListeners(){listener=null;}void removeAllUpdateListeners(){update=null;}
        void cancel(){}void step(float p){if(update==null)return;value=from+(to-from)*interpolator.getInterpolation(p);
            update.frame(this);if(p==1&&listener!=null)listener.onAnimationEnd(this);}
    }
    SOURCES
    static class Delegate implements OnBackAnimationCallback {
        float p;int cancelled,invoked;
        public void onBackStarted(BackEvent e){}public void onBackProgressed(BackEvent e){p=e.p;}
        public void onBackCancelled(){cancelled++;}public void onBackInvoked(){invoked++;}
    }
    static BackEvent event(float p){return new BackEvent(100,200,p,0);}
    static void check(boolean ok){if(!ok)throw new AssertionError("Predictive animation discontinuity");}
    public static void main(String[] args) {
        Delegate d=new Delegate();PredictiveBackReturn back=new PredictiveBackReturn(d);
        back.onBackStarted(event(0));back.onBackProgressed(event(.7f));back.onBackProgressed(event(.65f));
        check(d.p>0 && d.p<.65f && ValueAnimator.starts==0);
        back.onBackProgressed(event(.4f));float release=d.p;back.onBackCancelled();check(ValueAnimator.starts==1);
        ValueAnimator a=ValueAnimator.latest;a.step(0);check(Math.abs(d.p-release)<.00001);
        a.step(.5f);check(d.p<release);back.onBackCancelled();check(ValueAnimator.starts==1);
        a.step(1);check(d.cancelled==1 && d.p==0);
        // Android's last raw spring step must not be amplified by preview easing
        // or followed by a second, visibly separate tail animation.
        check(CubicBezierInterpolator.StandardDecelerate.getInterpolation(.01f)>.11f);
        back.onBackStarted(event(0));back.onBackProgressed(event(.8f));
        float previousReturn=CubicBezierInterpolator.StandardDecelerate.getInterpolation(d.p);
        for(float p:new float[]{.7f,.5f,.3f,.1f,.03f,.01f}) {
            back.onBackProgressed(event(p));
            float visible=CubicBezierInterpolator.StandardDecelerate.getInterpolation(d.p);
            check(visible<=previousReturn);previousReturn=visible;
        }
        int starts=ValueAnimator.starts;
        check(previousReturn*2<.003f); // final step stays subpixel/small even at 2x intensity
        back.onBackProgressed(event(0));back.onBackCancelled();
        check(d.cancelled==2 && d.p==0 && ValueAnimator.starts==starts);
        back.onBackStarted(event(0));back.onBackProgressed(event(.6f));back.onBackInvoked();check(d.invoked==1&&d.p==.6f);
        // Reaching zero manually must not delay the next positive finger frame.
        back.onBackStarted(event(0));back.onBackProgressed(event(.02f));back.onBackProgressed(event(0));
        back.onBackProgressed(event(.0001f));check(d.p==.0001f && ValueAnimator.starts==starts);
        back.onBackProgressed(event(0));
        back.onBackCancelled();check(d.cancelled==3 && d.p==0);
        // A second gesture finalizes a pending cancel exactly once and tracks immediately.
        back.onBackStarted(event(0));back.onBackProgressed(event(.04f));back.onBackCancelled();ValueAnimator tail=ValueAnimator.latest;
        back.onBackStarted(event(0));check(d.cancelled==4 && d.p==0);
        back.onBackProgressed(event(.0001f));tail.step(1);check(d.p==.0001f && d.cancelled==4);
        // Finger reversals remain continuous, with immediate motion in either direction.
        back.onBackStarted(event(0));back.onBackProgressed(event(.8f));back.onBackProgressed(event(.4f));
        float before=d.p;back.onBackProgressed(event(.40001f));check(d.p>before && d.p-before<.0001f);
        before=d.p;back.onBackProgressed(event(.4f));check(d.p<before && before-d.p<.0001f);
        back.onBackProgressed(event(0));back.onBackCancelled();check(d.cancelled==5);
        // Native dispatchers can omit the exact zero frame; a subpixel residue
        // still finalizes immediately, without a new 240 ms cleanup animation.
        back.onBackStarted(event(0));back.onBackProgressed(event(.8f));back.onBackProgressed(event(.001f));
        starts=ValueAnimator.starts;back.onBackCancelled();check(d.p==0 && d.cancelled==6 && ValueAnimator.starts==starts);
        // Feed an Android-like critically damped rollback at 120 Hz. Both
        // preview curves must keep slowing down through the final cutoff,
        // with no velocity bump or appended animator in the last frames.
        for(Interpolator curve:new Interpolator[]{CubicBezierInterpolator.StandardDecelerate,PredictiveBackProgress.FULL_SCREEN})
        for(float intensity:new float[]{.1f,1,2}) {
            Delegate springDelegate=new Delegate();PredictiveBackReturn spring=new PredictiveBackReturn(springDelegate);
            spring.onBackStarted(event(0));
            for(float forward:new float[]{.0001f,.01f,.4f,.8f}) {
                spring.onBackProgressed(event(forward));check(springDelegate.p==forward);
            }
            starts=ValueAnimator.starts;
            float previousVisible=Math.min(1,curve.getInterpolation(springDelegate.p)*intensity),previousSpeed=Float.MAX_VALUE;
            for(int frame=1;frame<=120;frame++) {
                double t=frame/120.0,omega=Math.sqrt(1500);
                float raw=(float)(.8*(1+omega*t)*Math.exp(-omega*t));
                if(raw<.001f)raw=0;
                spring.onBackProgressed(event(raw));
                float visible=Math.min(1,curve.getInterpolation(springDelegate.p)*intensity),speed=previousVisible-visible;
                check(speed>=-.000001f);
                if(t>.12)check(speed<=previousSpeed+.00001f);
                if(raw==0){check(speed<.001f);break;}
                previousVisible=visible;previousSpeed=speed;
            }
            spring.onBackCancelled();check(springDelegate.cancelled==1 && springDelegate.p==0 && ValueAnimator.starts==starts);
        }
        // Linear mode retains the system rollback, with no extra animator.
        NekoConfig.predictiveBackDecelerate=false;back.reset();starts=ValueAnimator.starts;
        back.onBackStarted(event(0));back.onBackProgressed(event(.4f));back.onBackProgressed(event(0));back.onBackCancelled();
        check(d.p==0 && d.cancelled==7 && ValueAnimator.starts==starts);
        back.onBackStarted(event(0));back.onBackCancelled();check(d.cancelled==8 && ValueAnimator.starts==starts);
        for(Interpolator curve:new Interpolator[]{p->p*p*p,CubicBezierInterpolator.StandardDecelerate,p->p})
        for(float start:new float[]{0,.1f,.5f,.8f,.99f}) {
            Interpolator rest=PredictiveBackProgress.continuation(curve,start);
            check(Math.abs(rest.getInterpolation(0))<.0001 && rest.getInterpolation(1)>.9999f);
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
