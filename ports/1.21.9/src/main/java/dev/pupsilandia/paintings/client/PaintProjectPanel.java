package dev.pupsilandia.paintings.client;

import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.util.List;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class PaintProjectPanel extends AbstractContainerEventHandler {
    private static final int PANEL_WIDTH = 228;
    private static final int PANEL_HEIGHT = 106;
    private static final int PADDING = 12;
    private static final int BUTTON_HEIGHT = 20;

    private final Font font;
    private final Runnable open;
    private final Runnable save;
    private final Runnable close;
    private final boolean canSave;
    private List<Button> buttons = List.of();
    private int x;
    private int y;
    private int width;

    PaintProjectPanel(Font font, int width, int height, boolean canSave, Runnable open, Runnable save, Runnable close) {
        this.font = font;
        this.open = open;
        this.save = save;
        this.close = close;
        this.canSave = canSave;
        resize(width, height);
    }

    void resize(int screenWidth, int screenHeight) {
        int focusIndex = getFocused() == null ? 0 : Math.max(0, buttons.indexOf(getFocused()));
        setFocused(null);
        setDragging(false);
        width = Math.min(PANEL_WIDTH, screenWidth - 16);
        x = (screenWidth - width) / 2;
        y = (screenHeight - PANEL_HEIGHT) / 2;
        int actionWidth = width - 2 * PADDING;
        Button openButton = Button.builder(text("open"), button -> open.run())
                .bounds(x + PADDING, y + 28, actionWidth, BUTTON_HEIGHT).build();
        Button saveButton = Button.builder(text("save"), button -> save.run())
                .bounds(x + PADDING, y + 51, actionWidth, BUTTON_HEIGHT).build();
        saveButton.active = canSave;
        Button closeButton = Button.builder(Component.translatable("gui.cancel"), button -> close.run())
                .bounds(x + width - PADDING - 64, y + PANEL_HEIGHT - PADDING - BUTTON_HEIGHT, 64, BUTTON_HEIGHT).build();
        buttons = List.of(openButton, saveButton, closeButton);
        setFocused(buttons.get(focusIndex));
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(x, y, x + width, y + PANEL_HEIGHT, 0xFF20232A);
        PaintingGuiOutline.draw(graphics, x, y, width, PANEL_HEIGHT, 0xFF6A707D);
        graphics.drawCenteredString(font, text("title"), x + width / 2, y + PADDING, 0xFFE6E9F1);
        for (Button button : buttons) {
            button.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return buttons;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (mouseX < x || mouseY < y || mouseX >= x + width || mouseY >= y + PANEL_HEIGHT) {
            close.run();
        } else {
            super.mouseClicked(event, doubleClick);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close.run();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            FocusNavigationEvent.TabNavigation navigation = new FocusNavigationEvent.TabNavigation(!event.hasShiftDown());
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

    private static Component text(String key) {
        return Component.translatable("screen.pupsipaintings.project." + key);
    }

    static String chooseFile(boolean saving, String title, String fileTypes) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var filter = stack.pointers(stack.UTF8("*" + PaintProjectFile.EXTENSION));
            if (saving) {
                return TinyFileDialogs.tinyfd_saveFileDialog(title, "Painting" + PaintProjectFile.EXTENSION, filter, fileTypes);
            }
            return TinyFileDialogs.tinyfd_openFileDialog(title, "", filter, fileTypes, false);
        }
    }
}
