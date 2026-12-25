package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;

final class PaintingWidgetInput {
    private PaintingWidgetInput() {
    }

    static void restoreCaret(EditBox field, int position) {
        field.moveCursorTo(position, false);
    }

    static void tickCaret(EditBox field) {
        // EditBox derives the blinking caret from the focus timestamp in 1.20.2.
    }

    static boolean scroll(GuiEventListener target, double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return target.mouseScrolled(mouseX, mouseY, horizontalDelta, verticalDelta);
    }
}
