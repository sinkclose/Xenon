import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java
class OtherActivitiesFadeCaptureTest(unittest.TestCase):
 def test_simple_header_idle_reuse_and_live_changes(self):
  self.check_controller('SimpleActivityHeadersController.java')
 def test_actionbar_header_idle_reuse_and_live_changes(self):
  self.check_controller('ActivityHeadersController.java')
 def check_controller(self, filename):
  s=(ROOT/('org/telegram/ui/Components/'+filename)).read_text(encoding='utf-8')
  body='\n'.join(method(s,m) for m in ('private void updateButtonBackdrop(', 'private long buttonCaptureState(')).replace('android.graphics.Canvas','Canvas')
  harness=r'''
public class HeaderCaptureHarness {
 static class Canvas { void drawColor(int c){} void translate(int x,int y){} }
 static class Source {
  int records,ends;
  Canvas beginRecording(int w,int h){records++;return new Canvas();}
  void endRecording(){ends++;}
 }
 static class View {
  int w=100,h=200,x,y,sx,sy; float tx,ty,scaleX=1,scaleY=1,alpha=1;boolean dirty;
  int getWidth(){return w;} int getHeight(){return h;} int getLeft(){return x;} int getTop(){return y;}
  int getScrollX(){return sx;} int getScrollY(){return sy;}
  float getTranslationX(){return tx;} float getTranslationY(){return ty;}
  float getScaleX(){return scaleX;} float getScaleY(){return scaleY;} float getAlpha(){return alpha;}
  boolean isDirty(){return dirty;} Object getParent(){return this;} void getLocationInWindow(int[] xy){}
 }
 static class Header {
  View host=new View(), scrolling=new View(), overlay=host; Source buttonSource=new Source();
  int[] scrollLocation=new int[2],overlayLocation=new int[2];
  static class Capture {Header h; void capture(Canvas c,View v){h.captureScrolling(c);} }
  Capture capture=new Capture();
  Header(){capture.h=this;}
  boolean buttonBackdropRecorded; long buttonBackdropState;
  boolean fail;
  void captureScrolling(Canvas c){if(fail)throw new IllegalStateException();}
  BODY
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Header h=new Header();
  for(int i=0;i<100;i++)h.updateButtonBackdrop(1);
  check(h.buttonSource.records==1);
  h.scrolling.dirty=true;h.updateButtonBackdrop(1);check(h.buttonSource.records==2);
  h.scrolling.dirty=false;h.scrolling.sy=1;h.updateButtonBackdrop(1);check(h.buttonSource.records==3);
  h.scrolling.tx=10;h.updateButtonBackdrop(1);check(h.buttonSource.records==4);
  h.updateButtonBackdrop(2);check(h.buttonSource.records==5);
  h.host.w=120;h.updateButtonBackdrop(2);check(h.buttonSource.records==6);
  h.fail=true;h.scrolling.dirty=true;
  try{h.updateButtonBackdrop(2);throw new AssertionError();}catch(IllegalStateException expected){}
  check(h.buttonSource.ends==h.buttonSource.records);
 }
}
'''.replace('BODY',body)
  run_java(self,'HeaderCaptureHarness',harness)
if __name__=='__main__':unittest.main()
