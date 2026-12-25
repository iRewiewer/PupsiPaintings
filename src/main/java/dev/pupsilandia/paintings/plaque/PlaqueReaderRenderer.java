package dev.pupsilandia.paintings.plaque;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.entity.CustomPainting;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PlaqueReaderRenderer implements BlockEntityRenderer<MuseumPlaque> {
    private static final int PANEL_WIDTH = 160;
    private static final int PADDING = 6;
    private static final int CONTENT_WIDTH = PANEL_WIDTH - 2 * PADDING;
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final float CARD_SCALE = 0.0105F;
    private final Font font;

    private PlaqueReaderRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Plaques.BLOCK_ENTITY.get(), PlaqueReaderRenderer::new);
    }

    public static boolean canRenderWithScreen(@Nullable Screen screen) {
        return screen == null || screen instanceof ChatScreen;
    }

    @Override
    public void render(MuseumPlaque plaque, float partialTick, PoseStack poses, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Minecraft client = Minecraft.getInstance();
        if (!canRenderWithScreen(client.screen) || client.level == null || client.level != plaque.getLevel()
                || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(plaque.getBlockPos())) {
            return;
        }

        Direction facing = plaque.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        CustomPainting painting = MuseumPlaqueBlock.findPainting(client.level, plaque.getBlockPos(), facing);
        poses.pushPose();
        // Keep the entire upright card in front of its wall, including when viewed from the side.
        poses.translate(0.5 - facing.getStepX() * 0.21, 0.97, 0.5 - facing.getStepZ() * 0.21);
        poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        renderCard(poses, buffers, font, painting, plaque.description());
        poses.popPose();
    }

    public static void renderCard(PoseStack poses, MultiBufferSource buffers, Font font,
                                  @Nullable CustomPainting painting, String description) {
        renderCard(poses, buffers, font, layoutCard(font, painting, description));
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

    public static void renderCard(PoseStack poses, MultiBufferSource buffers, Font font, CardLayout layout) {
        poses.pushPose();
        poses.scale(CARD_SCALE, -CARD_SCALE, CARD_SCALE);
        Matrix4f pose = poses.last().pose();
        int left = -PANEL_WIDTH / 2;
        int top = -layout.height();
        drawBackground(buffers.getBuffer(RenderType.textBackground()), pose, left, top, -left, 0);
        int y = drawLines(font, buffers, pose, layout.headingLines(), left + PADDING, top + PADDING, PlaqueText.HEADING_COLOR);
        drawLines(font, buffers, pose, layout.descriptionLines(), left + PADDING, y + layout.bodyGap(),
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
        vertices.vertex(pose, left, bottom, -0.1F).color(22, 23, 29, 232).uv2(LIGHT).endVertex();
        vertices.vertex(pose, right, bottom, -0.1F).color(22, 23, 29, 232).uv2(LIGHT).endVertex();
        vertices.vertex(pose, right, top, -0.1F).color(22, 23, 29, 232).uv2(LIGHT).endVertex();
        vertices.vertex(pose, left, top, -0.1F).color(22, 23, 29, 232).uv2(LIGHT).endVertex();
    }

    private static int drawLines(Font font, MultiBufferSource buffers, Matrix4f pose, Iterable<FormattedCharSequence> lines,
                                 int x, int y, int color) {
        for (FormattedCharSequence line : lines) {
            font.drawInBatch(line, x, y, color, false, pose, buffers, Font.DisplayMode.NORMAL, 0, LIGHT);
            y += font.lineHeight;
        }
        return y;
    }
}
