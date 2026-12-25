package dev.pupsilandia.paintings;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.UUID;

final class PaintingStore extends SavedData {
    private final byte[] png;

    private PaintingStore(byte[] png) {
        this.png = png;
    }

    static UUID add(MinecraftServer server, byte[] png) {
        UUID id = UUID.randomUUID();
        PaintingStore image = new PaintingStore(png);
        server.overworld().getDataStorage().set(key(id), image);
        image.setDirty();
        return id;
    }

    @Nullable
    static byte[] find(@Nullable MinecraftServer server, UUID id) {
        if (server == null) {
            return null;
        }
        PaintingStore image = server.overworld().getDataStorage().get(PaintingStore::load, key(id));
        if (image == null || !PaintingFormat.hasSupportedPngHeader(image.png)) {
            return null;
        }
        return image.png;
    }

    private static String key(UUID id) {
        return PupsiPaintings.ID + "_" + id;
    }

    private static PaintingStore load(CompoundTag data) {
        return new PaintingStore(data.getByteArray("Png"));
    }

    @Override
    public CompoundTag save(CompoundTag data) {
        data.putByteArray("Png", png);
        return data;
    }
}
