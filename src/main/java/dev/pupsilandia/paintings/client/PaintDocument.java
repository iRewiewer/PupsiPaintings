package dev.pupsilandia.paintings.client;

import dev.pupsilandia.paintings.PaintingFormat;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;

final class PaintDocument {
    static final int MAX_LAYERS = 16;
    static final int MAX_LAYER_NAME = 64;
    static final int MAX_BRUSH_SIZE = 16;
    private static final int MAX_HISTORY = 16;
    private static final double LINE_SNAP_STEP = Math.PI / 12;

    @Nullable
    private final BufferedImage source;
    private final List<LayerState> layers = new ArrayList<>();
    private final List<Snapshot> undoHistory = new ArrayList<>();
    private final List<Snapshot> redoHistory = new ArrayList<>();
    private int width;
    private int height;
    private int activeLayer;
    private int[] sourceCrop;
    private int[] composite;
    private double focalX = 0.5;
    private double focalY = 0.5;
    private double zoom = 1.0;
    private double smoothness;
    @Nullable private BitSet selection;
    @Nullable private Stroke stroke;
    @Nullable private RotationPreview rotation;
    @Nullable private MovePreview move;

    PaintDocument(@Nullable BufferedImage source, int width, int height) {
        this(source, width, height, true);
    }

    private PaintDocument(@Nullable BufferedImage source, int width, int height, boolean initialLayers) {
        checkSize(width, height);
        this.source = source;
        this.width = width;
        this.height = height;
        if (initialLayers) {
            var base = new int[width * height];
            if (source == null) {
                Arrays.fill(base, 0xFFFFFFFF);
                layers.add(new LayerState("Background", true, false, width, height, base, null));
            } else {
                layers.add(new LayerState("Image", true, true, width, height, base, new BitSet()));
            }
            layers.add(newLayer("Layer 1"));
            activeLayer = source == null ? 1 : 0;
        }
    }

    int width() {
        return width;
    }

    int height() {
        return height;
    }

    double focalX() {
        return focalX;
    }

    double focalY() {
        return focalY;
    }

    double zoom() {
        return zoom;
    }

    double smoothness() {
        return smoothness;
    }

    void resize(int newWidth, int newHeight) {
        checkSize(newWidth, newHeight);
        if (width == newWidth && height == newHeight) {
            return;
        }

        finishEdits();
        selection = resizeMask(selection, width, height, newWidth, newHeight);
        // Keep authored layers at their original sizes so a temporary resize does not erase marks.
        width = newWidth;
        height = newHeight;
        sourceCrop = null;
        composite = null;
    }

    void frame(double focalX, double focalY, double zoom, double smoothness) {
        if (this.focalX == focalX && this.focalY == focalY && this.zoom == zoom && this.smoothness == smoothness) {
            return;
        }
        finishEdits();
        this.focalX = focalX;
        this.focalY = focalY;
        this.zoom = zoom;
        this.smoothness = smoothness;
        sourceCrop = null;
        composite = null;
    }

    int layerCount() {
        return layers.size();
    }

    int activeLayer() {
        return activeLayer;
    }

    String layerName(int index) {
        return layers.get(index).name();
    }

    boolean layerVisible(int index) {
        return layers.get(index).visible();
    }

    boolean addLayer() {
        if (layers.size() >= MAX_LAYERS) {
            return false;
        }
        finishEdits();
        recordChange();
        int number = 1;
        while (hasLayerName("Layer " + number)) {
            number++;
        }
        layers.add(++activeLayer, newLayer("Layer " + number));
        composite = null;
        return true;
    }

    private boolean hasLayerName(String name) {
        return layers.stream().anyMatch(layer -> layer.name().equals(name));
    }

    private LayerState newLayer(String name) {
        return new LayerState(name, true, false, width, height, new int[width * height], null);
    }

    boolean selectLayer(int index) {
        if (!validLayer(index) || index == activeLayer) {
            return false;
        }
        finishEdits();
        activeLayer = index;
        return true;
    }

