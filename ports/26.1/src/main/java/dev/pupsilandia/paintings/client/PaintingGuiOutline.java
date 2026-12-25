package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class PaintingGuiOutline {
    private PaintingGuiOutline() {
    }

    public static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        // These borders belong to the current GUI stratum, including under any open popup.
        int right = x + width;
        int bottom = y + height;
        graphics.fill(x, y, right, y + 1, color);
        graphics.fill(x, bottom - 1, right, bottom, color);
        graphics.fill(x, y + 1, x + 1, bottom - 1, color);
        graphics.fill(right - 1, y + 1, right, bottom - 1, color);
    }
}
