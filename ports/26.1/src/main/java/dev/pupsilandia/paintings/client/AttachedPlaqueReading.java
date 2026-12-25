package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

public final class AttachedPlaqueReading {
    private static final double MAX_PIN_DISTANCE_SQUARED = 50 * 50;
    @Nullable
    private static CustomPainting pinned;
    @Nullable
    private static CustomPainting dismissed;
    private static HeldUse heldUse = HeldUse.READY;

    private AttachedPlaqueReading() {
    }

    public static boolean consumeUse(Minecraft client) {
        if (PaintingScreens.current(client) != null || client.level == null || client.player == null) {
            return false;
        }

        // Vanilla repeats Use while the key is held. Keep the first action for the whole press.
        boolean held = client.options.keyUse.isDown();
        if (!held) {
            heldUse = HeldUse.READY;
        }
        if (heldUse == HeldUse.READY) {
            CustomPainting target = AttachedPlaqueRenderer.lookedAt(client, null);
            if (target == null) {
                heldUse = HeldUse.PASSTHROUGH;
            } else {
                toggle(target);
                heldUse = HeldUse.CONSUMED;
            }
        }
        boolean consumed = heldUse == HeldUse.CONSUMED;
        if (!held) {
            heldUse = HeldUse.READY;
        }
        return consumed;
    }

    static void tick(Minecraft client) {
        if (!client.options.keyUse.isDown()) {
            heldUse = HeldUse.READY;
        }
        if (client.level == null || client.player == null) {
            pinned = null;
            dismissed = null;
            heldUse = HeldUse.READY;
            return;
        }
        if (pinned != null) {
            var bounds = AttachedPlaqueRenderer.bounds(pinned);
            if (!available(client.level, pinned) || bounds == null
                    || client.player.position().distanceToSqr(bounds.getCenter()) > MAX_PIN_DISTANCE_SQUARED) {
                pinned = null;
            }
        }
        if (dismissed != null && (!available(client.level, dismissed) || !dismissed.plaque().enabled()
                || (PlaqueReaderRenderer.canRenderWithScreen(PaintingScreens.current(client))
                        && AttachedPlaqueRenderer.lookedAt(client, dismissed) != dismissed))) {
            dismissed = null;
        }
    }

    private static boolean available(ClientLevel level, CustomPainting painting) {
        return painting.isAlive() && painting.level() == level && level.getEntity(painting.getId()) == painting;
    }

    private static void toggle(CustomPainting painting) {
        if (isPinned(painting)) {
            pinned = null;
            // Close immediately even though the same click still aims at the plaque.
            dismissed = painting;
        } else {
            pinned = painting;
            dismissed = null;
        }
    }

    static boolean isPinned(CustomPainting painting) {
        return pinned == painting;
    }

    static boolean showCard(Minecraft client, CustomPainting painting) {
        return PlaqueReaderRenderer.canRenderWithScreen(PaintingScreens.current(client)) && (isPinned(painting) || (dismissed != painting
                && AttachedPlaqueRenderer.lookedAt(client, painting) == painting));
    }

    private enum HeldUse {
        READY, PASSTHROUGH, CONSUMED
    }
}
