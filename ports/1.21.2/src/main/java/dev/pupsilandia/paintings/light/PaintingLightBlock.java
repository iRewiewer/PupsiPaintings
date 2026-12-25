package dev.pupsilandia.paintings.light;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class PaintingLightBlock extends Block {
    private static final IntegerProperty LEVEL = BlockStateProperties.LEVEL;
    private static final IntegerProperty ORIGINAL_AIR = IntegerProperty.create("original_air", 0, 2);

    PaintingLightBlock() {
        super(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, PaintingIdentifiers.id(PupsiPaintings.ID, "painting_light")))
                .noCollission().noOcclusion().replaceable().noLootTable()
                .strength(-1, 0).lightLevel(state -> state.getValue(LEVEL)));
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0).setValue(ORIGINAL_AIR, 0));
    }

    boolean canIlluminate(BlockState state) {
        return state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(Blocks.VOID_AIR);
    }

    BlockState reconcile(BlockState current, int level) {
        if (current.is(this)) {
            if (level != 0) {
                return current.setValue(LEVEL, level);
            }
            return switch (current.getValue(ORIGINAL_AIR)) {
                case 1 -> Blocks.CAVE_AIR.defaultBlockState();
                case 2 -> Blocks.VOID_AIR.defaultBlockState();
                default -> Blocks.AIR.defaultBlockState();
            };
        }
        if (level == 0 || !canIlluminate(current)) {
            return current;
        }
        int originalAir = current.is(Blocks.CAVE_AIR) ? 1 : current.is(Blocks.VOID_AIR) ? 2 : 0;
        return defaultBlockState().setValue(LEVEL, level).setValue(ORIGINAL_AIR, originalAir);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, ORIGINAL_AIR);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
