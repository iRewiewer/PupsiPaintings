package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.PupsiPaintings;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

final class EaselNetwork {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(PupsiPaintings.ID, "easel"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private EaselNetwork() {
    }

    static void register() {
        CHANNEL.messageBuilder(Open.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Open::write).decoder(Open::read)
                .consumerMainThread((message, context) -> Client.open(message))
                .add();
        CHANNEL.messageBuilder(Apply.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Apply::write).decoder(Apply::read)
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null) {
                        TiltStatus status = applyTilt(player, message);
                        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Result(message.requestId, status));
                    }
                })
                .add();
        CHANNEL.messageBuilder(Result.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Result::write).decoder(Result::read)
                .consumerMainThread((message, context) -> Client.finish(message))
                .add();
    }

    static void open(ServerPlayer player, EaselEntity easel) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Open(easel.getId(), easel.getUUID(), easel.tilt()));
    }

    static void sendTilt(int entityId, UUID uuid, int previousTilt, int tilt, UUID requestId) {
        CHANNEL.sendToServer(new Apply(entityId, uuid, previousTilt, tilt, requestId));
    }

    private static TiltStatus applyTilt(ServerPlayer player, Apply request) {
        if (!(player.serverLevel().getEntity(request.entityId) instanceof EaselEntity easel)
                || !easel.getUUID().equals(request.uuid) || !easel.canEdit(player) || easel.tilt() != request.previousTilt) {
            return TiltStatus.EXPIRED;
        }
        return easel.applyTilt(request.tilt) ? TiltStatus.SAVED : TiltStatus.BLOCKED;
    }

    private static final class Client {
        private static void open(Open message) {
            Minecraft client = Minecraft.getInstance();
            if (client.level != null && client.screen == null
                    && client.level.getEntity(message.entityId) instanceof EaselEntity easel
                    && easel.getUUID().equals(message.uuid)) {
                client.setScreen(new EaselSettingsScreen(easel, message.tilt));
            }
        }

        private static void finish(Result message) {
            if (Minecraft.getInstance().screen instanceof EaselSettingsScreen screen) {
                screen.finishApply(message.requestId, message.status);
            }
        }
    }

    private record Open(int entityId, UUID uuid, int tilt) {
        private static Open read(FriendlyByteBuf buffer) {
            return new Open(buffer.readVarInt(), buffer.readUUID(), buffer.readUnsignedByte());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeUUID(uuid);
            buffer.writeByte(tilt);
        }
    }

    private record Apply(int entityId, UUID uuid, int previousTilt, int tilt, UUID requestId) {
        private static Apply read(FriendlyByteBuf buffer) {
            return new Apply(buffer.readVarInt(), buffer.readUUID(), buffer.readUnsignedByte(), buffer.readUnsignedByte(), buffer.readUUID());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeUUID(uuid);
            buffer.writeByte(previousTilt);
            buffer.writeByte(tilt);
            buffer.writeUUID(requestId);
        }
    }

    enum TiltStatus {
        SAVED, BLOCKED, EXPIRED
    }

    private record Result(UUID requestId, TiltStatus status) {
        private static Result read(FriendlyByteBuf buffer) {
            return new Result(buffer.readUUID(), buffer.readEnum(TiltStatus.class));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(requestId);
            buffer.writeEnum(status);
        }
    }
}
