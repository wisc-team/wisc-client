package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

import static com.wisc.client.ui.WiscUiMath.*;

/** The five active modules fit on one surface, even at the minimum GUI size. */
public final class GlassMenu {
    private static final String[] IDS = {"hud", "fps_display", "coordinates", "zoom", "fullbright"};
    private static final int CLOSE = IDS.length;
    private final Box[] controls = new Box[CLOSE + 1];
    private final float[] hover = new float[controls.length];
    private final float[] switches = new float[IDS.length];
    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final Path path;
    private final GlassCanvas.Theme theme;
    private final String[] keys;

    private Box panel;
    private int focus = -1;
    private boolean saveError;
    private long lastFrame;

    private record Box(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return x <= px && px < x + w && y <= py && py < y + h;
        }

        int right() { return x + w; }
        int middle() { return y + h / 2; }
    }

    public GlassMenu(ModuleRegistry modules, WiscConfig config, Path path,
                     String hudKey, String zoomKey, String lightKey) {
        this.modules = modules;
        this.config = config;
        this.path = path;
        theme = new GlassCanvas.Theme(config);
        keys = new String[]{key(hudKey), "", "", key(zoomKey), key(lightKey)};
        for (int i = 0; i < IDS.length; i++) {
            switches[i] = modules.isEnabled(IDS[i]) ? 1 : 0;
        }
    }

    private static String key(String label) {
        String name = label.toUpperCase(Locale.ROOT);
        return name.length() <= 12 && name.chars().allMatch(c -> c >= 32 && c <= 126) ? name : "";
    }

    public void resize(int width, int height) {
        int row = Math.min(38, (height - 82) / 5);
        int w = Math.min(296, width - 24);
        int h = 66 + 5 * row;
        int left = (width - w) / 2;
        int top = (height - h) / 2;
        panel = new Box(left, top, w, h);
        controls[CLOSE] = new Box(panel.right() - 36, top + 10, 24, 24);
        for (int i = 0; i < IDS.length; i++) {
            int y = top + 44 + i * row + (i >= 3 ? 10 : 0);
            controls[i] = new Box(left + 9, y, w - 18, row);
        }
    }

    private int hit(double x, double y) {
        for (int i = 0; i < controls.length; i++) {
            if (controls[i].contains(x, y)) return i;
        }
        return -1;
    }

    public void moveFocus(boolean reverse) {
        if (focus < 0 && reverse) focus = 0;
        focus = Math.floorMod(focus + (reverse ? -1 : 1), controls.length);
    }

    public boolean click(double x, double y) {
        focus = -1;
        return activate(hit(x, y));
    }

    public boolean select() {
        return activate(focus);
    }

    // Only the close control requests dismissal from the adapter.
    private boolean activate(int index) {
        if (index < 0) return false;
        if (index == CLOSE) return true;
        String id = IDS[index];
        boolean previous = modules.isEnabled(id);
        modules.setEnabled(id, !previous);
        modules.writeToConfig(config);
        try {
            config.save(path);
            saveError = false;
        } catch (IOException ex) {
            modules.setEnabled(id, previous);
            modules.writeToConfig(config);
            saveError = true;
        }
        return false;
    }

    private float animate(float current, boolean on, float dt) {
        float target = on ? 1 : 0;
        return theme.still() || current == target ? target : approach(current, target, dt, 24);
    }

    public void render(GlassCanvas c, int mx, int my, long now) {
        float dt = Math.min(.08F, (now - lastFrame) / 1_000_000_000F);
        lastFrame = now;
        int pointed = hit(mx, my);
        int x = panel.x, y = panel.y, w = panel.w, h = panel.h;
        int r = theme.radius();
        c.panel(x, y + 2, w, h, r, 0x24000000, false);
        c.panel(x, y, w, h, r, theme.surface(), false);
        if (theme.border() > 0) {
            c.panel(x, y, w, h, r, withAlpha(theme.text(), .16F * theme.border()), true);
        }
        c.blit(x + 19, y + 10, 94, 24, 2, 70, 94, 24, theme.text());
        if (saveError) c.blit(x + 125, y + 10, 120, 24, 99, 70, 120, 24, 0xFFFF9D99);
        c.blit(x + 19, controls[3].y - 5, w - 38, 1, 18, 18, 2, 2, withAlpha(theme.text(), .13F));

        for (int i = 0; i < controls.length; i++) {
            Box b = controls[i];
            float over = hover[i] = animate(hover[i], pointed == i, dt);
            if (over > 0) {
                int shade = mix(theme.hover(), theme.text(), .12F);
                c.panel(b.x, b.y, b.w, b.h, r / 2, withAlpha(shade, .52F * over), false);
            }
            if (focus == i) c.panel(b.x, b.y, b.w, b.h, r / 2, theme.focus(), true);
            if (i == CLOSE) {
                c.icon(5, b.x + 3, b.y + 3, 18, mix(theme.muted(), theme.text(), over));
            } else {
                drawRow(c, b, i, dt);
            }
        }
    }

    private void drawRow(GlassCanvas c, Box row, int i, float dt) {
        int center = row.middle();
        int left = row.x + 10;
        int sx = row.right() - 36;
        boolean hidden = (i == 1 || i == 2) && !modules.isEnabled("hud");
        float on = switches[i] = animate(switches[i], modules.isEnabled(IDS[i]), dt);
        c.icon(i, left, center - 8, 16, theme.muted());
        c.blit(left + 26, center - 9, 96, 18, 2, 96 + i * 20, 96, 18,
                hidden ? theme.muted() : theme.text());
        if (hidden) {
            c.blit(sx - 48, center - 9, 36, 18, 102, 96, 36, 18, theme.muted());
        } else {
            drawKey(c, keys[i], sx - 14, center, i == 3);
        }
        int track = mix(mix(theme.hover(), theme.text(), .22F), theme.accent(), on);
        c.blit(sx, center - 7, 26, 14, 118, 2, 28, 16, track);
        c.blit(sx + 2 + Math.round(12 * on), center - 5, 10, 10, 82, 2, 32, 32, theme.text());
    }

    private void drawKey(GlassCanvas c, String key, int right, int y, boolean hold) {
        if (key.isEmpty()) return;
        if (key.equals("RIGHT SHIFT")) {
            c.blit(right - 44, y - 9, 44, 18, 102, 116, 44, 18, theme.muted());
            return;
        }
        int left = right - key.length() * 7;
        if (hold) c.blit(left - 24, y - 9, 22, 18, 102, 136, 22, 18, theme.muted());
        for (int i = 0; i < key.length(); i++) {
            int ch = key.charAt(i) - 32;
            c.blit(left + i * 7 - 2, y - 5, 12, 10, 102 + ch % 12 * 10,
                    154 + ch / 12 * 8, 10, 8, theme.muted());
        }
    }
}
