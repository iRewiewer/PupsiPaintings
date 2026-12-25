package dev.pupsilandia.paintings.platform;

import com.mojang.serialization.Codec;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.DimensionDataStorage;

public final class PaintingDataFactory<T extends PaintingSavedData> {
    private final Supplier<T> create;
    private final Codec<T> codec;

    public PaintingDataFactory(Supplier<T> create, Function<CompoundTag, T> read) {
        this.create = create;
        this.codec = CompoundTag.CODEC.xmap(read, saved -> saved.writePaintingData(new CompoundTag()));
    }

    @Nullable
    public T find(DimensionDataStorage storage, String name) {
        return storage.get(type(name));
    }

    public T findOrCreate(DimensionDataStorage storage, String name) {
        return storage.computeIfAbsent(type(name));
    }

    public void store(DimensionDataStorage storage, String name, T data) {
        storage.set(type(name), data);
    }

    private SavedDataType<T> type(String name) {
        // Vanilla keys each world's cache and filename by the saved-data ID.
        // Command storage leaves the mod's painting and light tags intact during data fixes.
        return new SavedDataType<>(name, create, codec, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    }
}
