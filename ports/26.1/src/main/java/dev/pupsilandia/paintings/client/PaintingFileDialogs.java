package dev.pupsilandia.paintings.client;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

final class PaintingFileDialogs {
    private PaintingFileDialogs() {
    }

    static CompletableFuture<String> choose(Minecraft client, boolean saving, String title, String defaultFile,
                                            String description, List<String> extensions) {
        // A native dialog can wait indefinitely. Keep the game thread free to process keepalives.
        return CompletableFuture.supplyAsync(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var filters = stack.mallocPointer(extensions.size());
                for (String extension : extensions) {
                    filters.put(stack.UTF8("*." + extension));
                }
                filters.flip();
                return saving ? TinyFileDialogs.tinyfd_saveFileDialog(title, defaultFile, filters, description)
                        : TinyFileDialogs.tinyfd_openFileDialog(title, defaultFile, filters, description, false);
            }
        }, Util.ioPool());
    }
}
