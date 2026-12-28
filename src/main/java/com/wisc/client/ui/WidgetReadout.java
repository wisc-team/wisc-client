package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.module.Widget;
import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static com.wisc.client.module.Widget.*;

/** Tick-sampled data. Only enabled widgets request game data from the target adapter. */
public final class WidgetReadout {
    public final GameEvents events = new GameEvents(this);
    public final HardwareReadout hardware = new HardwareReadout();
    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final EnumMap<Widget, String> labels = new EnumMap<>(Widget.class);
    private final EnumMap<Widget, Float> fractions = new EnumMap<>(Widget.class);
    public float fraction(String id) { return fractions.getOrDefault(Widget.find(id), -1F); }
    void fraction(Widget widget, float amount) { fractions.put(widget, amount); }
    private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private long joined, active, start, elapsed, nextSample;
    private boolean connected, running, paused, clicked;
    private float yaw, pitch;
    private static final DateTimeFormatter[] CLOCKS = {pattern("HH:mm"), pattern("h:mm a"), pattern("HH:mm:ss")};
    private static final DateTimeFormatter[] DATES = {pattern("yyyy-MM-dd"), pattern("dd/MM/yyyy"), pattern("MM/dd/yyyy")};

    public WidgetReadout(ModuleRegistry modules, WiscConfig config) {
        this.modules = modules;
        this.config = config;
    }

    private static DateTimeFormatter pattern(String value) {
        return DateTimeFormatter.ofPattern(value, Locale.ROOT);
    }

    public boolean enabled(Widget widget) { return modules.isEnabled("hud") && modules.isEnabled(widget.id); }
    public int mode(Widget widget) { return config.option(widget.id, "detail", widget.choices.size()); }
    public String label(String id) { return labels.get(Widget.find(id)); }

    public void put(Widget widget, Object value) {
        if (value == null) labels.remove(widget);
        else labels.put(widget, widget.label + ": " + value);
    }

    public void disconnect() {
        events.reset();
        connected = running = paused = clicked = false;
        elapsed = 0;
        left.clear();
        right.clear();
        labels.clear();
        fractions.clear();
    }

    public void press(int button, long now) {
        if (!connected) return;
        clicked = true;
        if (enabled(CPS) && (button == 0 || button == 1)) (button == 0 ? left : right).addLast(now);
    }

    public void stopwatch(long now) {
        if (!enabled(STOPWATCH)) return;
        if (running) {
            running = false;
            paused = true;
            elapsed = now - start;
        } else if (paused) {
            elapsed = 0;
            paused = false;
        } else {
            running = true;
            start = now;
        }
    }

    private static int clicks(ArrayDeque<Long> times, long now) {
        while (!times.isEmpty() && now - times.peekFirst() >= 1000) times.removeFirst();
        return times.size();
    }

    private static String duration(long ms, boolean tenths) {
        long seconds = ms / 1000;
        return seconds / 3600 + ":" + two(seconds / 60 % 60) + ":" + two(seconds % 60)
                + (tenths ? "." + ms / 100 % 10 : "");
    }

    private static String two(long n) { return n < 10 ? "0" + n : Long.toString(n); }

    public void tick(long now, float newYaw, float newPitch, boolean moving) {
        if (!connected) {
            joined = active = nextSample = now;
            connected = true;
        }
        if (moving || clicked || newYaw != yaw || newPitch != pitch) active = now;
        clicked = false;
        yaw = newYaw;
        pitch = newPitch;
        if (!modules.isEnabled(STOPWATCH.id)) {
            running = paused = false;
            elapsed = 0;
        }
        if (!modules.isEnabled("hud")) return;
        events.tick(now, yaw);
        if (enabled(CPS)) pair(CPS, clicks(left, now), clicks(right, now), " | ");
        else { left.clear(); right.clear(); }
        if (enabled(ROTATION)) pair(ROTATION, Math.floorMod(Math.round(yaw) + 180, 360) - 180, Math.round(pitch), " / ");
        if (enabled(PLAYTIME)) put(PLAYTIME, mode(PLAYTIME) == 0 ? duration(now - joined, false) : (now - joined) / 60000 + " min");
        if (enabled(AFK_TIMER)) put(AFK_TIMER, mode(AFK_TIMER) == 1 && now - active < 60000 ? null : duration(now - active, false));
        if (enabled(STOPWATCH)) put(STOPWATCH, duration(running ? now - start : elapsed, mode(STOPWATCH) == 1));
        if (now >= nextSample) {
            nextSample = now + 1000;
            if (enabled(LOCAL_CLOCK) || enabled(DATE)) {
                var time = LocalDateTime.now();
                if (enabled(LOCAL_CLOCK)) put(LOCAL_CLOCK, CLOCKS[mode(LOCAL_CLOCK)].format(time));
                if (enabled(DATE)) put(DATE, DATES[mode(DATE)].format(time));
            }
            if (enabled(SYSTEM_CPU) || enabled(SYSTEM_MEMORY)) sampleSystem();
            hardware.update(this, now);
        }
    }

