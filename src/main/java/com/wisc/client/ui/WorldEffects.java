package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Transient, client-only effects. No chat content or camera history is saved. */
public final class WorldEffects {
    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final Map<UUID, Bubble> bubbles = new LinkedHashMap<>();
    private record Bubble(String text, long expiry) {}
    public interface Projector { Point head(UUID sender, int range); }
    public record Point(double x, double y, double depth) {}
    private float yaw, pitch;
    private long previous;
    private boolean tracking;

    public WorldEffects(ModuleRegistry modules, WiscConfig config) {
        this.modules = modules;
        this.config = config;
    }

    public void reset() {
        tracking = false;
        bubbles.clear();
    }

    /** Select the dominant angular direction and quantize shutter length to three radii. */
    public String blur(float newYaw, float newPitch, long nanos, boolean playing) {
        if (!playing || !modules.isEnabled("motion_blur") || config.isReduceMotionEnabled()) {
            tracking = false;
            return null;
        }
        float horizontal = Math.abs((float) Math.IEEEremainder(newYaw - yaw, 360));
        float vertical = Math.abs(newPitch - pitch);
        long elapsed = nanos - previous;
        boolean valid = tracking && elapsed > 0 && elapsed < 200_000_000L;
        tracking = true;
        yaw = newYaw;
        pitch = newPitch;
        previous = nanos;
        if (!valid) return null;
        double speed = Math.max(horizontal, vertical) * 1_000_000_000.0 / elapsed;
        if (speed < 35) return null;
        int strength = config.option("motion_blur", "strength", 3);
        int level = Math.min(3, 1 + strength + (speed > 240 ? 1 : 0) + (speed > 600 ? 1 : 0));
        return (horizontal >= vertical ? "motion_x" : "motion_y") + level;
    }

    public void receive(UUID sender, String visible, long now) {
        if (!modules.isEnabled("chat_bubbles") || sender == null || visible == null || visible.isBlank()) return;
        int seconds = switch (config.option("chat_bubbles", "duration", 3)) { case 1 -> 3; case 2 -> 8; default -> 5; };
        bubbles.remove(sender);
        if (bubbles.size() >= 12) bubbles.remove(bubbles.keySet().iterator().next());
        int length = visible.offsetByCodePoints(0, Math.min(96, visible.codePointCount(0, visible.length())));
        bubbles.put(sender, new Bubble(visible.substring(0, length).replace('\n', ' ').replace('\r', ' '), now + seconds * 1000L));
    }

    public void draw(GlassCanvas c, Projector projector, int width, int height, long now) {
        if (!modules.isEnabled("chat_bubbles")) { bubbles.clear(); return; }
        if (bubbles.isEmpty()) return;
        int range = switch (config.option("chat_bubbles", "distance", 3)) { case 1 -> 8; case 2 -> 32; default -> 16; };
        bubbles.values().removeIf(b -> b.expiry <= now);
        for (var entry : bubbles.entrySet()) {
            Point point = projector.head(entry.getKey(), range);
            if (point == null || !(Math.abs(point.x) < 1 && Math.abs(point.y) < 1 && point.depth >= 0 && point.depth < 1)) continue;
            String text = entry.getValue().text;
            int max = Math.min(156, width / 2);
            if (c.hudWidth(text) > max) {
                int end = text.length();
                while (end > 0 && c.hudWidth(text.substring(0, end) + "...") > max) end = text.offsetByCodePoints(end, -1);
                text = text.substring(0, end) + "...";
            }
            int w = c.hudWidth(text) + 12;
            int anchor = (int) Math.round((1 + point.x) * width / 2);
            int left = Math.max(2, Math.min(width - w - 2, anchor - w / 2));
            int y = (int) Math.round((1 - point.y) * height / 2) - 21;
            if (y < 2) continue;
            int tip = Math.max(left + 5, Math.min(left + w - 5, anchor));
            c.panel(left, y, w, 16, 5, 0xDE10151F, false);
            for (int i = 0; i < 3; i++) c.fill(tip - 2 + i, y + 16 + i, 5 - 2 * i, 1, 0xDE10151F);
            c.hudLabel(text, left + 6, y + 4, 0xFFFFFFFF, false);
        }
    }
}
