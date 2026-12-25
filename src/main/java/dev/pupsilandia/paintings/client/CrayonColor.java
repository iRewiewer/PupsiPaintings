package dev.pupsilandia.paintings.client;

import java.awt.Color;
import java.util.HexFormat;

final class CrayonColor {
    private static final HexFormat HEX = HexFormat.of().withUpperCase();
    private static final int RGB_MASK = 0x00FFFFFF;

    private double hue;
    private double saturation;
    private double value;
    private double alpha;

    CrayonColor(int argb) {
        setArgb(argb);
    }

    int argb() {
        return fromHsv(hue, saturation, value, alpha);
    }

    void setArgb(int argb) {
        int red = argb >>> 16 & 255;
        int green = argb >>> 8 & 255;
        int blue = argb & 255;
        float[] hsb = Color.RGBtoHSB(red, green, blue, null);
        // A neutral color has no hue. Keep the last hue when moving back into the spectrum.
        if (hsb[1] > 0) {
            hue = hsb[0];
        }
        saturation = hsb[1];
        value = hsb[2];
        alpha = (argb >>> 24) / 255.0;
    }

    double hue() {
        return hue;
    }

    double saturation() {
        return saturation;
    }

    double value() {
        return value;
    }

    double alpha() {
        return alpha;
    }

    void setHue(double hue) {
        this.hue = unit(hue);
    }

    void setSaturationValue(double saturation, double value) {
        this.saturation = unit(saturation);
        this.value = unit(value);
    }

    void setAlpha(double alpha) {
        this.alpha = unit(alpha);
    }

    String hex() {
        int argb = argb();
        if ((argb >>> 24) == 255) {
            return "#" + HEX.toHexDigits(argb & RGB_MASK, 6);
        }
        return "#" + HEX.toHexDigits(Integer.rotateLeft(argb, 8));
    }

    boolean setHex(String input) {
        if (input == null) {
            return false;
        }
        String digits = input.strip();
        if (digits.startsWith("#")) {
            digits = digits.substring(1);
        }
        if (digits.length() != 6 && digits.length() != 8) {
            return false;
        }
        try {
            int packed = HexFormat.fromHexDigits(digits);
            setArgb(digits.length() == 6 ? 0xFF000000 | packed : Integer.rotateRight(packed, 8));
            return true;
        } catch (IllegalArgumentException invalidHex) {
            return false;
        }
    }

    static int fromHsv(double hue, double saturation, double value, double alpha) {
        int rgb = Color.HSBtoRGB((float) unit(hue), (float) unit(saturation), (float) unit(value)) & RGB_MASK;
        int alphaByte = (int) Math.round(unit(alpha) * 255);
        return alphaByte << 24 | rgb;
    }

    private static double unit(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }
}
