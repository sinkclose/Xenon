package org.telegram.ui.Components.blur3.drawable;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.NinePatchDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.math.MathUtils;

import org.telegram.messenger.utils.RadiiUtils;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.Blur3HashImpl;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.Ios27GlassMaterial;
import org.telegram.ui.Components.blur3.GlassShaderCache;
import org.telegram.ui.Components.blur3.LiquidGlassEffect;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProviderThemed;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider;
import org.telegram.ui.Components.blur3.utils.NinePatchBuilder;
import org.telegram.utils.glass.GlassDrawable;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.utils.glass.fade.GlassFadeBlurredDrawable;
import org.telegram.utils.glass.source.GlassSource;
import org.telegram.utils.glass.source.GlassSourceBitmap;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.utils.glass.source.GlassSourceWrapped;

import java.lang.ref.WeakReference;
import java.util.Arrays;

/**
 * The glass: a rounded rect of a {@link GlassSource} under a tint, with a shadow and a {@link GlassRim}.
 * <p>
 * How it is drawn depends on the source and changes on the fly, as {@link org.telegram.utils.glass.fade.GlassFadeBlurredDrawable}
 * does it ({@link #resolveImpl}):
 * <ul>
 * <li>an opaque tint or a color source: a nine-patch of the fill and the shadow, baked once per color;</li>
 * <li>a bitmap source: its shader in the shape;</li>
 * <li>a source that keeps track of its drawables ({@link BlurredBackgroundDrawableViewFactory.DrawableOwner}), Android 10+:
 * a render node recorded again when the source tells so, with the liquid glass effect where it is allowed and enabled;</li>
 * <li>anything else, a software canvas, before Android 10: the source drawn into the shape on every draw.</li>
 * </ul>
 * The source is picked by the glass settings out of three: the glass under the liquid glass, the frosted one with the
 * blur only, the static one, without a capture, with no blur. A drawable of one source just has it in all three.
 * <p>
 * The rim is always a nine-patch over the result ({@link GlassRimRenderer}).
 */
public class BlurredBackgroundDrawable extends GlassDrawable implements Theme.Colorable {
    private final GlassSource glassSource;
    private final GlassSource frostedSource;
    private final GlassSource staticSource;
    private GlassSource source;

    public BlurredBackgroundDrawable(@NonNull GlassSource source) {
        this(source, source, source);
    }

    public BlurredBackgroundDrawable(@NonNull GlassSource glassSource, @NonNull GlassSource frostedSource, @NonNull GlassSource staticSource) {
        this.glassSource = glassSource;
        this.frostedSource = frostedSource;
        this.staticSource = staticSource;
        source = pickSource();

        boundProps.strokeWidthTop = dpf2(1);
        boundProps.strokeWidthBottom = dpf2(2 / 3f);

        shadowLayerRadius = dpf2(1);
        shadowLayerDx = 0;
        shadowLayerDy = dpf2(1 / 3f);
    }

    @Override
    public void getBoundsWithPaddingInset(@NonNull Rect rect) {
        rect.set(boundProps.boundsWithPadding);
    }

    private boolean clipToOutline = true;

    public BlurredBackgroundDrawable setClipToOutline(boolean clipToOutline) {
        this.clipToOutline = clipToOutline;
        if (renderNodeImpl != null) {
            renderNodeImpl.setClipToOutline(clipToOutline);
        }
        return this;
    }

    public BlurredBackgroundDrawable setPadding(int padding) {
        if (boundProps.padding != padding) {
            boundProps.padding = padding;
            boundProps.build();

            onBoundPropsChanged();
        }
        return this;
    }

    public BlurredBackgroundDrawable setHasPadding(boolean hasPadding) {
        boundProps.hasPadding = hasPadding;
        return this;
    }

    @Override
    public boolean getPadding(@NonNull Rect padding) {
        padding.set(boundProps.padding, boundProps.padding, boundProps.padding, boundProps.padding);
        return boundProps.hasPadding;
    }

    public BlurredBackgroundDrawable setRadius(float radius) {
        Arrays.fill(boundProps.radii, radius);
        Arrays.fill(boundProps.shaderRadii, radius);
        boundProps.build();

        onBoundPropsChanged();
        return this;
    }

    public BlurredBackgroundDrawable setRadius(float topLeft, float topRight, float bottomRight, float bottomLeft) {
        // Keep the outline and RuntimeShader geometry in sync, including after reuse.
        setRadius(topLeft, topRight, bottomRight, bottomLeft, false);
        return this;
    }

    public void setRadius(float topLeft, float topRight, float bottomRight, float bottomLeft, boolean forceBottomZero) {
        boundProps.radii[0] = boundProps.radii[1] = topLeft;
        boundProps.radii[2] = boundProps.radii[3] = topRight;
        boundProps.radii[4] = boundProps.radii[5] = forceBottomZero ? 0 : bottomRight;
        boundProps.radii[6] = boundProps.radii[7] = forceBottomZero ? 0 : bottomLeft;
        boundProps.shaderRadii[0] = boundProps.shaderRadii[1] = topLeft;
        boundProps.shaderRadii[2] = boundProps.shaderRadii[3] = topRight;
        boundProps.shaderRadii[4] = boundProps.shaderRadii[5] = bottomRight;
        boundProps.shaderRadii[6] = boundProps.shaderRadii[7] = bottomLeft;
        boundProps.build();

        onBoundPropsChanged();
    }

    public BlurredBackgroundDrawable setThickness(int thickness) {
        boundProps.liquidThickness = thickness;
        onBoundPropsChanged();
        return this;
    }

    public void setIntensity(float intensity) {
        boundProps.liquidIntensity = intensity;
        onBoundPropsChanged();
    }

    public static final int ARROW_NONE = -1;
    public static final int ARROW_LEFT = 0;
    public static final int ARROW_TOP = 1;
    public static final int ARROW_RIGHT = 2;
    public static final int ARROW_BOTTOM = 3;

    /**
     * An arrow out of a side (a hint): the bounds hold it, the rect is {@code height} smaller on that side. The arrow is a
     * rounded square turned by 45°: its tip is rounded by {@code tipRadius}, it meets the edge with fillets of
     * {@code filletRadius}. {@code position} is where its axis is along the side (x for the top and the bottom), in the
     * coordinates of the bounds; it stays clear of the corners. For the liquid glass, the thickness of the lens should
     * not be over the radius of the tip, nor over the corners', or the lens breaks at their axes.
     */
    public BlurredBackgroundDrawable setArrow(int side, float position, float height, float tipRadius, float filletRadius) {
        final Props p = boundProps;
        if (p.arrowSide != side || p.arrowPosition != position || p.arrowHeight != height || p.arrowTipRadius != tipRadius || p.arrowFilletRadius != filletRadius) {
            p.arrowSide = side;
            p.arrowPosition = position;
            p.arrowHeight = height;
            p.arrowTipRadius = tipRadius;
            p.arrowFilletRadius = filletRadius;
            p.build();

            onBoundPropsChanged();
            invalidateSelf();
        }
        return this;
    }

    public BlurredBackgroundDrawable clearArrow() {
        return setArrow(ARROW_NONE, 0, 0, 0, 0);
    }

    public Rect getPaddedBounds() {
        return boundProps.boundsWithPadding;
    }

    public Path getPath() {
        return boundProps.path;
    }

    @Override
    protected final void onBoundsChange(@NonNull Rect bounds) {
        super.onBoundsChange(bounds);
        boundProps.bounds.set(bounds);
        boundProps.build();

        onBoundPropsChanged();
    }

    private void onBoundPropsChanged() {
        if (renderNodeImpl != null) {
            renderNodeImpl.onBoundPropsChanged();
        }
    }

    @Override
    protected void onSourceOffsetChange(float sourceOffsetX, float sourceOffsetY) {
        if (renderNodeImpl != null) {
            renderNodeImpl.invalidate();
        }
    }

