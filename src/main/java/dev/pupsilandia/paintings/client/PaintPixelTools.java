package dev.pupsilandia.paintings.client;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import javax.annotation.Nullable;

final class PaintPixelTools {
    private PaintPixelTools() {
    }

    static BitSet contiguous(int[] pixels, int width, int height, int startX, int startY, int tolerance,
                             @Nullable BitSet limit) {
        checkShape(pixels, width, height);
        BitSet found = new BitSet(pixels.length);
        if (!inside(startX, startY, width, height)) {
            return found;
        }
        int start = startY * width + startX;
        if (limit != null && !limit.get(start)) {
            return found;
        }
        int color = visibleColor(pixels[start]);
        int threshold = (Math.max(0, Math.min(100, tolerance)) * 255 + 50) / 100;
        int[] queue = new int[pixels.length];
        queue[0] = start;
        found.set(start);
        int pending = 1;
        for (int head = 0; head < pending; head++) {
            int current = queue[head];
            int x = current % width;
            if (x > 0) {
                pending = offer(current - 1, pixels, color, threshold, limit, found, queue, pending);
            }
            if (x < width - 1) {
                pending = offer(current + 1, pixels, color, threshold, limit, found, queue, pending);
            }
            if (current >= width) {
                pending = offer(current - width, pixels, color, threshold, limit, found, queue, pending);
            }
            if (current < pixels.length - width) {
                pending = offer(current + width, pixels, color, threshold, limit, found, queue, pending);
            }
        }
        return found;
    }

    static BitSet rectangle(int width, int height, int startX, int startY, int endX, int endY) {
        BitSet selected = new BitSet(area(width, height));
        int left = Math.max(0, Math.min(startX, endX));
        int right = Math.min(width - 1, Math.max(startX, endX));
        int top = Math.max(0, Math.min(startY, endY));
        int bottom = Math.min(height - 1, Math.max(startY, endY));
        if (left <= right) {
            for (int y = top; y <= bottom; y++) {
                selected.set(y * width + left, y * width + right + 1);
            }
        }
        return selected;
    }

    static BitSet lasso(int width, int height, List<Pixel> points) {
        BitSet selected = new BitSet(area(width, height));
        Pixel[] polygon = points.toArray(Pixel[]::new);
        if (polygon.length == 0) {
            return selected;
        }
        int top = polygon[0].y();
        int bottom = top;
        Pixel previous = polygon[polygon.length - 1];
        for (Pixel next : polygon) {
            markBoundary(selected, width, height, previous, next);
            top = Math.min(top, next.y());
            bottom = Math.max(bottom, next.y());
            previous = next;
        }
        if (polygon.length < 3) {
            return selected;
        }

        // Intersections at pixel centres implement the even-odd rule for concave and self-crossing lassos.
        double[] intersections = new double[polygon.length];
        for (int y = Math.max(0, top); y <= Math.min(height - 1, bottom); y++) {
            int count = 0;
            previous = polygon[polygon.length - 1];
            for (Pixel next : polygon) {
                if ((previous.y() > y) != (next.y() > y)) {
                    intersections[count++] = interpolateAt(y, previous.y(), next.y(), previous.x(), next.x());
                }
                previous = next;
            }
            Arrays.sort(intersections, 0, count);
            for (int pair = 0; pair + 1 < count; pair += 2) {
                int left = Math.max(0, (int) Math.ceil(intersections[pair]));
                int right = Math.min(width - 1, (int) Math.floor(intersections[pair + 1]));
                if (left <= right) {
                    selected.set(y * width + left, y * width + right + 1);
                }
            }
        }
        return selected;
    }

    static int burn(int argb, double strength) {
        return shiftColor(argb, 0, strength);
    }

    static int dodge(int argb, double strength) {
        return shiftColor(argb, 255, strength);
    }

    static int smudge(int pixel, int carried, double strength) {
        double amount = unit(strength);
        if (amount == 0 || pixel == carried) {
            return pixel;
        }
        if (amount == 1) {
            return carried;
        }
        return weightedColor(pixel, carried, (pixel >>> 24) * (1 - amount), (carried >>> 24) * amount);
    }

    static Rotation rotate(int[] pixels, int width, int height, @Nullable BitSet selection, double clockwiseDegrees) {
        checkShape(pixels, width, height);
        if (!Double.isFinite(clockwiseDegrees)) {
            throw new IllegalArgumentException("Rotation angle must be finite");
        }
        BitSet selected = selection == null ? null : selection.get(0, pixels.length);
        double angle = clockwiseDegrees % 360;
        if (angle == 0 || selected != null && selected.isEmpty()) {
            return new Rotation(pixels.clone(), selected);
        }

        double centreX = (width - 1) / 2.0;
        double centreY = (height - 1) / 2.0;
        int[] rotated = new int[pixels.length];
        BitSet movedMask = null;
        if (selected != null) {
            rotated = pixels.clone();
            movedMask = new BitSet(pixels.length);
            int left = width;
            int right = 0;
            int top = height;
            int bottom = 0;
            for (int index = selected.nextSetBit(0); index >= 0; index = selected.nextSetBit(index + 1)) {
                int x = index % width;
                int y = index / width;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
                rotated[index] = 0;
            }
            centreX = left + (right - left) / 2.0;
            centreY = top + (bottom - top) / 2.0;
        }

        double radians = Math.toRadians(angle);
        double cos = snapUnit(Math.cos(radians));
        double sin = snapUnit(Math.sin(radians));
        // Inverse mapping samples every destination pixel once and leaves clipped pixels outside the canvas.
        for (int y = 0; y < height; y++) {
            double dy = y - centreY;
            for (int x = 0; x < width; x++) {
                double dx = x - centreX;
                int oldX = (int) Math.round(centreX + dx * cos + dy * sin);
                int oldY = (int) Math.round(centreY - dx * sin + dy * cos);
                if (!inside(oldX, oldY, width, height)) {
                    continue;
                }
                int from = oldY * width + oldX;
                int to = y * width + x;
                if (selected == null) {
                    rotated[to] = pixels[from];
                } else if (selected.get(from)) {
                    rotated[to] = over(pixels[from], rotated[to]);
                    movedMask.set(to);
                }
            }
        }
        return new Rotation(rotated, movedMask);
    }

