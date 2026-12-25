package dev.pupsilandia.paintings.platform;

import net.minecraft.network.syncher.EntityDataAccessor;

public interface PaintingEntityData {
    <T> void define(EntityDataAccessor<T> key, T initialValue);
}
