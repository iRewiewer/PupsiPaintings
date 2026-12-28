package dev.pupsilandia.paintings.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pupsilandia.paintings.client.PaintEditorShortcut.Binding;

final class PaintShortcutInput {
    private PaintShortcutInput() {
    }

    static InputConstants.Key key(int keyCode) {
        return InputConstants.Type.KEYBOARD.getOrCreate(keyCode);
    }

    static boolean isModifier(int keyCode) {
        return switch (keyCode) {
            case InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL, InputConstants.KEY_LSHIFT,
                    InputConstants.KEY_RSHIFT, InputConstants.KEY_LALT, InputConstants.KEY_RALT,
                    InputConstants.KEY_LGUI, InputConstants.KEY_RGUI -> true;
            default -> false;
        };
    }

    static int normalizedModifiers(int modifiers) {
        return ((modifiers & InputConstants.MOD_CONTROL) != 0 ? Binding.CONTROL : 0)
                | ((modifiers & InputConstants.MOD_SHIFT) != 0 ? Binding.SHIFT : 0)
                | ((modifiers & InputConstants.MOD_ALT) != 0 ? Binding.ALT : 0)
                | ((modifiers & InputConstants.MOD_SUPER) != 0 ? Binding.SUPER : 0);
    }
}
