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

    def test_centered_kernel_and_unit_variance(self):
        source = (ROOT.parent / 'res/raw/liquid_glass_blur27.agsl').read_text()
        pair = method(source, 'half4 fillPair(')
        self.assertIn('sampleBackdrop(p + delta) + sampleBackdrop(p - delta)', pair)
        kernel = method(source, 'half4 localGlassFill(')
        points = re.findall(r'axis \* (-?[\d.]+) ([+-]) normalAxis \* ([\d.]+)', kernel)
        self.assertEqual(len(points), 10)
        self.assertIn('1.0 / 20.0', kernel)
        xy = [(float(x), float(sign + y)) for x, sign, y in points]
        for axis in zip(*xy):
            self.assertAlmostEqual(sum(v*v for v in axis) / len(xy), 1, delta=.002)
        self.assertAlmostEqual(sum(x*y for x, y in xy) / len(xy), 0, delta=.002)
        mean_squared_radius = sum(float(x)**2 + float(y)**2 for x, _, y in points) / len(points)
        self.assertAlmostEqual(mean_squared_radius / 2, 1, places=5)
