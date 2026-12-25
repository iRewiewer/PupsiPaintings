package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

final class PaintKey {
    static final String NAME = "key.pupsipaintings.open";
    static final Identifier CATEGORY_ID = PaintingIdentifiers.id(PupsiPaintings.ID, "paintings");
    static final int DEFAULT_KEY = InputConstants.KEY_P;

    private PaintKey() {
    }

    static void tick(Minecraft minecraft, KeyMapping open) {
        while (open.consumeClick()) {
            if (PaintingScreens.current(minecraft) == null && minecraft.player != null && !minecraft.player.isSpectator()) {
                PaintingScreens.open(minecraft, new PaintScreen(InteractionHand.MAIN_HAND));
            }
        }
    }
}
