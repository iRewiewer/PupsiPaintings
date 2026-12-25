package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;

abstract class PaintingMenuPanel extends AbstractContainerEventHandler {
    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return onMenuScroll(mouseX, mouseY, horizontalDelta, verticalDelta);
    }

    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return super.mouseScrolled(mouseX, mouseY, horizontalDelta, verticalDelta);
    }
}
