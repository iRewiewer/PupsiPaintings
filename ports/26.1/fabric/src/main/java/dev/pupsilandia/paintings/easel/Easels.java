package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.FabricPaintingEntityTypes;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

public final class Easels {
    private static final Identifier EASEL_ID = PupsiPaintings.id("easel");
    private static EntityType<EaselEntity> easelEntity;
    public static final Supplier<Item> EASEL_ITEM = () -> BuiltInRegistries.ITEM.getValue(EASEL_ID);
    public static final Supplier<EntityType<EaselEntity>> EASEL_ENTITY = () -> easelEntity;

    private Easels() {
    }

    public static void register() {
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, EASEL_ID);
        ResourceKey<EntityType<?>> entityKey = ResourceKey.create(Registries.ENTITY_TYPE, EASEL_ID);
        Registry.register(BuiltInRegistries.ITEM, itemKey, new EaselItem(new Item.Properties().setId(itemKey)));
        easelEntity = FabricPaintingEntityTypes.register(entityKey, EaselEntity::new, 0.92F, 1.75F);
        EaselNetwork.register();
    }
}
