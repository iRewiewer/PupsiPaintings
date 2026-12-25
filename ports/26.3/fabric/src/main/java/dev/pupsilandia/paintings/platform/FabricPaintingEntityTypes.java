package dev.pupsilandia.paintings.platform;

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
                EntityType.Builder.of(factory, MobCategory.MISC)
                        .sized(width, height)
                        .clientTrackingRange(10)
                        .updateInterval(Integer.MAX_VALUE)
                        .dontTrackDeltas()
                        .noSummon()
                        .build(key));
    }
}
