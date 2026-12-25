package dev.pupsilandia.paintings.easel;

import net.minecraft.sounds.SoundEvents;

final class EaselSounds {
    private EaselSounds() {
    }

    static void playPlace(EaselEntity easel) {
        easel.playSound(SoundEvents.WOOD_PLACE, 1.0F, 1.0F);
    }

    static void playBreak(EaselEntity easel) {
        easel.playSound(SoundEvents.WOOD_BREAK, 1.0F, 1.0F);
    }
}
