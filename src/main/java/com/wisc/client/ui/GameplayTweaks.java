package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.module.Widget;
import com.wisc.client.zoom.ZoomState;

/** Shared input and rendering controls. No changes to Minecraft's saved options. */
public final class GameplayTweaks {
    private static final int[] FPS = {15, 5, 30, 60};
    private static final int[] OFFSET = {10, 5, 20, -5, -10};
    private static final int[] HEALTH = {6, 4, 8, 10};
    private static final int[] WEAR = {10, 5, 15, 20};
    private static volatile GameplayTweaks current;
    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final WidgetReadout widgets;
    public final InventoryLens inventory;
    public final ChatLabels chat;
    public final WorldEffects effects;
    private int particles;
    private boolean input;
    private int lowest = 101;
    private String slot;
    private long markerUntil;
    private int lastCap = -1;
    private boolean lastFocus;

    public GameplayTweaks(ModuleRegistry modules, WiscConfig config, WidgetReadout widgets) {
        this.modules = modules;
        this.config = config;
        this.widgets = widgets;
        this.inventory = new InventoryLens(modules, config);
        this.chat = new ChatLabels(modules, config);
        this.effects = new WorldEffects(modules, config);
    }

    public void install() { current = this; }
    public static GameplayTweaks current() { return current; }
    public GameEvents events() { return widgets.events; }
    public static long now() { return System.nanoTime() / 1_000_000L; }

    public void hit(int target, boolean player) {
        long at = now();
        if (player) events().hit(target, at);
        if (modules.isEnabled("hit_markers") && (player || config.option("hit_markers", "target", 2) == 1)) {
            markerUntil = at + (config.option("hit_markers", "duration", 2) == 0 ? 150 : 300);
        }
    }
    public static boolean hasInput() { return current != null && current.input; }

    public void update(boolean playing, boolean zoom) {
        input = playing;
        if (!zoom || !ZoomState.isActive()) ZoomState.setFactor(config.zoomFactor());
        ZoomState.setActive(zoom);
    }

    public static void mouse(int button) {
        GameplayTweaks state = current;
        if (state != null && state.input) state.widgets.press(button, System.nanoTime() / 1_000_000L);
    }

    public static boolean scroll(double amount) {
        GameplayTweaks state = current;
        if (state == null || !state.input || !ZoomState.isActive() || amount == 0) return false;
        int speed = state.config.option("zoom", "scroll", 3);
        if (speed == 0) return false;
        ZoomState.setFactor(ZoomState.getFactor() + amount * (speed == 1 ? 0.25 : 1));
        return true;
    }

    public static float fov(float vanilla) {
        GameplayTweaks state = current;
        if (state != null && state.modules.isEnabled("fov_changer") && vanilla > 0) {
            int offset = OFFSET[state.config.option("fov_changer", "offset", OFFSET.length)];
            vanilla = Math.max(1, Math.min(179, vanilla + offset));
        }
        return ZoomState.apply(vanilla);
    }

    public static int fps(int vanilla, boolean focused) {
        GameplayTweaks state = current;
        if (state == null) return vanilla;
        int result = vanilla;
        if (!focused && state.modules.isEnabled("dynamic_fps")) {
            int cap = FPS[state.config.option("dynamic_fps", "limit", FPS.length)];
            result = vanilla <= 0 ? cap : Math.min(vanilla, cap);
        }
        state.lastCap = result;
        state.lastFocus = focused;
        return result;
    }

    public static boolean suppress(boolean hurt) {
        GameplayTweaks state = current;
        if (state == null || !state.modules.isEnabled("steady_view")) return false;
        int mode = state.config.option("steady_view", "hide", 3);
        return mode == 0 || mode == (hurt ? 2 : 1);
    }

    public static boolean hideOverlay(boolean fire) {
        GameplayTweaks state = current;
        if (state == null || !state.modules.isEnabled("clear_view")) return false;
        int mode = state.config.option("clear_view", "hide", 3);
        return mode == 2 || mode == (fire ? 0 : 1);
    }

