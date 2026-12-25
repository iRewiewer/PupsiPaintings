package dev.pupsilandia.paintings.client;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;

record PaintImage(BufferedImage pixels, int sourceWidth, int sourceHeight) {
    private static final long MAX_SOURCE_BYTES = 64L * 1024 * 1024;
    private static final long MAX_SOURCE_PIXELS = 64L * 1024 * 1024;
    private static final int MAX_SOURCE_EDGE = 16_384;
    static final int MAX_WORKING_EDGE = 2_048;

    static PaintImage read(Path path) throws IOException {
        if (!Files.isRegularFile(path) || Files.size(path) > MAX_SOURCE_BYTES) {
            throw new IOException("Image file is missing or exceeds the import limit");
        }

        try (FileImageInputStream input = new FileImageInputStream(path.toFile())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Unsupported image format");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int sourceWidth = reader.getWidth(0);
                int sourceHeight = reader.getHeight(0);
                int sourceEdge = Math.max(sourceWidth, sourceHeight);
                if (Math.min(sourceWidth, sourceHeight) < 1 || sourceEdge > MAX_SOURCE_EDGE
                        || (long) sourceWidth * sourceHeight > MAX_SOURCE_PIXELS) {
                    throw new IOException("Source image exceeds the import dimensions");
                }

                // Take exact source samples even when a large photograph needs a smaller working image.
                ImageReadParam readParam = reader.getDefaultReadParam();
                int sample = (sourceEdge + MAX_WORKING_EDGE - 1) / MAX_WORKING_EDGE;
                readParam.setSourceSubsampling(sample, sample, 0, 0);
                return new PaintImage(toArgb(reader.read(0, readParam)), sourceWidth, sourceHeight);
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage toArgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_ARGB) {
            return source;
        }
        BufferedImage working = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = working.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(source, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return working;
    }
}
