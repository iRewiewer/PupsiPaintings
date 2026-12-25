package dev.pupsilandia.paintings.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

public abstract class PaintingSavedData extends SavedData {
    protected abstract CompoundTag writePaintingData(CompoundTag data);
}
