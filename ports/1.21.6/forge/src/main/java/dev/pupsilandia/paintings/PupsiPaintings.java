package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.entity.ModEntities;
import dev.pupsilandia.paintings.easel.Easels;
import dev.pupsilandia.paintings.light.PaintingLightHooks;
import dev.pupsilandia.paintings.plaque.Plaques;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(PupsiPaintings.ID)
public final class PupsiPaintings {
    public static final String ID = "pupsipaintings";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final ResourceKey<Item> PAINT_SET_KEY = ResourceKey.create(Registries.ITEM,
            PaintingIdentifiers.id(ID, "paint_set"));
    private static final ResourceKey<Item> ALBUM_KEY = ResourceKey.create(Registries.ITEM,
            PaintingIdentifiers.id(ID, "painting_album"));
    public static final RegistryObject<Item> PAINT_SET = ITEMS.register(PAINT_SET_KEY.location().getPath(),
            () -> new PaintSetItem(new Item.Properties().setId(PAINT_SET_KEY).stacksTo(1)));
    public static final RegistryObject<Item> PAINTING_ALBUM = ITEMS.register(ALBUM_KEY.location().getPath(),
            () -> new PaintingAlbumItem(new Item.Properties().setId(ALBUM_KEY).stacksTo(1)));

    public PupsiPaintings(FMLJavaModLoadingContext context) {
        var modBus = context.getModBusGroup();
        ITEMS.register(modBus);
        ModEntities.register(modBus);
        PaintingLightHooks.register(modBus);
        Easels.register(modBus);
        Plaques.register(modBus);
        BuildCreativeModeTabContentsEvent.getBus(modBus).addListener(this::populateTools);
        PlayerInteractEvent.RightClickBlock.BUS.addListener(Priority.LOWEST,
                (Predicate<PlayerInteractEvent.RightClickBlock>) PupsiPaintings::place);
        PlayerInteractEvent.RightClickItem.BUS.addListener(Priority.LOWEST,
                (Predicate<PlayerInteractEvent.RightClickItem>) PupsiPaintings::editInAir);
        PaintNetwork.register();
    }

    private static boolean place(PlayerInteractEvent.RightClickBlock event) {
        // Let earlier protection handlers veto the item use.
        if (event.getUseItem() == Result.DENY) {
            return false;
        }
        var result = PaintingItem.place(event.getEntity(), event.getLevel(), event.getItemStack(),
                event.getPos(), event.getFace());
        if (result == InteractionResult.PASS) {
            return false;
        }
        event.setCancellationResult(result);
        return true;
    }

    private static boolean editInAir(PlayerInteractEvent.RightClickItem event) {
        var result = PaintingItem.editInAir(event.getEntity(), event.getLevel(), event.getHand());
        if (result == InteractionResult.PASS) {
            return false;
        }
        event.setCancellationResult(result);
        return true;
    }

    private void populateTools(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(PAINT_SET.get());
            event.accept(PAINTING_ALBUM.get());
            event.accept(Easels.EASEL_ITEM.get());
        }
    }
}
