package dev.pupsilandia.paintings.easel;

import dev.pupsilandia.paintings.client.PaintingScreens;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.network.PaintingChannel;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.server.level.ServerPlayer;

final class EaselNetwork {
    private static final String VERSION = "2";
    private static final PaintingChannel CHANNEL = new PaintingChannel(PaintingIdentifiers.id(PupsiPaintings.ID, "easel"), VERSION);

    private EaselNetwork() {
    }

    static void register() {
        CHANNEL.clientbound(Open.class, 0, Open::write, Open::read, message -> Client.open(message));
        CHANNEL.serverbound(Apply.class, 1, Apply::write, Apply::read, (player, message) -> {
            if (player != null) {
                TiltStatus status = applyTilt(player, message);
                CHANNEL.sendToPlayer(player, new Result(message.requestId, status));
            }
        });
        CHANNEL.clientbound(Result.class, 2, Result::write, Result::read, message -> Client.finish(message));
    }

    static void open(ServerPlayer player, EaselEntity easel) {
        CHANNEL.sendToPlayer(player, new Open(easel.getId(), easel.getUUID(), easel.tilt()));
    }

    static void sendTilt(int entityId, UUID uuid, int previousTilt, int tilt, UUID requestId) {
        CHANNEL.sendToServer(new Apply(entityId, uuid, previousTilt, tilt, requestId));
    }

    private static TiltStatus applyTilt(ServerPlayer player, Apply request) {
        if (!(player.level().getEntity(request.entityId) instanceof EaselEntity easel)
                || !easel.getUUID().equals(request.uuid) || !easel.canEdit(player) || easel.tilt() != request.previousTilt) {
            return TiltStatus.EXPIRED;
        }
        return easel.applyTilt(request.tilt) ? TiltStatus.SAVED : TiltStatus.BLOCKED;
    }

    private static final class Client {
        private static void open(Open message) {
            Minecraft client = Minecraft.getInstance();
            if (client.level != null && PaintingScreens.current(client) == null
                    && client.level.getEntity(message.entityId) instanceof EaselEntity easel
                    && easel.getUUID().equals(message.uuid)) {
                PaintingScreens.open(client, new EaselSettingsScreen(easel, message.tilt));
            }
        }

        private static void finish(Result message) {
            if (PaintingScreens.current(Minecraft.getInstance()) instanceof EaselSettingsScreen screen) {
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
