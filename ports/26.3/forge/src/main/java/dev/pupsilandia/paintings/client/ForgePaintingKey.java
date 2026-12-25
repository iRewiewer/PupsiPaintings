package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;

final class ForgePaintingKey {
    private ForgePaintingKey() {
    }

    static KeyMapping create() {
        var category = KeyMapping.Category.register(PaintKey.CATEGORY_ID);
        return new KeyMapping(PaintKey.NAME, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYBOARD, PaintKey.DEFAULT_KEY, category, 0);
    }
}
