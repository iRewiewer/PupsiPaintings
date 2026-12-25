package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

public final class Easels {
    private static final ResourceLocation EASEL_ID = PupsiPaintings.id("easel");
    private static EntityType<EaselEntity> easelEntity;
    public static final Supplier<Item> EASEL_ITEM = () -> BuiltInRegistries.ITEM.getValue(EASEL_ID);
    public static final Supplier<EntityType<EaselEntity>> EASEL_ENTITY = () -> easelEntity;

    private Easels() {
    }

    public static void register() {
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, EASEL_ID);
        ResourceKey<EntityType<?>> entityKey = ResourceKey.create(Registries.ENTITY_TYPE, EASEL_ID);
        Registry.register(BuiltInRegistries.ITEM, itemKey, new EaselItem(new Item.Properties().setId(itemKey)));
        easelEntity = Registry.register(BuiltInRegistries.ENTITY_TYPE, entityKey,
                FabricEntityTypeBuilder.<EaselEntity>create(MobCategory.MISC, EaselEntity::new)
                        .dimensions(EntityDimensions.fixed(0.92F, 1.75F))
                        .trackRangeChunks(10)
                        .trackedUpdateRate(Integer.MAX_VALUE)
                        .forceTrackedVelocityUpdates(false)
                        .disableSummon()
                        .build(entityKey));
        EaselNetwork.register();
    }
}
