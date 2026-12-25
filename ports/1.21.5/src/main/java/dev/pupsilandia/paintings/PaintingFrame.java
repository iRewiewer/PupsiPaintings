package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import net.minecraft.nbt.CompoundTag;

public enum PaintingFrame {
    NONE(0, "none"),
    OAK(1, "oak"),
    DARK_OAK(2, "dark_oak"),
    GILDED(3, "gilded"),
    IRON(4, "iron"),
    STONE(5, "stone"),
    BAMBOO(6, "bamboo"),
    WEATHERED_COPPER(7, "weathered_copper"),
    AMETHYST(8, "amethyst"),
    BLACKSTONE(9, "blackstone"),
    PORCELAIN(10, "porcelain");

    private static final String TAG = "Frame";
    private static final PaintingFrame[] FRAMES = values();
    private final int networkId;
    private final String key;

    PaintingFrame(int networkId, String key) {
        this.networkId = networkId;
        this.key = key;
    }

    public String key() {
        return key;
    }

    public int networkId() {
        return networkId;
    }

    public static PaintingFrame byNetworkId(int id) {
        for (PaintingFrame frame : FRAMES) {
            if (frame.networkId == id) {
                return frame;
            }
        }
        return NONE;
    }

    public static PaintingFrame read(CompoundTag tag) {
        String key = PaintingNbt.text(tag, TAG);
        for (PaintingFrame frame : FRAMES) {
            if (frame.key.equals(key)) {
                return frame;
            }
        }
        return NONE;
    }

    public void write(CompoundTag tag) {
        if (this == NONE) {
            tag.remove(TAG);
        } else {
            tag.putString(TAG, key);
        }
    }
}
