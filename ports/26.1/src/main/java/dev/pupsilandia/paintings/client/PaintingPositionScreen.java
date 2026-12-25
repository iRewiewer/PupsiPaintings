package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PaintingOffset;
import dev.pupsilandia.paintings.entity.CustomPainting;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class PaintingPositionScreen extends PaintingMenuScreen {
    private static final int PANEL_WIDTH = 244;
    private static final int PANEL_HEIGHT = 77;
    private static final int PADDING = 8;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ARROW_WIDTH = 22;

    private final Screen parent;
    private final CustomPainting painting;
    private final Supplier<PaintingOffset> position;
    private final Consumer<PaintingOffset> updatePosition;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int horizontalCenter;
    private int verticalCenter;
    private Button left;
    private Button right;
    private Button down;
    private Button up;

    PaintingPositionScreen(Screen parent, CustomPainting painting, Supplier<PaintingOffset> position,
                           Consumer<PaintingOffset> updatePosition) {
        super(text("title"));
        this.parent = parent;
        this.painting = painting;
        this.position = position;
        this.updatePosition = updatePosition;
    }

    PaintingOffset previewOffset(CustomPainting candidate) {
        if (candidate == painting && !candidate.isRemoved()) {
            return position.get();
        }
        return candidate.offset();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, width - 2 * PADDING);
        panelX = (width - panelWidth) / 2;
        panelY = height - PANEL_HEIGHT - PADDING;
        int groupWidth = (panelWidth - 3 * PADDING) / 2;
        int first = panelX + PADDING;
        int second = panelX + panelWidth - PADDING - groupWidth;
        horizontalCenter = first + groupWidth / 2;
        verticalCenter = second + groupWidth / 2;

        int arrowY = panelY + 23;
        left = arrow("←", "left", first, arrowY, -1, 0);
        right = arrow("→", "right", first + groupWidth - ARROW_WIDTH, arrowY, 1, 0);
        down = arrow("↓", "down", second, arrowY, 0, -1);
        up = arrow("↑", "up", second + groupWidth - ARROW_WIDTH, arrowY, 0, 1);
        Button back = addRenderableWidget(Button.builder(text("back"), button -> onClose())
                .bounds(panelX + (panelWidth - 68) / 2, panelY + 49, 68, BUTTON_HEIGHT).build());
        updateButtons();
        setInitialFocus(back);
    }

    private Button arrow(String glyph, String direction, int x, int y, int horizontal, int vertical) {
        Component label = Component.translatable("screen.pupsipaintings.placed_lighting.offset_" + direction);
        return addRenderableWidget(Button.builder(Component.literal(glyph), button -> step(horizontal, vertical))
                .tooltip(Tooltip.create(label)).createNarration(unused -> label.copy())
                .bounds(x, y, ARROW_WIDTH, BUTTON_HEIGHT).build());
    }

    private void step(int horizontal, int vertical) {
        PaintingOffset current = position.get();
        PaintingOffset next = new PaintingOffset(current.horizontal() + horizontal, current.vertical() + vertical);
        if (!next.equals(current)) {
            updatePosition.accept(next);
            updateButtons();
        }
    }

    private void updateButtons() {
        PaintingOffset offset = position.get();
        left.active = offset.horizontal() > -PaintingOffset.LIMIT;
        right.active = offset.horizontal() < PaintingOffset.LIMIT;
        down.active = offset.vertical() > -PaintingOffset.LIMIT;
        up.active = offset.vertical() < PaintingOffset.LIMIT;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        switch (keyCode) {
            case InputConstants.KEY_LEFT -> step(-1, 0);
            case InputConstants.KEY_RIGHT -> step(1, 0);
            case InputConstants.KEY_DOWN -> step(0, -1);
            case InputConstants.KEY_UP -> step(0, 1);
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (mouseX < panelX || mouseX >= panelX + panelWidth || mouseY < panelY || mouseY >= panelY + PANEL_HEIGHT) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            PaintingScreens.open(minecraft, parent);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the wall and neighboring paintings visible while the player lines up the draft.
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + PANEL_HEIGHT, 0xf520232a);
        PaintingGuiOutline.draw(graphics, panelX, panelY, panelWidth, PANEL_HEIGHT, 0xff6a707d);
        graphics.centeredText(font, title, panelX + panelWidth / 2, panelY + PADDING, 0xffe6e9f1);
        PaintingOffset offset = position.get();
        graphics.centeredText(font, value(offset.horizontal()), horizontalCenter, panelY + 29, 0xffe6e9f1);
        graphics.centeredText(font, value(offset.vertical()), verticalCenter, panelY + 29, 0xffe6e9f1);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component value(int pixels) {
        String signed = pixels > 0 ? "+" + pixels : Integer.toString(pixels);
        return Component.translatable("screen.pupsipaintings.position.pixels", signed);
    }

    private static Component text(String key) {
        return Component.translatable("screen.pupsipaintings.position." + key);
    }
}
