import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ViewerDeferredUiTest(unittest.TestCase):
    def test_hidden_icons_load_latest_resource_once_and_do_not_replace_drawables(self):
        source = (ROOT / 'org/telegram/ui/ActionBar/ActionBarMenuSubItem.java').read_text(encoding='utf-8')
        signatures = ['public void setDeferIconLoading(', 'private void loadPendingIcon(',
                      'public void setIcon(int ', 'public void setIcon(Drawable ',
                      'public void setAnimatedIcon(']
        methods = '\n'.join(method(source, signature) for signature in signatures)
        run_java(self, 'DeferredIconHarness', r'''
public class DeferredIconHarness {
 static class Drawable {}
 static class Image {
  int resource,loads,animation; Drawable drawable;
  void setImageResource(int id){resource=id;loads++;drawable=null;}
  void setImageDrawable(Drawable d){drawable=d;resource=0;}
  void setAnimation(int id,int w,int h){animation=id;}
 }
 Image imageView=new Image(); boolean deferIconLoading,attached;
 int iconResId,pendingIconResId;
 boolean isAttachedToWindow(){return attached;}
 METHODS
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  DeferredIconHarness v=new DeferredIconHarness();
  v.setIcon(1);check(v.imageView.resource==1 && v.imageView.loads==1);
  v.setDeferIconLoading(true);v.setIcon(2);v.setIcon(3);
  check(v.imageView.loads==1 && v.iconResId==3);
  v.attached=true;v.loadPendingIcon();v.loadPendingIcon();
  check(v.imageView.loads==2 && v.imageView.resource==3);
  v.setIcon(4);check(v.imageView.resource==4 && v.imageView.loads==3);
  v.attached=false;v.setIcon(5);Drawable d=new Drawable();v.setIcon(d);
  v.loadPendingIcon();check(v.imageView.drawable==d && v.imageView.loads==3);
  v.setIcon(6);v.setAnimatedIcon(7);v.loadPendingIcon();
  check(v.imageView.animation==7 && v.imageView.loads==3);
  v.setIcon(8);v.setIcon(0);v.loadPendingIcon();check(v.imageView.resource==0);
  v.setIcon(9);v.setDeferIconLoading(false);check(v.imageView.resource==9);
 }
}
'''.replace('METHODS', methods))
        self.assertIn('loadPendingIcon();', method(source, 'protected void onAttachedToWindow('))

    def test_viewer_creates_cover_editor_only_for_cover_mode_and_keeps_stacking(self):
        source = (ROOT / 'org/telegram/ui/PhotoViewer.java').read_text(encoding='utf-8')
        parent = method(source, 'public void setParentActivity(Activity inActivity,')
        self.assertNotIn('new PhotoViewerCoverEditor', parent)
        self.assertLess(parent.index('coverEditor = null;'), parent.index('containerView = new FrameLayoutDrawer'))
        lazy = method(source, 'private void ensureCoverEditor(')
        self.assertIn('if (coverEditor != null)', lazy)
        self.assertIn('containerView.indexOfChild(muteButton)', lazy)
        self.assertIn('coverEditor.setOnGalleryImage(', lazy)
        self.assertEqual(source.count('new PhotoViewerCoverEditor('), 1)
        self.assertEqual(source.count('ensureCoverEditor();'), 1)
        self.assertIn('} else if (mode == EDIT_MODE_COVER) {\n            ensureCoverEditor();', source)


if __name__ == '__main__':
    unittest.main()
