package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.light.PaintingLightHooks;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(PupsiPaintings.ID)
public final class PupsiPaintings {
    public static final String ID = "pupsipaintings";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> PAINT_SET = ITEMS.register("paint_set",
            () -> new PaintSetItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> PAINTING_ALBUM = ITEMS.register("painting_album",
            () -> new PaintingAlbumItem(new Item.Properties().stacksTo(1)));

    public PupsiPaintings() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(modBus);
        ModEntities.register(modBus);
        PaintingLightHooks.register(modBus);
        Easels.register(modBus);
        Plaques.register(modBus);
        modBus.addListener(this::populateTools);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayerInteractEvent.RightClickBlock.class, PupsiPaintings::place);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayerInteractEvent.RightClickItem.class, PupsiPaintings::editInAir);
        PaintNetwork.register();
    }

    private static void place(PlayerInteractEvent.RightClickBlock event) {
        // Let protection handlers already on the Forge bus veto the item use.
        if (event.getUseItem() != Event.Result.DENY) {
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
