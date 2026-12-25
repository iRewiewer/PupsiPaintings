package dev.pupsilandia.paintings.client;

import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

final class PaintClientPaths {
    private PaintClientPaths() {
    }

    static Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }
}
