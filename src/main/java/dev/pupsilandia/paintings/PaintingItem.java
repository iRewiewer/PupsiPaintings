package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.entity.CustomPainting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;

import javax.annotation.Nullable;
import java.util.UUID;

public final class PaintingItem {
    public static final int MAX_TITLE_LENGTH = 48;
    private static final int MAX_AUTHOR_LENGTH = 16;
    private static final String DATA_TAG = "PupsiPainting";

    private PaintingItem() {
    }

    public static ItemStack create(UUID imageId, int widthPixels, int heightPixels) {
        return create(imageId, widthPixels, heightPixels, "", "");
    }

    public static ItemStack create(UUID imageId, int widthPixels, int heightPixels, String title, String author) {
        return create(imageId, widthPixels, heightPixels, title, author, PaintingLighting.NORMAL);
    }

    public static ItemStack create(UUID imageId, int widthPixels, int heightPixels, String title, String author,
                                   PaintingLighting lighting) {
        return create(imageId, widthPixels, heightPixels, title, author, lighting, PaintingFraming.NONE);
    }

    public static ItemStack create(UUID imageId, int widthPixels, int heightPixels, String title, String author,
                                   PaintingLighting lighting, PaintingFrame frame) {
        return create(imageId, widthPixels, heightPixels, title, author, lighting, new PaintingFraming(frame, false));
    }

    public static ItemStack create(UUID imageId, int widthPixels, int heightPixels, String title, String author,
                                   PaintingLighting lighting, PaintingFraming framing) {
        ItemStack stack = new ItemStack(Items.PAINTING);
        CompoundTag painting = stack.getOrCreateTagElement(DATA_TAG);
        String cleanTitle = sanitizeTitle(title);
        String cleanAuthor = sanitizeAuthor(author);
        if (!cleanAuthor.isEmpty()) {
            painting.putString("Author", cleanAuthor);
        }
        writeArtwork(painting, imageId, widthPixels, heightPixels, cleanTitle, lighting, framing);
        stack.setHoverName(hoverName(cleanTitle));
        stack.hideTooltipPart(ItemStack.TooltipPart.ADDITIONAL);
        return stack;
    }

    static ItemStack replaceArtwork(ItemStack original, UUID imageId, int widthPixels, int heightPixels, String title,
                                    PaintingLighting lighting, PaintingFraming framing) {
        if (imageId(original) == null || !PaintingFormat.isWallSize(widthPixels, heightPixels)) {
            throw new IllegalArgumentException("Expected a PupsiPaintings stack and a valid canvas size");
        }
        ItemStack replacement = original.copy();
        String cleanTitle = sanitizeTitle(title);
        writeArtwork(replacement.getOrCreateTagElement(DATA_TAG), imageId, widthPixels, heightPixels, cleanTitle, lighting,
                framing);
        if (!cleanTitle.equals(title(original))) {
            replacement.setHoverName(hoverName(cleanTitle));
        }
        return replacement;
    }

    private static void writeArtwork(CompoundTag painting, UUID imageId, int widthPixels, int heightPixels,
                                     String title, PaintingLighting lighting, PaintingFraming framing) {
        painting.putUUID("Image", imageId);
        painting.putInt("Width", widthPixels);
        painting.putInt("Height", heightPixels);
        if (title.isEmpty()) {
            painting.remove("Title");
        } else {
            painting.putString("Title", title);
        }
        lighting.write(painting);
        framing.write(painting);
    }

    private static Component hoverName(String title) {
        return title.isEmpty() ? Component.translatable("item.pupsipaintings.custom_painting") : Component.literal(title);
    }

    @Nullable
    public static UUID imageId(ItemStack stack) {
        return readImageId(dataOf(stack));
    }

    @Nullable
    public static String author(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        if (readImageId(data) == null) {
            return null;
        }
        String author = sanitizeAuthor(data.getString("Author"));
        return author.isEmpty() ? null : author;
    }

    public static int widthPixels(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return readImageId(data) == null ? 0 : data.getInt("Width");
    }

    public static int heightPixels(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return readImageId(data) == null ? 0 : data.getInt("Height");
    }

    public static PaintingLighting lighting(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return readImageId(data) == null ? PaintingLighting.NORMAL : PaintingLighting.read(data);
    }

    static String title(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return data == null ? "" : sanitizeTitle(data.getString("Title"));
    }

