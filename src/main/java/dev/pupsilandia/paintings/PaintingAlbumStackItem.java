package dev.pupsilandia.paintings;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

abstract class PaintingAlbumStackItem extends Item {
    PaintingAlbumStackItem(Properties properties) {
        super(properties);
    }

    @Override
    public final void appendHoverText(ItemStack album, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        addAlbumTooltip(album, level == null ? null : level.registryAccess(), tooltip);
    }

    protected abstract void addAlbumTooltip(ItemStack album, @Nullable HolderLookup.Provider registries,
                                             List<Component> tooltip);
}
