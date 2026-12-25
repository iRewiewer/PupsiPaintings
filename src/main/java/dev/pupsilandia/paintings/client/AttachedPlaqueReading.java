package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AttachedPlaqueReading {
    private static final double MAX_PIN_DISTANCE_SQUARED = 50 * 50;
    @Nullable
    private static CustomPainting pinned;
    @Nullable
    private static CustomPainting dismissed;
    private static HeldUse heldUse = HeldUse.READY;

    private AttachedPlaqueReading() {
    }

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.screen != null || client.level == null || client.player == null) {
            return;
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
        if (heldUse == HeldUse.CONSUMED) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
        if (!held) {
            heldUse = HeldUse.READY;
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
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
                || (PlaqueReaderRenderer.canRenderWithScreen(client.screen)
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
        return PlaqueReaderRenderer.canRenderWithScreen(client.screen) && (isPinned(painting) || (dismissed != painting
                && AttachedPlaqueRenderer.lookedAt(client, painting) == painting));
    }

    private enum HeldUse {
        READY, PASSTHROUGH, CONSUMED
    }
}
