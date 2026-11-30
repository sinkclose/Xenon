import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java

class ProfileShaderWarmupTest(unittest.TestCase):
    def test_partial_warmup_and_recreated_render_node(self):
        source = (ROOT / 'org/telegram/ui/Components/ProfileBackdrop.java').read_text()
        body = method(source, 'private void applyProgressive(').replace('org.telegram.ui.Components.blur3.GlassShaderCache', 'Cache')
        harness = r'''
public class ProfileWarmupHarness {
 static void check(boolean value) { if (!value) throw new AssertionError(); }
 static class RuntimeShader { void setFloatUniform(String name, float... values) {} }
 static class Cache {
  static int available;
  static RuntimeShader acquireProfileBlur(Runnable ready) {
   return available-- > 0 ? new RuntimeShader() : null;
  }
 }
 static class RenderEffect {
  static Object createRuntimeShaderEffect(Object shader, String name) { return shader; }
  static Object createChainEffect(Object a, Object b) { return a; }
 }
 static class Node { int updates; void setRenderEffect(Object effect) { updates++; } }
 static class Backdrop {
  boolean progressiveEffectApplied;
  int effectWidth, effectHeight;
  float effectStart, effectMinimum, effectMaximum;
  RuntimeShader horizontal, vertical;
  Runnable shaderReady = () -> {};
  Node node = new Node();
  BODY
 }
 public static void main(String[] args) {
  Backdrop b = new Backdrop();
  b.applyProgressive(200,400,20,0,10);
  check(!b.progressiveEffectApplied && b.node.updates == 0);
  Cache.available = 1;
  b.applyProgressive(200,400,20,0,10);
  check(b.horizontal != null && b.vertical == null && b.node.updates == 0);
  Cache.available = 1;
  b.applyProgressive(200,400,20,0,10);
  check(b.horizontal != b.vertical && b.progressiveEffectApplied && b.node.updates == 1);
  b.applyProgressive(200,400,20,0,10);
  check(b.node.updates == 1);
  b.node = new Node(); b.progressiveEffectApplied = false;
  b.applyProgressive(200,400,20,0,10);
  check(b.node.updates == 1);
 }
}
'''.replace('BODY', body)
        run_java(self, 'ProfileWarmupHarness', harness)

if __name__ == '__main__': unittest.main()
