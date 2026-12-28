package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingFrame;
import dev.pupsilandia.paintings.PaintingFrameProfile;
import dev.pupsilandia.paintings.PaintingFraming;
import dev.pupsilandia.paintings.PaintingPlaque;
import dev.pupsilandia.paintings.client.PaintPreviewTexture.Viewport;
import dev.pupsilandia.paintings.plaque.Plaques;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;

public final class PaintingFrameRenderer {
    private static final float PIXEL = 1.0F / PaintingFormat.PIXELS_PER_BLOCK;
    private static final float CANVAS_Z = CustomPaintingRenderer.CANVAS_FRONT_Z;
    private static final float TILE_PIXELS = 16.0F;
    private static final float PROFILE_TEXTURE_START = 5.0F / TILE_PIXELS;
    private static final float YAW_COS = 0.954F;
    private static final float YAW_SIN = 0.300F;
    private static final float PITCH_COS = 0.989F;
    private static final float PITCH_SIN = -0.148F;
    private static final float PLAQUE_STYLE_COS = (float) Math.cos(Math.toRadians(166));
    private static final float PLAQUE_STYLE_SIN = (float) Math.sin(Math.toRadians(166));
    private static final float PLAQUE_STYLE_SCALE = 69;
    private static final Identifier WHITE = PaintingIdentifiers.id("textures/misc/white.png");
    private static final int MESH_LIMIT = 48;
    private static final Map<MeshKey, Mesh> MESHES = new LinkedHashMap<>(16, 0.75F, true);

