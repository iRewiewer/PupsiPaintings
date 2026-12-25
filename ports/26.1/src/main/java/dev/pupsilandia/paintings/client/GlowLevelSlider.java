package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PaintingLighting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;
import net.minecraft.client.input.KeyEvent;

final class GlowLevelSlider extends AbstractSliderButton {
    static final String CANVAS_LABEL = "screen.pupsipaintings.canvas_brightness";
    static final String EMISSION_LABEL = "screen.pupsipaintings.emitted_light_level";

    private final String labelKey;
    private final IntConsumer onChange;

    GlowLevelSlider(int x, int y, int width, int height, int level, String labelKey, Component hint, IntConsumer onChange) {
        super(x, y, width, height, Component.empty(), level / (double) PaintingLighting.MAX_LEVEL);
        this.labelKey = labelKey;
        this.onChange = onChange;
        setTooltip(Tooltip.create(hint));
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.translatable(labelKey, level()));
    }

    void setEnabled(boolean enabled) {
        active = enabled;
        setAlpha(enabled ? 1 : 0.5F);
    }

    @Override
    protected void applyValue() {
        int level = level();
        value = level / (double) PaintingLighting.MAX_LEVEL;
        onChange.accept(level);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (!active) {
            return false;
        }
        if (keyCode == InputConstants.KEY_LEFT || keyCode == InputConstants.KEY_RIGHT) {
            int step = keyCode == InputConstants.KEY_LEFT ? -1 : 1;
            int next = Mth.clamp(level() + step, 0, PaintingLighting.MAX_LEVEL);
            value = next / (double) PaintingLighting.MAX_LEVEL;
            applyValue();
            updateMessage();
            return true;
        }
        return super.keyPressed(event);
    }

    private int level() {
        return (int) Math.round(value * PaintingLighting.MAX_LEVEL);
    }
}
