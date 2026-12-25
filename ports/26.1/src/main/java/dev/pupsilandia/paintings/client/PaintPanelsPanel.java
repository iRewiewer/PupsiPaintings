package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingPanels;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.function.Consumer;

final class PaintPanelsPanel extends PaintEditorPanel {
    private static final PaintingPanels[] SPLIT_LAYOUTS = {
            PaintingPanels.HORIZONTAL_TWO, PaintingPanels.HORIZONTAL_THREE,
            PaintingPanels.VERTICAL_TWO, PaintingPanels.VERTICAL_THREE
    };
    private final PaintingPanels selected;
    private final int widthPixels;
    private final int heightPixels;
    private final Consumer<PaintingPanels> onSelect;

    PaintPanelsPanel(Font font, int width, int height, PaintingPanels selected, int widthPixels, int heightPixels,
                     Consumer<PaintingPanels> onSelect, Runnable onClose) {
        super(font, text("panels.title"), onClose);
        this.selected = selected;
        this.widthPixels = widthPixels;
        this.heightPixels = heightPixels;
        this.onSelect = onSelect;
        resize(width, height);
    }

    @Override
    void resize(int width, int height) {
        setBounds(width, height, 220, 30 + 3 * BUTTON_HEIGHT + 2 * GAP + PADDING);
        int left = x + PADDING;
        int top = y + 30;
        int innerWidth = panelWidth - 2 * PADDING;
        int buttonWidth = (innerWidth - GAP) / 2;
        int step = BUTTON_HEIGHT + GAP;
        var widgets = new ArrayList<AbstractWidget>();
        widgets.add(layoutButton(PaintingPanels.SINGLE, left, top, innerWidth));
        for (int index = 0; index < SPLIT_LAYOUTS.length; index++) {
            int buttonX = left + index % 2 * (buttonWidth + GAP);
            int buttonY = top + (1 + index / 2) * step;
            widgets.add(layoutButton(SPLIT_LAYOUTS[index], buttonX, buttonY, buttonWidth));
        }
        setWidgets(widgets);
    }

    private Button layoutButton(PaintingPanels layout, int x, int y, int width) {
        Component label = layout == PaintingPanels.SINGLE ? text("panels.single") : layoutName(layout);
        if (layout == selected) {
            label = label.copy().withStyle(ChatFormatting.BOLD);
        }
        Button button = Button.builder(label, clicked -> {
            onSelect.accept(layout);
            close();
        }).bounds(x, y, width, BUTTON_HEIGHT).build();
        button.active = layout.fits(widthPixels, heightPixels);
        if (!button.active) {
            int splitAxis = layout.vertical() ? heightPixels : widthPixels;
            Component hint = splitAxis % PaintingFormat.PIXELS_PER_BLOCK != 0 ? text("panels.invalid")
                    : Component.translatable("screen.pupsipaintings.panels.minimum_" + (layout.vertical() ? "height" : "width"),
                            layout.count());
            button.setTooltip(Tooltip.create(hint));
        }
        return button;
    }

    static Component layoutName(PaintingPanels layout) {
        if (layout == PaintingPanels.SINGLE) {
            return text("panels.display_single");
        }
        String key = layout.vertical() ? "panels.display_vertical" : "panels.display_horizontal";
        return Component.translatable("screen.pupsipaintings." + key, layout.count());
    }

    static void drawSeams(GuiGraphicsExtractor graphics, PaintPreviewTexture.Viewport artwork, PaintingPanels layout,
                          int widthPixels, int heightPixels) {
        if (layout == PaintingPanels.SINGLE || !layout.fits(widthPixels, heightPixels)) {
            return;
        }
        boolean vertical = layout.vertical();
        int axisBlocks = (vertical ? heightPixels : widthPixels) / PaintingFormat.PIXELS_PER_BLOCK;
        int[] spans = layout.panelSpans(axisBlocks);
        int boundary = 0;
        for (int index = 0; index < spans.length - 1; index++) {
            boundary += spans[index];
            float ratio = (float) boundary / axisBlocks;
            int left = Mth.floor(artwork.x());
            int top = Mth.floor(artwork.y());
            int right = Mth.ceil(artwork.x() + artwork.width());
            int bottom = Mth.ceil(artwork.y() + artwork.height());
            if (vertical) {
                int y = Math.round(artwork.y() + ratio * artwork.height());
                graphics.fill(left, y - 1, right, y + 2, 0x90000000);
                graphics.fill(left, y, right, y + 1, 0xffffe39b);
            } else {
                int x = Math.round(artwork.x() + ratio * artwork.width());
                graphics.fill(x - 1, top, x + 2, bottom, 0x90000000);
                graphics.fill(x, top, x + 1, bottom, 0xffffe39b);
            }
        }
    }
}
