package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import io.netty.handler.codec.DecoderException;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;

public record PaintingPlaque(int style, String description, TextPosition textPosition) {
    public static final int MAX_STYLE = 10;
    public static final int MAX_DESCRIPTION_LENGTH = 180;
    public static final PaintingPlaque NONE = new PaintingPlaque(0, "");
    private static final String TAG = "Plaque";
    private static final String TEXT_POSITION_TAG = "TextPosition";
    private static final int MAX_LINE_BREAKS = 3;

    public PaintingPlaque(int style, String description) {
        this(style, description, TextPosition.ABOVE);
    }

    public PaintingPlaque {
        if (style < 1 || style > MAX_STYLE) {
            style = 0;
            description = "";
            textPosition = TextPosition.ABOVE;
        } else {
            description = cleanDescription(description);
            Objects.requireNonNull(textPosition);
        }
    }

    public boolean enabled() {
        return style != 0;
    }

    public static PaintingPlaque read(CompoundTag parent) {
        if (!PaintingNbt.hasType(parent, TAG, Tag.TAG_COMPOUND)) {
            return NONE;
        }
        CompoundTag plaque = PaintingNbt.compound(parent, TAG);
        return new PaintingPlaque(PaintingNbt.intValue(plaque, "Style"), PaintingNbt.text(plaque, "Description"),
                TextPosition.byKey(PaintingNbt.text(plaque, TEXT_POSITION_TAG)));
    }

    public void write(CompoundTag parent) {
        if (!enabled()) {
            parent.remove(TAG);
            return;
        }
        CompoundTag plaque = new CompoundTag();
        plaque.putByte("Style", (byte) style);
        if (!description.isEmpty()) {
            plaque.putString("Description", description);
        }
        if (textPosition != TextPosition.ABOVE) {
            plaque.putString(TEXT_POSITION_TAG, textPosition.key());
        }
        parent.put(TAG, plaque);
    }

    static PaintingPlaque read(FriendlyByteBuf buffer) {
        int style = buffer.readUnsignedByte();
        if (style > MAX_STYLE) {
            throw new DecoderException("Invalid painting plaque style: " + style);
        }
        if (style == 0) {
            return NONE;
        }
        String description = buffer.readUtf(MAX_DESCRIPTION_LENGTH);
        int positionId = buffer.readUnsignedByte();
        TextPosition position = TextPosition.byNetworkId(positionId);
        if (position == null) {
            throw new DecoderException("Invalid painting plaque text position: " + positionId);
        }
        return new PaintingPlaque(style, description, position);
    }

    void write(FriendlyByteBuf buffer) {
        buffer.writeByte(style);
        if (enabled()) {
            buffer.writeUtf(description, MAX_DESCRIPTION_LENGTH);
            buffer.writeByte(textPosition.networkId());
        }
    }

    public enum TextPosition {
        ABOVE(0, "above"),
        BELOW(1, "below"),
        LEFT(2, "left"),
        RIGHT(3, "right"),
        CENTER(4, "center");

        private final int networkId;
        private final String key;

        TextPosition(int networkId, String key) {
            this.networkId = networkId;
            this.key = key;
        }

        public int networkId() {
            return networkId;
        }

        public String key() {
            return key;
        }

        @Nullable
        public static TextPosition byNetworkId(int id) {
            for (TextPosition position : values()) {
                if (position.networkId == id) {
                    return position;
                }
            }
            return null;
        }

        private static TextPosition byKey(String key) {
            for (TextPosition position : values()) {
                if (position.key.equals(key)) {
                    return position;
                }
            }
            return ABOVE;
        }
    }

    public static String cleanDescription(String value) {
        StringBuilder text = new StringBuilder(Math.min(value.length(), MAX_DESCRIPTION_LENGTH));
        int lines = 0;
        for (int offset = 0; offset < value.length() && text.length() < MAX_DESCRIPTION_LENGTH;) {
            int point = value.codePointAt(offset);
            int size = Character.charCount(point);
            offset += size;
            if (point == '\n') {
                text.append(lines++ < MAX_LINE_BREAKS ? '\n' : ' ');
                continue;
            }
            int type = Character.getType(point);
            if (point == '\u00A7' || Character.isISOControl(point) || type == Character.FORMAT
                    || type == Character.SURROGATE || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR) {
                continue;
            }
            if (text.length() + size > MAX_DESCRIPTION_LENGTH) {
                break;
            }
            text.appendCodePoint(point);
        }
        return text.toString().strip();
    }
}
