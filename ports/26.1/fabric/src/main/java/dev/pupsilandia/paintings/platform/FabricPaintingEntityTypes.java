package dev.pupsilandia.paintings.platform;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class FabricPaintingEntityTypes {
    private FabricPaintingEntityTypes() {
    }

    public static <T extends Entity> EntityType<T> register(ResourceKey<EntityType<?>> key,
            EntityType.EntityFactory<T> factory, float width, float height) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                FabricEntityTypeBuilder.create(MobCategory.MISC, factory)
                        .dimensions(net.minecraft.world.entity.EntityDimensions.fixed(width, height))
                        .trackRangeChunks(10)
                        .trackedUpdateRate(Integer.MAX_VALUE)
                        .forceTrackedVelocityUpdates(false)
                        .disableSummon()
                        .build(key));
    }
}