    /* Xenon glass: the iOS 26/27 and advanced lenses of LiquidGlassEffect */

    private final RectF ios27PressBounds = new RectF();
    private float ios27PressX, ios27PressY, ios27PressProgress, ios27PressDissipation;
    private boolean fixedIos26Lens, followGlassStyleLens;
    private int requestedLiquidGlassSamplePadding;
    private Runnable effectReadyListener;

    public void setIos27Press(float progress, float dissipation, float x, float y,
                              float left, float top, float right, float bottom) {
        if (Build.VERSION.SDK_INT >= 36) return;
        if (ios27PressProgress == progress && ios27PressDissipation == dissipation
                && ios27PressX == x && ios27PressY == y
                && ios27PressBounds.left == left && ios27PressBounds.top == top
                && ios27PressBounds.right == right && ios27PressBounds.bottom == bottom) return;
        ios27PressProgress = progress;
        ios27PressDissipation = dissipation;
        ios27PressX = x;
        ios27PressY = y;
        ios27PressBounds.set(left, top, right, bottom);
        invalidateSelf();
    }

    /** Fixed iOS 26 control optics, whatever the glass style is. */
    public void setFixedIos26Lens() {
        fixedIos26Lens = true;
        setLiquidGlassEffectAllowed();
        invalidateDisplayList();
    }

    /** A control lens: iOS 26 optics, or the clear iOS 27 control while that style is on. */
    public void setFollowGlassStyleLens() {
        fixedIos26Lens = true;
        followGlassStyleLens = true;
        setLiquidGlassEffectAllowed();
        invalidateDisplayList();
    }

    /** Extra backdrop pixels for lenses whose refraction can cross the opposite edge. */
    public void setLiquidGlassSamplePadding(int padding) {
        padding = Math.max(0, padding);
        if (requestedLiquidGlassSamplePadding != padding) {
            requestedLiquidGlassSamplePadding = padding;
            invalidateDisplayList();
        }
    }

    public void setEffectReadyListener(Runnable listener) {
        effectReadyListener = listener;
    }

    private boolean usesIos27Glass() {
        return (!fixedIos26Lens || followGlassStyleLens) && isLiquidGlassEffectEnabled()
                && zxc.iconic.xenon.NekoConfig.ios27LiquidGlass;
    }

    /** The Xenon advanced glass has no color uniform: the tint is a soft overlay scaled by its slider. */
    private boolean usesAdvancedTintOverlay() {
        return !usesIos27Glass() && !fixedIos26Lens && isLiquidGlassEffectEnabled()
                && zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled();
    }

    private float blurAlphaFactor() {
        if (usesIos27Glass()) return followGlassStyleLens ? 0f : zxc.iconic.xenon.NekoConfig.getIos27GlassBlurOpacity();
        return usesAdvancedTintOverlay()
                ? Math.max(0f, Math.min(1f, zxc.iconic.xenon.NekoConfig.getGlassAlphaPercent() / 100f)) : 1f;
    }

    private float sourceScaleX = 1f, sourceScaleY = 1f, sourceTranslationX, sourceTranslationY;

    /** The surface's Canvas deformation, in this drawable's local coordinates. */
    public boolean setSourceTransform(float scaleX, float scaleY, float translationX, float translationY) {
        if (sourceScaleX == scaleX && sourceScaleY == scaleY
                && sourceTranslationX == translationX && sourceTranslationY == translationY) {
            return false;
        }
        sourceScaleX = scaleX;
        sourceScaleY = scaleY;
        sourceTranslationX = translationX;
        sourceTranslationY = translationY;
        onSourceOffsetChange(getSourceOffsetX(), getSourceOffsetY());
        return true;
    }

    public BlurredBackgroundColorProvider getColorProvider() {
        return colorProvider;
    }

    /* for LiquidGlassInputGroup, which draws several of them as one union */

    float[] getRadiiInternal() {
        return boundProps.radii;
    }

    int getBackgroundColorInternal() {
        checkThemeColors();
        checkGlassSettings();
        return backgroundColor;
    }

    int getShadowColorInternal() {
        return shadowColor;
    }

    float getShadowRadiusInternal() {
        return shadowLayerRadius;
    }

    float getLiquidIndexInternal() {
        return boundProps.liquidIndex;
    }

    public GlassSource getSource() {
        return source;
    }

    public GlassSource getUnwrappedSource() {
        return unwrap(source);
    }

    private static GlassSource unwrap(GlassSource source) {
        while (source instanceof GlassSourceWrapped) {
            source = ((GlassSourceWrapped) source).getSource();
        }
        return source;
    }



    /* Colors */

    private BlurredBackgroundColorProvider colorProvider;
    private int shadowColor, backgroundColor, strokeColorTop, strokeColorBottom, outlineShadowColor, outlineColor;
    private float outlineWidth;
    // the drawable's own shadow, back when a theme no longer overrides it
    private float defaultShadowRadius = -1, defaultShadowDx, defaultShadowDy;


    public BlurredBackgroundDrawable setColorProvider(BlurredBackgroundColorProvider colorProvider) {
        this.colorProvider = colorProvider;
        if (defaultShadowRadius < 0) {
            defaultShadowRadius = shadowLayerRadius;
            defaultShadowDx = shadowLayerDx;
            defaultShadowDy = shadowLayerDy;
        }
        updateColors();

        if (colorProvider instanceof BlurredBackgroundProvider) {
            BlurredBackgroundProvider provider = (BlurredBackgroundProvider) colorProvider;
            setStrokeWidth(provider.getStrokeWidthTop(), provider.getStrokeWidthBottom());
            setShadowParams(provider.getShadowRadius(), provider.getShadowDx(), provider.getShadowDy());
        }
        return this;
    }

    private int outsetX, outsetY;

    public BlurredBackgroundDrawable setOutset(int dx, int dy) {
        this.outsetX = dx;
        this.outsetY = dy;

        return this;
    }

    public int getOutsetX() {
        return Math.max(outsetX, getOpticalCapturePadding());
    }

    public int getOutsetY() {
        return Math.max(outsetY, getOpticalCapturePadding());
    }

    private int getOpticalCapturePadding() {
        int padding = requestedLiquidGlassSamplePadding;
        if (usesIos27Glass()) {
            final Rect bounds = boundProps.boundsWithPadding;
            padding = Math.max(padding, dp(zxc.iconic.xenon.NekoConfig.getIos27GlassSamplePaddingDp(
                    Math.min(bounds.width(), bounds.height()) / org.telegram.messenger.AndroidUtilities.density)));
        }
        return padding;
    }

    private int themeGeneration = org.telegram.ui.ActionBar.ThemeBind.generation();

    /**
     * Called at the start of draw: drawables held in fields and drawn manually (not a view background) are not reached by
     * the theme dispatcher, so they refresh their colors themselves once per theme update.
     */
    private void checkThemeColors() {
        final int generation = org.telegram.ui.ActionBar.ThemeBind.generation();
        if (themeGeneration != generation) {
            themeGeneration = generation;
            try {
                updateColors();
            } catch (Exception e) {
                org.telegram.messenger.FileLog.e(e);
            }
        }
    }

