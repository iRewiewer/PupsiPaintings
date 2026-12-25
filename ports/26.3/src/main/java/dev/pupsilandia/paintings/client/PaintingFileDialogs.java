package dev.pupsilandia.paintings.client;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;

import static org.lwjgl.sdl.SDLDialog.SDL_FILEDIALOG_OPENFILE;
import static org.lwjgl.sdl.SDLDialog.SDL_FILEDIALOG_SAVEFILE;
import static org.lwjgl.sdl.SDLDialog.SDL_PROP_FILE_DIALOG_FILTERS_POINTER;
import static org.lwjgl.sdl.SDLDialog.SDL_PROP_FILE_DIALOG_LOCATION_STRING;
import static org.lwjgl.sdl.SDLDialog.SDL_PROP_FILE_DIALOG_NFILTERS_NUMBER;
import static org.lwjgl.sdl.SDLDialog.SDL_PROP_FILE_DIALOG_TITLE_STRING;
import static org.lwjgl.sdl.SDLDialog.SDL_PROP_FILE_DIALOG_WINDOW_POINTER;
import static org.lwjgl.sdl.SDLDialog.SDL_ShowFileDialogWithProperties;
import static org.lwjgl.sdl.SDLError.SDL_GetError;
import static org.lwjgl.sdl.SDLProperties.SDL_CreateProperties;
import static org.lwjgl.sdl.SDLProperties.SDL_DestroyProperties;
import static org.lwjgl.sdl.SDLProperties.SDL_SetNumberProperty;
import static org.lwjgl.sdl.SDLProperties.SDL_SetPointerProperty;
import static org.lwjgl.sdl.SDLProperties.SDL_SetStringProperty;
import static org.lwjgl.system.MemoryUtil.NULL;
import static org.lwjgl.system.MemoryUtil.memFree;
import static org.lwjgl.system.MemoryUtil.memGetAddress;
import static org.lwjgl.system.MemoryUtil.memUTF8;

final class PaintingFileDialogs {
    private static final AtomicReference<PendingDialog> PENDING = new AtomicReference<>();

    private PaintingFileDialogs() {
    }

    static CompletableFuture<String> choose(Minecraft client, boolean saving, String title, String defaultFile,
                                            String description, List<String> extensions) {
        var dialog = new PendingDialog();
        client.execute(() -> {
            if (!PENDING.compareAndSet(null, dialog)) {
                dialog.result.completeExceptionally(new IllegalStateException("A painting file dialog is already open"));
                return;
            }
            try {
                dialog.open(client.getWindow().handle(), saving, title, defaultFile, description, extensions);
            } catch (RuntimeException | LinkageError failure) {
                if (PENDING.compareAndSet(dialog, null)) {
                    dialog.close();
                    dialog.result.completeExceptionally(failure);
                }
            }
        });
        return dialog.result;
    }

    private static void finish(long userData, long files, int filter) {
        PendingDialog dialog = PENDING.getAndSet(null);
        if (dialog == null) {
            return;
        }
        try (dialog) {
            if (files == NULL) {
                dialog.result.completeExceptionally(dialogError());
                return;
            }
            long first = memGetAddress(files);
            // SDL owns the filename storage until this callback returns.
            dialog.result.complete(first == NULL ? null : memUTF8(first));
        } catch (RuntimeException failure) {
            dialog.result.completeExceptionally(failure);
        }
    }

    private static IllegalStateException dialogError() {
        return new IllegalStateException("SDL file dialog failed: " + SDL_GetError());
    }

    private static final class Callback {
        // A single native callback serves every dialog and lives for the client process.
        private static final SDL_DialogFileCallback FINISH = SDL_DialogFileCallback.create(PaintingFileDialogs::finish);
    }

    private static final class PendingDialog implements AutoCloseable {
        private final CompletableFuture<String> result = new CompletableFuture<>();
        private ByteBuffer filterName;
        private ByteBuffer filterPattern;
        private SDL_DialogFileFilter.Buffer filters;
        private int properties;

        void open(long window, boolean saving, String title, String defaultFile, String description, List<String> extensions) {
            // SDL can read filter names and patterns after returning from the call.
            filterName = memUTF8(description);
            filterPattern = memUTF8(String.join(";", extensions));
            filters = SDL_DialogFileFilter.calloc(1).name(filterName).pattern(filterPattern);
            properties = SDL_CreateProperties();
            if (properties == 0
                    || !SDL_SetPointerProperty(properties, SDL_PROP_FILE_DIALOG_WINDOW_POINTER, window)
                    || !SDL_SetStringProperty(properties, SDL_PROP_FILE_DIALOG_TITLE_STRING, title)
                    || !SDL_SetPointerProperty(properties, SDL_PROP_FILE_DIALOG_FILTERS_POINTER, filters.address())
                    || !SDL_SetNumberProperty(properties, SDL_PROP_FILE_DIALOG_NFILTERS_NUMBER, filters.remaining())
                    || (!defaultFile.isEmpty() && !SDL_SetStringProperty(properties, SDL_PROP_FILE_DIALOG_LOCATION_STRING,
                    Path.of(defaultFile).toAbsolutePath().toString()))) {
                throw dialogError();
            }
            SDL_ShowFileDialogWithProperties(saving ? SDL_FILEDIALOG_SAVEFILE : SDL_FILEDIALOG_OPENFILE,
                    Callback.FINISH, NULL, properties);
        }

        @Override
        public void close() {
            if (properties != 0) {
                SDL_DestroyProperties(properties);
            }
            if (filters != null) {
                filters.free();
            }
            memFree(filterName);
            memFree(filterPattern);
        }
    }
}
