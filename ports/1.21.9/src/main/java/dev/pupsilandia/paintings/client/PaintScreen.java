package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingItem;
import dev.pupsilandia.paintings.PaintingPanels;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PaintNetwork;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

public final class PaintScreen extends PaintingMenuScreen {
    private static final int MENU_MAX_WIDTH = 280;
    private static final int EDITOR_MIN_WIDTH = 310;
    private static final int PANEL_MAX_WIDTH = 660;
    private static final int PANEL_MAX_HEIGHT = 530;
    private static final int DEFAULT_IMPORT_WIDTH = 4 * PaintingFormat.PIXELS_PER_BLOCK;
    private static final int DEFAULT_IMPORT_HEIGHT = 3 * PaintingFormat.PIXELS_PER_BLOCK;
    private static final int CONFIRMATION_HEIGHT = 76;
    private static final int PANEL_BACKGROUND = 0xff20232a;
    private static final int PANEL_BORDER = 0xff535865;
    private static final int PREVIEW_BACKGROUND = 0xff15171c;
    private static final int LABEL_COLOR = 0xffd7dbe0;
    private static final int SECONDARY_COLOR = 0xffbfc6ce;
    private static final int BUTTON_HEIGHT = 20;
    private static final int DECORATIONS_BUTTON_WIDTH = 84;
    private static final int PANELS_BUTTON_WIDTH = 96;
    private static final int FIT_BUTTON_WIDTH = 38;
    private static final int DIMENSION_FIELD_WIDTH = 40;
    private static final int CROP_TAB_WIDTH = 46;
    private static final int EDITOR_TAB_WIDTH = 52;
    private static final int TOOL_OPTION_WIDTH = 108;
    private static final int DEFAULT_EFFECT_STRENGTH = 25;
    private static final int ICON_SIZE = 16;
    private static final int RECENT_SWATCH_WIDTH = 19;
    private static final int COMPACT_SWATCH_WIDTH = 13;
    private static final int RECENT_GAP = 4;
    private static final int MARGIN = 10;
    private static final int GAP = 6;
    private static final int TEXTURE_PADDING = 4;
    private static final long LARGE_SMOOTH_PREVIEW_INTERVAL_MILLIS = 50;
    private static final long PAINT_TIMEOUT_MILLIS = 30_000;
    private static final String[] FILE_EXTENSIONS = {"*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif"};
    private static final AtomicBoolean FILE_PICKER_OPEN = new AtomicBoolean();
    private static final ResourceLocation PALETTE_ICON = guiIcon("palette");
    private static final ResourceLocation EYEDROPPER_ICON = guiIcon("eyedropper");
    private static final ResourceLocation SETTINGS_ICON = guiIcon("settings");
    private static final ResourceLocation SUN_GLOW_ICON = guiIcon("sun_glow");
    private static final ResourceLocation SUN_NORMAL_ICON = guiIcon("sun_normal");
    private static final List<Integer> RECENT_COLORS = new ArrayList<>(PaintClientSettings.savedRecentColors());

    private final InteractionHand hand;
    private final HeldPaintingEdit heldEdit;
    private final PaintPreviewTexture sourceTexture = new PaintPreviewTexture(
            PaintingIdentifiers.id(PupsiPaintings.ID, "preview/source"));
    private final PaintPreviewTexture paintingTexture = new PaintPreviewTexture(
            PaintingIdentifiers.id(PupsiPaintings.ID, "preview/artwork"));
    private final PaintCanvasView crayonView = new PaintCanvasView();
    private final PaintCanvasView cropPreviewView = new PaintCanvasView();
    private final List<RecentColorButton> recentColorButtons = new ArrayList<>();
    private PaintDocument document;
    private int sourceWidth;
    private int sourceHeight;
    private boolean previewDirty;
    private long nextPreviewUpdate;
    private boolean drawMode;
    private String widthText = "";
    private String heightText = "";
    private int preservedWidthPixels;
    private int preservedHeightPixels;
    private int[] initialHeldPixels;
    private String paintingTitle = "";
    private boolean glowPainting;
    private PaintingLighting heldGlowLighting;
    private PaintingFraming framing = PaintingFraming.NONE;
    private PaintingPanels panels = PaintingPanels.SINGLE;
    private PaintingPlaque plaque = PaintingPlaque.NONE;
    private int plaquePanel;
    private int crayonColor = RECENT_COLORS.isEmpty() ? 0xff232326 : RECENT_COLORS.get(0);
    private CrayonColorPicker colorPicker;
    private boolean colorPickerOpen;
    private PaintSettingsPanel settingsPanel;
    private PaintingDecorationsPanel decorationsPanel;
    private PaintPanelsPanel panelsPanel;
    private PaintLayersPanel layersPanel;
    private PaintRotationPanel rotationPanel;
    private String rotationDraftAngle = "0";
    private boolean pickingColor;
    private PaintPreviewTexture.Viewport sourceViewport;
    private PaintPreviewTexture.Viewport paintingViewport;
    private PaintPreviewTexture.Viewport paintingClip;
    private PaintPreviewTexture.Viewport paintingFit;
    private CropDrag cropDrag;
    private PaintTool drawingTool = PaintTool.BRUSH;
    private int fillTolerance;
    private int effectStrength = DEFAULT_EFFECT_STRENGTH;
    private int brushSize = 1;
    private boolean drawingStroke;
    private int lineEndX;
    private int lineEndY;
    private List<PaintPixelTools.Pixel> selectionPoints;
    private PaintPixelTools.Pixel moveStart;
    private BitSet selectionPreview;
    private boolean selectionPreviewDirty;
    private boolean panningCanvas;

    private boolean importing;
    private boolean choosingFile;
    private PaintProjectPanel projectPanel;
    private ProjectAction projectAction;
    private Component projectNotice;
    private boolean encoding;
    private DiscardAction discardAction;
    private UUID pendingPaint;
    private long paintDeadline;
    private Component error;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private PaintToolbarLayout toolbar;
    private int toolsY;
    private int dimensionY;
    private int statusY;
    private int confirmationX;
    private int confirmationY;
    private int confirmationWidth;
    private EditBox widthBox;
    private EditBox heightBox;
    private EditBox titleBox;
    private Button paintButton;
    private Button undoButton;
    private Button redoButton;
    private ToolIconButton lightingButton;
    private Button clearSelectionButton;
    private Button rotateButton;
    private Button decorationsButton;
    private Button panelsButton;

    public PaintScreen(InteractionHand hand) {
        this(hand, null);
    }

    private PaintScreen(InteractionHand hand, HeldPaintingEdit heldEdit) {
        super(text(heldEdit == null ? "title" : "held.title"));
        this.hand = hand;
        this.heldEdit = heldEdit;
        if (heldEdit != null) {
            heldGlowLighting = heldEdit.lighting().glow() ? heldEdit.lighting() : PaintClientSettings.glowDefaults();
        }
    }