    // Each profile starts flush with the canvas and closes against it at the inside lip.
    // Insets and depths are in painting pixels. Materials use the active vanilla block atlas.
    private static final Knot[] OAK = {
            start(), knot(0, 0.8F, "oak_planks", 0xC5A87F),
            knot(0.55F, 1.35F, "stripped_oak_log", 0xFFF0CB),
            knot(1.65F, 1.35F, "oak_planks", 0xFFF3D5),
            knot(2.05F, 0, "stripped_oak_log", 0xA88960)
    };
    private static final Knot[] DARK_OAK = {
            start(), knot(0, 0.82F, "dark_oak_planks", 0xA9958A),
            knot(0.43F, 0.82F, "dark_oak_planks", 0xE2B392),
            knot(0.8F, 1.72F, "stripped_dark_oak_log", 0xE7BAA2),
            knot(1.43F, 1.72F, "dark_oak_planks", 0xFFDEBD),
            knot(1.87F, 0.94F, "stripped_dark_oak_log", 0xB69B8A),
            knot(2.55F, 0, "dark_oak_planks", 0x99827B)
    };
    private static final Knot[] GILDED = {
            start(), knot(0, 0.78F, "dark_oak_planks", 0xBE9470),
            knot(0.31F, 1.34F, "gold_block", 0xD7B581),
            knot(0.92F, 1.92F, "gold_block", 0xFFF2C4),
            knot(1.46F, 1.73F, "gold_block", 0xDDAD5B),
            knot(1.89F, 0.87F, "gold_block", 0xA17D4C),
            knot(2.41F, 1.03F, "gold_block", 0xFFF0AD),
            knot(2.75F, 0, "gold_block", 0xBC8B3F)
    };
    private static final Knot[] IRON = {
            start(), knot(0, 0.95F, "iron_block", 0x9FAAB7),
            knot(0.29F, 1.21F, "iron_block", 0xEEF4FF),
            knot(1.47F, 1.21F, "iron_block", 0xA8BAC7),
            knot(1.66F, 0.96F, "iron_block", 0xDAEAFA),
            knot(1.66F, 0, "iron_block", 0x738399)
    };
    private static final Knot[] STONE = {
            start(), knot(0, 1.03F, "andesite", 0xA0A3AA),
            knot(0.49F, 1.55F, "polished_andesite", 0xD4D9DD),
            knot(1.72F, 1.55F, "polished_andesite", 0xBFC4C8),
            knot(2.48F, 0.58F, "andesite", 0x969AA1),
            knot(2.48F, 0, "andesite", 0x798087)
    };
    private static final Knot[] BAMBOO = {
            start(), knot(0, 0.61F, "stripped_bamboo_block", 0xBDAB79),
            knot(0.36F, 0.61F, "bamboo_mosaic", 0xDECEA0),
            knot(0.36F, 1.52F, "stripped_bamboo_block", 0xE4D2A0),
            knot(1.37F, 1.52F, "bamboo_planks", 0xFFF3BD),
            knot(1.58F, 1.32F, "bamboo_mosaic", 0xE5C895),
            knot(1.74F, 0.71F, "brown_wool", 0xC5A488),
            knot(2.18F, 0.71F, "brown_wool", 0xCBB397),
            knot(2.18F, 0, "brown_wool", 0x887562)
    };
    private static final Knot[] WEATHERED_COPPER = {
            start(), knot(0, 0.68F, "oxidized_copper", 0x9BB8AB),
            knot(0.20F, 1.27F, "weathered_copper", 0xC6D9C6),
            knot(0.55F, 1.67F, "weathered_copper", 0xDEEFDC),
            knot(1.02F, 1.85F, "weathered_copper", 0xF5F6DD),
            knot(1.52F, 1.68F, "weathered_copper", 0xE5EDDB),
            knot(1.92F, 1.30F, "exposed_copper", 0xD1BAA4),
            knot(2.27F, 0.76F, "oxidized_copper", 0xAED1C8),
            knot(2.61F, 0, "weathered_copper", 0x879D91)
    };
    private static final Knot[] AMETHYST = {
            start(), knot(0, 0.48F, "purple_terracotta", 0x9B7DAB),
            knot(0.62F, 1.82F, "amethyst_block", 0xE5C5FF),
            knot(1.23F, 1.00F, "amethyst_block", 0xAE80CD),
            knot(1.62F, 1.58F, "amethyst_block", 0xF4D6FF),
            knot(2.02F, 0.78F, "amethyst_block", 0xB18CCE),
            knot(2.35F, 0, "purple_terracotta", 0x9984AA)
    };
    private static final Knot[] BLACKSTONE = {
            start(), knot(0, 1.17F, "blackstone", 0xB9B2B7),
            knot(0.34F, 1.17F, "polished_blackstone", 0xCBC6C6),
            knot(0.34F, 2.05F, "polished_blackstone", 0xD8CFCA),
            knot(1.51F, 2.05F, "polished_blackstone_bricks", 0xFFEEE1),
            knot(1.51F, 1.13F, "polished_blackstone", 0xA9A1A7),
            knot(1.77F, 1.13F, "gold_block", 0xA98560),
            knot(2.28F, 0.77F, "polished_blackstone", 0xBDB4B4),
            knot(3.12F, 0.77F, "blackstone", 0xC6BEC4),
            knot(3.12F, 0, "polished_blackstone", 0x918D98)
    };
    private static final Knot[] PORCELAIN = {
            start(), knot(0, 0.68F, "white_terracotta", 0xD5C9C1),
            knot(0.36F, 1.24F, "quartz_block_side", 0xFCFCFF),
            knot(0.76F, 1.24F, "quartz_block_top", 0xFFF9EE),
            knot(0.91F, 0.67F, "quartz_block_side", 0xBFCAD8),
            knot(1.27F, 0.67F, "blue_glazed_terracotta", 0xDAEAFF),
            knot(1.45F, 0.96F, "quartz_block_side", 0xE0EFFF),
            knot(1.81F, 0.96F, "quartz_block_top", 0xFFF9F2),
            knot(2.12F, 0, "white_terracotta", 0xCDC7C2)
    };

    private PaintingFrameRenderer() {
    }

