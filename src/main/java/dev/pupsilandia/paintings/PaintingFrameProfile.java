package dev.pupsilandia.paintings;

public enum PaintingFrameProfile {
    WAVE(0, "wave"),
    FLAT(1, "flat");

    private final int networkId;
    private final String key;

    PaintingFrameProfile(int networkId, String key) {
        this.networkId = networkId;
        this.key = key;
    }

    public String key() {
        return key;
    }

    int networkId() {
        return networkId;
    }

    static PaintingFrameProfile byNetworkId(int id) {
        return id == FLAT.networkId ? FLAT : WAVE;
    }
}
