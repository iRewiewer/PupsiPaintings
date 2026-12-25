package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

final class NearestPaintingTexture {
    private NearestPaintingTexture() {
    }

    static TextureResources create(Supplier<String> label, NativeImage pixels) {
        // This vanilla factory uses nearest sampling in both directions.
        return TextureResources.from2dImage(label, pixels);
    }

    static void update(TextureResources texture, NativeImage pixels) {
        pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
    }

    static void register(Identifier id, TextureResources texture) {
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
    }

    static void release(Identifier id, TextureResources texture) {
        try {
            Minecraft.getInstance().getTextureManager().release(id);
        } finally {
            // ExternalTextureProvider preserves handles across reloads. The caller owns the allocation.
            texture.close();
        }
    }
}
