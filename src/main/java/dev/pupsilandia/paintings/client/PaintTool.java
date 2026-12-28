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
    MOVE,
    BURN,
    DODGE,
    SMUDGE;

    private final String key = name().toLowerCase(Locale.ROOT);

    String key() {
        return key;
    }

    Parameter parameter() {
        return switch (this) {
            case FILL, WAND -> Parameter.TOLERANCE;
            case BURN, DODGE, SMUDGE -> Parameter.STRENGTH;
            default -> null;
        };
    }

    enum Parameter {
        TOLERANCE("tolerance"),
        STRENGTH("strength");

        private final String key;

        Parameter(String key) {
            this.key = key;
        }

        String key() {
            return key;
        }
    }
}
