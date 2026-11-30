import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java
class ProfileBlurInputCacheTest(unittest.TestCase):
 def test_photo_geometry_and_generation_invalidate_cached_input(self):
  s=(ROOT/'org/telegram/ui/Components/ProfileBackdrop.java').read_text()
  body=method(s,'private void recordHardwareImage(')
  harness=r'''
public class BackdropCacheHarness {
 static class Bitmap { int generation; int getGenerationId(){return generation;} }
 static class RectF {
  float bottom;
  void set(RectF r){bottom=r.bottom;}
  public boolean equals(Object r){return r instanceof RectF && bottom==((RectF)r).bottom;}
 }
 static class Canvas { void scale(float x,float y){} }
 static class Node {
  boolean valid; int recordings;
  boolean hasDisplayList(){return valid;}
  void setPosition(int a,int b,int c,int d){}
  Canvas beginRecording(){recordings++;return new Canvas();}
  void endRecording(){valid=true;}
 }
 static class Backdrop {
  Node node=new Node(); Bitmap recordedImage;
  int recordedGeneration,recordedWidth,recordedHeight;
  float recordedScale,recordedBottom,recordedPhotoHeight,photoHeight;
  RectF recordedPhotoBounds=new RectF(),backgroundPhotoBounds=new RectF();
  void drawImage(Canvas c,Bitmap b,int w,int h,float bottom){}
  BODY
  void draw(Bitmap b){recordHardwareImage(b,100,200,100,2,50,100);}
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Backdrop d=new Backdrop(); Bitmap b=new Bitmap();
  for(int i=0;i<100;i++)d.draw(b);
  check(d.node.recordings==1);
  b.generation++;d.draw(b);check(d.node.recordings==2);
  d.backgroundPhotoBounds.bottom=10;d.draw(b);check(d.node.recordings==3);
  d.photoHeight=50;d.draw(b);check(d.node.recordings==4);
  d.recordHardwareImage(b,100,300,100,2,50,150);check(d.node.recordings==5);
  d.recordHardwareImage(b,100,300,100,3,34,100);check(d.node.recordings==6);
  d.node.valid=false;d.recordHardwareImage(b,100,300,100,3,34,100);check(d.node.recordings==7);
  d.recordHardwareImage(new Bitmap(),100,300,100,3,34,100);check(d.node.recordings==8);
 }
}
'''.replace('BODY',body)
  run_java(self,'BackdropCacheHarness',harness)
if __name__=='__main__':unittest.main()
