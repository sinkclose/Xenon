import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatTransitionWallpaperTest(unittest.TestCase):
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