    public static boolean skipParticle() {
        GameplayTweaks state = current;
        if (state == null || !state.modules.isEnabled("particles")) return false;
        int every = switch (state.config.option("particles", "keep", 4)) {
            case 1 -> 4; case 2 -> 10; case 3 -> 0; default -> 2;
        };
        return every == 0 || state.particles++ % every != 0;
    }

    public void beginGear() { lowest = 101; }

    public void gear(String name, int max, int damage) {
        if (max <= 0) return;
        int percent = (int) Math.ceil(Math.max(0, max - damage) * 100.0 / max);
        if (percent < lowest) {
            lowest = percent;
            slot = name;
        }
    }

    public void draw(HudLayout.Painter p, int width, int height, float health, int accent) {
        if (widgets.enabled(Widget.FPS_LIMIT)) {
            String focus = lastFocus ? "Focused" : "Background";
            String cap = lastCap < 0 ? "-" : lastCap == 0 ? "Unlimited" : Integer.toString(lastCap);
            widgets.put(Widget.FPS_LIMIT, switch (widgets.mode(Widget.FPS_LIMIT)) {
                case 1 -> focus; case 2 -> cap; default -> focus + " " + cap;
            });
        }
        int x = width / 2, y = height / 2;
        if (ZoomState.isActive()) {
            int bars = height * config.option("zoom", "bars", 3) / 16;
            if (bars > 0) {
                p.hudFill(0, 0, width, bars, 0xFF000000);
                p.hudFill(0, height - bars, width, bars, 0xFF000000);
            }
        }
        if (modules.isEnabled("hit_markers") && markerUntil != 0 && now() < markerUntil) {
            for (int d = 4; d <= 7; d++) {
                p.hudFill(x + d, y + d, 1, 1, accent);
                p.hudFill(x - d, y + d, 1, 1, accent);
                p.hudFill(x + d, y - d, 1, 1, accent);
                p.hudFill(x - d, y - d, 1, 1, accent);
            }
        }
        if (modules.isEnabled("crosshair")) {
            int ink = switch (config.option("crosshair", "ink", 4)) {
                case 1 -> 0xFFFFFFFF; case 2 -> 0xFFFF5555; case 3 -> 0xFF55FFFF; default -> accent;
            };
            int size = config.option("crosshair", "size", 3);
            int r = 2 + size * 2;
            switch (config.option("crosshair", "shape", 3)) {
                case 0 -> p.hudFill(x - size, y - size, size * 2 + 1, size * 2 + 1, ink);
                case 1 -> {
                    p.hudFill(x - r, y, 2 * r + 1, 1, ink);
                    p.hudFill(x, y - r, 1, 2 * r + 1, ink);
                }
                case 2 -> {
                    for (int i = -r; i <= r; i++) {
                        int j = (int) Math.round(Math.sqrt(r * r - i * i));
                        p.hudFill(x + i, y - j, 1, 1, ink);
                        p.hudFill(x + i, y + j, 1, 1, ink);
                        p.hudFill(x - j, y + i, 1, 1, ink);
                        p.hudFill(x + j, y + i, 1, 1, ink);
                    }
                }
            }
        }
        if (health <= 0) return;
        if (modules.isEnabled("low_health") && health <= HEALTH[config.option("low_health", "limit", 4)]) {
            p.hudLabel("Low health", x - p.hudWidth("Low health") / 2, y + 18, 0xFFFF5555, true);
        }
        if (modules.isEnabled("gear_warning") && lowest <= WEAR[config.option("gear_warning", "limit", 4)]) {
            String warning = slot + ": " + lowest + "% left";
            p.hudLabel(warning, x - p.hudWidth(warning) / 2, y + 30, 0xFFFFBB55, true);
        }
    }
}
