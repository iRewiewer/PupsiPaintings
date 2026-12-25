package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PaintingOffset;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CustomPaintingRenderer extends EntityRenderer<CustomPainting, CustomPaintingRenderer.State> {
    private static final Identifier PAINTING_BACK = Identifier.withDefaultNamespace("back");
    private static final Identifier WHITE = PaintingIdentifiers.id("textures/misc/white.png");
    private static final float HALF_THICKNESS = 1.0F / (2 * PaintingFormat.PIXELS_PER_BLOCK);
    static final float CANVAS_FRONT_Z = -HALF_THICKNESS;

    public CustomPaintingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CustomPainting painting, State state, float partialTick) {
        super.extractRenderState(painting, state, partialTick);
        state.yaw = painting.getDirection().toYRot();
        state.preview = previewOffset(painting);
        int width = painting.getWidth();
        int height = painting.getHeight();
        int columns = painting.columns();
        int rows = painting.rows();
        state.canvas = new Canvas(width, height, columns, rows, sampleLight(painting, columns, rows),
                PaintingsTextures.get(painting), painting.lighting(), painting.framing());
        state.plaque = AttachedPlaqueRenderer.capture(painting);
    }

    @Override
    public Vec3 getRenderOffset(State state) {
        return super.getRenderOffset(state).add(state.preview);
    }

    private static Vec3 previewOffset(CustomPainting painting) {
        if (PaintingScreens.current(Minecraft.getInstance()) instanceof PaintingPositionScreen positionScreen) {
            return previewTranslation(painting, positionScreen.previewOffset(painting));
        }
        if (PaintingScreens.current(Minecraft.getInstance()) instanceof PlacedPaintingScreen placedScreen) {
            PaintingOffset draft = placedScreen.previewOffset(painting);
            if (draft != null) {
                return previewTranslation(painting, draft);
            }
        }
        return Vec3.ZERO;
    }

    static Vec3 previewTranslation(CustomPainting painting, PaintingOffset draft) {
        PaintingOffset actual = painting.offset();
        if (actual.equals(draft)) {
            return Vec3.ZERO;
        }
        // Apply only the difference to the tracked position. The server entity and its hitbox stay put.
        double across = (draft.horizontal() - actual.horizontal()) / (double) PaintingFormat.PIXELS_PER_BLOCK;
        double up = (draft.vertical() - actual.vertical()) / (double) PaintingFormat.PIXELS_PER_BLOCK;
        Direction right = painting.getDirection().getCounterClockWise();
        return new Vec3(across * right.getStepX(), up, across * right.getStepZ());
    }

    @Override
    public boolean shouldRender(CustomPainting painting, Frustum frustum, double cameraX, double cameraY, double cameraZ, float partialTick) {
        // The card extends past the painting's bounds and can stay pinned beyond its usual render range.
        if (AttachedPlaqueReading.isPinned(painting)
                && PlaqueReaderRenderer.canRenderWithScreen(PaintingScreens.current(Minecraft.getInstance()))) {
            return true;
        }
        if (super.shouldRender(painting, frustum, cameraX, cameraY, cameraZ, partialTick)) {
            return true;
        }
        Vec3 preview = previewOffset(painting);
        if (!painting.shouldRender(cameraX, cameraY, cameraZ)) {
            return false;
        }
        AABB plaqueBounds = AttachedPlaqueRenderer.bounds(painting);
        if (plaqueBounds != null && frustum.isVisible(plaqueBounds.move(preview))) {
            return true;
        }
        return !Vec3.ZERO.equals(preview) && frustum.isVisible(getBoundingBoxForCulling(painting, partialTick).move(preview).inflate(0.5D));
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        poses.rotateDegrees(Axis.YP, 180.0F - state.yaw);
        Canvas canvas = state.canvas;
        submitCanvas(poses, collector, canvas.width(), canvas.height(), canvas.columns(), canvas.rows(),
                canvas.light(), canvas.artwork(), canvas.lighting(), canvas.framing());
        AttachedPlaqueRenderer.submit(state.plaque, poses, collector, state.lightCoords);

        poses.popPose();
        super.submit(state, poses, collector, camera);
    }

    static void submitCanvas(PoseStack poses, SubmitNodeCollector collector, int width, int height, int columns, int rows,
                             int[] light, @Nullable Identifier artwork, PaintingLighting lighting, PaintingFraming framing) {
        float halfWidth = width / (2.0F * PaintingFormat.PIXELS_PER_BLOCK);
        float halfHeight = height / (2.0F * PaintingFormat.PIXELS_PER_BLOCK);

        TextureAtlasSprite back = Minecraft.getInstance().getAtlasManager()
                .getAtlasOrThrow(AtlasIds.PAINTINGS).getSprite(PAINTING_BACK);
        collector.submitCustomGeometry(poses, RenderTypes.entitySolid(back.atlasLocation()), (pose, wood) ->
                forEachTile(columns, rows, halfWidth, halfHeight, light,
                        (left, right, bottom, top, column, row, tileLight) ->
                                drawWood(pose, wood, back, left, right, bottom, top,
                                        column, row, columns, rows, tileLight)));

        Identifier frontTexture = artwork == null ? WHITE : artwork;
        boolean glow = lighting.glow();
        // The opaque beam shader reads texture and vertex color without sampling the world lightmap.
        RenderType canvasLayer = glow ? RenderTypes.beaconBeam(frontTexture, false) : RenderTypes.entitySolid(frontTexture);
        int canvasColor = artwork == null ? PaintingsTextures.CANVAS_COLOR_RGB : 0xFFFFFF;
        int frontColor = glow ? fixedLightColor(canvasColor, lighting.level()) : canvasColor;
        collector.submitCustomGeometry(poses, canvasLayer, (pose, canvas) ->
                forEachTile(columns, rows, halfWidth, halfHeight, light,
                        (left, right, bottom, top, column, row, tileLight) ->
                                drawFront(pose, canvas, left, right, bottom, top,
                                        (halfWidth - left) / (2 * halfWidth), (halfWidth - right) / (2 * halfWidth),
                                        (halfHeight - top) / (2 * halfHeight), (halfHeight - bottom) / (2 * halfHeight),
                                        frontColor, glow ? LightCoordsUtil.FULL_BRIGHT : tileLight, !glow)));

        PaintingFrameRenderer.submitWorld(framing, width, height, poses, collector, columns, rows, light);
    }

    private static int[] sampleLight(CustomPainting painting, int columns, int rows) {
        int[] light = new int[columns * rows];
        for (int column = 0; column < columns; column++) {
            for (int row = 0; row < rows; row++) {
                light[column * rows + row] = PaintingLightCoordinates.read(painting.level(), painting.lightSampleTile(column, row));
            }
        }
        return light;
    }

    private static void forEachTile(int columns, int rows, float halfWidth, float halfHeight,
                                    int[] light, TileRenderer renderer) {
        // Local +X is the left edge from the viewer's side, matching vanilla's painting transform.
        for (int column = 0; column < columns; column++) {
            float left = Math.min(halfWidth, columns / 2.0F - column);
            float right = Math.max(-halfWidth, columns / 2.0F - column - 1);
            for (int row = 0; row < rows; row++) {
                float bottom = Math.max(-halfHeight, row - rows / 2.0F);
                float top = Math.min(halfHeight, row + 1 - rows / 2.0F);
                renderer.draw(left, right, bottom, top, column, row, light[column * rows + row]);
            }
        }
    }

    private static void drawFront(PoseStack.Pose pose, VertexConsumer target, float left, float right,
                                  float bottom, float top, float uLeft, float uRight,
                                  float vTop, float vBottom, int color, int light, boolean overlay) {
        vertex(pose, target, left, bottom, CANVAS_FRONT_Z, uLeft, vBottom, Direction.NORTH, color, light, overlay);
        vertex(pose, target, right, bottom, CANVAS_FRONT_Z, uRight, vBottom, Direction.NORTH, color, light, overlay);
        vertex(pose, target, right, top, CANVAS_FRONT_Z, uRight, vTop, Direction.NORTH, color, light, overlay);
        vertex(pose, target, left, top, CANVAS_FRONT_Z, uLeft, vTop, Direction.NORTH, color, light, overlay);
    }

    private static int fixedLightColor(int color, int level) {
        // Minecraft's light-level curve with zero ambient light gives a stable value of 0 through 1.
        float fraction = (float) level / PaintingLighting.MAX_LEVEL;
        float brightness = fraction / (4.0F - 3.0F * fraction);
        int red = Math.round((color >> 16 & 255) * brightness);
        int green = Math.round((color >> 8 & 255) * brightness);
        int blue = Math.round((color & 255) * brightness);
        return red << 16 | green << 8 | blue;
    }

    private static void drawWood(PoseStack.Pose pose, VertexConsumer target, TextureAtlasSprite sprite,
                                 float left, float right, float bottom, float top,
                                 int column, int row, int columns, int rows, int light) {
        int white = 0xFFFFFF;
        float front = CANVAS_FRONT_Z;
        float back = HALF_THICKNESS;
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float edgeU = SpriteCoordinates.u(sprite, 1);
        float edgeV = SpriteCoordinates.v(sprite, 1);

        vertex(pose, target, right, bottom, back, u0, v1, Direction.SOUTH, white, light);
        vertex(pose, target, left, bottom, back, u1, v1, Direction.SOUTH, white, light);
        vertex(pose, target, left, top, back, u1, v0, Direction.SOUTH, white, light);
        vertex(pose, target, right, top, back, u0, v0, Direction.SOUTH, white, light);

        if (row == rows - 1) {
            vertex(pose, target, left, top, front, u0, v0, Direction.UP, white, light);
            vertex(pose, target, right, top, front, u1, v0, Direction.UP, white, light);
            vertex(pose, target, right, top, back, u1, edgeV, Direction.UP, white, light);
            vertex(pose, target, left, top, back, u0, edgeV, Direction.UP, white, light);
        }
        if (row == 0) {
            vertex(pose, target, left, bottom, back, u0, v0, Direction.DOWN, white, light);
            vertex(pose, target, right, bottom, back, u1, v0, Direction.DOWN, white, light);
            vertex(pose, target, right, bottom, front, u1, edgeV, Direction.DOWN, white, light);
            vertex(pose, target, left, bottom, front, u0, edgeV, Direction.DOWN, white, light);
        }
        if (column == 0) {
            vertex(pose, target, left, bottom, back, u0, v1, Direction.EAST, white, light);
            vertex(pose, target, left, bottom, front, edgeU, v1, Direction.EAST, white, light);
            vertex(pose, target, left, top, front, edgeU, v0, Direction.EAST, white, light);
            vertex(pose, target, left, top, back, u0, v0, Direction.EAST, white, light);
        }
        if (column == columns - 1) {
            vertex(pose, target, right, bottom, front, u0, v1, Direction.WEST, white, light);
            vertex(pose, target, right, bottom, back, edgeU, v1, Direction.WEST, white, light);
            vertex(pose, target, right, top, back, edgeU, v0, Direction.WEST, white, light);
            vertex(pose, target, right, top, front, u0, v0, Direction.WEST, white, light);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer target, float x, float y, float z,
                               float u, float v, Direction normal, int color, int light) {
        vertex(pose, target, x, y, z, u, v, normal, color, light, true);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer target, float x, float y, float z,
                               float u, float v, Direction normal, int color, int light, boolean overlay) {
        PaintingRenderOutput.shadedTexture(target, pose, x, y, z, u, v, 0xFF000000 | color, light,
                normal.getStepX(), normal.getStepY(), normal.getStepZ(), overlay);
    }

    @FunctionalInterface
    private interface TileRenderer {
        void draw(float left, float right, float bottom, float top, int column, int row, int light);
    }

    public static final class State extends EntityRenderState {
        private float yaw;
        private Vec3 preview = Vec3.ZERO;
        private Canvas canvas;
        @Nullable
        private AttachedPlaqueRenderer.State plaque;
    }

    private record Canvas(int width, int height, int columns, int rows, int[] light,
                          @Nullable Identifier artwork, PaintingLighting lighting, PaintingFraming framing) {
    }
}
