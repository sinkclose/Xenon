package com.google.android.material.loadingindicator;

public final class LoadingIndicatorSpecHelper {

    private LoadingIndicatorSpecHelper() {
    }

    /** Initialize the shared polygon/morph geometry without creating an animator or a View. */
    public static void warmUpShapes(android.content.Context themedContext) {
        new LoadingIndicatorDrawingDelegate(new LoadingIndicatorSpec(themedContext, null));
    }

    public static void configure(
            LoadingIndicatorSpec spec,
            int indicatorSize,
            int containerWidth,
            int containerHeight,
            int[] indicatorColors,
            int containerColor) {
        spec.indicatorSize = indicatorSize;
        spec.containerWidth = containerWidth;
        spec.containerHeight = containerHeight;
        spec.indicatorColors = indicatorColors;
        spec.containerColor = containerColor;
    }
}
