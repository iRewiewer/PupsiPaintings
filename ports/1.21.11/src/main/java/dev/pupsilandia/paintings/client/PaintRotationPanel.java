package dev.pupsilandia.paintings.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.util.Mth;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Consumer;

final class PaintRotationPanel extends PaintEditorPanel {
    private final PaintDocument document;
    private final PaintPreviewTexture texture;
    private final Runnable onChange;
    private final Runnable onApply;
    private final Consumer<String> retainDraft;
    private String angleText;
    private EditBox angleField;
    private AngleSlider slider;
    private Button applyButton;

    PaintRotationPanel(Font font, int width, int height, PaintDocument document, PaintPreviewTexture texture,
                       String angleText, Runnable onChange, Runnable onApply, Consumer<String> retainDraft, Runnable onClose) {
        super(font, text("editor_rotation"), onClose);
        this.document = document;
        this.texture = texture;
        this.angleText = angleText;
        this.onChange = onChange;
        this.onApply = onApply;
        this.retainDraft = retainDraft;
        resize(width, height);
        angleEdited(angleText);
    }

    @Override
    void resize(int width, int height) {
        setBounds(width, height, 298, 218);
        int left = x + PADDING;
        int right = x + panelWidth - PADDING;
        int fieldWidth = 68;
        int controlsY = y + panelHeight - 60;
        angleField = new EditBox(font, left, controlsY, fieldWidth, BUTTON_HEIGHT, text("rotation_angle"));
        angleField.setMaxLength(14);
        angleField.setFilter(value -> value.matches("[-+]?[0-9]{0,6}(?:[.,][0-9]{0,6})?"));
        angleField.setValue(angleText);
        angleField.setTooltip(Tooltip.create(text("rotation_angle_hint")));
        angleField.setResponder(this::angleEdited);
        slider = new AngleSlider(left + fieldWidth + GAP, controlsY, right - left - fieldWidth - GAP);
        double angle = parseAngle(angleText);
        slider.setAngle(Double.isFinite(angle) ? angle : 0);

        int buttonWidth = (right - left - GAP) / 2;
        int footerY = y + panelHeight - PADDING - BUTTON_HEIGHT;
        Button cancel = Button.builder(Component.translatable("gui.cancel"), button -> close())
                .bounds(left, footerY, buttonWidth, BUTTON_HEIGHT).build();
        applyButton = Button.builder(text("rotation_apply"), button -> onApply.run())
                .bounds(right - buttonWidth, footerY, buttonWidth, BUTTON_HEIGHT).build();
        updateValidation(Double.isFinite(angle));
        setWidgets(List.of(angleField, slider, cancel, applyButton));
    }

    void tick() {
        PaintingWidgetInput.tickCaret(angleField);
    }

    @Override
    void outsideClicked() {
        retainDraft.accept(angleText);
        close();
    }

    @Override
    void renderContents(GuiGraphics graphics) {
        int left = x + PADDING;
        int top = y + 28;
        int width = panelWidth - 2 * PADDING;
        int height = panelHeight - 104;
        graphics.fill(left, top, left + width, top + height, 0xff15171c);
        PaintPreviewTexture.Viewport fitted = PaintPreviewTexture.fit(left + 4, top + 4, width - 8, height - 8,
                document.width(), document.height(), Minecraft.getInstance().getWindow().getGuiScale());
        int imageX = Mth.floor(fitted.x());
        int imageY = Mth.floor(fitted.y());
        CrayonColorPicker.drawCheckerboard(graphics, imageX, imageY,
                Mth.ceil(fitted.x() + fitted.width()) - imageX, Mth.ceil(fitted.y() + fitted.height()) - imageY);
        texture.draw(graphics, fitted);
        PaintSelectionOutline.draw(graphics, fitted, fitted, document.width(), document.height(), document.selection(),
                Util.getMillis());
        graphics.drawString(font, text("rotation_angle"), left, y + panelHeight - 71, 0xffd7dbe0);
    }

    private void angleEdited(String value) {
        angleText = value;
        double angle = parseAngle(value);
        boolean valid = Double.isFinite(angle);
        updateValidation(valid);
        if (valid) {
            slider.setAngle(angle);
            if (document.previewRotation(angle)) {
                onChange.run();
            }
        }
    }

    private void updateValidation(boolean valid) {
        applyButton.active = valid;
        angleField.setTextColor(valid ? 0xffe6e9f1 : 0xffffa196);
    }

    private static double parseAngle(String text) {
        try {
            return Double.parseDouble(text.replace(',', '.'));
        } catch (NumberFormatException ignored) {
            return Double.NaN;
        }
    }

    private static String formatAngle(double angle) {
        double rounded = Math.round(angle * 10) / 10.0;
        return BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString();
    }

    private final class AngleSlider extends AbstractSliderButton {
        private AngleSlider(int x, int y, int width) {
            super(x, y, width, BUTTON_HEIGHT, Component.empty(), 0.5);
        }

        private void setAngle(double angle) {
            value = (Math.IEEEremainder(angle, 360) + 180) / 360;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("screen.pupsipaintings.rotation_degrees", formatAngle(value * 360 - 180)));
        }

        @Override
        protected void applyValue() {
            angleField.setValue(formatAngle(value * 360 - 180));
        }
    }
}
