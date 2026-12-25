package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingDataFactory;
import dev.pupsilandia.paintings.platform.PaintingNbt;
import dev.pupsilandia.paintings.platform.PaintingSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

import javax.annotation.Nullable;
import java.util.UUID;

final class PaintingStore extends PaintingSavedData {
    private static final PaintingDataFactory<PaintingStore> FACTORY =
            new PaintingDataFactory<>(() -> new PaintingStore(new byte[0]), PaintingStore::load);
    private final byte[] png;

    private PaintingStore(byte[] png) {
        this.png = png;
    }

    static UUID add(MinecraftServer server, byte[] png) {
        UUID id = UUID.randomUUID();
        PaintingStore image = new PaintingStore(png);
        FACTORY.store(server.overworld().getDataStorage(), key(id), image);
        return id;
    }

    @Nullable
    static byte[] find(@Nullable MinecraftServer server, UUID id) {
        if (server == null) {
            return null;
        }
        PaintingStore image = FACTORY.find(server.overworld().getDataStorage(), key(id));
        if (image == null || !PaintingFormat.hasSupportedPngHeader(image.png)) {
            return null;
        }
        return image.png;
    }

    private static String key(UUID id) {
        return PupsiPaintings.ID + "_" + id;
    }

    private static PaintingStore load(CompoundTag data) {
        return new PaintingStore(PaintingNbt.bytes(data, "Png"));
    }

    @Override
    protected CompoundTag writePaintingData(CompoundTag data) {
        data.putByteArray("Png", png);
        return data;
    }
}