    private void sampleSystem() {
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            if (enabled(SYSTEM_CPU)) {
                double load = mode(SYSTEM_CPU) == 0 ? os.getCpuLoad() : os.getProcessCpuLoad();
                put(SYSTEM_CPU, load < 0 ? "-" : percent(load));
            }
            if (enabled(SYSTEM_MEMORY)) {
                long total = os.getTotalMemorySize(), used = total - os.getFreeMemorySize();
                put(SYSTEM_MEMORY, total <= 0 ? "-" : mode(SYSTEM_MEMORY) == 0 ? percent((double) used / total)
                        : HudReadout.gib(used) + " / " + HudReadout.gib(total) + " GiB");
            }
        } else {
            if (enabled(SYSTEM_CPU)) put(SYSTEM_CPU, "-");
            if (enabled(SYSTEM_MEMORY)) put(SYSTEM_MEMORY, "-");
        }
    }

    private static String percent(double fraction) { return Math.round(100 * Math.max(0, Math.min(1, fraction))) + "%"; }

    public void pair(Widget widget, int a, int b, String separator) {
        put(widget, switch (mode(widget)) { case 1 -> a; case 2 -> b; default -> a + separator + b; });
    }

    public void vitals(float saturation, int level, float progress, int air, int maxAir, float charge) {
        if (enabled(SATURATION)) fraction(SATURATION, saturation / 20F);
        if (enabled(EXPERIENCE)) fraction(EXPERIENCE, progress);
        if (enabled(AIR)) fraction(AIR, Math.max(0, air) / (float) Math.max(1, maxAir));
        if (enabled(ATTACK_INDICATOR)) fraction(ATTACK_INDICATOR, charge);
        if (enabled(SATURATION)) put(SATURATION, mode(SATURATION) == 0 ? Math.round(saturation * 10) / 10.0 : percent(saturation / 20.0));
        if (enabled(EXPERIENCE)) put(EXPERIENCE, switch (mode(EXPERIENCE)) {
            case 1 -> level; case 2 -> percent(progress); default -> level + " (" + percent(progress) + ")";
        });
        if (enabled(AIR)) put(AIR, mode(AIR) == 0 ? percent((double) air / Math.max(1, maxAir)) : Math.max(0, air) + " / " + maxAir);
        if (enabled(ATTACK_INDICATOR)) put(ATTACK_INDICATOR, mode(ATTACK_INDICATOR) == 0 ? percent(charge) : charge >= 1 ? "Ready" : "Charging");
    }

    public void server(boolean local, String name, String address) {
        put(SERVER_ADDRESS, local ? "Singleplayer" : switch (mode(SERVER_ADDRESS)) {
            case 1 -> name == null ? "Multiplayer" : name;
            case 2 -> address == null ? "Multiplayer" : address;
            default -> "Multiplayer";
        });
    }

    public void inventory(int slots, int free, int normal, int special, int matching) {
        if (enabled(ARROW)) put(ARROW, switch (mode(ARROW)) { case 1 -> normal; case 2 -> special; default -> normal + special; });
        if (enabled(ITEM_COUNTER)) put(ITEM_COUNTER, matching);
        if (enabled(INVENTORY_TRACKER)) put(INVENTORY_TRACKER, mode(INVENTORY_TRACKER) == 0 ? free + " free" : (slots - free) + " / " + slots);
    }

    public void equipment(Widget slot, String name, int count, int max, int damage) {
        int remaining = Math.max(0, max - damage);
        fraction(slot, count > 0 && max > 0 ? remaining / (float) max : -1);
        int choice = mode(slot);
        if (count <= 0) put(slot, "Empty");
        else if (slot == OFF_HAND && choice == 0) put(slot, name + (count > 1 ? " x" + count : ""));
        else if (choice == 2) put(slot, name);
        else if (max <= 0) put(slot, "-");
        else if (slot != OFF_HAND && choice == 1) put(slot, remaining + " / " + max);
        else put(slot, percent((double) remaining / max));
    }

    public record Effect(String name, int level, int ticks) {
        private String shortName() { return name + " " + level; }
        private String timed() {
            long seconds = (ticks + 19L) / 20;
            return shortName() + (ticks < 0 ? " unlimited" : " " + seconds / 60 + ":" + two(seconds % 60));
        }
    }

    public void effects(List<Effect> effects) {
        var sorted = effects.stream().sorted(Comparator.comparingInt((Effect e) -> e.ticks < 0 ? Integer.MAX_VALUE : e.ticks)
                .thenComparing(Effect::name));
        put(POTION, switch (mode(POTION)) {
            case 1 -> effects.size();
            case 2 -> effects.isEmpty() ? "None" : sorted.limit(3).map(Effect::shortName).collect(Collectors.joining(", "));
            default -> sorted.findFirst().map(Effect::timed).orElse("None");
        });
    }

    public void target(String block, String position, String face, String entity, double distance, int fuse) {
        if (enabled(TARGET_BLOCK)) put(TARGET_BLOCK, position == null ? "-" : mode(TARGET_BLOCK) == 0 ? position : face);
        if (enabled(WAILA)) {
            String name = mode(WAILA) != 2 && block != null ? block : mode(WAILA) != 1 ? entity : null;
            put(WAILA, name == null ? "-" : name);
        }
        if (enabled(RANGE)) put(RANGE, distance < 0 ? "-" : String.format(Locale.ROOT, mode(RANGE) == 0 ? "%.1f m" : "%.2f m", distance));
        if (enabled(TNT_TIMER)) put(TNT_TIMER, fuse < 0 ? null : mode(TNT_TIMER) == 0 ? Math.ceil(fuse / 2.0) / 10 + " s" : fuse + " ticks");
    }

    public void mining(int stage) {
        fraction(BLOCK_BREAK, stage / 10F);
        put(BLOCK_BREAK, stage < 0 ? null : mode(BLOCK_BREAK) == 0 ? stage * 10 + "%" : stage + " / 10");
    }
}
