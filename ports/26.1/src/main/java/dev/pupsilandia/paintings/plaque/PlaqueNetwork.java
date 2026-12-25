package dev.pupsilandia.paintings.plaque;

import dev.pupsilandia.paintings.client.PaintingScreens;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.network.PaintingChannel;
import dev.pupsilandia.paintings.platform.PaintingReach;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class PlaqueNetwork {
    private static final String VERSION = "1";
    private static final PaintingChannel CHANNEL = new PaintingChannel(PaintingIdentifiers.id(PupsiPaintings.ID, "plaque"), VERSION);

    private PlaqueNetwork() {
    }

    static void register() {
        CHANNEL.clientbound(Opened.class, 0, Opened::write, Opened::read, opened -> Client.open(opened));
        CHANNEL.serverbound(Update.class, 1, Update::write, Update::read, PlaqueNetwork::receiveUpdate);
        CHANNEL.clientbound(Result.class, 2, Result::write, Result::read, result -> Client.result(result));
    }

    static void open(ServerPlayer player, MuseumPlaque plaque, @Nullable CustomPainting painting, boolean editing) {
        boolean hasPainting = painting != null;
        Opened opened = new Opened(plaque.getBlockPos(), editing ? plaque.revision() : null,
                plaque.getBlockState().getValue(MuseumPlaqueBlock.STYLE), hasPainting,
                hasPainting ? painting.title() : "", hasPainting ? painting.author() : "", plaque.description());
        CHANNEL.sendToPlayer(player, opened);
    }

    static UUID submit(Opened opened, String draft, int style) {
        UUID revision = opened.revision();
        if (revision == null) {
            throw new IllegalStateException("A read-only plaque cannot be edited");
        }
        UUID request = UUID.randomUUID();
        CHANNEL.sendToServer(new Update(opened.pos(), revision, request, style, MuseumPlaque.cleanDescription(draft)));
        return request;
    }

    private static void receiveUpdate(@Nullable ServerPlayer player, Update update) {
        if (player != null) {
            boolean accepted = apply(player, update.pos(), update.revision(), update.style(), update.description());
            CHANNEL.sendToPlayer(player, new Result(update.request(), accepted));
        }
    }

    static boolean apply(ServerPlayer player, BlockPos pos, UUID revision, int style, String description) {
        ServerLevel level = player.level();
        if (style < MuseumPlaqueBlock.FIRST_STYLE || style > MuseumPlaqueBlock.LAST_STYLE
                || !PaintingReach.canReach(player, pos, 0) || !level.hasChunkAt(pos)
                || !(level.getBlockEntity(pos) instanceof MuseumPlaque plaque)
                || !revision.equals(plaque.revision()) || !MuseumPlaqueBlock.canEdit(player, plaque)) {
            return false;
        }
        plaque.update(description, style);
        return true;
    }

    private static final class Client {
        private static void open(Opened opened) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null && PaintingScreens.current(client) == null) {
                PaintingScreens.open(client, new PlaqueScreen(opened));
            }
        }

        private static void result(Result result) {
            if (PaintingScreens.current(Minecraft.getInstance()) instanceof PlaqueScreen screen) {
                screen.acceptResult(result.request(), result.accepted());
            }
        }
    }

    record Opened(BlockPos pos, @Nullable UUID revision, int style, boolean hasPainting, String title,
                  String author, String description) {
        private static Opened read(FriendlyByteBuf buffer) {
            BlockPos pos = buffer.readBlockPos();
            UUID revision = buffer.readBoolean() ? buffer.readUUID() : null;
            int style = buffer.readUnsignedByte();
            boolean hasPainting = buffer.readBoolean();
            String title = hasPainting ? buffer.readUtf(PaintingItem.MAX_TITLE_LENGTH) : "";
            String author = hasPainting ? buffer.readUtf(16) : "";
            return new Opened(pos, revision, style, hasPainting, title, author,
                    buffer.readUtf(MuseumPlaque.MAX_DESCRIPTION_LENGTH));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(pos);
            buffer.writeBoolean(revision != null);
            if (revision != null) {
                buffer.writeUUID(revision);
            }
            buffer.writeByte(style);
            buffer.writeBoolean(hasPainting);
            if (hasPainting) {
                buffer.writeUtf(title, PaintingItem.MAX_TITLE_LENGTH);
                buffer.writeUtf(author, 16);
            }
            buffer.writeUtf(description, MuseumPlaque.MAX_DESCRIPTION_LENGTH);
        }
    }

    private record Update(BlockPos pos, UUID revision, UUID request, int style, String description) {
        private static Update read(FriendlyByteBuf buffer) {
            return new Update(buffer.readBlockPos(), buffer.readUUID(), buffer.readUUID(), buffer.readUnsignedByte(),
                    buffer.readUtf(MuseumPlaque.MAX_DESCRIPTION_LENGTH));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(pos);
            buffer.writeUUID(revision);
            buffer.writeUUID(request);
            buffer.writeByte(style);
            buffer.writeUtf(description, MuseumPlaque.MAX_DESCRIPTION_LENGTH);
        }
    }

    private record Result(UUID request, boolean accepted) {
        private static Result read(FriendlyByteBuf buffer) {
            return new Result(buffer.readUUID(), buffer.readBoolean());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(request);
            buffer.writeBoolean(accepted);
        }
    }
}
