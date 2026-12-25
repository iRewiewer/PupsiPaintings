package dev.pupsilandia.paintings.plaque;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class Plaques {
    private static MuseumPlaqueBlock block;
    private static BlockEntityType<MuseumPlaque> blockEntity;
    static final Supplier<MuseumPlaqueBlock> BLOCK = () -> block;
    public static final Supplier<BlockEntityType<MuseumPlaque>> BLOCK_ENTITY = () -> blockEntity;

    private Plaques() {
    }

    public static BlockState styleState(int style) {
        return block.defaultBlockState().setValue(MuseumPlaqueBlock.STYLE, style);
    }

    public static void register() {
        var id = PupsiPaintings.id(MuseumPlaqueBlock.REGISTRY_NAME);
        block = Registry.register(BuiltInRegistries.BLOCK, id, new MuseumPlaqueBlock());
        blockEntity = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id,
                FabricBlockEntityTypeBuilder.create(MuseumPlaque::new, block).build());
        PlaqueNetwork.register();
    }
}