    boolean toggleLayerVisibility(int index) {
        if (!validLayer(index)) {
            return false;
        }
        finishEdits();
        recordChange();
        LayerState layer = layers.get(index);
        layers.set(index, new LayerState(layer.name(), !layer.visible(), layer.sourceBacked(), layer.width(),
                layer.height(), layer.pixels(), layer.overrides()));
        composite = null;
        return true;
    }

    boolean moveLayer(int direction) {
        int destination = activeLayer + Integer.signum(direction);
        if (!validLayer(destination) || destination == activeLayer) {
            return false;
        }
        finishEdits();
        recordChange();
        layers.add(destination, layers.remove(activeLayer));
        activeLayer = destination;
        composite = null;
        return true;
    }

    boolean deleteLayer() {
        if (layers.size() == 1) {
            return false;
        }
        finishEdits();
        recordChange();
        layers.remove(activeLayer);
        activeLayer = Math.min(activeLayer, layers.size() - 1);
        composite = null;
        return true;
    }

    boolean mergeDown() {
        int lower = lowerVisibleLayer();
        if (lower < 0) {
            return false;
        }
        finishEdits();
        recordChange();
        LayerState top = layers.get(activeLayer);
        LayerState baseLayer = layers.get(lower);
        LayerState merged = baseLayer;
        for (int index = 0; index < width * height; index++) {
            int x = index % width;
            int y = index / width;
            int paint = resolvedPixel(top, x, y);
            if (paint >>> 24 != 0) {
                int base = resolvedPixel(baseLayer, x, y);
                int result = over(paint, base);
                if (base != result) {
                    if (merged == baseLayer) {
                        merged = writableAtSize(baseLayer);
                    }
                    writePixel(merged, index, result);
                }
            }
        }
        layers.set(lower, merged);
        layers.remove(activeLayer);
        activeLayer = lower;
        composite = null;
        return true;
    }

    boolean canMergeDown() {
        return lowerVisibleLayer() >= 0;
    }

    private int lowerVisibleLayer() {
        if (layerVisible(activeLayer)) {
            for (int index = activeLayer - 1; index >= 0; index--) {
                if (layerVisible(index)) {
                    return index;
                }
            }
        }
        return -1;
    }

    private boolean validLayer(int index) {
        return index >= 0 && index < layers.size();
    }

    @Nullable
    BitSet selection() {
        if (move != null) {
            return copyMask(move.selection());
        }
        return copyMask(rotation == null ? selection : rotation.result().selection());
    }

    boolean setSelection(@Nullable BitSet selected) {
        BitSet next = copyMask(selected);
        if (next != null && next.length() > width * height) {
            next.clear(width * height, next.length());
        }
        if (Objects.equals(selection, next) && rotation == null && move == null) {
            return false;
        }
        finishEdits();
        selection = next;
        return true;
    }

    boolean clearSelection() {
        return setSelection(null);
    }

    boolean selectWand(int x, int y, int tolerance) {
        finishEdits();
        if (!onCanvas(x, y)) {
            return false;
        }
        // Sample what the user sees, even while the active paint layer is empty or hidden.
        return setSelection(PaintPixelTools.contiguous(pixels(), width, height, x, y, tolerance, null));
    }

    boolean fill(int x, int y, int argb, int tolerance) {
        finishEdits();
        if (!onCanvas(x, y) || !layerVisible(activeLayer) || argb >>> 24 == 0) {
            return false;
        }
        int[] pixels = resolvedPixels(layers.get(activeLayer));
        BitSet region = PaintPixelTools.contiguous(pixels, width, height, x, y, tolerance, selection);
        stroke = new Stroke(PaintTool.BRUSH, layers.get(activeLayer), x, y, argb, 1, 1);
        for (int index = region.nextSetBit(0); index >= 0; index = region.nextSetBit(index + 1)) {
            writeStrokePixel(index % width, index / width, over(argb, pixels[index]));
        }
        return commitStroke();
    }

