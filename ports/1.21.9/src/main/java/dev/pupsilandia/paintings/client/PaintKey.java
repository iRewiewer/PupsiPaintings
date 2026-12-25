package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import org.lwjgl.glfw.GLFW;

final class PaintKey {
    static final String NAME = "key.pupsipaintings.open";
    static final ResourceLocation CATEGORY_ID = PaintingIdentifiers.id(PupsiPaintings.ID, "paintings");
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
