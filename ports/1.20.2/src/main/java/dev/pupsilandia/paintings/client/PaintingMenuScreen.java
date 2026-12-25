package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class PaintingMenuScreen extends Screen {
    protected PaintingMenuScreen(Component title) {
        super(title);
    }

    protected final void drawMenuBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public final void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.render calls this before its widgets, after our custom menus have drawn their panels.
    }

    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return onMenuScroll(mouseX, mouseY, horizontalDelta, verticalDelta);
    }

    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return super.mouseScrolled(mouseX, mouseY, horizontalDelta, verticalDelta);
    }
}
