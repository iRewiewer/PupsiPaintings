package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.light.PaintingLightHooks;
import dev.pupsilandia.paintings.network.PaintingChannel;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(PupsiPaintings.ID)
public final class PupsiPaintings {
    public static final String ID = "pupsipaintings";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    public static final DeferredHolder<Item, Item> PAINT_SET = ITEMS.register("paint_set",
            () -> new PaintSetItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, Item> PAINTING_ALBUM = ITEMS.register("painting_album",
            () -> new PaintingAlbumItem(new Item.Properties().stacksTo(1)));

    public PupsiPaintings(IEventBus modBus) {
        ITEMS.register(modBus);
        ModEntities.register(modBus);
        PaintingLightHooks.register(modBus);
        Easels.register(modBus);
        Plaques.register(modBus);
        modBus.addListener(this::populateTools);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayerInteractEvent.RightClickBlock.class, PupsiPaintings::place);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayerInteractEvent.RightClickItem.class, PupsiPaintings::editInAir);
        PaintNetwork.register();
        PaintingChannel.registerPayloadHandlers(modBus);
    }

    private static void place(PlayerInteractEvent.RightClickBlock event) {
        // Let protection handlers already on the NeoForge bus veto the item use.
        TriState decision = event.getUseItem();
        if (decision != null && decision != TriState.FALSE && event.getItemStack().is(Items.PAINTING)) {
            var result = PaintingItem.place(event.getEntity(), event.getLevel(), event.getItemStack(),
                    event.getPos(), event.getFace());
            if (result != InteractionResult.PASS) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        }
    }

    private static void editInAir(PlayerInteractEvent.RightClickItem event) {
        var result = PaintingItem.editInAir(event.getEntity(), event.getLevel(), event.getHand());
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    private void populateTools(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(PAINT_SET.get());
            event.accept(PAINTING_ALBUM.get());
            event.accept(Easels.EASEL_ITEM.get());
        }
    }
}
