package dev.pupsilandia.paintings.client;

import java.util.Locale;

enum PaintTool {
    BRUSH,
    LINE,
    ERASER,
    FILL,
    WAND,
    RECTANGLE,
    LASSO,
    BURN,
    DODGE,
    SMUDGE;

    private final String key = name().toLowerCase(Locale.ROOT);

    String key() {
        return key;
    }
}