    boolean deleteSelection() {
        finishEdits();
        if (selection == null || selection.isEmpty() || !layerVisible(activeLayer)) {
            return false;
        }
        stroke = new Stroke(PaintTool.ERASER, layers.get(activeLayer), 0, 0, 0, 1, 1);
        for (int index = selection.nextSetBit(0); index >= 0; index = selection.nextSetBit(index + 1)) {
            writeStrokePixel(index % width, index / width, 0);
        }
        return commitStroke();
    }

    // Read on the client thread. Take a copy when handing the pixels to a worker.
    int[] pixels() {
        if (composite == null) {
            composite = new int[width * height];
            for (int layer = 0; layer < layers.size(); layer++) {
                if (!layers.get(layer).visible()) {
                    continue;
                }
                int[] pixels = layer == activeLayer && rotation != null ? rotation.result().pixels()
                        : resolvedPixels(viewLayer(layer));
                for (int index = 0; index < composite.length; index++) {
                    composite[index] = over(pixels[index], composite[index]);
                }
            }
        }
        return composite;
    }

    void beginStroke(int x, int y, int argb, int brushSize) {
        beginDrawing(PaintTool.BRUSH, x, y, argb, 1, brushSize);
    }

    void extendStroke(int x, int y) {
        if (stroke != null && stroke.tool == PaintTool.BRUSH) {
            extendDrawing(x, y);
        }
    }

    void beginLine(int x, int y, int argb, int brushSize) {
        beginDrawing(PaintTool.LINE, x, y, argb, 1, brushSize);
    }

    boolean drawLineTo(int x, int y, boolean snap) {
        if (stroke == null || stroke.tool != PaintTool.LINE) {
            return false;
        }
        double deltaX = (double) x - stroke.startX;
        double deltaY = (double) y - stroke.startY;
        if (snap) {
            int angleStep = (int) Math.round(Math.atan2(deltaY, deltaX) / LINE_SNAP_STEP);
            double angle = angleStep * LINE_SNAP_STEP;
            double length = Math.hypot(deltaX, deltaY);
            // Preserve exact cardinal directions when starting on a canvas edge.
            deltaX = Math.abs(angleStep) == 6 ? 0 : Math.cos(angle) * length;
            deltaY = angleStep % 12 == 0 ? 0 : Math.sin(angle) * length;
        }
        double clip = Math.min(1, Math.min(lineFraction(stroke.startX, width - 1, deltaX),
                lineFraction(stroke.startY, height - 1, deltaY)));
        int endX = (int) Math.round(stroke.startX + clip * deltaX);
        int endY = (int) Math.round(stroke.startY + clip * deltaY);
        if (endX == stroke.lastX && endY == stroke.lastY) {
            return false;
        }
        boolean previousLineChanged = !stroke.modified.isEmpty();
        restoreStrokePixels();
        stroke.lastX = endX;
        stroke.lastY = endY;
        visitSegment(stroke.startX, stroke.startY, endX, endY, this::stamp);
        return previousLineChanged || !stroke.modified.isEmpty();
    }

    void cancelLine() {
        if (stroke != null && stroke.tool == PaintTool.LINE) {
            cancelToolStroke();
        }
    }

    void beginToolStroke(PaintTool tool, int x, int y, int strength, int brushSize) {
        switch (tool) {
            case ERASER, BURN, DODGE, SMUDGE ->
                    beginDrawing(tool, x, y, 0, clamp(strength / 100.0, 0, 1), brushSize);
            default -> throw new IllegalArgumentException("Tool does not use a pixel stroke: " + tool);
        }
    }

    void extendToolStroke(int x, int y) {
        if (stroke != null && stroke.tool != PaintTool.BRUSH && stroke.tool != PaintTool.LINE) {
            extendDrawing(x, y);
        }
    }

    void cancelToolStroke() {
        if (stroke != null) {
            if (!stroke.modified.isEmpty()) {
                composite = null;
            }
            stroke = null;
        }
    }

