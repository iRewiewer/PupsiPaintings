package dev.pupsilandia.paintings;

public enum PaintingFrameSize {
    THIN(1, 0.65F),
    STANDARD(0, 1.0F),
    WIDE(2, 1.55F);

    private final int networkId;
    private final float scale;

    PaintingFrameSize(int networkId, float scale) {
        this.networkId = networkId;
        this.scale = scale;
    }

    public float scale() {
        return scale;
    }

    int networkId() {
        return networkId;
    }

    static PaintingFrameSize byNetworkId(int id) {
        return switch (id) {
            case 1 -> THIN;
            case 2 -> WIDE;
            default -> STANDARD;
        };
    }
}
