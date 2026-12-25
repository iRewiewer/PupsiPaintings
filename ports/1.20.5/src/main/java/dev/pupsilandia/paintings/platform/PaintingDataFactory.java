package dev.pupsilandia.paintings.platform;

import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

public final class PaintingDataFactory<T extends SavedData> {
    private final SavedData.Factory<T> factory;

    public PaintingDataFactory(Supplier<T> create, Function<CompoundTag, T> read) {
        // Command storage leaves the mod's painting and light data intact during vanilla migrations.
        factory = new SavedData.Factory<>(create, (data, registries) -> read.apply(data),
                DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    }

    public T find(DimensionDataStorage storage, String name) {
        return storage.get(factory, name);
    }

    public T findOrCreate(DimensionDataStorage storage, String name) {
        return storage.computeIfAbsent(factory, name);
    }
}
