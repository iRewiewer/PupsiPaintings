package dev.pupsilandia.paintings;

import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class PaintingStackData {
    private PaintingStackData() {
    }

    // This view is for reading. Route all writes through edit so modern components can be replaced atomically.
    @Nullable
    static CompoundTag read(ItemStack stack, String key) {
        return stack.getTagElement(key);
    }

    static void edit(ItemStack stack, String key, Consumer<CompoundTag> change) {
        change.accept(stack.getOrCreateTagElement(key));
    }

    static void setDisplayName(ItemStack stack, Component name, boolean hideAdditionalTooltip) {
        stack.setHoverName(name);
        if (hideAdditionalTooltip) {
            stack.hideTooltipPart(ItemStack.TooltipPart.ADDITIONAL);
        }
    }

    public static boolean hasDisplayName(ItemStack stack) {
        return stack.hasCustomHoverName();
    }

    public static ItemStack readStored(CompoundTag data, HolderLookup.Provider registries) {
        return ItemStack.of(data);
    }

    public static Tag writeStored(ItemStack stack, HolderLookup.Provider registries) {
        return stack.save(new CompoundTag());
    }
}
