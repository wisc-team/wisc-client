package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;

/** Native shadowed Minecraft text. Only rebuild strings when their values change. */
public final class HudReadout {
    @FunctionalInterface
    public interface Text {
        void draw(String label, int y, int color);
    }

    private final ModuleRegistry modules;
    private final int accent;
    private final int muted;
    private String fps;
    private String coords;
    private int frames, x, y, z;

    public HudReadout(ModuleRegistry modules, WiscConfig config) {
        this.modules = modules;
        accent = config.getThemeColorArgb("accent", 0xFF46BA34);
        muted = config.getThemeColorArgb("muted", 0xFFB1BAAD);
    }

    public void render(Text text, int rate, int bx, int by, int bz) {
        if (!modules.isEnabled("hud")) return;
        text.draw("Wisc Client", 8, accent);
        int row = 19;
        if (modules.isEnabled("fps_display")) {
            if (fps == null || frames != rate) {
                frames = rate;
                fps = frames + " FPS";
            }
            text.draw(fps, row, muted);
            row += 11;
        }
        if (modules.isEnabled("coordinates")) {
            if (coords == null || x != bx || y != by || z != bz) {
                x = bx;
                y = by;
                z = bz;
                coords = "XYZ: " + x + ", " + y + ", " + z;
            }
            text.draw(coords, row, muted);
        }
    }
}