    private void beginDrawing(PaintTool tool, int x, int y, int argb, double strength, int brushSize) {
        finishEdits();
        if (!onCanvas(x, y) || !layerVisible(activeLayer) || strength == 0
                || ((tool == PaintTool.BRUSH || tool == PaintTool.LINE) && argb >>> 24 == 0)) {
            return;
        }
        stroke = new Stroke(tool, layers.get(activeLayer), x, y, argb, strength, brushSize);
        if (tool == PaintTool.SMUDGE) {
            sampleSmudgeBrush(x, y);
        }
        stamp(x, y);
    }

    private void sampleSmudgeBrush(int x, int y) {
        int size = stroke.brushSize;
        int offset = (size - 1) / 2;
        // Carry the matching patch of colour as the footprint moves across the canvas.
        for (int row = 0; row < size; row++) {
            int sampleY = Math.max(0, Math.min(height - 1, y - offset + row));
            for (int column = 0; column < size; column++) {
                int sampleX = Math.max(0, Math.min(width - 1, x - offset + column));
                stroke.carried[row * size + column] = resolvedPixel(stroke.original, sampleX, sampleY);
            }
        }
    }

    private void extendDrawing(int x, int y) {
        x = Math.max(0, Math.min(width - 1, x));
        y = Math.max(0, Math.min(height - 1, y));
        visitSegment(stroke.lastX, stroke.lastY, x, y, this::stamp);
        stroke.lastX = x;
        stroke.lastY = y;
    }

    private void stamp(int x, int y) {
        int size = stroke.brushSize;
        if (size == 1) {
            mark(x, y, 0);
            return;
        }
        // Even diameters center between pixels and extend one extra pixel right and down.
        int offset = (size - 1) / 2;
        for (int row = 0; row < size; row++) {
            int pixelY = y - offset + row;
            if (pixelY < 0 || pixelY >= height) {
                continue;
            }
            int dy = 2 * row - size + 1;
            for (int column = 0; column < size; column++) {
                int pixelX = x - offset + column;
                int dx = 2 * column - size + 1;
                if (pixelX >= 0 && pixelX < width && dx * dx + dy * dy <= size * size) {
                    mark(pixelX, pixelY, row * size + column);
                }
            }
        }
    }

    private void mark(int x, int y, int brushIndex) {
        int index = y * width + x;
        if ((selection != null && !selection.get(index)) || stroke.visited.get(index)) {
            return;
        }
        stroke.visited.set(index);
        // Revisited pixels use the original layer and only receive ink once in each gesture.
        int previous = resolvedPixel(stroke.original, x, y);
        int next = switch (stroke.tool) {
            case BRUSH, LINE -> over(stroke.argb, previous);
            case ERASER -> erase(previous, stroke.strength);
            case BURN -> PaintPixelTools.burn(previous, stroke.strength);
            case DODGE -> PaintPixelTools.dodge(previous, stroke.strength);
            case SMUDGE -> stroke.carried[brushIndex] =
                    PaintPixelTools.smudge(previous, stroke.carried[brushIndex], stroke.strength);
            default -> previous;
        };
        writeStrokePixel(x, y, next);
    }

    private static int erase(int argb, double strength) {
        int alpha = (int) Math.round((argb >>> 24) * (1 - strength));
        return alpha == 0 ? 0 : (argb & 0x00FFFFFF) | alpha << 24;
    }

    private void writeStrokePixel(int x, int y, int argb) {
        if (argb == resolvedPixel(stroke.original, x, y)) {
            return;
        }
        int index = y * width + x;
        if (stroke.edit == null) {
            stroke.edit = writableAtSize(stroke.original);
        }
        writePixel(stroke.edit, index, argb);
        stroke.modified.set(index);
        updateCompositePixel(index);
    }

