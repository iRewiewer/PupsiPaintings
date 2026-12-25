package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.client.PaintingAlbumScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class PaintingAlbumItem extends Item {
    private static final int CAPACITY = 32;
    private static final String DATA_TAG = "PupsiPaintingAlbum";
    private static final String ITEMS_TAG = "Items";
    private static final String REVISION_TAG = "Revision";

    PaintingAlbumItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            Client.openScreen(player, hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide() && player != null) {
            Client.openScreen(player, context.getHand());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack album, ItemStack source, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursorAccess) {
        if (!canDeposit(album, source, slot, action, player)) {
            return false;
        }
        ListTag items = storedItems(album);
        if (hasRoom(items, player)) {
            store(album, items, source.split(1));
            slot.setChanged();
        }
        return true;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack album, Slot slot, ClickAction action, Player player) {
        if (!canDeposit(album, slot.getItem(), slot, action, player)) {
            return false;
        }
        ListTag items = storedItems(album);
        if (hasRoom(items, player)) {
            ItemStack painting = slot.safeTake(1, 1, player);
            if (!painting.isEmpty()) {
                store(album, items, painting);
            }
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack album, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pupsipaintings.album_count", paintings(album).size(), CAPACITY)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.pupsipaintings.album_add").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    public static UUID revision(ItemStack album) {
        CompoundTag data = albumData(album);
        return data != null && data.hasUUID(REVISION_TAG) ? data.getUUID(REVISION_TAG) : null;
    }

    public static List<ItemStack> paintings(ItemStack album) {
        ListTag items = storedItems(album);
        List<ItemStack> paintings = new ArrayList<>();
        for (int index = 0; index < Math.min(items.size(), CAPACITY); index++) {
            ItemStack painting = readPainting(items, index);
            if (!painting.isEmpty()) {
                paintings.add(painting);
            }
        }
        return List.copyOf(paintings);
    }

    static ItemStack painting(ItemStack album, int page) {
        ListTag items = storedItems(album);
        int index = storedIndex(items, page);
        return index < 0 ? ItemStack.EMPTY : readPainting(items, index);
    }

    static void remove(ItemStack album, int page) {
        ListTag items = storedItems(album);
        int index = storedIndex(items, page);
        if (index >= 0) {
            items.remove(index);
            writeItems(album, items);
        }
    }

    static boolean move(ItemStack album, int from, int to) {
        if (from == to) {
            return false;
        }
        ListTag items = storedItems(album);
        int source = storedIndex(items, from);
        int destination = storedIndex(items, to);
        if (source < 0 || destination < 0) {
            return false;
        }
        // Move the original compound to the destination's ordinal, shifting the entries between them.
        Tag painting = items.remove(source);
        items.add(destination, painting);
        writeItems(album, items);
        return true;
    }

    private static boolean canDeposit(ItemStack album, ItemStack source, Slot slot, ClickAction action, Player player) {
        return action == ClickAction.SECONDARY && album.getCount() == 1 && !player.isSpectator()
                && PaintingItem.imageId(source) != null && slot.allowModification(player);
    }

    private static boolean hasRoom(ListTag items, Player player) {
        if (items.size() < CAPACITY) {
            return true;
        }
        if (player.level().isClientSide()) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.album_full"), true);
        }
        // The click handlers still return true so vanilla does not swap the two stacks.
        return false;
    }

    private static ListTag storedItems(ItemStack album) {
        CompoundTag data = albumData(album);
        return data == null ? new ListTag() : data.getList(ITEMS_TAG, Tag.TAG_COMPOUND);
    }

    @Nullable
    private static CompoundTag albumData(ItemStack album) {
        return album.is(PupsiPaintings.PAINTING_ALBUM.get()) && album.getCount() == 1
                ? album.getTagElement(DATA_TAG) : null;
    }

    private static ItemStack readPainting(ListTag items, int index) {
        ItemStack painting = ItemStack.of(items.getCompound(index));
        return painting.getCount() == 1 && PaintingItem.imageId(painting) != null ? painting : ItemStack.EMPTY;
    }

    private static int storedIndex(ListTag items, int page) {
        if (page < 0 || page >= Math.min(items.size(), CAPACITY)) {
            return -1;
        }
        // The screen skips damaged entries. Resolve its page numbers among the valid items.
        for (int index = 0; index < Math.min(items.size(), CAPACITY); index++) {
            if (!readPainting(items, index).isEmpty()) {
                if (page == 0) {
                    return index;
                }
                page--;
            }
        }
        return -1;
    }

    private static void store(ItemStack album, ListTag items, ItemStack painting) {
        items.add(painting.save(new CompoundTag()));
        writeItems(album, items);
    }

    private static void writeItems(ItemStack album, ListTag items) {
        CompoundTag data = album.getOrCreateTagElement(DATA_TAG);
        if (items.isEmpty()) {
            data.remove(ITEMS_TAG);
        } else {
            data.put(ITEMS_TAG, items);
        }
        data.putUUID(REVISION_TAG, UUID.randomUUID());
    }

    private static final class Client {
        private static void openScreen(Player player, InteractionHand hand) {
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
            Minecraft.getInstance().setScreen(new PaintingAlbumScreen(hand, slot));
        }
    }
}
