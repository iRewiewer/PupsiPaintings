package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

final class PaintArtwork {
    static final double MAX_ZOOM = 8.0;
    private static final int CHANNELS = 4;

    private PaintArtwork() {
    }

    static Crop crop(int sourceWidth, int sourceHeight, int outputWidth, int outputHeight,
                     double horizontal, double vertical, double zoom) {
        if (sourceWidth < 1 || sourceHeight < 1 || !PaintingFormat.isWallSize(outputWidth, outputHeight)
                || !Double.isFinite(horizontal) || !Double.isFinite(vertical) || !Double.isFinite(zoom)) {
            throw new IllegalArgumentException("Invalid crop dimensions or position");
        }
        double scale = Math.min(sourceWidth / (double) outputWidth, sourceHeight / (double) outputHeight)
                / clamp(zoom, 1, MAX_ZOOM);
        double width = Math.min(sourceWidth, outputWidth * scale);
        double height = Math.min(sourceHeight, outputHeight * scale);
        return new Crop((sourceWidth - width) * clamp(horizontal, 0, 1),
                (sourceHeight - height) * clamp(vertical, 0, 1), width, height);
    }

    static int[] resize(BufferedImage source, Crop crop, int outputWidth, int outputHeight, double smoothness) {
        if (!PaintingFormat.isWallSize(outputWidth, outputHeight) || !Double.isFinite(smoothness)
                || !(crop.x >= 0 && crop.y >= 0 && crop.width > 0 && crop.height > 0
                && crop.x + crop.width <= source.getWidth() && crop.y + crop.height <= source.getHeight())) {
            throw new IllegalArgumentException("Invalid artwork dimensions or crop");
        }
        double blend = clamp(smoothness, 0, 1);
        int[] pixels = new int[outputWidth * outputHeight];
        if (blend < 1) {
            sampleNearest(source, crop, outputWidth, outputHeight, pixels);
        }
        if (blend > 0) {
            sampleLanczos(source, crop, outputWidth, outputHeight, blend, pixels);
        }
        return pixels;
    }

