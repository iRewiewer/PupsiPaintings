package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PaintingStackData;
import dev.pupsilandia.paintings.platform.PaintingEntityData;

import dev.pupsilandia.paintings.platform.PaintingReach;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFrame;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PaintingLighting;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

public final class EaselEntity extends PaintingEaselEntity {
    public static final int MAX_TILT = 30;
    public static final int DEFAULT_TILT = 12;
    public static final float SHELF_HEIGHT = 0.94F;
    public static final float SHELF_DEPTH = -0.27F;
    public static final float CANVAS_CLEARANCE = 0.025F;
    public static final float SUPPORT_WIDTH = 0.10F;
    public static final float SUPPORT_DEPTH = 0.092F;
    public static final float LOWER_BRACE_HEIGHT = 0.29F;
    public static final float UPPER_BRACE_HEIGHT = 0.69F;
    private static final float BASE_HALF_WIDTH = 0.48F;
    private static final float MAX_CANVAS_EDGE = 2.0F;
    private static final double REACH_PADDING = 1.0;
    private static final EntityDataAccessor<Direction> FACING =
            SynchedEntityData.defineId(EaselEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> TILT =
            SynchedEntityData.defineId(EaselEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> DISPLAY =
            SynchedEntityData.defineId(EaselEntity.class, EntityDataSerializers.ITEM_STACK);

    public EaselEntity(EntityType<? extends EaselEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void definePaintingData(PaintingEntityData data) {
        data.define(FACING, Direction.NORTH);
        data.define(TILT, DEFAULT_TILT);
        data.define(DISPLAY, ItemStack.EMPTY);
    }

    public Direction facing() {
        return entityData.get(FACING);
    }

    void setFacing(Direction direction) {
        if (direction.getAxis().isHorizontal()) {
            entityData.set(FACING, direction);
        }
    }

    public int tilt() {
        return entityData.get(TILT);
    }

    public int canvasWidth() {
        return PaintingItem.widthPixels(entityData.get(DISPLAY));
    }

    public int canvasHeight() {
        return PaintingItem.heightPixels(entityData.get(DISPLAY));
    }

    public PaintingFraming framing() {
        return PaintingItem.framing(entityData.get(DISPLAY));
    }

    public PaintingLighting lighting() {
        return PaintingItem.lighting(entityData.get(DISPLAY));
    }

    @Nullable
    public UUID imageId() {
        return PaintingItem.imageId(entityData.get(DISPLAY));
    }

    public float canvasScale() {
        return canvasScale(entityData.get(DISPLAY));
    }

    public float supportHeight() {
        return supportHeight(entityData.get(DISPLAY));
    }

    public float braceSpan() {
        return braceSpan(entityData.get(DISPLAY));
    }

    public float braceThickness() {
        return braceThickness(supportHeight());
    }

    private static float canvasScale(ItemStack painting) {
        int longestEdge = Math.max(PaintingItem.widthPixels(painting), PaintingItem.heightPixels(painting));
        return longestEdge == 0 ? 1.0F : Math.min(1.0F, MAX_CANVAS_EDGE * PaintingFormat.PIXELS_PER_BLOCK / longestEdge);
    }

    private static float supportHeight(ItemStack painting) {
        if (painting.isEmpty()) {
            return 0.98F;
        }
        float canvasHeight = PaintingItem.heightPixels(painting) * canvasScale(painting) / PaintingFormat.PIXELS_PER_BLOCK;
        return Math.max(0.08F, canvasHeight * 0.94F + CANVAS_CLEARANCE);
    }

    private static float braceSpan(ItemStack painting) {
        if (painting.isEmpty()) {
            return 0.62F;
        }
        float width = PaintingItem.widthPixels(painting) * canvasScale(painting) / PaintingFormat.PIXELS_PER_BLOCK;
        return Mth.clamp(width * 0.72F, SUPPORT_WIDTH, 0.84F);
    }

    private static float braceThickness(float supportHeight) {
        return Math.min(0.075F, supportHeight * 0.22F);
    }

    boolean canEdit(ServerPlayer player) {
        return isAlive() && player.level() == level() && player.level().getEntity(getId()) == this
                && canUse(player, player.getMainHandItem()) && PaintingReach.canReach(player, this, REACH_PADDING);
    }

    private boolean canUse(Player player, ItemStack stack) {
        return player.isAlive() && !player.isSpectator() && level().getWorldBorder().isWithinBounds(blockPosition())
                && level().mayInteract(player, blockPosition()) && player.mayUseItemAt(blockPosition(), facing(), stack);
    }

    boolean applyTilt(int degrees) {
        if (degrees < 0 || degrees > MAX_TILT || !canDisplay(entityData.get(DISPLAY), degrees)) {
            return false;
        }
        entityData.set(TILT, degrees);
        return true;
    }

    boolean hasFloor() {
        return Block.canSupportCenter(level(), blockPosition().below(), Direction.UP);
    }

    boolean canStand() {
        return hasFloor() && level().noCollision(this, baseBounds()) && canDisplay(ItemStack.EMPTY, tilt())
                && level().getEntities(this, getBoundingBox()).isEmpty();
    }

    private AABB baseBounds() {
        return new AABB(getX() - BASE_HALF_WIDTH, getY(), getZ() - BASE_HALF_WIDTH,
                getX() + BASE_HALF_WIDTH, getY() + SHELF_HEIGHT, getZ() + BASE_HALF_WIDTH);
    }

    void playPlaceSound() {
        playSound(SoundEvents.WOOD_PLACE, 1.0F, 1.0F);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!canUse(player, held)) {
            return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer serverPlayer && canEdit(serverPlayer)) {
                EaselNetwork.open(serverPlayer, this);
            }
            return level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }

        if (imageId() == null && PaintingItem.imageId(held) != null) {
            if (!level().isClientSide()) {
                mount(player, held);
            }
            return level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        if (imageId() != null && held.isEmpty()) {
            if (!level().isClientSide()) {
                takePainting(player);
            }
            return level().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private void mount(Player player, ItemStack stack) {
        if (!canDisplay(stack, tilt())) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.easel_space"), true);
            return;
        }
        entityData.set(DISPLAY, stack.split(1));
        playSound(SoundEvents.PAINTING_PLACE, 1.0F, 1.0F);
    }

    private void takePainting(Player player) {
        ItemStack painting = entityData.get(DISPLAY).copy();
        Inventory inventory = player.getInventory();
        int slot = inventory.getSlotWithRemainingSpace(painting);
        if (slot < 0) {
            slot = inventory.getFreeSlot();
        }
        if (slot < 0 || !inventory.add(slot, painting)) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.easel_full_inventory"), true);
            return;
        }
        entityData.set(DISPLAY, ItemStack.EMPTY);
        player.containerMenu.broadcastChanges();
        playSound(SoundEvents.PAINTING_BREAK, 1.0F, 1.0F);
    }

    private boolean canDisplay(ItemStack painting, int degrees) {
        return level().noCollision(this, supportBounds(painting, degrees))
                && (painting.isEmpty() || level().noCollision(this, canvasBounds(painting, degrees)));
    }

    private AABB canvasBounds(ItemStack painting, int degrees) {
        double scale = canvasScale(painting) / PaintingFormat.PIXELS_PER_BLOCK;
        double width = PaintingItem.widthPixels(painting) * scale;
        double height = PaintingItem.heightPixels(painting) * scale;
        PaintingFraming framing = PaintingItem.framing(painting);
        double trimScale = framing.style() == PaintingFrame.NONE ? 0 : framing.size().scale();
        // The visible bottom edge rests above the pivot. Bound the exact rendered overhang conservatively.
        double overhang = framing.outside() ? Math.min(3.25 * scale, Math.min(width, height) * 0.23) * trimScale : 0;
        double frontDepth = (0.5 + 2.75 * trimScale) * scale;
        return tiltedBounds(width / 2 + overhang, CANVAS_CLEARANCE, CANVAS_CLEARANCE + height + 2 * overhang,
                -frontDepth, 0.5 * scale, degrees);
    }

    private AABB supportBounds(ItemStack painting, int degrees) {
        double half = SUPPORT_WIDTH / 2;
        double height = supportHeight(painting);
        double braceHalf = braceThickness((float) height) / 2;
        AABB mast = tiltedBounds(half, 0, height, SUPPORT_DEPTH - half, SUPPORT_DEPTH + half, degrees);
        AABB braceBand = tiltedBounds(braceSpan(painting) / 2, height * LOWER_BRACE_HEIGHT - braceHalf,
                height * UPPER_BRACE_HEIGHT + braceHalf, SUPPORT_DEPTH - braceHalf, SUPPORT_DEPTH + braceHalf, degrees);
        return mast.minmax(braceBand);
    }

    private AABB tiltedBounds(double halfWidth, double bottom, double top, double near, double far, int degrees) {
        double radians = Math.toRadians(degrees);
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        double back = SHELF_DEPTH + top * sin + far * cos;
        double front = SHELF_DEPTH + bottom * sin + near * cos;
        double low = getY() + SHELF_HEIGHT + bottom * cos - far * sin;
        double high = getY() + SHELF_HEIGHT + top * cos - near * sin;

        // The canvas' local +Z points into the easel, opposite the visible face.
        Direction rear = facing().getOpposite();
        if (rear.getAxis() == Direction.Axis.X) {
            return new AABB(getX() + front * rear.getStepX(), low, getZ() - halfWidth,
                    getX() + back * rear.getStepX(), high, getZ() + halfWidth);
        }
        return new AABB(getX() - halfWidth, low, getZ() + front * rear.getStepZ(),
                getX() + halfWidth, high, getZ() + back * rear.getStepZ());
    }

    public AABB getBoundingBoxForCulling() {
        return getBoundingBoxForCulling(tilt());
    }

    public AABB getBoundingBoxForCulling(int angle) {
        ItemStack painting = entityData.get(DISPLAY);
        AABB stand = getBoundingBox().minmax(baseBounds()).minmax(supportBounds(painting, angle));
        return painting.isEmpty() ? stand : stand.minmax(canvasBounds(painting, angle));
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(Easels.EASEL_ITEM.get());
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel && isAlive() && tickCount % 20 == 0 && !hasFloor()) {
            breakEasel(serverLevel, false);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        if (isRemoved() || amount <= 0 || isInvulnerableToBase(source)) {
            return false;
        }
        if (source.getEntity() instanceof Player player) {
            if (!canUse(player, player.getMainHandItem())) {
                return false;
            }
            breakEasel(serverLevel, player.getAbilities().instabuild);
        } else {
            breakEasel(serverLevel, false);
        }
        return true;
    }

    private void breakEasel(ServerLevel serverLevel, boolean creative) {
        playSound(SoundEvents.WOOD_BREAK, 1.0F, 1.0F);
        if (serverLevel.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            if (!creative) {
                spawnAtLocation(serverLevel, getPickResult());
            }
            ItemStack painting = entityData.get(DISPLAY).copy();
            if (!painting.isEmpty()) {
                spawnAtLocation(serverLevel, painting);
            }
        }
        discard();
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        setFacing(Direction.from2DDataValue(input.getByteOr("Facing", (byte) 0)));
        int angle = input.getIntOr("Tilt", DEFAULT_TILT);
        entityData.set(TILT, Mth.clamp(angle, 0, MAX_TILT));
        ItemStack painting = input.read("Display", CompoundTag.CODEC)
                .map(saved -> PaintingStackData.readStored(saved, level().registryAccess()))
                .orElse(ItemStack.EMPTY);
        entityData.set(DISPLAY, PaintingItem.imageId(painting) != null && painting.getCount() == 1
                ? painting : ItemStack.EMPTY);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putByte("Facing", (byte) facing().get2DDataValue());
        output.putInt("Tilt", tilt());
        ItemStack painting = entityData.get(DISPLAY);
        if (!painting.isEmpty()) {
            output.store("Display", CompoundTag.CODEC, PaintingStackData.writeStored(painting, level().registryAccess()));
        }
    }
}
