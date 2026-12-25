package org.telegram.ui.Components.blur3;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.utils.RenderNodeEffects;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.capture.IBlur3Capture;
import org.telegram.utils.glass.positions.GlassPositionsArray;

import java.util.ArrayList;
import java.util.List;

@RequiresApi(api = Build.VERSION_CODES.S)
public class DownscaleScrollableNoiseSuppressor {
    public final boolean isLiquidGlassEnabled;
    public final boolean allowNoiseSuppress;
    private final boolean simpleMode;
    private int k;

    public DownscaleScrollableNoiseSuppressor() {
        this(true, false);
    }

    public DownscaleScrollableNoiseSuppressor(boolean simple, boolean allowNoiseSuppress) {
        isLiquidGlassEnabled = LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS);
        simpleMode = simple;
        k = captureScale(isLiquidGlassEnabled, allowNoiseSuppress, zxc.iconic.xenon.NekoConfig.blurStrength);

        this.allowNoiseSuppress = allowNoiseSuppress;
        // Keep the sharp and filtered planes on the same live strip composition.
        resultRenderNodes = new RenderNode[isLiquidGlassEnabled ? 3 : simpleMode ? 1 : 2];
        for (int a = 0; a < resultRenderNodes.length; a++) {
            resultRenderNodes[a] = new RenderNode(null);
        }
    }

    public static int captureScale(boolean liquidGlass, boolean noiseSuppress, int strength) {
        return strength <= 0 || liquidGlass || noiseSuppress ? 1 : 8;
    }

    public static int blurScale(float radius, int normalScale) {
        return radius <= 0f ? 1 : normalScale;
    }

    public static final int DRAW_GLASS = -2;
    public static final int DRAW_FROSTED_GLASS = -3;
    public static final int DRAW_FROSTED_GLASS_NO_SATURATION = -4;

    public void draw(Canvas canvas, int index) {
        if (index == DRAW_GLASS && !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)) index = DRAW_FROSTED_GLASS;
        if (!canvas.isHardwareAccelerated()) {
            throw new IllegalStateException();
        }

        if (!org.telegram.messenger.SharedConfig.chatBlurEnabled()
                || org.telegram.utils.glass.source.GlassSourceRenderNode.isUnblurredCanvas(canvas)) {
            drawInline(canvas, index);
            return;
        }
        if (!isLiquidGlassEnabled && simpleMode) {
            canvas.drawRenderNode(resultRenderNodes[0]);
            return;
        }

        if (index == DRAW_GLASS) {
            canvas.drawRenderNode(resultRenderNodes[isLiquidGlassEnabled ? 0 : 1]);
        } else if (index == DRAW_FROSTED_GLASS_NO_SATURATION) {
            canvas.drawRenderNode(resultRenderNodes[0]);
        } else if (index == DRAW_FROSTED_GLASS) {
            canvas.drawRenderNode(resultRenderNodes[1]);
        }
    }

    /** Only the liquid path in drawInline uses a persistent node instead of recording strip positions. */
    public long retainedSharpSceneKey(int index) {
        if (!isLiquidGlassEnabled || (index != DRAW_GLASS && index != DRAW_FROSTED_GLASS)) return -1;
        RenderNode scene = resultRenderNodes[2];
        return scene.hasDisplayList() ? scene.getUniqueId() : -1;
    }

    public boolean hasLostDisplayLists;
    public void drawInline(Canvas canvas, int index) {
        if (index == DRAW_GLASS && !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)) index = DRAW_FROSTED_GLASS;
        final boolean unblurred = !org.telegram.messenger.SharedConfig.chatBlurEnabled()
                || org.telegram.utils.glass.source.GlassSourceRenderNode.isUnblurredCanvas(canvas);
        if (isLiquidGlassEnabled && (index == DRAW_GLASS || index == DRAW_FROSTED_GLASS)) {
            // A retained lens must not bake in a strip's translation. The strip
            // can be reassigned to another region after a scroll or reattach.
            RenderNode scene = resultRenderNodes[unblurred ? 2 : index == DRAW_GLASS ? 0 : 1];
            if (!scene.hasDisplayList()) hasLostDisplayLists = true;
            canvas.drawRenderNode(scene);
            return;
        }
        final int a;
        if (!isLiquidGlassEnabled && simpleMode) {
            a = 0;
        } else if (index == DRAW_GLASS) {
            a = isLiquidGlassEnabled ? 0 : 1;
        } else if (index == DRAW_FROSTED_GLASS_NO_SATURATION) {
            a = 3;
        } else if (index == DRAW_FROSTED_GLASS) {
            a = 1;
        } else {
            return;
        }

        for (int b = 0; b < rectRenderNodesCount; b++) {
            final SourcePart sourcePart = rectRenderNodes.get(b);
            if (canvas.quickReject(sourcePart.position.left, sourcePart.position.top, sourcePart.position.right, sourcePart.position.bottom)) {
                continue;
            }

            canvas.save();
            canvas.translate(sourcePart.position.left, sourcePart.position.top);
            if (unblurred) {
                canvas.scale(k, k);
                canvas.drawRenderNode(sourcePart.renderNode);
            } else {
                final RenderNode rn = getRenderNode(a, b);
                if (!rn.hasDisplayList()) {
                    hasLostDisplayLists = true;
                }
                canvas.drawRenderNode(rn);
            }
            canvas.restore();
        }
    }

    /** How many pixels of the screen are in a pixel of what {@link #drawInline} draws; on the grid of the screen, positions are on a 16 px one. */
    public int getDownsample(int index) {
        if (!isLiquidGlassEnabled || rectRenderNodesCount == 0) {
            return 1;
        }
        final SourcePart sourcePart = rectRenderNodes.get(0);
        final boolean glass = (index == DRAW_GLASS || index == DRAW_FROSTED_GLASS_NO_SATURATION) && sourcePart.renderNodesForGlass != null;
        return glass ? sourcePart.renderNodesForGlass.scaleX : sourcePart.renderNodesForBlur.scaleX;
    }

    public class DownscaledRenderNode {
        private final RenderNode renderNodeOriginalWithOffset = new RenderNode(null);
        private final RenderNode[] renderNodeDownsampled;
        private final RenderNode[] renderNodeRestored;
        private final boolean simpleMode;
        private final RenderEffect[] secondaryEffects;
        private RenderEffect primaryEffect;
        private boolean primaryEffectSet;
        private boolean primaryBlurCached;
        private float primaryBlurRadiusX, primaryBlurRadiusY;
        private RenderEffect primaryBlurSecondEffect;

        private int scaleX, scaleY;
        private float scrollX, scrollY;

        public DownscaledRenderNode(String name, int subeffects) {
            this(name, subeffects, false);
        }

        public DownscaledRenderNode(String name, int subeffects, boolean simpleModeNotAllowed) {
            secondaryEffects = new RenderEffect[subeffects];
            renderNodeDownsampled = new RenderNode[1 + subeffects];
            for (int a = 0; a < (subeffects + 1); a++) {
                renderNodeDownsampled[a] = new RenderNode(name + "_down_" + subeffects);
            }
            if (subeffects > 0 || simpleModeNotAllowed) {
                renderNodeRestored = new RenderNode[1 + subeffects];
                for (int a = 0; a < (subeffects + 1); a++) {
                    renderNodeRestored[a] = new RenderNode(null);
                }
            } else {
                renderNodeRestored = renderNodeDownsampled;
            }
            simpleMode = renderNodeRestored == renderNodeDownsampled;
            scaleX = scaleY = 1;
        }

        public void setPrimaryEffect(RenderEffect renderEffect) {
            primaryBlurCached = false;
            if (!primaryEffectSet || primaryEffect != renderEffect) {
                primaryEffectSet = true;
                primaryEffect = renderEffect;
                renderNodeDownsampled[0].setRenderEffect(renderEffect);
            }
        }

        public void setPrimaryEffectBlur(float radius) {
            setPrimaryEffectBlur(radius, null);
        }

        public void setPrimaryEffectBlur(float radius, RenderEffect secondEffect) {
            final float downsampledRadiusX = radius <= 0 ? 0 : downscaleRadius(radius, scaleX);
            final float downsampledRadiusY = radius <= 0 ? 0 : downscaleRadius(radius, scaleY);
            if (primaryBlurCached && primaryBlurRadiusX == downsampledRadiusX
                    && primaryBlurRadiusY == downsampledRadiusY && primaryBlurSecondEffect == secondEffect) {
                return;
            }
            RenderEffect effect = secondEffect;
            if (radius > 0) {
                effect = RenderEffect.createBlurEffect(downsampledRadiusX, downsampledRadiusY, Shader.TileMode.CLAMP);
                if (secondEffect != null) {
                    effect = RenderEffect.createChainEffect(effect, secondEffect);
                }
            }
            setPrimaryEffect(effect);
            primaryBlurRadiusX = downsampledRadiusX;
            primaryBlurRadiusY = downsampledRadiusY;
            primaryBlurSecondEffect = secondEffect;
            primaryBlurCached = true;
        }

        public void setSecondaryEffect(int index, RenderEffect renderEffect) {
            if (secondaryEffects[index] != renderEffect) {
                secondaryEffects[index] = renderEffect;
                renderNodeDownsampled[1 + index].setRenderEffect(renderEffect);
            }
        }

        long lastHash;

        private boolean hasDisplayList() {
            if (!renderNodeOriginalWithOffset.hasDisplayList()) return false;
            for (int a = 0; a < renderNodeDownsampled.length; a++) {
                if (!renderNodeDownsampled[a].hasDisplayList() || !renderNodeRestored[a].hasDisplayList()) return false;
            }
            return true;
        }

        public void invalidateRenderNodes(RenderNode renderNode) {
            final int originalWidth = renderNode.getWidth();
            final int originalHeight = renderNode.getHeight();
            if (originalWidth <= 0 || originalHeight <= 0) return;
            final int downsampledWidth = Math.max(1, Math.round((float) originalWidth * k / scaleX));
            final int downsampledHeight = Math.max(1, Math.round((float) originalHeight * k / scaleY));

            final float scaleX = (float) downsampledWidth / originalWidth;
            final float scaleY = (float) downsampledHeight / originalHeight;

            final float scaleRevX = (float) originalWidth * k / downsampledWidth;
            final float scaleRevY = (float) originalHeight * k / downsampledHeight;

            Canvas canvas;

            long hash = 0;
            hash = MediaDataController.calcHash(hash, renderNode.getUniqueId());
            hash = MediaDataController.calcHash(hash, downsampledWidth);
            hash = MediaDataController.calcHash(hash, downsampledHeight);
            hash = MediaDataController.calcHash(hash, originalWidth);
            hash = MediaDataController.calcHash(hash, originalHeight);

            if (lastHash == hash && hasDisplayList()) {
                return;
            }
            lastHash = hash;

            renderNodeOriginalWithOffset.setPosition(0, 0, originalWidth, originalHeight);
            canvas = renderNodeOriginalWithOffset.beginRecording(originalWidth, originalHeight);
            canvas.drawRenderNode(renderNode);
            renderNodeOriginalWithOffset.endRecording();

            for (int a = 0; a < renderNodeDownsampled.length; a++) {
                renderNodeDownsampled[a].setPosition(0, 0, downsampledWidth, downsampledHeight);
                canvas = renderNodeDownsampled[a].beginRecording(downsampledWidth, downsampledHeight);
                if (a > 0) {
                    canvas.drawRenderNode(renderNodeDownsampled[0]);
                } else {
                    canvas.scale(scaleX, scaleY);
                    canvas.drawRenderNode(renderNodeOriginalWithOffset);
                }
                renderNodeDownsampled[a].endRecording();

                if (simpleMode) {
                    renderNodeDownsampled[a].setScaleX(scaleRevX);
                    renderNodeDownsampled[a].setScaleY(scaleRevY);
                    renderNodeDownsampled[a].setPivotX(0);
                    renderNodeDownsampled[a].setPivotY(0);
                } else {
                    renderNodeRestored[a].setPosition(0, 0, originalWidth * k, originalHeight * k);
                    canvas = renderNodeRestored[a].beginRecording(originalWidth * k, originalHeight * k);
                    canvas.scale(scaleRevX, scaleRevY);
                    canvas.drawRenderNode(renderNodeDownsampled[a]);
                    renderNodeRestored[a].endRecording();
                }
            }
        }

        public void setScale(int scaleX, int scaleY) {
            this.scaleX = scaleX;
            this.scaleY = scaleY;
        }

        public void onScrolled(float dx, float dy) {
            scrollX = scaleX >= 2 ? ((scrollX + dx) % scaleX) : 0;
            scrollY = scaleY >= 2 ? ((scrollY + dy) % scaleY) : 0;

            if (allowNoiseSuppress) {
                renderNodeOriginalWithOffset.setTranslationX(scrollX);
                renderNodeOriginalWithOffset.setTranslationY(scrollY);

                for (RenderNode renderNode : renderNodeRestored) {
                    renderNode.setTranslationX(-scrollX);
                    renderNode.setTranslationY(-scrollY);
                }
            }
        }
    }


    // https://cs.android.com/android/platform/superproject/main/+/main:frameworks/base/libs/hwui/jni/RenderEffect.cpp;drc=61197364367c9e404c7da6900658f1b16c42d0da;l=39
    // https://cs.android.com/android/platform/superproject/main/+/main:frameworks/base/libs/hwui/utils/Blur.cpp;drc=61197364367c9e404c7da6900658f1b16c42d0da;l=29

    // This constant approximates the scaling done in the software path's
    // "high quality" mode, in SkBlurMask::Blur() (1 / sqrt(3)).
    public static final float BLUR_SIGMA_SCALE = 0.57735f;

    public static float convertRadiusToSigma(float radius) {
        return radius > 0 ? BLUR_SIGMA_SCALE * radius + 0.5f : 0.0f;
    }

    public static float convertSigmaToRadius(float sigma) {
        return sigma > .5f ? (sigma - 0.5f) / BLUR_SIGMA_SCALE : 0.0f;
    }

    public static float downscaleRadius(float radius, float scale) {
        if (radius <= 0) return 0;
        return Math.max(1, convertSigmaToRadius(convertRadiusToSigma(radius) / scale));
    }


    public static final float MAX_RADIUS_FOR_FAST_BLUR = 2.595f; // convertSigmaToRadius(2) - 0.031f;


    public void onScrolled(float dx, float dy) {
        for (int a = 0; a < rectRenderNodesCount; a++) {
            final SourcePart sourcePart = rectRenderNodes.get(a);
            sourcePart.renderNodesForBlur.onScrolled(dx, dy);
            if (sourcePart.renderNodesForGlass != null) {
                sourcePart.renderNodesForGlass.onScrolled(dx, dy);
            }
        }
    }



    /**
     * Glass Mode: [0] - weak blur, saturation up.      [1] - strong blur, saturation up
     * Blur Mode:  [0] - strong blur, no color matrix.  [1] - strong blur, saturation up
     * */
    private final RenderNode[] resultRenderNodes;

    long lastHash;

    private boolean invalidateResultRenderNodes(int width, int height) {
        boolean ignoreHashCheck = false;
        long hash = 0;

        hash = MediaDataController.calcHash(hash, width);
        hash = MediaDataController.calcHash(hash, height);

        for (int a = 0; a < resultRenderNodes.length; a++) {
            RenderNode renderNode = resultRenderNodes[a];
            hash = MediaDataController.calcHash(hash, renderNode.getUniqueId());
            for (int b = 0; b < rectRenderNodesCount; b++) {
                final SourcePart sourcePart = rectRenderNodes.get(b);
                final RenderNode rn = getRenderNode(a, b);

                hash = MediaDataController.calcHash(hash, sourcePart.position.left);
                hash = MediaDataController.calcHash(hash, sourcePart.position.top);
                hash = MediaDataController.calcHash(hash, sourcePart.position.right);
                hash = MediaDataController.calcHash(hash, sourcePart.position.bottom);
                hash = MediaDataController.calcHash(hash, rn.getUniqueId());
            }
            if (!renderNode.hasDisplayList()) {
                ignoreHashCheck = true;
            }
        }

        if (hash == lastHash && !ignoreHashCheck) {
            return false;
        }

        lastHash = hash;

        for (int a = 0; a < resultRenderNodes.length; a++) {
            RenderNode renderNode = resultRenderNodes[a];
            renderNode.setPosition(0, 0, width, height);
            Canvas canvas = renderNode.beginRecording(width, height);

            for (int b = 0; b < rectRenderNodesCount; b++) {
                final SourcePart sourcePart = rectRenderNodes.get(b);
                canvas.save();
                canvas.translate(sourcePart.position.left, sourcePart.position.top);

                final RenderNode rn = getRenderNode(a, b);
                canvas.drawRenderNode(rn);
                canvas.restore();
            }

            renderNode.endRecording();
        }

        return true;
    }

    private RenderNode getRenderNode(int a, int b) {
        final SourcePart sourcePart = rectRenderNodes.get(b);
        if (isLiquidGlassEnabled && sourcePart.renderNodesForGlass != null) {
            if (a == 2) {
                // Liquid captures always use the full-resolution grid (k == 1).
                return sourcePart.renderNode;
            } else if (a == 3) {
                return (sourcePart.renderNodesForGlass.renderNodeRestored[0]);
            } else if (a == 0) {
                return (sourcePart.renderNodesForGlass.renderNodeRestored[sourcePart.renderNodesForGlass.renderNodeRestored.length - 1]);
            } else {
                return (sourcePart.renderNodesForBlur.renderNodeRestored[0]);
            }
        } else {
            return (sourcePart.renderNodesForBlur.renderNodeRestored[Math.min(a, sourcePart.renderNodesForBlur.renderNodeRestored.length - 1)]);
        }
    }

    private final RectF tmpRectF = new RectF();
    private final Blur3HashImpl builder = new Blur3HashImpl();

    /**
     * Invalidate only captures intersecting changed source pixels, in source coordinates.
     * Positions already include the capture/filter padding supplied by the caller.
     * Unknown bounds and scrolling must still invalidate the capture's global version.
     */
    public void invalidateSourceRegion(RectF dirty) {
        for (int i = 0; i < rectRenderNodesCount; i++) {
            final SourcePart part = rectRenderNodes.get(i);
            final Rect bounds = part.position;
            if (dirty.left < bounds.right && bounds.left < dirty.right
                    && dirty.top < bounds.bottom && bounds.top < dirty.bottom) {
                part.contentVersion++;
            }
        }
    }

    public boolean invalidateResultRenderNodes(IBlur3Capture capture, int width, int height) {
        k = captureScale(isLiquidGlassEnabled, allowNoiseSuppress, zxc.iconic.xenon.NekoConfig.blurStrength);
        int updatedCount = 0;
        for (int a = 0; a < rectRenderNodesCount; a++) {
            final SourcePart sourcePart = rectRenderNodes.get(a);
            final Rect position = sourcePart.position;
            tmpRectF.set(position);

            builder.start();
            capture.captureCalculateHash(builder, tmpRectF);
            builder.add(sourcePart.contentVersion);
            // A cached scene still needs new pixels when a capture region moves.
            builder.add(position.left);
            builder.add(position.top);
            builder.add(position.right);
            builder.add(position.bottom);
            // Source pixels depend on capture scale, not on downstream materials.
            builder.add(k);
            builder.add(zxc.iconic.xenon.NekoConfig.blurStrength);
            builder.add(zxc.iconic.xenon.NekoConfig.glassBlurStrength);
            builder.add(zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled());
            builder.add(zxc.iconic.xenon.NekoConfig.ios27LiquidGlass);
            builder.add(zxc.iconic.xenon.NekoConfig.ios27GlassBlur);
            final long hash = builder.get();

            if (!builder.isUnsupported() && sourcePart.lastHash == hash && sourcePart.renderNode.hasDisplayList()) {
                if (sourcePart.materialChanged() || !sourcePart.hasFilterDisplayLists()) {
                    sourcePart.invalidate();
                    updatedCount++;
                }
                continue;
            }

            sourcePart.lastHash = hash;

            android.os.Trace.beginSection("Glass.recordSource");
            try {
                Canvas c = beginRecordingRect(a);
                c.save();
                c.translate(-position.left, -position.top);
                capture.capture(c, tmpRectF);
                c.restore();
                endRecordingRect();
            } finally {
                android.os.Trace.endSection();
            }

            updatedCount++;
        }

        // The composition can lose its display list, resize or lose regions
        // while all surviving source pixels remain cached. Check both layers.
        final boolean compositionChanged = invalidateResultRenderNodes(width, height);
        return compositionChanged || updatedCount > 0;
    }

    private class SourcePart {
        final RenderNode renderNode = new RenderNode(null);
        final DownscaledRenderNode renderNodesForBlur;
        final @Nullable DownscaledRenderNode renderNodesForGlass;
        final Rect position = new Rect();
        long lastHash;
        long contentVersion;

        private int materialBlurStrength = Integer.MIN_VALUE;
        private int materialGlassBlurStrength = Integer.MIN_VALUE;
        private boolean materialAdvanced;
        private boolean materialIos27;
        private int materialIos27Blur = -1;

        private boolean materialChanged() {
            return materialBlurStrength != zxc.iconic.xenon.NekoConfig.blurStrength
                    || materialGlassBlurStrength != zxc.iconic.xenon.NekoConfig.glassBlurStrength
                    || materialAdvanced != zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled()
                    || materialIos27 != zxc.iconic.xenon.NekoConfig.ios27LiquidGlass
                    || materialIos27Blur != zxc.iconic.xenon.NekoConfig.ios27GlassBlur;
        }

        private boolean hasFilterDisplayLists() {
            return renderNodesForBlur.hasDisplayList()
                    && (renderNodesForGlass == null || renderNodesForGlass.hasDisplayList());
        }

        private SourcePart() {
            if (isLiquidGlassEnabled) {
                renderNodesForGlass = new DownscaledRenderNode("glass", 0, true);
                if (zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled()) {
                    // Advanced glass: GPU hardware Gaussian blur on the downscaled source.
                    // Blur lives here, not in the AGSL shader. This eliminates the broken-glass
                    // artifact and the per-pixel texture-read explosion from multi-tap shader sampling.
                    // No saturation boost: the shader receives the real scene, not a frosted matte.
                    renderNodesForGlass.setScale(2, 2);
                    renderNodesForGlass.setPrimaryEffectBlur(dpf2(zxc.iconic.xenon.NekoConfig.getGlassBlurRadiusDp()));
                } else {
                    renderNodesForGlass.setScale(2, 2);
                    renderNodesForGlass.setPrimaryEffectBlur(dpf2(zxc.iconic.xenon.NekoConfig.getGlassBlurRadiusDp()), RenderNodeEffects.getSaturationX1_25RenderEffect());
                }
                renderNodesForBlur = new DownscaledRenderNode("blur", 0);
                renderNodesForBlur.setScale(8, 8);
                renderNodesForBlur.setPrimaryEffectBlur(dpf2(zxc.iconic.xenon.NekoConfig.getElementBlurRadiusDp()));
            } else if (simpleMode) {
                renderNodesForBlur = new DownscaledRenderNode("blur", 0);
                renderNodesForBlur.setScale(allowNoiseSuppress ? 16 : 8, allowNoiseSuppress ? 16 : 8);
                renderNodesForBlur.setPrimaryEffectBlur(dpf2(zxc.iconic.xenon.NekoConfig.getElementBlurRadiusDp()), RenderNodeEffects.getSaturationX3RenderEffect());
                renderNodesForGlass = null;
            } else {
                renderNodesForBlur = new DownscaledRenderNode("blur", 1);
                renderNodesForBlur.setScale(8, 8);
                renderNodesForBlur.setPrimaryEffectBlur(dpf2(zxc.iconic.xenon.NekoConfig.getElementBlurRadiusDp()));
                renderNodesForBlur.setSecondaryEffect(0, RenderNodeEffects.getSaturationX3RenderEffect());
                renderNodesForGlass = null;
            }
        }


        private void setPosition(RectF position) {
            this.position.left = roundDown(position.left, 16);
            this.position.top = roundDown(position.top, 16);
            this.position.right = roundUp(position.right, 16);
            this.position.bottom = roundUp(position.bottom, 16);
        }

        public void invalidate() {
            // At zero, downsampling itself must also disappear. Otherwise the
            // filtered resize still looks like a weak, permanent blur layer.
            float glassRadius = dpf2(zxc.iconic.xenon.NekoConfig.getGlassBlurRadiusDp());
            float blurRadius = dpf2(zxc.iconic.xenon.NekoConfig.getElementBlurRadiusDp());
            if (renderNodesForGlass != null) {
                int scale = blurScale(glassRadius, 2);
                renderNodesForGlass.setScale(scale, scale);
                if (zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled()) {
                    renderNodesForGlass.setPrimaryEffectBlur(glassRadius);
                } else {
                    renderNodesForGlass.setPrimaryEffectBlur(glassRadius, RenderNodeEffects.getSaturationX1_25RenderEffect());
                }
                renderNodesForGlass.invalidateRenderNodes(renderNode);
            }
            int scale = blurScale(blurRadius, !isLiquidGlassEnabled && simpleMode && allowNoiseSuppress ? 16 : 8);
            renderNodesForBlur.setScale(scale, scale);
            if (!isLiquidGlassEnabled && simpleMode) {
                renderNodesForBlur.setPrimaryEffectBlur(blurRadius, RenderNodeEffects.getSaturationX3RenderEffect());
            } else {
                renderNodesForBlur.setPrimaryEffectBlur(blurRadius);
                if (!isLiquidGlassEnabled) renderNodesForBlur.setSecondaryEffect(0, RenderNodeEffects.getSaturationX3RenderEffect());
            }
            // Frosted blur samples the original scene, not the already blurred
            // glass result, so the two blur radii never accumulate.
            renderNodesForBlur.invalidateRenderNodes(renderNode);
            materialBlurStrength = zxc.iconic.xenon.NekoConfig.blurStrength;
            materialGlassBlurStrength = zxc.iconic.xenon.NekoConfig.glassBlurStrength;
            materialAdvanced = zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled();
            materialIos27 = zxc.iconic.xenon.NekoConfig.ios27LiquidGlass;
            materialIos27Blur = zxc.iconic.xenon.NekoConfig.ios27GlassBlur;
        }
    }

    private static int roundDown(float value, int N) {
        return (int) Math.floor(value / N) * N;
    }

    public static int roundUp(float value, int N) {
        return (int) Math.ceil(value / N) * N;
    }


    private final ArrayList<SourcePart> rectRenderNodes = new ArrayList<>();
    private int rectRenderNodesCount;

    public int getRenderNodesCount() {
        return rectRenderNodesCount;
    }

    public void setupRenderNodes(GlassPositionsArray positions) {
        rectRenderNodesCount = 0;
        for (int a = 0; a < positions.size(); a++) {
            if (positions.get(a).isEmpty()) continue;
            if (rectRenderNodesCount == rectRenderNodes.size()) rectRenderNodes.add(new SourcePart());
            rectRenderNodes.get(rectRenderNodesCount++).setPosition(positions.get(a));
        }
    }

    public void setupRenderNodes(List<RectF> positions, int count) {
        rectRenderNodesCount = 0;
        for (int a = 0; a < count; a++) {
            if (positions.get(a).isEmpty()) continue;
            if (rectRenderNodesCount == rectRenderNodes.size()) rectRenderNodes.add(new SourcePart());
            rectRenderNodes.get(rectRenderNodesCount++).setPosition(positions.get(a));
        }
    }

    private int recordingIndex;
    private Rect recordingPos;

    private RecordingCanvas beginRecordingRect(int index) {
        if (recordingPos != null) {
            throw new IllegalStateException();
        }


        final SourcePart sourcePart = rectRenderNodes.get(index);
        Rect rectF = sourcePart.position;

        recordingPos = rectF;
        recordingIndex = index;

        final int width = rectF.width() / k;
        final int height = rectF.height() / k;

        sourcePart.renderNode.setPosition(0, 0, width, height);
        RecordingCanvas c = sourcePart.renderNode.beginRecording(width, height);
        c.scale(1f / k, 1f / k);
        return c;
    }

    private void endRecordingRect() {
        if (recordingPos == null) {
            throw new IllegalStateException();
        }

        final SourcePart sourcePart = rectRenderNodes.get(recordingIndex);
        sourcePart.renderNode.endRecording();
        sourcePart.invalidate();

        recordingPos = null;
    }

    public void drawDebugPositions(Canvas canvas) {
        for (int b = 0; b < rectRenderNodesCount; b++) {
            final SourcePart sourcePart = rectRenderNodes.get(b);
            canvas.drawRect(sourcePart.position, Theme.DEBUG_GREEN_STROKE);
        }
    }
}
