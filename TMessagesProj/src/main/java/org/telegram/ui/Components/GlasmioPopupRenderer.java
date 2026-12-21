package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.view.View;
import androidx.annotation.RequiresApi;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.blur3.GlassShaderCache;
import org.telegram.ui.Components.blur3.Ios27GlassMaterial;
import zxc.iconic.xenon.NekoConfig;

/** RenderNode adapter of Glasmio LiquidMenuMorphSurface's material and shared foreground portal.
 * Apache-2.0, revision 1a0652509071c36fedb35300abdfd12316cc3c54.
 */
@RequiresApi(33)
class GlasmioPopupRenderer {
    private final RenderNode backdrop=new RenderNode("MenuBackdrop"), sampled=new RenderNode("MenuSample"),
            rows=new RenderNode("MenuRows"), portal=new RenderNode("MenuPortal"),
            materialMask=new RenderNode("MenuMaterialMask"), materialSurface=new RenderNode("MenuMaterial"),
            filteredSample=new RenderNode("MenuBlurredSample");
    private final GlasmioMenuField field=new GlasmioMenuField();
    private RuntimeShader portalShader;
    private RuntimeShader materialMaskShader;
    private RuntimeShader highlight26, optics26;
    private RuntimeShader optics27;
    private RuntimeShader appliedOptics;
    private int opticsGeneration, opticsWidth, opticsHeight, opticsRevision, opticsTint;
    private float opticsDensity, opticsRefraction, opticsDispersion, opticsTintStrength;
    private boolean opticsDark, opticsBlurPlane;
    private final PortalEffect foregroundEffect = new PortalEffect(), maskEffect = new PortalEffect();
    private final float[] ios27Lens = new float[4];
    private final Runnable onOpticsReady;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF viewport=new RectF();
    private final int[] location=new int[2];
    private static int captureDepth;
    private int offsetX, offsetY;
    private int sampledOffsetX, sampledOffsetY;
    private final float[] sampleTransform = {1, 1, 0, 0};
    private float backdropScale = 1;
    private long backdropCapturedAt;
    private View capturedHost;
    private long capturedVersion = Long.MIN_VALUE;
    private float sampledBlur = Float.NaN, rowsBlur = Float.NaN;
    private boolean recordedSharp, recordedFiltered, recordedBlurPlane, recordedOverlay;
    private int recordedTint;
    private final RectF requiredViewport = new RectF();

    static boolean isCapturing() { return captureDepth > 0; }

    GlasmioPopupRenderer(Runnable onOpticsReady) {
        this.onOpticsReady = onOpticsReady;
    }

    boolean hasPortalShaders() {
        return portalShader != null && materialMaskShader != null;
    }

    boolean preparePortalShaders() {
        if (portalShader == null) portalShader = GlassShaderCache.acquireMenuPortal(onOpticsReady);
        if (materialMaskShader == null) materialMaskShader = GlassShaderCache.acquireMenuPortal(onOpticsReady);
        return hasPortalShaders();
    }

    boolean captureBackdrop(View host,int[] windowLocation) {
        return captureBackdrop(host, windowLocation, false);
    }

