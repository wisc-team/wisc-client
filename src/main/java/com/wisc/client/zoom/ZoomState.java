package com.wisc.client.zoom;

/** Thread-safe state shared by the client input handler and the game renderer. */
public final class ZoomState {
    private static final double MIN_FACTOR = 1.25;
    private static final double MAX_FACTOR = 10.0;
    private static volatile boolean active;
    private static volatile double factor = 3.0;

    private ZoomState() {
    }

    public static void setActive(boolean value) {
        active = value;
    }

    public static boolean isActive() {
        return active;
    }

    public static void setFactor(double value) {
        if (!Double.isFinite(value)) {
            factor = 3.0;
            return;
        }
        factor = Math.max(MIN_FACTOR, Math.min(MAX_FACTOR, value));
    }

    public static double getFactor() {
        return factor;
    }

    /** Applies zoom to a vanilla FOV result without changing the user's FOV option. */
    public static float apply(float vanillaFov) {
        if (!active || !Float.isFinite(vanillaFov) || vanillaFov <= 0.0f) {
            return vanillaFov;
        }
        double zoomed = vanillaFov / factor;
        return (float) Math.max(1.0, Math.min(179.0, zoomed));
    }
}
