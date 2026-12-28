package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import net.minecraft.nbt.CompoundTag;

import java.util.Objects;

public record PaintingFraming(PaintingFrame style, boolean outside, PaintingFrameSize size, PaintingFrameProfile profile) {
    public static final PaintingFraming NONE = new PaintingFraming(PaintingFrame.NONE, false);
    private static final String OUTSIDE_TAG = "FrameOutside";
    private static final String SIZE_TAG = "FrameSize";
    private static final String PROFILE_TAG = "FrameProfile";
    // Standard and Wave use zero bits, preserving the previous packed values.
    private static final int OUTSIDE_FLAG = 0x80;
    private static final int STYLE_MASK = 0x0F;
    private static final int SIZE_SHIFT = 4;
    private static final int SIZE_MASK = 0x30;
    private static final int PROFILE_SHIFT = 6;
    private static final int PROFILE_MASK = 0x40;

    public PaintingFraming(PaintingFrame style, boolean outside) {
        this(style, outside, PaintingFrameSize.STANDARD);
    }

    public PaintingFraming(PaintingFrame style, boolean outside, PaintingFrameSize size) {
        this(style, outside, size, PaintingFrameProfile.WAVE);
    }

    public PaintingFraming {
        Objects.requireNonNull(style);
        Objects.requireNonNull(size);
        Objects.requireNonNull(profile);
        if (style == PaintingFrame.NONE) {
            outside = false;
            size = PaintingFrameSize.STANDARD;
            profile = PaintingFrameProfile.WAVE;
        }
    }

    public int packed() {
        return style.networkId() | (size.networkId() << SIZE_SHIFT) | (profile.networkId() << PROFILE_SHIFT)
                | (outside ? OUTSIDE_FLAG : 0);
    }

    public static PaintingFraming unpack(int packed) {
        if ((packed & ~(STYLE_MASK | SIZE_MASK | PROFILE_MASK | OUTSIDE_FLAG)) != 0) {
            return NONE;
        }
        var style = PaintingFrame.byNetworkId(packed & STYLE_MASK);
        var size = PaintingFrameSize.byNetworkId((packed & SIZE_MASK) >>> SIZE_SHIFT);
        var profile = PaintingFrameProfile.byNetworkId((packed & PROFILE_MASK) >>> PROFILE_SHIFT);
        return style == PaintingFrame.NONE ? NONE : new PaintingFraming(style, (packed & OUTSIDE_FLAG) != 0, size, profile);
    }

    public void write(CompoundTag tag) {
        style.write(tag);
        if (outside) {
            tag.putBoolean(OUTSIDE_TAG, true);
        } else {
            tag.remove(OUTSIDE_TAG);
        }
        if (size == PaintingFrameSize.STANDARD) {
            tag.remove(SIZE_TAG);
        } else {
            tag.putByte(SIZE_TAG, (byte) size.networkId());
        }
        if (profile == PaintingFrameProfile.WAVE) {
            tag.remove(PROFILE_TAG);
        } else {
            tag.putByte(PROFILE_TAG, (byte) profile.networkId());
        }
    }

    public static PaintingFraming read(CompoundTag tag) {
        var style = PaintingFrame.read(tag);
        return style == PaintingFrame.NONE ? NONE : new PaintingFraming(style, PaintingNbt.flag(tag, OUTSIDE_TAG),
                PaintingFrameSize.byNetworkId(PaintingNbt.byteValue(tag, SIZE_TAG)),
                PaintingFrameProfile.byNetworkId(PaintingNbt.byteValue(tag, PROFILE_TAG)));
    }
}
