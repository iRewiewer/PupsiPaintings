package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;

public record PaintingLighting(boolean glow, int level, int emissionLevel) {
    public static final int MAX_LEVEL = 15;
    public static final PaintingLighting NORMAL = new PaintingLighting(false, 0, 0);

    private static final String GLOW_TAG = "Glow";
    private static final String LEVEL_TAG = "GlowLevel";
    private static final String EMITS_LIGHT_TAG = "EmitsLight";
    private static final String EMISSION_LEVEL_TAG = "EmissionLevel";
    private static final int GLOW_FLAG = 1 << 4;
    private static final int EMITS_LIGHT_FLAG = 1 << 5;
    private static final int EMISSION_SHIFT = 6;

    public PaintingLighting {
        level = glow ? Math.max(0, Math.min(MAX_LEVEL, level)) : 0;
        emissionLevel = glow ? Math.max(0, Math.min(MAX_LEVEL, emissionLevel)) : 0;
    }

    public void write(CompoundTag tag) {
        if (glow) {
            tag.putBoolean(GLOW_TAG, true);
            tag.putInt(LEVEL_TAG, level);
            // Keep the flag readable by versions that used a separate checkbox.
            tag.putBoolean(EMITS_LIGHT_TAG, emissionLevel > 0);
            tag.putInt(EMISSION_LEVEL_TAG, emissionLevel);
        } else {
            tag.remove(GLOW_TAG);
            tag.remove(LEVEL_TAG);
            tag.remove(EMITS_LIGHT_TAG);
            tag.remove(EMISSION_LEVEL_TAG);
        }
    }

    public static PaintingLighting read(@Nullable CompoundTag tag) {
        if (tag == null || !PaintingNbt.flag(tag, GLOW_TAG)) {
            return NORMAL;
        }
        int level = PaintingNbt.intValue(tag, LEVEL_TAG);
        int emissionLevel = 0;
        if (PaintingNbt.flag(tag, EMITS_LIGHT_TAG)) {
            // Paintings stored before the split used the canvas brightness for room light too.
            emissionLevel = PaintingNbt.hasNumber(tag, EMISSION_LEVEL_TAG)
                    ? PaintingNbt.intValue(tag, EMISSION_LEVEL_TAG) : level;
        }
        return new PaintingLighting(true, level, emissionLevel);
    }

    // Keep the packed layout and derive the old emission flag from the current level.
    public int packed() {
        return level | (glow ? GLOW_FLAG : 0) | (emissionLevel > 0 ? EMITS_LIGHT_FLAG : 0) | (emissionLevel << EMISSION_SHIFT);
    }

    public static PaintingLighting unpack(int packed) {
        if ((packed & GLOW_FLAG) == 0) {
            return NORMAL;
        }
        int emissionLevel = (packed & EMITS_LIGHT_FLAG) == 0 ? 0 : (packed >>> EMISSION_SHIFT) & MAX_LEVEL;
        return new PaintingLighting(true, packed & MAX_LEVEL, emissionLevel);
    }
}
