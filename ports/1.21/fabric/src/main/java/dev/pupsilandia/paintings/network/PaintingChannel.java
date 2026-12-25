package dev.pupsilandia.paintings.network;

import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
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
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.util.Unit;

public final class PaintingChannel {
    private static final int MAX_SERVERBOUND_BYTES = 32 * 1024 - 1;
    private static final int MAX_CLIENTBOUND_BYTES = 1024 * 1024;
    private static final int MAX_PROTOCOL_LENGTH = 256;
    private static final int MAX_PROTOCOL_UTF8_BYTES = MAX_PROTOCOL_LENGTH * 3;
    static final WirePacket<Unit> PROTOCOL_QUERY = new WirePacket<>(
            new CustomPacketPayload.Type<>(PupsiPaintings.id("protocol_query")),
            Unit.class, 0, (message, buffer) -> { }, buffer -> Unit.INSTANCE);
    static final WirePacket<String> PROTOCOL_REPLY = new WirePacket<>(
            new CustomPacketPayload.Type<>(PupsiPaintings.id("protocol_reply")),
            String.class, VarInt.getByteSize(MAX_PROTOCOL_UTF8_BYTES) + MAX_PROTOCOL_UTF8_BYTES,
            (version, buffer) -> buffer.writeUtf(version, MAX_PROTOCOL_LENGTH),
            buffer -> buffer.readUtf(MAX_PROTOCOL_LENGTH));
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
        WirePacket<T> packet = new WirePacket<>(packetType(id), type, MAX_SERVERBOUND_BYTES, write, read);
        requireRegistered(packet.type(), serverbound.putIfAbsent(type, packet) == null);
        PayloadTypeRegistry.playC2S().register(packet.type(), packet);
        requireRegistered(packet.type(), ServerPlayNetworking.registerGlobalReceiver(packet.type(), (payload, context) -> {
            // Fabric dispatches play receivers on the game thread.
            ServerPlayer player = context.player();
            if (!player.hasDisconnected() && player.connection.isAcceptingMessages()
                    && player.serverLevel().getServer().getPlayerList().getPlayer(player.getUUID()) == player) {
                receive.accept(player, payload.message());
            }
        }));
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        WirePacket<T> packet = new WirePacket<>(packetType(id), type, MAX_CLIENTBOUND_BYTES, write, read);
        requireRegistered(packet.type(), clientbound.putIfAbsent(type, new ClientPacket<>(packet, receive)) == null);
        PayloadTypeRegistry.playS2C().register(packet.type(), packet);
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        WirePacket<?> packet = clientbound.get(message.getClass()).packet();
        if (!player.hasDisconnected() && ServerPlayNetworking.canSend(player, packet.type())) {
            ServerPlayNetworking.send(player, packet.wrap(message));
        }
    }

    public void sendToServer(Object message) {
        WirePacket<?> packet = serverbound.get(message.getClass());
        FabricPaintingClientNetwork.send(packet.wrap(message));
    }

    public boolean canSendToServer() {
        return serverbound.values().stream().allMatch(packet -> FabricPaintingClientNetwork.canSend(packet.type()));
    }

    public static void registerClientReceivers() {
        for (PaintingChannel channel : CHANNELS) {
            channel.clientbound.values().forEach(ClientPacket::register);
        }
        FabricPaintingClientNetwork.registerConfiguration();
    }

    public static void registerConnectionEvents(Consumer<ServerPlayer> logout) {
        PayloadTypeRegistry.configurationS2C().register(PROTOCOL_QUERY.type(), PROTOCOL_QUERY);
        PayloadTypeRegistry.configurationC2S().register(PROTOCOL_REPLY.type(), PROTOCOL_REPLY);

        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> server.execute(() -> logout.accept(listener.player)));
        ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) ->
                ((FabricServerConfigurationNetworkHandler) listener).addTask(new ValidateProtocol(listener)));
        ServerConfigurationConnectionEvents.DISCONNECT.register((listener, server) -> PENDING_CHECKS.remove(listener));
        requireRegistered(PROTOCOL_REPLY.type(), ServerConfigurationNetworking.registerGlobalReceiver(PROTOCOL_REPLY.type(),
                (reply, context) -> {
                    ServerConfigurationPacketListenerImpl listener = context.networkHandler();
                    // Configuration receivers run on the network event loop.
                    ServerConfigurationNetworking.getServer(listener).execute(() -> validateReply(listener, reply.message()));
                }));
    }

    private static void validateReply(ServerConfigurationPacketListenerImpl listener, String reply) {
        if (!listener.isAcceptingMessages()) {
            return;
        }
        if (!PENDING_CHECKS.remove(listener) || !protocol().equals(reply)) {
            rejectProtocol(listener);
            return;
        }
        ((FabricServerConfigurationNetworkHandler) listener).completeTask(ValidateProtocol.TYPE);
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
            if (!ServerConfigurationNetworking.canSend(listener, PROTOCOL_QUERY.type())) {
                rejectProtocol(listener);
                return;
            }
            PENDING_CHECKS.add(listener);
            send.accept(ServerConfigurationNetworking.createS2CPacket(PROTOCOL_QUERY.wrap(Unit.INSTANCE)));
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

    static void requireRegistered(CustomPacketPayload.Type<?> type, boolean registered) {
        if (!registered) {
            throw new IllegalStateException("Duplicate PupsiPaintings packet channel " + type.id());
        }
    }

    private <T> CustomPacketPayload.Type<WirePayload<T>> packetType(int id) {
        return new CustomPacketPayload.Type<>(
                PaintingIdentifiers.id(name.getNamespace(), name.getPath() + "/v" + version + "/" + id));
    }

    record WirePacket<T>(CustomPacketPayload.Type<WirePayload<T>> type, Class<T> messageType, int maxBytes,
                         BiConsumer<T, FriendlyByteBuf> writer, Function<FriendlyByteBuf, T> reader)
            implements StreamCodec<FriendlyByteBuf, WirePayload<T>> {
        @Override
        public WirePayload<T> decode(FriendlyByteBuf buffer) {
            if (buffer.readableBytes() > maxBytes) {
                throw new DecoderException("PupsiPaintings payload exceeds its byte limit: " + type.id());
            }
            T message = reader.apply(buffer);
            if (buffer.isReadable()) {
                throw new DecoderException("Trailing bytes in PupsiPaintings payload: " + type.id());
            }
            return new WirePayload<>(type, message);
        }

        @Override
        public void encode(FriendlyByteBuf buffer, WirePayload<T> payload) {
            int start = buffer.writerIndex();
            writer.accept(payload.message(), buffer);
            if (buffer.writerIndex() - start > maxBytes) {
                throw new EncoderException("PupsiPaintings payload exceeds its byte limit: " + type.id());
            }
        }

        WirePayload<T> wrap(Object message) {
            return new WirePayload<>(type, messageType.cast(message));
        }
    }

    record WirePayload<T>(CustomPacketPayload.Type<WirePayload<T>> type, T message) implements CustomPacketPayload { }

    private record ClientPacket<T>(WirePacket<T> packet, Consumer<T> receive) {
        private void register() {
            FabricPaintingClientNetwork.register(packet.type(), receive);
        }
    }
}
