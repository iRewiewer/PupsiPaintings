package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.client.PaintPreviewTexture.Viewport;

final class PaintCanvasView {
    private static final double MAX_LOG_ZOOM = Math.log(8);
    private static final double FIT_ROUNDING_TOLERANCE = 1e-12;

    private double logZoom;
    private double centerX = 0.5;
    private double centerY = 0.5;

    void reset() {
        logZoom = 0;
        centerX = 0.5;
        centerY = 0.5;
    }

    Viewport viewport(Viewport fitted, Viewport clip, double guiScale) {
        if (logZoom == 0 || !usable(fitted, clip, guiScale)) {
            return fitted;
        }
        double zoom = zoomFactor();
        float width = (float) (fitted.width() * zoom);
        float height = (float) (fitted.height() * zoom);
        double x = origin(centerX, width, clip.x(), clip.width());
        double y = origin(centerY, height, clip.y(), clip.height());
        return new Viewport(snapOrigin(x, width, clip.x(), clip.width(), guiScale),
                snapOrigin(y, height, clip.y(), clip.height(), guiScale), width, height);
    }

    boolean zoom(double wheelSteps, double zoomMultiplier, double pointerX, double pointerY,
                 Viewport fitted, Viewport clip, double guiScale) {
        if (!Double.isFinite(wheelSteps) || !Double.isFinite(zoomMultiplier) || zoomMultiplier <= 1
                || !usable(fitted, clip, guiScale) || !clip.contains(pointerX, pointerY)) {
            return false;
        }
        // Accumulate the resulting scale so a setting change affects future steps only.
        double next = clamp(logZoom + wheelSteps * Math.log(zoomMultiplier), 0, MAX_LOG_ZOOM);
        // Reciprocal fractional wheel events can leave a residual that shifts a fitted image by a pixel.
        if (next < FIT_ROUNDING_TOLERANCE) {
            next = 0;
        }
        if (next == logZoom) {
            return false;
        }
        if (next == 0) {
            reset();
            return true;
        }

        Viewport current = viewport(fitted, clip, guiScale);
        double anchorX = clamp((pointerX - current.x()) / current.width(), 0, 1);
        double anchorY = clamp((pointerY - current.y()) / current.height(), 0, 1);
        logZoom = next;
        double zoom = zoomFactor();
        float width = (float) (fitted.width() * zoom);
        float height = (float) (fitted.height() * zoom);
        setOrigin(pointerX - anchorX * width, pointerY - anchorY * height, width, height, clip);
        return true;
    }

    boolean pan(double dragX, double dragY, Viewport fitted, Viewport clip, double guiScale) {
        if (logZoom == 0 || !Double.isFinite(dragX) || !Double.isFinite(dragY) || !usable(fitted, clip, guiScale)) {
            return false;
        }
        double zoom = zoomFactor();
        float width = (float) (fitted.width() * zoom);
        float height = (float) (fitted.height() * zoom);
        double oldCenterX = centerX;
        double oldCenterY = centerY;
        // Keep subpixel movement for the next event. Only the displayed origin is snapped.
        double x = origin(centerX, width, clip.x(), clip.width());
        double y = origin(centerY, height, clip.y(), clip.height());
        setOrigin(x + dragX, y + dragY, width, height, clip);
        return centerX != oldCenterX || centerY != oldCenterY;
    }

    private double zoomFactor() {
        return Math.exp(logZoom);
    }

    private void setOrigin(double x, double y, double width, double height, Viewport clip) {
        centerX = centerFromOrigin(x, width, clip.x(), clip.width());
        centerY = centerFromOrigin(y, height, clip.y(), clip.height());
    }

    private static double centerFromOrigin(double position, double extent, double clipStart, double clipExtent) {
        if (extent <= clipExtent) {
            return 0.5;
        }
        double cropOrigin = clamp(position, clipStart + clipExtent - extent, clipStart);
        return (clipStart + clipExtent / 2 - cropOrigin) / extent;
    }

    private static double origin(double center, double extent, double clipStart, double clipExtent) {
        if (extent <= clipExtent) {
            return clipStart + (clipExtent - extent) / 2;
        }
        return clamp(clipStart + clipExtent / 2 - center * extent, clipStart + clipExtent - extent, clipStart);
    }

    private static float snapOrigin(double origin, double extent, double clipStart, double clipExtent, double guiScale) {
        double otherEdge = clipStart + clipExtent - extent;
        double minimum = Math.ceil(Math.min(clipStart, otherEdge) * guiScale);
        double maximum = Math.floor(Math.max(clipStart, otherEdge) * guiScale);
        if (minimum > maximum) {
            return (float) origin;
        }
        double snapped = clamp(Math.round(origin * guiScale), minimum, maximum);
        return (float) (snapped / guiScale);
    }

    private static boolean usable(Viewport fitted, Viewport clip, double guiScale) {
        return fitted.width() > 0 && fitted.height() > 0 && clip.width() > 0 && clip.height() > 0
                && Double.isFinite(guiScale) && guiScale > 0;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
