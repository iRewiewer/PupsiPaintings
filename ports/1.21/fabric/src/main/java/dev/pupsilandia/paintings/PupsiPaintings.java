package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.light.PaintingLightHooks;
import dev.pupsilandia.paintings.plaque.Plaques;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

public final class PupsiPaintings implements ModInitializer {
    public static final String ID = "pupsipaintings";
    public static final Supplier<Item> PAINT_SET = () -> BuiltInRegistries.ITEM.get(id("paint_set"));
    public static final Supplier<Item> PAINTING_ALBUM = () -> BuiltInRegistries.ITEM.get(id("painting_album"));

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ITEM, id("paint_set"), new PaintSetItem(new Item.Properties().stacksTo(1)));
        Registry.register(BuiltInRegistries.ITEM, id("painting_album"), new PaintingAlbumItem(new Item.Properties().stacksTo(1)));
        ModEntities.register();
        PaintingLightHooks.register();
        Easels.register();
        Plaques.register();
        PaintNetwork.register();

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(PAINT_SET.get());
            entries.accept(PAINTING_ALBUM.get());
            entries.accept(Easels.EASEL_ITEM.get());
        });

        ResourceLocation paintingPlacement = id("painting_placement");
        // Give protection callbacks in the default phase a chance to veto placement first.
        UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, paintingPlacement);
        UseBlockCallback.EVENT.register(paintingPlacement, (player, level, hand, hit) ->
                PaintingItem.place(player, level, player.getItemInHand(hand), hit.getBlockPos(), hit.getDirection()));
        UseItemCallback.EVENT.register((player, level, hand) -> {
            var stack = player.getItemInHand(hand);
            var result = PaintingItem.editInAir(player, level, hand);
            return result == InteractionResult.SUCCESS ? InteractionResultHolder.success(stack) : InteractionResultHolder.pass(stack);
        });
    }

    public static ResourceLocation id(String path) {
        return PaintingIdentifiers.id(ID, path);
    }
}
