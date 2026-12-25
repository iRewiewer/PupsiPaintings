package dev.pupsilandia.paintings.plaque;

import dev.pupsilandia.paintings.client.PaintingScreens;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.pupsilandia.paintings.client.PaintingRenderOutput;
import dev.pupsilandia.paintings.entity.CustomPainting;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class PlaqueReaderRenderer implements BlockEntityRenderer<MuseumPlaque, PlaqueReaderRenderer.State> {
    private static final int PANEL_WIDTH = 160;
    private static final int PADDING = 6;
    private static final int CONTENT_WIDTH = PANEL_WIDTH - 2 * PADDING;
    private static final int LIGHT = LightCoordsUtil.FULL_BRIGHT;
    private static final int BACKGROUND_COLOR = 0xE816171D;
    private static final float CARD_SCALE = 0.0105F;
    private final Font font;

    public PlaqueReaderRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
    }

    public static boolean canRenderWithScreen(@Nullable Screen screen) {
        return screen == null || screen instanceof ChatScreen;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MuseumPlaque plaque, State state, float partialTick, Vec3 cameraPosition,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(plaque, state, partialTick, cameraPosition, breakProgress);
        state.card = null;
        Minecraft client = Minecraft.getInstance();
        if (!canRenderWithScreen(PaintingScreens.current(client)) || client.level == null || client.level != plaque.getLevel()
                || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(plaque.getBlockPos())) {
            return;
        }

        Direction facing = plaque.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        CustomPainting painting = MuseumPlaqueBlock.findPainting(client.level, plaque.getBlockPos(), facing);
        state.facing = facing;
        state.card = layoutCard(font, painting, plaque.description());
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.card == null) {
            return;
        }
        Direction facing = state.facing;
        poses.pushPose();
        // Keep the entire upright card in front of its wall, including when viewed from the side.
        poses.translate(0.5 - facing.getStepX() * 0.21, 0.97, 0.5 - facing.getStepZ() * 0.21);
        poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        submitCard(poses, collector, font, state.card);
        poses.popPose();
    }

    public static final class State extends BlockEntityRenderState {
        private Direction facing;
        @Nullable
        private CardLayout card;
    }

    public static CardLayout layoutCard(Font font, @Nullable CustomPainting painting, String description) {
        Component heading = PlaqueText.heading(painting != null, painting == null ? "" : painting.title(),
                painting == null ? "" : painting.author());
        var headingLines = font.split(heading, CONTENT_WIDTH);
        var descriptionLines = description.isBlank() ? List.<FormattedCharSequence>of()
                : font.split(Component.literal(description), CONTENT_WIDTH);
        int bodyGap = descriptionLines.isEmpty() ? 0 : 3;
        int height = 2 * PADDING + (headingLines.size() + descriptionLines.size()) * font.lineHeight + bodyGap;
        return new CardLayout(headingLines, descriptionLines, bodyGap, height);
    }

    public static void submitCard(PoseStack poses, SubmitNodeCollector collector, Font font, CardLayout layout) {
        poses.pushPose();
        poses.scale(CARD_SCALE, -CARD_SCALE, CARD_SCALE);
        int left = -PANEL_WIDTH / 2;
        int top = -layout.height();
        collector.order(1).submitCustomGeometry(poses, RenderTypes.textBackground(),
                (pose, vertices) -> drawBackground(vertices, pose.pose(), left, top, -left, 0));
        OrderedSubmitNodeCollector text = collector.order(2);
        int y = submitLines(text, font, poses, layout.headingLines(), left + PADDING, top + PADDING,
                PlaqueText.HEADING_COLOR);
        submitLines(text, font, poses, layout.descriptionLines(), left + PADDING, y + layout.bodyGap(),
                PlaqueText.DESCRIPTION_COLOR);
        poses.popPose();
    }

    public record CardLayout(List<FormattedCharSequence> headingLines, List<FormattedCharSequence> descriptionLines,
                             int bodyGap, int height) {
        public double worldWidth() {
            return PANEL_WIDTH * (double) CARD_SCALE;
        }

        public double worldHeight() {
            return height * (double) CARD_SCALE;
        }
    }

    private static void drawBackground(VertexConsumer vertices, Matrix4f pose, int left, int top, int right, int bottom) {
        PaintingRenderOutput.litColor(vertices, pose, left, bottom, -0.1F, BACKGROUND_COLOR, LIGHT);
        PaintingRenderOutput.litColor(vertices, pose, right, bottom, -0.1F, BACKGROUND_COLOR, LIGHT);
        PaintingRenderOutput.litColor(vertices, pose, right, top, -0.1F, BACKGROUND_COLOR, LIGHT);
        PaintingRenderOutput.litColor(vertices, pose, left, top, -0.1F, BACKGROUND_COLOR, LIGHT);
    }

    private static int submitLines(OrderedSubmitNodeCollector collector, Font font, PoseStack poses,
                                   Iterable<FormattedCharSequence> lines, int x, int y, int color) {
        for (FormattedCharSequence line : lines) {
            collector.submitText(poses, x, y, line, false, Font.DisplayMode.NORMAL, LIGHT, color, 0, 0);
            y += font.lineHeight;
        }
        return y;
    }
}
