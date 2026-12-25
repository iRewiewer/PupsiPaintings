package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.client.input.KeyEvent;

final class PaintToolPanel extends PaintEditorPanel {
    private ToolOptions options;
    private final Consumer<ToolOptions> onChange;
    private final Runnable clearSelection;
    private final boolean allowClear;
    private int screenWidth;
    private int screenHeight;

    PaintToolPanel(Font font, int width, int height, ToolOptions options, Consumer<ToolOptions> onChange,
                   boolean allowClear, Runnable clearSelection, Runnable onClose) {
        super(font, text("editor_tools"), onClose);
        this.options = options;
        this.onChange = onChange;
        this.allowClear = allowClear;
        this.clearSelection = clearSelection;
        resize(width, height);
    }

    @Override
    void resize(int width, int height) {
        screenWidth = width;
        screenHeight = height;
        PaintTool[] tools = PaintTool.values();
        Parameter parameter = parameterFor(options.tool());
        int rows = (tools.length + 1) / 2;
        int step = BUTTON_HEIGHT + GAP;
        setBounds(width, height, 278, 30 + rows * step + (parameter == null ? 0 : step) + BUTTON_HEIGHT + PADDING);
        int buttonWidth = (panelWidth - 2 * PADDING - GAP) / 2;
        var widgets = new ArrayList<AbstractWidget>();
        for (int index = 0; index < tools.length; index++) {
            PaintTool tool = tools[index];
            Component label = toolName(tool);
            if (tool == options.tool()) {
                label = label.copy().withStyle(ChatFormatting.BOLD);
            }
            int buttonX = x + PADDING + index % 2 * (buttonWidth + GAP);
            widgets.add(Button.builder(label, button -> select(tool))
                    .bounds(buttonX, y + 30 + index / 2 * step, buttonWidth, BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(toolHint(tool))).build());
        }
        int footerY = y + panelHeight - PADDING - BUTTON_HEIGHT;
        if (parameter != null) {
            widgets.add(new ParameterSlider(x + PADDING, footerY - step, panelWidth - 2 * PADDING, parameter));
        }
        Button clear = Button.builder(text("clear_selection"), button -> clearSelection.run())
                .bounds(x + PADDING, footerY, buttonWidth, BUTTON_HEIGHT).build();
        clear.active = allowClear;
        widgets.add(clear);
        widgets.add(Button.builder(Component.translatable("gui.done"), button -> close())
                .bounds(x + panelWidth - PADDING - buttonWidth, footerY, buttonWidth, BUTTON_HEIGHT).build());
        setWidgets(widgets);
    }

    private void select(PaintTool tool) {
        if (tool != options.tool()) {
            options = new ToolOptions(tool, options.tolerance(), options.strength());
            onChange.accept(options);
        }
        if (parameterFor(tool) == null) {
            close();
        } else {
            resize(screenWidth, screenHeight);
        }
    }

    private static Parameter parameterFor(PaintTool tool) {
        return switch (tool) {
            case FILL, WAND -> Parameter.TOLERANCE;
            case BURN, DODGE, SMUDGE -> Parameter.STRENGTH;
            default -> null;
        };
    }

    static Component toolName(PaintTool tool) {
        return text("tool." + tool.key());
    }

    static Component toolHint(PaintTool tool) {
        return text("tool." + tool.key() + "_hint");
    }

    record ToolOptions(PaintTool tool, int tolerance, int strength) {
    }

    private enum Parameter {
        TOLERANCE("tolerance"),
        STRENGTH("strength");

        private final String key;

        Parameter(String key) {
            this.key = key;
        }
    }

    private final class ParameterSlider extends AbstractSliderButton {
        private final Parameter parameter;

        private ParameterSlider(int x, int y, int width, Parameter parameter) {
            super(x, y, width, BUTTON_HEIGHT, Component.empty(),
                    (parameter == Parameter.TOLERANCE ? options.tolerance() : options.strength()) / 100.0);
            this.parameter = parameter;
            setTooltip(Tooltip.create(text("tool_option." + parameter.key + "_hint")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("screen.pupsipaintings.tool_option." + parameter.key,
                    Math.round(value * 100)));
        }

        @Override
        protected void applyValue() {
            int amount = (int) Math.round(value * 100);
            value = amount / 100.0;
            options = parameter == Parameter.TOLERANCE ? new ToolOptions(options.tool(), amount, options.strength())
                    : new ToolOptions(options.tool(), options.tolerance(), amount);
            onChange.accept(options);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (keyCode == InputConstants.KEY_LEFT || keyCode == InputConstants.KEY_RIGHT) {
                double step = keyCode == InputConstants.KEY_LEFT ? -0.01 : 0.01;
                value = Mth.clamp(value + step, 0, 1);
                applyValue();
                updateMessage();
                return true;
            }
            return super.keyPressed(event);
        }
    }
}
