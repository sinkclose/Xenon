"""Compile the assembled glass programs, including the two Android press paths."""
import re
import tempfile
import unittest
from pathlib import Path

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java
from test_glass_union_render import RAW, skia


TELEGRAM = ROOT / "org/telegram"
COMPONENTS = TELEGRAM / "ui/Components"


def assemble(test, directory):
    cache = (COMPONENTS / "blur3/GlassShaderCache.java").read_text()
    group = (COMPONENTS / "blur3/drawable/LiquidGlassInputGroup.java").read_text()
    node = (TELEGRAM / "utils/glass/source/GlassSourceRenderNode.java").read_text()
    fade = (TELEGRAM / "utils/glass/fade/GlassFadeBlurredDrawable.java").read_text()
    tabs = (COMPONENTS / "NativeTabLens.java").read_text()
    pools = re.findall(r"Pool<RuntimeShader> (\w+) = shaderPool\((.*?), \d+\);", cache, re.S)
    helpers = "\n".join(method(cache, sig) for sig in (
        "private static String ios27Source(", "private static String withRimMask(",
        "public static String withIos27Optics(", "public static String withIos27PressTransfer(",
        "private static String withRoundedField(", "private static String menuSource("))
    # Use the actual Java factories, including the replacements for menu fields and press feedback.
    code = """
import java.nio.file.*;
import java.util.function.Supplier;
public class GlassShaderCache {
    static class Build { static class VERSION { static int SDK_INT = 36; } }
    static String read(String name) {
        try { return Files.readString(Path.of("RAW_DIR", name + ".agsl")); }
        catch (Exception e) { throw new RuntimeException(e); }
    }
    static void emit(String name, Supplier<String> source) throws Exception {
        Files.writeString(Path.of("OUTPUT_DIR", name), source.get());
    }
    HELPERS
    public static void main(String[] args) throws Exception {
        POOLS
        Build.VERSION.SDK_INT = 33;
        emit("ios27Local_pre36", LOCAL_SOURCE);
        emit("press", () -> read("glasmio_press_mask"));
        emit("arrow", () -> read("liquid_glass_arrow_shader"));
        emit("ios27_pre36", () -> ios27Source(true));
        emit("tabs", () -> SOURCE);
        emit("fade", () -> AGSL_SOURCE);
        for (int n=1; n<=8; n++) {
            int slots=n;
            emit("union" + n, () -> shaderSource(slots));
        }
        for (int n=3; n<=25; n+=2) {
            int taps=n;
            emit("progressive" + n, () -> buildProgressiveBlurShader(taps));
        }
    }
}
"""
    factories = "\n".join(f'emit("{name}", {expr});' for name, expr in pools)
    code = code.replace("POOLS", factories).replace("LOCAL_SOURCE", dict(pools)["ios27Local"])
    code = code.replace("HELPERS", "\n".join((
        helpers.replace("withRimMask(int resource)", "withRimMask(String resource)"),
        method(group, "private static String shaderSource("),
        method(node, "private static String buildProgressiveBlurShader("),
        tabs[tabs.index("private static final String SOURCE"):tabs.rindex("}")],
        fade[fade.index("private static final String AGSL_SOURCE"):fade.index("private final RenderNode contentNode", fade.index("AGSL_SOURCE"))])))
    code = re.sub(r'emit\(("[^"]+"), R\.raw\.(\w+)\);', r'emit(\1, () -> read("\2"));', code)
    code = re.sub(r"R\.raw\.(\w+)", r'"\1"', code.replace("AndroidUtilities.readRes", "read"))
    run_java(test, "GlassShaderCache", code.replace("RAW_DIR", RAW.as_posix()).replace("OUTPUT_DIR", directory))