    boolean captureBackdrop(View host, int[] windowLocation, boolean embedded) {
        if(captureDepth>0) return false;
        if (!org.telegram.messenger.SharedConfig.chatBlurEnabled()) return true;
        host.getLocationOnScreen(location);
        offsetX=location[0]-windowLocation[0]; offsetY=location[1]-windowLocation[1];
        backdropScale = embedded ? .5f : 1f;
        int width = Math.max(1, (int) Math.ceil(host.getWidth() * backdropScale));
        int height = Math.max(1, (int) Math.ceil(host.getHeight() * backdropScale));
        long now = System.nanoTime();
        long version = host instanceof IosPopupMorph.Backdrop
                ? ((IosPopupMorph.Backdrop) host).popupBackdropVersion() : -1;
        if (backdrop.hasDisplayList() && backdrop.getWidth() == width && backdrop.getHeight() == height
                && capturedHost == host && version >= 0 && capturedVersion == version) return true;
        // Backdrop capture traverses the entire host. Keep it independent of the
        // 60/120 Hz geometry animation, including menus in their own window.
        if (backdrop.hasDisplayList() && backdrop.getWidth() == width
                && backdrop.getHeight() == height && now - backdropCapturedAt < 33_000_000L) return false;
        backdropCapturedAt = now;
        capturedHost = host;
        capturedVersion = version;
        backdrop.setPosition(0, 0, width, height);
        Canvas c = backdrop.beginRecording();
        captureDepth++;
        try {
            c.scale(backdropScale, backdropScale);
            if (host instanceof IosPopupMorph.Backdrop) {
                ((IosPopupMorph.Backdrop) host).drawPopupBackdrop(c);
            } else host.draw(c);
        } finally {
            captureDepth--;
            backdrop.endRecording();
        }
        return true;
    }

    // RenderEffects snapshot uniforms, not the RenderNode's live contents.
    private final class PortalEffect {
        private RenderEffect warp;
        private int generation, x, y, width, height;
        private boolean preserve;
        private float depth, amount, blur;

