package dev.pupsilandia.paintings.client;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.network.chat.Component;

final class PaintingCheckboxes {
    private PaintingCheckboxes() {
    }

    static Checkbox create(Font font, int x, int y, int width, int height, Component label, boolean selected,
                           Consumer<Boolean> onChange) {
        Checkbox checkbox = Checkbox.builder(label, font)
                .pos(x, y)
                .selected(selected)
                .onValueChange((widget, checked) -> onChange.accept(checked))
                .build();
        // The builder sizes to the label. Retain the menu's existing click and focus rectangle.
        checkbox.setWidth(width);
        checkbox.setHeight(height);
        return checkbox;
    }
}
