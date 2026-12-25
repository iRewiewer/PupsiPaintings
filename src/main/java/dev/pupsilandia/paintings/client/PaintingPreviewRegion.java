package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingPanels;

/** Dimensions and artwork texture coordinates of the painting shown in Decorations. */
record PaintingPreviewRegion(int width, int height, float u0, float v0, float u1, float v1) {
    static PaintingPreviewRegion forPanel(int width, int height, PaintingPanels panels, int panelIndex) {
        if (panels == PaintingPanels.SINGLE || !panels.fits(width, height)
                || panelIndex < 0 || panelIndex >= panels.count()) {
            return new PaintingPreviewRegion(width, height, 0, 0, 1, 1);
        }

        int fullSpan = panels.vertical() ? height : width;
        int[] spans = panels.panelSpans(fullSpan / PaintingFormat.PIXELS_PER_BLOCK);
        int startBlocks = 0;
        for (int index = 0; index < panelIndex; index++) {
            startBlocks += spans[index];
        }
        int start = startBlocks * PaintingFormat.PIXELS_PER_BLOCK;
        int length = spans[panelIndex] * PaintingFormat.PIXELS_PER_BLOCK;
        float startUv = start / (float) fullSpan;
        float endUv = (start + length) / (float) fullSpan;
        if (panels.vertical()) {
            return new PaintingPreviewRegion(width, length, 0, startUv, 1, endUv);
        }
        return new PaintingPreviewRegion(length, height, startUv, 0, endUv, 1);
    }
}