    private void restoreStrokePixels() {
        if (stroke.edit != null) {
            for (int index = stroke.modified.nextSetBit(0); index >= 0;
                 index = stroke.modified.nextSetBit(index + 1)) {
                LayerState original = stroke.original;
                int originalIndex = layerIndex(original, index % width, index / width);
                stroke.edit.pixels()[index] = original.pixels()[originalIndex];
                if (stroke.edit.sourceBacked()) {
                    stroke.edit.overrides().set(index, original.overrides().get(originalIndex));
                }
                updateCompositePixel(index);
            }
        }
        stroke.modified.clear();
        stroke.visited.clear();
    }

    private void updateCompositePixel(int index) {
        if (composite != null) {
            int combined = 0;
            for (int layer = 0; layer < layers.size(); layer++) {
                LayerState visible = viewLayer(layer);
                if (visible.visible()) {
                    combined = over(resolvedPixel(visible, index % width, index / width), combined);
                }
            }
            composite[index] = combined;
        }
    }

    void endStroke() {
        commitStroke();
    }

    private boolean commitStroke() {
        Stroke finished = stroke;
        stroke = null;
        if (finished == null || finished.modified.isEmpty()) {
            return false;
        }
        recordChange();
        layers.set(activeLayer, finished.edit);
        return true;
    }

    boolean previewRotation(double clockwiseDegrees) {
        endStroke();
        cancelMove();
        if (!Double.isFinite(clockwiseDegrees) || !layerVisible(activeLayer)) {
            return false;
        }
        double degrees = clockwiseDegrees % 360;
        if (degrees == 0) {
            return cancelRotation();
        }
        if (rotation != null && rotation.degrees() == degrees) {
            return false;
        }
        int[] original = rotation == null ? resolvedPixels(layers.get(activeLayer)) : rotation.original();
        rotation = new RotationPreview(degrees, original,
                PaintPixelTools.rotate(original, width, height, selection, degrees));
        composite = null;
        return true;
    }

    boolean applyRotation() {
        if (rotation == null) {
            return false;
        }
        var result = rotation.result();
        boolean pixelsChanged = !Arrays.equals(rotation.original(), result.pixels());
        boolean selectionChanged = !Objects.equals(selection, result.selection());
        cancelRotation();
        if (!pixelsChanged && !selectionChanged) {
            return false;
        }
        recordChange();
        if (pixelsChanged) {
            LayerState edited = writableAtSize(layers.get(activeLayer));
            if (selection == null) {
                System.arraycopy(result.pixels(), 0, edited.pixels(), 0, width * height);
                if (edited.sourceBacked()) {
                    edited.overrides().set(0, width * height);
                }
            } else {
                BitSet affected = copyMask(selection);
                if (result.selection() != null) {
                    affected.or(result.selection());
                }
                for (int index = affected.nextSetBit(0); index >= 0; index = affected.nextSetBit(index + 1)) {
                    writePixel(edited, index, result.pixels()[index]);
                }
            }
            layers.set(activeLayer, edited);
        }
        selection = copyMask(result.selection());
        return true;
    }

    boolean cancelRotation() {
        if (rotation == null) {
            return false;
        }
        rotation = null;
        composite = null;
        return true;
    }

    boolean beginMove(int x, int y) {
        finishEdits();
        if (!onCanvas(x, y) || !layerVisible(activeLayer) || selection == null || !selection.get(y * width + x)) {
            return false;
        }
        int left = width;
        int right = 0;
        int top = selection.nextSetBit(0) / width;
        int bottom = (selection.length() - 1) / width;
        for (int index = selection.nextSetBit(0); index >= 0; index = selection.nextSetBit(index + 1)) {
            left = Math.min(left, index % width);
            right = Math.max(right, index % width);
        }
        LayerState layer = layers.get(activeLayer);
        move = new MovePreview(resolvedPixels(layer), -left, width - 1 - right, -top, height - 1 - bottom,
                0, 0, layer, selection);
        return true;
    }

