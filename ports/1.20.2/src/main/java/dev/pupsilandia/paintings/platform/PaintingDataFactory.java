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
        // Forge 48 expects a data fix type. Command storage leaves arbitrary mod fields intact.
        factory = new SavedData.Factory<>(create, read, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    }

    public T find(DimensionDataStorage storage, String name) {
        return storage.get(factory, name);
    }

    public T findOrCreate(DimensionDataStorage storage, String name) {
        return storage.computeIfAbsent(factory, name);
    }
}
