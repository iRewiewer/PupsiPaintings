package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.pupsilandia.paintings.PaintNetwork;
import dev.pupsilandia.paintings.PaintingAlbumItem;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PupsiPaintings;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

public final class PaintingAlbumScreen extends PaintingMenuScreen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 234;
    private static final int PADDING = 10;
    private static final int BUTTON_SIZE = 20;
    private static final int GRID_COLUMNS = 8;
    private static final int GRID_ROWS = 4;
    private static final int CELL_GAP = 4;
    private static final int DRAG_THRESHOLD_SQUARED = 9;
    private static final long MOVE_TIMEOUT_MS = 8_000;
    private static final int TEXT_COLOR = 0xffe6e9f1;
    private static final int DETAIL_COLOR = 0xffb7becd;
    private static final BigDecimal PIXELS_PER_BLOCK = BigDecimal.valueOf(PaintingFormat.PIXELS_PER_BLOCK);

    private final InteractionHand hand;
    private final int slot;
    private List<ItemStack> paintings = List.of();
    @Nullable
    private UUID revision;
    private int page;
    private boolean inventoryFull;
    private boolean gridOpen;
    @Nullable private GridDrag drag;
    @Nullable private PendingMove pendingMove;
    @Nullable private Component moveNotice;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;
    private int gridX;
    private int gridY;
    private int cellSize;
    private int gridStatusY;
    private Button previous;
    private Button next;
    private Button takeOut;
    private Button grid;

    public PaintingAlbumScreen(InteractionHand hand, int slot) {
        super(Component.translatable("item.pupsipaintings.painting_album"));
        this.hand = hand;
        this.slot = slot;
    }

    @Override
    protected void init() {
        drag = null;
        panelWidth = Math.min(PANEL_WIDTH, width - 16);
        panelHeight = Math.min(PANEL_HEIGHT, height - 16);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int left = panelX + PADDING;
        int right = panelX + panelWidth - PADDING;
        int bottom = panelY + panelHeight - PADDING;
        previewX = left + BUTTON_SIZE + 5;
        previewY = panelY + 25;
        previewWidth = right - BUTTON_SIZE - 5 - previewX;
        previewHeight = bottom - previewY - 55;

        int turnY = previewY + (previewHeight - BUTTON_SIZE) / 2;
        previous = addRenderableWidget(Button.builder(Component.literal("<"), button -> turnPage(-1))
                .tooltip(Tooltip.create(text("previous")))
                .createNarration(unused -> text("previous"))
                .bounds(left, turnY, BUTTON_SIZE, BUTTON_SIZE).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), button -> turnPage(1))
                .tooltip(Tooltip.create(text("next")))
                .createNarration(unused -> text("next"))
                .bounds(right - BUTTON_SIZE, turnY, BUTTON_SIZE, BUTTON_SIZE).build());

        int actionY = bottom - BUTTON_SIZE;
        int gridTop = panelY + 25;
        int gridHeight = actionY - 21 - gridTop;
        cellSize = Math.max(1, Math.min((right - left - (GRID_COLUMNS - 1) * CELL_GAP) / GRID_COLUMNS,
                (gridHeight - (GRID_ROWS - 1) * CELL_GAP) / GRID_ROWS));
        gridX = centeredGridStart(panelX, panelWidth, GRID_COLUMNS);
        gridY = centeredGridStart(gridTop, gridHeight, GRID_ROWS);
        gridStatusY = actionY - 14;
        grid = addRenderableWidget(Button.builder(text("grid"), button -> setGridOpen(!gridOpen))
                .bounds(left, actionY, 62, BUTTON_SIZE).build());
        Button done = addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(right - 58, actionY, 58, BUTTON_SIZE).build());
        takeOut = addRenderableWidget(Button.builder(text("take_out"), button -> takeOut())
                .bounds(right - 140, actionY, 76, BUTTON_SIZE).build());
        setInitialFocus(done);
        if (!refreshAlbum()) {
            onClose();
        }
        updateButtons();
    }

    @Override
    public void tick() {
        if (!refreshAlbum()) {
            onClose();
        } else if (pendingMove != null && Util.getMillis() >= pendingMove.deadline) {
            clearMove(text("move_timeout"));
        }
    }

    private ItemStack heldAlbum() {
        if (minecraft == null || minecraft.player == null || !minecraft.player.isAlive()
                || (hand == InteractionHand.MAIN_HAND && minecraft.player.getInventory().getSelectedSlot() != slot)) {
            return ItemStack.EMPTY;
        }
        return minecraft.player.getItemInHand(hand);
    }

    private boolean refreshAlbum() {
        ItemStack album = heldAlbum();
        if (!album.is(PupsiPaintings.PAINTING_ALBUM.get())) {
            return false;
        }
        UUID currentRevision = PaintingAlbumItem.revision(album);
        if (!Objects.equals(revision, currentRevision)) {
            revision = currentRevision;
            paintings = PaintingAlbumItem.paintings(album, minecraft.player.level().registryAccess());
            page = Math.min(page, Math.max(0, paintings.size() - 1));
            inventoryFull = false;
            drag = null;
            finishSyncedMove();
            updateButtons();
        }
        return true;
    }

    private void updateButtons() {
        previous.visible = !gridOpen;
        next.visible = !gridOpen;
        takeOut.visible = !gridOpen;
        previous.active = page > 0;
        next.active = page + 1 < paintings.size();
        takeOut.active = pendingMove == null && revision != null && !paintings.isEmpty();
        grid.active = pendingMove == null && (gridOpen || !paintings.isEmpty());
        grid.setMessage(text(gridOpen ? "preview" : "grid"));
    }

    private void setGridOpen(boolean open) {
        gridOpen = open;
        drag = null;
        inventoryFull = false;
        moveNotice = null;
        updateButtons();
    }

    private void startMove(GridDrag gesture, int destination) {
        UUID request = UUID.randomUUID();
        pendingMove = new PendingMove(request, gesture.revision, destination, Util.getMillis() + MOVE_TIMEOUT_MS, false);
        moveNotice = null;
        updateButtons();
        try {
            if (!PaintNetwork.moveAlbumPainting(hand, slot, gesture.revision, gesture.from, destination, request)) {
                clearMove(text("move_failed"));
            }
        } catch (RuntimeException error) {
            LOGGER.warn("Could not send PupsiPaintings album reorder", error);
            clearMove(text("move_failed"));
        }
    }

    public void finishMove(UUID requestId, boolean accepted) {
        if (pendingMove == null || !requestId.equals(pendingMove.request)) {
            return;
        }
        if (!accepted) {
            clearMove(text("move_failed"));
            return;
        }
        pendingMove = new PendingMove(requestId, pendingMove.revision, pendingMove.destination, pendingMove.deadline, true);
        if (!refreshAlbum()) {
            onClose();
            return;
        }
        finishSyncedMove();
    }

    private void finishSyncedMove() {
        if (pendingMove != null && pendingMove.accepted && !pendingMove.revision.equals(revision)) {
            page = Math.min(pendingMove.destination, Math.max(0, paintings.size() - 1));
            clearMove(null);
        }
    }

    private void clearMove(@Nullable Component notice) {
        pendingMove = null;
        moveNotice = notice;
        updateButtons();
    }

    private void turnPage(int change) {
        int target = page + change;
        if (target >= 0 && target < paintings.size()) {
            page = target;
            inventoryFull = false;
            updateButtons();
        }
    }

    private void takeOut() {
        ItemStack album = heldAlbum();
        if (!album.is(PupsiPaintings.PAINTING_ALBUM.get())) {
            onClose();
            return;
        }
        // Never withdraw from a page that changed after it was displayed.
        if (!Objects.equals(revision, PaintingAlbumItem.revision(album))) {
            refreshAlbum();
            return;
        }
        if (revision != null && page < paintings.size()) {
            var inventory = minecraft.player.getInventory();
            ItemStack painting = paintings.get(page);
            inventoryFull = inventory.getSlotWithRemainingSpace(painting) < 0 && inventory.getFreeSlot() < 0;
            if (!inventoryFull) {
                PaintNetwork.takeAlbumPainting(hand, slot, revision, page);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (mouseX < panelX || mouseX >= panelX + panelWidth || mouseY < panelY || mouseY >= panelY + panelHeight) {
            onClose();
            return true;
        }
        if (gridOpen && button == InputConstants.MOUSE_BUTTON_LEFT && pendingMove == null) {
            int hit = gridIndex(mouseX, mouseY);
            if (hit >= 0 && revision != null) {
                UUID shown = revision;
                if (!refreshAlbum()) {
                    onClose();
                } else if (shown.equals(revision)) {
                    drag = new GridDrag(hit, shown, mouseX, mouseY, false);
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (drag != null && button == InputConstants.MOUSE_BUTTON_LEFT) {
            if (!drag.moving && drag.exceedsThreshold(mouseX, mouseY)) {
                drag = new GridDrag(drag.from, drag.revision, drag.startX, drag.startY, true);
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (drag == null || button != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(event);
        }
        GridDrag gesture = drag;
        drag = null;
        if (!refreshAlbum()) {
            onClose();
            return true;
        }
        int hit = gridIndex(mouseX, mouseY);
        if (hit >= 0 && gesture.revision.equals(revision)) {
            if (gesture.moving || gesture.exceedsThreshold(mouseX, mouseY)) {
                if (hit != gesture.from) {
                    startMove(gesture, hit);
                }
            } else if (hit == gesture.from) {
                page = hit;
                setGridOpen(false);
                setInitialFocus(grid);
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == InputConstants.KEY_ESCAPE && drag != null) {
            drag = null;
            return true;
        }
        if (keyCode == InputConstants.KEY_LEFT || keyCode == InputConstants.KEY_RIGHT) {
            turnPage(keyCode == InputConstants.KEY_LEFT ? -1 : 1);
            return true;
        }
        if (gridOpen && (keyCode == InputConstants.KEY_UP || keyCode == InputConstants.KEY_DOWN)) {
            turnPage(keyCode == InputConstants.KEY_UP ? -GRID_COLUMNS : GRID_COLUMNS);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawMenuBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xff20232a);
        PaintingGuiOutline.draw(graphics, panelX, panelY, panelWidth, panelHeight, 0xff6a707d);
        graphics.centeredText(font, title, width / 2, panelY + PADDING, TEXT_COLOR);
        if (gridOpen && !paintings.isEmpty()) {
            renderGrid(graphics, mouseX, mouseY);
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            int index = gridIndex(mouseX, mouseY);
            if (index >= 0 && drag == null) {
                graphics.setTooltipForNextFrame(font, paintings.get(index).getHoverName(), mouseX, mouseY);
            }
            return;
        }
        graphics.fill(previewX, previewY, previewX + previewWidth, previewY + previewHeight, 0xff16181c);

        if (paintings.isEmpty()) {
            renderEmpty(graphics);
        } else {
            ItemStack painting = paintings.get(page);
            renderPreview(graphics, painting);
            renderDetails(graphics, painting);
            int counterCenter = (grid.getX() + grid.getWidth() + takeOut.getX()) / 2;
            graphics.centeredText(font, text("page", page + 1, paintings.size()), counterCenter,
                    grid.getY() + 6, DETAIL_COLOR);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private int centeredGridStart(int start, int span, int cells) {
        int used = cells * cellSize + (cells - 1) * CELL_GAP;
        return start + (span - used) / 2;
    }

    private int gridIndex(double mouseX, double mouseY) {
        double x = mouseX - gridX;
        double y = mouseY - gridY;
        if (x < 0 || y < 0) {
            return -1;
        }
        int step = cellSize + CELL_GAP;
        int column = (int) (x / step);
        int row = (int) (y / step);
        int index = row * GRID_COLUMNS + column;
        return column < GRID_COLUMNS && row < GRID_ROWS && x % step < cellSize && y % step < cellSize
                && index < paintings.size() ? index : -1;
    }

    private void renderGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int hovered = gridIndex(mouseX, mouseY);
        int step = cellSize + CELL_GAP;
        for (int index = 0; index < paintings.size(); index++) {
            int x = gridX + step * (index % GRID_COLUMNS);
            int y = gridY + step * (index / GRID_COLUMNS);
            boolean source = drag != null && drag.from == index;
            int outline = 0xff535865;
            if (source || (drag == null && index == page)) {
                outline = 0xffffe39b;
            } else if (index == hovered) {
                outline = drag == null ? 0xffe6e9f1 : 0xff90d1b3;
            }
            graphics.fill(x, y, x + cellSize, y + cellSize, source ? 0xff484136 : 0xff16181c);
            PaintingGuiOutline.draw(graphics, x, y, cellSize, cellSize, outline);
            ItemStack painting = paintings.get(index);
            UUID imageId = PaintingItem.imageId(painting);
            var texture = imageId == null ? null : PaintingsTextures.getItem(imageId);
            if (texture != null) {
                drawArtwork(graphics, painting, texture, x, y, cellSize, cellSize, 3);
            } else {
                boolean missing = imageId == null || PaintingsTextures.itemImageMissing(imageId);
                graphics.centeredText(font, missing ? "?" : "…", x + cellSize / 2,
                        y + (cellSize - font.lineHeight) / 2, DETAIL_COLOR);
            }
        }

        Component status = moveNotice == null ? text("grid_hint") : moveNotice;
        if (pendingMove != null) {
            status = text("moving");
        }
        graphics.centeredText(font, fitLine(status), width / 2, gridStatusY,
                moveNotice == null ? DETAIL_COLOR : 0xffffad99);
    }

    private void renderEmpty(GuiGraphicsExtractor graphics) {
        int centerY = previewY + previewHeight / 2;
        List<FormattedCharSequence> hint = font.split(text("empty_hint"), previewWidth - 16);
        int y = centerY - (hint.size() + 1) * font.lineHeight / 2;
        graphics.centeredText(font, text("empty"), width / 2, y, TEXT_COLOR);
        y += font.lineHeight + 4;
        for (FormattedCharSequence line : hint) {
            graphics.centeredText(font, line, width / 2, y, DETAIL_COLOR);
            y += font.lineHeight;
        }
    }

    private void renderPreview(GuiGraphicsExtractor graphics, ItemStack painting) {
        UUID imageId = PaintingItem.imageId(painting);
        PaintingsTextures.ArtworkTexture texture = imageId == null ? null : PaintingsTextures.getItem(imageId);
        if (texture == null) {
            boolean missing = imageId == null || PaintingsTextures.itemImageMissing(imageId);
            graphics.centeredText(font, text(missing ? "missing" : "loading"),
                    width / 2, previewY + (previewHeight - font.lineHeight) / 2, DETAIL_COLOR);
            return;
        }

        drawArtwork(graphics, painting, texture, previewX, previewY, previewWidth, previewHeight, 4);
    }

    private static void drawArtwork(GuiGraphicsExtractor graphics, ItemStack painting, PaintingsTextures.ArtworkTexture texture,
                                    int left, int top, int width, int height, int inset) {
        int paintingWidth = PaintingItem.widthPixels(painting);
        int paintingHeight = PaintingItem.heightPixels(painting);
        double scale = Math.min((double) Math.max(1, width - 2 * inset) / paintingWidth,
                (double) Math.max(1, height - 2 * inset) / paintingHeight);
        int drawWidth = Math.max(1, (int) Math.round(paintingWidth * scale));
        int drawHeight = Math.max(1, (int) Math.round(paintingHeight * scale));
        int x = left + (width - drawWidth) / 2;
        int y = top + (height - drawHeight) / 2;
        texture.draw(graphics, x, y, drawWidth, drawHeight);
    }

    private void renderDetails(GuiGraphicsExtractor graphics, ItemStack painting) {
        int detailsY = previewY + previewHeight + 7;
        graphics.centeredText(font, fitLine(painting.getHoverName()), width / 2, detailsY, 0xffffe39b);
        int detailLineY = detailsY + font.lineHeight + 3;
        if (inventoryFull) {
            Component message = Component.translatable("message.pupsipaintings.album_inventory_full");
            graphics.centeredText(font, fitLine(message), width / 2, detailLineY, 0xffffad99);
            return;
        }
        Component dimensions = Component.translatable("painting.dimensions",
                inBlocks(PaintingItem.widthPixels(painting)), inBlocks(PaintingItem.heightPixels(painting)));
        String author = PaintingItem.author(painting);
        Component details = author == null ? dimensions : text("details", Component.literal(author), dimensions);
        graphics.centeredText(font, fitLine(details), width / 2, detailLineY, DETAIL_COLOR);
    }

    private String fitLine(Component component) {
        String text = component.getString();
        int maxWidth = panelWidth - PADDING * 2;
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, maxWidth - font.width("…")) + "…";
    }

    private static String inBlocks(int pixels) {
        return BigDecimal.valueOf(pixels).divide(PIXELS_PER_BLOCK).stripTrailingZeros().toPlainString();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("screen.pupsipaintings.album." + key, args);
    }

    private record GridDrag(int from, UUID revision, double startX, double startY, boolean moving) {
        boolean exceedsThreshold(double mouseX, double mouseY) {
            double dx = mouseX - startX;
            double dy = mouseY - startY;
            return dx * dx + dy * dy >= DRAG_THRESHOLD_SQUARED;
        }
    }

    private record PendingMove(UUID request, UUID revision, int destination, long deadline, boolean accepted) {
    }
}
