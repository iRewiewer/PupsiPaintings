package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

public final class PaintingRenderOutput {
    private PaintingRenderOutput() {
    }

    static float frameTime(Minecraft client) {
        return client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    public static void litColor(VertexConsumer output, Matrix4f pose, float x, float y, float z, int argb, int light) {
        output.addVertex(pose, x, y, z).setColor(argb).setLight(light);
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
