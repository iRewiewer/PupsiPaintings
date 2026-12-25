package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PaintingPlaque;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;

record HeldPaintingEdit(UUID editId, int width, int height, String title, PaintingLighting lighting, PaintingFraming framing,
                        PaintingPlaque plaque, byte[] png) {
    HeldPaintingEdit {
        png = png.clone();
    }

    BufferedImage readImage() throws IOException {
        if (!PaintingFormat.isWallSize(width, height) || !PaintingFormat.hasSupportedPngHeader(png)) {
            throw new IOException("Invalid held painting dimensions or PNG header");
        }
        var readers = ImageIO.getImageReadersByFormatName("png");
        if (!readers.hasNext()) {
            throw new IOException("PNG decoder is unavailable");
        }
        var reader = readers.next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(input, true, true);
            BufferedImage image = reader.read(0);
            if (image == null) {
                throw new IOException("Held painting has no image");
            }
            return matchWallAspect(image);
        } finally {
            reader.dispose();
        }
    }

    private BufferedImage matchWallAspect(BufferedImage image) {
        if (image.getWidth() * height == image.getHeight() * width) {
            return image;
        }

        // Legacy paintings could stretch an imported texture across a wall with a different aspect ratio.
        var fullImage = new PaintArtwork.Crop(0, 0, image.getWidth(), image.getHeight());
        int[] pixels = PaintArtwork.resize(image, fullImage, width, height, 0);
        var stretched = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        stretched.setRGB(0, 0, width, height, pixels, 0, width);
        return stretched;
    }

    byte[] originalArtwork(int currentWidth, int currentHeight, int[] initialPixels, int[] currentPixels) {
        if (initialPixels != null && currentWidth == width && currentHeight == height
                && Arrays.equals(initialPixels, currentPixels)) {
            return png;
        }
        return null;
    }
}
