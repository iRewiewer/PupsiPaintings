package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Easels {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PupsiPaintings.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PupsiPaintings.ID);
    public static final RegistryObject<Item> EASEL_ITEM = ITEMS.register("easel", () -> new EaselItem(new Item.Properties()));
    public static final RegistryObject<EntityType<EaselEntity>> EASEL_ENTITY = ENTITIES.register("easel",
            () -> EntityType.Builder.<EaselEntity>of(EaselEntity::new, MobCategory.MISC)
                    .sized(0.92F, 1.75F)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSummon()
                    .build(PupsiPaintings.ID + ":easel"));

    private Easels() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        EaselNetwork.register();
    }
}
