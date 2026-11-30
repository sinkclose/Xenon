import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ViewerWallpaperLifecycleTest(unittest.TestCase):
    def test_hide_and_owner_change_release_the_correct_chat(self):
        source = (ROOT / 'org/telegram/ui/PhotoViewer.java').read_text(encoding='utf-8')
        setter = method(source, 'private void setChatWallpaperPaused(')
        run_java(self, 'ViewerWallpaperHarness', r'''
public class ViewerWallpaperHarness {
 static class ChatActivity {boolean held;int changes;void setPhotoViewerBackdropVisible(boolean b){held=b;changes++;}}
 Object parentFragment;boolean isInline;ChatActivity wallpaperPausedChat;
 SETTER
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  ViewerWallpaperHarness v=new ViewerWallpaperHarness();ChatActivity a=new ChatActivity(),b=new ChatActivity();
  v.parentFragment=a;v.setChatWallpaperPaused(true);check(a.held);
  v.setChatWallpaperPaused(true);check(a.changes==1);
  v.parentFragment=b;v.setChatWallpaperPaused(true);check(!a.held && b.held);
  v.parentFragment=null;v.setChatWallpaperPaused(false);check(!b.held && v.wallpaperPausedChat==null);
  v.parentFragment=a;v.isInline=true;v.setChatWallpaperPaused(true);check(!a.held);
  v.isInline=false;v.setChatWallpaperPaused(true);check(a.held);
  v.isInline=true;v.setChatWallpaperPaused(false);check(!a.held);
 }
}
'''.replace('SETTER', setter))
        self.assertIn('setChatWallpaperPaused(true);', method(source, 'private void onShowView('))
        self.assertIn('setChatWallpaperPaused(false);', method(source, 'private void onHideView('))


if __name__ == '__main__':
    unittest.main()
