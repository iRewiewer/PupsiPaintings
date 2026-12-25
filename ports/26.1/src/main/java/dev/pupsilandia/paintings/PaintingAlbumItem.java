package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.client.PaintingScreens;
import dev.pupsilandia.paintings.client.PaintingAlbumScreen;
import dev.pupsilandia.paintings.platform.PaintingNbt;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class PaintingAlbumItem extends PaintingAlbumStackItem {
    private static final int CAPACITY = 32;
    private static final String DATA_TAG = "PupsiPaintingAlbum";
    private static final String ITEMS_TAG = "Items";
    private static final String REVISION_TAG = "Revision";

    PaintingAlbumItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            Client.openScreen(player, hand);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide() && player != null) {
            Client.openScreen(player, context.getHand());
        }
        return context.getLevel().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack album, ItemStack source, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursorAccess) {
        if (!canDeposit(album, source, slot, action, player)) {
            return false;
        }
        ListTag items = storedItems(album);
        if (hasRoom(items, player)) {
            store(album, items, source.split(1), player.level().registryAccess());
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
                store(album, items, painting, player.level().registryAccess());
            }
        }
        return true;
    }

    @Override
    protected void addAlbumTooltip(ItemStack album, @Nullable HolderLookup.Provider registries, Consumer<Component> tooltip) {
        int count = paintings(album, registries).size();
        tooltip.accept(Component.translatable("tooltip.pupsipaintings.album_count", count, CAPACITY)
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.pupsipaintings.album_add").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    public static UUID revision(ItemStack album) {
        CompoundTag data = albumData(album);
        return data == null ? null : PaintingNbt.uuid(data, REVISION_TAG);
    }

    public static List<ItemStack> paintings(ItemStack album, @Nullable HolderLookup.Provider registries) {
        ListTag items = storedItems(album);
        List<ItemStack> paintings = new ArrayList<>();
        for (int index = 0; index < Math.min(items.size(), CAPACITY); index++) {
            ItemStack painting = readPainting(items, index, registries);
            if (!painting.isEmpty()) {
                paintings.add(painting);
            }
        }
        return List.copyOf(paintings);
    }

    static ItemStack painting(ItemStack album, int page, HolderLookup.Provider registries) {
        ListTag items = storedItems(album);
        int index = storedIndex(items, page, registries);
        return index < 0 ? ItemStack.EMPTY : readPainting(items, index, registries);
    }

    static void remove(ItemStack album, int page, HolderLookup.Provider registries) {
        ListTag items = storedItems(album);
        int index = storedIndex(items, page, registries);
        if (index >= 0) {
            items = items.copy();
            items.remove(index);
            writeItems(album, items);
        }
    }

    static boolean move(ItemStack album, int from, int to, HolderLookup.Provider registries) {
        if (from == to) {
            return false;
        }
        ListTag items = storedItems(album);
        int source = storedIndex(items, from, registries);
        int destination = storedIndex(items, to, registries);
        if (source < 0 || destination < 0) {
            return false;
        }
        // Move the original compound to the destination's ordinal, shifting the entries between them.
        items = items.copy();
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
            player.sendOverlayMessage(Component.translatable("message.pupsipaintings.album_full"));
        }
        // The click handlers still return true so vanilla does not swap the two stacks.
        return false;
    }

    private static ListTag storedItems(ItemStack album) {
        CompoundTag data = albumData(album);
        return data == null ? new ListTag() : PaintingNbt.compoundList(data, ITEMS_TAG);
    }

    @Nullable
    private static CompoundTag albumData(ItemStack album) {
        return album.is(PupsiPaintings.PAINTING_ALBUM.get()) && album.getCount() == 1
                ? PaintingStackData.read(album, DATA_TAG) : null;
    }

    private static ItemStack readPainting(ListTag items, int index, @Nullable HolderLookup.Provider registries) {
        ItemStack painting = PaintingStackData.readStored(PaintingNbt.compound(items, index), registries);
        return painting.getCount() == 1 && PaintingItem.imageId(painting) != null ? painting : ItemStack.EMPTY;
    }

    private static int storedIndex(ListTag items, int page, HolderLookup.Provider registries) {
        if (page < 0 || page >= Math.min(items.size(), CAPACITY)) {
            return -1;
        }
        // The screen skips damaged entries. Resolve its page numbers among the valid items.
        for (int index = 0; index < Math.min(items.size(), CAPACITY); index++) {
            if (!readPainting(items, index, registries).isEmpty()) {
                if (page == 0) {
                    return index;
                }
                page--;
            }
        }
        return -1;
    }

    private static void store(ItemStack album, ListTag items, ItemStack painting, HolderLookup.Provider registries) {
        items = items.copy();
        items.add(PaintingStackData.writeStored(painting, registries));
        writeItems(album, items);
    }

    private static void writeItems(ItemStack album, ListTag items) {
        PaintingStackData.edit(album, DATA_TAG, data -> {
            if (items.isEmpty()) {
                data.remove(ITEMS_TAG);
            } else {
                data.put(ITEMS_TAG, items);
            }
            PaintingNbt.putUuid(data, REVISION_TAG, UUID.randomUUID());
        });
    }

    private static final class Client {
        private static void openScreen(Player player, InteractionHand hand) {
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
            PaintingScreens.open(Minecraft.getInstance(), new PaintingAlbumScreen(hand, slot));
        }
    }
}
