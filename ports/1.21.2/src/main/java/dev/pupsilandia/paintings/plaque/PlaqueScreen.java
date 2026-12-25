package dev.pupsilandia.paintings.plaque;

import static dev.pupsilandia.paintings.plaque.PlaqueText.text;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.pupsilandia.paintings.PaintingFrame;
import dev.pupsilandia.paintings.client.PaintingMenuScreen;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

final class PlaqueScreen extends PaintingMenuScreen {
    private static final int PANEL_WIDTH = 300;
    private static final int EDIT_HEIGHT = 218;
    private static final int READ_HEIGHT = 178;
    private static final int CONFIRM_HEIGHT = 76;
    private static final int PADDING = 12;
    private static final int GAP = 6;
    private static final int BUTTON_HEIGHT = 20;

    private final PlaqueNetwork.Opened plaque;
    private final boolean editing;
    private String draft;
    private int style;
    private boolean confirmingDiscard;
    @Nullable
    private UUID pending;
    private int pendingTicks;
    private Component status = Component.empty();
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private MultiLineEditBox description;
    private Button previous;
    private Button next;
    private Button apply;

    PlaqueScreen(PlaqueNetwork.Opened plaque) {
        super(plaque.revision() == null ? Component.translatable("block.pupsipaintings.painting_plaque") : text("edit"));
        this.plaque = plaque;
        editing = plaque.revision() != null;
        draft = plaque.description();
        style = plaque.style();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, width - 16);
        panelHeight = confirmingDiscard ? CONFIRM_HEIGHT : editing ? EDIT_HEIGHT : READ_HEIGHT;
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int left = panelX + PADDING;
        int right = panelX + panelWidth - PADDING;
        int buttonY = panelY + panelHeight - PADDING - BUTTON_HEIGHT;
        int buttonWidth = (right - left - GAP) / 2;

