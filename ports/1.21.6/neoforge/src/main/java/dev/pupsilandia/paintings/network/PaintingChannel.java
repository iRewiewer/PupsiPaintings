package dev.pupsilandia.paintings.network;

import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PaintingChannel {
    private static final int MAX_SERVERBOUND_BYTES = 32 * 1024 - 1;
    private static final int MAX_CLIENTBOUND_BYTES = 1024 * 1024;
    private static final List<PaintingChannel> CHANNELS = new ArrayList<>();

    private final ResourceLocation id;
    private final String version;
    private final Map<Class<?>, PacketType<?>> packets = new LinkedHashMap<>();
    private final List<Consumer<PayloadRegistrar>> registrations = new ArrayList<>();
    private ResourceLocation serverboundProbe;

    public PaintingChannel(ResourceLocation id, String version) {
        this.id = id;
        this.version = version;
        CHANNELS.add(this);
    }

    public <T> void serverbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                 Function<FriendlyByteBuf, T> read, BiConsumer<ServerPlayer, T> receive) {
        var packet = new PacketType<>(packetType(id), type, PacketFlow.SERVERBOUND, write, read);
        add(packet, registrar -> registrar.playToServer(packet.type(), packet, (payload, context) -> {
            // The registrar dispatches handlers on the game thread by default.
            if (context.player() instanceof ServerPlayer player) {
                receive.accept(player, payload.message());
            }
        }));
        if (serverboundProbe == null) {
            serverboundProbe = packet.type().id();
        }
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                 Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        var packet = new PacketType<>(packetType(id), type, PacketFlow.CLIENTBOUND, write, read);
        add(packet, registrar -> registrar.playToClient(packet.type(), packet,
                (payload, context) -> receive.accept(payload.message())));
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        PacketDistributor.sendToPlayer(player, outgoing(message, PacketFlow.CLIENTBOUND));
    }

    public void sendToServer(Object message) {
        var payload = outgoing(message, PacketFlow.SERVERBOUND);
        var listener = Minecraft.getInstance().getConnection();
        if (registeredWithServer(listener, payload.type().id())) {
            listener.send(payload);
        }
    }

    public boolean canSendToServer() {
        return serverboundProbe != null
                && registeredWithServer(Minecraft.getInstance().getConnection(), serverboundProbe);
    }

    private static boolean registeredWithServer(ClientPacketListener listener, ResourceLocation payloadId) {
        return listener != null && NetworkRegistry.hasChannel(listener.getConnection(), ConnectionProtocol.PLAY, payloadId);
    }

    public static void registerPayloadHandlers(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            for (var channel : CHANNELS) {
                var registrar = event.registrar(channel.version);
                channel.registrations.forEach(registration -> registration.accept(registrar));
            }
        });
    }

    public static void registerConnectionEvents(Consumer<ServerPlayer> logout) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                logout.accept(player);
            }
        });
    }

    private void add(PacketType<?> packet, Consumer<PayloadRegistrar> registration) {
        if (packets.containsKey(packet.messageType())
                || packets.values().stream().anyMatch(existing -> existing.type().id().equals(packet.type().id()))) {
            throw new IllegalStateException("Duplicate PupsiPaintings packet registration: " + packet.type().id());
        }
        packets.put(packet.messageType(), packet);
        registrations.add(registration);
    }

    private <T> CustomPacketPayload.Type<WirePayload<T>> packetType(int suffix) {
        return new CustomPacketPayload.Type<>(PaintingIdentifiers.id(id.getNamespace(), id.getPath() + "/" + suffix));
    }

    private WirePayload<?> outgoing(Object message, PacketFlow flow) {
        var packet = packets.get(message.getClass());
        if (packet == null || packet.flow() != flow) {
            throw new IllegalArgumentException("Unregistered PupsiPaintings " + flow + " message: " + message.getClass());
        }
        return packet.wrap(message);
    }

    private record PacketType<T>(CustomPacketPayload.Type<WirePayload<T>> type, Class<T> messageType, PacketFlow flow,
                                 BiConsumer<T, FriendlyByteBuf> writer, Function<FriendlyByteBuf, T> reader)
            implements StreamCodec<FriendlyByteBuf, WirePayload<T>> {
        @Override
        public WirePayload<T> decode(FriendlyByteBuf buffer) {
            if (buffer.readableBytes() > maxBytes()) {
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
            if (buffer.writerIndex() - start > maxBytes()) {
                throw new EncoderException("PupsiPaintings payload exceeds its byte limit: " + type.id());
            }
        }

        WirePayload<T> wrap(Object message) {
            return new WirePayload<>(type, messageType.cast(message));
        }

        int maxBytes() {
            return flow == PacketFlow.SERVERBOUND ? MAX_SERVERBOUND_BYTES : MAX_CLIENTBOUND_BYTES;
        }
    }

    private record WirePayload<T>(CustomPacketPayload.Type<WirePayload<T>> type, T message)
            implements CustomPacketPayload {
    }
}
