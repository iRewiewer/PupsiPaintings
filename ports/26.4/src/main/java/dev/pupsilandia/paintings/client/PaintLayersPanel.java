package dev.pupsilandia.paintings.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

final class PaintLayersPanel extends PaintEditorPanel {
    private static final int LIST_TOP = 34;
    private static final int ROW_HEIGHT = 24;
    private static final int MAX_ROWS = 6;
    private static final int VISIBILITY_WIDTH = 52;
    private static final int PREVIEW_WIDTH = 86;

    private final PaintDocument document;
    private final PaintPreviewTexture texture;
    private final Runnable onChange;
    private int rows;
    private int offset;

    PaintLayersPanel(Font font, int width, int height, PaintDocument document, PaintPreviewTexture texture,
                     Runnable onChange, Runnable onClose) {
        super(font, text("editor_layers"), onClose);
        this.document = document;
        this.texture = texture;
        this.onChange = onChange;
        resize(width, height);
        showActiveLayer();
        rebuildRows();
    }

    @Override
    void resize(int width, int height) {
        setBounds(width, height, 298, LIST_TOP + MAX_ROWS * ROW_HEIGHT + 2 * PADDING + BUTTON_HEIGHT);
        rows = Math.max(1, (panelHeight - LIST_TOP - 2 * PADDING - BUTTON_HEIGHT) / ROW_HEIGHT);
        rebuildRows();
    }

    private void rebuildRows() {
        offset = Math.clamp(offset, 0, Math.max(0, document.layerCount() - rows));
        var widgets = new ArrayList<AbstractWidget>();
        int right = x + panelWidth - PADDING;
        int left = x + PADDING;
        int listRight = right - previewWidth() - GAP;
        for (int row = 0; row < rows && row + offset < document.layerCount(); row++) {
            int index = document.layerCount() - 1 - offset - row;
            int rowY = y + LIST_TOP + row * ROW_HEIGHT;
            Component label = Component.literal(document.layerName(index));
            if (index == document.activeLayer()) {
                label = label.copy().withStyle(ChatFormatting.BOLD, ChatFormatting.YELLOW);
            }
            widgets.add(Button.builder(label, button -> change(() -> document.selectLayer(index), false))
                    .bounds(left, rowY, listRight - left - VISIBILITY_WIDTH - GAP, BUTTON_HEIGHT).build());
            widgets.add(Button.builder(text(document.layerVisible(index) ? "hide_layer" : "show_layer"),
                            button -> change(() -> document.toggleLayerVisibility(index), false))
                    .bounds(listRight - VISIBILITY_WIDTH, rowY, VISIBILITY_WIDTH, BUTTON_HEIGHT).build());
        }

        if (document.layerCount() > rows) {
            Button up = headerButton(right - 2 * BUTTON_HEIGHT - GAP, "▲", "layers_scroll_up", () -> scroll(-1));
            Button down = headerButton(right - BUTTON_HEIGHT, "▼", "layers_scroll_down", () -> scroll(1));
            up.active = offset > 0;
            down.active = offset + rows < document.layerCount();
            widgets.add(up);
            widgets.add(down);
        }
        if (document.layerCount() > 1) {
            Button up = headerButton(left, "↑", "layer_move_up", () -> change(() -> document.moveLayer(1), true));
            Button down = headerButton(left + BUTTON_HEIGHT + GAP, "↓", "layer_move_down",
                    () -> change(() -> document.moveLayer(-1), true));
            up.active = document.activeLayer() < document.layerCount() - 1;
            down.active = document.activeLayer() > 0;
            widgets.add(up);
            widgets.add(down);
        }

        int actionY = y + panelHeight - PADDING - BUTTON_HEIGHT;
        int actionWidth = (right - left - 3 * GAP) / 4;
        int step = actionWidth + GAP;
        Button add = Button.builder(text("add_layer"), button -> change(document::addLayer, true))
                .bounds(left, actionY, actionWidth, BUTTON_HEIGHT).build();
        add.active = document.layerCount() < PaintDocument.MAX_LAYERS;
        widgets.add(add);
        Button merge = Button.builder(text("merge_layer_down"), button -> change(document::mergeDown, true))
                .bounds(left + step, actionY, actionWidth, BUTTON_HEIGHT).build();
        merge.active = document.canMergeDown();
        widgets.add(merge);
        Button delete = Button.builder(text("delete_layer"), button -> change(document::deleteLayer, true))
                .bounds(left + 2 * step, actionY, actionWidth, BUTTON_HEIGHT).build();
        delete.active = document.layerCount() > 1;
        widgets.add(delete);
        widgets.add(Button.builder(Component.translatable("gui.done"), button -> close())
                .bounds(right - actionWidth, actionY, actionWidth, BUTTON_HEIGHT).build());
        setWidgets(widgets);
    }

    @Override
    void extractContents(GuiGraphicsExtractor graphics) {
        int width = previewWidth();
        int height = rows * ROW_HEIGHT - 4;
        int left = x + panelWidth - PADDING - width;
        int top = y + LIST_TOP;
        graphics.fill(left, top, left + width, top + height, 0xFF15171C);
        var viewport = PaintPreviewTexture.fit(left + 3, top + 3, width - 6, height - 6,
                document.width(), document.height(), Minecraft.getInstance().getWindow().getGuiScale());
        int imageX = Mth.floor(viewport.x());
        int imageY = Mth.floor(viewport.y());
        CrayonColorPicker.drawCheckerboard(graphics, imageX, imageY,
                Mth.ceil(viewport.x() + viewport.width()) - imageX, Mth.ceil(viewport.y() + viewport.height()) - imageY);
        texture.draw(graphics, viewport);
    }

    private int previewWidth() {
        return Math.min(PREVIEW_WIDTH, panelWidth / 3);
    }

    private void change(BooleanSupplier action, boolean showActive) {
        if (action.getAsBoolean()) {
            if (showActive) {
                showActiveLayer();
            }
            onChange.run();
            rebuildRows();
        }
    }

    private void showActiveLayer() {
        int activeRow = document.layerCount() - 1 - document.activeLayer();
        if (activeRow < offset) {
            offset = activeRow;
        } else if (activeRow >= offset + rows) {
            offset = activeRow - rows + 1;
        }
    }

    private Button headerButton(int x, String symbol, String key, Runnable action) {
        Component label = text(key);
        return Button.builder(Component.literal(symbol), button -> action.run())
                .bounds(x, y + 6, BUTTON_HEIGHT, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(label)).createNarration(unused -> label.copy()).build();
    }

    private void scroll(int delta) {
        int next = Math.clamp(offset + delta, 0, Math.max(0, document.layerCount() - rows));
        if (next != offset) {
            offset = next;
            rebuildRows();
        }
    }

    @Override
    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        if (verticalDelta != 0 && mouseX >= x && mouseX < x + panelWidth
                && mouseY >= y + LIST_TOP && mouseY < y + LIST_TOP + rows * ROW_HEIGHT) {
            scroll(verticalDelta > 0 ? -1 : 1);
            return true;
        }
        return super.onMenuScroll(mouseX, mouseY, horizontalDelta, verticalDelta);
    }
}
