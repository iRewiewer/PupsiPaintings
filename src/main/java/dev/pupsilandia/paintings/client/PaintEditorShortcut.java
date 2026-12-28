package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.Locale;

enum PaintEditorShortcut {
    BRUSH(PaintTool.BRUSH, "b"),
    EYEDROPPER("eyedropper", "i", 0),
    LINE(PaintTool.LINE),
    ERASER(PaintTool.ERASER),
    FILL(PaintTool.FILL),
    WAND(PaintTool.WAND),
    RECTANGLE(PaintTool.RECTANGLE),
    LASSO(PaintTool.LASSO),
    MOVE(PaintTool.MOVE),
    BURN(PaintTool.BURN),
    DODGE(PaintTool.DODGE),
    SMUDGE(PaintTool.SMUDGE),
    ROTATE("editor_rotate"),
    UNDO("undo", "z", Binding.CONTROL),
    REDO("redo", "y", Binding.CONTROL);

    private final String id = name().toLowerCase(Locale.ROOT);
    private final String labelKey;
    @Nullable
    private final PaintTool tool;
    private final Binding defaultBinding;

    PaintEditorShortcut(PaintTool tool) {
        this(tool, "tool." + tool.key(), Binding.UNBOUND);
    }

    PaintEditorShortcut(PaintTool tool, String defaultKey) {
        this(tool, "tool." + tool.key(), Binding.keyboard(defaultKey, 0));
    }

    PaintEditorShortcut(String labelKey) {
        this(null, labelKey, Binding.UNBOUND);
    }

    PaintEditorShortcut(String labelKey, String defaultKey, int modifiers) {
        this(null, labelKey, Binding.keyboard(defaultKey, modifiers));
    }

    PaintEditorShortcut(@Nullable PaintTool tool, String labelKey, Binding defaultBinding) {
        this.tool = tool;
        this.labelKey = labelKey;
        this.defaultBinding = defaultBinding;
    }

    static PaintEditorShortcut forTool(PaintTool tool) {
        return valueOf(tool.name());
    }

    String id() {
        return id;
    }

    Component label() {
        return Component.translatable("screen.pupsipaintings." + labelKey);
    }

    @Nullable
    PaintTool tool() {
        return tool;
    }

    Binding defaultBinding() {
        return defaultBinding;
    }

    record Binding(InputConstants.Key key, int modifiers) {
        static final int CONTROL = 1;
        static final int SHIFT = 2;
        static final int ALT = 4;
        static final int SUPER = 8;
        static final int ALL_MODIFIERS = CONTROL | SHIFT | ALT | SUPER;
        static final Binding UNBOUND = new Binding(InputConstants.UNKNOWN, 0);

        private static Binding keyboard(String key, int modifiers) {
            return new Binding(InputConstants.getKey("key.keyboard." + key), modifiers);
        }

        static boolean canBind(InputConstants.Key key) {
            int keyCode = key.getValue();
            return !key.equals(InputConstants.UNKNOWN) && keyCode != InputConstants.KEY_ESCAPE
                    && keyCode != InputConstants.KEY_TAB && !PaintShortcutInput.isModifier(keyCode);
        }

        boolean isBound() {
            return !key.equals(InputConstants.UNKNOWN);
        }

        boolean matches(int keyCode, int normalizedModifiers) {
            return isBound() && key.getValue() == keyCode && modifiers == normalizedModifiers;
        }

        Component label() {
            if (!isBound()) {
                return Component.translatable("screen.pupsipaintings.settings.shortcut_unbound");
            }
            StringBuilder prefix = new StringBuilder();
            if ((modifiers & CONTROL) != 0) {
                prefix.append("Ctrl+");
            }
            if ((modifiers & SHIFT) != 0) {
                prefix.append("Shift+");
            }
            if ((modifiers & ALT) != 0) {
                prefix.append("Alt+");
            }
            if ((modifiers & SUPER) != 0) {
                prefix.append("Super+");
            }
            return Component.literal(prefix.toString()).append(key.getDisplayName());
        }
    }
}
