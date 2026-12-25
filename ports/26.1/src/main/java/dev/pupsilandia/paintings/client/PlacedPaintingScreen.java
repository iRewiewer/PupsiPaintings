package dev.pupsilandia.paintings.client;

import com.mojang.logging.LogUtils;
import dev.pupsilandia.paintings.PaintNetwork;
import dev.pupsilandia.paintings.PaintNetwork.AppearanceStatus;
import dev.pupsilandia.paintings.PaintNetwork.DisplaySettings;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PaintingOffset;
import dev.pupsilandia.paintings.PaintingPanels;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.entity.CustomPainting;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.slf4j.Logger;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

public final class PlacedPaintingScreen extends PaintingMenuScreen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PANEL_WIDTH = 250;
    private static final int EDITOR_HEIGHT = 186;
    private static final int CONFIRMATION_HEIGHT = 76;
    private static final int PADDING = 12;
    private static final int GAP = 6;
    private static final int BUTTON_HEIGHT = 20;

    private final CustomPainting painting;
    private final UUID editId;
    private final DisplaySettings original;
    private PaintingFraming framing;
    private PaintingPlaque plaque;
    private PaintingOffset offset;
    private boolean glow;
    private int canvasLevel;
    private int emissionLevel;
    private boolean confirmingDiscard;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private GlowLevelSlider canvasSlider;
    private GlowLevelSlider emissionSlider;
    private Button decorationsButton;
    @Nullable private PaintingDecorationsPanel decorations;
    @Nullable private UUID pendingRequest;
    @Nullable private Component notice;
    private long replyDeadline;
    private boolean saved;
    private boolean expired;

    private PlacedPaintingScreen(CustomPainting painting, UUID editId, DisplaySettings original) {
        super(text("title"));
        this.painting = painting;
        this.editId = editId;
        this.original = original;
        framing = original.framing();
        plaque = original.plaque();
        offset = original.offset();
        glow = original.lighting().glow();
        PaintingLighting glowDraft = glow ? original.lighting() : PaintClientSettings.glowDefaults();
        canvasLevel = glowDraft.level();
        emissionLevel = glowDraft.emissionLevel();
    }

    public static void open(CustomPainting painting, UUID editId, DisplaySettings original) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            PaintingScreens.open(client, new PlacedPaintingScreen(painting, editId, original));
        }
    }

    @Nullable
    PaintingOffset previewOffset(CustomPainting target) {
        return painting == target ? offset : null;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, width - 16);
        panelHeight = confirmingDiscard ? CONFIRMATION_HEIGHT : EDITOR_HEIGHT;
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int left = panelX + PADDING;
        int right = panelX + panelWidth - PADDING;

        if (confirmingDiscard) {
            addConfirmationButtons(left, right);
            return;
        }

        int modeWidth = 100;
        Button mode = addRenderableWidget(Button.builder(Component.empty(), button -> {
            glow = !glow;
            updateMode(button);
        }).bounds(right - modeWidth, panelY + 31, modeWidth, BUTTON_HEIGHT).build());
        mode.active = !isSaving();
        canvasSlider = addRenderableWidget(new GlowLevelSlider(left, panelY + 56, right - left, BUTTON_HEIGHT, canvasLevel,
                GlowLevelSlider.CANVAS_LABEL, text("level_hint"), value -> canvasLevel = value));
        emissionSlider = addRenderableWidget(new GlowLevelSlider(left, panelY + 81, right - left, BUTTON_HEIGHT, emissionLevel,
                GlowLevelSlider.EMISSION_LABEL, text("emission_level_hint"), value -> emissionLevel = value));
        updateMode(mode);

        int actionWidth = (right - left - GAP) / 2;
        Button position = addRenderableWidget(Button.builder(text("position"), button -> openPosition())
                .bounds(left, panelY + 106, actionWidth, BUTTON_HEIGHT).build());
        decorationsButton = addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.decorations.title"),
                button -> openDecorations()).bounds(right - actionWidth, panelY + 106, actionWidth, BUTTON_HEIGHT).build());
        position.active = !isSaving();
        decorationsButton.active = !isSaving();

        int actionY = panelY + panelHeight - PADDING - BUTTON_HEIGHT;
        Button cancel = addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(left, actionY, actionWidth, BUTTON_HEIGHT).build());
        Button apply = addRenderableWidget(Button.builder(text(isSaving() ? "saving" : "apply"), button -> apply())
                .bounds(right - actionWidth, actionY, actionWidth, BUTTON_HEIGHT).build());
        cancel.active = !isSaving();
        apply.active = !isSaving() && !expired;
        setInitialFocus(mode);
        if (decorations != null) {
            decorations.resize(width, height);
        }
    }

    private void openPosition() {
        PaintingScreens.open(minecraft, new PaintingPositionScreen(this, painting, () -> offset, selection -> {
            offset = selection;
            if (!expired) {
                notice = null;
            }
        }));
    }

    private void openDecorations() {
        setFocused(null);
        decorations = new PaintingDecorationsPanel(font, width, height, framing, plaque, painting.getWidth(),
                painting.getHeight(), () -> PaintingsTextures.get(painting), PaintingPanels.SINGLE, 0, selection -> {
                    framing = selection.framing();
                    plaque = selection.plaque();
                }, this::closeDecorations);
    }

    private void closeDecorations() {
        decorations = null;
        setInitialFocus(decorationsButton);
    }

    private void updateMode(Button mode) {
        mode.setMessage(Component.translatable(glow ? "screen.pupsipaintings.lighting_glow" : "screen.pupsipaintings.lighting_normal"));
        mode.setTooltip(Tooltip.create(text(glow ? "glow_hint" : "normal_hint")));
        canvasSlider.setEnabled(glow && !isSaving());
        emissionSlider.setEnabled(glow && !isSaving());
    }

    private void addConfirmationButtons(int left, int right) {
        int actionY = panelY + panelHeight - PADDING - BUTTON_HEIGHT;
        int actionWidth = (right - left - GAP) / 2;
        Button keepEditing = addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.keep_editing"),
                        button -> onClose()).bounds(left, actionY, actionWidth, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.discard"), button -> super.onClose())
                .bounds(right - actionWidth, actionY, actionWidth, BUTTON_HEIGHT).build());
        setInitialFocus(keepEditing);
    }

    private DisplaySettings draft() {
        PaintingLighting lighting = glow ? new PaintingLighting(true, canvasLevel, emissionLevel) : PaintingLighting.NORMAL;
        return new DisplaySettings(lighting, framing, offset, plaque);
    }

    private void apply() {
        pendingRequest = UUID.randomUUID();
        replyDeadline = Util.getMillis() + 8_000;
        notice = null;
        try {
            if (!PaintNetwork.updateAppearance(editId, pendingRequest, draft())) {
                finishApply(pendingRequest, AppearanceStatus.EXPIRED);
            }
        } catch (RuntimeException error) {
            LOGGER.warn("Could not send PupsiPaintings appearance edit", error);
            finishApply(pendingRequest, AppearanceStatus.EXPIRED);
        }
        rebuildWidgets();
    }

    public void finishApply(UUID request, AppearanceStatus status) {
        if (!request.equals(pendingRequest)) {
            return;
        }
        pendingRequest = null;
        switch (status) {
            case SAVED -> {
                saved = true;
                // Keep the draft in view until the entity's synchronized position arrives.
                replyDeadline = Util.getMillis() + 1_000;
            }
            case BLOCKED -> notice = text("offset_blocked");
            case EXPIRED -> {
                expired = true;
                notice = text("edit_expired");
            }
        }
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (saved && (painting.offset().equals(offset) || Util.getMillis() >= replyDeadline)) {
            super.onClose();
        } else if (pendingRequest != null && Util.getMillis() >= replyDeadline) {
            pendingRequest = null;
            notice = text("save_timeout");
            rebuildWidgets();
        }
    }

    private boolean isSaving() {
        return saved || pendingRequest != null;
    }

    @Override
    public void onClose() {
        if (decorations != null) {
            decorations.onClose();
        } else if (isSaving()) {
            return;
        } else if (confirmingDiscard) {
            confirmingDiscard = false;
            rebuildWidgets();
        } else if (draft().equals(original)) {
            super.onClose();
        } else {
            confirmingDiscard = true;
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (decorations != null) {
            decorations.mouseClicked(event, doubleClick);
            return true;
        }
        if (mouseX < panelX || mouseX >= panelX + panelWidth || mouseY < panelY || mouseY >= panelY + panelHeight) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return decorations != null ? decorations.mouseReleased(event) : super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return decorations != null ? decorations.mouseDragged(event, dx, dy)
                : super.mouseDragged(event, dx, dy);
    }

    @Override
    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        return decorations != null ? PaintingWidgetInput.scroll(decorations, mouseX, mouseY, horizontalDelta, verticalDelta)
                : super.onMenuScroll(mouseX, mouseY, horizontalDelta, verticalDelta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return decorations != null ? decorations.keyPressed(event) : super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return decorations != null ? decorations.charTyped(event) : super.charTyped(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawMenuBackground(graphics, mouseX, mouseY, partialTick);
        if (decorations != null) {
            decorations.extractRenderState(graphics, mouseX, mouseY, partialTick);
            return;
        }
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xff20232a);
        PaintingGuiOutline.draw(graphics, panelX, panelY, panelWidth, panelHeight, 0xff6a707d);
        Component heading = confirmingDiscard ? text("discard_prompt") : title;
        graphics.centeredText(font, heading, panelX + panelWidth / 2, panelY + PADDING, 0xffe6e9f1);
        if (!confirmingDiscard) {
            graphics.text(font, text("mode"), panelX + PADDING, panelY + 37, 0xffe6e9f1);
            if (notice != null) {
                int y = panelY + 131;
                for (FormattedCharSequence line : font.split(notice, panelWidth - 2 * PADDING)) {
                    graphics.centeredText(font, line, panelX + panelWidth / 2, y, 0xffffb0a0);
                    y += font.lineHeight;
                }
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component text(String key) {
        return Component.translatable("screen.pupsipaintings.placed_lighting." + key);
    }
}