    @Override
    public void updateColors() {
        themeGeneration = org.telegram.ui.ActionBar.ThemeBind.generation();
        if (colorProvider == null) return;
        if (colorProvider instanceof BlurredBackgroundColorProviderThemed) {
            ((BlurredBackgroundColorProviderThemed) colorProvider).updateColors();
        }

        backgroundColor = colorProvider.getBackgroundColor();
        shadowColor = colorProvider.getShadowColor();
        strokeColorTop = colorProvider.getStrokeColorTop();
        strokeColorBottom = colorProvider.getStrokeColorBottom();
        // the outline and the shadow may follow the theme too (e.g. compact mode's glass)
        outlineShadowColor = colorProvider.getOutlineShadowColor();
        outlineColor = colorProvider.getOutlineColor();
        outlineWidth = colorProvider.getOutlineWidth();
        if (colorProvider instanceof BlurredBackgroundProvider) {
            final BlurredBackgroundProvider provider = (BlurredBackgroundProvider) colorProvider;
            setShadowParams(provider.getShadowRadius(), provider.getShadowDx(), provider.getShadowDy());
        } else if (colorProvider.getShadowRadiusOverride() >= 0) {
            setShadowParams(colorProvider.getShadowRadiusOverride(), 0, colorProvider.getShadowDyOverride());
        } else if (defaultShadowRadius >= 0) {
            setShadowParams(defaultShadowRadius, defaultShadowDx, defaultShadowDy);
        }
        rimFromColors = null;
        if (renderNodeImpl != null) {
            renderNodeImpl.onColorsChanged();
        }
    }



    /* Rim */

    private final GlassRimRenderer rimRenderer = new GlassRimRenderer();
    @Nullable private GlassRim rim;
    @Nullable private GlassRim rimFromColors;
    private float lightAngle = GlassRim.LIGHT_TOP;

    /** A rim of its own (e.g. {@link GlassRim#qrBig()}); null for the crescents and the outline of the color provider. */
    public BlurredBackgroundDrawable setRim(@Nullable GlassRim rim) {
        this.rim = rim;
        invalidateSelf();
        return this;
    }

    /** Where the light of the color provider's rim comes from, see {@link GlassRim#lightAngle}. */
    public BlurredBackgroundDrawable setLightAngle(float lightAngle) {
        if (this.lightAngle != lightAngle) {
            this.lightAngle = lightAngle;
            rimFromColors = null;
            invalidateSelf();
        }
        return this;
    }

    private boolean evenRim;

    /** The stroke colors as an even stroke along the whole edge, not the crescents (a hint: its arrow has no top). */
    public BlurredBackgroundDrawable setEvenRim(boolean evenRim) {
        if (this.evenRim != evenRim) {
            this.evenRim = evenRim;
            rimFromColors = null;
            invalidateSelf();
        }
        return this;
    }

    private GlassRim getRim() {
        if (rim != null) {
            return rim;
        }
        if (rimFromColors == null) {
            rimFromColors = evenRim
                ? GlassRim.evenOf(
                    boundProps.strokeWidthTop, strokeColorTop,
                    boundProps.strokeWidthBottom, strokeColorBottom,
                    outlineWidth, outlineColor)
                : GlassRim.of(lightAngle,
                    boundProps.strokeWidthTop, strokeColorTop,
                    boundProps.strokeWidthBottom, strokeColorBottom,
                    outlineWidth, outlineColor);
        }
        return rimFromColors;
    }

    private final Runnable onFlatRimReady = this::invalidateSelf;

    private void drawRim(Canvas canvas, float alpha) {
        GlassRim edge;
        if (!org.telegram.messenger.SharedConfig.chatBlurEnabled()
                || !org.telegram.messenger.LiteMode.isEnabled(org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS)) {
            if (!liquidGlassEffectAllowed && !flatRimEnabled && rim == null) return;
            Rect bounds = boundProps.boundsWithPadding;
            if (!boundProps.hasArrow() && rimRenderer.drawFlatEdge(canvas, bounds.left, bounds.top,
                    bounds.right, bounds.bottom, boundProps.radii, alpha, onFlatRimReady)) return;
            edge = rimRenderer.configuredRim();
            if (edge == null) return;
            if (rim != null) edge = rim;
        } else {
            if (zxc.iconic.xenon.NekoConfig.disableGlassGlare || !zxc.iconic.xenon.NekoConfig.strokeOnViews) return;
            edge = getRim();
        }
        final Rect r = boundProps.boundsWithPadding;
        if (boundProps.hasArrow()) {
            rimRenderer.drawPath(canvas, boundProps.path, boundProps.shapeKey, r.left, r.top, r.right, r.bottom, edge, alpha);
        } else {
            rimRenderer.draw(canvas, r.left, r.top, r.right, r.bottom, boundProps.radii, edge, alpha);
        }
    }



    /* Bound Props */

    private final Props boundProps = new Props();

    private static class Props {
        final Rect bounds = new Rect();
        final float[] radii = new float[8];
        final float[] shaderRadii = new float[8];
        int padding;
        boolean hasPadding;

        int liquidThickness;
        // Negative means follow the user's setting; an explicit zero disables refraction.
        float liquidIntensity = -1f;
        float liquidIndex = 1.5f;

        float strokeWidthTop;
        float strokeWidthBottom;

        final Path path = new Path();
        boolean radiiAreSame = true;
        final Rect boundsWithPadding = new Rect();

        int arrowSide = ARROW_NONE;
        float arrowPosition, arrowHeight, arrowTipRadius, arrowFilletRadius;
        /** The rect without the arrow. */
        final RectF body = new RectF();
        /** The arrow along its side, from the side's start (see {@link #buildArrowPath}); half its width at the edge. */
        float arrowAxis, arrowHalfBase;
        /** The space along the side from the arrow to the corners. */
        float arrowFreeStart, arrowFreeEnd;
        /** What the shape with the arrow depends on, for the baked rim. */
        long shapeKey;
        private final Matrix arrowMatrix = new Matrix();
        private final RectF arrowOval = new RectF();
        private final float[] arrowRadii = new float[4];

        boolean hasArrow() {
            return arrowSide != ARROW_NONE && arrowHeight > 0;
        }

        void build() {
            radiiAreSame = RadiiUtils.radiiAreSame(radii);

            boundsWithPadding.set(bounds);
            boundsWithPadding.inset(padding, padding);
            body.set(boundsWithPadding);

            path.rewind();
            if (hasArrow()) {
                buildArrowPath();
            } else {
                path.addRoundRect(
                    boundsWithPadding.left,
                    boundsWithPadding.top,
                    boundsWithPadding.right,
                    boundsWithPadding.bottom,
                    radii, Path.Direction.CW);
            }
            path.close();
        }

