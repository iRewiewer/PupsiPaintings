package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFrame;
import dev.pupsilandia.paintings.PaintingFrameProfile;
import dev.pupsilandia.paintings.PaintingFrameSize;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PaintingPanels;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.PaintingPlaque.TextPosition;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

record PaintProjectFile(PaintDocument.Project document, String title, boolean glow, PaintingFraming framing,
                        PaintingPanels panels, PaintingPlaque plaque, int plaquePanel) {
    static final String EXTENSION = ".pupsipainting";
    private static final int MAGIC = 0x50555041; // PUPA
    private static final int LEGACY_VERSION = 1;
    private static final int OUTSIDE_FRAME_VERSION = 2;
    private static final int PANELS_VERSION = 3;
    private static final int PLAQUE_VERSION = 4;
    private static final int FRAME_SIZE_VERSION = 5;
    private static final int PLAQUE_TEXT_POSITION_VERSION = 6;
    private static final int FRAME_PROFILE_VERSION = 7;
    private static final long MAX_FILE_BYTES = 32L * 1024 * 1024;

    PaintProjectFile(PaintDocument.Project document, String title, boolean glow, PaintingFraming framing) {
        this(document, title, glow, framing, PaintingPanels.SINGLE);
    }

    PaintProjectFile(PaintDocument.Project document, String title, boolean glow, PaintingFraming framing, PaintingPanels panels) {
        this(document, title, glow, framing, panels, PaintingPlaque.NONE, 0);
    }

    static PaintProjectFile read(Path path) throws IOException {
        if (!Files.isRegularFile(path) || Files.size(path) > MAX_FILE_BYTES) {
            throw new IOException("Project is missing or exceeds the file size limit");
        }
        try (var input = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))))) {
            if (input.readInt() != MAGIC) {
                throw new IOException("Unsupported PupsiPaintings project format");
            }
            int version = input.readInt();
            if (version < LEGACY_VERSION || version > FRAME_PROFILE_VERSION) {
                throw new IOException("Unsupported PupsiPaintings project format");
            }
            String title = readName(input, PaintingItem.MAX_TITLE_LENGTH);
            boolean glow = input.readBoolean();
            int frame = input.readUnsignedByte();
            PaintingFraming framing = version == LEGACY_VERSION
                    ? new PaintingFraming(PaintingFrame.byNetworkId(frame), false) : PaintingFraming.unpack(frame);
            if (version < FRAME_PROFILE_VERSION && framing.profile() != PaintingFrameProfile.WAVE) {
                throw new IOException("Frame profile requires project format version 7");
            }
            PaintingPanels panels = version >= PANELS_VERSION
                    ? PaintingPanels.byNetworkId(input.readUnsignedByte()) : PaintingPanels.SINGLE;
            if (panels == null) {
                throw new IOException("Invalid project panel layout");
            }
            PaintingPlaque plaque = PaintingPlaque.NONE;
            int plaquePanel = 0;
            if (version >= PLAQUE_VERSION) {
                int style = input.readUnsignedByte();
                plaquePanel = input.readUnsignedByte();
                String description = readName(input, PaintingPlaque.MAX_DESCRIPTION_LENGTH);
                TextPosition position = version >= PLAQUE_TEXT_POSITION_VERSION
                        ? TextPosition.byNetworkId(input.readUnsignedByte()) : TextPosition.ABOVE;
                if (style > PaintingPlaque.MAX_STYLE || plaquePanel >= panels.count() || position == null
                        || (style == 0 && (version == PLAQUE_VERSION || plaquePanel != 0 || !description.isEmpty()
                                || position != TextPosition.ABOVE))) {
                    throw new IOException("Invalid project plaque or panel number");
                }
                plaque = new PaintingPlaque(style, description, position);
            }
            int width = input.readUnsignedShort();
            int height = input.readUnsignedShort();
            if (!PaintingFormat.isWallSize(width, height)) {
                throw new IOException("Invalid project canvas dimensions");
            }
            double focalX = readRange(input, 0, 1);
            double focalY = readRange(input, 0, 1);
            double zoom = readRange(input, 1, PaintArtwork.MAX_ZOOM);
            double smoothness = readRange(input, 0, 1);
            BufferedImage source = readSource(input);
            int active = input.readUnsignedByte();
            List<PaintDocument.LayerState> layers = readLayers(input, source != null, active);
            if (input.read() != -1) {
                throw new IOException("Unexpected data after the project layers");
            }
            var document = new PaintDocument.Project(source, width, height, focalX, focalY, zoom, smoothness, active, layers);
            return new PaintProjectFile(document, PaintingItem.sanitizeTitle(title), glow, framing, panels, plaque, plaquePanel);
        }
    }

    void write(Path path) throws IOException {
        Path target = path.toAbsolutePath().normalize();
        Path temporary = Files.createTempFile(target.getParent(), ".pupsipainting-", ".tmp");
        try {
            try (var output = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(temporary))))) {
                output.writeInt(MAGIC);
                int version = fileVersion();
                output.writeInt(version);
                output.writeUTF(PaintingItem.sanitizeTitle(title));
                output.writeBoolean(glow);
                output.writeByte(framing.packed());
                if (version >= PANELS_VERSION) {
                    output.writeByte(panels.networkId());
                }
                if (version >= PLAQUE_VERSION) {
                    int panelIndex = plaque.enabled() ? plaquePanel : 0;
                    if (panelIndex < 0 || panelIndex >= panels.count()) {
                        throw new IOException("Invalid project plaque panel number");
                    }
                    output.writeByte(plaque.style());
                    output.writeByte(panelIndex);
                    output.writeUTF(plaque.description());
                    if (version >= PLAQUE_TEXT_POSITION_VERSION) {
                        output.writeByte(plaque.textPosition().networkId());
                    }
                }
                output.writeShort(document.width());
                output.writeShort(document.height());
                output.writeDouble(document.focalX());
                output.writeDouble(document.focalY());
                output.writeDouble(document.zoom());
                output.writeDouble(document.smoothness());
                writeSource(output, document.source());
                output.writeByte(document.activeLayer());
                writeLayers(output, document.layers());
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private int fileVersion() {
        if (framing.profile() != PaintingFrameProfile.WAVE) {
            return FRAME_PROFILE_VERSION;
        }
        if (plaque.textPosition() != TextPosition.ABOVE) {
            return PLAQUE_TEXT_POSITION_VERSION;
        }
        if (framing.size() != PaintingFrameSize.STANDARD) {
            return FRAME_SIZE_VERSION;
        }
        if (plaque.enabled()) {
            return PLAQUE_VERSION;
        }
        if (panels != PaintingPanels.SINGLE) {
            return PANELS_VERSION;
        }
        return framing.outside() ? OUTSIDE_FRAME_VERSION : LEGACY_VERSION;
    }

    private static String readName(DataInputStream input, int limit) throws IOException {
        String text = input.readUTF();
        if (text.length() > limit) {
            throw new IOException("Project text is too long");
        }
        return text;
    }

    private static double readRange(DataInputStream input, double min, double max) throws IOException {
        double value = input.readDouble();
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IOException("Invalid project crop value");
        }
        return value;
    }

    private static BufferedImage readSource(DataInputStream input) throws IOException {
        int width = input.readUnsignedShort();
        int height = input.readUnsignedShort();
        if (width == 0 && height == 0) {
            return null;
        }
        if (width == 0 || height == 0 || width > PaintImage.MAX_WORKING_EDGE || height > PaintImage.MAX_WORKING_EDGE) {
            throw new IOException("Invalid project source dimensions");
        }
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            readPixels(input, row);
            image.setRGB(0, y, width, 1, row, 0, width);
        }
        return image;
    }

    private static void writeSource(DataOutputStream output, BufferedImage image) throws IOException {
        if (image == null) {
            output.writeShort(0);
            output.writeShort(0);
            return;
        }
        int width = image.getWidth();
        output.writeShort(width);
        output.writeShort(image.getHeight());
        int[] row = new int[width];
        for (int y = 0; y < image.getHeight(); y++) {
            image.getRGB(0, y, width, 1, row, 0, width);
            writePixels(output, row);
        }
    }

    private static List<PaintDocument.LayerState> readLayers(DataInputStream input, boolean hasSource, int active) throws IOException {
        int count = input.readUnsignedByte();
        if (count < 1 || count > PaintDocument.MAX_LAYERS || active >= count) {
            throw new IOException("Invalid project layer count or active layer");
        }
        List<PaintDocument.LayerState> layers = new ArrayList<>(count);
        boolean foundSource = false;
        for (int i = 0; i < count; i++) {
            String name = readName(input, PaintDocument.MAX_LAYER_NAME);
            boolean visible = input.readBoolean();
            boolean sourceBacked = input.readBoolean();
            int width = input.readUnsignedShort();
            int height = input.readUnsignedShort();
            if (!PaintingFormat.isWallSize(width, height) || sourceBacked && (!hasSource || foundSource)) {
                throw new IOException("Invalid project layer dimensions or source");
            }
            foundSource |= sourceBacked;
            int[] pixels = new int[width * height];
            readPixels(input, pixels);
            int maskBytes = input.readUnsignedShort();
            if (maskBytes > (sourceBacked ? (pixels.length + 7) / 8 : 0)) {
                throw new IOException("Invalid project layer mask length");
            }
            byte[] mask = input.readNBytes(maskBytes);
            if (mask.length != maskBytes) {
                throw new EOFException("Incomplete project layer mask");
            }
            BitSet overrides = BitSet.valueOf(mask);
            if (overrides.length() > pixels.length) {
                throw new IOException("Invalid project layer mask index");
            }
            layers.add(new PaintDocument.LayerState(name, visible, sourceBacked, width, height, pixels,
                    sourceBacked ? overrides : null));
        }
        return List.copyOf(layers);
    }

    private static void writeLayers(DataOutputStream output, List<PaintDocument.LayerState> layers) throws IOException {
        output.writeByte(layers.size());
        for (var layer : layers) {
            output.writeUTF(layer.name());
            output.writeBoolean(layer.visible());
            output.writeBoolean(layer.sourceBacked());
            output.writeShort(layer.width());
            output.writeShort(layer.height());
            writePixels(output, layer.pixels());
            byte[] mask = layer.sourceBacked() ? layer.overrides().toByteArray() : new byte[0];
            output.writeShort(mask.length);
            output.write(mask);
        }
    }

    private static void readPixels(DataInputStream input, int[] pixels) throws IOException {
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = input.readInt();
        }
    }

    private static void writePixels(DataOutputStream output, int[] pixels) throws IOException {
        for (int pixel : pixels) {
            output.writeInt(pixel);
        }
    }
}
