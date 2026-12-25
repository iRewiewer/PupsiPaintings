package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.platform.PaintingGameEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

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
        String cleanTitle = sanitizeTitle(title);
        String cleanAuthor = sanitizeAuthor(author);
        PaintingStackData.edit(stack, DATA_TAG, painting -> {
            if (!cleanAuthor.isEmpty()) {
                painting.putString("Author", cleanAuthor);
            }
            writeArtwork(painting, imageId, widthPixels, heightPixels, cleanTitle, lighting, framing);
        });
        PaintingStackData.setDisplayName(stack, hoverName(cleanTitle), true);
        return stack;
    }

    static ItemStack replaceArtwork(ItemStack original, UUID imageId, int widthPixels, int heightPixels, String title,
                                    PaintingLighting lighting, PaintingFraming framing) {
        if (imageId(original) == null || !PaintingFormat.isWallSize(widthPixels, heightPixels)) {
            throw new IllegalArgumentException("Expected a PupsiPaintings stack and a valid canvas size");
        }
        ItemStack replacement = original.copy();
        String cleanTitle = sanitizeTitle(title);
        PaintingStackData.edit(replacement, DATA_TAG,
                painting -> writeArtwork(painting, imageId, widthPixels, heightPixels, cleanTitle, lighting, framing));
        if (!cleanTitle.equals(title(original))) {
            PaintingStackData.setDisplayName(replacement, hoverName(cleanTitle), false);
        }
        return replacement;
    }

    private static void writeArtwork(CompoundTag painting, UUID imageId, int widthPixels, int heightPixels,
                                     String title, PaintingLighting lighting, PaintingFraming framing) {
        PaintingNbt.putUuid(painting, "Image", imageId);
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
        String author = sanitizeAuthor(PaintingNbt.text(data, "Author"));
        return author.isEmpty() ? null : author;
    }

    public static int widthPixels(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return readImageId(data) == null ? 0 : PaintingNbt.intValue(data, "Width");
    }

    public static int heightPixels(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return readImageId(data) == null ? 0 : PaintingNbt.intValue(data, "Height");
    }

    public static PaintingLighting lighting(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return readImageId(data) == null ? PaintingLighting.NORMAL : PaintingLighting.read(data);
    }

    static String title(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return data == null ? "" : sanitizeTitle(PaintingNbt.text(data, "Title"));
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
        if (dataOf(painting) != null) {
            PaintingStackData.edit(painting, DATA_TAG, offset::write);
        }
        return painting;
    }

    public static PaintingPlaque plaque(ItemStack stack) {
        CompoundTag data = dataOf(stack);
        return data == null ? PaintingPlaque.NONE : PaintingPlaque.read(data);
    }

    public static ItemStack withPlaque(ItemStack painting, PaintingPlaque plaque) {
        if (dataOf(painting) != null) {
            PaintingStackData.edit(painting, DATA_TAG, plaque::write);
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
        return stack.is(Items.PAINTING) ? PaintingStackData.read(stack, DATA_TAG) : null;
    }

    @Nullable
    private static UUID readImageId(@Nullable CompoundTag data) {
        if (data == null || !PaintingNbt.hasType(data, "Width", Tag.TAG_INT)
                || !PaintingNbt.hasType(data, "Height", Tag.TAG_INT)
                || !PaintingFormat.isWallSize(PaintingNbt.intValue(data, "Width"), PaintingNbt.intValue(data, "Height"))) {
            return null;
        }
        return PaintingNbt.uuid(data, "Image");
    }

    static InteractionResult editInAir(Player player, Level level, InteractionHand hand) {
        if (level.isClientSide() && player.isAlive() && !player.isSpectator()
                && imageId(player.getItemInHand(hand)) != null && Client.isAimingAtAir()) {
            PaintNetwork.requestHeldEdit(hand);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static final class Client {
        private static boolean isAimingAtAir() {
            HitResult hit = Minecraft.getInstance().hitResult;
            return hit == null || hit.getType() == HitResult.Type.MISS;
        }
    }

    static InteractionResult place(Player player, Level level, ItemStack stack, BlockPos clickedPos, Direction face) {
        CompoundTag data = dataOf(stack);
        if (data == null || player.isSpectator()) {
            return InteractionResult.PASS;
        }

        if (face == null || !face.getAxis().isHorizontal()) {
            return InteractionResult.FAIL;
        }
        var pos = clickedPos.relative(face);
        if (!player.mayUseItemAt(pos, face, stack)) {
            return InteractionResult.FAIL;
        }

        UUID imageId = readImageId(data);
        if (imageId == null) {
            return InteractionResult.FAIL;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.FAIL;
        }
        if (PaintingStore.find(serverLevel.getServer(), imageId) == null) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.missing_image"), true);
            return InteractionResult.FAIL;
        }

        CustomPainting painting = CustomPainting.create(level, pos, face, imageId, PaintingNbt.intValue(data, "Width"),
                PaintingNbt.intValue(data, "Height"), PaintingNbt.text(data, "Title"), PaintingNbt.text(data, "Author"), PaintingLighting.read(data),
                PaintingFraming.read(data), PaintingOffset.read(data), PaintingPlaque.read(data));
        if (painting == null || !painting.canPlaceOffset(player, stack, painting.offset()) || !level.addFreshEntity(painting)) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.needs_wall"), true);
            return InteractionResult.FAIL;
        }

        painting.playPlacementSound();
        PaintingGameEvents.placed(player, painting);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }
}