        void apply(RenderNode node, RuntimeShader shader, int left, int top, int w, int h,
                   boolean coverage, float lensHeight, float lensAmount, float radius) {
            boolean geometry = warp == null || generation != field.generation();
            if (geometry) {
                field.bind(shader);
                field.bindOutputBounds(shader);
                generation = field.generation();
            }
            if (geometry || x != left || y != top || width != w || height != h
                    || preserve != coverage || depth != lensHeight || amount != lensAmount) {
                shader.setFloatUniform("contentOrigin", (float) left, (float) top);
                shader.setFloatUniform("drawingBounds", 0f, 0f, (float) w, (float) h);
                shader.setFloatUniform("preserveCoverage", coverage ? 1f : 0f);
                shader.setFloatUniform("height", lensHeight);
                shader.setFloatUniform("amount", lensAmount);
                warp = RenderEffect.createRuntimeShaderEffect(shader, "content");
                x = left; y = top; width = w; height = h;
                preserve = coverage; depth = lensHeight; amount = lensAmount;
            } else if (blur == radius) {
                return;
            }
            blur = radius;
            node.setRenderEffect(radius > .01f ? RenderEffect.createChainEffect(warp,
                    RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL)) : warp);
        }
    }
    // A reaction strip shares the menu material and frozen preview background,
    // but its icons and opening animation belong to ReactionsContainerLayout.
    void drawPanel(Canvas canvas, GlasmioMenuMotion f, RectF bounds, float radius, int tint) {
        f.separate = true;
        f.contentProgress = 1f;
        f.bounds.set(bounds);
        f.sourceLobe.set(bounds);
        f.radiusX = f.radiusY = f.sourceRadius = Math.min(radius, Math.min(bounds.width(), bounds.height()) / 2f);
        draw(canvas, null, 0, 0, f, bounds, tint, null);
    }

    void draw(Canvas canvas,View content,float contentX,float contentY,GlasmioMenuMotion f,RectF target,int tint,IosPopupInteraction interaction) {
        int group=f.separate && f.contentProgress < 1f
                ? canvas.saveLayerAlpha(null,Math.round(255*f.contentProgress)) : canvas.save();
        float guard=AndroidUtilities.dp(92);
        RectF b=f.bounds,s=f.sourceLobe;
        updateViewport(f, target, guard);
        int left=(int)Math.floor(viewport.left),top=(int)Math.floor(viewport.top),
                w=Math.max(1,(int)Math.ceil(viewport.right)-left),h=Math.max(1,(int)Math.ceil(viewport.bottom)-top);
        field.update(f,left,top);
        boolean blurEnabled = org.telegram.messenger.SharedConfig.chatBlurEnabled();
        boolean glassEnabled = blurEnabled && org.telegram.messenger.LiteMode.isEnabled(org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS);
        boolean ios27 = glassEnabled && NekoConfig.ios27LiquidGlass;
        int sampleX = offsetX - left, sampleY = offsetY - top;
        Canvas c;
        float scaleX = interaction == null ? 1f : interaction.scale(target.width(), target.height(), true);
        float scaleY = interaction == null ? 1f : interaction.scale(target.width(), target.height(), false);
        float originX = interaction == null ? 0f : interaction.untransform(0, target, true) + left / scaleX - left;
        float originY = interaction == null ? 0f : interaction.untransform(0, target, false) + top / scaleY - top;
        if (!sampled.hasDisplayList() || sampled.getWidth() != w || sampled.getHeight() != h
                || sampledOffsetX != sampleX || sampledOffsetY != sampleY || sampleTransform[0] != scaleX
                || sampleTransform[1] != scaleY || sampleTransform[2] != originX || sampleTransform[3] != originY) {
            sampled.setPosition(0, 0, w, h);
            c = sampled.beginRecording();
            c.translate(originX, originY);
            c.scale(1 / scaleX, 1 / scaleY);
            c.translate(sampleX, sampleY);
            c.scale(1 / backdropScale, 1 / backdropScale);
            c.drawRenderNode(backdrop);
            sampled.endRecording();
            sampledOffsetX = sampleX;
            sampledOffsetY = sampleY;
            sampleTransform[0] = scaleX;
            sampleTransform[1] = scaleY;
            sampleTransform[2] = originX;
            sampleTransform[3] = originY;
        }
        if (glassEnabled) {
            if (ios27 && optics27 == null) optics27 = GlassShaderCache.acquireMenuRefraction(true, onOpticsReady);
            if (!ios27 && optics26 == null) optics26 = GlassShaderCache.acquireMenuRefraction(false, onOpticsReady);
        }
        RuntimeShader optics = ios27 ? optics27 : optics26;
        boolean optical = glassEnabled && optics != null;
        float blur = glassEnabled ? AndroidUtilities.dpf2(NekoConfig.getGlassBlurRadiusDp())
                : blurEnabled ? AndroidUtilities.dpf2(NekoConfig.getElementBlurRadiusDp()) : 0f;
        float blurOpacity = ios27 ? NekoConfig.getIos27GlassBlurOpacity() : 1f;
        boolean blurPlane = optical && ios27 && blur > .01f;
        if (blur > .01f) prepareFilteredSample(w, h, blur, blurPlane ? 1f : blurOpacity);
        float tintStrength = org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.tintStrength();
        if (glassEnabled) {
            tint = org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.resolveGlassTint(
                    tint, null, org.telegram.ui.ActionBar.Theme.isCurrentThemeDark());
        }
        boolean overlay = !optical || !ios27;
        if (overlay) {
            paint.setShader(null);
            paint.setColor(tint);
            paint.setAlpha(glassEnabled ? Math.round(android.graphics.Color.alpha(tint) * tintStrength) : blurEnabled ? 194 : 235);
        }
        boolean sharp = blurEnabled && (blurPlane || blur <= .01f || blurOpacity < 1f);
        recordMaterial(w, h, sharp, blurEnabled && blur > .01f, blurPlane, overlay);
        updateOptics(optical ? optics : null, f, w, h, ios27, blurPlane, tint, tintStrength);
        // iOS 27 already supplies coverage. Without lens displacement the mask is an identity pass.
        boolean direct = optical && ios27 && (f.lensHeight == 0f || f.lensAmount == 0f);
        if (!direct) {
            if (!materialMask.hasDisplayList() || materialMask.getWidth() != w || materialMask.getHeight() != h) {
                materialMask.setPosition(0, 0, w, h);
                c = materialMask.beginRecording();
                c.drawRenderNode(materialSurface);
                materialMask.endRecording();
            }
            maskEffect.apply(materialMask, materialMaskShader, 0, 0, w, h, optical && ios27,
                    glassEnabled ? f.lensHeight : 0f, glassEnabled ? -f.lensAmount : 0f, 0f);
        }
        int materialSave = canvas.save();
        canvas.translate(left, top);
        if (direct) canvas.clipRect(0, 0, w, h);
        canvas.drawRenderNode(direct ? materialSurface : materialMask);
        canvas.restoreToCount(materialSave);
        float rimAlpha = optical && ios27 ? 0f : NekoConfig.getGlassRimStrength();
        if (rimAlpha > 0 && highlight26 == null) {
            highlight26 = GlassShaderCache.acquireMenuHighlight26(onOpticsReady);
        }
        if (rimAlpha > 0 && highlight26 != null) {
            field.bind(highlight26);
            highlight26.setFloatUniform("lightAngle",(float)Math.toRadians(NekoConfig.getGlassGlareAngle()));
            highlight26.setFloatUniform("rim27", NekoConfig.ios27LiquidGlass ? 1f : 0f);
            highlight26.setFloatUniform("solidRim", NekoConfig.getGlassRimMode() == NekoConfig.GLASS_GLARE_SOLID ? 1f : 0f);
            highlight26.setFloatUniform("lightFalloff", Math.max(.1f, NekoConfig.getGlassGlare()));
            highlight26.setFloatUniform("pixelScale",AndroidUtilities.density);
            paint.setShader(highlight26); paint.setBlendMode(android.graphics.BlendMode.PLUS); paint.setAlpha(Math.round(255f * rimAlpha));
            int light=canvas.save(); canvas.translate(left,top); canvas.drawRect(0,0,w,h,paint); canvas.restoreToCount(light);
            paint.setShader(null); paint.setBlendMode(android.graphics.BlendMode.SRC_OVER);
        }
        if (content == null) {
            canvas.restoreToCount(group);
            return;
        }
        // The foreground has independent geometry, opacity and blur before the shared portal.
        rows.setPosition(0,0,content.getWidth(),content.getHeight());
        rows.setClipToBounds(false);
        c=rows.beginRecording();
        interaction.drawFeedback(c, target.width());
        IosPopupMorph.drawMenuContent(content,c);
        rows.endRecording(); rows.setAlpha(f.separate?1:f.contentProgress);
        float contentBlur = blurEnabled ? f.contentBlur : 0;
        if (rowsBlur != contentBlur) {
            rows.setRenderEffect(contentBlur>.01f?RenderEffect.createBlurEffect(contentBlur,contentBlur,Shader.TileMode.CLAMP):null);
            rowsBlur = contentBlur;
        }
        // The portal only needs the current silhouette plus the support of its
        // displacement and Gaussian blur. The backdrop atlas remains stable.
        float portalGuard = Math.abs(f.lensAmount) + 4 * f.portalBlur + f.smoothing + 2;
        int portalLeft = Math.max(0, (int) Math.floor(Math.min(b.left, s.left) - left - portalGuard));
        int portalTop = Math.max(0, (int) Math.floor(Math.min(b.top, s.top) - top - portalGuard));
        int portalRight = Math.min(w, (int) Math.ceil(Math.max(b.right, s.right) - left + portalGuard));
        int portalBottom = Math.min(h, (int) Math.ceil(Math.max(b.bottom, s.bottom) - top + portalGuard));
        portal.setPosition(portalLeft, portalTop, Math.max(portalLeft + 1, portalRight),
                Math.max(portalTop + 1, portalBottom));
        c = portal.beginRecording();
        c.translate(-portalLeft, -portalTop);
        int rowSave=c.save();
        c.translate(b.centerX()-left,b.centerY()-top);
        c.scale(b.width()/target.width()*f.contentZoom,b.height()/target.height()*f.contentZoom);
        c.translate(contentX-target.centerX(),contentY-target.centerY());
        c.drawRenderNode(rows); c.restoreToCount(rowSave);
        portal.endRecording();
        foregroundEffect.apply(portal, portalShader, portalLeft, portalTop, w, h, false,
                glassEnabled ? f.lensHeight : 0f, glassEnabled ? f.lensAmount : 0f, blurEnabled ? f.portalBlur : 0f);
        int save=canvas.save(); canvas.translate(left,top); canvas.drawRenderNode(portal); canvas.restoreToCount(save);
        canvas.restoreToCount(group);
    }
    private void updateOptics(RuntimeShader optics, GlasmioMenuMotion f, int w, int h,
                              boolean ios27, boolean blurPlane, int tint, float tintStrength) {
        if (optics == null) {
            if (appliedOptics != null) materialSurface.setRenderEffect(null);
            appliedOptics = null;
            return;
        }
        boolean changed = appliedOptics != optics;
        boolean geometry = changed || opticsGeneration != field.generation();
        boolean size = changed || opticsWidth != w || opticsHeight != h;
        int revision = NekoConfig.getIos27GlassRevision();
        boolean dark = org.telegram.ui.ActionBar.Theme.isCurrentThemeDark();
        float density = AndroidUtilities.density;
        float refraction = NekoConfig.getGlassRefraction(), dispersion = NekoConfig.getGlassDispersion();
        boolean settings = changed || opticsDensity != density || opticsRefraction != refraction
                || opticsDispersion != dispersion || (ios27 && (opticsRevision != revision || opticsDark != dark
                || opticsBlurPlane != blurPlane || opticsTint != tint || opticsTintStrength != tintStrength));
        if (!geometry && !size && !settings) return;
        if (size) optics.setFloatUniform("resolution", (float) w, (float) h);
        if (geometry) {
            field.bind(optics);
            if (ios27) field.bindOutputBounds(optics);
            optics.setFloatUniform("size", f.bounds.width(), f.bounds.height());
            if (!ios27) optics.setFloatUniform("radius", f.radiusX, f.radiusX, f.radiusX, f.radiusX);
        }
        if (ios27 && (geometry || settings)) {
            Ios27GlassMaterial.renderLens(f.bounds.width(), f.bounds.height(), density, refraction, false, ios27Lens, 0);
            optics.setFloatUniform("lensParams", ios27Lens);
        }
        if (settings) {
            optics.setFloatUniform("chromaticAberration", dispersion);
            if (!ios27) {
                optics.setFloatUniform("refractionHeight", AndroidUtilities.dpf2(16) * refraction);
                optics.setFloatUniform("refractionAmount", -AndroidUtilities.dpf2(32) * refraction);
                optics.setFloatUniform("depthEffect", 0f);
            } else {
                optics.setFloatUniform("localBlurSigma", 0f);
                optics.setFloatUniform("backdropBlur", blurPlane ? 1f : 0f);
                optics.setFloatUniform("blurFillWeight", NekoConfig.getIos27BlurFillWeight());
                optics.setFloatUniform("blurMix", NekoConfig.ios27GlassAlpha == 0 ? -1f : NekoConfig.getIos27GlassBlurOpacity());
                optics.setFloatUniform("darkMode", dark ? 1f : 0f);
                optics.setFloatUniform("pixelScale", density);
                optics.setFloatUniform("lightAngle", (float) Math.toRadians(NekoConfig.getGlassGlareAngle()));
                optics.setFloatUniform("lightIntensity", NekoConfig.getIos27GlassLightIntensity());
                optics.setFloatUniform("lightFalloff", NekoConfig.ios27GlassGlare);
                optics.setFloatUniform("solidGlare", NekoConfig.ios27GlassGlareMode == NekoConfig.GLASS_GLARE_SOLID ? 1f : 0f);
                optics.setFloatUniform("clearControl", 0f);
                float alpha = android.graphics.Color.alpha(tint) / 255f * tintStrength;
                optics.setFloatUniform("glassTint", android.graphics.Color.red(tint) / 255f * alpha,
                        android.graphics.Color.green(tint) / 255f * alpha, android.graphics.Color.blue(tint) / 255f * alpha, alpha);
            }
        }
        materialSurface.setRenderEffect(RenderEffect.createRuntimeShaderEffect(optics, "img"));
        appliedOptics = optics;
        opticsGeneration = field.generation();
        opticsWidth = w; opticsHeight = h;
        opticsRevision = revision; opticsDark = dark; opticsBlurPlane = blurPlane;
        opticsDensity = density; opticsRefraction = refraction; opticsDispersion = dispersion;
        opticsTint = tint; opticsTintStrength = tintStrength;
    }

    private void updateViewport(GlasmioMenuMotion frame, RectF target, float guard) {
        // Reserve the final menu on the first frame, rather than reallocating
        // every blur/material RenderNode as the opening spring grows.
        requiredViewport.set(target);
        requiredViewport.union(frame.bounds);
        requiredViewport.union(frame.sourceLobe);
        requiredViewport.inset(-guard, -guard);
        if (viewport.isEmpty()) viewport.set(requiredViewport);
        else viewport.union(requiredViewport);
        // Rare overshoot beyond the reserved band grows in chunks, without clipping.
        float quantum = Math.max(1, AndroidUtilities.dp(64));
        viewport.set((float) Math.floor(viewport.left / quantum) * quantum,
                (float) Math.floor(viewport.top / quantum) * quantum,
                (float) Math.ceil(viewport.right / quantum) * quantum,
                (float) Math.ceil(viewport.bottom / quantum) * quantum);
    }

    private void recordMaterial(int w, int h, boolean sharp, boolean filtered, boolean blurPlane, boolean overlay) {
        int width = blurPlane ? Ios27GlassMaterial.packedBackdropWidth(w) : w;
        int tint = overlay ? paint.getColor() : 0;
        // The child nodes and the optical effect stay live; only the optional overlay is baked in.
        if (recordedSharp == sharp && recordedFiltered == filtered && recordedBlurPlane == blurPlane
                && recordedOverlay == overlay && recordedTint == tint && materialSurface.hasDisplayList()
                && materialSurface.getWidth() == width && materialSurface.getHeight() == h) return;
        materialSurface.setPosition(0, 0, width, h);
        Canvas c = materialSurface.beginRecording();
        if (sharp) c.drawRenderNode(sampled);
        if (blurPlane) {
            int save = c.save();
            c.translate(w + 2, 0);
            c.scale(.5f, .5f);
            c.drawRenderNode(filteredSample);
            c.restoreToCount(save);
        } else if (filtered) {
            c.drawRenderNode(filteredSample);
        }
        if (overlay) c.drawRect(0, 0, w, h, paint);
        materialSurface.endRecording();
        recordedSharp = sharp;
        recordedFiltered = filtered;
        recordedBlurPlane = blurPlane;
        recordedOverlay = overlay;
        recordedTint = tint;
    }

    private void prepareFilteredSample(int width, int height, float blur, float opacity) {
        if (!filteredSample.hasDisplayList() || filteredSample.getWidth() != width
                || filteredSample.getHeight() != height) {
            filteredSample.setPosition(0, 0, width, height);
            Canvas canvas = filteredSample.beginRecording();
            canvas.drawRenderNode(sampled);
            filteredSample.endRecording();
        }
        if (sampledBlur != blur) {
            filteredSample.setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP));
            sampledBlur = blur;
        }
        filteredSample.setAlpha(opacity);
    }

    void release() {
        appliedOptics = null;
        foregroundEffect.warp = maskEffect.warp = null;
        for(RenderNode node:new RenderNode[]{backdrop,sampled,filteredSample,rows,portal,materialMask,materialSurface}) {
            node.setRenderEffect(null); node.discardDisplayList();
        }
    }
}
