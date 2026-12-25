package dev.pupsilandia.paintings;

import java.nio.ByteBuffer;

public final class PaintingFormat {
    public static final int PIXELS_PER_BLOCK = 16;
    public static final int MAX_BLOCKS = 16;
    public static final int MAX_WALL_PIXELS = PIXELS_PER_BLOCK * MAX_BLOCKS;
    public static final int MAX_TEXTURE_EDGE = 512;
    public static final int MAX_IMAGE_BYTES = 768 * 1024;

    private PaintingFormat() {
    }

    public static boolean isWallSize(int widthPixels, int heightPixels) {
        return widthPixels > 0 && widthPixels <= MAX_WALL_PIXELS
                && heightPixels > 0 && heightPixels <= MAX_WALL_PIXELS;
    }

    public static boolean hasSupportedPngHeader(byte[] png) {
        if (png.length < 33 || png.length > MAX_IMAGE_BYTES) {
            return false;
        }
        ByteBuffer header = ByteBuffer.wrap(png);
        if (header.getLong() != 0x89504E470D0A1A0AL || header.getInt() != 13
                || header.getInt() != 0x49484452) {
            return false;
        }
        int width = header.getInt();
        int height = header.getInt();
        return width > 0 && width <= MAX_TEXTURE_EDGE && height > 0 && height <= MAX_TEXTURE_EDGE;
    }
}
