package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

abstract class PaintEditorPanel extends PaintingMenuPanel {
    static final int PADDING = 12;
    static final int GAP = 6;
    static final int BUTTON_HEIGHT = 20;

    final Font font;
    int x;
    int y;
    int panelWidth;
    int panelHeight;

    private final Component title;
    private final Runnable onClose;
    private List<AbstractWidget> widgets = List.of();

    PaintEditorPanel(Font font, Component title, Runnable onClose) {
        this.font = font;
        this.title = title;
        this.onClose = onClose;
    }

    abstract void resize(int width, int height);

    final void setBounds(int width, int height, int requestedWidth, int requestedHeight) {
        panelWidth = Math.min(requestedWidth, width - 16);
        panelHeight = Math.min(requestedHeight, height - 12);
        x = (width - panelWidth) / 2;
        y = (height - panelHeight) / 2;
    }

    final void setWidgets(List<AbstractWidget> next) {
        GuiEventListener focused = getFocused();
        int index = focused == null ? -1 : widgets.indexOf(focused);
        setFocused(null);
        setDragging(false);
        widgets = List.copyOf(next);
        if (index >= 0 && index < widgets.size() && widgets.get(index).active) {
            setFocused(widgets.get(index));
        }
    }

    final void close() {
        onClose.run();
    }

    void outsideClicked() {
        close();
    }

    void extractContents(GuiGraphicsExtractor graphics) {
    }

    final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xff20232a);
        PaintingGuiOutline.draw(graphics, x, y, panelWidth, panelHeight, 0xff6a707d);
        graphics.centeredText(font, title, x + panelWidth / 2, y + 11, 0xffe6e9f1);
        extractContents(graphics);
        for (AbstractWidget widget : widgets) {
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public final List<? extends GuiEventListener> children() {
        return widgets;
    }

    @Override
    public final boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (mouseX < x || mouseX >= x + panelWidth || mouseY < y || mouseY >= y + panelHeight) {
            outsideClicked();
            return true;
        }
        super.mouseClicked(event, doubleClick);
        if (getFocused() != null && !widgets.contains(getFocused())) {
            setFocused(null);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            var navigation = new FocusNavigationEvent.TabNavigation(!event.hasShiftDown());
            ComponentPath candidate = nextFocusPath(navigation);
            if (candidate == null) {
                setFocused(null);
                candidate = nextFocusPath(navigation);
            }
            if (candidate != null) {
                candidate.applyFocus(true);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    static Component text(String key) {
        return Component.translatable("screen.pupsipaintings." + key);
    }
}
