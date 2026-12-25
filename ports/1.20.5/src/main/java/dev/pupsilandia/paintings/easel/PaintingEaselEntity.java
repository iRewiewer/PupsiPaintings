package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.platform.PaintingEntityData;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

abstract class PaintingEaselEntity extends Entity {
    PaintingEaselEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected final void defineSynchedData(SynchedEntityData.Builder builder) {
        definePaintingData(builder::define);
    }

    protected abstract void definePaintingData(PaintingEntityData data);
}