        /**
         * The rect with the arrow, built with its side on top (the side along x, the arrow up) and turned into place.
         * The geometry is the shader's one (liquid_glass_shader.agsl, sdArrowEdge).
         */
        private void buildArrowPath() {
            final boolean vertical = arrowSide == ARROW_LEFT || arrowSide == ARROW_RIGHT;
            switch (arrowSide) {
                case ARROW_LEFT: body.left += arrowHeight; break;
                case ARROW_TOP: body.top += arrowHeight; break;
                case ARROW_RIGHT: body.right -= arrowHeight; break;
                default: body.bottom -= arrowHeight; break;
            }
            final float w = vertical ? body.height() : body.width();
            final float h = vertical ? body.width() : body.height();
            // the corners as they are with the side on top: top-left, top-right, bottom-right, bottom-left
            final int first;
            switch (arrowSide) {
                case ARROW_LEFT: first = 3; break;
                case ARROW_TOP: first = 0; break;
                case ARROW_RIGHT: first = 1; break;
                default: first = 2; break;
            }
            final float maxRadius = Math.max(0, Math.min(w, h) / 2f);
            for (int i = 0; i < 4; i++) {
                arrowRadii[i] = Math.min(radii[((first + i) % 4) * 2], maxRadius);
            }
            final float rTL = arrowRadii[0], rTR = arrowRadii[1], rBR = arrowRadii[2], rBL = arrowRadii[3];
            final float ah = arrowHeight;
            final float rt = Math.min(arrowTipRadius, ah);
            final float rf = arrowFilletRadius;
            final float S = (float) Math.sqrt(0.5);
            final float SQ2m1 = (float) Math.sqrt(2) - 1;
            arrowHalfBase = ah + (rt + rf) * SQ2m1;

            float ax;
            switch (arrowSide) {
                case ARROW_LEFT: ax = body.bottom - arrowPosition; break;
                case ARROW_TOP: ax = arrowPosition - body.left; break;
                case ARROW_RIGHT: ax = arrowPosition - body.top; break;
                default: ax = body.right - arrowPosition; break;
            }
            final float minAx = rTL + arrowHalfBase, maxAx = w - rTR - arrowHalfBase;
            ax = minAx <= maxAx ? MathUtils.clamp(ax, minAx, maxAx) : w / 2f;
            arrowAxis = ax;
            arrowFreeStart = ax - rTL;
            arrowFreeEnd = w - rTR - ax;

            path.moveTo(rTL, 0);
            // the fillet, the side up to the tip, the tip, the side down, the fillet
            final float cf = arrowHalfBase;
            arrowOval.set(ax - cf - rf, -2 * rf, ax - cf + rf, 0);
            path.arcTo(arrowOval, 90, -45, false);
            arrowOval.set(ax - rt, -ah, ax + rt, -ah + 2 * rt);
            path.arcTo(arrowOval, 225, 90, false);
            arrowOval.set(ax + cf - rf, -2 * rf, ax + cf + rf, 0);
            path.arcTo(arrowOval, 135, -45, false);
            corner(w - rTR * 2, 0, rTR, 270);
            corner(w - rBR * 2, h - rBR * 2, rBR, 0);
            corner(0, h - rBL * 2, rBL, 90);
            corner(0, 0, rTL, 180);

            switch (arrowSide) {
                case ARROW_LEFT: arrowMatrix.setRotate(-90); arrowMatrix.postTranslate(body.left, body.bottom); break;
                case ARROW_TOP: arrowMatrix.setTranslate(body.left, body.top); break;
                case ARROW_RIGHT: arrowMatrix.setRotate(90); arrowMatrix.postTranslate(body.right, body.top); break;
                default: arrowMatrix.setRotate(180); arrowMatrix.postTranslate(body.right, body.bottom); break;
            }
            path.transform(arrowMatrix);

            long k = 0xcbf29ce484222325L;
            k = mix(k, arrowSide);
            k = mix(k, Math.round(w * 4));
            k = mix(k, Math.round(h * 4));
            k = mix(k, Math.round(ax * 4));
            k = mix(k, Math.round(ah * 4));
            k = mix(k, Math.round(rt * 4));
            k = mix(k, Math.round(rf * 4));
            for (float r : arrowRadii) {
                k = mix(k, Math.round(r * 4));
            }
            // the subpixel position of the body in the bounds
            k = mix(k, Math.round((body.left - boundsWithPadding.left) * 4));
            k = mix(k, Math.round((body.top - boundsWithPadding.top) * 4));
            shapeKey = k;
        }

        private void corner(float left, float top, float r, float startAngle) {
            if (r <= 0) {
                // a sharp corner is the corner of its oval
                path.lineTo(left, top);
                return;
            }
            arrowOval.set(left, top, left + r * 2, top + r * 2);
            path.arcTo(arrowOval, startAngle, 90, false);
        }

        private static long mix(long k, int v) {
            k ^= v;
            return k * 0x100000001b3L;
        }

        /** The direction out of the body on the arrow's side, x and y. */
        float arrowDirX() {
            return arrowSide == ARROW_LEFT ? -1 : arrowSide == ARROW_RIGHT ? 1 : 0;
        }

        float arrowDirY() {
            return arrowSide == ARROW_TOP ? -1 : arrowSide == ARROW_BOTTOM ? 1 : 0;
        }

        /** The point of the edge on the arrow's axis, in the coordinates of the bounds. */
        float arrowAxisX() {
            switch (arrowSide) {
                case ARROW_LEFT: return body.left;
                case ARROW_RIGHT: return body.right;
                case ARROW_TOP: return body.left + arrowAxis;
                default: return body.right - arrowAxis;
            }
        }

        float arrowAxisY() {
            switch (arrowSide) {
                case ARROW_TOP: return body.top;
                case ARROW_BOTTOM: return body.bottom;
                case ARROW_RIGHT: return body.top + arrowAxis;
                default: return body.bottom - arrowAxis;
            }
        }

        void drawShadows(Canvas canvas, Paint paint, boolean useInAppKeyboardOptimization) {
            if (useInAppKeyboardOptimization && !hasArrow()) {
                final float bottom = MathUtils.clamp(boundsWithPadding.top + radii[0] * 2,
                        boundsWithPadding.top, boundsWithPadding.bottom);

                canvas.save();
                canvas.clipRect(bounds.left, bounds.top, bounds.right, bottom);
                canvas.drawRoundRect(boundsWithPadding.left, boundsWithPadding.top,
                        boundsWithPadding.right, bottom, radii[0], radii[0], paint);
                canvas.restore();
            } else {
                draw(canvas, paint);
            }
        }

        void draw(Canvas canvas, Paint paint) {
            if (radiiAreSame && !hasArrow()) {
                canvas.drawRoundRect(
                    boundsWithPadding.left,
                    boundsWithPadding.top,
                    boundsWithPadding.right,
                    boundsWithPadding.bottom,
                    radii[0], radii[0], paint);
            } else {
                canvas.drawPath(path, paint);
            }
        }
    }



    /* Outline */

    private ViewOutlineProvider viewOutlineProvider;

