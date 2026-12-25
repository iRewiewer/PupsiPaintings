package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.easel.EaselEntity;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.network.PaintingChannel;
import dev.pupsilandia.paintings.plaque.MuseumPlaque;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class FabricPaintingsClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(PaintKey.CATEGORY_ID);

    @Override
    public void onInitializeClient() {
        PaintingChannel.registerClientReceivers();
        registerRenderers();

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

    private static void registerRenderers() {
        // The client looks up these providers by the IDs of their registered entity types.
        EntityRendererProvider<CustomPainting> painting = CustomPaintingRenderer::new;
        EntityRendererProvider<EaselEntity> easel = EaselRenderer::new;
        BlockEntityRendererProvider<MuseumPlaque, PlaqueReaderRenderer.State> plaque = PlaqueReaderRenderer::new;
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.PAINTING.get()), painting);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                BuiltInRegistries.ENTITY_TYPE.getKey(Easels.EASEL_ENTITY.get()), easel);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(Plaques.BLOCK_ENTITY.get()), plaque);
    }
}
