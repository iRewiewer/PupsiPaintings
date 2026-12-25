package dev.pupsilandia.paintings.entity;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.FabricPaintingEntityTypes;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;

public final class ModEntities {
    private static EntityType<CustomPainting> painting;
    public static final Supplier<EntityType<CustomPainting>> PAINTING = () -> painting;

    private ModEntities() {
    }

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, PupsiPaintings.id("custom_painting"));
        painting = FabricPaintingEntityTypes.register(key, CustomPainting::new, 0.5F, 0.5F);
    }
}