    boolean previewMove(int deltaX, int deltaY) {
        if (move == null) {
            return false;
        }
        int x = Math.max(move.minDeltaX(), Math.min(move.maxDeltaX(), deltaX));
        int y = Math.max(move.minDeltaY(), Math.min(move.maxDeltaY(), deltaY));
        if (x == move.deltaX() && y == move.deltaY()) {
            return false;
        }

        LayerState original = layers.get(activeLayer);
        LayerState edited = original;
        BitSet shifted = selection;
        if (x != 0 || y != 0) {
            int offset = y * width + x;
            shifted = new BitSet(width * height);
            for (int from = selection.nextSetBit(0); from >= 0; from = selection.nextSetBit(from + 1)) {
                shifted.set(from + offset);
            }
            BitSet affected = copyMask(selection);
            affected.or(shifted);
            int[] pixels = move.original();
            for (int index = affected.nextSetBit(0); index >= 0; index = affected.nextSetBit(index + 1)) {
                int previous = pixels[index];
                // Clear the source before compositing from the original, including overlapping moves.
                int next = selection.get(index) ? 0 : previous;
                if (shifted.get(index)) {
                    next = over(pixels[index - offset], next);
                }
                if (next != previous) {
                    if (edited == original) {
                        edited = writableAtSize(original);
                    }
                    writePixel(edited, index, next);
                }
            }
        }
        move = new MovePreview(move.original(), move.minDeltaX(), move.maxDeltaX(), move.minDeltaY(), move.maxDeltaY(),
                x, y, edited, shifted);
        composite = null;
        return true;
    }

    boolean finishMove() {
        if (move == null) {
            return false;
        }
        var finished = move;
        cancelMove();
        if (finished.deltaX() == 0 && finished.deltaY() == 0) {
            return false;
        }
        recordChange();
        layers.set(activeLayer, finished.layer());
        selection = finished.selection();
        return true;
    }

    void cancelMove() {
        if (move != null) {
            move = null;
            composite = null;
        }
    }

    boolean canUndo() {
        return (stroke != null && !stroke.modified.isEmpty()) || !undoHistory.isEmpty();
    }

    boolean canRedo() {
        return (stroke == null || stroke.modified.isEmpty()) && !redoHistory.isEmpty();
    }

    boolean undo() {
        return restore(undoHistory, redoHistory);
    }

    boolean redo() {
        return restore(redoHistory, undoHistory);
    }

    private boolean restore(List<Snapshot> history, List<Snapshot> opposite) {
        finishEdits();
        if (history.isEmpty()) {
            return false;
        }
        opposite.add(snapshot());
        Snapshot prior = history.remove(history.size() - 1);
        layers.clear();
        layers.addAll(prior.layers());
        activeLayer = prior.activeLayer();
        selection = resizeMask(prior.selection(), prior.width(), prior.height(), width, height);
        composite = null;
        return true;
    }

    private void finishEdits() {
        endStroke();
        cancelRotation();
        cancelMove();
    }

    private void recordChange() {
        if (undoHistory.size() >= MAX_HISTORY) {
            undoHistory.remove(0);
        }
        undoHistory.add(snapshot());
        redoHistory.clear();
    }

    private Snapshot snapshot() {
        return new Snapshot(List.copyOf(layers), activeLayer, selection, width, height);
    }

    Project project() {
        var copies = layers.stream().map(PaintDocument::copyLayer).toList();
        return new Project(source, width, height, focalX, focalY, zoom, smoothness, activeLayer, copies);
    }

