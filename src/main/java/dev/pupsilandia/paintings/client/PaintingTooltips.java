package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PaintingStackData;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PaintingTooltips {
    private static final int MAX_PREVIEW_EDGE = 64;
    private static final int PREVIEW_BOTTOM_GAP = 3;
    private static final BigDecimal PIXELS_PER_BLOCK = BigDecimal.valueOf(PaintingFormat.PIXELS_PER_BLOCK);

    private PaintingTooltips() {
    }

    static void addPaintingDetails(ItemStack stack, List<Component> lines) {
        if (PaintingItem.imageId(stack) == null) {
            return;
        }

        lines.removeIf(line -> line.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("painting.random"));
        Component label = Component.translatable(Items.PAINTING.getDescriptionId()).withStyle(ChatFormatting.WHITE);
        if (lines.isEmpty()) {
            lines.add(label);
        } else {
            lines.set(0, label);
        }

        var title = PaintingStackData.hasDisplayName(stack)
                ? Component.literal(stack.getHoverName().getString())
                : Component.translatable("item.pupsipaintings.custom_painting");
        lines.add(1, title.withStyle(ChatFormatting.YELLOW));

        String author = PaintingItem.author(stack);
        int sizeIndex = 2;
        if (author != null && !author.isBlank()) {
            lines.add(sizeIndex, Component.literal(author).withStyle(ChatFormatting.GRAY));
            sizeIndex++;
        }
        lines.add(sizeIndex, Component.translatable("painting.dimensions",
                inBlocks(PaintingItem.widthPixels(stack)), inBlocks(PaintingItem.heightPixels(stack)))
                .withStyle(ChatFormatting.WHITE));
    }

    @Nullable
    public static Preview createPreview(ItemStack stack, int screenWidth, int screenHeight) {
        UUID imageId = PaintingItem.imageId(stack);
        if (imageId == null) {
            return null;
        }
        int width = PaintingItem.widthPixels(stack);
        int height = PaintingItem.heightPixels(stack);
        int maxEdge = Math.min(MAX_PREVIEW_EDGE, Math.min(screenWidth - 8, screenHeight / 2));
        if (maxEdge < 1 || !PaintingFormat.isWallSize(width, height)) {
            return null;
        }
        double scale = (double) maxEdge / Math.max(width, height);
        if (scale > 1) {
            scale = Math.floor(scale);
        }
        int drawWidth = Math.max(1, (int) Math.round(width * scale));
        int drawHeight = Math.max(1, (int) Math.round(height * scale));
        return new Preview(imageId, drawWidth, drawHeight);
    }

    private static String inBlocks(int pixels) {
        return BigDecimal.valueOf(pixels).divide(PIXELS_PER_BLOCK).stripTrailingZeros().toPlainString();
    }

    public record Preview(UUID image, int width, int height) implements TooltipComponent {
    }

    record ClientPreview(Preview preview) implements ClientTooltipComponent {
        @Override
        public int getHeight() {
            return preview.height() + PREVIEW_BOTTOM_GAP;
        }

        @Override
        public int getWidth(Font font) {
            return preview.width();
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            var texture = PaintingsTextures.getItem(preview.image());
            if (texture == null) {
                graphics.fill(x, y, x + preview.width(), y + preview.height(),
                        0xFF000000 | PaintingsTextures.CANVAS_COLOR_RGB);
                return;
            }
            graphics.blit(texture.location(), x, y, preview.width(), preview.height(), 0, 0,
                    texture.width(), texture.height(), texture.width(), texture.height());
        }
    }
}
