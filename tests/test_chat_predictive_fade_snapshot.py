import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatPredictiveFadeSnapshotTest(unittest.TestCase):
    def test_gesture_reuses_capture_but_resize_and_both_end_paths_refresh(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
        setter = method(source, 'private void setFadeBlurNavigationGesture(')
        reuse = method(source, 'private boolean shouldReuseNavigationFadeSnapshot(')
        defer = method(source, 'private boolean deferNavigationGlassRefresh(')
        capture = method(source, 'private void invalidateBlurCaptures(')
        self.assertLess(capture.index('invalidateResultRenderNodes('), capture.index('navigationGlassWidth ='))
        self.assertIn('if (deferNavigationGlassRefresh()) return;', source)
        run_java(self, 'PredictiveFadeHarness', r'''
public class PredictiveFadeHarness {
 boolean fadeBlurNavigationGesture;int fadeBlurSnapshotWidth,fadeBlurSnapshotHeight;
 long lastFadeBlurUpdateTime;int invalidations,captures;
 static class SharedConfig {static boolean chatBlurEnabled(){return true;}}
 static class NekoConfig {static boolean ios27LiquidGlass=true;}
 static class RecyclerView {
  static final int SCROLL_STATE_IDLE=0;
  int width=1264,height=2780,scroll,redraws;boolean layout,animating,edge;
  int getWidth(){return width;} int getHeight(){return height;}
  boolean isLayoutRequested(){return layout;} boolean isComputingLayout(){return false;}
  int getScrollState(){return scroll;} boolean hasActiveEdgeEffects(){return edge;}
  boolean isAnimating(){return animating;} void invalidate(){redraws++;}
 }
 int navigationGlassWidth,navigationGlassHeight,refreshes;
 boolean navigationGlassDirty,chatFadePreparationPending;
 Object parentChatActivity;
 RecyclerView chatListView=new RecyclerView(),contentView=new RecyclerView();
 PredictiveFadeHarness getGlassEngine(){return this;}
 void invalidateContent(Object area){check(area==null);refreshes++;}
 DEFER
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
  check(!v.deferNavigationGlassRefresh()); // The first glass recording must run.
  v.navigationGlassWidth=1264;v.navigationGlassHeight=2780;
  v.chatListView.scroll=1;check(!v.deferNavigationGlassRefresh());v.chatListView.scroll=0;
  v.chatListView.layout=true;check(!v.deferNavigationGlassRefresh());v.chatListView.layout=false;
  v.chatListView.edge=true;check(!v.deferNavigationGlassRefresh());v.chatListView.edge=false;
  v.chatListView.animating=true;check(!v.deferNavigationGlassRefresh());v.chatListView.animating=false;
  v.contentView.width=2780;check(!v.deferNavigationGlassRefresh());v.contentView.width=1264;
  NekoConfig.ios27LiquidGlass=false;check(!v.deferNavigationGlassRefresh());NekoConfig.ios27LiquidGlass=true;
  check(!v.navigationGlassDirty);
  v.capture(1264,2780);
  for(int frame=0;frame<120;frame++)v.capture(1264,2780);
  check(v.captures==1);
  v.capture(2780,1264);v.capture(2780,1264);check(v.captures==2);
  check(!v.shouldReuseNavigationFadeSnapshot(0,0));
  for(int endPath=0;endPath<2;endPath++){
   v.navigationGlassWidth=1264;v.navigationGlassHeight=2780;
   for(int frame=0;frame<60;frame++)check(v.deferNavigationGlassRefresh());
   check(v.refreshes==endPath);
   v.lastFadeBlurUpdateTime=999;
   v.setFadeBlurNavigationGesture(false);
   check(v.lastFadeBlurUpdateTime==0 && v.invalidations==endPath+1);
   int before=v.captures;v.capture(2780,1264);check(v.captures==before+1);
   v.setFadeBlurNavigationGesture(false);check(v.invalidations==endPath+1);
   check(!v.deferNavigationGlassRefresh() && !v.navigationGlassDirty);
   check(v.refreshes==endPath+1 && v.contentView.redraws==endPath+1);
   v.setFadeBlurNavigationGesture(true);
   check(!v.deferNavigationGlassRefresh());
  }
  // A rebuilt source must obtain its own first snapshot even with the same size.
  v.fadeBlurSnapshotWidth=v.fadeBlurSnapshotHeight=0;
  check(!v.shouldReuseNavigationFadeSnapshot(2780,1264));
 }
}
'''.replace('SETTER', setter).replace('REUSE', reuse).replace('DEFER', defer))
        self.assertIn('setFadeBlurNavigationGesture(beginSlide);', method(source, 'public void prepareFragmentToSlide('))
        capture = method(source, 'private void captureFadeBlur(')
        self.assertLess(capture.index('shouldReuseNavigationFadeSnapshot'), capture.index('fadeBlurSource.beginRecording'))
        self.assertLess(capture.index('fadeBlurSource.endRecording()'), capture.index('fadeBlurSnapshotWidth = fw'))
        self.assertIn('fadeBlurSnapshotWidth = fadeBlurSnapshotHeight = 0;\n            fadeBlurSource = new GlassSourceRenderNode', source)


if __name__ == '__main__':
    unittest.main()
