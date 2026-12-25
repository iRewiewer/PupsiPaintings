package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class CrayonColorPicker extends AbstractContainerEventHandler {
    private static final int PANEL_WIDTH = 282;
    private static final int PANEL_HEIGHT = 210;
    private static final int GAP = 8;
    private static final int PADDING = 12;
    private static final int LABEL = 0xffe6e9f1;
    private static final int OUTLINE = 0xff6a707d;
    private static final int FOCUSED = 0xffffe39a;
    private static final int INVALID = 0xffffa196;
    private static final Pattern HEX_INPUT = Pattern.compile("#?[0-9A-Fa-f]{0,8}");
    private static final int[] HUES = {0xffff0000, 0xffffff00, 0xff00ff00, 0xff00ffff, 0xff0000ff, 0xffff00ff, 0xffff0000};

    private final Font font;
    private final CrayonColor color;
    private final IntConsumer onChange;
    private final Runnable onClose;
    private final IntConsumer onSelect;
    private List<AbstractWidget> widgets = List.of();
    private EditBox hexField;
    private String hexDraft;
    private boolean hexValid = true;
    private boolean syncingHex;
    private boolean controlGesture;
    private int gestureStartColor;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int swatchX;
    private int swatchWidth;

    CrayonColorPicker(Font font, int screenWidth, int screenHeight, int argb, IntConsumer onChange,
                      Runnable onClose, IntConsumer onSelect) {
        this.font = font;
        this.color = new CrayonColor(argb);
        this.onChange = onChange;
        this.onClose = onClose;
        this.onSelect = onSelect;
        hexDraft = color.hex();
        resize(screenWidth, screenHeight);
    }

    void resize(int screenWidth, int screenHeight) {
        GuiEventListener previousFocus = getFocused();
        int focusIndex = previousFocus == null ? -1 : widgets.indexOf(previousFocus);
        int cursor = hexField == null ? hexDraft.length() : hexField.getCursorPosition();
        setFocused(null);
        setDragging(false);
        panelWidth = Math.min(PANEL_WIDTH, screenWidth - 10);
        panelX = (screenWidth - panelWidth) / 2;
        panelY = (screenHeight - PANEL_HEIGHT) / 2;

        int left = panelX + PADDING;
        int right = panelX + panelWidth - PADDING;
        int hueWidth = 22;
        int hueX = right - hueWidth;
        var spectrum = new ColorControl(left, panelY + 33, hueX - GAP - left, 80, Control.SPECTRUM);
        var hue = new ColorControl(hueX, panelY + 33, hueWidth, 80, Control.HUE);
        swatchWidth = 55;
        swatchX = right - swatchWidth;
        var alpha = new ColorControl(left, panelY + 130, swatchX - GAP - left, 15, Control.OPACITY);

        int hexX = left + 31;
        hexField = new FilteredPaintingEditBox(font, hexX, panelY + 152, right - hexX, 20, text("hex"), 9,
                value -> HEX_INPUT.matcher(value).matches());
        hexField.setValue(hexDraft);
        PaintingWidgetInput.restoreCaret(hexField, cursor);
        hexField.setResponder(this::hexEdited);
        hexField.setTooltip(Tooltip.create(text("hex_formats")));
        updateHexStyle();

        Button done = Button.builder(Component.translatable("gui.done"), button -> closePicker())
                .bounds(right - 78, panelY + 180, 78, 20).build();
        widgets = List.of(spectrum, hue, alpha, hexField, done);
        if (focusIndex >= 0) {
            setFocused(widgets.get(focusIndex));
        }
    }

    void tick() {
        PaintingWidgetInput.tickCaret(hexField);
    }

    void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + PANEL_HEIGHT, 0xff20232a);
        PaintingGuiOutline.draw(graphics, panelX, panelY, panelWidth, PANEL_HEIGHT, OUTLINE);
        graphics.centeredText(font, text("title"), panelX + panelWidth / 2, panelY + 10, LABEL);

        int left = panelX + PADDING;
        graphics.text(font, text("spectrum"), left, panelY + 22, LABEL);
        graphics.centeredText(font, text("hue"), panelX + panelWidth - PADDING - 11, panelY + 22, LABEL);
        graphics.text(font, text("opacity_value", Math.round(color.alpha() * 100)), left, panelY + 118, LABEL);
        graphics.text(font, text("hex"), left, panelY + 158, hexValid ? LABEL : INVALID);
        drawSwatch(graphics);
        for (AbstractWidget widget : widgets) {
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void drawSwatch(GuiGraphicsExtractor graphics) {
        int top = panelY + 118;
        int height = 27;
        drawCheckerboard(graphics, swatchX, top, swatchWidth, height);
        graphics.fill(swatchX, top, swatchX + swatchWidth, top + height, color.argb());
        PaintingGuiOutline.draw(graphics, swatchX, top, swatchWidth, height, OUTLINE);
    }

    private void hexEdited(String value) {
        if (syncingHex || value.equals(hexDraft)) {
            return;
        }
        hexDraft = value;
        int previous = color.argb();
        hexValid = color.setHex(value);
        updateHexStyle();
        if (!hexValid) {
            return;
        }
        int selected = color.argb();
        if (selected != previous) {
            onChange.accept(selected);
            onSelect.accept(selected);
        }
    }

    void finishEditing() {
        controlGesture = false;
        setDragging(false);
    }

    private void closePicker() {
        finishEditing();
        onClose.run();
    }

    private void updateHexStyle() {
        hexField.setTextColor(hexValid ? LABEL : INVALID);
    }

    private void applyControl(Control control, double primary, double secondary) {
        int previous = color.argb();
        switch (control) {
            case SPECTRUM -> color.setSaturationValue(primary, secondary);
            case HUE -> color.setHue(primary);
            case OPACITY -> color.setAlpha(primary);
        }

        hexDraft = color.hex();
        hexValid = true;
        syncingHex = true;
        hexField.setValue(hexDraft);
        syncingHex = false;
        updateHexStyle();
        if (color.argb() != previous) {
            onChange.accept(color.argb());
        }
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return widgets;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (!contains(mouseX, mouseY)) {
            closePicker();
            return true;
        }
        super.mouseClicked(event, doubleClick);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int button = event.button();
        if (controlGesture && button != InputConstants.MOUSE_BUTTON_LEFT) {
            return true;
        }
        boolean handled = super.mouseReleased(event);
        if (controlGesture) {
            controlGesture = false;
            int selected = color.argb();
            if (selected != gestureStartColor) {
                onSelect.accept(selected);
            }
            return true;
        }
        return handled;
    }

    private boolean contains(double x, double y) {
        return x >= panelX && x < panelX + panelWidth && y >= panelY && y < panelY + PANEL_HEIGHT;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            closePicker();
            return true;
        }
        if (super.keyPressed(event)) {
            return true;
        }
        if (keyCode == InputConstants.KEY_RETURN && getFocused() == hexField && hexValid) {
            closePicker();
            return true;
        }
        if (keyCode == InputConstants.KEY_TAB) {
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
        return false;
    }

    private static void horizontalGradient(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                                           int leftColor, int rightColor) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + width, y);
        graphics.pose().rotate((float) Math.PI / 2);
        graphics.fillGradient(0, 0, height, width, rightColor, leftColor);
        graphics.pose().popMatrix();
    }

    static void drawCheckerboard(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        int tile = 5;
        graphics.fill(x, y, x + width, y + height, 0xffb7bac2);
        for (int row = 0; row * tile < height; row++) {
            int top = row * tile;
            for (int left = (row % 2) * tile; left < width; left += 2 * tile) {
                graphics.fill(x + left, y + top, x + Math.min(width, left + tile),
                        y + Math.min(height, top + tile), 0xff737782);
            }
        }
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.pupsipaintings.color_picker." + key, args);
    }

    private enum Control {
        SPECTRUM,
        HUE,
        OPACITY
    }

    private final class ColorControl extends AbstractWidget {
        private final Control control;

        private ColorControl(int x, int y, int width, int height, Control control) {
            super(x, y, width, height, text(switch (control) {
                case SPECTRUM -> "spectrum";
                case HUE -> "hue";
                case OPACITY -> "opacity";
            }));
            this.control = control;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            switch (control) {
                case SPECTRUM -> renderSpectrum(graphics);
                case HUE -> renderHue(graphics);
                case OPACITY -> renderOpacity(graphics);
            }
            PaintingGuiOutline.draw(graphics, getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2,
                    isFocused() ? FOCUSED : OUTLINE);
        }

        private void renderSpectrum(GuiGraphicsExtractor graphics) {
            int x = getX();
            int y = getY();
            int hueColor = CrayonColor.fromHsv(color.hue(), 1, 1, 1);
            horizontalGradient(graphics, x, y, getWidth(), getHeight(), 0xffffffff, hueColor);
            graphics.fillGradient(x, y, x + getWidth(), y + getHeight(), 0x00000000, 0xff000000);
            int markerX = x + (int) Math.round(color.saturation() * (getWidth() - 1));
            int markerY = y + (int) Math.round((1 - color.value()) * (getHeight() - 1));
            PaintingGuiOutline.draw(graphics, markerX - 3, markerY - 3, 7, 7, 0xff15151b);
            PaintingGuiOutline.draw(graphics, markerX - 2, markerY - 2, 5, 5, 0xffffffff);
        }

        private void renderHue(GuiGraphicsExtractor graphics) {
            int x = getX();
            int y = getY();
            int segments = HUES.length - 1;
            for (int segment = 0; segment < segments; segment++) {
                int top = y + segment * getHeight() / segments;
                int bottom = y + (segment + 1) * getHeight() / segments;
                graphics.fillGradient(x, top, x + getWidth(), bottom, HUES[segment], HUES[segment + 1]);
            }
            int marker = y + (int) Math.round(color.hue() * (getHeight() - 1));
            PaintingGuiOutline.draw(graphics, x, marker - 2, getWidth(), 5, 0xff15151b);
            graphics.fill(x + 1, marker, x + getWidth() - 1, marker + 1, 0xffffffff);
        }

        private void renderOpacity(GuiGraphicsExtractor graphics) {
            int x = getX();
            int y = getY();
            int rgb = color.argb() & 0x00ffffff;
            drawCheckerboard(graphics, x, y, getWidth(), getHeight());
            horizontalGradient(graphics, x, y, getWidth(), getHeight(), rgb, 0xff000000 | rgb);
            int marker = x + (int) Math.round(color.alpha() * (getWidth() - 1));
            PaintingGuiOutline.draw(graphics, marker - 2, y, 5, getHeight(), 0xff15151b);
            graphics.fill(marker, y + 1, marker + 1, y + getHeight() - 1, 0xffffffff);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            double mouseX = event.x();
            double mouseY = event.y();
            controlGesture = true;
            gestureStartColor = color.argb();
            updateFromMouse(mouseX, mouseY);
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
            double mouseX = event.x();
            double mouseY = event.y();
            updateFromMouse(mouseX, mouseY);
        }

        private void updateFromMouse(double mouseX, double mouseY) {
            double horizontal = (mouseX - getX()) / Math.max(1, getWidth() - 1);
            double vertical = (mouseY - getY()) / Math.max(1, getHeight() - 1);
            switch (control) {
                case SPECTRUM -> applyControl(control, horizontal, 1 - vertical);
                case HUE -> applyControl(control, vertical, 0);
                case OPACITY -> applyControl(control, horizontal, 0);
            }
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (!isFocused()) {
                return false;
            }
            double step = event.hasShiftDown() ? 0.1 : 0.01;
            double horizontal = switch (keyCode) {
                case InputConstants.KEY_LEFT -> -step;
                case InputConstants.KEY_RIGHT -> step;
                default -> 0;
            };
            double vertical = switch (keyCode) {
                case InputConstants.KEY_UP -> -step;
                case InputConstants.KEY_DOWN -> step;
                default -> 0;
            };
            if (horizontal == 0 && vertical == 0) {
                return false;
            }
            int previous = color.argb();
            switch (control) {
                case SPECTRUM -> applyControl(control, color.saturation() + horizontal, color.value() - vertical);
                case HUE -> applyControl(control, color.hue() + horizontal + vertical, 0);
                case OPACITY -> applyControl(control, color.alpha() + horizontal - vertical, 0);
            }
            if (color.argb() != previous) {
                onSelect.accept(color.argb());
            }
            return true;
        }

        @Override
        public void updateWidgetNarration(NarrationElementOutput output) {
            Component narration = switch (control) {
                case SPECTRUM -> text("spectrum_value", Math.round(color.saturation() * 100), Math.round(color.value() * 100));
                case HUE -> text("hue_value", Math.round(color.hue() * 360));
                case OPACITY -> text("opacity_value", Math.round(color.alpha() * 100));
            };
            output.add(NarratedElementType.TITLE, narration);
        }
    }
}
