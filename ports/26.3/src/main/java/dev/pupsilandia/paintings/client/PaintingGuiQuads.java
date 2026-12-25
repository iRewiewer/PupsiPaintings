package dev.pupsilandia.paintings.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.pupsilandia.paintings.client.PaintPreviewTexture.Viewport;
import dev.pupsilandia.paintings.client.mixin.PaintingGuiStateAccessor;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;

final class PaintingGuiQuads {
    private final List<Vertex> vertices = new ArrayList<>();
    private float left = Float.POSITIVE_INFINITY;
    private float top = Float.POSITIVE_INFINITY;
    private float right = Float.NEGATIVE_INFINITY;
    private float bottom = Float.NEGATIVE_INFINITY;

    void add(float x, float y, float u, float v, int argb) {
        vertices.add(new Vertex(x, y, u, v, argb));
        left = Math.min(left, x);
        top = Math.min(top, y);
        right = Math.max(right, x);
        bottom = Math.max(bottom, y);
    }

    void rectangle(float x0, float y0, float x1, float y1, int argb) {
        add(x0, y0, 0, 0, argb);
        add(x0, y1, 0, 0, argb);
        add(x1, y1, 0, 0, argb);
        add(x1, y0, 0, 0, argb);
    }

    void submit(GuiGraphicsExtractor graphics, @Nullable Viewport clip, @Nullable Identifier texture) {
        if (vertices.isEmpty()) {
            return;
        }
        // GUI states are consumed after the screen has restored its matrix stack.
        var pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle bounds = rectangle(Mth.floor(left), Mth.floor(top), Mth.ceil(right), Mth.ceil(bottom), pose);
        ScreenRectangle scissor = null;
        if (clip != null) {
            scissor = rectangle((int) clip.x(), (int) clip.y(),
                    (int) (clip.x() + clip.width()), (int) (clip.y() + clip.height()), pose);
            bounds = bounds.intersection(scissor);
            if (bounds == null) {
                return;
            }
        }

        RenderPipeline pipeline = texture == null ? RenderPipelines.GUI : RenderPipelines.GUI_TEXTURED;
        TextureSetup setup = TextureSetup.noTexture();
        if (texture != null) {
            var image = Minecraft.getInstance().getTextureManager().getTexture(texture);
            setup = TextureSetup.singleTexture(image.getTextureView(), image.getSampler());
        }
        GuiElementRenderState state = new Quads(pipeline, setup, pose, scissor, bounds, List.copyOf(vertices));
        ((PaintingGuiStateAccessor) graphics).pupsipaintings$getGuiRenderState().addGuiElement(state);
    }

    private static ScreenRectangle rectangle(int left, int top, int right, int bottom, Matrix3x2f pose) {
        return new ScreenRectangle(left, top, right - left, bottom - top).transformMaxBounds(pose);
    }

    private record Vertex(float x, float y, float u, float v, int argb) {
    }

    private record Quads(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose,
                         @Nullable ScreenRectangle scissorArea, ScreenRectangle bounds,
                         List<Vertex> vertices) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer output) {
            for (Vertex vertex : vertices) {
                output.addVertexWith2DPose(pose, vertex.x(), vertex.y()).setColor(vertex.argb());
                if (pipeline == RenderPipelines.GUI_TEXTURED) {
                    output.setUv(vertex.u(), vertex.v());
                }
            }
        }
    }
}
