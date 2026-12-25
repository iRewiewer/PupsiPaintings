package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.network.PaintingChannel;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.KeyMapping;

public final class FabricPaintingsClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(PaintKey.CATEGORY_ID);

    @Override
    public void onInitializeClient() {
        PaintingChannel.registerClientReceivers();
        EntityRendererRegistry.register(ModEntities.PAINTING.get(), CustomPaintingRenderer::new);
        EntityRendererRegistry.register(Easels.EASEL_ENTITY.get(), EaselRenderer::new);
        BlockEntityRendererRegistry.register(Plaques.BLOCK_ENTITY.get(), PlaqueReaderRenderer::new);

        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(PaintKey.NAME,
                InputConstants.Type.KEYBOARD, PaintKey.DEFAULT_KEY, CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AttachedPlaqueReading.tick(client);
            PaintKey.tick(client, open);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> PaintingsTextures.clearClientCache());

        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> PaintingTooltips.addPaintingDetails(stack, lines));
        ClientTooltipComponentCallback.EVENT.register(data -> data instanceof PaintingTooltips.Preview preview
                ? new PaintingTooltips.ClientPreview(preview) : null);
    }
}
