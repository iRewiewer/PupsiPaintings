package dev.pupsilandia.paintings.network;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

final class FabricPaintingClientNetwork {
    private FabricPaintingClientNetwork() {
    }

    static <T> void register(ResourceLocation id, Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        boolean registered = ClientPlayNetworking.registerGlobalReceiver(id, (client, listener, buf, sender) -> {
            T message = read.apply(buf);
            client.execute(() -> {
                if (client.getConnection() == listener) {
                    receive.accept(message);
                }
            });
        });
        PaintingChannel.requireRegistered(id, registered);
    }

    static void registerLogin() {
        PaintingChannel.requireRegistered(PaintingChannel.LOGIN_CHANNEL, ClientLoginNetworking.registerGlobalReceiver(
                PaintingChannel.LOGIN_CHANNEL, (client, listener, query, listenerAdder) -> CompletableFuture.completedFuture(
                        PacketByteBufs.create().writeUtf(PaintingChannel.protocol(), PaintingChannel.MAX_PROTOCOL_LENGTH))));
    }

    static boolean canSend(ResourceLocation id) {
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(id);
    }

    static void send(ResourceLocation id, Supplier<FriendlyByteBuf> encode) {
        if (!canSend(id)) {
            throw new IllegalStateException("Server does not accept PupsiPaintings packet " + id);
        }
        ClientPlayNetworking.send(id, encode.get());
    }
}
