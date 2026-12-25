package dev.pupsilandia.paintings.plaque;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegistryObject;

public final class Plaques {
    private static final String NAME = MuseumPlaqueBlock.REGISTRY_NAME;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, PupsiPaintings.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, PupsiPaintings.ID);

    static final RegistryObject<MuseumPlaqueBlock> BLOCK = BLOCKS.register(NAME, MuseumPlaqueBlock::new);
    public static final RegistryObject<BlockEntityType<MuseumPlaque>> BLOCK_ENTITY = BLOCK_ENTITIES.register(NAME,
            () -> new BlockEntityType<>(MuseumPlaque::new, Set.of(BLOCK.get())));

    private Plaques() {
    }

    public static BlockState styleState(int style) {
        return BLOCK.get().defaultBlockState().setValue(MuseumPlaqueBlock.STYLE, style);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MinecraftForge.EVENT_BUS.addListener(Plaques::ignoreRetiredItem);
        PlaqueNetwork.register();
    }

    private static void ignoreRetiredItem(MissingMappingsEvent event) {
        // Old Forge registry snapshots can list the item even in worlds that never used it.
        for (var mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, PupsiPaintings.ID)) {
            if (mapping.getKey().getPath().equals(NAME)) {
                mapping.ignore();
            }
        }
    }
}
