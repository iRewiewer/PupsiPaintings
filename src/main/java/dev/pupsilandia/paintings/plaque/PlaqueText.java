package dev.pupsilandia.paintings.plaque;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

final class PlaqueText {
    static final int HEADING_COLOR = 0xfff5f5f7;
    static final int DESCRIPTION_COLOR = 0xffc8c8cc;

    private PlaqueText() {
    }

    static Component heading(boolean hasPainting, String title, String author) {
        if (!hasPainting) {
            return text("no_artwork");
        }
        Component titleText = (title.isBlank() ? Component.translatable("item.pupsipaintings.custom_painting")
                : Component.literal(title)).withStyle(ChatFormatting.YELLOW);
        return author.isBlank() ? titleText : text("heading", titleText, Component.literal(author));
    }

    static Component description(String description) {
        return Component.literal(description).withStyle(ChatFormatting.ITALIC);
    }

    static Component text(String key, Object... args) {
        return Component.translatable("screen.pupsipaintings.plaque." + key, args);
    }
}
