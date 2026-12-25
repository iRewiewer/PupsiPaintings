package dev.pupsilandia.paintings.network;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class PaintingChannel {
    private final SimpleChannel channel;

    public PaintingChannel(ResourceLocation id, String version) {
        channel = ChannelBuilder.named(id).networkProtocolVersion(Integer.parseInt(version)).simpleChannel();
    }

    public <T> void serverbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, BiConsumer<ServerPlayer, T> receive) {
        channel.messageBuilder(type, id, NetworkDirection.PLAY_TO_SERVER)
                .encoder(write).decoder(read)
                .consumerMainThread((message, context) -> receive.accept(context.getSender(), message))
                .add();
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        channel.messageBuilder(type, id, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(write).decoder(read)
                .consumerMainThread((message, context) -> receive.accept(message))
                .add();
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        channel.send(message, PacketDistributor.PLAYER.with(player));
    }

    public void sendToServer(Object message) {
        channel.send(message, PacketDistributor.SERVER.noArg());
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
}
