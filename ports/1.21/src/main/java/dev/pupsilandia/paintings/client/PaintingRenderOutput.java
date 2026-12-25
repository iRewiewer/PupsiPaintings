package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

public final class PaintingRenderOutput {
    static final int BLOCK_VERTEX_WORDS = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
    static final int BLOCK_UV_WORD = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0) / Integer.BYTES;

    private PaintingRenderOutput() {
    }

    static float frameTime(Minecraft client) {
        return client.getTimer().getGameTimeDeltaPartialTick(true);
    }

    static BufferBuilder coloredQuads() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    static BufferBuilder texturedQuads() {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    static void draw(BufferBuilder buffer) {
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    static void color(VertexConsumer output, Matrix4f pose, float x, float y, float z, int argb) {
        output.addVertex(pose, x, y, z).setColor(argb);
    }

    public static void litColor(VertexConsumer output, Matrix4f pose, float x, float y, float z, int argb, int light) {
        output.addVertex(pose, x, y, z).setColor(argb).setLight(light);
    }

    static void texture(VertexConsumer output, Matrix4f pose, float x, float y, float z,
                        float u, float v, int argb) {
        output.addVertex(pose, x, y, z).setUv(u, v).setColor(argb);
    }

    static void shadedTexture(VertexConsumer output, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                              int argb, int light, float normalX, float normalY, float normalZ, boolean overlay) {
        output.addVertex(pose, x, y, z).setColor(argb).setUv(u, v);
        if (overlay) {
            output.setOverlay(OverlayTexture.NO_OVERLAY);
        }
        output.setLight(light).setNormal(pose, normalX, normalY, normalZ);
    }
}