    private static int offer(int index, int[] pixels, int color, int threshold, @Nullable BitSet limit, BitSet found,
                             int[] queue, int pending) {
        if (!found.get(index) && (limit == null || limit.get(index))
                && matches(pixels[index], color, threshold)) {
            found.set(index);
            queue[pending] = index;
            return pending + 1;
        }
        return pending;
    }

    private static int visibleColor(int argb) {
        return argb >>> 24 == 0 ? 0 : argb;
    }

    private static boolean matches(int pixel, int color, int threshold) {
        if (threshold == 0) {
            return visibleColor(pixel) == color;
        }
        int alpha = pixel >>> 24;
        int targetAlpha = color >>> 24;
        int weightedThreshold = threshold * 255;
        // Compare colour after alpha is applied. RGB hidden by transparency should not split a region.
        return Math.abs(alpha - targetAlpha) <= threshold
                && matchesChannel(pixel >>> 16, color >>> 16, alpha, targetAlpha, weightedThreshold)
                && matchesChannel(pixel >>> 8, color >>> 8, alpha, targetAlpha, weightedThreshold)
                && matchesChannel(pixel, color, alpha, targetAlpha, weightedThreshold);
    }

    private static boolean matchesChannel(int pixel, int target, int alpha, int targetAlpha, int threshold) {
        return Math.abs((pixel & 255) * alpha - (target & 255) * targetAlpha) <= threshold;
    }

    private static void markBoundary(BitSet mask, int width, int height, Pixel start, Pixel end) {
        if (start.equals(end)) {
            if (inside(start.x(), start.y(), width, height)) {
                mask.set(start.y() * width + start.x());
            }
            return;
        }
        // March only the in-bounds portion of the dominant axis, even for an off-canvas gesture.
        if (Math.abs((double) end.x() - start.x()) >= Math.abs((double) end.y() - start.y())) {
            for (int x = Math.max(0, Math.min(start.x(), end.x())); x <= Math.min(width - 1, Math.max(start.x(), end.x())); x++) {
                int y = (int) Math.round(interpolateAt(x, start.x(), end.x(), start.y(), end.y()));
                if (y >= 0 && y < height) {
                    mask.set(y * width + x);
                }
            }
        } else {
            for (int y = Math.max(0, Math.min(start.y(), end.y())); y <= Math.min(height - 1, Math.max(start.y(), end.y())); y++) {
                int x = (int) Math.round(interpolateAt(y, start.y(), end.y(), start.x(), end.x()));
                if (x >= 0 && x < width) {
                    mask.set(y * width + x);
                }
            }
        }
    }

    private static double interpolateAt(int target, int start, int end, int value, int next) {
        return value + ((double) target - start) / ((double) end - start) * ((double) next - value);
    }

    private static int shiftColor(int argb, int target, double strength) {
        if (argb >>> 24 == 0) {
            return argb;
        }
        double amount = unit(strength);
        int red = shiftChannel(argb >>> 16, target, amount);
        int green = shiftChannel(argb >>> 8, target, amount);
        int blue = shiftChannel(argb, target, amount);
        return argb & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static int shiftChannel(int channel, int target, double amount) {
        int value = channel & 255;
        return (int) Math.round(value + (target - value) * amount);
    }

    private static int over(int front, int back) {
        int frontAlpha = front >>> 24;
        int backAlpha = back >>> 24;
        if (backAlpha == 0 || frontAlpha == 255) {
            return front;
        }
        if (frontAlpha == 0) {
            return back;
        }
        return weightedColor(front, back, frontAlpha, backAlpha * (1 - frontAlpha / 255.0));
    }

    private static int weightedColor(int first, int second, double firstWeight, double secondWeight) {
        double combined = firstWeight + secondWeight;
        int alpha = (int) Math.round(combined);
        if (alpha == 0) {
            return 0;
        }
        int red = mixChannel(first >>> 16, second >>> 16, firstWeight, secondWeight, combined);
        int green = mixChannel(first >>> 8, second >>> 8, firstWeight, secondWeight, combined);
        int blue = mixChannel(first, second, firstWeight, secondWeight, combined);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int mixChannel(int first, int second, double firstWeight, double secondWeight, double combined) {
        return (int) Math.round(((first & 255) * firstWeight + (second & 255) * secondWeight) / combined);
    }

    private static double unit(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }

    private static double snapUnit(double value) {
        double whole = Math.rint(value);
        return Math.abs(value - whole) < 1E-12 ? whole : value;
    }

    private static boolean inside(int x, int y, int width, int height) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    private static void checkShape(int[] pixels, int width, int height) {
        if (pixels.length != area(width, height)) {
            throw new IllegalArgumentException("Painting dimensions do not match its pixels");
        }
    }

    private static int area(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Canvas dimensions must be positive");
        }
        return Math.multiplyExact(width, height);
    }

    record Pixel(int x, int y) {
    }

    record Rotation(int[] pixels, @Nullable BitSet selection) {
    }
}
