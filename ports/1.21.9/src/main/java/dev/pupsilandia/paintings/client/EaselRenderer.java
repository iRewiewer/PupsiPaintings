package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.easel.EaselEntity;
import dev.pupsilandia.paintings.easel.EaselSettingsScreen;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import java.util.Arrays;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EaselRenderer extends EntityRenderer<EaselEntity, EaselRenderer.State> {
    private static final ResourceLocation GRAIN = PaintingIdentifiers.id("block/stripped_spruce_log");
    private static final ResourceLocation END_GRAIN = PaintingIdentifiers.id("block/stripped_spruce_log_top");
    private static final ResourceLocation SHELF = PaintingIdentifiers.id("block/spruce_planks");
    private static final ResourceLocation FITTINGS = PaintingIdentifiers.id("block/iron_block");
    private static final float[][] CORNERS = {
            {-0.5F, 0, -0.5F}, {0.5F, 0, -0.5F}, {0.5F, 1, -0.5F}, {-0.5F, 1, -0.5F},
            {-0.5F, 0, 0.5F}, {0.5F, 0, 0.5F}, {0.5F, 1, 0.5F}, {-0.5F, 1, 0.5F}
    };
    private static final Beam[] STAND = {
            new Beam(-0.37F, 0.025F, -0.32F, -0.22F, 0.83F, -0.18F, 0.10F, GRAIN),
            new Beam(0.37F, 0.025F, -0.32F, 0.22F, 0.83F, -0.18F, 0.10F, GRAIN),
            new Beam(0, 0.025F, 0.40F, 0, 0.82F, -0.13F, 0.10F, GRAIN),
            new Beam(-0.28F, 0.52F, -0.24F, 0.28F, 0.52F, -0.24F, 0.095F, SHELF),
            new Beam(-0.44F, EaselEntity.SHELF_HEIGHT - 0.075F, EaselEntity.SHELF_DEPTH,
                    0.44F, EaselEntity.SHELF_HEIGHT - 0.075F, EaselEntity.SHELF_DEPTH, 0.13F, SHELF),
            new Beam(-0.36F, 0.035F, -0.32F, -0.35F, 0.14F, -0.31F, 0.13F, FITTINGS),
            new Beam(0.36F, 0.035F, -0.32F, 0.35F, 0.14F, -0.31F, 0.13F, FITTINGS),
            new Beam(0, 0.035F, 0.39F, 0, 0.14F, 0.37F, 0.13F, FITTINGS),
            new Beam(-0.12F, 0.87F, EaselEntity.SHELF_DEPTH + EaselEntity.SUPPORT_DEPTH,
                    0.12F, 0.87F, EaselEntity.SHELF_DEPTH + EaselEntity.SUPPORT_DEPTH, 0.11F, FITTINGS)
    };

    public EaselRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EaselEntity easel, State state, float partialTick) {
        super.extractRenderState(easel, state, partialTick);
        state.yaw = easel.facing().toYRot();
        state.tilt = EaselSettingsScreen.tiltFor(easel);
        state.supportHeight = easel.supportHeight();
        state.braceSpan = easel.braceSpan();
        state.braceThickness = easel.braceThickness();
        state.canvas = easel.imageId() == null ? null : new MountedCanvas(easel.canvasWidth(), easel.canvasHeight(),
                easel.canvasScale(), PaintingsTextures.get(easel), easel.lighting(), easel.framing());
    }

    @Override
    public boolean shouldRender(EaselEntity easel, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        if (super.shouldRender(easel, frustum, cameraX, cameraY, cameraZ)) {
            return true;
        }
        int angle = EaselSettingsScreen.tiltFor(easel);
        return angle != easel.tilt() && easel.shouldRender(cameraX, cameraY, cameraZ)
                && frustum.isVisible(easel.getBoundingBoxForCulling(angle).inflate(0.5D));
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
        Function<ResourceLocation, TextureAtlasSprite> atlas = Minecraft.getInstance().getAtlasManager()
                .getAtlasOrThrow(AtlasIds.BLOCKS)::getSprite;
        int packedLight = state.lightCoords;
        for (Beam beam : STAND) {
            renderBeam(beam, poses, collector, atlas, packedLight);
        }
        poses.translate(0, EaselEntity.SHELF_HEIGHT, EaselEntity.SHELF_DEPTH);
        poses.mulPose(Axis.XP.rotationDegrees(state.tilt));
        renderTiltSupport(state, poses, collector, atlas, packedLight);
        if (state.canvas != null) {
            renderMountedCanvas(state.canvas, poses, collector, packedLight);
        }
        poses.popPose();
        super.submit(state, poses, collector, camera);
    }

    private static void renderBeam(Beam beam, PoseStack poses, SubmitNodeCollector collector,
                                   Function<ResourceLocation, TextureAtlasSprite> atlas, int light) {
        poses.pushPose();
        poses.translate(beam.x, beam.y, beam.z);
        Vector3f axis = new Vector3f(beam.endX - beam.x, beam.endY - beam.y, beam.endZ - beam.z);
        float length = axis.length();
        poses.mulPose(new Quaternionf().rotationTo(0, 1, 0, axis.x / length, axis.y / length, axis.z / length));
        TextureAtlasSprite side = atlas.apply(beam.material);
        TextureAtlasSprite end = beam.material.equals(GRAIN) ? atlas.apply(END_GRAIN) : side;
        collector.submitCustomGeometry(poses, RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS),
                (pose, target) -> drawBox(pose, target, side, end, beam.width, length, light));
        poses.popPose();
    }

    private static void renderTiltSupport(State state, PoseStack poses, SubmitNodeCollector collector,
                                          Function<ResourceLocation, TextureAtlasSprite> atlas, int light) {
        float height = state.supportHeight;
        float depth = EaselEntity.SUPPORT_DEPTH;
        renderBeam(new Beam(0, 0, depth, 0, height, depth, EaselEntity.SUPPORT_WIDTH, GRAIN), poses, collector, atlas, light);
        float halfSpan = state.braceSpan / 2;
        float thickness = state.braceThickness;
        float lower = height * EaselEntity.LOWER_BRACE_HEIGHT;
        float upper = height * EaselEntity.UPPER_BRACE_HEIGHT;
        renderBeam(new Beam(-halfSpan, lower, depth, halfSpan, lower, depth, thickness, SHELF), poses, collector, atlas, light);
        renderBeam(new Beam(-halfSpan, upper, depth, halfSpan, upper, depth, thickness, GRAIN), poses, collector, atlas, light);
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer target, TextureAtlasSprite side,
                                TextureAtlasSprite end, float width, float length, int light) {
        // Walk around the beam sharing one texture coordinate across each side seam.
        face(pose, target, side, Direction.NORTH, 1, 0, 2, width, length, 0, light);
        face(pose, target, side, Direction.WEST, 0, 4, 3, width, length, width, light);
        face(pose, target, side, Direction.SOUTH, 4, 5, 7, width, length, 2 * width, light);
        face(pose, target, side, Direction.EAST, 5, 1, 6, width, length, 3 * width, light);
        face(pose, target, end, Direction.DOWN, 4, 0, 5, width, length, 0, light);
        face(pose, target, end, Direction.UP, 3, 7, 2, width, length, 0, light);
    }

    private static void renderMountedCanvas(MountedCanvas canvas, PoseStack poses, SubmitNodeCollector collector, int light) {
        int width = canvas.width();
        int height = canvas.height();
        int columns = Mth.positiveCeilDiv(width, PaintingFormat.PIXELS_PER_BLOCK);
        int rows = Mth.positiveCeilDiv(height, PaintingFormat.PIXELS_PER_BLOCK);
        int[] tileLight = new int[columns * rows];
        Arrays.fill(tileLight, light);

        float scale = canvas.scale();
        float overhang = PaintingFrameRenderer.outsideOverhang(canvas.framing(), width, height);
        poses.translate(0, EaselEntity.CANVAS_CLEARANCE + overhang * scale, 0);
        poses.scale(scale, scale, scale);
        poses.translate(0, height / (2.0F * PaintingFormat.PIXELS_PER_BLOCK), 0);
        CustomPaintingRenderer.submitCanvas(poses, collector, width, height, columns, rows, tileLight,
                canvas.artwork(), canvas.lighting(), canvas.framing());
    }

    private static void face(PoseStack.Pose pose, VertexConsumer target, TextureAtlasSprite sprite, Direction normal,
                             int bottomLeft, int bottomRight, int topLeft, float width, float length, float uOrigin, int light) {
        float vSpan = normal.getAxis().isVertical() ? width : length;
        float uEnd = uOrigin + width;
        int textureWidth = sprite.contents().width();
        int textureHeight = sprite.contents().height();
        float v1 = SpriteCoordinates.v(sprite, atlasCoordinate(1, textureHeight));
        for (int uTile = Mth.floor(uOrigin); uTile < Mth.ceil(uEnd); uTile++) {
            float startU = Math.max(uOrigin, uTile);
            float endU = Math.min(uEnd, uTile + 1);
            float left = (startU - uOrigin) / width;
            float right = (endU - uOrigin) / width;
            float u0 = SpriteCoordinates.u(sprite, atlasCoordinate(startU - uTile, textureWidth));
            float u1 = SpriteCoordinates.u(sprite, atlasCoordinate(endU - uTile, textureWidth));
            for (int vTile = 0; vTile < Mth.ceil(vSpan); vTile++) {
                float endV = Math.min(vSpan, vTile + 1);
                float bottom = vTile / vSpan;
                float top = endV / vSpan;
                float v0 = SpriteCoordinates.v(sprite, atlasCoordinate(1 + vTile - endV, textureHeight));
                vertex(pose, target, bottomLeft, bottomRight, topLeft, left, bottom, width, length, u0, v1, normal, light);
                vertex(pose, target, bottomLeft, bottomRight, topLeft, right, bottom, width, length, u1, v1, normal, light);
                vertex(pose, target, bottomLeft, bottomRight, topLeft, right, top, width, length, u1, v0, normal, light);
                vertex(pose, target, bottomLeft, bottomRight, topLeft, left, top, width, length, u0, v0, normal, light);
            }
        }
    }

    private static float atlasCoordinate(float fraction, int texels) {
        // Keep the edge at the center of the outer texel without shrinking interior coordinates.
        float halfTexel = 0.5F / texels;
        return Mth.clamp(fraction, halfTexel, 1 - halfTexel) * 16;
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer target, int origin, int across, int up,
                               float horizontal, float vertical, float width, float length, float u, float v,
                               Direction normal, int light) {
        float[] start = CORNERS[origin];
        float[] endU = CORNERS[across];
        float[] endV = CORNERS[up];
        float x = coordinate(start[0], endU[0], endV[0], horizontal, vertical) * width;
        float y = coordinate(start[1], endU[1], endV[1], horizontal, vertical) * length;
        float z = coordinate(start[2], endU[2], endV[2], horizontal, vertical) * width;
        PaintingRenderOutput.shadedTexture(target, pose, x, y, z, u, v, 0xFFFFFFFF, light,
                normal.getStepX(), normal.getStepY(), normal.getStepZ(), true);
    }

    private static float coordinate(float origin, float across, float up, float horizontal, float vertical) {
        return origin + (across - origin) * horizontal + (up - origin) * vertical;
    }

    private record Beam(float x, float y, float z, float endX, float endY, float endZ, float width, ResourceLocation material) {
    }

    public static final class State extends EntityRenderState {
        private float yaw;
        private int tilt;
        private float supportHeight;
        private float braceSpan;
        private float braceThickness;
        @Nullable
        private MountedCanvas canvas;
    }

    private record MountedCanvas(int width, int height, float scale, @Nullable ResourceLocation artwork,
                                 PaintingLighting lighting, PaintingFraming framing) {
    }
}
