import re
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class LocalGlassFillTest(unittest.TestCase):
    def test_auto_blur_routes(self):
        path = ROOT / 'org/telegram/ui/Components/blur3'
        source = (path / 'GlassShaderCache.java').read_text()
        scale = (path / 'DownscaleScrollableNoiseSuppressor.java').read_text()
        run_java(self, 'LocalBlur', """
public class LocalBlur {
    static class NekoConfig {
        static int ios27GlassAlpha, ios27GlassBlur;
        static float ios27GlassDispersion;
        static float getIos27GlassBlurRadiusDp(){return ios27GlassBlur * 2.9f;}
    }
    static class AndroidUtilities { static float dpf2(float v){return v*3;} }
    static class DownscaleScrollableNoiseSuppressor {
        static float BLUR_SIGMA_SCALE=.57735f;
        CONVERT
    }
    SELECT
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args) {
        for(int i=0;i<=40;i++) {
            NekoConfig.ios27GlassBlur=i;
            check((localBlurSigma()>0)==(i>0 && i<=5));
        }
        NekoConfig.ios27GlassBlur=5;
        check(Math.abs(localBlurSigma()-25.613f)<.01f);
        NekoConfig.ios27GlassAlpha=1;
        check(localBlurSigma()==0);
        NekoConfig.ios27GlassAlpha=0;
        NekoConfig.ios27GlassDispersion=.1f;
        check(localBlurSigma()==0);
    }
}
""".replace('SELECT', method(source, 'public static float localBlurSigma(')
            .replace('zxc.iconic.xenon.', ''))
    .replace('CONVERT', method(scale, 'public static float convertRadiusToSigma(')))

    def test_local_fill_padding_covers_both_rays(self):
        material = (ROOT / 'org/telegram/ui/Components/blur3/Ios27GlassMaterial.java').read_text()
        run_java(self, 'LensBounds', """
public class LensBounds {
    PADDING
    LENS
    public static void main(String[] args) {
        float[] lens = new float[4];
        for (float density : new float[]{1f, 2.75f, 3f, 4f})
        for (int dp = 8; dp <= 320; dp++)
        for (float strength : new float[]{0f, .3f, .7f}) {
            float side = dp*density, sigma = 8.6f*density;
            renderLens(side, 2*side, density, strength, false, lens, 0);
            int pad = localFillPadding(side, density, sigma);
            if (-lens[0] > side/2 + .001f || lens[0] > 0 || lens[2]+3 > pad
                    || 2.1f*sigma+3 > pad) throw new AssertionError();
        }
    }
}
""".replace('PADDING', method(material, 'public static int localFillPadding('))
    .replace('LENS', method(material, 'public static void renderLens(')))

    def test_centered_kernel_and_unit_variance(self):
        source = (ROOT.parent / 'res/raw/liquid_glass_blur27.agsl').read_text()
        pair = method(source, 'half4 fillPair(')
        self.assertIn('sampleBackdrop(p + delta) + sampleBackdrop(p - delta)', pair)
        kernel = method(source, 'half4 localGlassFill(')
        points = re.findall(r'axis \* (-?[\d.]+) ([+-]) normalAxis \* ([\d.]+)', kernel)
        self.assertEqual(len(points), 10)
        self.assertIn('1.0 / 20.0', kernel)
        xy = [(float(x), float(sign + y)) for x, sign, y in points]
        self.assertLessEqual(max(x*x + y*y for x, y in xy), 2.1**2)
        for axis in zip(*xy):
            self.assertAlmostEqual(sum(v*v for v in axis) / len(xy), 1, delta=.002)
        self.assertAlmostEqual(sum(x*y for x, y in xy) / len(xy), 0, delta=.002)
        mean_squared_radius = sum(float(x)**2 + float(y)**2 for x, _, y in points) / len(points)
        self.assertAlmostEqual(mean_squared_radius / 2, 1, places=5)
