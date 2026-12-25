package dev.pupsilandia.paintings.network;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;

public final class PaintingChannel {
    static final ResourceLocation LOGIN_CHANNEL = new ResourceLocation(PupsiPaintings.ID, "login");
    static final int MAX_PROTOCOL_LENGTH = 256;
    private static final List<PaintingChannel> CHANNELS = new ArrayList<>();
    private static final Map<ServerLoginPacketListenerImpl, CompletableFuture<Void>> PENDING_LOGINS = new ConcurrentHashMap<>();
    private final ResourceLocation name;
    private final String version;
    private final Map<Class<?>, WirePacket<?>> serverbound = new HashMap<>();
    private final Map<Class<?>, ClientPacket<?>> clientbound = new HashMap<>();

    public PaintingChannel(ResourceLocation name, String version) {
        this.name = name;
        this.version = version;
        CHANNELS.add(this);
    }

    public <T> void serverbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, BiConsumer<ServerPlayer, T> receive) {
        var packet = new WirePacket<>(type, packetId(id), write);
        serverbound.put(type, packet);
        boolean registered = ServerPlayNetworking.registerGlobalReceiver(packet.id, (server, player, listener, buf, response) -> {
            T message = read.apply(buf);
            server.execute(() -> {
                if (!player.hasDisconnected()) {
                    receive.accept(player, message);
                }
            });
        });
        requireRegistered(packet.id, registered);
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        var packet = new WirePacket<>(type, packetId(id), write);
        clientbound.put(type, new ClientPacket<>(packet, read, receive));
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        WirePacket<?> packet = clientbound.get(message.getClass()).packet;
        if (ServerPlayNetworking.canSend(player, packet.id)) {
            ServerPlayNetworking.send(player, packet.id, packet.encode(message));
        }
    }

    public void sendToServer(Object message) {
        WirePacket<?> packet = serverbound.get(message.getClass());
        FabricPaintingClientNetwork.send(packet.id, () -> packet.encode(message));
    }

    public boolean canSendToServer() {
        return serverbound.values().stream().allMatch(packet -> FabricPaintingClientNetwork.canSend(packet.id));
    }

    public static void registerClientReceivers() {
        for (PaintingChannel channel : CHANNELS) {
            channel.clientbound.values().forEach(ClientPacket::register);
        }
        FabricPaintingClientNetwork.registerLogin();
    }

    public static void registerConnectionEvents(Consumer<ServerPlayer> logout) {
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> server.execute(() -> logout.accept(listener.player)));
        ServerLoginConnectionEvents.QUERY_START.register((listener, server, sender, synchronizer) -> {
            // Fabric removes the outstanding query before invoking its network-thread response handler.
            var validation = new CompletableFuture<Void>();
            PENDING_LOGINS.put(listener, validation);
            synchronizer.waitFor(validation);
            sender.sendPacket(LOGIN_CHANNEL, PacketByteBufs.empty());
        });
        ServerLoginConnectionEvents.DISCONNECT.register((listener, server) -> PENDING_LOGINS.remove(listener));
        requireRegistered(LOGIN_CHANNEL, ServerLoginNetworking.registerGlobalReceiver(LOGIN_CHANNEL,
                (server, listener, understood, buf, synchronizer, sender) -> {
                    var validation = PENDING_LOGINS.remove(listener);
                    if (validation == null || !understood || !protocol().equals(buf.readUtf(MAX_PROTOCOL_LENGTH))) {
                        listener.disconnect(Component.translatableWithFallback("message.pupsipaintings.incompatible_network",
                                "This server requires a compatible PupsiPaintings installation."));
                        return;
                    }
                    validation.complete(null);
                }));
    }

    static String protocol() {
        return CHANNELS.stream().map(channel -> channel.name + "=" + channel.version)
                .sorted().collect(Collectors.joining(","));
    }

    static void requireRegistered(ResourceLocation id, boolean registered) {
        if (!registered) {
            throw new IllegalStateException("Duplicate PupsiPaintings packet channel " + id);
        }
    }

    private ResourceLocation packetId(int id) {
        return new ResourceLocation(name.getNamespace(), name.getPath() + "/v" + version + "/" + id);
    }

    private record WirePacket<T>(Class<T> type, ResourceLocation id, BiConsumer<T, FriendlyByteBuf> write) {
        private FriendlyByteBuf encode(Object message) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            write.accept(type.cast(message), buf);
            return buf;
        }
    }

    private record ClientPacket<T>(WirePacket<T> packet, Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        private void register() {
            FabricPaintingClientNetwork.register(packet.id, read, receive);
        }
    }
}
