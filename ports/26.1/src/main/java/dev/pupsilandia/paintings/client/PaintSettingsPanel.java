package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PaintingLighting;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class PaintSettingsPanel extends AbstractContainerEventHandler {
    private static final int PANEL_WIDTH = 250;
    private static final int PANEL_HEIGHT = 171;
    private static final int PADDING = 12;
    private static final int BUTTON_HEIGHT = 20;
    private static final List<Integer> ZOOM_STEPS = IntStream.rangeClosed(1,
                    PaintClientSettings.MAX_ZOOM_STEP_PERCENT / PaintClientSettings.ZOOM_STEP_INCREMENT)
            .map(step -> step * PaintClientSettings.ZOOM_STEP_INCREMENT).boxed().toList();

    private final Font font;
    private final Consumer<Boolean> onChange;
    private final Runnable onClose;
    @Nullable
    private final Consumer<PaintingLighting> onHeldGlowChange;
    private boolean remember;
    private int glowLevel;
    private int glowEmissionLevel;
    private int zoomStepPercent;
    private int x;
    private int y;
    private int panelWidth;
    private List<AbstractWidget> widgets = List.of();

    PaintSettingsPanel(Font font, int width, int height, boolean remember, Consumer<Boolean> onChange, Runnable onClose) {
        this(font, width, height, remember, onChange, onClose, PaintClientSettings.glowDefaults(), null);
    }

    PaintSettingsPanel(Font font, int width, int height, boolean remember, Consumer<Boolean> onChange, Runnable onClose,
                       PaintingLighting glow, @Nullable Consumer<PaintingLighting> onHeldGlowChange) {
        this.font = font;
        this.remember = remember;
        this.onChange = onChange;
        this.onClose = onClose;
        this.onHeldGlowChange = onHeldGlowChange;
        glowLevel = glow.level();
        glowEmissionLevel = glow.emissionLevel();
        zoomStepPercent = PaintClientSettings.zoomStepPercent();
        resize(width, height);
    }

    void resize(int width, int height) {
        GuiEventListener focused = getFocused();
        int focusIndex = focused == null ? 0 : Math.max(0, widgets.indexOf(focused));
        setFocused(null);
        setDragging(false);

        panelWidth = Math.min(PANEL_WIDTH, width - 16);
        x = (width - panelWidth) / 2;
        y = (height - PANEL_HEIGHT) / 2;
        int controlWidth = panelWidth - 2 * PADDING;
        Checkbox rememberColors = PaintingCheckboxes.create(font, x + PADDING, y + 32, controlWidth, BUTTON_HEIGHT,
                Component.translatable("screen.pupsipaintings.settings.remember_colors"), remember, checked -> {
                    remember = checked;
                    onChange.accept(checked);
                });
        rememberColors.setTooltip(Tooltip.create(Component.translatable("screen.pupsipaintings.settings.remember_colors_hint")));

        String lightingHints = onHeldGlowChange == null ? "screen.pupsipaintings.settings.glow_"
                : "screen.pupsipaintings.placed_lighting.";
        GlowLevelSlider canvas = new GlowLevelSlider(x + PADDING, y + 57, controlWidth, BUTTON_HEIGHT, glowLevel,
                GlowLevelSlider.CANVAS_LABEL, Component.translatable(lightingHints + "level_hint"),
                value -> glowLevel = value);
        GlowLevelSlider emission = new GlowLevelSlider(x + PADDING, y + 82, controlWidth, BUTTON_HEIGHT, glowEmissionLevel,
                GlowLevelSlider.EMISSION_LABEL, Component.translatable(lightingHints + "emission_level_hint"),
                value -> glowEmissionLevel = value);
        CycleButton<Integer> zoomStep = CycleButton.<Integer>builder(
                        step -> Component.translatable("screen.pupsipaintings.settings.zoom_step_percent", step),
                        zoomStepPercent)
                .withValues(ZOOM_STEPS)
                .withTooltip(step -> Tooltip.create(Component.translatable("screen.pupsipaintings.settings.zoom_step_hint")))
                .create(x + PADDING, y + 107, controlWidth, BUTTON_HEIGHT,
                        Component.translatable("screen.pupsipaintings.settings.zoom_step"),
                        (button, step) -> zoomStepPercent = step);

        int doneWidth = 72;
        Button done = Button.builder(Component.translatable("gui.done"), button -> onClose.run())
                .bounds(x + panelWidth - PADDING - doneWidth, y + PANEL_HEIGHT - PADDING - BUTTON_HEIGHT,
                        doneWidth, BUTTON_HEIGHT).build();
        widgets = List.of(rememberColors, canvas, emission, zoomStep, done);
        setFocused(widgets.get(focusIndex));
    }

    void saveSettings() {
        if (onHeldGlowChange == null) {
            PaintClientSettings.setEditorDefaults(glowLevel, glowEmissionLevel, zoomStepPercent);
        } else {
            PaintingLighting defaults = PaintClientSettings.glowDefaults();
            PaintClientSettings.setEditorDefaults(defaults.level(), defaults.emissionLevel(), zoomStepPercent);
            onHeldGlowChange.accept(new PaintingLighting(true, glowLevel, glowEmissionLevel));
        }
    }

    void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(x, y, x + panelWidth, y + PANEL_HEIGHT, 0xff20232a);
        PaintingGuiOutline.draw(graphics, x, y, panelWidth, PANEL_HEIGHT, 0xff6a707d);
        graphics.centeredText(font, Component.translatable("screen.pupsipaintings.settings"),
                x + panelWidth / 2, y + PADDING, 0xffe6e9f1);
        for (AbstractWidget widget : widgets) {
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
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
        if (mouseX < x || mouseX >= x + panelWidth || mouseY < y || mouseY >= y + PANEL_HEIGHT) {
            onClose.run();
        } else {
            super.mouseClicked(event, doubleClick);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            onClose.run();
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
        return super.keyPressed(event);
    }

}
