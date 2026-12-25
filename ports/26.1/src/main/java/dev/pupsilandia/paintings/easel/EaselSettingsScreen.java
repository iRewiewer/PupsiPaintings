package dev.pupsilandia.paintings.easel;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.client.PaintingScreens;
import dev.pupsilandia.paintings.client.PaintingGuiOutline;
import com.mojang.logging.LogUtils;
import dev.pupsilandia.paintings.client.PaintingMenuScreen;
import dev.pupsilandia.paintings.easel.EaselNetwork.TiltStatus;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

public final class EaselSettingsScreen extends PaintingMenuScreen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PANEL_WIDTH = 244;
    private static final int PANEL_HEIGHT = 84;
    private static final int CONFIRMATION_HEIGHT = 66;
    private static final int NOTICE_HEIGHT = 24;
    private static final int PADDING = 10;
    private static final int GAP = 6;
    private static final int BUTTON_HEIGHT = 20;

    private final EaselEntity easel;
    private final int initialTilt;
    private int tilt;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private boolean confirmingDiscard;
    @Nullable private UUID pendingRequest;
    @Nullable private Component notice;
    private long replyDeadline;
    private boolean saved;
    private boolean expired;

    EaselSettingsScreen(EaselEntity easel, int tilt) {
        super(text("title"));
        this.easel = easel;
        this.initialTilt = Mth.clamp(tilt, 0, EaselEntity.MAX_TILT);
        this.tilt = initialTilt;
    }

    public static int tiltFor(EaselEntity candidate) {
        if (PaintingScreens.current(Minecraft.getInstance()) instanceof EaselSettingsScreen settings
                && settings.easel == candidate && !candidate.isRemoved()) {
            return settings.tilt;
        }
        return candidate.tilt();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, width - 16);
        panelHeight = confirmingDiscard ? CONFIRMATION_HEIGHT : PANEL_HEIGHT + (notice == null ? 0 : NOTICE_HEIGHT);
        panelX = (width - panelWidth) / 2;
        panelY = height - panelHeight - 8;
        int left = panelX + PADDING;
        int buttonWidth = (panelWidth - PADDING * 2 - GAP) / 2;
        int buttonY = panelY + panelHeight - PADDING - BUTTON_HEIGHT;
        if (confirmingDiscard) {
            setInitialFocus(addRenderableWidget(Button.builder(
                    Component.translatable("screen.pupsipaintings.keep_editing"), button -> onClose())
                    .bounds(left, buttonY, buttonWidth, BUTTON_HEIGHT).build()));
            addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.discard"), button -> super.onClose())
                    .bounds(left + buttonWidth + GAP, buttonY, buttonWidth, BUTTON_HEIGHT).build());
            return;
        }

        var slider = new TiltSlider(left, panelY + 27, panelWidth - PADDING * 2);
        slider.active = !isSaving();
        setInitialFocus(addRenderableWidget(slider));
        Button cancel = addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(left, buttonY, buttonWidth, BUTTON_HEIGHT).build());
        String label = isSaving() ? "saving" : "apply";
        Button apply = addRenderableWidget(Button.builder(Component.translatable("screen.pupsipaintings.placed_lighting." + label),
                        button -> apply())
                .bounds(left + buttonWidth + GAP, buttonY, buttonWidth, BUTTON_HEIGHT).build());
        cancel.active = !isSaving();
        apply.active = !isSaving() && !expired;
    }

    private void apply() {
        if (tilt == initialTilt) {
            super.onClose();
            return;
        }
        UUID request = UUID.randomUUID();
        pendingRequest = request;
        notice = null;
        replyDeadline = Util.getMillis() + 8_000;
        try {
            EaselNetwork.sendTilt(easel.getId(), easel.getUUID(), initialTilt, tilt, request);
        } catch (RuntimeException error) {
            LOGGER.warn("Could not send PupsiPaintings easel tilt", error);
            finishApply(request, TiltStatus.EXPIRED);
            return;
        }
        rebuildWidgets();
    }

    void finishApply(UUID request, TiltStatus status) {
        if (!request.equals(pendingRequest)) {
            return;
        }
        pendingRequest = null;
        switch (status) {
            case SAVED -> {
                saved = true;
                // Keep showing the preview while the accepted tilt arrives in the entity's tracked data.
                replyDeadline = Util.getMillis() + 1_000;
            }
            case BLOCKED -> notice = Component.translatable("message.pupsipaintings.easel_space");
            case EXPIRED -> {
                expired = true;
                notice = Component.translatable("message.pupsipaintings.easel_edit_expired");
            }
        }
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (easel.isRemoved() || (saved && (easel.tilt() == tilt || Util.getMillis() >= replyDeadline))) {
            super.onClose();
        } else if (pendingRequest != null && Util.getMillis() >= replyDeadline) {
            pendingRequest = null;
            notice = Component.translatable("screen.pupsipaintings.placed_lighting.save_timeout");
            rebuildWidgets();
        }
    }

    private boolean isSaving() {
        return saved || pendingRequest != null;
    }

    @Override
    public void onClose() {
        if (isSaving()) {
            return;
        }
        if (tilt == initialTilt && !confirmingDiscard) {
            super.onClose();
            return;
        }
        confirmingDiscard = !confirmingDiscard;
        rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (mouseX < panelX || mouseX >= panelX + panelWidth || mouseY < panelY || mouseY >= panelY + panelHeight) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xf520232a);
        PaintingGuiOutline.draw(graphics, panelX, panelY, panelWidth, panelHeight, 0xff6a707d);
        graphics.centeredText(font, confirmingDiscard ? text("discard_prompt") : title,
                width / 2, panelY + PADDING, 0xffe6e9f1);
        if (!confirmingDiscard && notice != null) {
            int y = panelY + 51;
            for (FormattedCharSequence line : font.split(notice, panelWidth - 2 * PADDING)) {
                graphics.centeredText(font, line, width / 2, y, 0xffffb0a0);
                y += font.lineHeight;
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.pupsipaintings.easel." + key, args);
    }

    private final class TiltSlider extends AbstractSliderButton {
        private TiltSlider(int x, int y, int width) {
            super(x, y, width, BUTTON_HEIGHT, text("angle", tilt), tilt / (double) EaselEntity.MAX_TILT);
            setTooltip(Tooltip.create(text("angle_hint")));
        }

        @Override
        protected void updateMessage() {
            setMessage(text("angle", tilt));
        }

        @Override
        protected void applyValue() {
            tilt = (int) Math.round(value * EaselEntity.MAX_TILT);
            value = tilt / (double) EaselEntity.MAX_TILT;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (!active) {
                return false;
            }
            if (keyCode == InputConstants.KEY_LEFT || keyCode == InputConstants.KEY_RIGHT) {
                int step = keyCode == InputConstants.KEY_LEFT ? -1 : 1;
                value = Mth.clamp(tilt + step, 0, EaselEntity.MAX_TILT) / (double) EaselEntity.MAX_TILT;
                applyValue();
                updateMessage();
                return true;
            }
            return super.keyPressed(event);
        }
    }
}
