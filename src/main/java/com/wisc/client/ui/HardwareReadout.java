package com.wisc.client.ui;

import java.util.concurrent.CompletableFuture;

import static com.wisc.client.module.Widget.BATTERY;
import static com.wisc.client.module.Widget.CPU_TEMPERATURE;

/** Sensor drivers may block; keep one request in flight and publish on the client tick. */
public final class HardwareReadout {
    public interface Source {
        Sample read(boolean temperature, boolean battery);
    }

    public record Sample(double celsius, double fraction, boolean charging, boolean plugged) {
        public String temperature(int mode) {
            if (!Double.isFinite(celsius) || celsius <= 0) return "Unavailable";
            return mode == 0 ? Math.round(celsius) + " C" : Math.round(celsius * 1.8 + 32) + " F";
        }

        public String battery(int mode) {
            if (!Double.isFinite(fraction) || fraction < 0 || fraction > 1) return "Unavailable";
            String power = charging ? "Charging" : plugged ? "Plugged in" : "On battery";
            String level = Math.round(fraction * 100) + "%";
            return switch (mode) { case 1 -> level; case 2 -> power; default -> level + " " + power; };
        }
    }

    private static final Sample UNKNOWN = new Sample(0, -1, false, false);
    private CompletableFuture<Sample> pending;
    private long next;
    private Sample last = UNKNOWN;
    private Source source;

    public void bind(Source source) { this.source = source; }

    void update(WidgetReadout widgets, long now) {
        boolean temp = widgets.enabled(CPU_TEMPERATURE), battery = widgets.enabled(BATTERY);
        if (!temp && !battery) return;
        if (pending != null && pending.isDone()) {
            last = pending.join();
            pending = null;
        }
        if (source != null && pending == null && (next == 0 || now >= next)) {
            next = now + 5000;
            pending = CompletableFuture.supplyAsync(() -> source.read(temp, battery)).exceptionally(error -> UNKNOWN);
        }
        if (temp) widgets.put(CPU_TEMPERATURE, last.temperature(widgets.mode(CPU_TEMPERATURE)));
        if (battery) {
            widgets.put(BATTERY, last.battery(widgets.mode(BATTERY)));
            widgets.fraction(BATTERY, (float) last.fraction());
        }
    }
}
