package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.client.PaintEditorShortcut.Binding;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

final class PaintShortcutControls {
    private static final String TEXT = "screen.pupsipaintings.settings.";
    private static final int HEADER_HEIGHT = 32;
    private static final int FOOTER_HEIGHT = 34;
    private static final int PADDING = 12;
    private static final int ROW_HEIGHT = 24;
    private static final int BUTTON_HEIGHT = 20;
    private static final List<PaintEditorShortcut> ACTIONS = List.of(PaintEditorShortcut.values());

    private final EnumMap<PaintEditorShortcut, Button> bindingButtons = new EnumMap<>(PaintEditorShortcut.class);
    private int page;
    private int rows = 1;
    @Nullable
    private PaintEditorShortcut capture;
    @Nullable
    private Component captureFeedback;

    int panelHeight(int screenHeight) {
        rows = Math.max(1, Math.min(ACTIONS.size(), (screenHeight - 16 - HEADER_HEIGHT - FOOTER_HEIGHT) / ROW_HEIGHT));
        page = Math.min(page, pageCount() - 1);
        return HEADER_HEIGHT + rows * ROW_HEIGHT + FOOTER_HEIGHT;
    }

    Component title() {
        return pageCount() == 1 ? Component.translatable(TEXT + "shortcuts")
                : Component.translatable(TEXT + "shortcuts_page", page + 1, pageCount());
    }

    List<AbstractWidget> widgets(int x, int y, int width, int height, Runnable rebuild, Runnable back) {
        var widgets = new ArrayList<AbstractWidget>();
        bindingButtons.clear();
        int contentX = x + PADDING;
        int contentWidth = width - 2 * PADDING;
        int first = page * rows;
        int end = Math.min(ACTIONS.size(), first + rows);
        if (capture != null && !ACTIONS.subList(first, end).contains(capture)) {
            endCapture();
        }
        for (int index = first; index < end; index++) {
            PaintEditorShortcut action = ACTIONS.get(index);
            Button button = Button.builder(bindingLabel(action), pressed -> beginCapture(action))
                    .bounds(contentX, y + HEADER_HEIGHT + (index - first) * ROW_HEIGHT, contentWidth, BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable(TEXT + "shortcut_hint"))).build();
            widgets.add(button);
            bindingButtons.put(action, button);
        }

        int footerY = y + height - PADDING - BUTTON_HEIGHT;
        if (pageCount() > 1) {
            int arrowWidth = Math.min(24, contentWidth / 4);
            Button previous = Button.builder(Component.literal("<"), pressed -> changePage(-1, rebuild))
                    .bounds(contentX, footerY, arrowWidth, BUTTON_HEIGHT).build();
            previous.active = page > 0;
            widgets.add(previous);
            Button next = Button.builder(Component.literal(">"), pressed -> changePage(1, rebuild))
                    .bounds(contentX + arrowWidth + 4, footerY, arrowWidth, BUTTON_HEIGHT).build();
            next.active = page + 1 < pageCount();
            widgets.add(next);
        }
        int backWidth = Math.min(72, contentWidth / 2 - 4);
        widgets.add(Button.builder(Component.translatable("screen.pupsipaintings.decorations.back"), pressed -> back.run())
                .bounds(contentX + contentWidth - backWidth, footerY, backWidth, BUTTON_HEIGHT).build());
        return widgets;
    }

    boolean captureKey(int keyCode, int modifiers) {
        if (capture == null) {
            return false;
        }
        if (keyCode == InputConstants.KEY_ESCAPE) {
            endCapture();
            return true;
        }
        if (keyCode == InputConstants.KEY_TAB) {
            captureFeedback = Component.translatable(TEXT + "shortcut_reserved");
            refreshLabels();
            return true;
        }
        int normalized = PaintShortcutInput.normalizedModifiers(modifiers);
        InputConstants.Key key = PaintShortcutInput.key(keyCode);
        if (!Binding.canBind(key)) {
            return true;
        }
        Binding requested = normalized == 0 && (keyCode == InputConstants.KEY_DELETE || keyCode == InputConstants.KEY_BACKSPACE)
                ? Binding.UNBOUND : new Binding(key, normalized);
        PaintEditorShortcut conflict = PaintClientSettings.bind(capture, requested);
        if (conflict == null) {
            endCapture();
        } else {
            captureFeedback = Component.translatable(TEXT + "shortcut_conflict", conflict.label());
            refreshLabels();
        }
        return true;
    }

    void endCapture() {
        capture = null;
        captureFeedback = null;
        refreshLabels();
    }

    private int pageCount() {
        return (ACTIONS.size() + rows - 1) / rows;
    }

    private void beginCapture(PaintEditorShortcut action) {
        capture = action;
        captureFeedback = null;
        refreshLabels();
    }

    private void changePage(int delta, Runnable rebuild) {
        endCapture();
        page += delta;
        rebuild.run();
    }

    private Component bindingLabel(PaintEditorShortcut action) {
        Component binding = action == capture
                ? (captureFeedback == null ? Component.translatable(TEXT + "shortcut_capture") : captureFeedback)
                : PaintClientSettings.binding(action).label();
        return Component.translatable(TEXT + "shortcut_pair", action.label(), binding);
    }

    private void refreshLabels() {
        bindingButtons.forEach((action, button) -> button.setMessage(bindingLabel(action)));
    }
}
