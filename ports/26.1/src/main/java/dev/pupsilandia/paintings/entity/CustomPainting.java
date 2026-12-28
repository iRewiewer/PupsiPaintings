package dev.pupsilandia.paintings.entity;

import com.mojang.serialization.MapCodec;
import dev.pupsilandia.paintings.platform.PaintingNbt;
import dev.pupsilandia.paintings.platform.PaintingEntityData;
import dev.pupsilandia.paintings.PaintNetwork;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFrame;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PaintingOffset;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingReach;
import dev.pupsilandia.paintings.light.PaintingLights;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CustomPainting extends PaintingHangingEntity {
    // Entity save fields predate ValueInput. Write the same keys directly into the entity data.
    private static final MapCodec<CompoundTag> PAINTING_FIELDS = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);
    private static final String IMAGE_TAG = "ImageId";
    private static final EntityDataAccessor<String> IMAGE_ID =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> WIDTH =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HEIGHT =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> TITLE =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> AUTHOR =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> LIGHTING =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FRAMING =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OFFSET =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> PLAQUE_STYLE =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> PLAQUE_POSITION =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> PLAQUE_DESCRIPTION =
            SynchedEntityData.defineId(CustomPainting.class, EntityDataSerializers.STRING);
    private static final int PIXELS_PER_BLOCK = PaintingFormat.PIXELS_PER_BLOCK;
    private static final double HALF_THICKNESS = 1.0 / (2 * PIXELS_PER_BLOCK);
    private static final double INSET_FROM_BLOCK_CENTER = 0.5 - HALF_THICKNESS;
    private static final double VANILLA_INTERACTION_REACH_PADDING = 3.0;

    public CustomPainting(EntityType<? extends CustomPainting> type, Level level) {
        super(type, level);
    }

    @Nullable
    public static CustomPainting create(Level level, BlockPos anchor, Direction facing, UUID imageId,
                                        int widthPixels, int heightPixels, String title, String author) {
        return create(level, anchor, facing, imageId, widthPixels, heightPixels, title, author, PaintingLighting.NORMAL);
    }

    @Nullable
    public static CustomPainting create(Level level, BlockPos anchor, Direction facing, UUID imageId,
                                        int widthPixels, int heightPixels, String title, String author,
                                        PaintingLighting lighting) {
        return create(level, anchor, facing, imageId, widthPixels, heightPixels, title, author, lighting, PaintingFraming.NONE);
    }

    @Nullable
    public static CustomPainting create(Level level, BlockPos anchor, Direction facing, UUID imageId,
                                        int widthPixels, int heightPixels, String title, String author,
                                        PaintingLighting lighting, PaintingFrame frame) {
        return create(level, anchor, facing, imageId, widthPixels, heightPixels, title, author, lighting,
                new PaintingFraming(frame, false));
    }

    @Nullable
    public static CustomPainting create(Level level, BlockPos anchor, Direction facing, UUID imageId,
                                        int widthPixels, int heightPixels, String title, String author,
                                        PaintingLighting lighting, PaintingFraming framing) {
        return create(level, anchor, facing, imageId, widthPixels, heightPixels, title, author, lighting, framing,
                PaintingOffset.ZERO);
    }

    @Nullable
    public static CustomPainting create(Level level, BlockPos anchor, Direction facing, UUID imageId,
                                        int widthPixels, int heightPixels, String title, String author,
                                        PaintingLighting lighting, PaintingFraming framing, PaintingOffset offset) {
        return create(level, anchor, facing, imageId, widthPixels, heightPixels, title, author, lighting, framing, offset,
                PaintingPlaque.NONE);
    }

    @Nullable
    public static CustomPainting create(Level level, BlockPos anchor, Direction facing, UUID imageId,
                                        int widthPixels, int heightPixels, String title, String author,
                                        PaintingLighting lighting, PaintingFraming framing, PaintingOffset offset,
                                        PaintingPlaque plaque) {
        if (!facing.getAxis().isHorizontal() || !PaintingFormat.isWallSize(widthPixels, heightPixels)) {
            return null;
        }
        CustomPainting painting = new CustomPainting(ModEntities.PAINTING.get(), level);
        painting.pos = anchor.immutable();
        painting.setImageId(imageId);
        painting.entityData.set(WIDTH, widthPixels);
        painting.entityData.set(HEIGHT, heightPixels);
        painting.entityData.set(TITLE, PaintingItem.sanitizeTitle(title));
        painting.entityData.set(AUTHOR, PaintingItem.sanitizeAuthor(author));
        painting.entityData.set(LIGHTING, lighting.packed());
        painting.entityData.set(FRAMING, framing.packed());
        painting.entityData.set(OFFSET, offset.packed());
        painting.writePlaqueData(plaque);
        painting.setDirection(facing);
        return painting.survives() ? painting : null;
    }

    @Override
    protected void definePaintingData(PaintingEntityData data) {
        data.define(IMAGE_ID, "");
        data.define(WIDTH, PIXELS_PER_BLOCK);
        data.define(HEIGHT, PIXELS_PER_BLOCK);
        data.define(TITLE, "");
        data.define(AUTHOR, "");
        data.define(LIGHTING, PaintingLighting.NORMAL.packed());
        data.define(FRAMING, PaintingFraming.NONE.packed());
        data.define(OFFSET, PaintingOffset.ZERO.packed());
        data.define(PLAQUE_STYLE, (byte) PaintingPlaque.NONE.style());
        data.define(PLAQUE_POSITION, (byte) PaintingPlaque.NONE.textPosition().networkId());
        data.define(PLAQUE_DESCRIPTION, PaintingPlaque.NONE.description());
    }

    @Nullable
    public UUID imageId() {
        String imageId = this.entityData.get(IMAGE_ID);
        return imageId.isEmpty() ? null : UUID.fromString(imageId);
    }

    private void setImageId(@Nullable UUID imageId) {
        this.entityData.set(IMAGE_ID, imageId == null ? "" : imageId.toString());
    }

    public PaintingLighting lighting() {
        return PaintingLighting.unpack(this.entityData.get(LIGHTING));
    }

    public String title() {
        return this.entityData.get(TITLE);
    }

    public String author() {
        return this.entityData.get(AUTHOR);
    }

    public PaintingOffset offset() {
        return PaintingOffset.unpack(this.entityData.get(OFFSET));
    }

    public PaintingPlaque plaque() {
        byte style = this.entityData.get(PLAQUE_STYLE);
        if (style == 0) {
            return PaintingPlaque.NONE;
        }
        var position = PaintingPlaque.TextPosition.byNetworkId(this.entityData.get(PLAQUE_POSITION));
        return new PaintingPlaque(style, this.entityData.get(PLAQUE_DESCRIPTION),
                position == null ? PaintingPlaque.TextPosition.ABOVE : position);
    }

    public void setPlaque(PaintingPlaque plaque) {
        if (this.level() instanceof ServerLevel && !this.isRemoved()) {
            writePlaqueData(plaque);
        }
    }

    private void writePlaqueData(PaintingPlaque plaque) {
        this.entityData.set(PLAQUE_STYLE, (byte) plaque.style());
        this.entityData.set(PLAQUE_POSITION, (byte) plaque.textPosition().networkId());
        this.entityData.set(PLAQUE_DESCRIPTION, plaque.description());
    }

    public boolean trySetOffset(ServerPlayer player, PaintingOffset next) {
        if (next.equals(offset())) {
            return true;
        }
        ItemStack paintSet = player.getMainHandItem().is(PupsiPaintings.PAINT_SET.get())
                ? player.getMainHandItem() : player.getOffhandItem();
        if (!canPlaceOffset(player, paintSet, next) || !canHangAt(next, boxAt(wallCenter(this.pos, this.getDirection(), next), this.getDirection()))) {
            return false;
        }
        this.entityData.set(OFFSET, next.packed());
        if (lighting().emissionLevel() > 0) {
            PaintingLights.refresh(this);
        }
        return true;
    }

    public boolean canPlaceOffset(Player player, ItemStack stack, PaintingOffset next) {
        if (next.equals(PaintingOffset.ZERO) && offset().equals(PaintingOffset.ZERO)) {
            return true; // Keep existing placement authorization for paintings on the block grid.
        }
        BlockPos first = coverageStart(next);
        Direction across = this.getDirection().getCounterClockWise();
        int columns = coverageColumns(next);
        int rows = coverageRows(next);
        for (int column = 0; column < columns; column++) {
            for (int row = 0; row < rows; row++) {
                BlockPos tile = first.relative(across, column).above(row);
                if (!level().getWorldBorder().isWithinBounds(tile) || !level().mayInteract(player, tile)
                        || !player.mayUseItemAt(tile, this.getDirection(), stack)) {
                    return false;
                }
            }
        }
        return true;
    }

    public PaintingFrame frame() {
        return this.framing().style();
    }

    public void setFrame(PaintingFrame frame) {
        PaintingFraming current = this.framing();
        this.setFraming(new PaintingFraming(frame, current.outside(), current.size(), current.profile()));
    }

    public PaintingFraming framing() {
        return PaintingFraming.unpack(this.entityData.get(FRAMING));
    }

    public void setFraming(PaintingFraming framing) {
        if (this.level() instanceof ServerLevel && !this.isRemoved()) {
            this.entityData.set(FRAMING, framing.packed());
        }
    }

    public void setLighting(PaintingLighting lighting) {
        int packed = lighting.packed();
        if (this.level() instanceof ServerLevel && !this.isRemoved() && this.entityData.get(LIGHTING) != packed) {
            this.entityData.set(LIGHTING, packed);
            PaintingLights.refresh(this);
        }
    }

    public boolean canEditAppearance(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!player.isAlive() || player.isSpectator() || level != this.level() || !this.isAlive()
                || this.imageId() == null || level.getEntity(this.getId()) != this
                || !level.getWorldBorder().isWithinBounds(this.blockPosition()) || !level.mayInteract(player, this.getPos())
                || !PaintingReach.canReach(player, this, VANILLA_INTERACTION_REACH_PADDING)) {
            return false;
        }
        return canUsePaintSet(player, player.getMainHandItem()) || canUsePaintSet(player, player.getOffhandItem());
    }

    private boolean canUsePaintSet(ServerPlayer player, ItemStack stack) {
        return stack.is(PupsiPaintings.PAINT_SET.get()) && player.mayUseItemAt(this.getPos(), this.getDirection(), stack);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 hitPosition) {
        if (!player.isHolding(PupsiPaintings.PAINT_SET.get())) {
            return super.interact(player, hand, hitPosition);
        }
        if (player instanceof ServerPlayer serverPlayer && canEditAppearance(serverPlayer)) {
            PaintNetwork.openAppearance(serverPlayer, this);
        }
        // Consume the entity click before either held item can open its ordinary use action.
        return InteractionResult.CONSUME;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && !this.isRemoved() && this.lighting().emissionLevel() > 0) {
            PaintingLights.track(this);
        }
    }

    public int getWidth() {
        return Math.clamp(this.entityData.get(WIDTH), 1, PaintingFormat.MAX_WALL_PIXELS);
    }

    public int getHeight() {
        return Math.clamp(this.entityData.get(HEIGHT), 1, PaintingFormat.MAX_WALL_PIXELS);
    }

    public int columns() {
        return Mth.positiveCeilDiv(this.getWidth(), PIXELS_PER_BLOCK);
    }

    public int rows() {
        return Mth.positiveCeilDiv(this.getHeight(), PIXELS_PER_BLOCK);
    }

    public BlockPos firstTile() {
        return this.pos.relative(this.getDirection().getCounterClockWise(), (1 - this.columns()) / 2)
                .below((this.rows() - 1) / 2);
    }

    public BlockPos lightSampleTile(int column, int row) {
        PaintingOffset offset = offset();
        int nearColumn = column + Math.floorDiv(offset.horizontal() + PIXELS_PER_BLOCK / 2, PIXELS_PER_BLOCK);
        int nearRow = row + Math.floorDiv(offset.vertical() + PIXELS_PER_BLOCK / 2, PIXELS_PER_BLOCK);
        return firstTile().relative(this.getDirection().getCounterClockWise(), nearColumn).above(nearRow);
    }

    public BlockPos coverageStart() {
        return coverageStart(offset());
    }

    private BlockPos coverageStart(PaintingOffset offset) {
        return firstTile().relative(this.getDirection().getCounterClockWise(), startTile(getWidth(), columns(), offset.horizontal()))
                .above(startTile(getHeight(), rows(), offset.vertical()));
    }

    public int coverageColumns() {
        return coverageColumns(offset());
    }

    private int coverageColumns(PaintingOffset offset) {
        return coveredTiles(getWidth(), columns(), offset.horizontal());
    }

    public int coverageRows() {
        return coverageRows(offset());
    }

    private int coverageRows(PaintingOffset offset) {
        return coveredTiles(getHeight(), rows(), offset.vertical());
    }

    private static int startTile(int pixels, int tiles, int offset) {
        // The canvas is centered in its original tile rectangle. Use half-pixels to keep odd sizes exact.
        return Math.floorDiv(tiles * PIXELS_PER_BLOCK - pixels + 2 * offset, 2 * PIXELS_PER_BLOCK);
    }

    private static int coveredTiles(int pixels, int tiles, int offset) {
        int end = -Math.floorDiv(-(tiles * PIXELS_PER_BLOCK + pixels + 2 * offset), 2 * PIXELS_PER_BLOCK);
        return end - startTile(pixels, tiles, offset);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (WIDTH.equals(accessor) || HEIGHT.equals(accessor) || OFFSET.equals(accessor)) {
            this.recalculateBoundingBox();
        }
    }

    @Override
    protected AABB calculateBoundingBox(BlockPos pos, Direction direction) {
        return boxAt(wallCenter(pos, direction, this.offset()), direction);
    }

    private Vec3 wallCenter(BlockPos pos, Direction direction, PaintingOffset offset) {
        Direction acrossWall = direction.getCounterClockWise();
        // Center even spans on the seam, as vanilla does, including a partial last block.
        double acrossOffset = (this.columns() % 2 == 0 ? 0.5 : 0.0) + offset.horizontal() / (double) PIXELS_PER_BLOCK;
        double verticalOffset = (this.rows() % 2 == 0 ? 0.5 : 0.0) + offset.vertical() / (double) PIXELS_PER_BLOCK;
        double x = pos.getX() + 0.5 - direction.getStepX() * INSET_FROM_BLOCK_CENTER
                + acrossWall.getStepX() * acrossOffset;
        double y = pos.getY() + 0.5 + verticalOffset;
        double z = pos.getZ() + 0.5 - direction.getStepZ() * INSET_FROM_BLOCK_CENTER
                + acrossWall.getStepZ() * acrossOffset;
        return new Vec3(x, y, z);
    }

    private AABB boxAt(Vec3 center, Direction direction) {
        double halfWidth = this.getWidth() / (2.0 * PIXELS_PER_BLOCK);
        double halfHeight = this.getHeight() / (2.0 * PIXELS_PER_BLOCK);
        double halfX = direction.getAxis() == Direction.Axis.X ? HALF_THICKNESS : halfWidth;
        double halfZ = direction.getAxis() == Direction.Axis.Z ? HALF_THICKNESS : halfWidth;
        return new AABB(center.x - halfX, center.y - halfHeight, center.z - halfZ,
                center.x + halfX, center.y + halfHeight, center.z + halfZ);
    }

    @Override
    public boolean survives() {
        return canHangAt(offset(), this.getBoundingBox());
    }

    private boolean canHangAt(PaintingOffset offset, AABB bounds) {
        if (!this.level().noCollision(this, bounds)
                || !this.level().getEntities(this, bounds, HangingEntity.class::isInstance).isEmpty()) {
            return false;
        }

        int columns = this.coverageColumns(offset);
        int rows = this.coverageRows(offset);
        Direction acrossWall = this.getDirection().getCounterClockWise();
        BlockPos firstBackingBlock = this.coverageStart(offset).relative(this.getDirection().getOpposite());
        BlockPos.MutableBlockPos backingBlock = new BlockPos.MutableBlockPos();
        for (int column = 0; column < columns; column++) {
            for (int row = 0; row < rows; row++) {
                backingBlock.set(firstBackingBlock).move(acrossWall, column).move(Direction.UP, row);
                BlockState state = this.level().getBlockState(backingBlock);
                if (!Block.canSupportCenter(this.level(), backingBlock, this.getDirection())
                        && !state.isSolid() && !DiodeBlock.isDiode(state)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSquared) {
        double minimumViewDistance = 32 * getViewScale();
        return distanceSquared < minimumViewDistance * minimumViewDistance
                || super.shouldRenderAtSqrDistance(distanceSquared);
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        CompoundTag tag = new CompoundTag();
        UUID imageId = this.imageId();
        if (imageId != null) {
            PaintingNbt.putUuid(tag, IMAGE_TAG, imageId);
        }
        tag.putInt("Width", this.getWidth());
        tag.putInt("Height", this.getHeight());
        tag.putByte("facing", (byte) this.getDirection().get2DDataValue());
        String title = this.entityData.get(TITLE);
        String author = this.entityData.get(AUTHOR);
        if (!title.isEmpty()) {
            tag.putString("Title", title);
        }
        if (!author.isEmpty()) {
            tag.putString("Author", author);
        }
        this.lighting().write(tag);
        this.framing().write(tag);
        this.offset().write(tag);
        this.plaque().write(tag);
        output.store(PAINTING_FIELDS, tag);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        CompoundTag tag = input.read(PAINTING_FIELDS).orElseGet(CompoundTag::new);
        int width = PaintingNbt.intValue(tag, "Width");
        int height = PaintingNbt.intValue(tag, "Height");
        if (PaintingFormat.isWallSize(width, height)) {
            this.entityData.set(WIDTH, width);
            this.entityData.set(HEIGHT, height);
        }
        this.setImageId(PaintingNbt.uuid(tag, IMAGE_TAG));
        this.entityData.set(TITLE, PaintingItem.sanitizeTitle(PaintingNbt.text(tag, "Title")));
        this.entityData.set(AUTHOR, PaintingItem.sanitizeAuthor(PaintingNbt.text(tag, "Author")));
        this.entityData.set(LIGHTING, PaintingLighting.read(tag).packed());
        this.entityData.set(FRAMING, PaintingFraming.read(tag).packed());
        this.entityData.set(OFFSET, PaintingOffset.read(tag).packed());
        this.writePlaqueData(PaintingPlaque.read(tag));
        this.setDirection(Direction.from2DDataValue(PaintingNbt.byteValue(tag, "facing")));
    }

    @Override
    public ItemStack getPickResult() {
        UUID imageId = this.imageId();
        if (imageId == null) {
            return ItemStack.EMPTY;
        }
        ItemStack item = PaintingItem.create(imageId, this.getWidth(), this.getHeight(), this.title(), this.author(),
                this.lighting(), this.framing());
        PaintingItem.withOffset(item, this.offset());
        return PaintingItem.withPlaque(item, this.plaque());
    }

    @Override
    public void dropItem(ServerLevel serverLevel, @Nullable Entity breaker) {
        if (!serverLevel.getGameRules().get(GameRules.ENTITY_DROPS)) {
            return;
        }
        this.playSound(SoundEvents.PAINTING_BREAK, 1.0F, 1.0F);
        if (breaker instanceof Player player && player.getAbilities().instabuild) {
            return;
        }
        ItemStack item = this.getPickResult();
        if (!item.isEmpty()) {
            this.spawnAtLocation(serverLevel, item);
        }
    }

    @Override
    public void playPlacementSound() {
        this.playSound(SoundEvents.PAINTING_PLACE, 1.0F, 1.0F);
    }

    @Override
    public void snapTo(double x, double y, double z, float yaw, float pitch) {
        this.setPos(x, y, z);
    }

    @Override
    public Vec3 trackingPosition() {
        return Vec3.atLowerCornerOf(this.pos);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        return new ClientboundAddEntityPacket(this, this.getDirection().get3DDataValue(), this.getPos());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        this.setDirection(Direction.from3DDataValue(packet.getData()));
    }
}
