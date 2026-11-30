import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatPredictiveFadeSnapshotTest(unittest.TestCase):
    def test_gesture_reuses_capture_but_resize_and_both_end_paths_refresh(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
        setter = method(source, 'private void setFadeBlurNavigationGesture(')
        reuse = method(source, 'private boolean shouldReuseNavigationFadeSnapshot(')
        run_java(self, 'PredictiveFadeHarness', r'''
public class PredictiveFadeHarness {
 boolean fadeBlurNavigationGesture;int fadeBlurSnapshotWidth,fadeBlurSnapshotHeight;
 long lastFadeBlurUpdateTime;int invalidations,captures;
 void invalidateFadeBlur(){invalidations++;}
 SETTER
 REUSE
 void capture(int width,int height){
  if(shouldReuseNavigationFadeSnapshot(width,height))return;
  captures++;fadeBlurSnapshotWidth=width;fadeBlurSnapshotHeight=height;
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  PredictiveFadeHarness v=new PredictiveFadeHarness();
  v.setFadeBlurNavigationGesture(true);
  check(!v.shouldReuseNavigationFadeSnapshot(1264,2780));
  v.capture(1264,2780);
  for(int frame=0;frame<120;frame++)v.capture(1264,2780);
  check(v.captures==1);
  v.capture(2780,1264);v.capture(2780,1264);check(v.captures==2);
  check(!v.shouldReuseNavigationFadeSnapshot(0,0));
  for(int endPath=0;endPath<2;endPath++){
   v.lastFadeBlurUpdateTime=999;
   v.setFadeBlurNavigationGesture(false);
   check(v.lastFadeBlurUpdateTime==0 && v.invalidations==endPath+1);
   int before=v.captures;v.capture(2780,1264);check(v.captures==before+1);
   v.setFadeBlurNavigationGesture(false);check(v.invalidations==endPath+1);
   v.setFadeBlurNavigationGesture(true);
  }
  // A rebuilt source must obtain its own first snapshot even with the same size.
  v.fadeBlurSnapshotWidth=v.fadeBlurSnapshotHeight=0;
  check(!v.shouldReuseNavigationFadeSnapshot(2780,1264));
 }
}
'''.replace('SETTER', setter).replace('REUSE', reuse))
        self.assertIn('setFadeBlurNavigationGesture(beginSlide);', method(source, 'public void prepareFragmentToSlide('))
        capture = method(source, 'private void captureFadeBlur(')
        self.assertLess(capture.index('shouldReuseNavigationFadeSnapshot'), capture.index('fadeBlurSource.beginRecording'))
        self.assertLess(capture.index('fadeBlurSource.endRecording()'), capture.index('fadeBlurSnapshotWidth = fw'))
        self.assertIn('fadeBlurSnapshotWidth = fadeBlurSnapshotHeight = 0;\n            fadeBlurSource = new GlassSourceRenderNode', source)


if __name__ == '__main__':
    unittest.main()
