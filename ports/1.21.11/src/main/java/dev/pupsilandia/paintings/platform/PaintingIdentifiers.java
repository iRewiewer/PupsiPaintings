package dev.pupsilandia.paintings.platform;

import net.minecraft.resources.Identifier;

public final class PaintingIdentifiers {
    private PaintingIdentifiers() {
    }

    public static Identifier id(String namespace, String path) {
        Identifier location = Identifier.tryBuild(namespace, path);
        if (location == null) {
            throw new IllegalArgumentException("Invalid resource identifier " + namespace + ":" + path);
        }
        return location;
    }

    public static Identifier id(String fullId) {
        Identifier location = Identifier.tryParse(fullId);
        if (location == null) {
            throw new IllegalArgumentException("Invalid resource identifier " + fullId);
        }
        return location;
    }
}
