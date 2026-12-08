package be.submanifold.pentelive;

/** WCAG 2 contrast math on ARGB ints. Pure: no android.graphics, so it runs in unit tests. */
public final class ColorContrast {
    private ColorContrast() {
    }

    private static double lin(int c8) {
        double c = c8 / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    public static double luminance(int argb) {
        return 0.2126 * lin((argb >> 16) & 0xFF) + 0.7152 * lin((argb >> 8) & 0xFF) + 0.0722 * lin(argb & 0xFF);
    }

    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        double hi = Math.max(la, lb);
        double lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    /**
     * Keeps hue and saturation and moves only HSL lightness (toward white on a dark background,
     * toward black on a light one) until the color reaches minRatio against the background.
     * Alpha is preserved; a color that already passes is returned unchanged.
     */
    public static int readableOn(int color, int background, double minRatio) {
        if (contrast(color, background) >= minRatio) {
            return color;
        }
        int alpha = color >>> 24;
        double r = ((color >> 16) & 0xFF) / 255.0;
        double g = ((color >> 8) & 0xFF) / 255.0;
        double b = (color & 0xFF) / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2;
        double h = 0;
        double s = 0;
        double d = max - min;
        if (d > 0) {
            s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            if (max == r) {
                h = (g - b) / d + (g < b ? 6 : 0);
            } else if (max == g) {
                h = (b - r) / d + 2;
            } else {
                h = (r - g) / d + 4;
            }
            h /= 6;
        }
        boolean lighten = luminance(background) < 0.5;
        int white = (alpha << 24) | 0xFFFFFF;
        int black = alpha << 24;
        while (true) {
            l += lighten ? 0.02 : -0.02;
            if (l >= 1.0 && lighten) {
                return white;
            }
            if (l <= 0.0 && !lighten) {
                return black;
            }
            int out = (alpha << 24) | hslToRgb(h, s, l);
            if (contrast(out, background) >= minRatio) {
                return out;
            }
        }
    }

    private static int hslToRgb(double h, double s, double l) {
        double r;
        double g;
        double b;
        if (s == 0) {
            r = g = b = l;
        } else {
            double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
            double p = 2 * l - q;
            r = hue(p, q, h + 1.0 / 3);
            g = hue(p, q, h);
            b = hue(p, q, h - 1.0 / 3);
        }
        return (to8(r) << 16) | (to8(g) << 8) | to8(b);
    }

    private static double hue(double p, double q, double t) {
        if (t < 0) t += 1;
        if (t > 1) t -= 1;
        if (t < 1.0 / 6) return p + (q - p) * 6 * t;
        if (t < 0.5) return q;
        if (t < 2.0 / 3) return p + (q - p) * (2.0 / 3 - t) * 6;
        return p;
    }

    private static int to8(double v) {
        return (int) Math.round(Math.max(0, Math.min(1, v)) * 255);
    }
}
