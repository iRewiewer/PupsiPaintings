package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;

final class PaintingWidgetInput {
    private PaintingWidgetInput() {
    }

    static void restoreCaret(EditBox field, int position) {
        field.moveCursorTo(position);
    }

    static void tickCaret(EditBox field) {
        field.tick();
    }

    static boolean scroll(GuiEventListener target, double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return target.mouseScrolled(mouseX, mouseY, verticalDelta);
    }
}
