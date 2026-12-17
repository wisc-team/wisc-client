package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;

/** Single tinted atlas. Source coordinates are in logical units, independent of GUI scale. */
@FunctionalInterface
public interface GlassCanvas {
    String TEXTURE = "textures/ui/glass.png";
    int SIZE = 224;

    void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int argb);

    default void icon(int index, int x, int y, int size, int color) {
        blit(x, y, size, size, 2 + index * 28, 42, 24, 24, color);
    }

    /** Nine-slice corners keep their shape as the panel stretches. */
    default void panel(int x, int y, int w, int h, int radius, int color, boolean outline) {
        int u = outline ? 42 : 2;
        int r = Math.min(radius, Math.min(w, h) / 2);
        int right = x + w - r;
        int bottom = y + h - r;
        int mid = w - 2 * r;
        int side = h - 2 * r;
        blit(x, y, r, r, u, 2, 16, 16, color);
        blit(right, y, r, r, u + 20, 2, 16, 16, color);
        blit(x, bottom, r, r, u, 22, 16, 16, color);
        blit(right, bottom, r, r, u + 20, 22, 16, 16, color);
        if (mid > 0) {
            blit(x + r, y, mid, r, u + 16, 2, 4, 16, color);
            blit(x + r, bottom, mid, r, u + 16, 22, 4, 16, color);
        }
        if (side > 0) {
            blit(x, y + r, r, side, u, 18, 16, 4, color);
            blit(right, y + r, r, side, u + 20, 18, 16, 4, color);
            if (!outline && mid > 0) {
                blit(x + r, y + r, mid, side, u + 16, 18, 4, 4, color);
            }
        }
    }

    /** The launcher exports its palette and appearance together at launch. */
    record Theme(int surface, int text, int muted, int accent, int focus, int hover,
                 int radius, float border, boolean still) {
        public Theme(WiscConfig config) {
            this(config.getThemeSurfaceArgb(0xFF0B0D0A),
                    config.getThemeColorArgb("text", 0xFFF1F5EC),
                    config.getThemeColorArgb("muted", 0xFFB1BAAD),
                    config.getThemeColorArgb("accent", 0xFF46BA34),
                    config.getThemeColorArgb("focus", config.getThemeColorArgb("accent", 0xFF46BA34)),
                    config.getThemeColorArgb("hover", 0xFF262923),
                    (int) Math.round(12 * config.getCornerScale()),
                    (float) config.getBorderWidth(), config.isReduceMotionEnabled());
        }
    }
}
