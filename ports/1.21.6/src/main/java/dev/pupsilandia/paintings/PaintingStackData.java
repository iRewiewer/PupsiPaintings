package dev.pupsilandia.paintings;

import com.mojang.serialization.Dynamic;
import dev.pupsilandia.paintings.platform.PaintingNbt;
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
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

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
        return PaintingNbt.hasType(tag, key, Tag.TAG_COMPOUND) ? PaintingNbt.compound(tag, key) : null;
    }

    static void edit(ItemStack stack, String key, Consumer<CompoundTag> change) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            CompoundTag data = PaintingNbt.compound(tag, key);
            change.accept(data);
            tag.put(key, data);
        });
    }

    static void setDisplayName(ItemStack stack, Component name, boolean hidePaintingVariant) {
        stack.set(DataComponents.CUSTOM_NAME, name);
        if (hidePaintingVariant) {
            TooltipDisplay display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
            stack.set(DataComponents.TOOLTIP_DISPLAY, display.withHidden(DataComponents.PAINTING_VARIANT, true));
        }
    }

    public static boolean hasDisplayName(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_NAME);
    }

    public static ItemStack readStored(CompoundTag data, @Nullable HolderLookup.Provider registries) {
        if (data.isEmpty()) {
            return ItemStack.EMPTY;
        }
        HolderLookup.Provider lookup = registries != null ? registries
                : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        Tag stored = data;
        if (PaintingNbt.hasType(data, "Count", Tag.TAG_BYTE)) {
            // Vanilla does not visit the private Album list or an Easel's private Display tag.
            int currentVersion = SharedConstants.getCurrentVersion().dataVersion().version();
            stored = DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new Dynamic<>(NbtOps.INSTANCE, data), LEGACY_ITEM_DATA_VERSION, currentVersion).getValue();
        }
        return ItemStack.CODEC.parse(lookup.createSerializationContext(NbtOps.INSTANCE), stored)
                .result().orElse(ItemStack.EMPTY);
    }

    public static CompoundTag writeStored(ItemStack stack, HolderLookup.Provider registries) {
        return (CompoundTag) ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
                .getOrThrow();
    }
}
