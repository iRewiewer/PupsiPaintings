package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Easels {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PupsiPaintings.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PupsiPaintings.ID);
    private static final ResourceLocation EASEL_ID = PaintingIdentifiers.id(PupsiPaintings.ID, "easel");
    public static final RegistryObject<Item> EASEL_ITEM = ITEMS.register(EASEL_ID.getPath(),
            () -> new EaselItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, EASEL_ID))));
    public static final RegistryObject<EntityType<EaselEntity>> EASEL_ENTITY = ENTITIES.register(EASEL_ID.getPath(),
            () -> EntityType.Builder.<EaselEntity>of(EaselEntity::new, MobCategory.MISC)
                    .sized(0.92F, 1.75F)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSummon()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, EASEL_ID)));

    private Easels() {
    }

    public static void register(BusGroup modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        EaselNetwork.register();
    }
}
