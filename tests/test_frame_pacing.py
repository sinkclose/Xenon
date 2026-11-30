import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java
class FramePacingTest(unittest.TestCase):
 def test_transition_clock_uses_precise_frame_time(self):
  s=(ROOT/'org/telegram/ui/ActionBar/ActionBarLayout.java').read_text(encoding='utf-8')
  a=s.index('                if (animationRunnable != this)',s.index('public void doFrame(long frameTimeNanos)'))
  b=s.index('                if (newFragment != null)',a)
  body=s[a:b]
  harness=r'''
public class PacingHarness {
 static class Clock {
  Object animationRunnable;boolean first,preview,open=true,styledOpen=true,styledClose=true;
  long lastFrameTime,transitionAnimationStartTime;float animationProgress,layoutAnimationDuration=1000;
  void frame(long frameTimeNanos){animationRunnable=this;tick(frameTimeNanos);}
  void tick(long frameTimeNanos){BODY}
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  for(int hz:new int[]{60,90,120,144}){
   Clock c=new Clock();long start=1000000000L;
   for(int i=0;i<=hz/2;i++)c.frame(start+Math.round(i*1e9/hz));
   check(Math.abs(c.animationProgress-.5f)<.00001f);
   for(int i=hz/2+1;i<=hz;i++)c.frame(start+Math.round(i*1e9/hz));
   check(Math.abs(c.animationProgress-1f)<.00001f);
  }
  Clock c=new Clock();c.frame(1000000000L);c.frame(1008333333L);
  check(Math.abs(c.animationProgress-.008333333f)<.0000001f);
  float before=c.animationProgress;c.animationRunnable=null;c.tick(1100000000L);
  check(c.animationProgress==before);
 }
}
'''.replace('BODY',body)
  run_java(self,'PacingHarness',harness)
 def test_capture_is_coalesced_within_traversal(self):
  s=(ROOT/'org/telegram/ui/Components/ProgressiveFadeBlurController.java').read_text(encoding='utf-8')
  body=method(s,'private boolean capturedInCurrentTraversal(')
  harness=r'''
public class CapturePacingHarness {
 static class Capture {
  boolean captureOnDraw=true;long drawTraversal,lastCapturedTraversal=-1,lastCaptureTransform,lastCaptureSettings;
  int records;
  BODY
  void request(long transform,long settings){
   if(capturedInCurrentTraversal(transform,settings))return;
   records++;lastCaptureTransform=transform;lastCaptureSettings=settings;lastCapturedTraversal=drawTraversal;
  }
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Capture c=new Capture();
  for(int frame=0;frame<120;frame++){c.drawTraversal++;c.request(1,1);c.request(1,1);}
  check(c.records==120);
  c.request(2,1);check(c.records==121);
  c.request(2,2);check(c.records==122);
  c.request(2,2);check(c.records==122);
  c.drawTraversal++;c.request(2,2);check(c.records==123);
  c.captureOnDraw=false;c.request(2,2);check(c.records==124);
 }
}
'''.replace('BODY',body)
  run_java(self,'CapturePacingHarness',harness)
if __name__=='__main__':unittest.main()