@unittest.skipIf(skia is None, "Install skia-python and numpy for the renderer tests")
class GlassShaderVariantsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with tempfile.TemporaryDirectory() as directory:
            assemble(cls(), directory)
            cls.programs = {p.name: p.read_text() for p in Path(directory).iterdir()}

    def test_programs(self):
        self.assertTrue({"standard", "advanced", "ios27", "ios27Menu", "ios26Menu", "menuPortal",
                         "menuHighlight26", "flatRim", "highlight", "profileBlur"} <= self.programs.keys())
        for name, source in self.programs.items():
            with self.subTest(program=name):
                self.assertIsNotNone(skia.RuntimeEffect.MakeForShader(source))
        self.assertIsNotNone(skia.RuntimeEffect.MakeForBlender((RAW / "glasmio_press_blender.agsl").read_text()))

    def test_local_fill_matches_full_shader_including_press(self):
        image = skia.GradientShader.MakeLinear([(4, 3), (88, 38)], [0xff1144cc, 0x7788ff12, 0xffdd5511])

        def frame(program, dark, sigma):
            effect = skia.RuntimeEffect.MakeForShader(self.programs[program])
            builder = skia.RuntimeShaderBuilder(effect)
            builder.setChild("img", image)
            values = dict(resolution=[103, 61], size=[80.5, 46], center=[50.25, 30], radius=[6, 23, 21, 10],
                          localBlurSigma=sigma, blurFillWeight=min(1., sigma / 5), blurMix=-1., pixelScale=1.25,
                          lensParams=[-23, 11, 20, 20], lightAngle=.47, lightFalloff=.9, lightIntensity=.3,
                          darkMode=dark, glassTint=[.06, .03, .04, .12])
            if program.endswith("_pre36"):
                values.update(pressBounds=[10, 7, 90, 53], pressCenter=[24, 31], pressRadius=[15, 15],
                              pressOpacity=[.63, .19], pressDodgeGain=.8)
            for key, value in values.items():
                builder.setUniform(key, value)
            info = skia.ImageInfo.Make(103, 61, skia.ColorType.kRGBA_F32_ColorType, skia.AlphaType.kPremul_AlphaType)
            surface = skia.Surface.MakeRaster(info)
            surface.getCanvas().drawPaint(skia.Paint(Shader=builder.makeShader()))
            return surface.makeImageSnapshot().toarray(colorType=info.colorType(), alphaType=info.alphaType())

        for api in ("", "_pre36"):
            for dark, sigma in ((0., 2.), (1., 8.5)):
                expected = frame("ios27" + api, dark, sigma)
                self.assertGreater(expected[:, :, 3].max(), .5)
                self.assertEqual(frame("ios27Local" + api, dark, sigma).tobytes(), expected.tobytes())

    def test_popup_margins_preserve_both_lobes_and_portal_origin(self):
        image = skia.GradientShader.MakeLinear([(0, 0), (144, 88)], [0xff092734, 0xffee3344])
        for name, preserve in (("ios27Menu", 0.), ("menuPortal", 0.), ("menuPortal", 1.)):
            with self.subTest(program=name, preserve=preserve):
                b = skia.RuntimeShaderBuilder(skia.RuntimeEffect.MakeForShader(self.programs[name]))
                b.setChild("smoothedField", image)
                b.setUniform("center", [84, 44])
                b.setUniform("halfSize", [27, 18])
                b.setUniform("menuRadii", [20, 18])
                b.setUniform("smoothing", .5)
                b.setUniform("secondaryEnabled", 1.)
                b.setUniform("secondaryCenter", [44, 37])
                b.setUniform("secondaryHalfSize", [14, 14])
                b.setUniform("secondaryRadii", [14, 14])
                if name == "menuPortal":
                    b.setChild("content", image)
                    b.setUniform("drawingBounds", [0, 0, 144, 88])
                    b.setUniform("contentOrigin", [11, 7])
                    b.setUniform("preserveCoverage", preserve)
                    b.setUniform("height", 15.)
                    b.setUniform("amount", 10.)
                else:
                    b.setChild("img", image)
                    b.setUniform("resolution", [144, 88])
                    b.setUniform("size", [54, 36])
                    b.setUniform("pixelScale", 2.)
                    b.setUniform("lensParams", [-18, 9, 32, 32])
                    b.setUniform("lightIntensity", .5)
                    b.setUniform("lightFalloff", 1.)
                frames = []
                for bounds in ([0, 0, 144, 88], [13, 6, 128, 79]):
                    b.setUniform("fieldBounds", bounds)
                    surface = skia.Surface(144, 88)
                    surface.getCanvas().drawPaint(skia.Paint(Shader=b.makeShader()))
                    frames.append(surface.makeImageSnapshot().toarray())
                self.assertGreater(frames[0][37, 44, 3], 100)
                self.assertEqual(frames[0].tobytes(), frames[1].tobytes())

    def test_ios27_uses_lens_params_not_legacy_refraction(self):
        image = skia.GradientShader.MakeLinear([(0, 0), (112, 64)], [0xff092734, 0x40ff8844, 0xff4477dd])

        def render(builder):
            surface = skia.Surface(112, 64)
            surface.getCanvas().drawPaint(skia.Paint(Shader=builder.makeShader()))
            return surface.makeImageSnapshot().toarray()

        for name in ("ios27", "ios27_pre36", "ios27Menu"):
            with self.subTest(program=name):
                b = skia.RuntimeShaderBuilder(skia.RuntimeEffect.MakeForShader(self.programs[name]))
                b.setChild("img", image)
                b.setUniform("resolution", [112., 64.])
                b.setUniform("size", [96., 48.])
                b.setUniform("center", [56., 32.])
                b.setUniform("pixelScale", 1.)
                b.setUniform("lensParams", [-24., 12., 16., 16.])
                b.setUniform("chromaticAberration", .75)
                if name == "ios27Menu":
                    b.setUniform("fieldBounds", [0., 0., 112., 64.])
                    b.setChild("smoothedField", image)
                    b.setUniform("halfSize", [48., 24.])
                    b.setUniform("menuRadii", [13., 17.])
                else:
                    b.setUniform("radius", [24., 8., 15., 22.])
                actual = render(b)
                self.assertGreater(actual[:, :, 3].max(), 100)
                b.setUniform("refractionHeight", 30.)
                b.setUniform("refractionAmount", 21.)
                if name == "ios27Menu":
                    b.setUniform("radius", [13.] * 4)
                self.assertTrue((actual == render(b)).all())
