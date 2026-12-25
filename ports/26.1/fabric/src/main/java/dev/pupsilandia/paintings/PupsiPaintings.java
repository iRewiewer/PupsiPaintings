package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.light.PaintingLightHooks;
import dev.pupsilandia.paintings.plaque.Plaques;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

public final class PupsiPaintings implements ModInitializer {
    public static final String ID = "pupsipaintings";
    private static final ResourceKey<Item> PAINT_SET_KEY = ResourceKey.create(Registries.ITEM, id("paint_set"));
    private static final ResourceKey<Item> ALBUM_KEY = ResourceKey.create(Registries.ITEM, id("painting_album"));
    private static final ResourceKey<CreativeModeTab> TOOLS_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.withDefaultNamespace("tools_and_utilities"));
    public static final Supplier<Item> PAINT_SET = () -> BuiltInRegistries.ITEM.getValue(PAINT_SET_KEY.identifier());
    public static final Supplier<Item> PAINTING_ALBUM = () -> BuiltInRegistries.ITEM.getValue(ALBUM_KEY.identifier());

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ITEM, PAINT_SET_KEY, new PaintSetItem(new Item.Properties().setId(PAINT_SET_KEY).stacksTo(1)));
        Registry.register(BuiltInRegistries.ITEM, ALBUM_KEY, new PaintingAlbumItem(new Item.Properties().setId(ALBUM_KEY).stacksTo(1)));
        ModEntities.register();
        PaintingLightHooks.register();
        Easels.register();
        Plaques.register();
        PaintNetwork.register();

        CreativeModeTabEvents.modifyOutputEvent(TOOLS_TAB).register(entries -> {
            entries.accept(PAINT_SET.get());
            entries.accept(PAINTING_ALBUM.get());
            entries.accept(Easels.EASEL_ITEM.get());
        });

        Identifier paintingPlacement = id("painting_placement");
        // Give protection callbacks in the default phase a chance to veto placement first.
        UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, paintingPlacement);
        UseBlockCallback.EVENT.register(paintingPlacement, (player, level, hand, hit) ->
                PaintingItem.place(player, level, player.getItemInHand(hand), hit.getBlockPos(), hit.getDirection()));
        UseItemCallback.EVENT.register(PaintingItem::editInAir);
    }

    public static Identifier id(String path) {
        return PaintingIdentifiers.id(ID, path);
    }
}
