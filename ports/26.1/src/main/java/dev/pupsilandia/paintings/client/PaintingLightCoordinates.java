package dev.pupsilandia.paintings.client;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;

final class PaintingLightCoordinates {
    private PaintingLightCoordinates() {
    }

    static int read(BlockAndLightGetter world, BlockPos position) {
        return LevelRenderer.getLightCoords(world, position);
    }
}
