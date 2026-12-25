package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.datafixers.util.Either;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = PupsiPaintings.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT)
public final class ForgePaintingsClient {
    public ForgePaintingsClient(IEventBus modBus) {
        var entityRenderers = DependentDeferredRegister.createEntityRenderers(PupsiPaintings.ID);
        entityRenderers.registerRenderer(ModEntities.PAINTING, CustomPaintingRenderer::new);
        entityRenderers.registerRenderer(Easels.EASEL_ENTITY, EaselRenderer::new);
        entityRenderers.register(modBus);

        var blockEntityRenderers = DependentDeferredRegister.createBlockEntityRenderers(PupsiPaintings.ID);
        blockEntityRenderers.registerRenderer(Plaques.BLOCK_ENTITY, PlaqueReaderRenderer::new);
        blockEntityRenderers.register(modBus);
    }

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND
                && AttachedPlaqueReading.consumeUse(Minecraft.getInstance())) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        AttachedPlaqueReading.tick(client);
        PaintKey.tick(client, Registration.OPEN);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        PaintingsTextures.clearClientCache();
    }

    @SubscribeEvent
    public static void addPaintingDetails(ItemTooltipEvent event) {
        PaintingTooltips.addPaintingDetails(event.getItemStack(), event.getToolTip());
    }

    @SubscribeEvent
    public static void addPaintingPreview(RenderTooltipEvent.GatherComponents event) {
        var preview = PaintingTooltips.createPreview(event.getItemStack(), event.getScreenWidth(), event.getScreenHeight());
        if (preview != null) {
            var elements = event.getTooltipElements();
            elements.add(Math.min(1, elements.size()), Either.right(preview));
        }
    }

    @EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT)
    public static final class Registration {
        private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(PaintKey.CATEGORY_ID);
        private static final KeyMapping OPEN = new KeyMapping(PaintKey.NAME, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYBOARD, PaintKey.DEFAULT_KEY, CATEGORY);

        private Registration() {
        }

        @SubscribeEvent
        public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
            event.registerCategory(CATEGORY);
            event.register(OPEN);
        }

        @SubscribeEvent
        public static void registerTooltipFactory(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(PaintingTooltips.Preview.class, PaintingTooltips.ClientPreview::new);
        }
    }
}