    static void submitWorld(PaintingFraming framing, int width, int height, PoseStack poses, SubmitNodeCollector collector,
                            int columns, int rows, int[] light) {
        if (framing.style() == PaintingFrame.NONE) {
            return;
        }
        Mesh mesh = mesh(framing, width, height);
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        collector.submitCustomGeometry(poses, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS), (pose, vertices) -> {
            for (Face face : mesh.faces()) {
                TextureAtlasSprite sprite = atlas.getSprite(face.material().sprite());
                int column = Math.clamp(Mth.floor(columns / 2.0F - face.centreX()), 0, columns - 1);
                int row = Math.clamp(Mth.floor(rows / 2.0F + face.centreY()), 0, rows - 1);
                int tileLight = light[column * rows + row];
                worldVertex(vertices, pose, face.a(), face, sprite, tileLight);
                worldVertex(vertices, pose, face.b(), face, sprite, tileLight);
                worldVertex(vertices, pose, face.c(), face, sprite, tileLight);
                worldVertex(vertices, pose, face.d(), face, sprite, tileLight);
            }
        });
    }

    static Viewport fittedPreview(Viewport clip, int artworkWidth, int artworkHeight,
                                  PaintingFraming framing, PaintingPlaque plaque) {
        if (clip.width() <= 0 || clip.height() <= 0 || artworkWidth <= 0 || artworkHeight <= 0) {
            return new Viewport(clip.x(), clip.y(), 0, 0);
        }
        Mesh mesh = mesh(framing, artworkWidth, artworkHeight);
        var bounds = previewBounds(mesh, plaqueFootprint(artworkWidth, artworkHeight, framing, plaque));
        float scale = Math.min(clip.width() / bounds.width(), clip.height() / bounds.height());
        float width = bounds.width() * scale;
        float height = bounds.height() * scale;
        return new Viewport(clip.x() + (clip.width() - width) / 2, clip.y() + (clip.height() - height) / 2,
                width, height);
    }

    static void renderPreview(GuiGraphicsExtractor graphics, Viewport clip, Viewport viewport,
                              int artworkWidth, int artworkHeight, PaintingFraming framing, PaintingPlaque plaque,
                              @Nullable Identifier artwork, float u0, float v0, float u1, float v1) {
        if (viewport.width() <= 0 || viewport.height() <= 0 || artworkWidth <= 0 || artworkHeight <= 0) {
            return;
        }
        Mesh mesh = mesh(framing, artworkWidth, artworkHeight);
        var plaqueFootprint = plaqueFootprint(artworkWidth, artworkHeight, framing, plaque);
        var plaqueFaces = plaqueFootprint == null ? List.<PlaqueFace>of() : previewPlaqueFaces(plaque.style(), plaqueFootprint);
        var view = previewView(viewport, previewBounds(mesh, plaqueFootprint));
        Vertex lowerLeft = new Vertex(mesh.halfWidth(), -mesh.halfHeight(), CANVAS_Z, u0, v1);
        Vertex lowerRight = new Vertex(-mesh.halfWidth(), -mesh.halfHeight(), CANVAS_Z, u1, v1);
        Vertex upperRight = new Vertex(-mesh.halfWidth(), mesh.halfHeight(), CANVAS_Z, u1, v0);
        Vertex upperLeft = new Vertex(mesh.halfWidth(), mesh.halfHeight(), CANVAS_Z, u0, v0);

        drawPreviewArt(graphics, clip, view, WHITE, PaintingsTextures.CANVAS_COLOR_RGB,
                lowerLeft, lowerRight, upperRight, upperLeft);
        if (artwork != null) {
            drawPreviewArt(graphics, clip, view, artwork, 0xFFFFFF, lowerLeft, lowerRight, upperRight, upperLeft);
        }
        if (!mesh.previewFaces().isEmpty() || !plaqueFaces.isEmpty()) {
            drawDecorations(graphics, clip, view, mesh.previewFaces(), plaqueFaces);
        }
    }

    @Nullable
    private static AttachedPlaqueRenderer.Footprint plaqueFootprint(int width, int height, PaintingFraming framing,
                                                                    PaintingPlaque plaque) {
        return plaque.enabled() ? AttachedPlaqueRenderer.footprint(width, height, framing) : null;
    }

    private static void drawDecorations(GuiGraphicsExtractor graphics, Viewport clip, PreviewView view,
                                        List<Face> frames, List<PlaqueFace> plaques) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var quads = new PaintingGuiQuads();
        int plaqueIndex = 0;
        for (Face face : frames) {
            while (plaqueIndex < plaques.size() && plaques.get(plaqueIndex).depthFromViewer() >= face.depthFromViewer()) {
                plaques.get(plaqueIndex++).draw(quads, view);
            }
            TextureAtlasSprite sprite = atlas.getSprite(face.material().sprite());
            int tint = previewTint(face.material().tint(), face.normalX(), face.normalY(), face.normalZ());
            previewVertex(quads, view, face.a(), sprite, tint);
            previewVertex(quads, view, face.b(), sprite, tint);
            previewVertex(quads, view, face.c(), sprite, tint);
            previewVertex(quads, view, face.d(), sprite, tint);
        }
        while (plaqueIndex < plaques.size()) {
            plaques.get(plaqueIndex++).draw(quads, view);
        }
        quads.submit(graphics, clip, TextureAtlas.LOCATION_BLOCKS);
    }

    private static List<PlaqueFace> previewPlaqueFaces(int style, AttachedPlaqueRenderer.Footprint footprint) {
        List<PlaqueFace> faces = plaqueFaces(style, footprint.modelOrigin(), (float) footprint.scale(), normal ->
                viewDepth(normal.getStepX(), normal.getStepY(), normal.getStepZ()) < -0.001F);
        faces.sort(Comparator.comparingDouble(PlaqueFace::depthFromViewer).reversed());
        return faces;
    }

    public static void renderPlaqueStyle(GuiGraphicsExtractor graphics, int x, int y, int style) {
        // The standalone plaque dialog used a flat, 166° turn around the model's Y axis.
        List<PlaqueFace> faces = plaqueFaces(style, new Vec3(-0.5, -0.5, -0.85), 1,
                normal -> plaqueStyleDepth(normal.getStepX(), normal.getStepZ()) > 0.001F);
        faces.sort(Comparator.comparingDouble(face -> plaqueStyleDepth(face.a().x() + face.b().x()
                + face.c().x() + face.d().x(), face.a().z() + face.b().z() + face.c().z() + face.d().z())));
        var quads = new PaintingGuiQuads();
        for (PlaqueFace face : faces) {
            plaqueStyleVertex(quads, x, y, face.a(), face.tint());
            plaqueStyleVertex(quads, x, y, face.b(), face.tint());
            plaqueStyleVertex(quads, x, y, face.c(), face.tint());
            plaqueStyleVertex(quads, x, y, face.d(), face.tint());
        }
        quads.submit(graphics, null, TextureAtlas.LOCATION_BLOCKS);
    }

    private static float plaqueStyleDepth(float x, float z) {
        return -x * PLAQUE_STYLE_SIN + z * PLAQUE_STYLE_COS;
    }

    private static void plaqueStyleVertex(PaintingGuiQuads quads, int x, int y, Vertex vertex, int tint) {
        quads.add(x + (vertex.x() * PLAQUE_STYLE_COS + vertex.z() * PLAQUE_STYLE_SIN) * PLAQUE_STYLE_SCALE,
                y - vertex.y() * PLAQUE_STYLE_SCALE, vertex.u(), vertex.v(), 0xFF000000 | tint);
    }

    private static List<PlaqueFace> plaqueFaces(int style, Vec3 origin, float scale, Predicate<Direction> visible) {
        var parts = plaqueModelParts(Plaques.styleState(style));
        List<PlaqueFace> faces = new ArrayList<>();
        addPlaqueFaces(faces, parts, null, origin, scale, visible);
        for (Direction side : Direction.values()) {
            addPlaqueFaces(faces, parts, side, origin, scale, visible);
        }
        return faces;
    }

    static List<BlockStateModelPart> plaqueModelParts(BlockState state) {
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(0), parts);
        return parts;
    }

    private static void addPlaqueFaces(List<PlaqueFace> faces, List<BlockStateModelPart> parts, @Nullable Direction side,
                                       Vec3 origin, float scale, Predicate<Direction> visible) {
        for (BlockStateModelPart part : parts) {
            for (BakedQuad quad : part.getQuads(side)) {
                Direction normal = quad.direction();
                if (visible.test(normal)) {
                    int tint = previewTint(0xFFFFFF, normal.getStepX(), normal.getStepY(), normal.getStepZ());
                    faces.add(new PlaqueFace(plaqueVertex(quad, 0, origin, scale), plaqueVertex(quad, 1, origin, scale),
                            plaqueVertex(quad, 2, origin, scale), plaqueVertex(quad, 3, origin, scale), tint));
                }
            }
        }
    }

    private static Vertex plaqueVertex(BakedQuad quad, int index, Vec3 origin, float scale) {
        var position = quad.position(index);
        long packedUv = quad.packedUV(index);
        // The baked state already contains the correct block-atlas UVs and per-style model geometry.
        return new Vertex((float) origin.x + position.x() * scale,
                (float) origin.y + position.y() * scale,
                (float) origin.z + position.z() * scale, UVPair.unpackU(packedUv), UVPair.unpackV(packedUv));
    }

    private static int previewTint(int tint, float normalX, float normalY, float normalZ) {
        float directional = normalX * 0.25F + normalY * 0.45F - normalZ * 0.85F;
        return shade(tint, 0.63F + 0.37F * Math.max(0, directional));
    }

    private static void drawPreviewArt(GuiGraphicsExtractor graphics, Viewport clip, PreviewView view, Identifier texture, int tint,
                                       Vertex lowerLeft, Vertex lowerRight, Vertex upperRight, Vertex upperLeft) {
        var quads = new PaintingGuiQuads();
        previewVertex(quads, view, lowerLeft, null, tint);
        previewVertex(quads, view, lowerRight, null, tint);
        previewVertex(quads, view, upperRight, null, tint);
        previewVertex(quads, view, upperLeft, null, tint);
        quads.submit(graphics, clip, texture);
    }

    private static void worldVertex(VertexConsumer consumer, PoseStack.Pose pose, Vertex vertex, Face face,
                                    TextureAtlasSprite sprite, int light) {
        PaintingRenderOutput.shadedTexture(consumer, pose, vertex.x(), vertex.y(), vertex.z(),
                spriteU(sprite, vertex.u()), spriteV(sprite, vertex.v()), 0xFF000000 | face.material().tint(),
                light, face.normalX(), face.normalY(), face.normalZ(), true);
    }

    private static void previewVertex(PaintingGuiQuads quads, PreviewView view, Vertex vertex,
                                      @Nullable TextureAtlasSprite sprite, int tint) {
        float u = sprite == null ? vertex.u() : spriteU(sprite, vertex.u());
        float v = sprite == null ? vertex.v() : spriteV(sprite, vertex.v());
        quads.add(view.x() + projectX(vertex) * view.scaleX(),
                view.y() + projectY(vertex) * view.scaleY(), u, v, 0xFF000000 | tint);
    }

    private static float spriteU(TextureAtlasSprite sprite, float pixels) {
        return SpriteCoordinates.u(sprite, insetSpriteCoordinate(pixels, sprite.contents().width()));
    }

    private static float spriteV(TextureAtlasSprite sprite, float pixels) {
        return SpriteCoordinates.v(sprite, insetSpriteCoordinate(pixels, sprite.contents().height()));
    }

    private static float insetSpriteCoordinate(float pixels, int texels) {
        // Keep the sample between the centers of the outer texels, including with larger resource-pack sprites.
        float halfTexel = TILE_PIXELS / (2 * texels);
        return Math.clamp(pixels, halfTexel, TILE_PIXELS - halfTexel);
    }

    private static PreviewBounds previewBounds(Mesh mesh, @Nullable AttachedPlaqueRenderer.Footprint plaque) {
        float outerWidth = mesh.halfWidth() + mesh.overhang();
        float outerHeight = mesh.halfHeight() + mesh.overhang();
        var bounds = projectBounds(new AABB(-outerWidth, -outerHeight, CANVAS_Z - mesh.depth(),
                outerWidth, outerHeight, CANVAS_Z));
        return plaque == null ? bounds : bounds.union(projectBounds(plaque.bounds(Vec3.ZERO, Direction.NORTH)));
    }

    private static PreviewView previewView(Viewport viewport, PreviewBounds bounds) {
        // PaintCanvasView owns fit, zoom, and pan. Map its projected rectangle directly to screen coordinates.
        float scaleX = viewport.width() / bounds.width();
        float scaleY = viewport.height() / bounds.height();
        return new PreviewView(viewport.x() - bounds.left() * scaleX,
                viewport.y() - bounds.top() * scaleY, scaleX, scaleY);
    }

    private static PreviewBounds projectBounds(AABB bounds) {
        Vec3 centre = bounds.getCenter();
        var point = new Vertex((float) centre.x, (float) centre.y, (float) centre.z, 0, 0);
        float halfU = (float) (bounds.getXsize() * YAW_COS + bounds.getZsize() * YAW_SIN) / 2;
        float halfV = (float) (bounds.getYsize() * PITCH_COS
                - (bounds.getXsize() * YAW_SIN + bounds.getZsize() * YAW_COS) * PITCH_SIN) / 2;
        float x = projectX(point);
        float y = projectY(point);
        return new PreviewBounds(x - halfU, y - halfV, x + halfU, y + halfV);
    }

    private static float projectX(Vertex vertex) {
        return -vertex.x() * YAW_COS - vertex.z() * YAW_SIN;
    }

    private static float projectY(Vertex vertex) {
        return -vertex.y() * PITCH_COS + (-vertex.x() * YAW_SIN + vertex.z() * YAW_COS) * PITCH_SIN;
    }

    private static float viewDepth(float x, float y, float z) {
        return y * PITCH_SIN + (-x * YAW_SIN + z * YAW_COS) * PITCH_COS;
    }

    private static int shade(int tint, float brightness) {
        return Math.round((tint >> 16 & 255) * brightness) << 16
                | Math.round((tint >> 8 & 255) * brightness) << 8 | Math.round((tint & 255) * brightness);
    }

    static float outsideOverhang(PaintingFraming framing, int width, int height) {
        return mesh(framing, width, height).overhang();
    }

    static float projectedDepth(PaintingFraming framing, int width, int height) {
        return mesh(framing, width, height).depth();
    }

    private static Mesh mesh(PaintingFraming framing, int width, int height) {
        MeshKey key = new MeshKey(framing, width, height);
        Mesh existing = MESHES.get(key);
        if (existing != null) {
            return existing;
        }
        if (MESHES.size() >= MESH_LIMIT) {
            var iterator = MESHES.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        Mesh mesh = buildMesh(key);
        MESHES.put(key, mesh);
        return mesh;
    }

    private static Mesh buildMesh(MeshKey key) {
        float halfWidth = key.width() * PIXEL / 2;
        float halfHeight = key.height() * PIXEL / 2;
        Knot[] profile = switch (key.framing().style()) {
            case NONE -> null;
            case OAK -> OAK;
            case DARK_OAK -> DARK_OAK;
            case GILDED -> GILDED;
            case IRON -> IRON;
            case STONE -> STONE;
            case BAMBOO -> BAMBOO;
            case WEATHERED_COPPER -> WEATHERED_COPPER;
            case AMETHYST -> AMETHYST;
            case BLACKSTONE -> BLACKSTONE;
            case PORCELAIN -> PORCELAIN;
        };
        if (profile == null) {
            return new Mesh(halfWidth, halfHeight, 0, 0, List.of(), List.of());
        }
        if (key.framing().profile() == PaintingFrameProfile.FLAT) {
            profile = flatProfile(profile);
        }
        Knot innerLip = profile[profile.length - 1];
        // Keep a visible opening on legacy sub-block canvases, then apply the chosen fixed profile size.
        float fittedStandard = Math.min(PIXEL, Math.min(halfWidth, halfHeight) * 0.46F / innerLip.inset());
        float scale = fittedStandard * key.framing().size().scale();
        float overhang = key.framing().outside() ? innerLip.inset() * scale : 0;
        List<Face> faces = new ArrayList<>();
        float depth = 0;
        float surfaceDistance = PROFILE_TEXTURE_START;
        for (int band = 1; band < profile.length; band++) {
            Knot outside = profile[band - 1];
            Knot inside = profile[band];
            depth = Math.max(depth, inside.depth() * scale);
            float nextDistance = surfaceDistance + profileLength(outside, inside) * scale;
            for (int edge = 0; edge < 4; edge++) {
                addBand(faces, halfWidth, halfHeight, scale, overhang, outside, inside, edge, surfaceDistance, nextDistance);
            }
            surfaceDistance = nextDistance;
        }
        if (overhang > 0) {
            // Outside rails can be seen from behind past the canvas, so close the back of the overhang.
            Knot outerBack = new Knot(0, 0, profile[1].material());
            float backDistance = surfaceDistance + profileLength(innerLip, outerBack) * scale;
            for (int edge = 0; edge < 4; edge++) {
                addBand(faces, halfWidth, halfHeight, scale, overhang, innerLip, outerBack, edge, surfaceDistance, backDistance);
            }
        }
        var visible = faces.stream()
                .filter(face -> viewDepth(face.normalX(), face.normalY(), face.normalZ()) < -0.001F)
                .sorted(Comparator.comparingDouble(Face::depthFromViewer).reversed()).toList();
        return new Mesh(halfWidth, halfHeight, depth, overhang, faces, visible);
    }

    private static Knot[] flatProfile(Knot[] wave) {
        Knot outerWall = wave[1];
        Knot crest = outerWall;
        for (int index = 2; index < wave.length; index++) {
            if (wave[index].depth() >= crest.depth()) {
                crest = wave[index];
            }
        }
        float innerInset = wave[wave.length - 1].inset();
        // Keep the Wave profile's width and maximum depth. A single bevel slopes down to
        // a shallow inside edge, and the lip still returns to the canvas plane.
        return new Knot[]{wave[0], new Knot(0, crest.depth(), outerWall.material()),
                new Knot(innerInset, crest.depth() * 0.35F, crest.material()), new Knot(innerInset, 0, crest.material())};
    }

    private static float profileLength(Knot start, Knot end) {
        return Mth.sqrt(Mth.square(end.inset() - start.inset()) + Mth.square(end.depth() - start.depth()));
    }

    private static void addBand(List<Face> faces, float halfWidth, float halfHeight, float scale, float overhang,
                                Knot outside, Knot inside, int edge, float outerV, float innerV) {
        int end = (edge + 1) % 4;
        // Subtract the overhang from the insets so the opening at the inner lip lands exactly on the canvas.
        float outer = outside.inset() * scale - overhang;
        float inner = inside.inset() * scale - overhang;
        // All zero-depth knots meet the canvas plane. Moving the frame forward opens a slit at grazing angles.
        float outerZ = CANVAS_Z - outside.depth() * scale;
        float innerZ = CANVAS_Z - inside.depth() * scale;
        Vertex a = corner(edge, edge, halfWidth, halfHeight, outer, outerZ, outerV);
        Vertex b = corner(edge, end, halfWidth, halfHeight, outer, outerZ, outerV);
        Vertex c = corner(edge, end, halfWidth, halfHeight, inner, innerZ, innerV);
        Vertex d = corner(edge, edge, halfWidth, halfHeight, inner, innerZ, innerV);
        float nx = (b.y() - a.y()) * (d.z() - a.z());
        float ny = -(b.x() - a.x()) * (d.z() - a.z());
        float nz = (b.x() - a.x()) * (d.y() - a.y()) - (b.y() - a.y()) * (d.x() - a.x());
        float normalLength = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= normalLength;
        ny /= normalLength;
        nz /= normalLength;
        List<Vertex> band = List.of(a, b, c, d);
        int firstU = Mth.floor(Math.min(a.u(), d.u()));
        int endU = Mth.ceil(Math.max(b.u(), c.u()));
        // Clip the mitered band geometrically before wrapping its texture. A slanted corner cuts a tile
        // at its true length instead of stretching the same U interval across both edges of the trapezoid.
        for (int tileU = firstU; tileU < endU; tileU++) {
            List<Vertex> stripe = clip(clip(band, true, tileU, true), true, tileU + 1, false);
            for (int tileV = Mth.floor(outerV); tileV < Mth.ceil(innerV); tileV++) {
                List<Vertex> polygon = clip(clip(stripe, false, tileV, true), false, tileV + 1, false);
                addTile(faces, polygon, tileU, tileV, nx, ny, nz, inside.material());
            }
        }
    }

    private static List<Vertex> clip(List<Vertex> polygon, boolean alongRail, float bound, boolean lower) {
        if (polygon.isEmpty()) {
            return polygon;
        }
        List<Vertex> clipped = new ArrayList<>(polygon.size() + 1);
        Vertex previous = polygon.get(polygon.size() - 1);
        float last = alongRail ? previous.u() : previous.v();
        for (Vertex vertex : polygon) {
            float next = alongRail ? vertex.u() : vertex.v();
            if ((last < bound && next > bound) || (last > bound && next < bound)) {
                clipped.add(previous.interpolate(vertex, (bound - last) / (next - last)));
            }
            if (lower ? next >= bound : next <= bound) {
                clipped.add(vertex);
            }
            previous = vertex;
            last = next;
        }
        return clipped;
    }

    private static void addTile(List<Face> faces, List<Vertex> polygon, int tileU, int tileV,
                                float nx, float ny, float nz, Material material) {
        if (polygon.size() < 3) {
            return;
        }
        Vertex first = polygon.get(0).inTile(tileU, tileV);
        if (polygon.size() == 4) {
            faces.add(new Face(first, polygon.get(1).inTile(tileU, tileV),
                    polygon.get(2).inTile(tileU, tileV), polygon.get(3).inTile(tileU, tileV), nx, ny, nz, material));
            return;
        }
        for (int index = 1; index < polygon.size() - 1; index++) {
            Vertex b = polygon.get(index).inTile(tileU, tileV);
            Vertex c = polygon.get(index + 1).inTile(tileU, tileV);
            // Both rendering paths use quad buffers. Duplicate the last point when a cut produces a triangle.
            faces.add(new Face(first, b, c, c, nx, ny, nz, material));
        }
    }

    private static Vertex corner(int edge, int index, float halfWidth, float halfHeight, float inset, float depth, float v) {
        float x = index == 0 || index == 3 ? halfWidth - inset : inset - halfWidth;
        float y = index < 2 ? inset - halfHeight : halfHeight - inset;
        float u = switch (edge) {
            case 0 -> halfWidth - x;
            case 1 -> halfHeight + y;
            case 2 -> halfWidth + x;
            default -> halfHeight - y;
        };
        return new Vertex(x, y, depth, u, v);
    }

    private static Knot start() {
        return new Knot(0, 0, null);
    }

    private static Knot knot(float inset, float depth, String sprite, int tint) {
        return new Knot(inset, depth, new Material(PaintingIdentifiers.id("block/" + sprite), tint));
    }

    private record Material(Identifier sprite, int tint) {
    }

    private record Knot(float inset, float depth, Material material) {
    }

    private record MeshKey(PaintingFraming framing, int width, int height) {
    }

    private record Mesh(float halfWidth, float halfHeight, float depth, float overhang,
                        List<Face> faces, List<Face> previewFaces) {
    }

    private record PreviewView(float x, float y, float scaleX, float scaleY) {
    }

    private record PreviewBounds(float left, float top, float right, float bottom) {
        float width() {
            return right - left;
        }

        float height() {
            return bottom - top;
        }

        PreviewBounds union(PreviewBounds other) {
            return new PreviewBounds(Math.min(left, other.left), Math.min(top, other.top),
                    Math.max(right, other.right), Math.max(bottom, other.bottom));
        }
    }

    private record PlaqueFace(Vertex a, Vertex b, Vertex c, Vertex d, int tint) {
        float depthFromViewer() {
            return viewDepth((a.x() + b.x() + c.x() + d.x()) / 4,
                    (a.y() + b.y() + c.y() + d.y()) / 4, (a.z() + b.z() + c.z() + d.z()) / 4);
        }

        void draw(PaintingGuiQuads quads, PreviewView view) {
            previewVertex(quads, view, a, null, tint);
            previewVertex(quads, view, b, null, tint);
            previewVertex(quads, view, c, null, tint);
            previewVertex(quads, view, d, null, tint);
        }
    }

    private record Vertex(float x, float y, float z, float u, float v) {
        Vertex interpolate(Vertex other, float fraction) {
            return new Vertex(Mth.lerp(fraction, x, other.x), Mth.lerp(fraction, y, other.y),
                    Mth.lerp(fraction, z, other.z), Mth.lerp(fraction, u, other.u), Mth.lerp(fraction, v, other.v));
        }

        Vertex inTile(int tileU, int tileV) {
            return new Vertex(x, y, z, Math.clamp((u - tileU) * TILE_PIXELS, 0, TILE_PIXELS),
                    Math.clamp((v - tileV) * TILE_PIXELS, 0, TILE_PIXELS));
        }
    }

    private record Face(Vertex a, Vertex b, Vertex c, Vertex d, float normalX, float normalY, float normalZ,
                        Material material) {
        float centreX() {
            return (a.x() + b.x() + c.x() + d.x()) / 4;
        }

        float centreY() {
            return (a.y() + b.y() + c.y() + d.y()) / 4;
        }

        float depthFromViewer() {
            return viewDepth(centreX(), centreY(), (a.z() + b.z() + c.z() + d.z()) / 4);
        }
    }
}
