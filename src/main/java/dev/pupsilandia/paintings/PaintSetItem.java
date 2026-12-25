package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.client.PaintScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class PaintSetItem extends Item {
    PaintSetItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            Client.openScreen(hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide() && context.getPlayer() != null) {
            Client.openScreen(context.getHand());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    static int findSupply(Player player, InteractionHand preferredHand) {
        var inventory = player.getInventory();
        int preferred = preferredHand == InteractionHand.MAIN_HAND ? inventory.selected : Inventory.SLOT_OFFHAND;
        int other = preferredHand == InteractionHand.MAIN_HAND ? Inventory.SLOT_OFFHAND : inventory.selected;
        Item paintSet = PupsiPaintings.PAINT_SET.get();
        if (inventory.getItem(preferred).is(paintSet)) {
            return preferred;
        }
        if (inventory.getItem(other).is(paintSet)) {
            return other;
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (inventory.getItem(slot).is(paintSet)) {
                return slot;
            }
        }
        return -1;
    }

    private static final class Client {
        private static void openScreen(InteractionHand hand) {
            Minecraft.getInstance().setScreen(new PaintScreen(hand));
        }
    }
}
