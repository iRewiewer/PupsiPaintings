package dev.pupsilandia.paintings.network;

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
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlerEvent;
import net.neoforged.neoforge.network.registration.IPayloadRegistrar;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

public final class PaintingChannel {
    private static final int MAX_SERVERBOUND_BYTES = 32 * 1024 - 1;
    private static final int MAX_CLIENTBOUND_BYTES = 1024 * 1024;
    private static final List<PaintingChannel> CHANNELS = new ArrayList<>();

    private final ResourceLocation id;
    private final String version;
    private final Map<Class<?>, PacketType<?>> packets = new LinkedHashMap<>();
    private final List<Consumer<IPayloadRegistrar>> registrations = new ArrayList<>();
    private ResourceLocation serverboundProbe;

    public PaintingChannel(ResourceLocation id, String version) {
        this.id = id;
        this.version = version;
        CHANNELS.add(this);
    }

    public <T> void serverbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                 Function<FriendlyByteBuf, T> read, BiConsumer<ServerPlayer, T> receive) {
        var packet = new PacketType<>(packetId(id), type, PacketFlow.SERVERBOUND, write, read);
        add(packet, registrar -> registrar.play(packet.id(), packet::decode, handlers -> {
            handlers.server((payload, context) -> context.workHandler().execute(() -> {
                if (context.player().orElse(null) instanceof ServerPlayer player) {
                    receive.accept(player, payload.message());
                }
            }));
        }));
        if (serverboundProbe == null) {
            serverboundProbe = packet.id();
        }
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                 Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        var packet = new PacketType<>(packetId(id), type, PacketFlow.CLIENTBOUND, write, read);
        add(packet, registrar -> registrar.play(packet.id(), packet::decode, handlers -> {
            handlers.client((payload, context) -> context.workHandler().execute(() -> receive.accept(payload.message())));
        }));
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        PacketDistributor.PLAYER.with(player).send(outgoing(message, PacketFlow.CLIENTBOUND));
    }

    public void sendToServer(Object message) {
        var payload = outgoing(message, PacketFlow.SERVERBOUND);
        var listener = Minecraft.getInstance().getConnection();
        if (listener != null && NetworkRegistry.getInstance().isConnected(listener, payload.id())) {
            PacketDistributor.SERVER.noArg().send(payload);
        }
    }

    public boolean canSendToServer() {
        var listener = Minecraft.getInstance().getConnection();
        return listener != null && serverboundProbe != null
                && NetworkRegistry.getInstance().isConnected(listener, serverboundProbe);
    }

    public static void registerPayloadHandlers(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlerEvent.class, event -> {
            for (var channel : CHANNELS) {
                var registrar = event.registrar(channel.id.getNamespace()).versioned(channel.version);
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

    private void add(PacketType<?> packet, Consumer<IPayloadRegistrar> registration) {
        if (packets.containsKey(packet.messageType())
                || packets.values().stream().anyMatch(existing -> existing.id().equals(packet.id()))) {
            throw new IllegalStateException("Duplicate PupsiPaintings packet registration: " + packet.id());
        }
        packets.put(packet.messageType(), packet);
        registrations.add(registration);
    }

    private ResourceLocation packetId(int suffix) {
        return new ResourceLocation(id.getNamespace(), id.getPath() + "/" + suffix);
    }

    private WirePayload<?> outgoing(Object message, PacketFlow flow) {
        var packet = packets.get(message.getClass());
        if (packet == null || packet.flow() != flow) {
            throw new IllegalArgumentException("Unregistered PupsiPaintings " + flow + " message: " + message.getClass());
        }
        return packet.wrap(message);
    }

    private record PacketType<T>(ResourceLocation id, Class<T> messageType, PacketFlow flow,
                                 BiConsumer<T, FriendlyByteBuf> writer, Function<FriendlyByteBuf, T> reader) {
        WirePayload<T> decode(FriendlyByteBuf buffer) {
            if (buffer.readableBytes() > maxBytes()) {
                throw new DecoderException("PupsiPaintings payload exceeds its byte limit: " + id);
            }
            T message = reader.apply(buffer);
            if (buffer.isReadable()) {
                throw new DecoderException("Trailing bytes in PupsiPaintings payload: " + id);
            }
            return new WirePayload<>(this, message);
        }

        WirePayload<T> wrap(Object message) {
            return new WirePayload<>(this, messageType.cast(message));
        }

        int maxBytes() {
            return flow == PacketFlow.SERVERBOUND ? MAX_SERVERBOUND_BYTES : MAX_CLIENTBOUND_BYTES;
        }
    }

    private record WirePayload<T>(PacketType<T> type, T message) implements CustomPacketPayload {
        @Override
        public ResourceLocation id() {
            return type.id();
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            int start = buffer.writerIndex();
            type.writer().accept(message, buffer);
            if (buffer.writerIndex() - start > type.maxBytes()) {
                throw new EncoderException("PupsiPaintings payload exceeds its byte limit: " + id());
            }
        }
    }
}
