package dev.pupsilandia.paintings.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

public final class PaintingPacketComponents {
    public static final String PROTOCOL_VERSION = "18";

    private PaintingPacketComponents() {
    }

    public static Component read(FriendlyByteBuf buffer) {
        return buffer.readComponent();
    }

    public static void write(FriendlyByteBuf buffer, Component component) {
        buffer.writeComponent(component);
    }
}