    static PaintDocument open(Project project) {
        if (project.layers().isEmpty() || project.layers().size() > MAX_LAYERS
                || project.activeLayer() < 0 || project.activeLayer() >= project.layers().size()) {
            throw new IllegalArgumentException("Invalid layer list or active layer");
        }
        if (project.layers().stream().filter(LayerState::sourceBacked).count() > (project.source() == null ? 0 : 1)) {
            throw new IllegalArgumentException("Project has invalid source-backed layers");
        }
        var document = new PaintDocument(project.source(), project.width(), project.height(), false);
        document.focalX = clamp(project.focalX(), 0, 1);
        document.focalY = clamp(project.focalY(), 0, 1);
        document.zoom = clamp(project.zoom(), 1, PaintArtwork.MAX_ZOOM);
        document.smoothness = clamp(project.smoothness(), 0, 1);
        for (LayerState layer : project.layers()) {
            checkSize(layer.width(), layer.height());
            if (layer.name() == null || layer.name().length() > MAX_LAYER_NAME
                    || layer.pixels().length != layer.width() * layer.height()
                    || layer.sourceBacked() != (layer.overrides() != null)
                    || (layer.overrides() != null && layer.overrides().length() > layer.pixels().length)) {
                throw new IllegalArgumentException("Invalid project layer");
            }
            document.layers.add(copyLayer(layer));
        }
        document.activeLayer = project.activeLayer();
        return document;
    }

    private static LayerState copyLayer(LayerState layer) {
        return new LayerState(layer.name(), layer.visible(), layer.sourceBacked(), layer.width(), layer.height(),
                layer.pixels().clone(), copyMask(layer.overrides()));
    }

    private LayerState viewLayer(int index) {
        if (index == activeLayer) {
            if (move != null) {
                return move.layer();
            }
            if (stroke != null && stroke.edit != null) {
                return stroke.edit;
            }
        }
        return layers.get(index);
    }