    static PaintingFrame frame(ItemStack stack) {
        return framing(stack).style();
    }

    public static PaintingFraming framing(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return data == null ? PaintingFraming.NONE : PaintingFraming.read(data);
    }

    public static PaintingOffset offset(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return data == null ? PaintingOffset.ZERO : PaintingOffset.read(data);
    }

    public static ItemStack withOffset(ItemStack painting, PaintingOffset offset) {
        CompoundTag data = dataOf(painting);
        if (data != null) {
            offset.write(data);
        }
        return painting;
    }

    public static PaintingPlaque plaque(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return data == null ? PaintingPlaque.NONE : PaintingPlaque.read(data);
    }

    public static ItemStack withPlaque(ItemStack painting, PaintingPlaque plaque) {
        CompoundTag data = dataOf(painting);
        if (data != null) {
            plaque.write(data);
        }
        return painting;
    }

    public static String sanitizeTitle(@Nullable String title) {
        return sanitizeLabel(title, MAX_TITLE_LENGTH);
    }

    public static String sanitizeAuthor(@Nullable String author) {
        return sanitizeLabel(author, MAX_AUTHOR_LENGTH);
    }

    private static String sanitizeLabel(@Nullable String value, int limit) {
        if (value == null) {
            return "";
        }
        String source = value.strip();
        StringBuilder clean = new StringBuilder(Math.min(source.length(), limit));
        for (int offset = 0; offset < source.length() && clean.length() < limit;) {
            int point = source.codePointAt(offset);
            int size = Character.charCount(point);
            offset += size;
            int type = Character.getType(point);
            if (point == '\u00A7' || Character.isISOControl(point) || type == Character.FORMAT
                    || type == Character.SURROGATE || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR) {
                continue;
            }
            if (clean.length() + size > limit) {
                break;
            }
            clean.appendCodePoint(point);
        }
        return clean.toString().strip();
    }

    @Nullable
    private static CompoundTag dataOf(ItemStack stack) {
        return stack.is(Items.PAINTING) ? stack.getTagElement(DATA_TAG) : null;
    }

    @Nullable
    private static UUID readImageId(@Nullable CompoundTag data) {
        if (data == null || !data.hasUUID("Image") || !data.contains("Width", Tag.TAG_INT)
                || !data.contains("Height", Tag.TAG_INT)
                || !PaintingFormat.isWallSize(data.getInt("Width"), data.getInt("Height"))) {
            return null;
        }
        return data.getUUID("Image");
    }

    static void editInAir(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() && event.getEntity().isAlive() && !event.getEntity().isSpectator()
                && imageId(event.getItemStack()) != null && Client.isAimingAtAir()) {
            PaintNetwork.requestHeldEdit(event.getHand());
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static final class Client {
        private static boolean isAimingAtAir() {
            HitResult hit = Minecraft.getInstance().hitResult;
            return hit == null || hit.getType() == HitResult.Type.MISS;
        }
    }

    // Let protection and interaction handlers already on the Forge bus act before custom placement.
    static void place(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        CompoundTag data = dataOf(stack);
        if (data == null || event.getEntity().isSpectator() || event.getUseItem() == Event.Result.DENY) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        var player = event.getEntity();
        Direction face = event.getFace();
        if (face == null || !face.getAxis().isHorizontal()) {
            return;
        }
        var pos = event.getPos().relative(face);
        if (!player.mayUseItemAt(pos, face, stack)) {
            return;
        }

        UUID imageId = readImageId(data);
        if (imageId == null) {
            return;
        }

        var level = event.getLevel();
        if (level.isClientSide()) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (PaintingStore.find(player.getServer(), imageId) == null) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.missing_image"), true);
            return;
        }

        CustomPainting painting = CustomPainting.create(level, pos, face, imageId, data.getInt("Width"),
                data.getInt("Height"), data.getString("Title"), data.getString("Author"), PaintingLighting.read(data),
                PaintingFraming.read(data), PaintingOffset.read(data), PaintingPlaque.read(data));
        if (painting == null || !painting.canPlaceOffset(player, stack, painting.offset()) || !level.addFreshEntity(painting)) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.needs_wall"), true);
            return;
        }

        painting.playPlacementSound();
        level.gameEvent(player, GameEvent.ENTITY_PLACE, painting.position());
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        event.setCancellationResult(InteractionResult.CONSUME);
    }
}
