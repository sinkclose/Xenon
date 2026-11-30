import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ProfileHeaderListenerTest(unittest.TestCase):
    def test_detach_removes_callback_from_original_root_and_reattach_deduplicates(self):
        source = (ROOT / 'org/telegram/ui/ProfileActivity.java').read_text(encoding='utf-8')
        attach = method(source, 'private void attachHeaderGlassPreDrawListener(')
        detach = method(source, 'private void detachHeaderGlassPreDrawListener(')
        run_java(self, 'ProfileObserverHarness', r'''
import java.util.HashSet;
public class ProfileObserverHarness {
 static class ViewTreeObserver {
  boolean alive=true;int adds,removes;HashSet<Object> listeners=new HashSet<>();
  boolean isAlive(){return alive;}
  void addOnPreDrawListener(Object l){if(!alive)throw new AssertionError();listeners.add(l);adds++;}
  void removeOnPreDrawListener(Object l){if(!alive)throw new AssertionError();listeners.remove(l);removes++;}
 }
 static class View {
  ViewTreeObserver observer;
  ViewTreeObserver getViewTreeObserver(){return observer;}
 }
 View contentView=new View();ViewTreeObserver headerGlassObserver;
 final Object headerGlassPreDrawListener=new Object();
 ATTACH
 DETACH
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  ProfileObserverHarness p=new ProfileObserverHarness();
  ViewTreeObserver root=new ViewTreeObserver(),detached=new ViewTreeObserver();
  p.contentView.observer=root;p.attachHeaderGlassPreDrawListener();p.attachHeaderGlassPreDrawListener();
  check(root.adds==1 && root.listeners.size()==1);
  p.contentView.observer=detached;p.detachHeaderGlassPreDrawListener();p.detachHeaderGlassPreDrawListener();
  check(root.listeners.isEmpty() && root.removes==1 && detached.removes==0 && p.headerGlassObserver==null);
  for(int i=0;i<100;i++){p.contentView.observer=root;p.attachHeaderGlassPreDrawListener();p.detachHeaderGlassPreDrawListener();}
  check(root.listeners.isEmpty());
  p.attachHeaderGlassPreDrawListener();p.contentView.observer=detached;p.attachHeaderGlassPreDrawListener();
  check(root.listeners.isEmpty() && detached.listeners.size()==1);
  detached.alive=false;p.detachHeaderGlassPreDrawListener();check(p.headerGlassObserver==null);
 }
}
'''.replace('ATTACH', attach).replace('DETACH', detach))
        setup = method(source, 'private void setupHeaderGlass(')
        self.assertIn('public void onViewAttachedToWindow(', setup)
        self.assertIn('public void onViewDetachedFromWindow(', setup)
        self.assertIn('detachHeaderGlassPreDrawListener();', setup)
        self.assertIn('detachHeaderGlassPreDrawListener();', method(source, 'public void onFragmentDestroy('))


if __name__ == '__main__':
    unittest.main()
