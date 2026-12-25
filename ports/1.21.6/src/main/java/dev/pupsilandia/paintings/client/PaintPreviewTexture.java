package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

final class PaintPreviewTexture implements AutoCloseable {
    private final ResourceLocation id;
    private DynamicTexture texture;
    private int width;
    private int height;

    PaintPreviewTexture(ResourceLocation id) {
        this.id = id;
    }

    ResourceLocation location() {
        return texture == null ? null : id;
    }

    void update(int[] argb, int width, int height) {
        if (width < 1 || height < 1 || argb.length != (long) width * height) {
            throw new IllegalArgumentException("Preview dimensions do not match its pixels");
        }
        if (texture == null || this.width != width || this.height != height) {
            close();
            DynamicTexture resized = new DynamicTexture(id::toString, width, height, false);
            try {
                Minecraft.getInstance().getTextureManager().register(id, resized);
            } catch (RuntimeException failure) {
                resized.close();
                throw failure;
            }
            texture = resized;
            this.width = width;
            this.height = height;
        }

        NativeImage pixels = texture.getPixels();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels.setPixel(x, y, argb[y * width + x]);
            }
        }
        texture.upload();
        // NativeImage upload sets sampling state. Explicitly leave it at nearest after each update.
        texture.setFilter(false, false);
    }

    void draw(GuiGraphics graphics, Viewport bounds) {
        if (texture == null || bounds.width <= 0 || bounds.height <= 0) {
            return;
        }
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(bounds.x, bounds.y);
            graphics.pose().scale(bounds.width / width, bounds.height / height);
            graphics.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, width, height, width, height);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    static Viewport fit(int x, int y, int width, int height, int imageWidth, int imageHeight, double guiScale) {
        if (width <= 0 || height <= 0 || imageWidth <= 0 || imageHeight <= 0 || guiScale <= 0) {
            return new Viewport(x, y, 0, 0);
        }
        int left = (int) Math.ceil(x * guiScale);
        int top = (int) Math.ceil(y * guiScale);
        int availableWidth = (int) Math.floor((x + width) * guiScale) - left;
        int availableHeight = (int) Math.floor((y + height) * guiScale) - top;
        if (availableWidth <= 0 || availableHeight <= 0) {
            return new Viewport(x, y, 0, 0);
        }

        double scale = Math.min((double) availableWidth / imageWidth, (double) availableHeight / imageHeight);
        if (scale >= 1) {
            scale = Math.floor(scale);
        }
        int drawWidth = Math.max(1, (int) Math.round(imageWidth * scale));
        int drawHeight = Math.max(1, (int) Math.round(imageHeight * scale));
        int startX = left + (availableWidth - drawWidth) / 2;
        int startY = top + (availableHeight - drawHeight) / 2;
        return new Viewport((float) (startX / guiScale), (float) (startY / guiScale),
                (float) (drawWidth / guiScale), (float) (drawHeight / guiScale));
    }

    @Override
    public void close() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            texture = null;
        }
    }

    record Viewport(float x, float y, float width, float height) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }

        int pixelX(double mouseX, int imageWidth) {
            return pixel(mouseX, x, width, imageWidth);
        }

        int pixelY(double mouseY, int imageHeight) {
            return pixel(mouseY, y, height, imageHeight);
        }

        private static int pixel(double mouse, float start, float length, int size) {
            if (length <= 0 || size <= 0) {
                return 0;
            }
            int index = (int) Math.floor((mouse - start) * size / length);
            return Math.max(0, Math.min(size - 1, index));
        }
    }
}
