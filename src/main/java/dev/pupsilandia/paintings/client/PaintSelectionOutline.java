package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.pupsilandia.paintings.client.PaintPreviewTexture.Viewport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import javax.annotation.Nullable;

final class PaintSelectionOutline {
    private static final int DASH = 4;
    private static final int LIGHT = 0xFFF9F7EE;
    private static final int DARK = 0xFF17191D;
    private static Outline cached;

    private PaintSelectionOutline() {
    }

    static void draw(GuiGraphics graphics, Viewport viewport, Viewport clip, int width, int height,
                     @Nullable BitSet selected, long timeMillis) {
        if (selected == null || selected.isEmpty() || width <= 0 || height <= 0
                || viewport.width() <= 0 || viewport.height() <= 0 || clip.width() <= 0 || clip.height() <= 0) {
            return;
        }
        Outline outline = outline(width, height, selected);
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        int left = (int) Math.ceil(clip.x() * scale);
        int top = (int) Math.ceil(clip.y() * scale);
        int right = (int) Math.floor((clip.x() + clip.width()) * scale);
        int bottom = (int) Math.floor((clip.y() + clip.height()) * scale);
        if (left >= right || top >= bottom) {
            return;
        }
        int movement = Math.floorMod(Math.floorDiv(timeMillis, 125), 2 * DASH);
        float guiPixel = (float) (1 / scale);
        double texelWidth = viewport.width() / (double) width;
        double texelHeight = viewport.height() / (double) height;
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        boolean drawing = false;
        for (Run run : outline.runs()) {
            boolean horizontal = run.horizontal();
            int fixed = physical(horizontal ? viewport.y() : viewport.x(), run.fixed(),
                    horizontal ? texelHeight : texelWidth, scale);
            int fixedMin = horizontal ? top : left;
            int fixedMax = horizontal ? bottom : right;
            if (fixed < fixedMin || fixed > fixedMax) {
                continue;
            }
            fixed = Math.min(fixed, fixedMax - 1);
            double origin = horizontal ? viewport.x() : viewport.y();
            double texel = horizontal ? texelWidth : texelHeight;
            int first = physical(origin, run.start(), texel, scale);
            int cursor = Math.max(first, horizontal ? left : top);
            int end = Math.min(physical(origin, run.end(), texel, scale), horizontal ? right : bottom);
            if (cursor >= end) {
                continue;
            }
            if (!drawing) {
                graphics.flush();
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                drawing = true;
            }
            while (cursor < end) {
                int phase = Math.floorMod(cursor - first - movement, 2 * DASH);
                int stop = Math.min(end, cursor + DASH - phase % DASH);
                int color = phase < DASH ? LIGHT : DARK;
                if (horizontal) {
                    quad(buffer, pose, cursor * guiPixel, fixed * guiPixel, stop * guiPixel, (fixed + 1) * guiPixel, color);
                } else {
                    quad(buffer, pose, fixed * guiPixel, cursor * guiPixel, (fixed + 1) * guiPixel, stop * guiPixel, color);
                }
                cursor = stop;
            }
        }
        if (drawing) {
            BufferUploader.drawWithShader(buffer.end());
        }
    }

    private static int physical(double origin, int index, double texel, double scale) {
        return (int) Math.round((origin + index * texel) * scale);
    }

    private static void quad(BufferBuilder buffer, Matrix4f pose, float left, float top, float right, float bottom,
                             int color) {
        buffer.vertex(pose, left, top, 0).color(color).endVertex();
        buffer.vertex(pose, left, bottom, 0).color(color).endVertex();
        buffer.vertex(pose, right, bottom, 0).color(color).endVertex();
        buffer.vertex(pose, right, top, 0).color(color).endVertex();
    }

    private static Outline outline(int width, int height, BitSet selected) {
        if (cached != null && cached.width() == width && cached.height() == height && cached.mask().equals(selected)) {
            return cached;
        }
        List<Run> runs = new ArrayList<>();
        addRuns(runs, width, height, selected, true);
        addRuns(runs, width, height, selected, false);
        cached = new Outline(width, height, (BitSet) selected.clone(), runs);
        return cached;
    }

    private static void addRuns(List<Run> runs, int width, int height, BitSet mask, boolean horizontal) {
        int fixedLimit = horizontal ? height : width;
        int alongLimit = horizontal ? width : height;
        for (int fixed = 0; fixed <= fixedLimit; fixed++) {
            int start = -1;
            for (int along = 0; along <= alongLimit; along++) {
                boolean inside = along < alongLimit && boundaryAt(width, mask, horizontal, fixed, fixedLimit, along);
                if (inside && start == -1) {
                    start = along;
                } else if (!inside && start != -1) {
                    runs.add(new Run(horizontal, fixed, start, along));
                    start = -1;
                }
            }
        }
    }

    private static boolean boundaryAt(int width, BitSet mask, boolean horizontal, int fixed, int fixedLimit, int along) {
        int index = horizontal ? fixed * width + along : along * width + fixed;
        boolean negative = fixed > 0 && mask.get(index - (horizontal ? width : 1));
        boolean positive = fixed < fixedLimit && mask.get(index);
        return negative != positive;
    }

    private record Run(boolean horizontal, int fixed, int start, int end) {
    }

    private record Outline(int width, int height, BitSet mask, List<Run> runs) {
    }
}
