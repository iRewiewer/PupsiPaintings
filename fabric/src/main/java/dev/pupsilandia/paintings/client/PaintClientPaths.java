package dev.pupsilandia.paintings.client;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

final class PaintClientPaths {
    private PaintClientPaths() {
    }

    static Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }
}
