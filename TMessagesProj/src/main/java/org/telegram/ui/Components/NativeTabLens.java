package org.telegram.ui.Components;

import android.graphics.*;
import zxc.iconic.xenon.NekoConfig;
import androidx.annotation.RequiresApi;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.density;

/**
 * Xenon HWUI adaptation of Glasmio NativeControlLens.kt and NativeControlLensOptics.kt
 * https://github.com/Neoruaa/Glasmio/tree/45bb3f4341f396e47d7e9d99b2049964ce5caae7
 * Apache-2.0, see assets/third_party/Glasmio-LICENSE.txt.
 * Atlas planes are local RenderNodes in host coordinates, without Compose or HDR encoding.
 */
@RequiresApi(33)
public final class NativeTabLens {
    public interface Layer { void draw(Canvas canvas); }
    private final RenderNode atlas = new RenderNode("Control lens planes");
    private final RenderNode surface = new RenderNode("Control lens background");
    private final RenderNode idle = new RenderNode("Tab resting blur");
    private RuntimeShader shader;
    private float blurDensity;
    private RenderNode restingLens;
    private float restingDensity;
    private boolean restingDark;
    private int planeWidth, planeHeight;
    private float lensWidth, lensHeight, lensDensity, lensLift, glareAngle, glareStrength;
    private boolean lensDark, solidGlare;

    // At zero lift the shader only tints the blurred plane and composites
    // the unwarped icons. Keep the same bodyColor coefficients in byte units.
    private static ColorMatrixColorFilter restingTint(boolean dark) {
        return new ColorMatrixColorFilter(dark ? new float[] {
            1.1298f, -.2361f, -.0237f, 0, -.07f * 255,
            -.0701f, .964f, -.0238f, 0, -.07f * 255,
            -.0702f, -.236f, 1.1762f, 0, -.07f * 255,
            0, 0, 0, 1, 0
        } : new float[] {
            1.1851f, -.0502f, -.005f, 0, -.2f * 255,
            -.0149f, 1.1499f, -.0051f, 0, -.2f * 255,
            -.0149f, -.05f, 1.1949f, 0, -.2f * 255,
            0, 0, 0, 1, 0
        });
    }
    private boolean failed;

    private static void record(RenderNode node, int w, int h, Layer layer) {
        node.setPosition(0, 0, w, h);
        Canvas canvas = node.beginRecording();
        try { layer.draw(canvas); } finally { node.endRecording(); }
    }

    public boolean draw(Canvas canvas, RectF bounds, Path clip, float lift,
                        Layer background, Layer foreground) {
        if (bounds.isEmpty()) return false;
        final boolean atRest = lift == 0f && NekoConfig.ios27LiquidGlass;
        int pad = (int) Math.ceil(lift == 0 ? 6 * density : 37 * density + bounds.height() * 3.2f / 19f);
        int w = (int) Math.ceil(bounds.width()) + 2 * pad;
        int h = (int) Math.ceil(bounds.height()) + 2 * pad;
        float x = bounds.centerX() - w * .5f, y = bounds.centerY() - h * .5f;
        if (atRest) {
            boolean dark = Theme.isCurrentThemeDark();
            if (restingLens == null || restingDensity != density || restingDark != dark) {
                if (restingLens == null) restingLens = new RenderNode("Resting control lens");
                restingDensity = density;
                restingDark = dark;
                restingLens.setRenderEffect(RenderEffect.createColorFilterEffect(restingTint(dark),
                        RenderEffect.createBlurEffect(2 * density, 2 * density, Shader.TileMode.CLAMP)));
            }
            record(restingLens, w, h, c -> {
                c.translate(-x, -y);
                background.draw(c);
            });
            int checkpoint = canvas.save();
            try {
                canvas.clipPath(clip);
                canvas.save();
                canvas.translate(x, y);
                canvas.drawRenderNode(restingLens);
                canvas.restore();
                foreground.draw(canvas);
            } finally {
                canvas.restoreToCount(checkpoint);
            }
            return true;
        }
        if (failed) return false;
        if (shader == null) {
            try {
                shader = new RuntimeShader(SOURCE);
            } catch (IllegalArgumentException error) {
                org.telegram.messenger.FileLog.e(error);
                failed = true;
                return false;
            }
        }
        float resting = ControlLensMotion.restingWeight(lift);
        boolean blur = resting > 0f;
        record(surface, w, h, c -> {
            c.translate(-x, -y);
            background.draw(c);
        });
        if (blur) {
            if (blurDensity != density) {
                blurDensity = density;
                idle.setRenderEffect(RenderEffect.createBlurEffect(2 * density, 2 * density, Shader.TileMode.CLAMP));
            }
            if (!idle.hasDisplayList() || idle.getWidth() != w || idle.getHeight() != h) {
                record(idle, w, h, c -> c.drawRenderNode(surface));
            }
        }
        record(atlas, w, h * (blur ? 3 : 2), c -> {
            c.drawRenderNode(surface);
            if (blur) {
                c.save();
                c.translate(0, 2 * h);
                c.drawRenderNode(idle);
                c.restore();
            }
            c.clipRect(0, h, w, 2 * h);
            c.translate(-x, h - y);
            foreground.draw(c);
        });
        updateOptics(w, h, bounds.width(), bounds.height(), lift, resting);
        int save = canvas.save();
        canvas.clipPath(clip);
        canvas.translate(x, y);
        canvas.drawRenderNode(atlas);
        canvas.restoreToCount(save);
        return true;
    }

