package dev.pupsilandia.paintings.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class PaintingPacketComponents {
    public static final String PROTOCOL_VERSION = "19";
    private static final StreamCodec<ByteBuf, Component> CODEC =
            ByteBufCodecs.fromCodec(ComponentSerialization.CODEC, NbtAccounter::defaultQuota);

    private PaintingPacketComponents() {
    }

    public static Component read(FriendlyByteBuf buffer) {
        return CODEC.decode(buffer);
    }

    public static void write(FriendlyByteBuf buffer, Component component) {
        CODEC.encode(buffer, component);
    }
}