    public static void openHeld(InteractionHand hand, UUID editId, int width, int height, String title,
                                PaintingLighting lighting, PaintingFraming framing, PaintingPlaque plaque, byte[] png) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return;
        }
        if (client.screen != null) {
            client.player.displayClientMessage(text("held.close_menu_first"), true);
            return;
        }

        HeldPaintingEdit held = new HeldPaintingEdit(editId, width, height, title, lighting, framing, plaque, png);
        PaintScreen editor = new PaintScreen(hand, held);
        editor.importing = true;
        client.setScreen(editor);
        CompletableFuture.supplyAsync(() -> {
            try {
                return held.readImage();
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }, Util.ioPool()).whenCompleteAsync(editor::finishHeldImport, client);
    }

    private void finishHeldImport(BufferedImage image, Throwable failure) {
        if (minecraft.screen != this) {
            return;
        }
        importing = false;
        if (failure == null) {
            try {
                PaintDocument opened = new PaintDocument(image, heldEdit.width(), heldEdit.height());
                int[] originalPixels = opened.pixels().clone();
                setSourceTexture(image);
                setDocument(opened);
                initialHeldPixels = originalPixels;
                paintingTitle = heldEdit.title();
                glowPainting = heldEdit.lighting().glow();
                framing = heldEdit.framing();
                plaque = heldEdit.plaque();
                drawMode = true;
            } catch (RuntimeException exception) {
                failure = exception;
            }
        }
        if (failure != null) {
            com.mojang.logging.LogUtils.getLogger().warn("PupsiPaintings could not open held artwork", failure);
            error = text("held.load_failed");
        }
        rebuildWidgets();
    }

    @Override
    protected void init() {
        if (canvasGestureActive()) {
            interruptDrawing();
        }
        int editorWidth = Math.min(PANEL_MAX_WIDTH, Math.max(EDITOR_MIN_WIDTH, width * 9 / 10));
        panelWidth = Math.min(document == null ? MENU_MAX_WIDTH : editorWidth, width - MARGIN);
        panelHeight = document == null ? 84 : Math.min(PANEL_MAX_HEIGHT, height - MARGIN);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        toolbar = PaintToolbarLayout.fit(panelWidth - 2 * MARGIN, PaintTool.values().length + 1);
        toolsY = panelY + 3 + BUTTON_HEIGHT + GAP;
        dimensionY = panelY + panelHeight - 80;
        statusY = panelY + panelHeight - 54;
        sourceViewport = null;
        paintingViewport = null;
        paintingClip = null;
        paintingFit = null;
        panningCanvas = false;
        widthBox = null;
        heightBox = null;
        titleBox = null;
        paintButton = null;
        undoButton = null;
        redoButton = null;
        lightingButton = null;
        clearSelectionButton = null;
        rotateButton = null;
        decorationsButton = null;
        panelsButton = null;
        recentColorButtons.clear();
        if (colorPicker != null) {
            colorPicker.resize(width, height);
        }
        if (settingsPanel != null) {
            settingsPanel.resize(width, height);
        }
        if (decorationsPanel != null) {
            decorationsPanel.resize(width, height);
        }
        if (panelsPanel != null) {
            panelsPanel.resize(width, height);
        }
        if (layersPanel != null) {
            layersPanel.resize(width, height);
        }
        if (rotationPanel != null) {
            rotationPanel.resize(width, height);
        }
        if (projectPanel != null) {
            projectPanel.resize(width, height);
        }

        if (discardAction != null) {
            addConfirmationButtons();
            return;
        }

        int settingsX = panelX + panelWidth - MARGIN - BUTTON_HEIGHT;
        addRenderableWidget(new ToolIconButton(settingsX, panelY + 3, SETTINGS_ICON, "settings", this::openSettings));
        addFooterButtons();
        if (document != null) {
            addEditorTabs();
            decorationsButton = addButton("decorations.title", settingsX - GAP - DECORATIONS_BUTTON_WIDTH, panelY + 3,
                    DECORATIONS_BUTTON_WIDTH, this::openDecorations);
            decorationsButton.active = !isBusy();
            addEditorTools();
            addPaintingFields();
            updateButtons();
        }
    }

    private static ResourceLocation guiIcon(String name) {
        return PaintingIdentifiers.id(PupsiPaintings.ID, "textures/gui/" + name + ".png");
    }

    private void addEditorTabs() {
        int left = panelX + MARGIN;
        int top = panelY + 3;
        Button crop = addButton("crop", left, top, CROP_TAB_WIDTH, () -> setDrawMode(false));
        Button editor = addButton("editor", left + CROP_TAB_WIDTH + GAP, top, EDITOR_TAB_WIDTH, () -> setDrawMode(true));
        crop.active = sourceWidth > 0 && !isBusy();
        editor.active = !isBusy();
        Button selected = drawMode ? editor : crop;
        selected.setMessage(selected.getMessage().copy().withStyle(ChatFormatting.BOLD));
        lightingButton = addRenderableWidget(new ToolIconButton(topControlsRight() - BUTTON_HEIGHT, top,
                SUN_NORMAL_ICON, "lighting_normal", this::toggleLighting));
        updateLightingButton();
    }

    private int topControlsRight() {
        return panelX + MARGIN + CROP_TAB_WIDTH + EDITOR_TAB_WIDTH + 2 * GAP + BUTTON_HEIGHT;
    }

    private void toggleLighting() {
        glowPainting = !glowPainting;
        updateLightingButton();
    }

    private void updateLightingButton() {
        lightingButton.icon = glowPainting ? SUN_GLOW_ICON : SUN_NORMAL_ICON;
        String label = glowPainting ? "lighting_glow" : "lighting_normal";
        lightingButton.setMessage(text(label));
        lightingButton.setTooltip(Tooltip.create(tooltip(label, label + "_hint", null)));
    }

    private void addFooterButtons() {
        int y = panelY + panelHeight - BUTTON_HEIGHT - MARGIN;
        int buttonCount = document == null ? 3 : 4;
        int buttonWidth = (panelWidth - 2 * MARGIN - (buttonCount - 1) * GAP) / buttonCount;
        int left = panelX + MARGIN;
        int step = buttonWidth + GAP;
        Button importButton = addButton("import", left, y, buttonWidth, () -> requestDiscard(DiscardAction.IMPORT));
        importButton.active = !isBusy();
        Button projectButton = addButton("project.title", left + step, y, buttonWidth, this::openProjectPanel);
        projectButton.active = !isBusy();
        if (document != null) {
            paintButton = addButton(heldEdit == null ? "paint" : "held.apply", left + 2 * step, y, buttonWidth, this::paint);
        } else if (!isBusy()) {
            setInitialFocus(importButton);
        }
        Component closeLabel = heldEdit == null ? text("close") : Component.translatable("gui.cancel");
        Button close = addRenderableWidget(Button.builder(closeLabel, button -> onClose())
                .bounds(left + (buttonCount - 1) * step, y, buttonWidth, BUTTON_HEIGHT).build());
        close.active = !isPainting() && projectAction == null;
    }

    private void addEditorTools() {
        int left = panelX + MARGIN;
        int right = panelX + panelWidth - MARGIN;
        if (drawMode) {
            addDrawingToolButtons(left, right);
            addEditorControls(left, right);
            addCrayonZoomControls(toolbar.zoomRight(right));
        } else {
            int resetX = right - 64;
            int zoomInX = resetX - GAP - BUTTON_HEIGHT;
            int zoomOutX = zoomInX - GAP - BUTTON_HEIGHT;
            addRenderableWidget(new SmoothnessSlider(left, toolsY, zoomOutX - GAP - left));
            addZoomButton(zoomOutX, toolsY, "−", "zoom_out", () -> zoomCrop(-1, 0.5, 0.5));
            addZoomButton(zoomInX, toolsY, "+", "zoom_in", () -> zoomCrop(1, 0.5, 0.5));
            Button reset = addButton("reset_crop", resetX, toolsY, 64,
                    () -> changeFrame(0.5, 0.5, 1, document.smoothness()));
            reset.active = !isBusy();
            addFitButton(right, cropPreviewHeaderY(), "crop_preview_fit_hint");
        }
    }

    private void addDrawingToolButtons(int left, int right) {
        int columns = toolbar.toolColumns();
        int buttonWidth = toolbar.toolWidth();
        int step = buttonWidth + toolbar.toolGap();
        int index = 0;
        for (PaintTool tool : PaintTool.values()) {
            int x = left + index % columns * step;
            int y = toolsY + index / columns * (BUTTON_HEIGHT + GAP);
            String label = "tool." + tool.key();
            addIcon(x, y, buttonWidth, guiIcon("tool_" + tool.key()), label, label + "_hint", PaintEditorShortcut.forTool(tool),
                    () -> selectDrawingTool(tool)).highlightWhen(() -> drawingTool == tool && !pickingColor);
            index++;
        }
        addIcon(left + index % columns * step, toolsY + index / columns * (BUTTON_HEIGHT + GAP), buttonWidth,
                EYEDROPPER_ICON, "eyedropper", "eyedropper_hint", PaintEditorShortcut.EYEDROPPER, this::startEyedropper)
                .highlightWhen(() -> pickingColor);
        int undoX = right - PaintToolbarLayout.HISTORY_WIDTH;
        if (toolbar.sizeOnToolRow()) {
            int sizeWidth = PaintToolbarLayout.SIZE_WIDTH;
            addRenderableWidget(new BrushSizeSlider(undoX - GAP - sizeWidth, toolsY, sizeWidth));
        }
        undoButton = addIcon(undoX, toolsY, guiIcon("undo"), "undo", "undo_hint",
                PaintEditorShortcut.UNDO, this::undoStroke);
        redoButton = addIcon(right - BUTTON_HEIGHT, toolsY, guiIcon("redo"), "redo", "redo_hint",
                PaintEditorShortcut.REDO, this::redoStroke);
    }

    private void addEditorControls(int left, int right) {
        int y = editorControlsY();
        int iconStep = BUTTON_HEIGHT + GAP;
        addIcon(left, y, guiIcon("layers"), "editor_layers", "editor_layers_hint", null, this::openLayersPanel);
        rotateButton = addIcon(left + iconStep, y, guiIcon("rotate"), "editor_rotate", "editor_rotate_hint",
                PaintEditorShortcut.ROTATE, this::openRotationPanel);
        addIcon(left + 2 * iconStep, y, PALETTE_ICON, "choose_color", "choose_color", null, this::openColorPicker);
        if (!toolbar.sizeOnToolRow()) {
            int sizeWidth = PaintToolbarLayout.COMPACT_SIZE_WIDTH;
            addRenderableWidget(new BrushSizeSlider(right - sizeWidth, y, sizeWidth));
        }
        int clearX = crayonZoomStartX(toolbar.zoomRight(right)) - iconStep;
        clearSelectionButton = addIcon(clearX, y, guiIcon("clear_selection"), "clear_selection", "clear_selection_hint",
                null, this::clearSelection);
        int colorsRight = clearX - GAP;
        PaintTool.Parameter parameter = drawingTool.parameter();
        if (parameter != null) {
            if (toolOptionBelowToolbar()) {
                addRenderableWidget(new ToolParameterSlider(left, y + BUTTON_HEIGHT + GAP, TOOL_OPTION_WIDTH, parameter));
            } else {
                int optionX = colorsRight - TOOL_OPTION_WIDTH;
                addRenderableWidget(new ToolParameterSlider(optionX, y, TOOL_OPTION_WIDTH, parameter));
                colorsRight = optionX - GAP;
            }
        }
        addRecentColorButtons(left + 3 * iconStep, y, colorsRight);
        updateRecentColorButtons();
    }

    private boolean toolOptionBelowToolbar() {
        int left = panelX + MARGIN;
        int right = panelX + panelWidth - MARGIN;
        int colorsLeft = left + 3 * (BUTTON_HEIGHT + GAP);
        int colorsRight = crayonZoomStartX(toolbar.zoomRight(right)) - BUTTON_HEIGHT - 2 * GAP;
        return drawingTool.parameter() != null
                && colorsRight - colorsLeft < TOOL_OPTION_WIDTH + GAP + 2 * RECENT_SWATCH_WIDTH + RECENT_GAP;
    }

    private ToolIconButton addIcon(int x, int y, ResourceLocation icon, String label, String hint,
                                   PaintEditorShortcut shortcut, Runnable action) {
        return addIcon(x, y, BUTTON_HEIGHT, icon, label, hint, shortcut, action);
    }

    private ToolIconButton addIcon(int x, int y, int buttonWidth, ResourceLocation icon, String label, String hint,
                                   PaintEditorShortcut shortcut, Runnable action) {
        ToolIconButton button = new ToolIconButton(x, y, buttonWidth, icon, label, action);
        button.setTooltip(Tooltip.create(tooltip(label, hint, shortcut)));
        return addRenderableWidget(button);
    }

    private static Component tooltip(String label, String hint, PaintEditorShortcut shortcut) {
        var tooltip = text(label).copy();
        if (shortcut != null) {
            var binding = PaintClientSettings.binding(shortcut);
            if (binding.isBound()) {
                tooltip.append(text("shortcut_hint", binding.label()));
            }
        }
        if (!label.equals(hint)) {
            tooltip.append("\n").append(text(hint));
        }
        return tooltip;
    }

    private void selectDrawingTool(PaintTool tool) {
        if (!drawMode) {
            drawingTool = tool;
            setDrawMode(true);
            return;
        }
        if (drawingTool != tool) {
            interruptDrawing();
            drawingTool = tool;
            pickingColor = false;
            rebuildWidgets();
        } else {
            pickingColor = false;
        }
    }

    private void clearSelection() {
        interruptDrawing();
        document.clearSelection();
        updateButtons();
    }

    private void openLayersPanel() {
        prepareEditorPanel();
        layersPanel = new PaintLayersPanel(font, width, height, document, paintingTexture, () -> {
            rotationDraftAngle = "0";
            error = null;
            artworkChanged();
        }, () -> layersPanel = null);
    }

    private void openRotationPanel() {
        prepareEditorPanel();
        String initialAngle = rotationDraftAngle;
        rotationDraftAngle = "0";
        rotationPanel = new PaintRotationPanel(font, width, height, document, paintingTexture, initialAngle,
                this::artworkChanged, this::applyRotation, draft -> rotationDraftAngle = draft, this::closeRotation);
    }

    private void prepareEditorPanel() {
        interruptDrawing();
        pickingColor = false;
        panningCanvas = false;
        setFocused(null);
    }

    private void applyRotation() {
        document.applyRotation();
        rotationPanel = null;
        artworkChanged();
    }

    private void closeRotation() {
        document.cancelRotation();
        rotationPanel = null;
        artworkChanged();
    }

    private void artworkChanged() {
        previewDirty = true;
        updateButtons();
    }

    private void addCrayonZoomControls(int right) {
        int y = editorControlsY();
        int fitX = right - FIT_BUTTON_WIDTH;
        int zoomInX = fitX - GAP - BUTTON_HEIGHT;
        int zoomOutX = crayonZoomStartX(right);
        addZoomButton(zoomOutX, y, "−", "crayon_zoom_out", () -> zoomCrayonAtCenter(-1));
        addZoomButton(zoomInX, y, "+", "crayon_zoom_in", () -> zoomCrayonAtCenter(1));
        addFitButton(right, y, "crayon_fit_hint");
    }

    private int crayonZoomStartX(int right) {
        return right - FIT_BUTTON_WIDTH - 2 * (GAP + BUTTON_HEIGHT);
    }

    private void addFitButton(int right, int y, String tooltip) {
        Button fit = addButton("fit_view", right - FIT_BUTTON_WIDTH, y, FIT_BUTTON_WIDTH, () -> {
            if (!canvasGestureActive()) {
                activePaintingView().reset();
                refreshPaintingViewport();
            }
        });
        fit.setTooltip(Tooltip.create(text(tooltip)));
        fit.active = !isBusy();
    }

    private int editorControlsY() {
        int columns = toolbar.toolColumns();
        int toolRows = (PaintTool.values().length + columns) / columns;
        return toolsY + toolRows * (BUTTON_HEIGHT + GAP);
    }

    private int cropPreviewHeaderY() {
        return toolsY + BUTTON_HEIGHT + 1;
    }

    private void addZoomButton(int x, int y, String symbol, String key, Runnable action) {
        Component label = text(key);
        Button button = addRenderableWidget(Button.builder(Component.literal(symbol), pressed -> action.run())
                .bounds(x, y, BUTTON_HEIGHT, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(label))
                .createNarration(unused -> label.copy())
                .build());
        button.active = !isBusy();
    }

    private void addRecentColorButtons(int x, int y, int right) {
        int swatchWidth = right - x < 3 * RECENT_SWATCH_WIDTH + 2 * RECENT_GAP ? COMPACT_SWATCH_WIDTH : RECENT_SWATCH_WIDTH;
        for (int index = 0; index < PaintClientSettings.MAX_RECENT_COLORS && x + swatchWidth <= right; index++) {
            recentColorButtons.add(addRenderableWidget(new RecentColorButton(x, y, swatchWidth)));
            x += swatchWidth + RECENT_GAP;
        }
    }

    private void updateRecentColorButtons() {
        for (int index = 0; index < recentColorButtons.size(); index++) {
            Integer color = index < RECENT_COLORS.size() ? RECENT_COLORS.get(index) : null;
            recentColorButtons.get(index).setRecentColor(color);
        }
    }

    private void addPaintingFields() {
        int left = panelX + MARGIN;
        widthBox = addDimensionBox(left, widthText, "width");
        heightBox = addDimensionBox(left + DIMENSION_FIELD_WIDTH + GAP, heightText, "height");
        setDimensionTooltip(widthBox, preservedWidthPixels);
        setDimensionTooltip(heightBox, preservedHeightPixels);
        widthBox.setResponder(value -> {
            widthText = value;
            preservedWidthPixels = 0;
            setDimensionTooltip(widthBox, 0);
            dimensionsEdited();
        });
        heightBox.setResponder(value -> {
            heightText = value;
            preservedHeightPixels = 0;
            setDimensionTooltip(heightBox, 0);
            dimensionsEdited();
        });
        int titleX = titleX();
        int right = panelX + panelWidth - MARGIN;
        int titleWidth = right - titleX;
        if (heldEdit == null) {
            titleWidth -= PANELS_BUTTON_WIDTH + GAP;
        }
        titleBox = new EditBox(font, titleX, dimensionY, titleWidth, BUTTON_HEIGHT, text("painting_title"));
        titleBox.setMaxLength(PaintingItem.MAX_TITLE_LENGTH);
        titleBox.setValue(paintingTitle);
        titleBox.setEditable(!isBusy());
        titleBox.setResponder(value -> paintingTitle = value);
        addRenderableWidget(titleBox);
        if (heldEdit == null) {
            panelsButton = addButton("panels.title", right - PANELS_BUTTON_WIDTH, dimensionY,
                    PANELS_BUTTON_WIDTH, this::openPanels);
        }
    }

    private int titleX() {
        return panelX + MARGIN + 2 * DIMENSION_FIELD_WIDTH + 2 * GAP;
    }

    private EditBox addDimensionBox(int x, String value, String key) {
        EditBox input = new EditBox(font, x, dimensionY, DIMENSION_FIELD_WIDTH, BUTTON_HEIGHT, text(key));
        input.setMaxLength(2);
        input.setFilter(candidate -> candidate.matches("[0-9]{0,2}"));
        input.setValue(value);
        input.setEditable(!isBusy());
        return addRenderableWidget(input);
    }

    private void setDimensionTooltip(EditBox field, int preservedPixels) {
        Component hint = preservedPixels > 0 ? text("held.legacy_dimension_hint", preservedPixels)
                : text("dimension_hint", PaintingFormat.MAX_BLOCKS);
        field.setTooltip(Tooltip.create(hint));
    }

    private Button addButton(String key, int x, int y, int buttonWidth, Runnable action) {
        return addRenderableWidget(Button.builder(text(key), button -> action.run())
                .bounds(x, y, buttonWidth, BUTTON_HEIGHT).build());
    }

    private void setDrawMode(boolean draw) {
        if (drawMode != draw) {
            interruptDrawing();
            drawMode = draw;
            pickingColor = false;
            panningCanvas = false;
            nextPreviewUpdate = 0;
            rebuildWidgets();
        }
    }

    private void openColorPicker() {
        interruptDrawing();
        pickingColor = false;
        setFocused(null);
        if (colorPicker == null) {
            colorPicker = new CrayonColorPicker(font, width, height, crayonColor,
                    color -> crayonColor = color, this::closeColorPicker, this::rememberCrayonColor);
        }
        colorPickerOpen = true;
    }

    private void closeColorPicker() {
        colorPicker.finishEditing();
        colorPickerOpen = false;
    }

    private void openSettings() {
        interruptDrawing();
        cropDrag = null;
        pickingColor = false;
        panningCanvas = false;
        setFocused(null);
        boolean rememberColors = PaintClientSettings.rememberRecentColors();
        Consumer<Boolean> onRemember = remember -> PaintClientSettings.setRememberRecentColors(remember, RECENT_COLORS);
        settingsPanel = heldEdit == null
                ? new PaintSettingsPanel(font, width, height, rememberColors, onRemember, this::closeSettings)
                : new PaintSettingsPanel(font, width, height, rememberColors, onRemember, this::closeSettings,
                        heldGlowLighting, lighting -> heldGlowLighting = lighting);
    }

    private void closeSettings() {
        if (settingsPanel != null) {
            settingsPanel.saveSettings();
            settingsPanel = null;
            rebuildWidgets();
        }
    }

    private void openDecorations() {
        interruptDrawing();
        pickingColor = false;
        panningCanvas = false;
        cropDrag = null;
        setFocused(null);
        nextPreviewUpdate = 0;
        decorationsPanel = new PaintingDecorationsPanel(font, width, height, framing, plaque, document.width(), document.height(),
                paintingTexture::location, panels, plaquePanel, selection -> {
                    framing = selection.framing();
                    plaque = selection.plaque();
                    plaquePanel = selection.panelIndex();
                }, this::closeDecorations);
    }

    private void closeDecorations() {
        decorationsPanel = null;
        setInitialFocus(decorationsButton);
    }

    private void openPanels() {
        interruptDrawing();
        cropDrag = null;
        pickingColor = false;
        panningCanvas = false;
        setFocused(null);
        panelsPanel = new PaintPanelsPanel(font, width, height, panels, document.width(), document.height(),
                selection -> {
                    panels = selection;
                    plaquePanel = Math.min(plaquePanel, panels.count() - 1);
                    error = null;
                    updateButtons();
                }, this::closePanels);
    }

    private void closePanels() {
        panelsPanel = null;
        setInitialFocus(panelsButton);
    }

    private AbstractContainerEventHandler activeOverlay() {
        if (projectPanel != null) {
            return projectPanel;
        }
        if (rotationPanel != null) {
            return rotationPanel;
        }
        if (layersPanel != null) {
            return layersPanel;
        }
        if (panelsPanel != null) {
            return panelsPanel;
        }
        if (decorationsPanel != null) {
            return decorationsPanel;
        }
        if (settingsPanel != null) {
            return settingsPanel;
        }
        return colorPickerOpen ? colorPicker : null;
    }

    private void startEyedropper() {
        interruptDrawing();
        error = null;
        pickingColor = !pickingColor;
    }

    private void chooseCrayon(int argb) {
        if (canvasGestureActive()) {
            interruptDrawing();
        }
        if (crayonColor != argb) {
            crayonColor = argb;
            colorPicker = null;
        }
        pickingColor = false;
        rememberCrayonColor(argb);
    }

    private void dimensionsEdited() {
        error = null;
        if (validDimensions()) {
            if (canvasGestureActive()) {
                interruptDrawing();
            }
            document.resize(dimensionPixels(widthText, preservedWidthPixels), dimensionPixels(heightText, preservedHeightPixels));
            previewDirty = true;
        }
        updateButtons();
    }

    private void updateButtons() {
        if (paintButton != null) {
            paintButton.active = !isBusy() && validDimensions() && validPanels();
            paintButton.setTooltip(panels == PaintingPanels.SINGLE ? null : Tooltip.create(text("panels.paint", panels.count())));
        }
        if (panelsButton != null) {
            panelsButton.active = !isBusy() && validDimensions();
            panelsButton.setMessage(text("panels.button", PaintPanelsPanel.layoutName(panels)));
        }
        if (undoButton != null) {
            undoButton.active = !isBusy() && document.canUndo();
        }
        if (redoButton != null) {
            redoButton.active = !isBusy() && document.canRedo();
        }
        if (clearSelectionButton != null) {
            clearSelectionButton.active = !isBusy() && document.selection() != null;
        }
        if (rotateButton != null) {
            rotateButton.active = !isBusy() && document.layerVisible(document.activeLayer());
        }
    }

    private boolean validDimensions() {
        return validBlocks(widthText) && validBlocks(heightText);
    }

    private boolean validPanels() {
        return panels.fits(document.width(), document.height());
    }

    private static boolean validBlocks(String value) {
        int blocks = readBlocks(value);
        return blocks >= 1 && blocks <= PaintingFormat.MAX_BLOCKS;
    }

    private static int readBlocks(String value) {
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    private static int dimensionPixels(String blocks, int preservedPixels) {
        return preservedPixels > 0 ? preservedPixels : readBlocks(blocks) * PaintingFormat.PIXELS_PER_BLOCK;
    }

    private void openFile() {
        if (isBusy()) {
            return;
        }
        if (!FILE_PICKER_OPEN.compareAndSet(false, true)) {
            error = text("file_picker_busy");
            rebuildWidgets();
            return;
        }

        importing = true;
        choosingFile = true;
        error = null;
        projectNotice = null;
        rebuildWidgets();
        String title = text("import").getString();
        String fileTypes = text("file_types").getString();
        // A native dialog can wait indefinitely. Keep the client ticking so it can answer keepalives.
        CompletableFuture.supplyAsync(() -> {
            try {
                return selectFile(title, fileTypes);
            } finally {
                FILE_PICKER_OPEN.set(false);
            }
        }, Util.ioPool()).whenCompleteAsync(this::finishFileSelection, minecraft);
    }

    private void openProjectPanel() {
        interruptDrawing();
        pickingColor = false;
        panningCanvas = false;
        cropDrag = null;
        setFocused(null);
        projectPanel = new PaintProjectPanel(font, width, height, document != null, () -> {
            projectPanel = null;
            requestDiscard(DiscardAction.OPEN_PROJECT);
        }, () -> {
            projectPanel = null;
            selectProjectFile(ProjectAction.SAVE);
        }, () -> projectPanel = null);
    }

    private void selectProjectFile(ProjectAction action) {
        if (isBusy()) {
            return;
        }
        if (!FILE_PICKER_OPEN.compareAndSet(false, true)) {
            error = text("file_picker_busy");
            rebuildWidgets();
            return;
        }
        projectAction = action;
        choosingFile = true;
        projectNotice = null;
        error = null;
        rebuildWidgets();
        String title = text(action == ProjectAction.SAVE ? "project.save" : "project.open").getString();
        String fileTypes = text("project.file_types").getString();
        CompletableFuture.supplyAsync(() -> {
            try {
                return PaintProjectPanel.chooseFile(action == ProjectAction.SAVE, title, fileTypes);
            } finally {
                FILE_PICKER_OPEN.set(false);
            }
        }, Util.ioPool()).whenCompleteAsync((selected, failure) -> projectFileSelected(action, selected, failure), minecraft);
    }

    private void projectFileSelected(ProjectAction action, String selected, Throwable failure) {
        if (minecraft.screen != this) {
            return;
        }
        choosingFile = false;
        if (selected == null || failure != null) {
            finishProjectAction(action, null, failure);
            return;
        }

        PaintProjectFile snapshot;
        try {
            snapshot = action == ProjectAction.SAVE
                    ? new PaintProjectFile(document.project(), paintingTitle, glowPainting, framing, panels, plaque, plaquePanel) : null;
        } catch (RuntimeException exception) {
            finishProjectAction(action, null, exception);
            return;
        }
        CompletableFuture.supplyAsync(() -> {
            try {
                Path path = Path.of(selected);
                if (snapshot != null) {
                    snapshot.write(path);
                    return snapshot;
                }
                return PaintProjectFile.read(path);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }, Util.ioPool()).whenCompleteAsync((file, failed) -> finishProjectAction(action, file, failed), minecraft);
    }

    private void finishProjectAction(ProjectAction action, PaintProjectFile file, Throwable failure) {
        if (minecraft.screen != this) {
            return;
        }
        projectAction = null;
        if (failure == null && file != null) {
            try {
                if (action == ProjectAction.OPEN) {
                    openProject(file);
                } else {
                    projectNotice = text("project.saved");
                }
            } catch (RuntimeException exception) {
                failure = exception;
            }
        }
        if (failure != null) {
            com.mojang.logging.LogUtils.getLogger().warn("PupsiPaintings project operation failed", failure);
            error = text(action == ProjectAction.SAVE ? "project.save_failed" : "project.open_failed");
        }
        rebuildWidgets();
    }

    private void openProject(PaintProjectFile file) {
        PaintDocument loaded = PaintDocument.open(file.document());
        BufferedImage source = file.document().source();
        setSourceTexture(source);
        setDocument(loaded);
        paintingTitle = file.title();
        glowPainting = file.glow();
        framing = file.framing();
        plaque = file.plaque();
        if (heldEdit == null) {
            panels = file.panels();
            plaquePanel = file.plaquePanel();
        }
        drawMode = true;
    }

    private static String selectFile(String title, String fileTypes) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(FILE_EXTENSIONS.length);
            for (String extension : FILE_EXTENSIONS) {
                filters.put(stack.UTF8(extension));
            }
            filters.flip();
            return TinyFileDialogs.tinyfd_openFileDialog(title, "", filters, fileTypes, false);
        }
    }

    private void finishFileSelection(String selected, Throwable failure) {
        if (minecraft.screen != this) {
            return;
        }
        choosingFile = false;
        if (failure != null || selected == null) {
            importing = false;
            error = failure == null ? null : text("open_failed");
            rebuildWidgets();
            return;
        }
        CompletableFuture.supplyAsync(() -> readImage(selected), Util.ioPool())
                .whenCompleteAsync(this::finishImport, minecraft);
    }

    private static PaintImage readImage(String path) {
        try {
            return PaintImage.read(Path.of(path));
        } catch (IOException exception) {
            throw new CompletionException(exception);
        }
    }

    private void finishImport(PaintImage result, Throwable failure) {
        if (minecraft.screen != this) {
            return;
        }
        importing = false;
        if (failure != null) {
            error = text("import_failed");
        } else {
            try {
                openImportedImage(result);
            } catch (RuntimeException exception) {
                error = text("import_failed");
            }
        }
        rebuildWidgets();
    }

    private void openImportedImage(PaintImage result) {
        BufferedImage source = result.pixels();
        setSourceTexture(source);
        setImportedDocument(source);
    }

    private void setImportedDocument(BufferedImage source) {
        int imageWidth = DEFAULT_IMPORT_WIDTH;
        int imageHeight = DEFAULT_IMPORT_HEIGHT;
        String title = "";
        PaintingFraming importedFraming = PaintingFraming.NONE;
        PaintingPlaque importedPlaque = PaintingPlaque.NONE;
        boolean usesGlow = false;
        if (heldEdit != null) {
            if (document == null) {
                imageWidth = heldEdit.width();
                imageHeight = heldEdit.height();
                title = heldEdit.title();
                importedFraming = heldEdit.framing();
                importedPlaque = heldEdit.plaque();
                usesGlow = heldEdit.lighting().glow();
            } else {
                imageWidth = document.width();
                imageHeight = document.height();
                title = paintingTitle;
                importedFraming = framing;
                importedPlaque = plaque;
                usesGlow = glowPainting;
            }
        }
        setDocument(new PaintDocument(source, imageWidth, imageHeight));
        paintingTitle = title;
        framing = importedFraming;
        plaque = importedPlaque;
        glowPainting = usesGlow;
    }

    private void setSourceTexture(BufferedImage source) {
        if (source == null) {
            sourceTexture.close();
            sourceWidth = 0;
            sourceHeight = 0;
            return;
        }
        int imageWidth = source.getWidth();
        int imageHeight = source.getHeight();
        int[] pixels = source.getRGB(0, 0, imageWidth, imageHeight, null, 0, imageWidth);
        sourceTexture.update(pixels, imageWidth, imageHeight);
        sourceWidth = imageWidth;
        sourceHeight = imageHeight;
    }

    private static int displayedBlocks(int pixels) {
        return Mth.clamp(Math.round(pixels / (float) PaintingFormat.PIXELS_PER_BLOCK),
                1, PaintingFormat.MAX_BLOCKS);
    }

    private void setDocument(PaintDocument next) {
        document = next;
        panels = PaintingPanels.SINGLE;
        plaque = PaintingPlaque.NONE;
        plaquePanel = 0;
        initialHeldPixels = null;
        crayonView.reset();
        cropPreviewView.reset();
        widthText = Integer.toString(displayedBlocks(document.width()));
        heightText = Integer.toString(displayedBlocks(document.height()));
        preservedWidthPixels = document.width() % PaintingFormat.PIXELS_PER_BLOCK == 0 ? 0 : document.width();
        preservedHeightPixels = document.height() % PaintingFormat.PIXELS_PER_BLOCK == 0 ? 0 : document.height();
        paintingTitle = "";
        glowPainting = false;
        framing = PaintingFraming.NONE;
        drawMode = false;
        drawingTool = PaintTool.BRUSH;
        rotationDraftAngle = "0";
        previewDirty = true;
        nextPreviewUpdate = 0;
        error = null;
    }

    private void paint() {
        if (!validDimensions() || !validPanels() || isBusy()) {
            return;
        }

        interruptDrawing();
        int imageWidth = document.width();
        int imageHeight = document.height();
        int[] pixels = document.pixels();
        String submittedTitle = paintingTitle;
        PaintingLighting submittedLighting = currentLighting();
        PaintingFraming submittedFraming = framing;
        PaintingPanels submittedPanels = panels;
        PaintingPlaque submittedPlaque = plaque;
        int submittedPlaquePanel = plaquePanel;
        error = null;
        if (heldEdit != null) {
            byte[] unchangedArtwork = heldEdit.originalArtwork(imageWidth, imageHeight, initialHeldPixels, pixels);
            if (unchangedArtwork != null) {
                upload(imageWidth, imageHeight, unchangedArtwork, submittedTitle, submittedLighting, submittedFraming,
                        submittedPanels, submittedPlaque, submittedPlaquePanel);
                return;
            }
        }

        int[] submittedPixels = pixels.clone();
        Minecraft client = minecraft;
        encoding = true;
        rebuildWidgets();
        CompletableFuture.supplyAsync(() -> encode(submittedPixels, imageWidth, imageHeight), Util.ioPool())
                .whenCompleteAsync((png, failure) -> {
                    if (client.screen != this) {
                        return;
                    }
                    encoding = false;
                    if (failure != null) {
                        error = text("encode_failed");
                        rebuildWidgets();
                    } else {
                        upload(imageWidth, imageHeight, png, submittedTitle, submittedLighting, submittedFraming,
                                submittedPanels, submittedPlaque, submittedPlaquePanel);
                    }
                }, client);
    }

    private PaintingLighting currentLighting() {
        if (!glowPainting) {
            return PaintingLighting.NORMAL;
        }
        return heldEdit != null ? heldGlowLighting : PaintClientSettings.glowDefaults();
    }

    private static byte[] encode(int[] pixels, int imageWidth, int imageHeight) {
        try {
            return PaintArtwork.encode(pixels, imageWidth, imageHeight);
        } catch (IOException exception) {
            throw new CompletionException(exception);
        }
    }

    private void upload(int imageWidth, int imageHeight, byte[] png, String title, PaintingLighting lighting,
                        PaintingFraming framing, PaintingPanels panels, PaintingPlaque plaque, int plaquePanel) {
        try {
            pendingPaint = heldEdit == null
                    ? PaintNetwork.paint(hand, imageWidth, imageHeight, png, title, lighting, framing, panels, plaque, plaquePanel)
                    : PaintNetwork.updateHeldPainting(hand, heldEdit.editId(), imageWidth, imageHeight, png, title, lighting, framing, plaque);
            paintDeadline = Util.getMillis() + PAINT_TIMEOUT_MILLIS;
        } catch (RuntimeException exception) {
            error = text("upload_failed");
        }
        rebuildWidgets();
    }

    public void paintFinished(UUID attempt, boolean accepted, Component message) {
        if (!attempt.equals(pendingPaint)) {
            return;
        }
        pendingPaint = null;
        if (accepted) {
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(message, true);
            }
            super.onClose();
        } else {
            error = message;
            rebuildWidgets();
        }
    }

    @Override
    public void tick() {
        if (widthBox != null) {
            PaintingWidgetInput.tickCaret(widthBox);
            PaintingWidgetInput.tickCaret(heightBox);
            PaintingWidgetInput.tickCaret(titleBox);
        }
        if (colorPickerOpen) {
            colorPicker.tick();
        }
        if (rotationPanel != null) {
            rotationPanel.tick();
        }
        if (pendingPaint != null && Util.getMillis() >= paintDeadline) {
            pendingPaint = null;
            error = text("upload_timeout");
            rebuildWidgets();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawMenuBackground(graphics, mouseX, mouseY, partialTick);
        if (projectPanel != null) {
            projectPanel.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (activeOverlay() instanceof PaintEditorPanel editorPanel) {
            if (rotationPanel != null || layersPanel != null) {
                refreshPreview();
            }
            editorPanel.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (decorationsPanel != null) {
            refreshPreview();
            decorationsPanel.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (settingsPanel != null) {
            settingsPanel.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (discardAction != null) {
            renderPanel(graphics, confirmationX, confirmationY, confirmationWidth, CONFIRMATION_HEIGHT);
            graphics.drawCenteredString(font, text("discard_prompt"), width / 2, confirmationY + 15, 0xffffffff);
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        renderPanel(graphics, panelX, panelY, panelWidth, panelHeight);
        if (showTitle()) {
            graphics.drawCenteredString(font, title, width / 2, panelY + 9, 0xffffffff);
        }
        if (document != null) {
            refreshPreview();
            renderEditor(graphics);
        }
        renderStatus(graphics);
        super.render(graphics, colorPickerOpen ? -1 : mouseX, colorPickerOpen ? -1 : mouseY, partialTick);
        if (colorPickerOpen) {
            graphics.nextStratum();
            graphics.fill(0, 0, width, height, 0xaf000000);
            colorPicker.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void refreshPreview() {
        if (!previewDirty || Util.getMillis() < nextPreviewUpdate) {
            return;
        }
        paintingTexture.update(document.pixels(), document.width(), document.height());
        previewDirty = false;
        // The crop outline remains live while expensive photo resampling is rate-limited.
        if (!drawMode && document.smoothness() > 0 && (long) sourceWidth * sourceHeight > 1024 * 1024) {
            nextPreviewUpdate = Util.getMillis() + LARGE_SMOOTH_PREVIEW_INTERVAL_MILLIS;
        }
    }

    private void renderPanel(GuiGraphics graphics, int x, int y, int panelWidth, int panelHeight) {
        graphics.fill(x, y, x + panelWidth, y + panelHeight, PANEL_BACKGROUND);
        PaintingGuiOutline.draw(graphics, x, y, panelWidth, panelHeight, PANEL_BORDER);
    }

    private void renderEditor(GuiGraphics graphics) {
        int left = panelX + MARGIN;
        int insideWidth = panelWidth - 2 * MARGIN;
        int viewportBottom = dimensionY - 16;
        if (drawMode) {
            int areaY = editorControlsY() + BUTTON_HEIGHT + GAP;
            if (toolOptionBelowToolbar()) {
                areaY += BUTTON_HEIGHT + GAP;
            }
            sourceViewport = null;
            renderPaintingView(graphics, left, areaY, insideWidth, viewportBottom - areaY);
        } else {
            int leftWidth = (insideWidth - GAP) / 2;
            int rightX = left + leftWidth + GAP;
            int rightWidth = insideWidth - leftWidth - GAP;
            int labelY = cropPreviewHeaderY() + 6;
            graphics.drawString(font, text("crop_hint"), left, labelY, SECONDARY_COLOR);
            int previewLabelX = rightX + (rightWidth - FIT_BUTTON_WIDTH - GAP) / 2;
            graphics.drawCenteredString(font, text("preview_label"), previewLabelX, labelY, LABEL_COLOR);
            int areaY = cropPreviewHeaderY() + BUTTON_HEIGHT + GAP;
            sourceViewport = drawTexture(graphics, sourceTexture, left, areaY, leftWidth,
                    viewportBottom - areaY, sourceWidth, sourceHeight);
            renderPaintingView(graphics, rightX, areaY, rightWidth, viewportBottom - areaY);
            renderCrop(graphics);
        }
        graphics.drawString(font, text("width"), left, dimensionY - 11, LABEL_COLOR);
        graphics.drawString(font, text("height"), left + DIMENSION_FIELD_WIDTH + GAP, dimensionY - 11, LABEL_COLOR);
        graphics.drawString(font, text("painting_title"), titleX(), dimensionY - 11, LABEL_COLOR);
    }

    private boolean showTitle() {
        if (decorationsButton == null) {
            return true;
        }
        int halfTitleWidth = (font.width(title) + 1) / 2;
        return width / 2 - halfTitleWidth >= topControlsRight() + GAP
                && width / 2 + halfTitleWidth <= decorationsButton.getX() - GAP;
    }

    private void renderPaintingView(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, PREVIEW_BACKGROUND);
        int clipX = x + TEXTURE_PADDING;
        int clipY = y + TEXTURE_PADDING;
        int clipWidth = Math.max(1, width - 2 * TEXTURE_PADDING);
        int clipHeight = Math.max(1, height - 2 * TEXTURE_PADDING);
        paintingClip = new PaintPreviewTexture.Viewport(clipX, clipY, clipWidth, clipHeight);
        paintingFit = PaintPreviewTexture.fit(clipX, clipY, clipWidth, clipHeight,
                document.width(), document.height(), minecraft.getWindow().getGuiScale());
        refreshPaintingViewport();
        graphics.enableScissor(clipX, clipY, clipX + clipWidth, clipY + clipHeight);
        try {
            drawArtwork(graphics, paintingTexture, paintingViewport, paintingClip);
            PaintPanelsPanel.drawSeams(graphics, paintingViewport, panels, document.width(), document.height());
            if (drawMode) {
                BitSet mask = selectionPoints == null ? document.selection() : currentSelectionPreview();
                PaintSelectionOutline.draw(graphics, paintingViewport, paintingClip, document.width(), document.height(),
                        mask, Util.getMillis());
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private PaintCanvasView activePaintingView() {
        return drawMode ? crayonView : cropPreviewView;
    }

    private void refreshPaintingViewport() {
        if (paintingFit != null) {
            paintingViewport = activePaintingView().viewport(paintingFit, paintingClip, minecraft.getWindow().getGuiScale());
        }
    }

    private void zoomCrayonAtCenter(double delta) {
        if (paintingClip != null && !canvasGestureActive()) {
            zoomPaintingView(delta, paintingClip.x() + paintingClip.width() / 2,
                    paintingClip.y() + paintingClip.height() / 2);
        }
    }

    private void zoomPaintingView(double delta, double x, double y) {
        if (drawMode) {
            finishStroke();
        }
        if (activePaintingView().zoom(delta, PaintClientSettings.zoomMultiplier(), x, y,
                paintingFit, paintingClip, minecraft.getWindow().getGuiScale())) {
            refreshPaintingViewport();
        }
    }

    private PaintPreviewTexture.Viewport drawTexture(GuiGraphics graphics, PaintPreviewTexture texture,
                                                     int x, int y, int areaWidth, int areaHeight,
                                                     int imageWidth, int imageHeight) {
        graphics.fill(x, y, x + areaWidth, y + areaHeight, PREVIEW_BACKGROUND);
        PaintPreviewTexture.Viewport bounds = PaintPreviewTexture.fit(x + TEXTURE_PADDING, y + TEXTURE_PADDING,
                Math.max(1, areaWidth - 2 * TEXTURE_PADDING), Math.max(1, areaHeight - 2 * TEXTURE_PADDING),
                imageWidth, imageHeight, minecraft.getWindow().getGuiScale());
        drawArtwork(graphics, texture, bounds, bounds);
        return bounds;
    }

    private void drawArtwork(GuiGraphics graphics, PaintPreviewTexture texture, PaintPreviewTexture.Viewport bounds,
                             PaintPreviewTexture.Viewport clip) {
        int left = Mth.floor(Math.max(bounds.x(), clip.x()));
        int top = Mth.floor(Math.max(bounds.y(), clip.y()));
        int right = Mth.ceil(Math.min(bounds.x() + bounds.width(), clip.x() + clip.width()));
        int bottom = Mth.ceil(Math.min(bounds.y() + bounds.height(), clip.y() + clip.height()));
        if (right > left && bottom > top) {
            CrayonColorPicker.drawCheckerboard(graphics, left, top, right - left, bottom - top);
        }
        texture.draw(graphics, bounds);
    }

    private void renderCrop(GuiGraphics graphics) {
        PaintArtwork.Crop crop = currentCrop();
        int imageLeft = Math.round(sourceViewport.x());
        int imageTop = Math.round(sourceViewport.y());
        int imageRight = Math.round(sourceViewport.x() + sourceViewport.width());
        int imageBottom = Math.round(sourceViewport.y() + sourceViewport.height());
        double scaleX = sourceViewport.width() / sourceWidth;
        double scaleY = sourceViewport.height() / sourceHeight;
        int cropLeft = (int) Math.round(sourceViewport.x() + crop.x() * scaleX);
        int cropTop = (int) Math.round(sourceViewport.y() + crop.y() * scaleY);
        int cropRight = (int) Math.round(sourceViewport.x() + (crop.x() + crop.width()) * scaleX);
        int cropBottom = (int) Math.round(sourceViewport.y() + (crop.y() + crop.height()) * scaleY);
        int shade = 0x98000000;
        graphics.fill(imageLeft, imageTop, imageRight, cropTop, shade);
        graphics.fill(imageLeft, cropBottom, imageRight, imageBottom, shade);
        graphics.fill(imageLeft, cropTop, cropLeft, cropBottom, shade);
        graphics.fill(cropRight, cropTop, imageRight, cropBottom, shade);
        PaintingGuiOutline.draw(graphics, cropLeft, cropTop, Math.max(1, cropRight - cropLeft),
                Math.max(1, cropBottom - cropTop), 0xffffe39a);
    }

    private void renderStatus(GuiGraphics graphics) {
        Component status = error;
        boolean failed = error != null;
        if (projectAction != null) {
            status = choosingFile ? text("choosing_file")
                    : text(projectAction == ProjectAction.SAVE ? "project.saving" : "project.opening");
        } else if (importing) {
            status = text(choosingFile ? "choosing_file" : heldEdit != null && document == null ? "held.loading" : "importing");
        } else if (isPainting()) {
            status = text(heldEdit == null ? "painting" : "held.saving");
        } else if (pickingColor) {
            status = text("eyedropper_hint");
        } else if (status == null && document != null && !validDimensions()) {
            status = text("invalid_size", PaintingFormat.MAX_BLOCKS);
            failed = true;
        } else if (status == null && document != null && !validPanels()) {
            status = text("panels.invalid");
            failed = true;
        } else if (status == null) {
            if (projectNotice != null) {
                status = projectNotice;
            } else if (preservedWidthPixels > 0 || preservedHeightPixels > 0) {
                status = text("held.legacy_size", document.width(), document.height());
            }
        }
        if (status == null) {
            return;
        }
        List<FormattedCharSequence> lines = font.split(status, panelWidth - 2 * MARGIN);
        for (int line = 0; line < Math.min(2, lines.size()); line++) {
            graphics.drawCenteredString(font, lines.get(line), width / 2, statusY + 10 * line,
                    failed ? 0xffff998f : SECONDARY_COLOR);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        var overlay = activeOverlay();
        if (overlay != null) {
            overlay.mouseClicked(event, doubleClick);
            return true;
        }
        double canvasX = canvasMouseX(mouseX);
        double canvasY = canvasMouseY(mouseY);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && discardAction == null && !isBusy()
                && paintingClip != null && paintingClip.contains(canvasX, canvasY)) {
            if (canvasGestureActive()) {
                return true;
            }
            finishStroke();
            cropDrag = null;
            setFocused(null);
            panningCanvas = true;
            return true;
        }
        int left = discardAction == null ? panelX : confirmationX;
        int right = left + (discardAction == null ? panelWidth : confirmationWidth);
        int top = discardAction == null ? panelY : confirmationY;
        int bottom = top + (discardAction == null ? panelHeight : CONFIRMATION_HEIGHT);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (mouseX < left || mouseX >= right || mouseY < top || mouseY >= bottom) {
                onClose();
                return true;
            }
            if (discardAction == null && !isBusy() && document != null) {
                if (drawMode && paintingClip != null && paintingClip.contains(canvasX, canvasY)
                        && paintingViewport.contains(canvasX, canvasY)) {
                    if (panningCanvas) {
                        return true;
                    }
                    setFocused(null);
                    int x = paintingViewport.pixelX(canvasX, document.width());
                    int y = paintingViewport.pixelY(canvasY, document.height());
                    if (pickingColor) {
                        chooseCrayon(document.pixels()[y * document.width() + x]);
                    } else {
                        startDrawing(x, y);
                    }
                    return true;
                }
                if (!drawMode && sourceViewport != null && sourceViewport.contains(canvasX, canvasY)) {
                    panningCanvas = false;
                    setFocused(null);
                    startCropDrag(canvasX, canvasY);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void startDrawing(int x, int y) {
        error = null;
        if (drawingTool == PaintTool.RECTANGLE || drawingTool == PaintTool.LASSO) {
            selectionPoints = new ArrayList<>();
            extendSelection(x, y);
            return;
        }
        if (drawingTool == PaintTool.WAND) {
            document.selectWand(x, y, fillTolerance);
            updateButtons();
            return;
        }
        if (!document.layerVisible(document.activeLayer())) {
            error = text("editor_hidden_layer");
            return;
        }
        if (drawingTool == PaintTool.MOVE) {
            if (document.beginMove(x, y)) {
                moveStart = new PaintPixelTools.Pixel(x, y);
            } else {
                error = text("move_select_first");
            }
            return;
        }
        if (drawingTool == PaintTool.FILL) {
            if (document.fill(x, y, crayonColor, fillTolerance)) {
                rememberCrayonColor(crayonColor);
                artworkChanged();
            }
            return;
        }
        switch (drawingTool) {
            case LINE -> {
                lineEndX = x;
                lineEndY = y;
                document.beginLine(x, y, crayonColor, brushSize);
            }
            case BRUSH -> document.beginStroke(x, y, crayonColor, brushSize);
            case ERASER -> document.beginToolStroke(drawingTool, x, y, 100, brushSize);
            case BURN, DODGE, SMUDGE -> document.beginToolStroke(drawingTool, x, y, effectStrength, brushSize);
            default -> throw new IllegalStateException("Tool does not start a paint stroke: " + drawingTool);
        }
        drawingStroke = true;
        previewDirty = true;
    }

    private void extendSelection(int x, int y) {
        var pixel = new PaintPixelTools.Pixel(x, y);
        int last = selectionPoints.size() - 1;
        if (last >= 0 && selectionPoints.get(last).equals(pixel)) {
            return;
        }
        if (drawingTool == PaintTool.RECTANGLE && last == 1) {
            selectionPoints.set(last, pixel);
        } else {
            selectionPoints.add(pixel);
        }
        selectionPreviewDirty = true;
    }

    private BitSet currentSelectionPreview() {
        if (selectionPreviewDirty) {
            if (drawingTool == PaintTool.RECTANGLE) {
                var start = selectionPoints.get(0);
                var end = selectionPoints.get(selectionPoints.size() - 1);
                selectionPreview = PaintPixelTools.rectangle(document.width(), document.height(), start.x(), start.y(),
                        end.x(), end.y());
            } else {
                selectionPreview = PaintPixelTools.lasso(document.width(), document.height(), selectionPoints);
            }
            selectionPreviewDirty = false;
        }
        return selectionPreview;
    }

    private void cancelSelectionGesture() {
        selectionPoints = null;
        selectionPreview = null;
        selectionPreviewDirty = false;
    }

    private void startCropDrag(double mouseX, double mouseY) {
        double sourceX = (mouseX - sourceViewport.x()) * sourceWidth / sourceViewport.width();
        double sourceY = (mouseY - sourceViewport.y()) * sourceHeight / sourceViewport.height();
        PaintArtwork.Crop crop = currentCrop();
        if (sourceX < crop.x() || sourceX > crop.x() + crop.width()
                || sourceY < crop.y() || sourceY > crop.y() + crop.height()) {
            moveCrop(sourceX - crop.width() / 2, sourceY - crop.height() / 2, crop, document.zoom());
            crop = currentCrop();
        }
        cropDrag = new CropDrag(mouseX, mouseY, crop.x(), crop.y());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        var overlay = activeOverlay();
        if (overlay != null) {
            overlay.mouseDragged(event, dragX, dragY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && panningCanvas && paintingClip != null) {
            if (activePaintingView().pan(canvasMouseX(dragX), canvasMouseY(dragY), paintingFit, paintingClip,
                    minecraft.getWindow().getGuiScale())) {
                refreshPaintingViewport();
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if ((drawingStroke || selectionPoints != null || moveStart != null) && paintingClip != null) {
                updateDrawingAt(mouseX, mouseY);
                return true;
            }
            if (cropDrag != null && sourceViewport != null) {
                double offsetX = (canvasMouseX(mouseX) - cropDrag.mouseX()) * sourceWidth / sourceViewport.width();
                double offsetY = (canvasMouseY(mouseY) - cropDrag.mouseY()) * sourceHeight / sourceViewport.height();
                moveCrop(cropDrag.sourceX() + offsetX, cropDrag.sourceY() + offsetY, currentCrop(), document.zoom());
                return true;
            }
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    private void updateDrawingAt(double mouseX, double mouseY) {
        double x = Mth.clamp(canvasMouseX(mouseX), paintingClip.x(),
                Math.nextDown((double) (paintingClip.x() + paintingClip.width())));
        double y = Mth.clamp(canvasMouseY(mouseY), paintingClip.y(),
                Math.nextDown((double) (paintingClip.y() + paintingClip.height())));
        if (moveStart != null) {
            int deltaX = paintingViewport.pixelX(x, document.width()) - moveStart.x();
            int deltaY = paintingViewport.pixelY(y, document.height()) - moveStart.y();
            if (document.previewMove(deltaX, deltaY)) {
                previewDirty = true;
            }
        } else if (selectionPoints != null) {
            extendSelection(paintingViewport.pixelX(x, document.width()), paintingViewport.pixelY(y, document.height()));
        } else if (drawingLine()) {
            // Let the line renderer clip to the image without changing its slope in the surrounding space.
            lineEndX = (int) Math.floor((x - paintingViewport.x()) * document.width() / paintingViewport.width());
            lineEndY = (int) Math.floor((y - paintingViewport.y()) * document.height() / paintingViewport.height());
            if (document.drawLineTo(lineEndX, lineEndY, snapModifierDown())) {
                previewDirty = true;
            }
        } else {
            int pixelX = paintingViewport.pixelX(x, document.width());
            int pixelY = paintingViewport.pixelY(y, document.height());
            if (drawingTool == PaintTool.BRUSH) {
                document.extendStroke(pixelX, pixelY);
            } else {
                document.extendToolStroke(pixelX, pixelY);
            }
            previewDirty = true;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        var overlay = activeOverlay();
        if (overlay != null) {
            overlay.mouseReleased(event);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && panningCanvas) {
            panningCanvas = false;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && (drawingStroke || selectionPoints != null || moveStart != null || cropDrag != null)) {
            if (canvasGestureActive() && paintingClip != null) {
                updateDrawingAt(mouseX, mouseY);
            }
            if (moveStart != null) {
                moveStart = null;
                if (document.finishMove()) {
                    artworkChanged();
                }
            } else if (selectionPoints != null) {
                document.setSelection(currentSelectionPreview());
                cancelSelectionGesture();
                updateButtons();
            } else {
                finishStroke();
            }
            cropDrag = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    protected boolean onMenuScroll(double mouseX, double mouseY, double horizontalDelta, double verticalDelta) {
        var overlay = activeOverlay();
        if (overlay != null) {
            PaintingWidgetInput.scroll(overlay, mouseX, mouseY, horizontalDelta, verticalDelta);
            return true;
        }
        if (canvasGestureActive()) {
            return true;
        }
        if ((horizontalDelta == 0 || verticalDelta != 0) && discardAction == null && !isBusy()) {
            double x = canvasMouseX(mouseX);
            double y = canvasMouseY(mouseY);
            if (paintingClip != null && paintingClip.contains(x, y)) {
                zoomPaintingView(verticalDelta, x, y);
                return true;
            }
            if (!drawMode && sourceViewport != null && sourceViewport.contains(x, y)) {
                double sourceX = (x - sourceViewport.x()) * sourceWidth / sourceViewport.width();
                double sourceY = (y - sourceViewport.y()) * sourceHeight / sourceViewport.height();
                PaintArtwork.Crop current = currentCrop();
                zoomCrop(verticalDelta, (sourceX - current.x()) / current.width(), (sourceY - current.y()) / current.height());
                return true;
            }
        }
        return super.onMenuScroll(mouseX, mouseY, horizontalDelta, verticalDelta);
    }

    private void zoomCrop(double delta, double anchorX, double anchorY) {
        double step = PaintClientSettings.zoomMultiplier();
        double zoom = Mth.clamp(document.zoom() * Math.pow(step, delta), 1, PaintArtwork.MAX_ZOOM);
        if (zoom == document.zoom()) {
            return;
        }
        PaintArtwork.Crop current = currentCrop();
        PaintArtwork.Crop next = PaintArtwork.crop(sourceWidth, sourceHeight, document.width(),
                document.height(), 0.5, 0.5, zoom);
        // Keep the source point at the same relative crop position unless the image edge clamps the crop.
        moveCrop(current.x() + (current.width() - next.width()) * anchorX,
                current.y() + (current.height() - next.height()) * anchorY, next, zoom);
        cropDrag = null;
    }

    // Mouse events use rounded GUI dimensions. Canvas projection uses framebuffer pixels divided by GUI scale.
    private double canvasMouseX(double mouseX) {
        var window = minecraft.getWindow();
        return mouseX * window.getWidth() / window.getGuiScale() / window.getGuiScaledWidth();
    }

    private double canvasMouseY(double mouseY) {
        var window = minecraft.getWindow();
        return mouseY * window.getHeight() / window.getGuiScale() / window.getGuiScaledHeight();
    }

    private PaintArtwork.Crop currentCrop() {
        return PaintArtwork.crop(sourceWidth, sourceHeight, document.width(), document.height(),
                document.focalX(), document.focalY(), document.zoom());
    }

    private void moveCrop(double x, double y, PaintArtwork.Crop crop, double zoom) {
        changeFrame(cropPosition(x, sourceWidth - crop.width()), cropPosition(y, sourceHeight - crop.height()),
                zoom, document.smoothness());
    }

    private static double cropPosition(double position, double travel) {
        return travel > 0 ? Mth.clamp(position / travel, 0, 1) : 0.5;
    }

    private void changeFrame(double x, double y, double zoom, double smoothness) {
        document.frame(x, y, zoom, smoothness);
        previewDirty = true;
        error = null;
    }

    private boolean drawingLine() {
        return drawingStroke && drawingTool == PaintTool.LINE;
    }

    private boolean canvasGestureActive() {
        return moveStart != null || selectionPoints != null || drawingStroke && drawingTool != PaintTool.BRUSH;
    }

    private boolean snapModifierDown() {
        var window = minecraft.getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    private boolean updateLineModifier(int keyCode, int modifiers) {
        if (!drawingLine() || keyCode != GLFW.GLFW_KEY_LEFT_CONTROL && keyCode != GLFW.GLFW_KEY_RIGHT_CONTROL) {
            return false;
        }
        if (document.drawLineTo(lineEndX, lineEndY, (modifiers & GLFW.GLFW_MOD_CONTROL) != 0)) {
            previewDirty = true;
        }
        return true;
    }

    private void interruptDrawing() {
        if (moveStart != null) {
            moveStart = null;
            document.cancelMove();
            previewDirty = true;
        } else if (selectionPoints != null) {
            cancelSelectionGesture();
        } else if (canvasGestureActive()) {
            drawingStroke = false;
            document.cancelToolStroke();
            previewDirty = true;
            updateButtons();
        } else {
            finishStroke();
        }
    }

    private void finishStroke() {
        if (drawingStroke) {
            drawingStroke = false;
            document.endStroke();
            if (drawingTool == PaintTool.BRUSH || drawingTool == PaintTool.LINE) {
                rememberCrayonColor(crayonColor);
            }
            updateButtons();
        }
    }

    private void rememberCrayonColor(int argb) {
        if (!RECENT_COLORS.isEmpty() && RECENT_COLORS.get(0) == argb) {
            return;
        }
        RECENT_COLORS.remove(Integer.valueOf(argb));
        RECENT_COLORS.add(0, argb);
        if (RECENT_COLORS.size() > PaintClientSettings.MAX_RECENT_COLORS) {
            RECENT_COLORS.remove(PaintClientSettings.MAX_RECENT_COLORS);
        }
        PaintClientSettings.updateRecentColors(RECENT_COLORS);
        updateRecentColorButtons();
    }

    private void undoStroke() {
        if (canvasGestureActive()) {
            interruptDrawing();
            return;
        }
        finishStroke();
        if (document.undo()) {
            previewDirty = true;
            updateButtons();
        }
    }

    private void redoStroke() {
        if (canvasGestureActive()) {
            interruptDrawing();
            return;
        }
        finishStroke();
        if (document.redo()) {
            previewDirty = true;
            updateButtons();
        }
    }

    private boolean applyEditorShortcut(int keyCode, int modifiers) {
        if (document == null || discardAction != null || isBusy() || getFocused() instanceof EditBox) {
            return false;
        }
        PaintEditorShortcut shortcut = PaintClientSettings.editorShortcut(keyCode, modifiers);
        if (shortcut == null) {
            return false;
        }
        switch (shortcut) {
            case EYEDROPPER -> {
                setDrawMode(true);
                if (!pickingColor) {
                    startEyedropper();
                }
            }
            case ROTATE -> {
                if (document.layerVisible(document.activeLayer())) {
                    setDrawMode(true);
                    openRotationPanel();
                }
            }
            case UNDO -> undoStroke();
            case REDO -> redoStroke();
            default -> selectDrawingTool(shortcut.tool());
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        int modifiers = event.modifiers();
        var overlay = activeOverlay();
        if (overlay != null) {
            overlay.keyPressed(event);
            return true;
        }
        if (pickingColor && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            pickingColor = false;
            return true;
        }
        if (canvasGestureActive() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            interruptDrawing();
            return true;
        }
        if (updateLineModifier(keyCode, modifiers)) {
            return true;
        }
        if (applyEditorShortcut(keyCode, modifiers)) {
            return true;
        }
        if (drawMode && document != null && !(getFocused() instanceof EditBox) && discardAction == null && !isBusy()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE && document.clearSelection()) {
                updateButtons();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DELETE && document.selection() != null) {
                interruptDrawing();
                if (document.deleteSelection()) {
                    artworkChanged();
                }
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        int keyCode = event.key();
        int modifiers = event.modifiers();
        var overlay = activeOverlay();
        if (overlay != null) {
            overlay.keyReleased(event);
            return true;
        }
        return updateLineModifier(keyCode, modifiers) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        var overlay = activeOverlay();
        if (overlay != null) {
            overlay.charTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        if (projectPanel != null) {
            projectPanel = null;
        } else if (rotationPanel != null) {
            closeRotation();
        } else if (layersPanel != null) {
            layersPanel = null;
        } else if (panelsPanel != null) {
            closePanels();
        } else if (decorationsPanel != null) {
            decorationsPanel.onClose();
        } else if (settingsPanel != null) {
            closeSettings();
        } else if (colorPickerOpen) {
            closeColorPicker();
        } else if (pickingColor) {
            pickingColor = false;
        } else if (discardAction != null) {
            discardAction = null;
            rebuildWidgets();
        } else if (!isPainting() && projectAction == null) {
            requestDiscard(DiscardAction.CLOSE);
        }
    }

    private void requestDiscard(DiscardAction action) {
        interruptDrawing();
        pickingColor = false;
        panningCanvas = false;
        cropDrag = null;
        if (document == null) {
            perform(action);
        } else {
            discardAction = action;
            rebuildWidgets();
        }
    }

    private void addConfirmationButtons() {
        confirmationWidth = Math.min(MENU_MAX_WIDTH, width - MARGIN);
        confirmationX = (width - confirmationWidth) / 2;
        confirmationY = (height - CONFIRMATION_HEIGHT) / 2;
        int buttonWidth = (confirmationWidth - 2 * MARGIN - GAP) / 2;
        Button keepEditing = addButton("keep_editing", confirmationX + MARGIN, confirmationY + 42, buttonWidth, this::onClose);
        int discardX = confirmationX + confirmationWidth - MARGIN - buttonWidth;
        addButton("discard", discardX, confirmationY + 42, buttonWidth, () -> {
            DiscardAction action = discardAction;
            discardAction = null;
            perform(action);
        });
        setInitialFocus(keepEditing);
    }

    private void perform(DiscardAction action) {
        switch (action) {
            case CLOSE -> super.onClose();
            case IMPORT -> openFile();
            case OPEN_PROJECT -> selectProjectFile(ProjectAction.OPEN);
        }
    }

    @Override
    public void removed() {
        closeSettings();
        sourceTexture.close();
        paintingTexture.close();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean isBusy() {
        return importing || projectAction != null || isPainting();
    }

    private boolean isPainting() {
        return encoding || pendingPaint != null;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.pupsipaintings." + key, args);
    }

    private enum DiscardAction {
        CLOSE,
        IMPORT,
        OPEN_PROJECT
    }

    private enum ProjectAction {
        OPEN,
        SAVE
    }

    private record CropDrag(double mouseX, double mouseY, double sourceX, double sourceY) {
    }

    private final class SmoothnessSlider extends AbstractSliderButton {
        private SmoothnessSlider(int x, int y, int sliderWidth) {
            super(x, y, sliderWidth, BUTTON_HEIGHT, Component.empty(), document.smoothness());
            active = !isBusy();
            setTooltip(Tooltip.create(text("smoothness")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (value == 0 || value == 1) {
                setMessage(text(value == 0 ? "nearest" : "smooth"));
            } else {
                setMessage(text(getWidth() < 96 ? "smoothness_percent" : "smoothness_value", Math.round(value * 100)));
            }
        }

        @Override
        protected void applyValue() {
            changeFrame(document.focalX(), document.focalY(), document.zoom(), value);
        }
    }

    private final class ToolParameterSlider extends AbstractSliderButton {
        private final PaintTool.Parameter parameter;

        private ToolParameterSlider(int x, int y, int sliderWidth, PaintTool.Parameter parameter) {
            super(x, y, sliderWidth, BUTTON_HEIGHT, Component.empty(),
                    (parameter == PaintTool.Parameter.TOLERANCE ? fillTolerance : effectStrength) / 100.0);
            this.parameter = parameter;
            active = !isBusy();
            setTooltip(Tooltip.create(text("tool_option." + parameter.key() + "_hint")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(text("tool_option." + parameter.key(), Math.round(value * 100)));
        }

        @Override
        protected void applyValue() {
            int amount = (int) Math.round(value * 100);
            if (parameter == PaintTool.Parameter.TOLERANCE) {
                fillTolerance = amount;
            } else {
                effectStrength = amount;
            }
        }
    }

    private final class BrushSizeSlider extends AbstractSliderButton {
        private BrushSizeSlider(int x, int y, int sliderWidth) {
            super(x, y, sliderWidth, BUTTON_HEIGHT, Component.empty(), (brushSize - 1.0) / (PaintDocument.MAX_BRUSH_SIZE - 1));
            active = !isBusy();
            setTooltip(Tooltip.create(text("brush_size_hint")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(text(toolbar.sizeOnToolRow() ? "brush_size" : "brush_size_short", brushSize));
        }

        @Override
        protected void applyValue() {
            brushSize = 1 + (int) Math.round(value * (PaintDocument.MAX_BRUSH_SIZE - 1));
        }
    }

    private final class ToolIconButton extends Button {
        private ResourceLocation icon;
        private BooleanSupplier selected = () -> false;

        private ToolIconButton(int x, int y, ResourceLocation icon, String label, Runnable action) {
            this(x, y, BUTTON_HEIGHT, icon, label, action);
        }

        private ToolIconButton(int x, int y, int buttonWidth, ResourceLocation icon, String label, Runnable action) {
            super(x, y, buttonWidth, BUTTON_HEIGHT, text(label), button -> action.run(), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(getMessage()));
            this.icon = icon;
            active = !isBusy();
        }

        private void highlightWhen(BooleanSupplier selected) {
            this.selected = selected;
        }

        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            int x = getX();
            int y = getY();
            int tint = active ? 0xFFFFFFFF : 0xFF999999;
            graphics.blit(RenderPipelines.GUI_TEXTURED, icon, x + (getWidth() - ICON_SIZE) / 2, y + 2, 0, 0,
                    ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, tint);
            if (selected.getAsBoolean()) {
                PaintingGuiOutline.draw(graphics, x, y, getWidth(), getHeight(), 0xffffe39a);
            }
        }
    }

    private final class RecentColorButton extends AbstractButton {
        private int argb;

        private RecentColorButton(int x, int y, int swatchWidth) {
            super(x, y, swatchWidth, BUTTON_HEIGHT, Component.empty());
        }

        private void setRecentColor(Integer color) {
            visible = color != null;
            active = visible && !isBusy();
            if (color != null) {
                argb = color;
                setMessage(text("recent_color", new CrayonColor(argb).hex()));
                setTooltip(Tooltip.create(getMessage()));
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            chooseCrayon(argb);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int outline = crayonColor == argb || isHoveredOrFocused() ? 0xffffe39a : PANEL_BORDER;
            graphics.fill(x, y, x + getWidth(), y + getHeight(), 0xff11141a);
            if (argb >>> 24 < 255) {
                CrayonColorPicker.drawCheckerboard(graphics, x + 2, y + 2, getWidth() - 4, getHeight() - 4);
            }
            graphics.fill(x + 2, y + 2, x + getWidth() - 2, y + getHeight() - 2, argb);
            PaintingGuiOutline.draw(graphics, x, y, getWidth(), getHeight(), outline);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
