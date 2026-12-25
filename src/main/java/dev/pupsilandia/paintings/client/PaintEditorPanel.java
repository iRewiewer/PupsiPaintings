package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

abstract class PaintEditorPanel extends AbstractContainerEventHandler {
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

    void renderContents(GuiGraphics graphics) {
    }

    final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xff20232a);
        graphics.renderOutline(x, y, panelWidth, panelHeight, 0xff6a707d);
        graphics.drawCenteredString(font, title, x + panelWidth / 2, y + 11, 0xffe6e9f1);
        renderContents(graphics);
        for (AbstractWidget widget : widgets) {
            widget.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public final List<? extends GuiEventListener> children() {
        return widgets;
    }

    @Override
    public final boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < x || mouseX >= x + panelWidth || mouseY < y || mouseY >= y + panelHeight) {
            outsideClicked();
            return true;
        }
        super.mouseClicked(mouseX, mouseY, button);
        if (getFocused() != null && !widgets.contains(getFocused())) {
            setFocused(null);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            var navigation = new FocusNavigationEvent.TabNavigation(!Screen.hasShiftDown());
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
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    static Component text(String key) {
        return Component.translatable("screen.pupsipaintings." + key);
    }
}
