package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;

/** Single tinted atlas. Source coordinates are in logical units, independent of GUI scale. */
@FunctionalInterface
public interface GlassCanvas extends HudLayout.Painter {
    String TEXTURE = "textures/ui/glass.png";
    int SIZE = 224;
    int HEIGHT = 420;

    void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int argb);

    default void fill(int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        blit(x, y, w, h, 18, 18, 2, 2, color);
    }

    default void text(String text, int x, int y, int color) {
    }

    default void hudText(String text, int x, int y, int color) {
        text(text, x, y, color);
    }

    @Override
    default int hudWidth(String label) { return textWidth(label); }

    @Override
    default void hudFill(int x, int y, int w, int h, int color) { fill(x, y, w, h, color); }

    @Override
    default void hudLabel(String label, int x, int y, int color, boolean shadow) { hudText(label, x, y, color); }

    default void title(String text, int x, int y, int color) {
        text(text, x, y, color);
    }

    default void modIcon(String id, int x, int y, int size) { hudIcon(id, x, y, size, false); }

    default void caption(String label, int x, int y, int color) { text(label, x, y, color); }

    // Optical centers for the two bundled Outfit providers, independent of icon size.
    default void centerText(String text, int x, int middle, int color) {
        text(text, x, middle - 5, color);
    }

    default void centerTitle(String text, int x, int middle, int color) {
        title(text, x, middle - 2, color);
    }

    default void toggle(int x, int middle, float progress, int track, int thumb) {
        blit(x, middle - 7, 24, 14, 118, 2, 28, 16, track);
        blit(x + 2 + Math.round(10 * progress), middle - 5, 10, 10, 82, 2, 32, 32, thumb);
    }

    default int textWidth(String text) {
        return text == null ? 0 : text.length() * 6;
    }

    default void pushClip(int x, int y, int w, int h) {
    }

    default void popClip() {
    }

    default void icon(int index, int x, int y, int size, int color) {
        int col = index % 8;
        int row = index / 8;
        blit(x, y, size, size, 2 + col * 28, 42 + row * 28, 24, 24, color);
    }

    /** Nine-slice corners keep their shape as the panel stretches. */
    default void panel(int x, int y, int w, int h, int radius, int color, boolean outline) {
        int u = 2;
        int r = Math.min(radius, Math.min(w, h) / 2);
        // Each outline has a one-unit stroke at its native radius. Never shrink a
        // one-unit stroke with the corner, or filtering erases the straight runs.
        if (outline) {
            int index = Math.max(0, Math.min(16, r - 1));
            int u0 = index % 5 * 42 + 2;
            int v0 = index / 5 * 42 + 226;
            int edge = r + 2;
            blit(x, y, r, r, u0, v0, r, r, color);
            blit(x + w - r, y, r, r, u0 + edge, v0, r, r, color);
            blit(x, y + h - r, r, r, u0, v0 + edge, r, r, color);
            blit(x + w - r, y + h - r, r, r, u0 + edge, v0 + edge, r, r, color);
            fill(x + r, y, w - 2 * r, 1, color);
            fill(x + r, y + h - 1, w - 2 * r, 1, color);
            fill(x, y + r, 1, h - 2 * r, color);
            fill(x + w - 1, y + r, 1, h - 2 * r, color);
            return;
        }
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
            if (mid > 0) {
                blit(x + r, y + r, mid, side, u + 16, 18, 4, 4, color);
            }
        }
    }

    /** The launcher exports its palette and appearance together at launch. */
    record Theme(int surface, int text, int muted, int accent, int focus, int hover, int card, int accentText,
                 int radius, float border, boolean still) {
        public Theme(WiscConfig config) {
            this(config.getThemeSurfaceArgb(0xFF0B0D0A),
                    config.getThemeColorArgb("text", 0xFFF1F5EC),
                    config.getThemeColorArgb("muted", 0xFFB1BAAD),
                    config.getThemeColorArgb("accent", 0xFF46BA34),
                    config.getThemeColorArgb("focus", config.getThemeColorArgb("accent", 0xFF46BA34)),
                    config.getThemeColorArgb("hover", 0xFF262923),
                    config.getThemeColorArgb("card", 0xFF20251D),
                    config.getThemeColorArgb("accentText", 0xFFFFFFFF),
                    (int) Math.round(11 * config.getCornerScale()),
                    (float) config.getBorderWidth(), config.isReduceMotionEnabled());
        }
    }
}
