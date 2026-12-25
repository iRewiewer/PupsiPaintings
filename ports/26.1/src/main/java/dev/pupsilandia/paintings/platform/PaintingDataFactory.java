package dev.pupsilandia.paintings.platform;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import dev.pupsilandia.paintings.PupsiPaintings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtException;
import net.minecraft.nbt.ReportedNbtException;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.slf4j.Logger;

public final class PaintingDataFactory<T extends PaintingSavedData> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DataFixTypes DATA_FIX = DataFixTypes.SAVED_DATA_COMMAND_STORAGE;
    private final Supplier<T> create;
    private final Codec<T> codec;
    private final Function<CompoundTag, T> read;

    public PaintingDataFactory(Supplier<T> create, Function<CompoundTag, T> read) {
        this.create = create;
        this.read = read;
        this.codec = CompoundTag.CODEC.xmap(read, saved -> saved.writePaintingData(new CompoundTag()));
    }

    @Nullable
    public T find(SavedDataStorage storage, String name, Path legacyFile) {
        try {
            return loadExisting(storage, name, legacyFile);
        } catch (IOException failure) {
            LOGGER.warn("Could not load legacy PupsiPaintings data from {}", legacyFile, failure);
            return null;
        }
    }

    @Nullable
    private T loadExisting(SavedDataStorage storage, String name, Path legacyFile) throws IOException {
        SavedDataType<T> type = type(name);
        T current = storage.get(type);
        if (current != null || Files.notExists(legacyFile, LinkOption.NOFOLLOW_LINKS)) {
            return current;
        }
        // Vanilla's file upgrade only relocates known data. Keep the legacy mod file intact.
        CompoundTag old;
        try {
            int version = SharedConstants.getCurrentVersion().dataVersion().version();
            old = storage.readTagFromDisk(legacyFile, DATA_FIX, version);
        } catch (NbtException | ReportedNbtException failure) {
            throw new IOException("Could not decode legacy saved data", failure);
        }
        CompoundTag data = old.getCompound("data")
                .orElseThrow(() -> new IOException("Legacy saved data is missing its data tag"));
        T imported = read.apply(data);
        storage.set(type, imported);
        return imported;
    }

    public T findOrCreate(SavedDataStorage storage, String name, Path legacyFile) throws IOException {
        T data = loadExisting(storage, name, legacyFile);
        return data != null ? data : storage.computeIfAbsent(type(name));
    }

    public void store(SavedDataStorage storage, String name, T data) {
        storage.set(type(name), data);
    }

    private SavedDataType<T> type(String name) {
        return new SavedDataType<>(PaintingIdentifiers.id(PupsiPaintings.ID, name), create, codec, DATA_FIX);
    }
}