    public ViewOutlineProvider getViewOutlineProvider() {
        if (viewOutlineProvider == null) {
            viewOutlineProvider = new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    BlurredBackgroundDrawable.this.getOutline(outline);
                }
            };
        }
        return viewOutlineProvider;
    }

    @Override
    public void getOutline(@NonNull Outline outline) {
        if (boundProps.hasArrow()) {
            // a path with the fillets is not convex: before Android 11 the outline is the rect alone
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                outline.setPath(boundProps.path);
            } else {
                final RectF body = boundProps.body;
                outline.setRoundRect((int) body.left, (int) body.top, (int) body.right, (int) body.bottom, boundProps.radii[0]);
            }
            return;
        }
        BlurredBackgroundDrawable.getOutline(outline, boundProps.boundsWithPadding, boundProps.radii);
    }

    private static Path tmpPath = new Path();
    private static void getOutline(Outline outline, Rect rect, float[] radii) {
        final boolean radiiAreSame = RadiiUtils.radiiAreSame(radii);
        if (radiiAreSame) {
            outline.setRoundRect(rect, Math.min(radii[0], Math.min(rect.width(), rect.height()) / 2f));
        } else {
            if (tmpPath == null) {
                tmpPath = new Path();
            } else {
                tmpPath.rewind();
            }
            tmpPath.addRoundRect(
                rect.left, rect.top,
                rect.right, rect.bottom,
                radii, Path.Direction.CW
            );
            outline.setConvexPath(tmpPath);
        }
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {

    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }



    /* Shadow and stroke params */

    private boolean inAppKeyboardOptimization;

    public void enableInAppKeyboardOptimization() {
        inAppKeyboardOptimization = true;
    }

    private float shadowLayerRadius;
    private float shadowLayerDx;
    private float shadowLayerDy;
    private float shadowAlpha = 1.0f;

    public void setShadowParams(float radius, float dx, float dy) {
        shadowLayerRadius = radius;
        shadowLayerDx = dx;
        shadowLayerDy = dy;
    }

    public void setShadowAlpha(float alpha) {
        shadowAlpha = alpha;
    }

    public void setStrokeWidth(float strokeWidthTop, float strokeWidthBottom) {
        boundProps.strokeWidthTop = strokeWidthTop;
        boundProps.strokeWidthBottom = strokeWidthBottom;
        rimFromColors = null;
    }



    /* Liquid glass and the glass settings */

    private boolean liquidGlassEffectAllowed;
    private boolean flatRimEnabled;

    /** A static chat surface can have a rim without a refractive source. */
    public void setFlatRimEnabled(boolean enabled) {
        if (flatRimEnabled == enabled) return;
        flatRimEnabled = enabled;
        invalidateSelf();
    }

    private int glassSettingsGeneration = GlassEngine.getGlassSettingsGenerationId();

    /** The screen wants the liquid glass here: it is drawn while the glass settings have it on (Android 13+). */
    public void setLiquidGlassEffectAllowed() {
        if (!liquidGlassEffectAllowed) {
            liquidGlassEffectAllowed = true;
            implInvalidated = true;
        }
    }

    private boolean isLiquidGlassEffectEnabled() {
        return liquidGlassEffectAllowed && getGlassSettings().isBlurEnabled && getGlassSettings().isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33;
    }

    GlassSource getGroupSource() {
        checkGlassSettings();
        return pickSource();
    }

    private GlassSource pickSource() {
        if (!getGlassSettings().isBlurEnabled) {
            return staticSource;
        }
        return isLiquidGlassEffectEnabled() ? glassSource : frostedSource;
    }

    @Override
    protected void onGlassSettingsChanged(GlassSettings glassSettings) {
        implInvalidated = true;
        // the tint depends on them too
        updateColors();
        invalidateSelf();
    }

    /** Drawables drawn by hand are not reached by the engine: they see a change of the settings when drawn. */
    private int tintSignature = -1;

    private void checkGlassSettings() {
        // Tint sliders do not toggle GlassSettings.isLiquidGlassEnabled. Refresh
        // cached provider colors even when the underlying source stays the same.
        int signature = zxc.iconic.xenon.NekoConfig.getGlassTintPercent()
                | (zxc.iconic.xenon.NekoConfig.ios27LiquidGlass ? 128 : 0)
                | (zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled() ? 256 : 0)
                | (org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.isBlackWhiteTintEnabled() ? 512 : 0);
        if (signature != tintSignature) {
            tintSignature = signature;
            updateColors();
        }
        final int generation = GlassEngine.getGlassSettingsGenerationId();
        if (glassSettingsGeneration != generation) {
            glassSettingsGeneration = generation;
            setGlassSettings(GlassEngine.getCurrentGlassSettings());
        }
    }



    /* Display list (the render node implementation records, the others draw directly) */

    private boolean drawnInGroup;

    void onDrawnInGroup() {
        if (!drawnInGroup) {
            drawnInGroup = true;
            // The first independent draw must rebuild even if its old nodes survived the union.
            invalidateDisplayList();
        }
    }

    @Override
    public boolean shouldHaveDisplayList() {
        return resolveImpl() == renderNodeImpl && renderNodeImpl != null;
    }

    @Override
    public void buildDisplayList() {
        if (!drawnInGroup) updateDisplayList();
    }

    @Override
    public boolean hasDisplayList() {
        // Keep contributing bounds to the engine without requiring an unused individual recording.
        return drawnInGroup || resolveImpl() != renderNodeImpl || renderNodeImpl == null || renderNodeImpl.hasDisplayList();
    }

    public void updateDisplayList() {
        drawnInGroup = false;
        if (resolveImpl() == renderNodeImpl && renderNodeImpl != null) {
            renderNodeImpl.record();
        }
    }

    /** Records the glass again on its next draw, e.g. when what is behind it changed without a scroll. */
    public void invalidateDisplayList() {
        if (renderNodeImpl != null) {
            renderNodeImpl.invalidate();
        }
    }

    @Override
    protected void onAlphaChanged(int oldAlpha, int alpha) {
        if (renderNodeImpl != null) {
            renderNodeImpl.setAlpha(alpha / 255f);
        }
    }



    /* Drawing */

    @Override
    public void draw(@NonNull Canvas canvas) {
        drawnInGroup = false;
        checkThemeColors();
        checkGlassSettings();
        if (boundProps.boundsWithPadding.isEmpty()) {
            return;
        }

        Impl impl = resolveImpl();
        GlassSource drawn = source;
        if (impl == renderNodeImpl && !canvas.isHardwareAccelerated()) {
            // a capture into a bitmap: the source's own fallback, drawn as such a source is drawn
            drawn = softwareSource(getUnwrappedSource());
            impl = directImpl(drawn);
        }
        impl.draw(canvas, drawn);
        if (!(impl == renderNodeImpl && usesIos27Glass())) {
            drawRim(canvas, getAlpha() / 255f);
        }
    }

    private static GlassSource softwareSource(GlassSource source) {
        source = unwrap(source);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && source instanceof GlassSourceRenderNode) {
            final GlassSource fallback = ((GlassSourceRenderNode) source).getFallbackSource();
            return fallback != null ? unwrap(fallback) : source;
        }
        return source;
    }

    private Impl impl;
    private boolean implInvalidated = true;
    private GlassSource resolvedFor;
    private boolean resolvedOpaque;

    private final ImplColor colorImpl = new ImplColor();
    private ImplBitmap bitmapImpl;
    private ImplCanvas canvasImpl;
    // typed as Impl: the render node one is only loaded on Android 10+
    private Impl renderNodeImpl;

    /**
     * The implementation for the source as it is now: a wrapped source may change, a tint may become opaque (the glass
     * without blur), the liquid glass may be switched on or off.
     */
    private Impl resolveImpl() {
        if (implInvalidated) {
            final GlassSource picked = pickSource();
            if (source != picked) {
                source = picked;
                invalidateDisplayList();
            }
        }
        final GlassSource unwrapped = getUnwrappedSource();
        final boolean opaque = Color.alpha(backgroundColor) == 255;
        if (impl == null || implInvalidated || resolvedFor != unwrapped || resolvedOpaque != opaque) {
            implInvalidated = false;
            resolvedFor = unwrapped;
            resolvedOpaque = opaque;

            final Impl newImpl;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && source instanceof BlurredBackgroundDrawableViewFactory.DrawableOwner
                    && !(unwrapped instanceof GlassSourceColor) && !(unwrapped instanceof GlassSourceBitmap)) {
                // the source records into its drawables and tells them when to record again
                if (renderNodeImpl == null) {
                    renderNodeImpl = createRenderNodeImpl();
                }
                newImpl = renderNodeImpl;
            } else {
                newImpl = directImpl(unwrapped);
            }
            if (renderNodeImpl != null) {
                renderNodeImpl.setLiquidGlassEnabled(newImpl == renderNodeImpl && isLiquidGlassEffectEnabled());
            }
            if (impl != newImpl && impl != null) {
                impl.discard();
            }
            impl = newImpl;
        }
        return impl;
    }

    /** The implementation drawing the source directly. */
    private Impl directImpl(GlassSource source) {
        source = unwrap(source);
        if (Color.alpha(backgroundColor) == 255 || source instanceof GlassSourceColor) {
            return colorImpl;
        }
        if (source instanceof GlassSourceBitmap) {
            if (bitmapImpl == null) {
                bitmapImpl = new ImplBitmap();
            }
            return bitmapImpl;
        }
        if (canvasImpl == null) {
            canvasImpl = new ImplCanvas();
        }
        return canvasImpl;
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private Impl createRenderNodeImpl() {
        final Impl impl = new ImplRenderNode();
        impl.setClipToOutline(clipToOutline);
        impl.setAlpha(getAlpha() / 255f);
        impl.onBoundPropsChanged();
        return impl;
    }

    private abstract static class Impl {
        abstract void draw(Canvas canvas, GlassSource source);

        void discard() {

        }

        /* The render node implementation's own */

        void setClipToOutline(boolean clipToOutline) {

        }

        void setAlpha(float alpha) {

        }

        void invalidate() {

        }

        boolean hasDisplayList() {
            return true;
        }

        void record() {

        }

        void setLiquidGlassEnabled(boolean enabled) {

        }

        void onBoundPropsChanged() {

        }

        void onColorsChanged() {

        }
    }

    /** An opaque tint or a color source: the fill and the shadow as a nine-patch, baked once per color. */
    private final class ImplColor extends Impl {
        private final Blur3HashImpl hashBuilder = new Blur3HashImpl();
        private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect ninePatchPadding = new Rect();
        private NinePatchDrawable ninePatch;
        private long ninePatchHash;
        private final Bitmap[] ninePatchRef = new Bitmap[1];

        @Override
        void draw(Canvas canvas, GlassSource source) {
            final GlassSource unwrapped = unwrap(source);
            final int sourceColor = Color.alpha(backgroundColor) != 255 && unwrapped instanceof GlassSourceColor
                ? ((GlassSourceColor) unwrapped).getColor() : 0;
            drawFill(canvas, ColorUtils.compositeColors(backgroundColor, sourceColor));
        }

        /** The fill (may be transparent: the shadow alone) in the shape. */
        void drawFill(Canvas canvas, int fillColor) {
            if (Color.alpha(fillColor) == 0 && Color.alpha(shadowColor) == 0) {
                return;
            }
            if (boundProps.hasArrow()) {
                // not sliceable: the path with its shadow
                final float alpha = getAlpha() / 255f;
                arrowPaint.setColor(Theme.multAlpha(fillColor, alpha));
                final int shadow = Theme.multAlpha(shadowColor, alpha * shadowAlpha);
                if (Color.alpha(shadow) != 0) {
                    arrowPaint.setShadowLayer(shadowLayerRadius, shadowLayerDx, shadowLayerDy, shadow);
                } else {
                    arrowPaint.clearShadowLayer();
                }
                canvas.drawPath(boundProps.path, arrowPaint);
                return;
            }
            final NinePatchDrawable ninePatch = check(fillColor);
            final Rect b = boundProps.boundsWithPadding;
            ninePatch.setBounds(
                b.left - ninePatchPadding.left,
                b.top - ninePatchPadding.top,
                b.right + ninePatchPadding.right,
                b.bottom + ninePatchPadding.bottom
            );
            ninePatch.setAlpha(getAlpha());
            ninePatch.draw(canvas);
        }

        /** The fill (may be transparent) with the shadow, for the current radii and shadow. */
        NinePatchDrawable check(int fillColor) {
            hashBuilder.start();
            hashBuilder.add(fillColor);
            hashBuilder.add(shadowColor);
            hashBuilder.add(boundProps.radii);
            hashBuilder.addF(shadowLayerRadius);
            hashBuilder.addF(shadowLayerDx);
            hashBuilder.addF(shadowLayerDy);
            final long hash = hashBuilder.get();

            if (ninePatch == null || ninePatchHash != hash) {
                ninePatchHash = hash;
                final int colorHint = Color.alpha(fillColor) == 255 ? fillColor : NinePatchBuilder.NO_COLOR;
                ninePatch = NinePatchBuilder.createNinePatch(
                    ninePatchRef,
                    fillColor,
                    boundProps.radii,
                    shadowLayerRadius,
                    shadowColor,
                    shadowLayerDx,
                    shadowLayerDy,
                    colorHint
                );
                ninePatch.getPadding(ninePatchPadding);
            }
            return ninePatch;
        }
    }

    /** A bitmap source: its shader in the shape, over the shadow of a transparent nine-patch. */
    private final class ImplBitmap extends Impl {
        private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix shaderMatrix = new Matrix();
        private WeakReference<Bitmap> bitmapInShader = new WeakReference<>(null);
        private @Nullable BitmapShader bitmapShader;

        {
            bitmapPaint.setFilterBitmap(true);
        }

        @Override
        void draw(Canvas canvas, GlassSource s) {
            final GlassSourceBitmap source = (GlassSourceBitmap) unwrap(s);
            final int alpha = getAlpha();
            final Bitmap newBitmap = source.getBitmap();
            if (newBitmap != bitmapInShader.get()) {
                bitmapInShader = new WeakReference<>(newBitmap);
                if (newBitmap != null && !newBitmap.isRecycled()) {
                    bitmapShader = new BitmapShader(newBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                    bitmapPaint.setShader(bitmapShader);
                } else {
                    bitmapShader = null;
                    bitmapPaint.setShader(null);
                }
            }

            if (Color.alpha(shadowColor) > 0) {
                colorImpl.drawFill(canvas, 0);
            }

            if (bitmapShader != null && newBitmap != null && !newBitmap.isRecycled() && alpha > 0) {
                shaderMatrix.set(source.getMatrix());
                shaderMatrix.postTranslate(-getSourceOffsetX(), -getSourceOffsetY());
                bitmapShader.setLocalMatrix(shaderMatrix);
                bitmapPaint.setAlpha(alpha);
                boundProps.draw(canvas, bitmapPaint);
            }

            final int backgroundColor = Theme.multAlpha(BlurredBackgroundDrawable.this.backgroundColor, alpha / 255f);
            if (Color.alpha(backgroundColor) > 0) {
                fillPaint.setColor(backgroundColor);
                boundProps.draw(canvas, fillPaint);
            }
        }
    }

    /** Any source: drawn into the shape on every draw, under the tint. */
    private final class ImplCanvas extends Impl {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        {
            shadowPaint.setColor(0);
        }

        @Override
        void draw(Canvas canvas, GlassSource source) {
            final int alpha = getAlpha();
            if (alpha == 0) {
                return;
            }

            final int backgroundColor = Theme.multAlpha(BlurredBackgroundDrawable.this.backgroundColor, alpha / 255f);
            if (Color.alpha(shadowColor) > 0 && alpha == 255 && shadowAlpha > 0) {
                shadowPaint.setShadowLayer(shadowLayerRadius, shadowLayerDx, shadowLayerDy, Theme.multAlpha(shadowColor, shadowAlpha));
                boundProps.drawShadows(canvas, shadowPaint, inAppKeyboardOptimization);
            }

            final Rect b = boundProps.boundsWithPadding;
            final float sL = b.left + getSourceOffsetX();
            final float sT = b.top + getSourceOffsetY();
            final float sR = b.right + getSourceOffsetX();
            final float sB = b.bottom + getSourceOffsetY();

            final boolean needSaveLayer = alpha != 255;
            if (needSaveLayer) {
                canvas.saveLayerAlpha(b.left, b.top, b.right, b.bottom, alpha);
            }

            canvas.save();
            canvas.clipPath(boundProps.path);
            canvas.translate(b.left, b.top);
            canvas.translate(-sL, -sT);
            source.draw(canvas, sL, sT, sR, sB);
            canvas.restore();

            if (Color.alpha(backgroundColor) > 0) {
                fillPaint.setColor(backgroundColor);
                boundProps.draw(canvas, fillPaint);
            }

            if (needSaveLayer) {
                canvas.restore();
            }
        }
    }

    /**
     * A source that keeps track of its drawables (Android 10+): recorded into a render node, recorded again when the
     * source, the bounds, the position or the colors change. The liquid glass effect works on the recorded source.
     */
    @RequiresApi(api = Build.VERSION_CODES.Q)
    private final class ImplRenderNode extends Impl {
        // a 1dp blur in the design
        private final float OUTLINE_SHADOW_RADIUS = dpf2(0.55f);

        private final Outline outline = new Outline();
        private final Rect outlineRect = new Rect();
        private final RenderNode renderNode = new RenderNode("BlurredNode");
        private final RenderNode renderNodeFill = new RenderNode("BlurredFill");
        private final Paint paintShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private LiquidGlassEffect liquidGlassEffect;
        private boolean liquidGlassEnabled;
        private boolean invalidated = true;
        private boolean clipToOutline = true;
        private final RectF sourceBounds = new RectF();
        /** Pixels of the source past each edge, for the Xenon lenses: their refraction crosses the edge. */
        private int samplePadding;
        private float recordedBlurOpacity = Float.NaN;
        private int surfaceWidth, surfaceHeight, surfaceTint;
        private boolean surfaceHasFill;
        private int ios27Revision = -1;
        private boolean ios27Dark;

        private final Runnable onShadersReady = () -> {
            invalidated = true;
            if (effectReadyListener != null) {
                effectReadyListener.run();
            } else {
                invalidateSelf();
            }
        };

        /** How much the lens is downsampled: as the source is. */
        private int getLensDownsample() {
            if (liquidGlassEffect == null || Build.VERSION.SDK_INT < 33 || !liquidGlassEffect.supportsDownsample()
                    || !(source instanceof GlassFadeBlurredDrawable.GlassFadeDownsampledSource)) {
                return 1;
            }
            final GlassFadeBlurredDrawable.GlassFadeDownsampledSource downsampled = (GlassFadeBlurredDrawable.GlassFadeDownsampledSource) source;
            if (!downsampled.isDownsampledSourceSupported()) {
                return 1;
            }
            return Math.max(downsampled.getDownsample(), 1);
        }

        ImplRenderNode() {
            renderNode.setClipToOutline(true);
            renderNode.setClipToBounds(true);
            paintShadow.setColor(0);
        }

        /** The iOS 27 shader draws the edge itself, past the outline. */
        private boolean shaderOwnsEdge() {
            return Build.VERSION.SDK_INT >= 33 && usesIos27Glass() && !followGlassStyleLens
                && liquidGlassEffect != null && liquidGlassEffect.hasRefractionShader();
        }

        private void updateClip() {
            final boolean shaderOwnsEdge = shaderOwnsEdge();
            // the arrow's path is not an outline every Android clips by: the canvas clips it
            renderNode.setClipToOutline(clipToOutline && !boundProps.hasArrow() && !shaderOwnsEdge);
            renderNode.setClipToBounds(!shaderOwnsEdge);
        }

        @Override
        void setClipToOutline(boolean clipToOutline) {
            this.clipToOutline = clipToOutline;
            updateClip();
        }

        @Override
        void setAlpha(float alpha) {
            renderNode.setAlpha(alpha);
        }

        @Override
        void invalidate() {
            invalidated = true;
        }

        @Override
        boolean hasDisplayList() {
            return renderNode.hasDisplayList() && renderNodeFill.hasDisplayList();
        }

        @Override
        void setLiquidGlassEnabled(boolean enabled) {
            if (enabled == liquidGlassEnabled || Build.VERSION.SDK_INT < 33) {
                return;
            }
            liquidGlassEnabled = enabled;
            liquidGlassEffect = null;
            renderNodeFill.setRenderEffect(null);
            updateClip();
            invalidated = true;
        }

        /** Makes the lens for the glass settings as they are now, they may change at any moment. */
        @RequiresApi(api = 33)
        private void ensureLiquidGlassEffect() {
            if (liquidGlassEnabled && (liquidGlassEffect == null || !liquidGlassEffect.isConfigurationCurrent())) {
                renderNodeFill.setRenderEffect(null);
                liquidGlassEffect = followGlassStyleLens ? LiquidGlassEffect.forControlLens(renderNodeFill, .50f, .65f, onShadersReady)
                    : fixedIos26Lens ? LiquidGlassEffect.forIos26Lens(renderNodeFill, .50f, .65f, onShadersReady)
                    : new LiquidGlassEffect(renderNodeFill, false, onShadersReady);
                invalidated = true;
            }
            if (liquidGlassEffect != null && liquidGlassEffect.ensureShaders()) {
                invalidated = true;
            }
            if (usesIos27Glass() && (ios27Revision != zxc.iconic.xenon.NekoConfig.getIos27GlassRevision() || ios27Dark != Theme.isCurrentThemeDark())) {
                ios27Revision = zxc.iconic.xenon.NekoConfig.getIos27GlassRevision();
                ios27Dark = Theme.isCurrentThemeDark();
                invalidated = true;
            }
            int padding = 0;
            if (liquidGlassEffect != null && !liquidGlassEffect.supportsDownsample()) {
                final Rect b = boundProps.boundsWithPadding;
                padding = Math.max(requestedLiquidGlassSamplePadding,
                    usesIos27Glass() && followGlassStyleLens ? dp(28)
                        : usesIos27Glass() ? dp(zxc.iconic.xenon.NekoConfig.getIos27GlassSamplePaddingDp(
                            Math.min(b.width(), b.height()) / org.telegram.messenger.AndroidUtilities.density)) : 0);
            }
            if (padding > requestedLiquidGlassSamplePadding && shaderOwnsEdge()
                    && !boundProps.hasArrow() && zxc.iconic.xenon.NekoConfig.ios27GlassRefraction <= .7f) {
                final float sigma = GlassShaderCache.localBlurSigma();
                if (sigma > 0f) {
                    final RectF body = boundProps.body;
                    int reach = Ios27GlassMaterial.localFillPadding(Math.min(body.width(), body.height()),
                            org.telegram.messenger.AndroidUtilities.density, sigma);
                    padding = Math.max(requestedLiquidGlassSamplePadding, Math.min(padding, reach));
                }
            }
            if (samplePadding != padding) {
                samplePadding = padding;
                invalidated = true;
            }
            if (recordedBlurOpacity != blurAlphaFactor()) {
                invalidated = true;
            }
            updateClip();
        }

        @Override
        void onBoundPropsChanged() {
            final Rect b = boundProps.boundsWithPadding;
            outlineRect.set(0, 0, b.width(), b.height());
            getOutline(outline, outlineRect, boundProps.radii);
            outline.setAlpha(1);

            if (!b.isEmpty()) {
                renderNodeFill.setPosition(0, 0, b.width(), b.height());
                renderNode.setPosition(0, 0, b.width(), b.height());
                renderNode.setOutline(outline);
                updateClip();
                invalidated = true;
            }
        }

        @Override
        void onColorsChanged() {
            invalidated = true;
        }

        @Override
        void record() {
            if (Build.VERSION.SDK_INT >= 33) {
                ensureLiquidGlassEffect();
            }
            invalidated = false;
            final Rect b = boundProps.boundsWithPadding;
            final int p = samplePadding;
            final float sL = sourceScaleX * (b.left - p) + getSourceOffsetX() + sourceTranslationX;
            final float sT = sourceScaleY * (b.top - p) + getSourceOffsetY() + sourceTranslationY;
            final float sR = sourceScaleX * (b.right + p) + getSourceOffsetX() + sourceTranslationX;
            final float sB = sourceScaleY * (b.bottom + p) + getSourceOffsetY() + sourceTranslationY;
            final int width = b.width() + p * 2;
            final int height = b.height() + p * 2;

            final boolean blur = shaderOwnsEdge() && zxc.iconic.xenon.NekoConfig.ios27GlassBlur > 0;
            final float localSigma = blur ? GlassShaderCache.localBlurSigma() : 0f;
            final boolean blurPlane = blur && localSigma == 0f;

            // the lens works in the pixels of the source, on their grid, as a progressive blur does
            final int downsample = getLensDownsample();
            final float originX, originY;
            if (downsample > 1) {
                final GlassFadeBlurredDrawable.GlassFadeDownsampledSource downsampled = (GlassFadeBlurredDrawable.GlassFadeDownsampledSource) source;
                originX = GlassFadeBlurredDrawable.alignDownsampleOrigin(sL, downsampled.getDownsampleOffsetX(), downsample) - downsample;
                originY = GlassFadeBlurredDrawable.alignDownsampleOrigin(sT, downsampled.getDownsampleOffsetY(), downsample) - downsample;
                renderNodeFill.setPosition(0, 0,
                    (int) Math.ceil((sR - originX) / downsample) + 1,
                    (int) Math.ceil((sB - originY) / downsample) + 1);
            } else {
                originX = sL;
                originY = sT;
                renderNodeFill.setPosition(0, 0, blurPlane ? Ios27GlassMaterial.packedBackdropWidth(width) : width, height);
            }
            renderNodeFill.setPivotX(0f);
            renderNodeFill.setPivotY(0f);
            renderNodeFill.setScaleX(downsample);
            renderNodeFill.setScaleY(downsample);
            renderNodeFill.setTranslationX(downsample > 1 ? originX - sL : -p);
            renderNodeFill.setTranslationY(downsample > 1 ? originY - sT : -p);

            if (liquidGlassEffect != null && Build.VERSION.SDK_INT >= 33) {
                final RectF body = boundProps.body;
                final int thickness = Math.max(Math.min(
                    boundProps.liquidThickness <= 0 ? dp(zxc.iconic.xenon.NekoConfig.liquidGlassThickness) : boundProps.liquidThickness,
                    (int) (Math.min(body.width(), body.height()) / 5)), 1);

                if (boundProps.hasArrow()) {
                    // the stripe the arrow changes, with the lens' band past its fillets, but clear of the corners
                    final float stripe = Math.max(boundProps.arrowHalfBase, Math.min(boundProps.arrowHalfBase + thickness + 1,
                        Math.min(boundProps.arrowFreeStart, boundProps.arrowFreeEnd)));
                    liquidGlassEffect.setArrow(
                        boundProps.arrowAxisX() - body.centerX(), boundProps.arrowAxisY() - body.centerY(),
                        boundProps.arrowDirX(), boundProps.arrowDirY(),
                        boundProps.arrowHeight, Math.min(boundProps.arrowTipRadius, boundProps.arrowHeight), boundProps.arrowFilletRadius,
                        stripe);
                } else {
                    liquidGlassEffect.clearArrow();
                }
                liquidGlassEffect.setIos27BlurPlane(blurPlane ? width : 0, localSigma);
                updatePress();
                liquidGlassEffect.update(
                    body.width(), body.height(),
                    body.left - b.left + p, body.top - b.top + p,
                    boundProps.shaderRadii[0], boundProps.shaderRadii[2], boundProps.shaderRadii[4], boundProps.shaderRadii[6],
                    thickness,
                    boundProps.liquidIntensity < 0 ? zxc.iconic.xenon.NekoConfig.liquidGlassIntensity : boundProps.liquidIntensity,
                    boundProps.liquidIndex,
                    !fixedIos26Lens && !zxc.iconic.xenon.NekoConfig.isAdvancedGlassEnabled()
                            ? Theme.multAlpha(backgroundColor, org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.tintStrength())
                            : backgroundColor,
                    downsample > 1 ? originX - sL : 0, downsample > 1 ? originY - sT : 0,
                    downsample
                );
            }

            final float blurOpacity = blurAlphaFactor();
            Canvas c = renderNodeFill.beginRecording();
            if (downsample > 1) {
                sourceBounds.set(sL, sT, sR, sB);
                ((GlassFadeBlurredDrawable.GlassFadeDownsampledSource) source).drawDownsampled(c, sourceBounds, downsample, originX, originY);
            } else {
                c.save();
                c.clipRect(0, 0, width, height);
                transformSourceCanvas(c, p);
                if (blur) {
                    source.drawUnblurred(c, sL, sT, sR, sB);
                } else if (blurOpacity != 1f) {
                    source.drawWithBlurOpacity(c, sL, sT, sR, sB, blurOpacity);
                } else {
                    source.draw(c, sL, sT, sR, sB);
                }
                c.restore();
                if (blurPlane) {
                    c.save();
                    c.translate(width + 2, 0);
                    c.clipRect(0, 0, (width + 1) / 2, (height + 1) / 2);
                    c.scale(.5f, .5f);
                    transformSourceCanvas(c, p);
                    source.draw(c, sL, sT, sR, sB);
                    c.restore();
                }
            }
            renderNodeFill.endRecording();
            recordedBlurOpacity = blurOpacity;
            recordSurface(b.width(), b.height());
        }

        private void recordSurface(int width, int height) {
            final boolean drawFill = liquidGlassEnabled || Color.alpha(backgroundColor) != 255;
            final boolean refraction = liquidGlassEffect != null && liquidGlassEffect.hasRefractionShader();
            int tint = 0;
            if (!drawFill) {
                tint = backgroundColor;
            } else if (usesAdvancedTintOverlay() || (liquidGlassEnabled && !fixedIos26Lens && !refraction)) {
                float strength = org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.tintStrength();
                if (strength > 0f && Color.alpha(backgroundColor) != 0) tint = Theme.multAlpha(backgroundColor, strength);
            } else if (!(followGlassStyleLens && usesIos27Glass()) && !refraction && Color.alpha(backgroundColor) != 0) {
                tint = backgroundColor;
            }

            // The fill is a live child. Its pixels, transform and lens effect aren't baked into this wrapper.
            if (surfaceWidth == width && surfaceHeight == height && surfaceHasFill == drawFill
                    && surfaceTint == tint && renderNode.hasDisplayList()) return;
            Canvas c = renderNode.beginRecording();
            if (drawFill) c.drawRenderNode(renderNodeFill);
            if (tint != 0) c.drawColor(tint);
            renderNode.endRecording();
            surfaceWidth = width;
            surfaceHeight = height;
            surfaceHasFill = drawFill;
            surfaceTint = tint;
        }

        /** Keeps the backdrop anchored while the enclosing canvas deforms the surface. */
        private void transformSourceCanvas(Canvas c, int p) {
            final Rect b = boundProps.boundsWithPadding;
            c.translate(p - b.left, p - b.top);
            c.scale(1f / sourceScaleX, 1f / sourceScaleY);
            c.translate(-getSourceOffsetX() - sourceTranslationX, -getSourceOffsetY() - sourceTranslationY);
        }

        @RequiresApi(api = 33)
        private void updatePress() {
            if (liquidGlassEffect == null) {
                return;
            }
            final Rect b = boundProps.boundsWithPadding;
            liquidGlassEffect.setIos27Press(ios27PressProgress, ios27PressDissipation,
                ios27PressX, ios27PressY, ios27PressBounds,
                samplePadding - b.left, samplePadding - b.top);
        }

        @Override
        void draw(Canvas canvas, GlassSource source) {
            if (Build.VERSION.SDK_INT >= 33) {
                ensureLiquidGlassEffect();
            }
            if (!hasDisplayList() || invalidated) {
                record();
            }
            if (Build.VERSION.SDK_INT >= 33 && liquidGlassEffect != null) {
                updatePress();
                liquidGlassEffect.refreshPress();
            }

            final boolean ios27 = usesIos27Glass();
            final int color = Theme.multAlpha(ios27 ? (followGlassStyleLens ? 0 : 0x0a000000) : shadowColor, renderNode.getAlpha() * shadowAlpha);
            if (Color.alpha(color) != 0) {
                if (ios27) {
                    paintShadow.setShadowLayer(dpf2(15f), 0f, dpf2(8f), color);
                } else {
                    paintShadow.setShadowLayer(shadowLayerRadius, shadowLayerDx, shadowLayerDy, color);
                }
                boundProps.drawShadows(canvas, paintShadow, inAppKeyboardOptimization);
            }
            final int outlineShadow = Theme.multAlpha(outlineShadowColor, renderNode.getAlpha() * shadowAlpha);
            if (!ios27 && Color.alpha(outlineShadow) != 0) {
                paintShadow.setShadowLayer(OUTLINE_SHADOW_RADIUS, 0, 0, outlineShadow);
                boundProps.drawShadows(canvas, paintShadow, inAppKeyboardOptimization);
            }

            final Rect b = boundProps.boundsWithPadding;
            canvas.save();
            if (boundProps.hasArrow()) {
                canvas.clipPath(boundProps.path);
            }
            canvas.translate(b.left, b.top);
            canvas.drawRenderNode(renderNode);
            canvas.restore();
            if (liquidGlassEffect != null && Build.VERSION.SDK_INT >= 33) {
                canvas.save();
                canvas.translate(b.left - samplePadding, b.top - samplePadding);
                liquidGlassEffect.drawHighlight(canvas, renderNode.getAlpha());
                canvas.restore();
            }
        }

        @Override
        void discard() {
            renderNode.discardDisplayList();
            renderNodeFill.discardDisplayList();
            invalidated = true;
        }
    }
}
