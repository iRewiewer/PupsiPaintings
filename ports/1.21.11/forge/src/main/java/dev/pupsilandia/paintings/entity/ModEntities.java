package dev.pupsilandia.paintings.entity;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PupsiPaintings.ID);

    private static final ResourceKey<EntityType<?>> PAINTING_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
            PaintingIdentifiers.id(PupsiPaintings.ID, "custom_painting"));
    public static final RegistryObject<EntityType<CustomPainting>> PAINTING = TYPES.register(PAINTING_KEY.identifier().getPath(),
            () -> EntityType.Builder.<CustomPainting>of(CustomPainting::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSummon()
                    .build(PAINTING_KEY));

    private ModEntities() {
    }

    public static void register(BusGroup modBus) {
        TYPES.register(modBus);
    }
}
