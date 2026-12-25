package dev.pupsilandia.paintings.entity;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, PupsiPaintings.ID);

    public static final DeferredHolder<EntityType<?>, EntityType<CustomPainting>> PAINTING = TYPES.register("custom_painting",
            id -> EntityType.Builder.<CustomPainting>of(CustomPainting::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSummon()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
