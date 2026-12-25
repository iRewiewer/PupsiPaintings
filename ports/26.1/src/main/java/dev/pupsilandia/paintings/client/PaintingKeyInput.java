package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

final class PaintingKeyInput {
    private PaintingKeyInput() {
    }

    static boolean controlDown(Minecraft client) {
        var window = client.getWindow();
        return InputConstants.isKeyDown(window, InputConstants.KEY_LCONTROL)
                || InputConstants.isKeyDown(window, InputConstants.KEY_RCONTROL);
    }
}
