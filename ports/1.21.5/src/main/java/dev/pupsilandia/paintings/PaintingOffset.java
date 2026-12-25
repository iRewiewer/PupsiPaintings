package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

/** Wall-space pixels, positive to the viewer's right and upwards. */
public record PaintingOffset(int horizontal, int vertical) {
    public static final int LIMIT = 16;
    public static final PaintingOffset ZERO = new PaintingOffset(0, 0);

    public PaintingOffset {
        horizontal = Mth.clamp(horizontal, -LIMIT, LIMIT);
        vertical = Mth.clamp(vertical, -LIMIT, LIMIT);
    }

    public static PaintingOffset read(CompoundTag tag) {
        return new PaintingOffset(PaintingNbt.intValue(tag, "OffsetX"), PaintingNbt.intValue(tag, "OffsetY"));
    }

    public void write(CompoundTag tag) {
        writeAxis(tag, "OffsetX", horizontal);
        writeAxis(tag, "OffsetY", vertical);
    }

    private static void writeAxis(CompoundTag tag, String key, int value) {
        if (value == 0) {
            tag.remove(key);
        } else {
            tag.putByte(key, (byte) value);
        }
    }

    static PaintingOffset read(FriendlyByteBuf buffer) {
        return new PaintingOffset(buffer.readByte(), buffer.readByte());
    }

    void write(FriendlyByteBuf buffer) {
        buffer.writeByte(horizontal);
        buffer.writeByte(vertical);
    }

    public int packed() {
        return (horizontal & 0xFF) | ((vertical & 0xFF) << 8);
    }

    public static PaintingOffset unpack(int packed) {
        return new PaintingOffset((byte) packed, (byte) (packed >> 8));
    }
}
