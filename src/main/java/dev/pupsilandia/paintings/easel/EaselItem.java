package dev.pupsilandia.paintings.easel;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

final class EaselItem extends Item {
    EaselItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos at = new BlockPlaceContext(context).getClickedPos();
        Player player = context.getPlayer();
        if (player == null || player.isSpectator() || !level.isInWorldBounds(at)
                || !level.getWorldBorder().isWithinBounds(at) || !level.mayInteract(player, at)
                || !player.mayUseItemAt(at, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.FAIL;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        EaselEntity easel = new EaselEntity(Easels.EASEL_ENTITY.get(), level);
        easel.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        easel.setFacing(context.getHorizontalDirection().getOpposite());
        if (!easel.canStand() || !level.addFreshEntity(easel)) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.easel_floor"), true);
            return InteractionResult.FAIL;
        }
        easel.playPlaceSound();
        level.gameEvent(player, GameEvent.ENTITY_PLACE, easel.position());
        if (!player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }
}
