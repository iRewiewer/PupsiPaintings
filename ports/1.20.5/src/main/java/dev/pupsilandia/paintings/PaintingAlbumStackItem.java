package dev.pupsilandia.paintings;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

abstract class PaintingAlbumStackItem extends Item {
    PaintingAlbumStackItem(Properties properties) {
        super(properties);
    }

    @Override
    public final void appendHoverText(ItemStack album, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        addAlbumTooltip(album, context.registries(), tooltip);
    }

    protected abstract void addAlbumTooltip(ItemStack album, @Nullable HolderLookup.Provider registries,
                                             List<Component> tooltip);
}
