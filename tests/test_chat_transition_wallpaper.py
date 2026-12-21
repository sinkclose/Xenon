import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatTransitionWallpaperTest(unittest.TestCase):
    def test_live_snow_updates_without_recapturing_messages(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
        callback = method(source, 'private final Choreographer.FrameCallback snowFrameCallback')
        record = method(source, 'private void recordSnow(').replace('android.graphics.RenderNode', 'RenderNode')
        run_java(self, 'ChatActivity', r'''
public class ChatActivity {
    interface Choreographer { interface FrameCallback { void doFrame(long t); } }
    static class Build { static class VERSION { static int SDK_INT=33; } }
    static class AndroidUtilities { static float density=1; }
    static class NekoConfig {
        static boolean snowAccumulation; static int snowDensity=100;
        static boolean animateChatSnow(){return true;} static boolean showSnowBackground(){return true;}
    }
    static class ChatSnowDrifts { ChatSnowDrifts(float d){} void advance(long t,float x,float y){} }
    static class Canvas {}
    static class RenderNode {
        boolean recorded;
        RenderNode(String name){} void setPosition(int l,int t,int r,int b){}
        boolean hasDisplayList(){return recorded;} void discardDisplayList(){recorded=false;}
        Canvas beginRecording(){return new Canvas();} void endRecording(){recorded=true;}
    }
    class View {
        int getWidth(){return 360;} int getHeight(){return 800;} float getX(){return 0;} float getY(){return 0;}
        boolean isHardwareAccelerated(){return hardware;} boolean areNavigationButtonsOwned(){return false;}
        void invalidate(){draws++;}
    }
    boolean hardware=true,snowFrameScheduled;
    int draws,frames,owners,captures,glassSourceCaptureDepth,BLUR_INVALIDATE_FLAG_WALLPAPER=1;
    View backgroundView=new View(),actionBar;
    ChatSnowDrifts snowDrifts; RenderNode snowLayer;
    ChatActivity chatSnow=this;
    ChatActivity getParentLayout(){return null;} View getView(){return null;}
    boolean canAnimateSnow(View v){return true;} void advanceFrame(View v,int d,ChatSnowDrifts s){}
    void drawFrame(View v,Canvas c,boolean advance){frames++;}
    void clearSnow(){} void scheduleSnowFrame(){} void invalidate(){}
    void invalidateAllGlassAttachedViews(){owners++;}
    void invalidateMergedVisibleBlurredPositionsAndSources(int flags){captures++;}
    ChatActivity getGlassEngine(){return this;} void invalidateContent(Object region){captures++;}
    RECORD
    CALLBACK;
    public static void main(String[] args){
        ChatActivity a=new ChatActivity();
        for(int i=0;i<120;i++) a.snowFrameCallback.doFrame(i);
        if(a.frames!=120 || a.draws!=120 || a.owners!=120 || a.captures!=1)
            throw new AssertionError("captures="+a.captures);
        a.snowLayer.discardDisplayList();
        a.snowFrameCallback.doFrame(120);
        if(a.captures!=2 || a.frames!=121) throw new AssertionError();
        ChatActivity b=new ChatActivity(); b.hardware=false;
        for(int i=0;i<3;i++) b.snowFrameCallback.doFrame(i);
        if(b.captures!=3 || b.draws!=3) throw new AssertionError();
    }
}
'''.replace('RECORD', record).replace('CALLBACK', callback))

    def test_transition_end_and_cancel_resume_wallpaper(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
        setter = method(source, 'private void setTriangleBackdropTransition(')
        slide = method(source, 'public void prepareFragmentToSlide(')
        run_java(self, 'ChatTransitionWallpaperHarness', r'''
public class ChatTransitionWallpaperHarness {
 static class Renderer {int stops;void suspend(){stops++;}}
 static class View {int invalidations;void invalidate(){invalidations++;}}
 static class Content {
  Renderer triangleWallpaperRenderer=new Renderer();View backgroundView=new View();
  int cancelled;
  void cancelSnowFrame(){cancelled++;}
 }
 static class Base {void prepareFragmentToSlide(boolean top,boolean begin){}}
 static class Chat extends Base {
  boolean triangleBackdropTransition;Content contentView;
  void setFadeBlurNavigationGesture(boolean moving) {}
  SETTER
  SLIDE
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Chat chat=new Chat();
  chat.setTriangleBackdropTransition(true);check(chat.triangleBackdropTransition);
  chat.contentView=new Content();chat.setTriangleBackdropTransition(false);
  check(!chat.triangleBackdropTransition && chat.contentView.triangleWallpaperRenderer.stops==1);
  for(int gesture=0;gesture<100;gesture++){
   chat.prepareFragmentToSlide(true,true);
   check(chat.triangleBackdropTransition && chat.contentView.cancelled==gesture+1);
   int stops=chat.contentView.triangleWallpaperRenderer.stops;
   chat.prepareFragmentToSlide(true,true);check(chat.contentView.triangleWallpaperRenderer.stops==stops);
   // The navigation layout calls beginSlide=false for completion AND cancellation.
   chat.prepareFragmentToSlide(true,false);
   check(!chat.triangleBackdropTransition);
  }
  check(chat.contentView.backgroundView.invalidations==201 && chat.contentView.cancelled==100);
 }
}
'''.replace('SETTER', setter).replace('SLIDE', slide))
        for signature, call in (
            ('public void onTransitionAnimationStart(', 'setTriangleBackdropTransition(true);'),
            ('public void onTransitionAnimationEnd(', 'setTriangleBackdropTransition(false);'),
        ):
            self.assertIn(call, method(source, signature))
        overlay = method(source, 'protected void drawWallpaperOverlay(')
        self.assertIn('!triangleBackdropTransition && !ChatActivity.this.paused', overlay)


if __name__ == '__main__':
    unittest.main()
