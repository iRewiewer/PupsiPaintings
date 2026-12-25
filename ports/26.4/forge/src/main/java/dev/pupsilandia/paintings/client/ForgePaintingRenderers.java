package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.easel.EaselEntity;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.plaque.MuseumPlaque;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForgePaintingRenderers {
    private ForgePaintingRenderers() {
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterEvent event) {
        // Vanilla looks up provider entries by their entity or block entity registry IDs.
        EntityRendererProvider<CustomPainting> painting = CustomPaintingRenderer::new;
        EntityRendererProvider<EaselEntity> easel = EaselRenderer::new;
        BlockEntityRendererProvider<MuseumPlaque, PlaqueReaderRenderer.State> plaque = PlaqueReaderRenderer::new;
        event.register(ClientRegistries.ENTITY_RENDERER, helpers -> {
            helpers.register(ModEntities.PAINTING.getId(), painting);
            helpers.register(Easels.EASEL_ENTITY.getId(), easel);
        });
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helpers -> {
            helpers.register(Plaques.BLOCK_ENTITY.getId(), plaque);
        });
    }
}
