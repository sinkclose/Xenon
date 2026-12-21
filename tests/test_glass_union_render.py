"""Compare navigation glass with the full union using skia-python and NumPy."""
import unittest

from test_glass_blur import ROOT

try:
    import numpy as np
    import skia
except ImportError:
    skia = None

RAW = ROOT.parent / "res/raw"


def shader(slots):
    src = (RAW / "liquid_glass_input_union.agsl").read_text(encoding="utf-8")
    press = (RAW / "glasmio_press.agsl").read_text(encoding="utf-8")
    return (src.replace("// PRESS_TRANSFER", press.split("uniform float2 pressCenter;")[0])
            .replace("// ROUNDED_FIELD", (RAW / "liquid_rounded_field.agsl").read_text(encoding="utf-8"))
            .replace("// BLUR_PLANE", (RAW / "liquid_glass_blur27.agsl").read_text(encoding="utf-8"))
            .replace("const int SHAPE_COUNT = 8;", f"const int SHAPE_COUNT = {slots};"))


def padded(values, count=32):
    return list(values) + [0.] * (count - len(values))


def render(effect, width, left, right, scale_a, scale_b, opacity, ios=1):
    # Fixed eight-slot uniform layout shared with LiquidGlassInputGroup.
    h = 160
    bounds = [left, 80, 40*scale_a, 40, right, 77, 70*scale_b, 38]
    data = np.array(
        [width, h] + padded(bounds) + padded([scale_a, 1, scale_b, 1], 16)
        + padded([15, 1.3, 1, 1, 17, 1.2, 1, 1]) + padded([40]*4 + [35]*4)
        + padded([.1, .07, .07, .12, .02, .08, .08, .1]) + padded(opacity, 8) + [20]*64
        + [0, ios, .75, 1, 0, 1, 2, 1, 60, 42, 12, 1, 1.3, .15, 1, 1, 1, 1, 1]
        + [0, 0, 0, 10/255, 30] + padded([left, 80, 20, 1, right, 77, 18, 1])
        + [1, 0, 1, -1, 0], dtype=np.float32)
    img = skia.GradientShader.MakeLinear([(0, 0), (width, h)], [0xff223344, 0xffefbb88, 0xff4488ff])
    child = skia.RuntimeEffectChildPtr(img)
    result = effect.makeShader(skia.Data.MakeWithCopy(data.tobytes()), skia.SpanRuntimeEffectChildPtr(child, 1))
    # Sample horizontal strips through the outer shadow, corners, rim and center.
    surface = skia.Surface(width, 16)
    canvas = surface.getCanvas()
    canvas.clear(0)
    for i, y in enumerate((16, 38, 48, 80)):
        canvas.save()
        canvas.clipRect(skia.Rect.MakeXYWH(0, i*4, width, 4))
        canvas.translate(0, i*4 - y)
        canvas.drawPaint(skia.Paint(Shader=result))
        canvas.restore()
    return surface.makeImageSnapshot().toarray(
        colorType=skia.ColorType.kRGBA_8888_ColorType,
        alphaType=skia.AlphaType.kPremul_AlphaType).astype(int)


@unittest.skipIf(skia is None, "Install skia-python and numpy for the renderer tests")
class GlassUnionRenderTest(unittest.TestCase):
    def test_shader_variants(self):
        for slots in range(1, 9):
            with self.subTest(slots=slots):
                self.assertIsNotNone(skia.RuntimeEffect.MakeForShader(shader(slots)))

    def test_two_controls_match_full_union(self):
        fast = skia.RuntimeEffect.MakeForShader(shader(2))
        # All six unused slots have zero opacity. The eight-slot shader
        # therefore evaluates the same pair without the distance shortcut.
        full = skia.RuntimeEffect.MakeForShader(shader(8))
        for case in (
            (880, 120, 740, 1, 1, [1, 1]),
            (880, 123, 740, 1.12, 1.25, [.5, 1]),
            (880, 740, 123, 1.35, 1.01, [1, .43]),
            (880, 120, 740, 1, 1, [1, 0]),
            (880, 120, 740, 1, 1, [0, 1]),
            (320, 87, 201, 1.17, 1, [.65, .71]),
            (300, 100, 152, 1, 1, [1, 1]),
            (880, 120, 740, 1.1, 1.1, [1, 1], 0),
        ):
            with self.subTest(case=case):
                expected = render(full, *case)
                self.assertGreater(expected[:, :, 3].max(), 100)
                self.assertLessEqual(np.abs(render(fast, *case) - expected).max(), 1)
