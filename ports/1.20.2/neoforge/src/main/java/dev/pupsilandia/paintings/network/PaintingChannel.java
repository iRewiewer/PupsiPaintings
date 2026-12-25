package dev.pupsilandia.paintings.network;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.NetworkRegistry;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.PlayNetworkDirection;
import net.neoforged.neoforge.network.simple.SimpleChannel;

public final class PaintingChannel {
    private final SimpleChannel channel;

    public PaintingChannel(ResourceLocation id, String version) {
        channel = NetworkRegistry.newSimpleChannel(id, () -> version, version::equals, version::equals);
    }

    public <T> void serverbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, BiConsumer<ServerPlayer, T> receive) {
        channel.messageBuilder(type, id, PlayNetworkDirection.PLAY_TO_SERVER)
                .encoder(write::accept).decoder(read::apply)
                .consumerMainThread((message, context) -> receive.accept(context.getSender(), message))
                .add();
    }

    public <T> void clientbound(Class<T> type, int id, BiConsumer<T, FriendlyByteBuf> write,
                                Function<FriendlyByteBuf, T> read, Consumer<T> receive) {
        channel.messageBuilder(type, id, PlayNetworkDirection.PLAY_TO_CLIENT)
                .encoder(write::accept).decoder(read::apply)
                .consumerMainThread((message, context) -> receive.accept(message))
                .add();
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public void sendToServer(Object message) {
        channel.sendToServer(message);
    }

    public boolean canSendToServer() {
        var listener = Minecraft.getInstance().getConnection();
        return listener != null && channel.isRemotePresent(listener.getConnection());
    }

    public static void registerConnectionEvents(Consumer<ServerPlayer> logout) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                logout.accept(player);
            }
        });
    }
}
