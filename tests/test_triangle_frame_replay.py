import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class TriangleFrameReplayTest(unittest.TestCase):
    def test_wallpaper_and_blur_captures_share_frame(self):
        source = (ROOT / 'zxc/iconic/xenon/triangles/TriangleWallpaperRenderer.java').read_text(encoding='utf-8')
        body = method(source, 'private void drawParticlesCached(')
        run_java(self, 'TriangleFrameReplayHarness', r'''
public class TriangleFrameReplayHarness {
 static class Build {static class VERSION {static int SDK_INT=29;}}
 static class Canvas {
  boolean hardware=true;int replays;
  boolean isHardwareAccelerated(){return hardware;}
  void drawRenderNode(RenderNode node){replays++;}
 }
 static class RenderNode {
  boolean valid;int recordings;
  RenderNode(String name){}
  boolean hasDisplayList(){return valid;}
  void setPosition(int a,int b,int c,int d){}
  Canvas beginRecording(int w,int h){recordings++;return new Canvas();}
  void endRecording(){valid=true;}
 }
 RenderNode particleNode;boolean particleNodeDirty=true;int draws;
 void drawParticles(Canvas canvas,int w,int h,float density){draws++;}
 BODY
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  TriangleFrameReplayHarness renderer=new TriangleFrameReplayHarness();Canvas canvas=new Canvas();
  for(int frame=0;frame<120;frame++){
   renderer.particleNodeDirty=true;
   for(int consumer=0;consumer<4;consumer++)renderer.drawParticlesCached(canvas,1264,2780,3);
  }
  check(renderer.draws==120 && canvas.replays==480);
  renderer.particleNode.valid=false;renderer.drawParticlesCached(canvas,1264,2780,3);
  check(renderer.draws==121);
  canvas.hardware=false;renderer.drawParticlesCached(canvas,1264,2780,3);
  check(renderer.draws==122);
  canvas.hardware=true;Build.VERSION.SDK_INT=28;
  renderer.drawParticlesCached(canvas,1264,2780,3);check(renderer.draws==123);
 }
}
'''.replace('BODY', body))
        # Both simulation and palette changes invalidate the replay.
        self.assertIn('particleNodeDirty = true;', method(source, 'private void advance('))
        draw = method(source, 'private void draw(Canvas canvas, View host, Drawable wallpaper, int fallbackColor, int w, int h, boolean active, boolean snapshot)')
        self.assertEqual(draw.count('particleNodeDirty = true;'), 2)


if __name__ == '__main__':
    unittest.main()
