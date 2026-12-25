package dev.pupsilandia.paintings.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.lwjgl.glfw.GLFW;

final class PaintKey {
    static final String NAME = "key.pupsipaintings.open";
    static final String CATEGORY = "key.categories.pupsipaintings";
    static final int DEFAULT_KEY = GLFW.GLFW_KEY_P;

    private PaintKey() {
    }

    static void tick(Minecraft minecraft, KeyMapping open) {
        while (open.consumeClick()) {
            if (minecraft.screen == null && minecraft.player != null && !minecraft.player.isSpectator()) {
                minecraft.setScreen(new PaintScreen(InteractionHand.MAIN_HAND));
            }
        }
    }
}
