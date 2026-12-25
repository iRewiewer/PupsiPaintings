package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.plaque.PlaqueReaderRenderer;
import dev.pupsilandia.paintings.plaque.Plaques;
import dev.pupsilandia.paintings.platform.PaintingReach;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class AttachedPlaqueRenderer {
    private static final double PIXEL = 1.0 / PaintingFormat.PIXELS_PER_BLOCK;
    private static final double HALF_CANVAS_DEPTH = PIXEL / 2;
    // The north-facing plaque models occupy x 2..14, y 5..11 and z 14..16 in model pixels.
    private static final double PLAQUE_WIDTH = 12 * PIXEL;
    private static final double PLAQUE_HEIGHT = 6 * PIXEL;
    private static final double PLAQUE_DEPTH = 2 * PIXEL;
    private static final double SURFACE_GAP = 0.002;
    private static final double MAX_FRAME_OVERHANG = 6 * PIXEL;
    private static final double MAX_CANVAS_HALF_HEIGHT = PaintingFormat.MAX_BLOCKS / 2.0;
    private static final double READING_CARD_GAP = 0.23;

    private AttachedPlaqueRenderer() {
    }

    @Nullable
    static State capture(CustomPainting painting) {
        PaintingFraming framing = painting.framing();
        PaintingPlaque plaque = painting.plaque();
        if (!plaque.enabled()) {
            return null;
        }

        Footprint footprint = footprint(painting.getWidth(), painting.getHeight(), framing);
        Minecraft client = Minecraft.getInstance();
        Card card = null;
        if (AttachedPlaqueReading.showCard(client, painting)) {
            double frameFace = -HALF_CANVAS_DEPTH - PaintingFrameRenderer.projectedDepth(framing,
                    painting.getWidth(), painting.getHeight());
            var layout = PlaqueReaderRenderer.layoutCard(client.font, painting, plaque.description());
            Vec3 origin = cardOrigin(footprint, plaque.textPosition(), layout.worldWidth(), layout.worldHeight(), frameFace);
            card = new Card(origin, layout);
        }
        return new State(Plaques.styleState(plaque.style()), footprint.modelOrigin(), (float) footprint.scale(), card);
    }

    static void submit(@Nullable State plaque, PoseStack poses, SubmitNodeCollector collector, int packedLight) {
        if (plaque == null) {
            return;
        }
        Vec3 origin = plaque.origin();
        poses.pushPose();
        poses.translate(origin.x, origin.y, origin.z);
        float scale = plaque.scale();
        poses.scale(scale, scale, scale);
        collector.submitBlockModel(poses, RenderTypes.solidMovingBlock(), PaintingFrameRenderer.plaqueModelParts(plaque.model()),
                new int[0], packedLight, OverlayTexture.NO_OVERLAY, 0);
        poses.popPose();

        Card card = plaque.card();
        if (card != null) {
            poses.pushPose();
            poses.translate(card.origin().x, card.origin().y, card.origin().z);
            poses.mulPose(Axis.YP.rotationDegrees(180));
            PlaqueReaderRenderer.submitCard(poses, collector, Minecraft.getInstance().font, card.layout());
            poses.popPose();
        }
    }

    record State(BlockState model, Vec3 origin, float scale, @Nullable Card card) {
    }

    private record Card(Vec3 origin, PlaqueReaderRenderer.CardLayout layout) {
    }

    static Vec3 cardOrigin(Footprint plaque, PaintingPlaque.TextPosition position, double width, double height,
                           double frameFace) {
        double plaqueHeight = PLAQUE_HEIGHT * plaque.scale();
        double sideOffset = (PLAQUE_WIDTH * plaque.scale() + width) / 2 + READING_CARD_GAP;
        // The painting mesh's positive X points to the viewer's left. The card Y origin is its bottom edge.
        double x = switch (position) {
            case LEFT -> sideOffset;
            case RIGHT -> -sideOffset;
            case ABOVE, BELOW, CENTER -> 0;
        };
        double y = switch (position) {
            case ABOVE -> plaque.top() + READING_CARD_GAP;
            case BELOW -> plaque.top() - plaqueHeight - READING_CARD_GAP - height;
            case LEFT, RIGHT, CENTER -> plaque.top() - (plaqueHeight + height) / 2;
        };
        // Keep the card wall-parallel and in front of both the plaque and the frame rails.
        return new Vec3(x, y, Math.min(plaque.front(), frameFace) - PIXEL);
    }

    @Nullable
    static AABB bounds(CustomPainting painting) {
        return painting.plaque().enabled()
                ? footprint(painting.getWidth(), painting.getHeight(), painting.framing())
                        .bounds(painting.position(), painting.getDirection())
                : null;
    }

    @Nullable
    static CustomPainting lookedAt(Minecraft client, @Nullable CustomPainting renderedPainting) {
        var cameraEntity = client.getCameraEntity();
        if (client.level == null || client.player == null || cameraEntity == null) {
            return null;
        }
        float frameTime = PaintingRenderOutput.frameTime(client);
        Vec3 start = cameraEntity.getEyePosition(frameTime);
        double reach = PaintingReach.blockReach(client.player);
        HitResult hit = client.hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            reach = Math.min(reach, start.distanceTo(hit.getLocation()));
        }
        Vec3 end = start.add(cameraEntity.getViewVector(frameTime).scale(reach));
        // Most paintings are off the cursor. Skip the nearby-entity query for those render calls.
        if (renderedPainting != null && (!renderedPainting.plaque().enabled()
                || !Double.isFinite(hitDistance(renderedPainting, start, end)))) {
            return null;
        }

        // Minecraft indexes the painting by its center, which can be a section above the plaque.
        AABB candidates = new AABB(start, end)
                .inflate(PLAQUE_DEPTH, PLAQUE_HEIGHT + MAX_FRAME_OVERHANG, PLAQUE_DEPTH)
                .expandTowards(0, MAX_CANVAS_HALF_HEIGHT, 0);
        CustomPainting nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (CustomPainting painting : client.level.getEntitiesOfClass(CustomPainting.class, candidates,
                candidate -> candidate.isAlive() && candidate.plaque().enabled())) {
            double distance = hitDistance(painting, start, end);
            if (distance < nearestDistance
                    || (nearest != null && distance == nearestDistance && painting.getId() < nearest.getId())) {
                nearest = painting;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static double hitDistance(CustomPainting painting, Vec3 start, Vec3 end) {
        Footprint footprint = footprint(painting.getWidth(), painting.getHeight(), painting.framing());
        return footprint.hitDistance(painting.position(), painting.getDirection(), start, end);
    }

    static Footprint footprint(int width, int height, PaintingFraming framing) {
        double scale = Mth.clamp(width * PIXEL / PLAQUE_WIDTH, 0.35, 1.0);
        double top = -height * PIXEL / 2 - PaintingFrameRenderer.outsideOverhang(framing, width, height);
        return new Footprint(top, scale);
    }

    record Footprint(double top, double scale) {
        Vec3 modelOrigin() {
            return new Vec3(-0.5 * scale, top - 11 * PIXEL * scale, back() - scale);
        }

        double front() {
            return back() - PLAQUE_DEPTH * scale;
        }

        double back() {
            return HALF_CANVAS_DEPTH - SURFACE_GAP;
        }

        AABB bounds(Vec3 center, Direction facing) {
            double halfWidth = PLAQUE_WIDTH * scale / 2;
            Direction horizontal = facing.getCounterClockWise();
            Vec3 lower = center.relative(horizontal, -halfWidth).relative(facing, -back())
                    .add(0, top - PLAQUE_HEIGHT * scale, 0);
            Vec3 upper = center.relative(horizontal, halfWidth).relative(facing, -front()).add(0, top, 0);
            return new AABB(lower, upper);
        }

        double hitDistance(Vec3 center, Direction facing, Vec3 start, Vec3 end) {
            Vec3 toEye = start.subtract(center);
            double side = toEye.x * facing.getStepX() + toEye.z * facing.getStepZ();
            if (side < -front()) {
                return Double.POSITIVE_INFINITY;
            }
            return bounds(center, facing).clip(start, end).map(start::distanceToSqr).orElse(Double.POSITIVE_INFINITY);
        }
    }
}
