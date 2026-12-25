package dev.pupsilandia.paintings.network;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.networking.v1.FabricServerConfigurationNetworkHandler;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

public final class PaintingChannel {
    static final ResourceLocation PROTOCOL_QUERY = new ResourceLocation(PupsiPaintings.ID, "protocol_query");
    static final ResourceLocation PROTOCOL_REPLY = new ResourceLocation(PupsiPaintings.ID, "protocol_reply");
    static final int MAX_PROTOCOL_LENGTH = 256;
    private static final List<PaintingChannel> CHANNELS = new ArrayList<>();
    private static final Set<ServerConfigurationPacketListenerImpl> PENDING_CHECKS = ConcurrentHashMap.newKeySet();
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
        FabricPaintingClientNetwork.registerConfiguration();
    }

    public static void registerConnectionEvents(Consumer<ServerPlayer> logout) {
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> server.execute(() -> logout.accept(listener.player)));
        ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) ->
                ((FabricServerConfigurationNetworkHandler) listener).addTask(new ValidateProtocol(listener)));
        ServerConfigurationConnectionEvents.DISCONNECT.register((listener, server) -> PENDING_CHECKS.remove(listener));
        requireRegistered(PROTOCOL_REPLY, ServerConfigurationNetworking.registerGlobalReceiver(PROTOCOL_REPLY,
                (server, listener, buf, sender) -> {
                    boolean compatible = protocol().equals(buf.readUtf(MAX_PROTOCOL_LENGTH)) && !buf.isReadable();
                    server.execute(() -> {
                        if (!listener.isAcceptingMessages()) {
                            return;
                        }
                        if (!PENDING_CHECKS.remove(listener) || !compatible) {
                            rejectProtocol(listener);
                            return;
                        }
                        ((FabricServerConfigurationNetworkHandler) listener).completeTask(ValidateProtocol.TYPE);
                    });
                }));
    }

    private static void rejectProtocol(ServerConfigurationPacketListenerImpl listener) {
        listener.disconnect(Component.translatableWithFallback("message.pupsipaintings.incompatible_network",
                "This server requires a compatible PupsiPaintings installation."));
    }

    private record ValidateProtocol(ServerConfigurationPacketListenerImpl listener) implements ConfigurationTask {
        private static final Type TYPE = new Type(PupsiPaintings.ID + ":network_protocol");

        @Override
        public void start(Consumer<Packet<?>> send) {
            // The configuration stage stays open until a matching response completes this task.
            if (!ServerConfigurationNetworking.canSend(listener, PROTOCOL_QUERY)) {
                rejectProtocol(listener);
                return;
            }
            PENDING_CHECKS.add(listener);
            send.accept(ServerConfigurationNetworking.createS2CPacket(PROTOCOL_QUERY, PacketByteBufs.empty()));
        }

        @Override
        public Type type() {
            return TYPE;
        }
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
