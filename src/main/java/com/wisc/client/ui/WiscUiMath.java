package com.wisc.client.ui;

/**
 * Pure-Java color, easing, and rounded-geometry helpers for in-game Wisc UI.
 */
public final class WiscUiMath {
    private WiscUiMath() {
    }

    public static float clamp01(float value) {
        if (value <= 0.0F) {
            return 0.0F;
        }
        return Math.min(1.0F, value);
    }

    public static float easeOutCubic(float t) {
        float u = 1.0F - clamp01(t);
        return 1.0F - u * u * u;
    }

    public static float approach(float current, float target, float dtSeconds, float speed) {
        if (dtSeconds <= 0.0F || speed <= 0.0F) {
            return target;
        }
        float factor = 1.0F - (float) Math.exp(-speed * dtSeconds);
        float next = current + (target - current) * factor;
        return Math.abs(target - next) < 0.002F ? target : next;
    }

    public static int withAlpha(int argb, float alphaScale) {
        int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(alphaScale));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static int mix(int fromArgb, int toArgb, float t) {
        float k = clamp01(t);
        int fa = (fromArgb >>> 24) & 0xFF;
        int fr = (fromArgb >>> 16) & 0xFF;
        int fg = (fromArgb >>> 8) & 0xFF;
        int fb = fromArgb & 0xFF;

        int ta = (toArgb >>> 24) & 0xFF;
        int tr = (toArgb >>> 16) & 0xFF;
        int tg = (toArgb >>> 8) & 0xFF;
        int tb = toArgb & 0xFF;

        int a = Math.round(fa + (ta - fa) * k);
        int r = Math.round(fr + (tr - fr) * k);
        int g = Math.round(fg + (tg - fg) * k);
        int b = Math.round(fb + (tb - fb) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Returns the horizontal inset in pixels for row {@code row} of a rounded
     * rectangle of height {@code height} and corner {@code radius}.
     */
    public static int roundedRowInset(int row, int height, int radius) {
        if (radius <= 0 || height <= 0) {
            return 0;
        }
        int r = Math.min(radius, height / 2);
        int dy = -1;
        if (row < r) {
            dy = r - row - 1;
        } else if (row >= height - r) {
            dy = row - (height - r);
        }
        if (dy < 0) {
            return 0;
        }
        double dx = Math.sqrt(Math.max(0.0, (double) r * r - (double) dy * dy));
        return Math.max(0, r - (int) Math.round(dx));
    }
}
