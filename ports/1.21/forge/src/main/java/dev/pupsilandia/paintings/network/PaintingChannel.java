package dev.pupsilandia.paintings.network;

import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class PaintingChannel {
    // Leave room for SimpleChannel's VarInt message identifier inside the custom payload.
    private static final int MAX_SERVERBOUND_BYTES = 32 * 1024 - 6;
    private static final int MAX_CLIENTBOUND_BYTES = 1024 * 1024 - 5;

    private final SimpleChannel channel;

    public PaintingChannel(ResourceLocation id, String version) {
        channel = ChannelBuilder.named(id).networkProtocolVersion(Integer.parseInt(version)).simpleChannel();
    }

    public <T> void serverbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, BiConsumer<ServerPlayer, T> receive) {
        channel.messageBuilder(type, id, NetworkDirection.PLAY_TO_SERVER)
                .codec(boundedCodec(write, read, MAX_SERVERBOUND_BYTES))
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        receive.accept(player, message);
                    }
                })
                .add();
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        channel.messageBuilder(type, id, NetworkDirection.PLAY_TO_CLIENT)
                .codec(boundedCodec(write, read, MAX_CLIENTBOUND_BYTES))
                .consumerMainThread((message, context) -> receive.accept(message))
                .add();
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        channel.send(message, PacketDistributor.PLAYER.with(player));
    }

    public void sendToServer(Object message) {
        if (canSendToServer()) {
            channel.send(message, PacketDistributor.SERVER.noArg());
        }
    }

    public boolean canSendToServer() {
        var listener = Minecraft.getInstance().getConnection();
        return listener != null && channel.isRemotePresent(listener.getConnection());
    }

    public static void registerConnectionEvents(Consumer<ServerPlayer> logout) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                logout.accept(player);
            }
        });
    }

    private static <B extends FriendlyByteBuf, T> StreamCodec<B, T> boundedCodec(BiConsumer<T, FriendlyByteBuf> write,
                                                                                Function<FriendlyByteBuf, T> read,
                                                                                int maxBytes) {
        return new StreamCodec<>() {
            @Override
            public T decode(B buffer) {
                if (buffer.readableBytes() > maxBytes) {
                    throw new DecoderException("PupsiPaintings payload exceeds its byte limit");
                }
                T message = read.apply(buffer);
                if (buffer.isReadable()) {
                    throw new DecoderException("Trailing bytes in PupsiPaintings payload");
                }
                return message;
            }

            @Override
            public void encode(B buffer, T message) {
                int start = buffer.writerIndex();
                write.accept(message, buffer);
                if (buffer.writerIndex() - start > maxBytes) {
                    throw new EncoderException("PupsiPaintings payload exceeds its byte limit");
                }
            }
        };
    }
}
