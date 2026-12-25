package dev.pupsilandia.paintings.platform;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;

public final class PaintingGameEvents {
    private PaintingGameEvents() {
    }

    public static void placed(Player player, Entity display) {
        display.level().gameEvent(player, GameEvent.ENTITY_PLACE, display.position());
    }
}
