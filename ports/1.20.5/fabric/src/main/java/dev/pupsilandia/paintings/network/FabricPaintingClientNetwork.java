package dev.pupsilandia.paintings.network;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

final class FabricPaintingClientNetwork {
    private FabricPaintingClientNetwork() {
    }

    static <T> void register(CustomPacketPayload.Type<PaintingChannel.WirePayload<T>> type, Consumer<T> receive) {
        var registered = ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            var listener = context.client().getConnection();
            // The typed context exposes the packet sender, which identifies the originating connection.
            if (listener != null && listener.isAcceptingMessages()
                    && ClientPlayNetworking.getSender() == context.responseSender()) {
                receive.accept(payload.message());
            }
        });
        PaintingChannel.requireRegistered(type, registered);
    }

    static void registerConfiguration() {
        var type = PaintingChannel.PROTOCOL_QUERY.type();
        PaintingChannel.requireRegistered(type, ClientConfigurationNetworking.registerGlobalReceiver(type,
                (query, context) -> context.responseSender().sendPacket(
                        PaintingChannel.PROTOCOL_REPLY.wrap(PaintingChannel.protocol()))));
    }

    static boolean canSend(CustomPacketPayload.Type<?> type) {
        var listener = Minecraft.getInstance().getConnection();
        return listener != null && listener.isAcceptingMessages() && ClientPlayNetworking.canSend(type);
    }

    static void send(CustomPacketPayload payload) {
        if (!canSend(payload.type())) {
            throw new IllegalStateException("Server does not accept PupsiPaintings packet " + payload.type().id());
        }
        ClientPlayNetworking.send(payload);
    }
}
