package dev.pupsilandia.paintings.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class PaintingReach {
    private PaintingReach() {
    }

    public static boolean canReach(Player player, Entity entity, double padding) {
        return player.canInteractWithEntity(entity, padding);
    }

    public static boolean canReach(Player player, BlockPos pos, double padding) {
        return player.canInteractWithBlock(pos, padding);
    }

    public static double blockReach(Player player) {
        return player.blockInteractionRange();
    }
}
