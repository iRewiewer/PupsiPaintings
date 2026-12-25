package dev.pupsilandia.paintings.platform;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;

public final class PaintingNbt {
    private PaintingNbt() {
    }

    public static boolean flag(CompoundTag tag, String key) {
        return tag.getBooleanOr(key, false);
    }

    public static byte byteValue(CompoundTag tag, String key) {
        return tag.getByteOr(key, (byte) 0);
    }

    public static int intValue(CompoundTag tag, String key) {
        return tag.getIntOr(key, 0);
    }

    public static long longValue(CompoundTag tag, String key) {
        return tag.getLongOr(key, 0L);
    }

    public static String text(CompoundTag tag, String key) {
        return tag.getStringOr(key, "");
    }

    public static byte[] bytes(CompoundTag tag, String key) {
        return tag.getByteArray(key).orElseGet(() -> new byte[0]);
    }

    public static boolean hasType(CompoundTag tag, String key, int type) {
        Tag entry = tag.get(key);
        return entry != null && entry.getId() == type;
    }

    public static boolean hasNumber(CompoundTag tag, String key) {
        return tag.get(key) instanceof NumericTag;
    }

    public static CompoundTag compound(CompoundTag tag, String key) {
        return tag.getCompoundOrEmpty(key);
    }

    public static CompoundTag compound(ListTag list, int index) {
        return list.getCompoundOrEmpty(index);
    }

    public static ListTag compoundList(CompoundTag tag, String key) {
        return tag.getListOrEmpty(key);
    }

    @Nullable
    public static UUID uuid(CompoundTag tag, String key) {
        if (tag.get(key) instanceof IntArrayTag encoded) {
            int[] words = encoded.getAsIntArray();
            if (words.length == 4) {
                return UUIDUtil.uuidFromIntArray(words);
            }
        }
        return null;
    }

    public static void putUuid(CompoundTag tag, String key, UUID value) {
        // Keep the four-integer encoding used by painting items, world entities and saved light sources.
        tag.put(key, new IntArrayTag(UUIDUtil.uuidToIntArray(value)));
    }
}
