package dev.pupsilandia.paintings.light;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class PaintingLightHooks {
    private static PaintingLightBlock frameLight;

    private PaintingLightHooks() {
    }

    public static void register() {
        frameLight = Registry.register(BuiltInRegistries.BLOCK, PupsiPaintings.id("painting_light"), new PaintingLightBlock());
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> PaintingLights.onEntityUnload(entity));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, newChunk) -> PaintingLights.onChunkLoad(level, chunk));
        ServerLevelEvents.UNLOAD.register((server, level) -> PaintingLights.onLevelUnload(level));
        ServerTickEvents.END_LEVEL_TICK.register(PaintingLights::onLevelTick);
    }

    static PaintingLightBlock block() {
        return frameLight;
    }
}
