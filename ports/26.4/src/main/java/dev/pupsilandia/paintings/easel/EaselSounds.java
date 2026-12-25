package dev.pupsilandia.paintings.easel;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSet;

final class EaselSounds {
    private EaselSounds() {
    }

    static void playPlace(EaselEntity easel) {
        woodSounds(easel).placeSound().ifPresent(sound -> easel.playSound(sound, 1.0F, 1.0F));
    }

    static void playBreak(EaselEntity easel) {
        woodSounds(easel).breakSound().ifPresent(sound -> easel.playSound(sound, 1.0F, 1.0F));
    }

    private static BlockSoundSet woodSounds(EaselEntity easel) {
        return Blocks.SPRUCE_PLANKS.defaultBlockState().getSounds(easel.level());
    }
}
