package dev.pupsilandia.paintings.plaque;

import com.mojang.serialization.MapCodec;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import dev.pupsilandia.paintings.platform.PaintingReach;

import dev.pupsilandia.paintings.entity.CustomPainting;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class MuseumPlaqueBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<MuseumPlaqueBlock> CODEC = simpleCodec(MuseumPlaqueBlock::new);
    static final String REGISTRY_NAME = "painting_plaque";
    static final int FIRST_STYLE = 1;
    static final int LAST_STYLE = 10;
    static final IntegerProperty STYLE = IntegerProperty.create("style", FIRST_STYLE, LAST_STYLE);
    private static final VoxelShape NORTH_SHAPE = box(2, 5, 14, 14, 11, 16);
    private static final VoxelShape SOUTH_SHAPE = box(2, 5, 0, 14, 11, 2);
    private static final VoxelShape WEST_SHAPE = box(14, 5, 2, 16, 11, 14);
    private static final VoxelShape EAST_SHAPE = box(0, 5, 2, 2, 11, 14);
    private static final double TOP = 11 / 16.0;

    MuseumPlaqueBlock() {
        this(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, PaintingIdentifiers.id(PupsiPaintings.ID, REGISTRY_NAME)))
                .strength(0.8F).sound(SoundType.WOOD).noOcclusion().noCollission());
    }

    private MuseumPlaqueBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STYLE, FIRST_STYLE));
    }

    @Override
    protected MapCodec<MuseumPlaqueBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STYLE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) {
            return null;
        }
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction face = state.getValue(FACING);
        return Block.canSupportCenter(level, pos.relative(face.getOpposite()), face);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> NORTH_SHAPE;
            case SOUTH -> SOUTH_SHAPE;
            case EAST -> EAST_SHAPE;
            default -> WEST_SHAPE;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MuseumPlaque(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof MuseumPlaque plaque) {
            boolean editing = player.isShiftKeyDown() && canEdit(serverPlayer, plaque);
            PlaqueNetwork.open(serverPlayer, plaque, findPainting(level, pos, state.getValue(FACING)), editing);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    static boolean canEdit(ServerPlayer player, MuseumPlaque plaque) {
        BlockPos pos = plaque.getBlockPos();
        Level level = plaque.getLevel();
        BlockState state = plaque.getBlockState();
        return player.isAlive() && !player.isSpectator() && level == player.serverLevel() && !plaque.isRemoved()
                && state.is(Plaques.BLOCK.get()) && player.mayInteract(player.serverLevel(), pos)
                && PaintingReach.canReach(player, pos, 0) && player.mayUseItemAt(pos, state.getValue(FACING), ItemStack.EMPTY);
    }

    @Nullable
    static CustomPainting findPainting(Level level, BlockPos pos, Direction facing) {
        // A painting is mounted in the same foreground column as the plaque, within a few pixels of the wall plane.
        // A narrow strip over its horizontal center avoids selecting artwork off to one side.
        Vec3 center = Vec3.atCenterOf(pos).relative(facing, -0.5 + 1.0 / 32.0);
        double halfX = facing.getAxis() == Direction.Axis.X ? 0.125 : 0.015625;
        double halfZ = facing.getAxis() == Direction.Axis.Z ? 0.125 : 0.015625;
        double bottom = pos.getY() + TOP;
        double top = pos.getY() + 2.0625;
        AABB above = new AABB(center.x - halfX, bottom, center.z - halfZ,
                center.x + halfX, top, center.z + halfZ);
        return level.getEntitiesOfClass(CustomPainting.class, above, painting -> {
            AABB artwork = painting.getBoundingBox();
            return painting.isAlive() && painting.imageId() != null && painting.getDirection() == facing
                    && artwork.minY >= bottom && artwork.minY <= top
                    && center.x >= artwork.minX && center.x < artwork.maxX
                    && center.z >= artwork.minZ && center.z < artwork.maxZ;
        }).stream().min(Comparator.comparingDouble((CustomPainting painting) -> painting.getBoundingBox().minY)
                .thenComparingDouble(painting -> painting.position().distanceToSqr(center))
                .thenComparing(CustomPainting::getUUID)).orElse(null);
    }
}
