package dev.pupsilandia.paintings.client;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class PaintingScreens {
    private PaintingScreens() {
    }

    @Nullable
    public static Screen current(Minecraft client) {
        return client.gui.screen();
    }

    public static void open(Minecraft client, @Nullable Screen screen) {
        client.gui.setScreen(screen);
    }
}
