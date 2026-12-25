package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class PaintingMenuScreen extends Screen {
    protected PaintingMenuScreen(Component title) {
        super(title);
    }

    protected final void drawMenuBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics);
    }

    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double verticalDelta) {
        return onMenuScroll(mouseX, mouseY, 0, verticalDelta);
    }

    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return super.mouseScrolled(mouseX, mouseY, verticalDelta);
    }
}
