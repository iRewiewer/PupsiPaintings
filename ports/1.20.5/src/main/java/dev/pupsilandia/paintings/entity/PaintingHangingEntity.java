package dev.pupsilandia.paintings.entity;

import dev.pupsilandia.paintings.platform.PaintingEntityData;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.Level;

abstract class PaintingHangingEntity extends HangingEntity {
    protected PaintingHangingEntity(EntityType<? extends HangingEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected final void defineSynchedData(SynchedEntityData.Builder builder) {
        definePaintingData(builder::define);
    }

    protected abstract void definePaintingData(PaintingEntityData data);

    @Override
    public final void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        // Wall offsets use exact placement and do not interpolate.
        setPos(x, y, z);
    }
}
