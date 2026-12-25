package dev.pupsilandia.paintings;

import com.mojang.serialization.Dynamic;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class PaintingStackData {
    private static final int LEGACY_ITEM_DATA_VERSION = 3465;

    private PaintingStackData() {
    }

    // CustomData owns this view. Only the edit method writes to an item's component.
    @Nullable
    static CompoundTag read(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(key)) {
            return null;
        }
        CompoundTag tag = data.getUnsafe();
        return tag.contains(key, Tag.TAG_COMPOUND) ? tag.getCompound(key) : null;
    }

    static void edit(ItemStack stack, String key, Consumer<CompoundTag> change) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            CompoundTag data = tag.getCompound(key);
            change.accept(data);
            tag.put(key, data);
        });
    }

    static void setDisplayName(ItemStack stack, Component name, boolean hideAdditionalTooltip) {
        stack.set(DataComponents.CUSTOM_NAME, name);
        if (hideAdditionalTooltip) {
            stack.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, Unit.INSTANCE);
        }
    }

    public static boolean hasDisplayName(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_NAME);
    }

    public static ItemStack readStored(CompoundTag data, @Nullable HolderLookup.Provider registries) {
        HolderLookup.Provider lookup = registries != null ? registries
                : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        if (data.contains("Count", Tag.TAG_BYTE)) {
            // Vanilla does not visit the private Album list or an Easel's private Display tag.
            int currentVersion = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            Tag migrated = DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new Dynamic<>(NbtOps.INSTANCE, data), LEGACY_ITEM_DATA_VERSION, currentVersion).getValue();
            return ItemStack.parse(lookup, migrated).orElse(ItemStack.EMPTY);
        }
        return ItemStack.parseOptional(lookup, data);
    }

    public static Tag writeStored(ItemStack stack, HolderLookup.Provider registries) {
        return stack.save(registries);
    }
}
