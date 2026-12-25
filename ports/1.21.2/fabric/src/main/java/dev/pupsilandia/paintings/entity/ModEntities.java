package dev.pupsilandia.paintings.entity;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private static EntityType<CustomPainting> painting;
    public static final Supplier<EntityType<CustomPainting>> PAINTING = () -> painting;

    private ModEntities() {
    }

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, PupsiPaintings.id("custom_painting"));
        painting = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                FabricEntityTypeBuilder.<CustomPainting>create(MobCategory.MISC, CustomPainting::new)
                        .dimensions(EntityDimensions.fixed(0.5F, 0.5F))
                        .trackRangeChunks(10)
                        .trackedUpdateRate(Integer.MAX_VALUE)
                        .forceTrackedVelocityUpdates(false)
                        .disableSummon()
                        .build(key));
    }
}
