package dev.pupsilandia.paintings.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class PaintingReach {
    private PaintingReach() {
    }

    public static boolean canReach(Player player, Entity entity, double padding) {
        double reach = (player.isCreative() ? 6.0 : 3.0) + padding;
        return entity.getBoundingBox().distanceToSqr(player.getEyePosition()) <= reach * reach;
    }

    public static boolean canReach(Player player, BlockPos pos, double padding) {
        double reach = blockReach(player) + padding;
        return player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= reach * reach;
    }

    public static double blockReach(Player player) {
        return player.isCreative() ? 5.0 : 4.5;
    }
}