        if (confirmingDiscard) {
            Button keep = addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.keep_editing"),
                            button -> onClose()).bounds(left, buttonY, buttonWidth, BUTTON_HEIGHT).build());
            addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.discard"),
                            button -> super.onClose()).bounds(right - buttonWidth, buttonY, buttonWidth, BUTTON_HEIGHT).build());
            setInitialFocus(keep);
        } else if (editing) {
            previous = addRenderableWidget(arrow(-1, left, panelY + 53));
            next = addRenderableWidget(arrow(1, right - 94, panelY + 53));
            description = addRenderableWidget(new MultiLineEditBox(font, left, panelY + 96, right - left, 72,
                    text("description_hint"), text("description")));
            description.setCharacterLimit(MuseumPlaque.MAX_DESCRIPTION_LENGTH);
            description.setValue(draft);
            description.setValueListener(value -> draft = value);
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(left, buttonY, buttonWidth, BUTTON_HEIGHT).build());
            apply = addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.placed_lighting.apply"),
                    button -> save()).bounds(right - buttonWidth, buttonY, buttonWidth, BUTTON_HEIGHT).build());
            setSaving(pending != null);
            if (pending == null) {
                setInitialFocus(description);
            }
        } else {
            Button done = addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                    .bounds(right - 58, buttonY, 58, BUTTON_HEIGHT).build());
            setInitialFocus(done);
        }
    }

    private Button arrow(int delta, int x, int y) {
        Component label = text(delta < 0 ? "previous_style" : "next_style");
        return Button.builder(Component.literal(delta < 0 ? "<" : ">"), button -> turnStyle(delta))
                .tooltip(Tooltip.create(label)).createNarration(unused -> label.copy())
                .bounds(x, y, BUTTON_HEIGHT, BUTTON_HEIGHT).build();
    }

    private void turnStyle(int change) {
        style += change;
        if (style < MuseumPlaqueBlock.FIRST_STYLE) {
            style = MuseumPlaqueBlock.LAST_STYLE;
        } else if (style > MuseumPlaqueBlock.LAST_STYLE) {
            style = MuseumPlaqueBlock.FIRST_STYLE;
        }
    }

    private void setSaving(boolean saving) {
        previous.active = !saving;
        next.active = !saving;
        description.active = !saving;
        apply.active = !saving;
        if (saving) {
            setFocused(null);
        }
    }

    private void save() {
        if (pending == null) {
            try {
                pending = PlaqueNetwork.submit(plaque, draft, style);
            } catch (IllegalStateException unavailable) {
                status = text("save_failed");
                return;
            }
            pendingTicks = 0;
            status = text("saving");
            setSaving(true);
        }
    }

    void acceptResult(UUID request, boolean success) {
        if (!request.equals(pending)) {
            return;
        }
        pending = null;
        if (success) {
            super.onClose();
        } else {
            status = text("save_failed");
            setSaving(false);
        }
    }

    @Override
    public void tick() {
        if (pending != null && ++pendingTicks >= 200) {
            status = text("timeout");
            pending = null;
            setSaving(false);
        }
    }

    @Override
    public void onClose() {
        if (pending != null) {
            return;
        }
        if (confirmingDiscard) {
            confirmingDiscard = false;
            rebuildWidgets();
            return;
        }
        if (!draft.equals(plaque.description()) || style != plaque.style()) {
            confirmingDiscard = true;
            rebuildWidgets();
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < panelX || mouseX >= panelX + panelWidth || mouseY < panelY || mouseY >= panelY + panelHeight) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawMenuBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xff20232a);
        graphics.renderOutline(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xff6a707d);
        graphics.drawCenteredString(font, confirmingDiscard ? text("discard_prompt") : title, width / 2,
                panelY + PADDING, 0xffe6e9f1);
        if (!confirmingDiscard) {
            renderPlaqueDetails(graphics);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderPlaqueDetails(GuiGraphics graphics) {
        int contentWidth = panelWidth - 2 * PADDING;
        int left = panelX + PADDING;
        Component heading = PlaqueText.heading(plaque.hasPainting(), plaque.title(), plaque.author());
        if (editing) {
            graphics.drawCenteredString(font, fitLine(heading, contentWidth), width / 2, panelY + 29,
                    PlaqueText.HEADING_COLOR);
            int styleSpace = contentWidth - 114;
            Component styleName = Component.translatable("screen.pupsipaintings.frame." + PaintingFrame.byNetworkId(style).key());
            graphics.drawCenteredString(font, fitLine(text("style", styleName), styleSpace - 8),
                    left + BUTTON_HEIGHT + styleSpace / 2, panelY + 59, 0xffe6e9f1);
            renderStyle(graphics, panelX + panelWidth - PADDING - 35, panelY + 63);
            graphics.drawString(font, text("description"), left, panelY + 83, 0xffe6e9f1);
            graphics.drawString(font, fitLine(status, contentWidth), left, panelY + 174, 0xffbbbfc9);
        } else {
            int y = panelY + 29;
            for (FormattedCharSequence line : font.split(heading, contentWidth)) {
                graphics.drawCenteredString(font, line, width / 2, y, PlaqueText.HEADING_COLOR);
                y += font.lineHeight;
            }
            if (!plaque.description().isBlank()) {
                y += GAP;
                for (FormattedCharSequence line : font.split(Component.literal(plaque.description()), contentWidth)) {
                    graphics.drawString(font, line, left, y, PlaqueText.DESCRIPTION_COLOR);
                    y += font.lineHeight;
                }
            }
        }
    }

    private void renderStyle(GuiGraphics graphics, int x, int y) {
        PoseStack poses = graphics.pose();
        graphics.flush();
        poses.pushPose();
        poses.translate(x, y, 140);
        poses.scale(69, -69, 69);
        poses.mulPose(Axis.YP.rotationDegrees(166));
        poses.translate(-0.5, -0.5, -0.85);
        Lighting.setupForFlatItems();
        try {
            graphics.drawSpecial(buffers -> minecraft.getBlockRenderer().renderSingleBlock(
                    Plaques.BLOCK.get().defaultBlockState().setValue(MuseumPlaqueBlock.STYLE, style),
                    poses, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY));
        } finally {
            Lighting.setupFor3DItems();
            poses.popPose();
        }
    }

    private FormattedCharSequence fitLine(Component component, int maxWidth) {
        if (font.width(component) <= maxWidth) {
            return component.getVisualOrderText();
        }
        FormattedText truncated = font.substrByWidth(component, maxWidth - font.width("…"));
        return Language.getInstance().getVisualOrder(FormattedText.composite(truncated, FormattedText.of("…")));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
