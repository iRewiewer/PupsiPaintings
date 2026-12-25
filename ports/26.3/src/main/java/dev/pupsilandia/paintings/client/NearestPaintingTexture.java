package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.DynamicTexture;

final class NearestPaintingTexture extends DynamicTexture {
    NearestPaintingTexture(Supplier<String> label, NativeImage image) {
        super(label, image);
        sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
    }

    NearestPaintingTexture(Supplier<String> label, int width, int height) {
        super(label, width, height, false);
        sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
    }
}
