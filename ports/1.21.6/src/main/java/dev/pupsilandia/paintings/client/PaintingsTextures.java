package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.pupsilandia.paintings.PaintNetwork;
import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.easel.EaselEntity;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.platform.PaintingIdentifiers;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

public final class PaintingsTextures {
    public static final int CANVAS_COLOR_RGB = 0xF0EBE3;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int CACHE_CAPACITY = 64;
    private static final ResourceLocation[] SLOT_PATHS = slotPaths();
    private static final ArtworkTexture MISSING = new ArtworkTexture(-1, 0, 0);
    private static final long REQUEST_INTERVAL_MS = 50;
    private static final long RESPONSE_TIMEOUT_MS = 5_000;
    private static final Map<UUID, ArtworkTexture> CACHE = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<UUID, Long> REQUESTS = new HashMap<>();
    private static final BitSet USED_SLOTS = new BitSet(CACHE_CAPACITY);
    private static long nextRequestAt;

    private PaintingsTextures() {
    }

    @Nullable
    public static ResourceLocation get(CustomPainting painting) {
        UUID imageId = painting.imageId();
        if (imageId == null) {
            return null;
        }
        ArtworkTexture texture = getOrRequest(imageId, painting);
        return texture == null ? null : texture.location();
    }

    @Nullable
    public static ResourceLocation get(EaselEntity easel) {
        UUID imageId = easel.imageId();
        if (imageId == null) {
            return null;
        }
        ArtworkTexture texture = getOrRequest(imageId, easel);
        return texture == null ? null : texture.location();
    }

    @Nullable
    static ArtworkTexture getItem(UUID imageId) {
        return getOrRequest(imageId, null);
    }

    static boolean itemImageMissing(UUID imageId) {
        return CACHE.get(imageId) == MISSING;
    }

    @Nullable
    private static ArtworkTexture getOrRequest(UUID imageId, @Nullable Entity display) {
        ArtworkTexture texture = CACHE.get(imageId);
        if (texture != null) {
            return texture == MISSING ? null : texture;
        }

        long now = Util.getMillis();
        if (now >= nextRequestAt && now >= REQUESTS.getOrDefault(imageId, 0L)
                && Minecraft.getInstance().getConnection() != null) {
            REQUESTS.values().removeIf(until -> until < now);
            REQUESTS.put(imageId, now + RESPONSE_TIMEOUT_MS);
            nextRequestAt = now + REQUEST_INTERVAL_MS;
            if (display == null) {
                PaintNetwork.requestItemImage(imageId);
            } else {
                PaintNetwork.requestImage(display.getId(), imageId);
            }
        }
        return null;
    }

    // Called by the network handler on the client thread, outside the render pass.
    public static void accept(UUID imageId, byte[] png) {
        if (REQUESTS.remove(imageId) == null || CACHE.containsKey(imageId)) {
            return;
        }
        if (png.length == 0) {
            makeRoom();
            CACHE.put(imageId, MISSING);
            return;
        }
        if (!PaintingFormat.hasSupportedPngHeader(png)) {
            LOGGER.warn("Discarded an invalid painting image {}", imageId);
            makeRoom();
            CACHE.put(imageId, MISSING);
            return;
        }

        NativeImage pixels = null;
        DynamicTexture texture = null;
        try {
            pixels = NativeImage.read(new ByteArrayInputStream(png));
            compositeCanvas(pixels);
            int width = pixels.getWidth();
            int height = pixels.getHeight();
            texture = new DynamicTexture(() -> "PupsiPaintings artwork " + imageId, pixels);
            pixels = null; // The texture owns the native image after construction.
            makeRoom();
            int slot = USED_SLOTS.nextClearBit(0);
            Minecraft.getInstance().getTextureManager().register(SLOT_PATHS[slot], texture);
            texture = null; // The texture manager owns it until eviction or logout.
            USED_SLOTS.set(slot);
            CACHE.put(imageId, new ArtworkTexture(slot, width, height));
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not load painting image {}", imageId, exception);
            makeRoom();
            CACHE.put(imageId, MISSING);
        } finally {
            if (texture != null) {
                texture.close();
            }
            if (pixels != null) {
                pixels.close();
            }
        }
    }

    static void clearClientCache() {
        for (ArtworkTexture texture : CACHE.values()) {
            release(texture);
        }
        CACHE.clear();
        REQUESTS.clear();
        nextRequestAt = 0;
    }

    private static void makeRoom() {
        if (CACHE.size() >= CACHE_CAPACITY) {
            var oldest = CACHE.entrySet().iterator();
            release(oldest.next().getValue());
            oldest.remove();
        }
    }

    private static void release(ArtworkTexture texture) {
        if (texture != MISSING) {
            Minecraft.getInstance().getTextureManager().release(texture.location());
            USED_SLOTS.clear(texture.slot());
        }
    }

    private static void compositeCanvas(NativeImage image) {
        // Composite before uploading so the artwork and canvas need only one opaque surface.
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixel(x, y);
                int opaque = overCanvas(pixel);
                if (opaque != pixel) {
                    image.setPixel(x, y, opaque);
                }
            }
        }
    }

    private static int overCanvas(int pixel) {
        int alpha = ARGB.alpha(pixel);
        if (alpha == 255) {
            return pixel;
        }
        return ARGB.color(255,
                composite(ARGB.red(pixel), ARGB.red(CANVAS_COLOR_RGB), alpha),
                composite(ARGB.green(pixel), ARGB.green(CANVAS_COLOR_RGB), alpha),
                composite(ARGB.blue(pixel), ARGB.blue(CANVAS_COLOR_RGB), alpha));
    }

    private static int composite(int ink, int canvas, int alpha) {
        return (ink * alpha + canvas * (255 - alpha) + 127) / 255;
    }

    private static ResourceLocation[] slotPaths() {
        // RenderType also caches by resource location. Recycling slot paths bounds both caches.
        ResourceLocation[] paths = new ResourceLocation[CACHE_CAPACITY];
        for (int slot = 0; slot < paths.length; slot++) {
            paths[slot] = PaintingIdentifiers.id(PupsiPaintings.ID, "painting_cache/" + slot);
        }
        return paths;
    }

    record ArtworkTexture(int slot, int width, int height) {
        ResourceLocation location() {
            return SLOT_PATHS[slot];
        }

        void draw(GuiGraphics graphics, int x, int y, int drawWidth, int drawHeight) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, location(), x, y, 0, 0,
                    drawWidth, drawHeight, width, height, width, height);
        }
    }
}
