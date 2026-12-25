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
        return new Checkbox(x, y, width, height, label, selected) {
            @Override
            public void onPress() {
                super.onPress();
                onChange.accept(selected());
            }
        };
    }
}
