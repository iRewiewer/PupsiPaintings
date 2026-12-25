package dev.pupsilandia.paintings.light;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.TickEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID)
public final class PaintingLightHooks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, PupsiPaintings.ID);
    private static final DeferredHolder<Block, PaintingLightBlock> FRAME_LIGHT =
            BLOCKS.register("painting_light", PaintingLightBlock::new);

    private PaintingLightHooks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }

    static PaintingLightBlock block() {
        return FRAME_LIGHT.get();
    }

    @SubscribeEvent
    public static void onEntityUnload(EntityLeaveLevelEvent event) {
        PaintingLights.onEntityUnload(event.getEntity());
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            PaintingLights.onChunkLoad(level, chunk);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PaintingLights.onLevelUnload(level);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            PaintingLights.onLevelTick(level);
        }
    }
}
