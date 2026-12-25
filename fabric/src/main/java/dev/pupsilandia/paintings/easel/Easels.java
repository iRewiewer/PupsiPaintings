package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

public final class Easels {
    private static EntityType<EaselEntity> easelEntity;
    public static final Supplier<Item> EASEL_ITEM = () -> BuiltInRegistries.ITEM.get(PupsiPaintings.id("easel"));
    public static final Supplier<EntityType<EaselEntity>> EASEL_ENTITY = () -> easelEntity;

    private Easels() {
    }

    public static void register() {
        var id = PupsiPaintings.id("easel");
        Registry.register(BuiltInRegistries.ITEM, id, new EaselItem(new Item.Properties()));
        easelEntity = Registry.register(BuiltInRegistries.ENTITY_TYPE, id,
                FabricEntityTypeBuilder.create(MobCategory.MISC, EaselEntity::new)
                        .dimensions(EntityDimensions.fixed(0.92F, 1.75F))
                        .trackRangeChunks(10)
                        .trackedUpdateRate(Integer.MAX_VALUE)
                        .forceTrackedVelocityUpdates(false)
                        .disableSummon()
                        .build());
        EaselNetwork.register();
    }
}
