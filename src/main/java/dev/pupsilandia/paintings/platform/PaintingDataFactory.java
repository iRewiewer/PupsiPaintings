package dev.pupsilandia.paintings.platform;

import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

public final class PaintingDataFactory<T extends SavedData> {
    private final Supplier<T> create;
    private final Function<CompoundTag, T> read;

    public PaintingDataFactory(Supplier<T> create, Function<CompoundTag, T> read) {
        this.create = create;
        this.read = read;
    }

    public T find(DimensionDataStorage storage, String name) {
        return storage.get(read, name);
    }

    public T findOrCreate(DimensionDataStorage storage, String name) {
        return storage.computeIfAbsent(read, create, name);
    }
}
