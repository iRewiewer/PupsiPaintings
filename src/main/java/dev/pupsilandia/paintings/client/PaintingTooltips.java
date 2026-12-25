package dev.pupsilandia.paintings.client;

import com.mojang.datafixers.util.Either;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PupsiPaintings;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT)
public final class PaintingTooltips {
    private static final int MAX_PREVIEW_EDGE = 64;
    private static final int PREVIEW_BOTTOM_GAP = 3;
    private static final BigDecimal PIXELS_PER_BLOCK = BigDecimal.valueOf(PaintingFormat.PIXELS_PER_BLOCK);

    private PaintingTooltips() {
    }

    @SubscribeEvent
    public static void addPaintingDetails(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (PaintingItem.imageId(stack) == null) {
            return;
        }

        List<Component> lines = event.getToolTip();
        lines.removeIf(line -> line.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("painting.random"));
        Component label = Component.translatable(Items.PAINTING.getDescriptionId()).withStyle(ChatFormatting.WHITE);
        if (lines.isEmpty()) {
            lines.add(label);
        } else {
            lines.set(0, label);
        }

        var title = stack.hasCustomHoverName()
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

    @SubscribeEvent
    public static void addPaintingPreview(RenderTooltipEvent.GatherComponents event) {
        var stack = event.getItemStack();
        UUID imageId = PaintingItem.imageId(stack);
        if (imageId == null) {
            return;
        }
        int width = PaintingItem.widthPixels(stack);
        int height = PaintingItem.heightPixels(stack);
        int maxEdge = Math.min(MAX_PREVIEW_EDGE, Math.min(event.getScreenWidth() - 8, event.getScreenHeight() / 2));
        if (maxEdge < 1 || !PaintingFormat.isWallSize(width, height)) {
            return;
        }
        double scale = (double) maxEdge / Math.max(width, height);
        if (scale > 1) {
            scale = Math.floor(scale);
        }
        int drawWidth = Math.max(1, (int) Math.round(width * scale));
        int drawHeight = Math.max(1, (int) Math.round(height * scale));
        var elements = event.getTooltipElements();
        elements.add(Math.min(1, elements.size()), Either.right(new Preview(imageId, drawWidth, drawHeight)));
    }

    private static String inBlocks(int pixels) {
        return BigDecimal.valueOf(pixels).divide(PIXELS_PER_BLOCK).stripTrailingZeros().toPlainString();
    }

    @Mod.EventBusSubscriber(modid = PupsiPaintings.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Factories {
        private Factories() {
        }

        @SubscribeEvent
        public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(Preview.class, ClientPreview::new);
        }
    }

    private record Preview(UUID image, int width, int height) implements TooltipComponent {
    }

    private record ClientPreview(Preview preview) implements ClientTooltipComponent {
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