    private void updateOptics(int w, int h, float width, float height, float lift, float resting) {
        boolean custom = NekoConfig.ios27LiquidGlass;
        float angle = custom ? (float) Math.toRadians(NekoConfig.getGlassGlareAngle()) : 0f;
        float strength = !custom ? 1f : NekoConfig.ios27GlassGlareMode == NekoConfig.GLASS_GLARE_DISABLE ? 0f : NekoConfig.getGlassGlare();
        boolean solid = custom && NekoConfig.ios27GlassGlareMode == NekoConfig.GLASS_GLARE_SOLID;
        boolean dark = Theme.isCurrentThemeDark();
        // The atlas stays live. Position only affects its recording; resting is a function of lift.
        if (planeWidth == w && planeHeight == h && lensWidth == width && lensHeight == height
                && lensDensity == density && lensLift == lift && lensDark == dark
                && glareAngle == angle && glareStrength == strength && solidGlare == solid) return;
        shader.setFloatUniform("plane", w, h);
        shader.setFloatUniform("size", width, height);
        shader.setFloatUniform("glare", angle, strength, solid ? 1f : 0f);
        shader.setFloatUniform("state", density, lift, resting, dark ? 1f : 0f);
        atlas.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"));
        planeWidth = w;
        planeHeight = h;
        lensWidth = width;
        lensHeight = height;
        lensDensity = density;
        lensLift = lift;
        lensDark = dark;
        glareAngle = angle;
        glareStrength = strength;
        solidGlare = solid;
    }

