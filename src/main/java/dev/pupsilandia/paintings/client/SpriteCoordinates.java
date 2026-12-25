package dev.pupsilandia.paintings.client;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

final class SpriteCoordinates {
    private static final float MODEL_SPRITE_SIZE = 16.0F;

    private SpriteCoordinates() {
    }

    static float u(TextureAtlasSprite sprite, float modelPixels) {
        return interpolate(sprite.getU0(), sprite.getU1(), modelPixels);
    }

    static float v(TextureAtlasSprite sprite, float modelPixels) {
        return interpolate(sprite.getV0(), sprite.getV1(), modelPixels);
    }

    private static float interpolate(float start, float end, float modelPixels) {
        // Preserve the model-pixel coordinates used by the tiled canvas, frame, and easel meshes.
        return start + (end - start) * modelPixels / MODEL_SPRITE_SIZE;
    }
}
