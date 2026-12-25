package dev.pupsilandia.paintings.platform;

import net.minecraft.resources.ResourceLocation;

public final class PaintingIdentifiers {
    private PaintingIdentifiers() {
    }

    public static ResourceLocation id(String namespace, String path) {
        ResourceLocation location = ResourceLocation.tryBuild(namespace, path);
        if (location == null) {
            throw new IllegalArgumentException("Invalid resource identifier " + namespace + ":" + path);
        }
        return location;
    }

    public static ResourceLocation id(String fullId) {
        ResourceLocation location = ResourceLocation.tryParse(fullId);
        if (location == null) {
            throw new IllegalArgumentException("Invalid resource identifier " + fullId);
        }
        return location;
    }
}
