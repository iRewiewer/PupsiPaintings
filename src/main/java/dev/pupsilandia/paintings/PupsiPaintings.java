package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.light.PaintingLights;
import dev.pupsilandia.paintings.plaque.Plaques;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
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

    public PupsiPaintings(FMLJavaModLoadingContext context) {
        var modBus = context.getModEventBus();
        ITEMS.register(modBus);
        ModEntities.register(modBus);
        PaintingLights.register(modBus);
        Easels.register(modBus);
        Plaques.register(modBus);
        modBus.addListener(this::populateTools);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayerInteractEvent.RightClickBlock.class, PaintingItem::place);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                PlayerInteractEvent.RightClickItem.class, PaintingItem::editInAir);
        MinecraftForge.EVENT_BUS.addListener(PaintNetwork::logout);
        PaintNetwork.register();
    }

    private void populateTools(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(PAINT_SET.get());
            event.accept(PAINTING_ALBUM.get());
            event.accept(Easels.EASEL_ITEM.get());
        }
    }
}
