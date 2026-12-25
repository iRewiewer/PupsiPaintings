package dev.pupsilandia.paintings;

import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

abstract class PaintingAlbumStackItem extends Item {
    PaintingAlbumStackItem(Properties properties) {
        super(properties);
    }

    @Override
    public final void appendHoverText(ItemStack album, TooltipContext context, TooltipDisplay display,
                                      Consumer<Component> tooltip, TooltipFlag flag) {
        addAlbumTooltip(album, context.registries(), tooltip);
    }

    protected abstract void addAlbumTooltip(ItemStack album, @Nullable HolderLookup.Provider registries,
                                             Consumer<Component> tooltip);
}