    static byte[] encode(int[] argb, int width, int height) throws IOException {
        if (!PaintingFormat.isWallSize(width, height) || argb.length != width * height) {
            throw new IllegalArgumentException("Pixel data does not match the artwork dimensions");
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, argb, 0, width);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "PNG", png)) {
            throw new IOException("PNG encoder is unavailable");
        }
        return png.toByteArray();
    }

    private static void sampleNearest(BufferedImage source, Crop crop, int width, int height, int[] target) {
        double aspectX = crop.width / width;
        double aspectY = crop.height / height;
        int[] sourceX = new int[width];
        for (int x = 0; x < width; x++) {
            sourceX[x] = Math.min(source.getWidth() - 1, (int) (crop.x + (x + 0.5) * aspectX));
        }
        int[] row = new int[source.getWidth()];
        int lastSourceY = -1;
        for (int y = 0; y < height; y++) {
            int sourceY = Math.min(source.getHeight() - 1, (int) (crop.y + (y + 0.5) * aspectY));
            if (sourceY != lastSourceY) {
                source.getRGB(0, sourceY, row.length, 1, row, 0, row.length);
                lastSourceY = sourceY;
            }
            for (int x = 0; x < width; x++) {
                target[y * width + x] = row[sourceX[x]];
            }
        }
    }

    private static void sampleLanczos(BufferedImage source, Crop crop, int width, int height,
                                      double blend, int[] target) {
        SampleWindow[] horizontal = sampleWindows(crop.x, crop.width, width, source.getWidth());
        SampleWindow[] vertical = sampleWindows(crop.y, crop.height, height, source.getHeight());
        int firstRow = vertical[0].first;
        SampleWindow last = vertical[height - 1];
        int rowEnd = last.first + last.weights.length;

        // The intermediate rows are premultiplied so transparent pixels cannot tint neighboring colors.
        float[] rows = new float[(rowEnd - firstRow) * width * CHANNELS];
        int[] row = new int[source.getWidth()];
        for (int y = firstRow; y < rowEnd; y++) {
            source.getRGB(0, y, row.length, 1, row, 0, row.length);
            for (int x = 0; x < width; x++) {
                SampleWindow window = horizontal[x];
                double alpha = 0;
                double red = 0;
                double green = 0;
                double blue = 0;
                for (int i = 0; i < window.weights.length; i++) {
                    int pixel = row[window.first + i];
                    double weightedAlpha = (pixel >>> 24) * window.weights[i];
                    double premultipliedWeight = weightedAlpha / 255.0;
                    alpha += weightedAlpha;
                    red += (pixel >> 16 & 255) * premultipliedWeight;
                    green += (pixel >> 8 & 255) * premultipliedWeight;
                    blue += (pixel & 255) * premultipliedWeight;
                }
                int offset = ((y - firstRow) * width + x) * CHANNELS;
                rows[offset] = (float) alpha;
                rows[offset + 1] = (float) red;
                rows[offset + 2] = (float) green;
                rows[offset + 3] = (float) blue;
            }
        }

        for (int y = 0; y < height; y++) {
            SampleWindow window = vertical[y];
            for (int x = 0; x < width; x++) {
                double alpha = 0;
                double red = 0;
                double green = 0;
                double blue = 0;
                for (int i = 0; i < window.weights.length; i++) {
                    int offset = ((window.first + i - firstRow) * width + x) * CHANNELS;
                    double weight = window.weights[i];
                    alpha += rows[offset] * weight;
                    red += rows[offset + 1] * weight;
                    green += rows[offset + 2] * weight;
                    blue += rows[offset + 3] * weight;
                }
                int index = y * width + x;
                target[index] = blendPixel(target[index], blend, alpha, red, green, blue);
            }
        }
    }

    private static SampleWindow[] sampleWindows(double start, double length, int count, int sourceSize) {
        int cropFirst = Math.max(0, (int) Math.floor(start));
        int cropLast = Math.min(sourceSize - 1, (int) Math.ceil(start + length) - 1);
        double increment = length / count;
        double scale = Math.max(1, increment);
        double radius = 2 * scale;
        SampleWindow[] samples = new SampleWindow[count];
        for (int i = 0; i < count; i++) {
            // Move from pixel edges to a coordinate system in which integer positions are texel centers.
            double center = start + (i + 0.5) * increment - 0.5;
            int first = Math.max(cropFirst, (int) Math.ceil(center - radius));
            int last = Math.min(cropLast, (int) Math.floor(center + radius));
            double[] weights = new double[last - first + 1];
            double sum = 0;
            for (int j = 0; j < weights.length; j++) {
                weights[j] = lanczos2((first + j - center) / scale);
                sum += weights[j];
            }
            for (int j = 0; j < weights.length; j++) {
                weights[j] /= sum;
            }
            samples[i] = new SampleWindow(first, weights);
        }
        return samples;
    }

    private static double lanczos2(double x) {
        if (Math.abs(x) >= 2) {
            return 0;
        }
        if (x == 0) {
            return 1;
        }
        double angle = Math.PI * x;
        return Math.sin(angle) / angle * Math.sin(angle / 2) / (angle / 2);
    }

    private static int blendPixel(int nearest, double smoothness, double alpha, double red, double green, double blue) {
        // Lanczos has negative lobes and can exceed the valid premultiplied range near hard edges.
        double filteredAlpha = clamp(alpha, 0, 255);
        double nearestWeight = 1 - smoothness;
        int nearestAlpha = nearest >>> 24;
        double mixedAlpha = nearestAlpha * nearestWeight + filteredAlpha * smoothness;
        int outputAlpha = (int) Math.round(mixedAlpha);
        if (outputAlpha == 0) {
            return 0;
        }
        double nearestColorWeight = nearestWeight * nearestAlpha / 255;
        double redMix = (nearest >> 16 & 255) * nearestColorWeight + clamp(red, 0, filteredAlpha) * smoothness;
        double greenMix = (nearest >> 8 & 255) * nearestColorWeight + clamp(green, 0, filteredAlpha) * smoothness;
        double blueMix = (nearest & 255) * nearestColorWeight + clamp(blue, 0, filteredAlpha) * smoothness;
        return outputAlpha << 24 | encodeChannel(redMix, mixedAlpha) << 16
                | encodeChannel(greenMix, mixedAlpha) << 8 | encodeChannel(blueMix, mixedAlpha);
    }

    private static int encodeChannel(double color, double alpha) {
        return (int) Math.round(clamp(color / alpha, 0, 1) * 255);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    record Crop(double x, double y, double width, double height) {
    }

    private record SampleWindow(int first, double[] weights) {
    }
}