    private static final String SOURCE = """
        uniform shader content;
        uniform float2 plane;
        uniform float2 size;
        uniform float4 state;
        uniform float3 glare;
        float nativeGaussianTail(float value) {
            float x = clamp(value, -2.0, 2.0);
            float q = x * x;
            return (((0.00295448 * q - 0.03445430) * q + 0.168213) * q - 0.560546) * x + 0.5;
        }
        float nativeHighlightStrip(float depth, float height, float curvature, float aa) {
            float u = clamp(depth / max(height, 0.000001), 0.0, 1.0);
            float profile = mix(u < 1.0 ? 1.0 : 0.0, 1.0 - u, curvature);
            return profile * clamp(depth / aa + 0.5, 0.0, 1.0)
                * clamp((height - depth) / aa + 0.5, 0.0, 1.0);
        }
        float nativeHighlightAngular(float alignment, float threshold) {
            return clamp((alignment - threshold) / max(1.0 - threshold, 0.000001), 0.0, 1.0);
        }
        float nativeHighlightBias(float coverage, float bias) {
            return coverage / max(1.0 + bias * (1.0 - coverage), 0.000001);
        }
        float nativeCasdfHighlightCoverage(float signedDistance, float2 gradient,
            float height, float angle, float curvature, float normalStrength) {
            float depth = -signedDistance;
            if (depth < -5.0 || normalStrength <= 0.0) return 0.0;
            float2 normal = normalize(gradient);
            float aa = max(abs(normal.x) + abs(normal.y), 0.0001);
            float alignment = dot(normal, float2(sin(angle), -cos(angle))) * normalStrength;
            float direct = nativeHighlightStrip(depth, height, curvature, aa);
            float diffuse = nativeHighlightStrip(depth, height * 8.0, 1.0, aa);
            float spread = cos(1.3962634015954636);
            float diffuseSpread = cos(1.3962634015954636 * 0.65);
            float key = direct * nativeHighlightAngular(alignment, spread);
            float fill = direct * nativeHighlightAngular(-alignment, spread);
            float diffuseKey = diffuse * nativeHighlightAngular(alignment, diffuseSpread);
            float diffuseFill = diffuse * nativeHighlightAngular(-alignment, diffuseSpread);
            return key + fill + nativeHighlightBias(diffuseKey, 11.333333333333334)
                + nativeHighlightBias(diffuseFill, 11.333333333333334);
        }
        float nativeCasdfHighlightCoverage(float signedDistance, float2 gradient,
            float height, float angle, float curvature) {
            return nativeCasdfHighlightCoverage(signedDistance, gradient, height, angle, curvature, 1.0);
        }
        float3 field(float2 p) {
            float r = min(size.x, size.y) * .5;
            float2 span = size * .5 - r;
            float2 d = p - clamp(p, -span, span);
            return float3(length(d) - r, d / max(length(d), .00001));
        }
        float2 displacement(float3 f, float h) {
            float u = clamp(-f.x / max(h, .000001), 0., 1.);
            float aa = max(abs(f.y) + abs(f.z), .0001);
            return f.yz * (1. - sqrt(u * (2. - u))) * clamp((f.x + h) / aa + .5, 0., 1.);
        }
        float4 readPlane(float2 p, float layer) {
            return float4(content.eval(p + plane * float2(.5, .5 + layer)));
        }
        float3 bodyColor(float4 b) {
            float4 v = float4(b.rgb / max(b.a, .000001), 1.);
            if (state.w > .5) return float3(dot(v,float4(1.1298,-.2361,-.0237,-.07)),
                dot(v,float4(-.0701,.964,-.0238,-.07)),dot(v,float4(-.0702,-.236,1.1762,-.07)));
            return float3(dot(v,float4(1.1851,-.0502,-.005,-.2)),
                dot(v,float4(-.0149,1.1499,-.0051,-.2)),dot(v,float4(-.0149,-.05,1.1949,-.2)));
        }
        float4 body(float2 p) {
            float4 b = readPlane(p, 2.);
            return float4(clamp(bodyColor(b), 0., 1.) * b.a, b.a);
        }
        float4 scene(float2 p) {
            float lift = state.y, h = size.y * lift, dp = state.x;
            float3 f = field(p);
            float2 inner = p - displacement(f, .1 * h) * (.15 * h);
            float4 raw = readPlane(inner, 0.);
            float4 warped = readPlane(inner + displacement(field(inner), 36. * dp) * (9. * dp * lift), 0.);
            float4 back = mix(raw, warped, lift);
            if (state.z > 0.) back = mix(back, body(inner), state.z);
            float aa = max(abs(f.y) + abs(f.z), .0001);
            float strip = nativeHighlightStrip(2. * dp / 3. - f.x, dp, .75, aa);
            float key = glare.y * strip * (nativeHighlightAngular(f.y, -.5) + nativeHighlightAngular(-f.y, -.5)) * lift;
            float d = field(p - float2(0.,8. * dp)).x;
            float ring = clamp(nativeGaussianTail(d / (3. * dp) * .70710678)
                - nativeGaussianTail((d + 4. * dp) / (3. * dp) * .70710678),0.,1.) * .1 * lift;
            back.rgb *= 1. - ring;
            back.rgb *= 1. - .3 * key * (3. - 2. * back.rgb);
            float2 q = p - displacement(f, .16 * h) * (.2 * h);
            float4 icon = readPlane(q - displacement(field(q), 11.2 * dp) * (17.5 * dp * lift), 1.);
            float innerD = field(q - float2(0.,7. * dp * lift)).x;
            float shadow = (1. - nativeGaussianTail(innerD / max(3. * dp * lift,.00001))) * .06 * lift;
            return (icon + (1. - icon.a) * back) * (1. - shadow) + float4(0.,0.,0.,shadow);
        }
        half4 main(float2 coord) {
            if (coord.y >= plane.y) return half4(0.);
            float2 p = coord - plane * .5;
            float3 f = field(p);
            if (f.x > 1.) return half4(0.);
            if (state.y <= 0. && state.z > .5) {
                float4 icon = readPlane(p, 1.);
                return half4(icon + (1. - icon.a) * body(p));
            }
            float4 result = scene(p);
            float weight = clamp(1. + 5. * f.x / size.y, 0., 1.);
            if (state.y > 0. && weight > 0.) {
                float2 delta = float2(dot(f.yz,float2(-.258819,.965926)),dot(f.yz,float2(.965926,.258819)))
                    * (size.y / 19. * state.y);
                float3 color = float3(0.);
                float alpha = 0.;
                for (int band = 0; band < 7; ++band) {
                    float t = (3. - float(band)) / 3.;
                    float4 s = band == 3 ? result : scene(p + delta * t);
                    color += s.rgb / max(s.a,.000001) * float3(max(t,0.)*.5,(1.-abs(t))/3.,max(-t,0.)*.5);
                    alpha += s.a / 7.;
                }
                result = mix(result,float4(color * alpha,alpha),weight);
            }
            if (f.x > -8. * state.x) {
                float mask = mix(nativeCasdfHighlightCoverage(f.x, f.yz, state.x, glare.x, .75),
                    nativeHighlightStrip(-f.x, state.x, .75, 1.), glare.z) * glare.y * state.y;
                float3 rgb = result.rgb / max(result.a,.000001);
                float3 light = float3(dot(rgb,float3(1.1201999187,-.1894000024,-.0189999994)),
                    dot(rgb,float3(-.0562999994,.9870999455,-.0190999992)),
                    dot(rgb,float3(-.0562999994,-.1893000007,1.1574000120))) + .1471000016;
                result.rgb = mix(result.rgb, light * result.a, mask);
            }
            return half4(clamp(result,0.,1.));
        }
        """;
}
