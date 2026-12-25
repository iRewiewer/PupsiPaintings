package dev.pupsilandia.paintings;

import java.util.Arrays;
import javax.annotation.Nullable;

public enum PaintingPanels {
    SINGLE(0, 1, false),
    HORIZONTAL_TWO(1, 2, false),
    HORIZONTAL_THREE(2, 3, false),
    VERTICAL_TWO(3, 2, true),
    VERTICAL_THREE(4, 3, true);

    private final int networkId;
    private final int count;
    private final boolean vertical;

    PaintingPanels(int networkId, int count, boolean vertical) {
        this.networkId = networkId;
        this.count = count;
        this.vertical = vertical;
    }

    public int networkId() {
        return networkId;
    }

    @Nullable
    public static PaintingPanels byNetworkId(int id) {
        for (PaintingPanels layout : values()) {
            if (layout.networkId == id) {
                return layout;
            }
        }
        return null;
    }

    public int count() {
        return count;
    }

    public boolean vertical() {
        return vertical;
    }

    public boolean fits(int widthPixels, int heightPixels) {
        int span = vertical ? heightPixels : widthPixels;
        return this == SINGLE || (span % PaintingFormat.PIXELS_PER_BLOCK == 0
                && span / PaintingFormat.PIXELS_PER_BLOCK >= count);
    }

    public int[] panelSpans(int spanInBlocks) {
        if (spanInBlocks < count) {
            return new int[0];
        }
        int[] spans = new int[count];
        Arrays.fill(spans, spanInBlocks / count);
        int spare = spanInBlocks % count;
        if (count == 3 && spare == 1) {
            spans[1]++;
        } else if (spare > 0) {
            spans[0]++;
            spans[count - 1] += spare - 1;
        }
        return spans;
    }
}
