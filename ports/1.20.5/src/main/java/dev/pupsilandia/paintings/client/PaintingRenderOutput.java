package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class PaintingRenderOutput {
    static final int BLOCK_VERTEX_WORDS = DefaultVertexFormat.BLOCK.getIntegerSize();
    static final int BLOCK_UV_WORD = (DefaultVertexFormat.ELEMENT_POSITION.getByteSize()
            + DefaultVertexFormat.ELEMENT_COLOR.getByteSize()) / Integer.BYTES;

    private PaintingRenderOutput() {
    }

    static BufferBuilder texturedQuads() {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        return buffer;
    }

    static void draw(BufferBuilder buffer) {
        BufferUploader.drawWithShader(buffer.end());
    }

    static void texture(VertexConsumer output, Matrix4f pose, float x, float y, float z,
                        float u, float v, int argb) {
        output.vertex(pose, x, y, z).color(argb).uv(u, v).endVertex();
    }

    static void shadedTexture(VertexConsumer output, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                              int argb, int light, float normalX, float normalY, float normalZ, boolean overlay) {
        output.vertex(pose.pose(), x, y, z).color(argb).uv(u, v);
        if (overlay) {
            output.overlayCoords(OverlayTexture.NO_OVERLAY);
        }
        // Keep the normal transform used before Minecraft 1.20.5 removed the matrix overload.
        Vector3f normal = new Vector3f(normalX, normalY, normalZ).mul(pose.normal());
        output.uv2(light).normal(normal.x, normal.y, normal.z).endVertex();
    }
}
