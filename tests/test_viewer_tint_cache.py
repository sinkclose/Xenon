import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java
class ViewerTintCacheTest(unittest.TestCase):
 def test_reuses_tints_and_bounds_animated_matrices(self):
  s=(ROOT/'org/telegram/ui/PhotoViewer.java').read_text(encoding='utf-8')
  body=method(s,'private RenderNode getRenderNodeColorMatrix(')
  harness=r'''
import java.util.*;
public class TintCacheHarness {
 static class ColorMatrix { int key; ColorMatrix(int k){key=k;} }
 static class ColorMatrixColorFilter { ColorMatrixColorFilter(ColorMatrix c){} }
 static class RenderEffect { static Object createColorFilterEffect(Object f){return f;} }
 static class Canvas { void drawRenderNode(RenderNode n){} }
 static class RenderNode {
  static int creations; int w,h; boolean valid;
  RenderNode(String name){creations++;}
  void setRenderEffect(Object e){} boolean hasDisplayList(){return valid;}
  boolean setPosition(int a,int b,int x,int y){boolean changed=w!=x||h!=y;w=x;h=y;return changed;}
  int getWidth(){return w;} int getHeight(){return h;}
  Canvas beginRecording(){return new Canvas();} void endRecording(){valid=true;}
 }
 static class Hash {
  long key; void start(){key=0;} void add(ColorMatrix c){key=c.key*2L;} void add(boolean b){key+=b?1:0;} long get(){return key;}
 }
 static class Viewer {
  Hash renderNodeHashBuilder=new Hash();
  Map<Long,RenderNode> matrixRenderNodes=new HashMap<>();
  RenderNode source=new RenderNode("source");
  RenderNode getRenderNodeBlurred(boolean glass){source.w=100;source.h=200;return source;}
  BODY
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Viewer v=new Viewer();ColorMatrix m=new ColorMatrix(1);
  RenderNode first=v.getRenderNodeColorMatrix(m,false);
  for(int i=0;i<100;i++)check(v.getRenderNodeColorMatrix(m,false)==first);
  check(RenderNode.creations==2);
  check(v.getRenderNodeColorMatrix(m,true)!=first);
  for(int i=0;i<100;i++){v.getRenderNodeColorMatrix(new ColorMatrix(i),false);check(v.matrixRenderNodes.size()<=8);}
 }
}
'''.replace('BODY',body)
  run_java(self,'TintCacheHarness',harness)
if __name__=='__main__':unittest.main()
