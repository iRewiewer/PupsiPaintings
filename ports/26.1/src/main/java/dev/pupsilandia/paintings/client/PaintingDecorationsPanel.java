package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PaintingFrame;
import dev.pupsilandia.paintings.PaintingFrameProfile;
import dev.pupsilandia.paintings.PaintingFrameSize;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingPanels;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.PaintingPlaque.TextPosition;
import dev.pupsilandia.paintings.client.PaintPreviewTexture.Viewport;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class PaintingDecorationsPanel extends PaintingMenuPanel {
    private static final PaintingFrame[] FRAMES = PaintingFrame.values();
    private static final PaintingFrameSize[] FRAME_SIZES = PaintingFrameSize.values();
    private static final TextPosition[] TEXT_POSITIONS = TextPosition.values();
    private static final int PANEL_WIDTH = 560;
    private static final int PANEL_HEIGHT = 298;
    private static final int PADDING = 12;
    private static final int COLUMN_GAP = 12;
    private static final int PREVIEW_INSET = 8;
    private static final int BUTTON_HEIGHT = 20;
    private static final int CONTROL_GAP = 2;
    private static final int TEXT_COLOR = 0xffe6e9f1;

    private final Font font;
    private final int artworkWidth;
    private final int artworkHeight;
    private final Supplier<Identifier> texture;
    private final PaintingPanels panels;
    private final Consumer<Draft> saveDraft;
    private final Runnable close;
    private final PaintCanvasView previewView = new PaintCanvasView();
    private PaintingFrame frameStyle;
    private PaintingFrameSize frameSize;
    private PaintingFrameProfile frameProfile;
    private boolean outsidePicture;
    private String descriptionDraft;
    private int plaqueStyle;
    private TextPosition plaqueTextPosition;
    private int panelIndex;
    private List<AbstractWidget> widgets = List.of();
    private Button framePrevious;
    private Button frameNext;
    private FrameSizeSlider sizeSlider;
    private Button profileButton;
    private Checkbox outsideCheckbox;
    private Button plaquePrevious;
    private Button plaqueNext;
    private Button textPositionButton;
    @Nullable private Button panelButton;
    private MultiLineEditBox description;
    private Button back;
    private int x;
    private int y;
    private int panelWidth;
    private int panelHeight;
    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;
    private int controlsX;
    private int controlsWidth;
    private boolean panningPreview;

    PaintingDecorationsPanel(Font font, int width, int height, PaintingFraming framing, PaintingPlaque plaque,
                             int artworkWidth, int artworkHeight, Supplier<Identifier> texture,
                             PaintingPanels panels, int plaquePanel, Consumer<Draft> saveDraft, Runnable close) {
        this.font = font;
        this.artworkWidth = artworkWidth;
        this.artworkHeight = artworkHeight;
        this.texture = texture;
        this.panels = panels;
        this.panelIndex = Mth.clamp(plaquePanel, 0, panels.count() - 1);
        this.saveDraft = saveDraft;
        this.close = close;
        frameStyle = framing.style();
        frameSize = framing.size();
        frameProfile = framing.profile();
        outsidePicture = framing.outside();
        plaqueStyle = plaque.style();
        descriptionDraft = plaque.description();
        plaqueTextPosition = plaque.enabled() ? plaque.textPosition() : TextPosition.CENTER;
        resize(width, height);
    }

    void resize(int width, int height) {
        GuiEventListener focusedWidget = getFocused();
        int focusIndex = focusedWidget == null ? 0 : Math.max(0, widgets.indexOf(focusedWidget));
        setFocused(null);
        setDragging(false);
        panningPreview = false;

        panelWidth = Math.max(1, Math.min(PANEL_WIDTH, width - 16));
        panelHeight = Math.max(1, Math.min(PANEL_HEIGHT, height - 16));
        x = (width - panelWidth) / 2;
        y = (height - panelHeight) / 2;
        int contentWidth = Math.max(1, panelWidth - 2 * PADDING);
        int right = x + panelWidth - PADDING;
        controlsWidth = Math.min(214, Math.max(contentWidth / 2, Math.min(148, contentWidth * 2 / 3)));
        controlsX = right - controlsWidth;
        previewX = x + PADDING;
        previewY = y + 25;
        previewWidth = controlsX - COLUMN_GAP - previewX;
        int backY = y + panelHeight - PADDING - BUTTON_HEIGHT;
        previewHeight = backY - 5 - previewY;

        int frameY = previewY + 11;
        framePrevious = arrow(-1, controlsX, frameY, frameText("previous"), this::turnFrame);
        frameNext = arrow(1, right - BUTTON_HEIGHT, frameY, frameText("next"), this::turnFrame);
        int frameOptionsY = frameY + BUTTON_HEIGHT + CONTROL_GAP;
        int sizeWidth = (controlsWidth - CONTROL_GAP) / 2;
        int profileX = controlsX + sizeWidth + CONTROL_GAP;
        int profileWidth = right - profileX;
        sizeSlider = new FrameSizeSlider(controlsX, frameOptionsY, sizeWidth);
        profileButton = Button.builder(profileLabel(profileWidth), button -> toggleProfile())
                .bounds(profileX, frameOptionsY, profileWidth, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(frameText("profile_hint"))).build();
        outsideCheckbox = PaintingCheckboxes.create(font, controlsX, sizeSlider.getY() + BUTTON_HEIGHT + CONTROL_GAP,
                controlsWidth, BUTTON_HEIGHT, frameText("outside"), outsidePicture, checked -> outsidePicture = checked);
        outsideCheckbox.setTooltip(Tooltip.create(frameText("outside_hint")));

        int plaqueY = outsideCheckbox.getY() + BUTTON_HEIGHT + 16;
        plaquePrevious = arrow(-1, controlsX, plaqueY, plaqueText("previous_style"), this::turnPlaque);
        plaqueNext = arrow(1, right - BUTTON_HEIGHT, plaqueY, plaqueText("next_style"), this::turnPlaque);
        List<AbstractWidget> controls = new ArrayList<>(List.of(framePrevious, frameNext, sizeSlider, profileButton, outsideCheckbox,
                plaquePrevious, plaqueNext));
        boolean split = panels.count() > 1;
        int plaqueOptionsY = plaqueY + BUTTON_HEIGHT + CONTROL_GAP;
        int textPositionWidth = split ? (controlsWidth - CONTROL_GAP) / 2 : controlsWidth;
        textPositionButton = Button.builder(textPositionLabel(), button -> turnTextPosition(1))
                .bounds(controlsX, plaqueOptionsY, textPositionWidth, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(text("text_position_hint"))).build();
        controls.add(textPositionButton);
        if (split) {
            int panelX = controlsX + textPositionWidth + CONTROL_GAP;
            panelButton = Button.builder(panelLabel(), button -> {
                panelIndex = (panelIndex + 1) % panels.count();
                button.setMessage(panelLabel());
            }).bounds(panelX, plaqueOptionsY, right - panelX, BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(text("panel_hint"))).build();
            controls.add(panelButton);
        }
        int descriptionY = plaqueOptionsY + BUTTON_HEIGHT + 13;
        // MultiLineEditBox draws its character counter four pixels below the box.
        int descriptionHeight = Math.max(14, y + panelHeight - 22 - descriptionY);
        description = MultiLineEditBox.builder().setX(controlsX).setY(descriptionY)
                .setPlaceholder(plaqueText("description_hint"))
                .build(font, controlsWidth, descriptionHeight, plaqueText("description"));
        description.setCharacterLimit(PaintingPlaque.MAX_DESCRIPTION_LENGTH);
        description.setValue(descriptionDraft);
        description.setValueListener(value -> descriptionDraft = value);
        controls.add(description);

        back = Button.builder(text("back"), button -> onClose())
                .bounds(previewX, backY, 66, BUTTON_HEIGHT).build();
        controls.add(back);
        widgets = List.copyOf(controls);
        updateFrameControls();
        updatePlaqueControls();
        AbstractWidget focused = widgets.get(focusIndex);
        setFocused(focused.visible && focused.active ? focused : framePrevious);
    }

    private Button arrow(int change, int x, int y, Component label, IntConsumer turn) {
        return Button.builder(Component.literal(change < 0 ? "‹" : "›"), button -> turn.accept(change))
                .tooltip(Tooltip.create(label)).createNarration(unused -> label.copy())
                .bounds(x, y, BUTTON_HEIGHT, BUTTON_HEIGHT).build();
    }

    private void turnFrame(int change) {
        frameStyle = FRAMES[Math.floorMod(frameStyle.ordinal() + change, FRAMES.length)];
        updateFrameControls();
    }

    private void toggleProfile() {
        frameProfile = frameProfile == PaintingFrameProfile.WAVE ? PaintingFrameProfile.FLAT : PaintingFrameProfile.WAVE;
        profileButton.setMessage(profileLabel(profileButton.getWidth()));
    }

    private Component profileLabel(int width) {
        Component name = frameText("profile_" + frameProfile.key());
        return fitFrameOption("profile", name, width);
    }

    private Component fitFrameOption(String key, Component value, int width) {
        Component label = Component.translatable("screen.pupsipaintings.frame." + key, value);
        return font.width(label) <= width - 8 ? label : value;
    }

    private void updateFrameControls() {
        boolean enabled = frameStyle != PaintingFrame.NONE;
        sizeSlider.active = enabled;
        sizeSlider.setAlpha(enabled ? 1 : 0.5F);
        profileButton.active = enabled;
        outsideCheckbox.active = enabled;
        outsideCheckbox.setAlpha(enabled ? 1 : 0.5F);
        if (!enabled && (getFocused() == sizeSlider || getFocused() == profileButton || getFocused() == outsideCheckbox)) {
            setFocused(null);
        }
    }

    private void turnPlaque(int change) {
        plaqueStyle = Math.floorMod(plaqueStyle + change, PaintingPlaque.MAX_STYLE + 1);
        updatePlaqueControls();
    }

    private void updatePlaqueControls() {
        boolean enabled = plaqueStyle > 0;
        textPositionButton.active = enabled;
        textPositionButton.visible = enabled;
        description.active = enabled;
        description.visible = enabled;
        if (panelButton != null) {
            panelButton.active = enabled;
            panelButton.visible = enabled;
        }
        if (!enabled && (getFocused() == textPositionButton || getFocused() == description
                || (panelButton != null && getFocused() == panelButton))) {
            setFocused(null);
        }
    }

    private void turnTextPosition(int change) {
        plaqueTextPosition = TEXT_POSITIONS[Math.floorMod(plaqueTextPosition.ordinal() + change, TEXT_POSITIONS.length)];
        textPositionButton.setMessage(textPositionLabel());
    }

    private Component textPositionLabel() {
        return text("text_position", text("text_position." + plaqueTextPosition.key()));
    }

    private Component panelLabel() {
        return text("panel", panelIndex + 1);
    }

    private PaintingFraming framing() {
        return new PaintingFraming(frameStyle, outsidePicture, frameSize, frameProfile);
    }

    private PaintingPlaque plaque() {
        return plaqueStyle == 0 ? PaintingPlaque.NONE : new PaintingPlaque(plaqueStyle, descriptionDraft, plaqueTextPosition);
    }

    void onClose() {
        saveDraft.accept(new Draft(framing(), plaque(), panelIndex));
        close.run();
    }

    void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xff20232a);
        PaintingGuiOutline.draw(graphics, x, y, panelWidth, panelHeight, 0xff6a707d);
        graphics.centeredText(font, text("title"), x + panelWidth / 2, y + 9, TEXT_COLOR);
        renderPreview(graphics);

        graphics.text(font, text("frame"), controlsX, framePrevious.getY() - 11, TEXT_COLOR);
        renderStyleName(graphics, framePrevious.getY(), frameText(frameStyle.key()));
        graphics.text(font, text("plaque"), controlsX, plaquePrevious.getY() - 11, TEXT_COLOR);
        Component plaqueName = plaqueStyle == 0 ? text("no_plaque")
                : frameText(PaintingFrame.byNetworkId(plaqueStyle).key());
        renderStyleName(graphics, plaquePrevious.getY(), plaqueName);
        if (plaqueStyle > 0) {
            graphics.text(font, plaqueText("description"), controlsX, description.getY() - 11, TEXT_COLOR);
        }
        for (AbstractWidget widget : widgets) {
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void renderPreview(GuiGraphicsExtractor graphics) {
        graphics.fill(previewX, previewY, previewX + previewWidth, previewY + previewHeight, 0xff15171c);
        PaintingGuiOutline.draw(graphics, previewX, previewY, previewWidth, previewHeight, 0xff414753);
        Viewport clip = previewClip();
        if (clip.width() <= 0 || clip.height() <= 0) {
            return;
        }
        var region = previewRegion();
        PaintingFraming framing = framing();
        PaintingPlaque plaque = plaque();
        Viewport fitted = PaintingFrameRenderer.fittedPreview(clip, region.width(), region.height(), framing, plaque);
        Viewport viewport = previewView.viewport(fitted, clip, guiScale());
        PaintingFrameRenderer.renderPreview(graphics, clip, viewport, region.width(), region.height(),
                framing, plaque, texture.get(), region.u0(), region.v0(), region.u1(), region.v1());
    }

    private Viewport previewClip() {
        return new Viewport(previewX + PREVIEW_INSET, previewY + PREVIEW_INSET,
                previewWidth - 2 * PREVIEW_INSET, previewHeight - 2 * PREVIEW_INSET);
    }

    private PaintingPreviewRegion previewRegion() {
        return PaintingPreviewRegion.forPanel(artworkWidth, artworkHeight, panels, panelIndex);
    }

    private Viewport fittedPreview(Viewport clip) {
        var region = previewRegion();
        return PaintingFrameRenderer.fittedPreview(clip, region.width(), region.height(), framing(), plaque());
    }

    private static double guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    private void renderStyleName(GuiGraphicsExtractor graphics, int rowY, Component style) {
        int maxWidth = controlsWidth - 2 * BUTTON_HEIGHT - 8;
        String label = style.getString();
        int ellipsisWidth = font.width("…");
        if (maxWidth < ellipsisWidth) {
            return;
        }
        if (font.width(label) > maxWidth) {
            label = font.plainSubstrByWidth(label, maxWidth - ellipsisWidth) + "…";
        }
        graphics.centeredText(font, label, controlsX + controlsWidth / 2, rowY + 6, TEXT_COLOR);
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return widgets;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (mouseX < x || mouseY < y || mouseX >= x + panelWidth || mouseY >= y + panelHeight) {
            onClose();
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT && previewClip().contains(mouseX, mouseY)) {
            panningPreview = true;
        } else {
            super.mouseClicked(event, doubleClick);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        int button = event.button();
        if (panningPreview && button == InputConstants.MOUSE_BUTTON_RIGHT) {
            Viewport clip = previewClip();
            previewView.pan(dx, dy, fittedPreview(clip), clip, guiScale());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int button = event.button();
        if (panningPreview && button == InputConstants.MOUSE_BUTTON_RIGHT) {
            panningPreview = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        Viewport clip = previewClip();
        if ((horizontalDelta == 0 || verticalDelta != 0) && clip.contains(mouseX, mouseY)) {
            double step = PaintClientSettings.zoomMultiplier();
            previewView.zoom(verticalDelta, step, mouseX, mouseY, fittedPreview(clip), clip, guiScale());
            return true;
        }
        return super.onMenuScroll(mouseX, mouseY, horizontalDelta, verticalDelta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (keyCode == InputConstants.KEY_LEFT || keyCode == InputConstants.KEY_RIGHT) {
            int change = keyCode == InputConstants.KEY_LEFT ? -1 : 1;
            if (getFocused() == framePrevious || getFocused() == frameNext) {
                turnFrame(change);
                return true;
            }
            if (getFocused() == profileButton && profileButton.active) {
                toggleProfile();
                return true;
            }
            if (getFocused() == plaquePrevious || getFocused() == plaqueNext) {
                turnPlaque(change);
                return true;
            }
            if (getFocused() == textPositionButton && textPositionButton.active) {
                turnTextPosition(change);
                return true;
            }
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

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.pupsipaintings.decorations." + key, args);
    }

    private static Component frameText(String key) {
        return Component.translatable("screen.pupsipaintings.frame." + key);
    }

    private static Component plaqueText(String key) {
        return Component.translatable("screen.pupsipaintings.plaque." + key);
    }

    private final class FrameSizeSlider extends AbstractSliderButton {
        FrameSizeSlider(int x, int y, int width) {
            super(x, y, width, BUTTON_HEIGHT, Component.empty(), sliderPosition(frameSize.ordinal()));
            setTooltip(Tooltip.create(frameText("size_hint")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            String label = switch (frameSize) {
                case THIN -> "size_thin";
                case STANDARD -> "size_standard";
                case WIDE -> "size_wide";
            };
            setMessage(fitFrameOption("size", frameText(label), getWidth()));
        }

        @Override
        protected void applyValue() {
            chooseStep((int) Math.round(value * (FRAME_SIZES.length - 1)));
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (keyCode == InputConstants.KEY_LEFT || keyCode == InputConstants.KEY_RIGHT) {
                chooseStep(frameSize.ordinal() + (keyCode == InputConstants.KEY_LEFT ? -1 : 1));
                return true;
            }
            return super.keyPressed(event);
        }

        private void chooseStep(int requested) {
            int step = Mth.clamp(requested, 0, FRAME_SIZES.length - 1);
            frameSize = FRAME_SIZES[step];
            value = sliderPosition(step);
            updateMessage();
        }
    }

    private static double sliderPosition(int step) {
        return (double) step / (FRAME_SIZES.length - 1);
    }

    record Draft(PaintingFraming framing, PaintingPlaque plaque, int panelIndex) {
    }
}
