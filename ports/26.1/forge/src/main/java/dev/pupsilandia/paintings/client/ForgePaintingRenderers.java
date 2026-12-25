package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT)
public final class ForgePaintingRenderers {
    private ForgePaintingRenderers() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.PAINTING.get(), CustomPaintingRenderer::new);
        event.registerEntityRenderer(Easels.EASEL_ENTITY.get(), EaselRenderer::new);
        event.registerBlockEntityRenderer(Plaques.BLOCK_ENTITY.get(), PlaqueReaderRenderer::new);
    }
}
