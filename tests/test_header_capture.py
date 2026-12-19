"""Exercise the production header geometry without starting an Android build."""
import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class HeaderCaptureTest(unittest.TestCase):
    def test_kernel_padding_and_progressive_profile(self):
        node = (ROOT / 'org/telegram/utils/glass/source/GlassSourceRenderNode.java').read_text()
        controller = (ROOT / 'org/telegram/ui/Components/ProgressiveFadeBlurController.java').read_text()
        run_java(self, 'HeaderGeometry', """
public class HeaderGeometry {
    static class AndroidUtilities { static int dp(int value) { return value * 3; } }
    static int fadeZoneTop = 470, progressiveBlurZoneTop = -1, ios27Bottom = 340;
    static boolean ios27Dimming;
    HEIGHT
    PROFILE
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        HeaderGeometry h = new HeaderGeometry();
        for (int p : new int[]{1, 2, 3, 5}) {
            for (int edge = 1; edge <= 2780; edge++) {
                int height = headerCaptureHeight(2780, edge, 9.5f, p);
                check(height <= 2780 && height >= Math.min(2780, edge + 29 + 2*p));
                check(height == 2780 || height % (32*p) == 0);
            }
            int crop = headerCaptureHeight(2780, fadeZoneTop, 9, p);
            check(crop < 700);
            for (boolean dim : new boolean[]{true, false}) {
                ios27Dimming = dim;
                check(Math.abs(h.progressiveTopFraction(crop)*crop
                        - h.progressiveTopFraction(2780)*2780) < .001f);
            }
        }
        check(headerCaptureHeight(2780, 0, 10, 2) == 2780);
    }
}
""".replace('HEIGHT', method(node, 'public static int headerCaptureHeight('))
    .replace('PROFILE', method(controller, 'private float progressiveTopFraction(')))

    def test_menu_replaces_rounded_lens_with_union_field(self):
        shader = (ROOT.parent / 'res/raw/ios27_liquid_glass.agsl').read_text()
        cache = (ROOT / 'org/telegram/ui/Components/blur3/GlassShaderCache.java').read_text()
        target, replacement = re.search(r'\.replace\("([^"]+// MENU_DISTANCE)",\s*"([^"]+)"', cache).groups()
        self.assertEqual(shader.count(target), 1)
        menu = shader.replace(target, replacement)
        self.assertIn('return liquidFieldGradient(coord);', method(menu, 'float3 glassField('))
        self.assertNotIn('roundedLensField(', method(menu, 'float3 glassField('))
