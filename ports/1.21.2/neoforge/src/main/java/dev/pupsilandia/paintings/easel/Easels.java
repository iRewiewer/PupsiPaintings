package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Easels {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PupsiPaintings.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, PupsiPaintings.ID);
    public static final DeferredHolder<Item, Item> EASEL_ITEM = ITEMS.registerItem("easel", EaselItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<EaselEntity>> EASEL_ENTITY = ENTITIES.register("easel",
            id -> EntityType.Builder.<EaselEntity>of(EaselEntity::new, MobCategory.MISC)
                    .sized(0.92F, 1.75F)
                    .clientTrackingRange(10)
                    .updateInterval(Integer.MAX_VALUE)
                    .setShouldReceiveVelocityUpdates(false)
                    .noSummon()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    private Easels() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        EaselNetwork.register();
    }
}
