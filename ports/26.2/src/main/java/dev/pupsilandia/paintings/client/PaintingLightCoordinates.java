package dev.pupsilandia.paintings.client;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;

final class PaintingLightCoordinates {
    private PaintingLightCoordinates() {
    }

    static int read(BlockAndLightGetter world, BlockPos position) {
        return LightCoordsUtil.getLightCoords(world, position);
    }
}
