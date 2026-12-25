package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PupsiPaintings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PaintKey {
    private static final KeyMapping OPEN = new KeyMapping(
            "key.pupsipaintings.open", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, "key.categories.pupsipaintings");

    private PaintKey() {
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    @Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT)
    public static final class Input {
        private Input() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            while (OPEN.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null && !minecraft.player.isSpectator()) {
                    minecraft.setScreen(new PaintScreen(InteractionHand.MAIN_HAND));
                }
            }
        }
    }
}