    private int[] resolvedPixels(LayerState layer) {
        if (!layer.sourceBacked() && layer.width() == width && layer.height() == height) {
            return layer.pixels();
        }
        int[] resolved = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                resolved[y * width + x] = resolvedPixel(layer, x, y);
            }
        }
        return resolved;
    }

    private int resolvedPixel(LayerState layer, int x, int y) {
        int index = layerIndex(layer, x, y);
        if (!layer.sourceBacked() || layer.overrides().get(index)) {
            return layer.pixels()[index];
        }
        if (sourceCrop == null) {
            var crop = PaintArtwork.crop(source.getWidth(), source.getHeight(), width, height, focalX, focalY, zoom);
            sourceCrop = PaintArtwork.resize(source, crop, width, height, smoothness);
        }
        return sourceCrop[y * width + x];
    }

    private LayerState writableAtSize(LayerState layer) {
        if (width == layer.width() && height == layer.height()) {
            return copyLayer(layer);
        }
        var pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = layer.pixels()[layerIndex(layer, x, y)];
            }
        }
        return new LayerState(layer.name(), layer.visible(), layer.sourceBacked(), width, height, pixels,
                resizeMask(layer.overrides(), layer.width(), layer.height(), width, height));
    }

    private int layerIndex(LayerState layer, int x, int y) {
        return nearestIndex(y, layer.height(), height) * layer.width() + nearestIndex(x, layer.width(), width);
    }

    private static void writePixel(LayerState layer, int index, int argb) {
        layer.pixels()[index] = argb;
        if (layer.sourceBacked()) {
            layer.overrides().set(index);
        }
    }

    @Nullable
    private static BitSet resizeMask(@Nullable BitSet mask, int oldWidth, int oldHeight, int width, int height) {
        if (mask == null || (oldWidth == width && oldHeight == height)) {
            return copyMask(mask);
        }
        var resized = new BitSet(width * height);
        for (int y = 0; y < height; y++) {
            int row = nearestIndex(y, oldHeight, height) * oldWidth;
            for (int x = 0; x < width; x++) {
                if (mask.get(row + nearestIndex(x, oldWidth, width))) {
                    resized.set(y * width + x);
                }
            }
        }
        return resized;
    }

    @Nullable
    private static BitSet copyMask(@Nullable BitSet mask) {
        return mask == null ? null : (BitSet) mask.clone();
    }

    private static int nearestIndex(int index, int oldSize, int newSize) {
        return (2 * index + 1) * oldSize / (2 * newSize);
    }

    private boolean onCanvas(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    private static double lineFraction(int start, int limit, double delta) {
        if (delta > 0) {
            return (limit - start) / delta;
        }
        return delta < 0 ? -start / delta : 1;
    }

    private static void visitSegment(int fromX, int fromY, int x, int y, PixelVisitor visitor) {
        int dx = Math.abs(x - fromX);
        int dy = -Math.abs(y - fromY);
        int stepX = fromX < x ? 1 : -1;
        int stepY = fromY < y ? 1 : -1;
        int error = dx + dy;
        // Bresenham gives every drawing tool the same one-pixel raster between inclusive endpoints.
        while (true) {
            visitor.visit(fromX, fromY);
            if (fromX == x && fromY == y) {
                return;
            }
            int twiceError = 2 * error;
            if (twiceError >= dy) {
                error += dy;
                fromX += stepX;
            }
            if (twiceError <= dx) {
                error += dx;
                fromY += stepY;
            }
        }
    }

    private static int over(int front, int back) {
        int frontAlpha = front >>> 24;
        if (frontAlpha == 0) {
            return back;
        }
        if (frontAlpha == 255 || back >>> 24 == 0) {
            return front;
        }
        int frontWeight = frontAlpha * 255;
        int backWeight = (back >>> 24) * (255 - frontAlpha);
        int weight = frontWeight + backWeight;
        int alpha = (weight + 127) / 255;
        int red = blendChannel(front >>> 16, back >>> 16, frontWeight, backWeight, weight);
        int green = blendChannel(front >>> 8, back >>> 8, frontWeight, backWeight, weight);
        int blue = blendChannel(front, back, frontWeight, backWeight, weight);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int blendChannel(int front, int back, int frontWeight, int backWeight, int weight) {
        return ((front & 255) * frontWeight + (back & 255) * backWeight + weight / 2) / weight;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Double.isFinite(value) ? Math.min(maximum, Math.max(minimum, value)) : minimum;
    }

    private static void checkSize(int width, int height) {
        if (!PaintingFormat.isWallSize(width, height)) {
            throw new IllegalArgumentException("Invalid painting dimensions: " + width + " x " + height);
        }
    }

    @FunctionalInterface
    private interface PixelVisitor {
        void visit(int x, int y);
    }

    private static final class Stroke {
        private final PaintTool tool;
        private final LayerState original;
        private final int startX;
        private final int startY;
        private final int argb;
        private final double strength;
        private final int brushSize;
        private final int[] carried;
        private final BitSet visited = new BitSet();
        private final BitSet modified = new BitSet();
        private int lastX;
        private int lastY;
        private LayerState edit;

        private Stroke(PaintTool tool, LayerState original, int x, int y, int argb, double strength, int brushSize) {
            this.tool = tool;
            this.original = original;
            this.startX = x;
            this.startY = y;
            this.lastX = x;
            this.lastY = y;
            this.argb = argb;
            this.strength = strength;
            this.brushSize = Math.max(1, Math.min(MAX_BRUSH_SIZE, brushSize));
            this.carried = tool == PaintTool.SMUDGE ? new int[this.brushSize * this.brushSize] : null;
        }
    }

    private record Snapshot(List<LayerState> layers, int activeLayer, @Nullable BitSet selection, int width, int height) {
    }

    private record RotationPreview(double degrees, int[] original, PaintPixelTools.Rotation result) {
    }

    private record MovePreview(int[] original, int minDeltaX, int maxDeltaX, int minDeltaY, int maxDeltaY,
                               int deltaX, int deltaY, LayerState layer, BitSet selection) {
    }

    record LayerState(String name, boolean visible, boolean sourceBacked, int width, int height, int[] pixels,
                      @Nullable BitSet overrides) {
    }

    record Project(@Nullable BufferedImage source, int width, int height, double focalX, double focalY, double zoom,
                   double smoothness, int activeLayer, List<LayerState> layers) {
    }
}
