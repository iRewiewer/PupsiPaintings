package dev.pupsilandia.paintings.plaque;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Plaques {
    private static final String NAME = "painting_plaque";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, PupsiPaintings.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PupsiPaintings.ID);

    static final DeferredHolder<Block, MuseumPlaqueBlock> BLOCK = BLOCKS.register(NAME, MuseumPlaqueBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MuseumPlaque>> BLOCK_ENTITY = BLOCK_ENTITIES.register(NAME,
            () -> BlockEntityType.Builder.of(MuseumPlaque::new, BLOCK.get()).build(null));

    private Plaques() {
    }

    public static BlockState styleState(int style) {
        return BLOCK.get().defaultBlockState().setValue(MuseumPlaqueBlock.STYLE, style);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        PlaqueNetwork.register();
    }
}
