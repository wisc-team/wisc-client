package com.wisc.client.zoom;

/** Applies hold or toggle input while guarding client-only gameplay context. */
public final class ZoomController {
    public enum Mode {
        HOLD,
        TOGGLE
    }

    private boolean active;
    private boolean previousKeyDown;
    private boolean blockedUntilRelease;

    /**
     * Updates zoom state for one client tick.
     *
     * @param moduleEnabled whether the Zoom module is enabled
     * @param keyDown whether its key is currently down
     * @param inWorld whether a player and world are available
     * @param screenOpen whether a GUI is taking input
     * @param windowFocused whether Minecraft owns keyboard focus
     * @param mode hold or toggle behavior
     * @return the resulting active state
     */
    public boolean update(boolean moduleEnabled, boolean keyDown, boolean inWorld,
                          boolean screenOpen, boolean windowFocused, Mode mode) {
        if (!moduleEnabled || !inWorld || mode == null) {
            active = false;
            previousKeyDown = keyDown;
            blockedUntilRelease = keyDown;
            return false;
        }

        if (screenOpen || !windowFocused) {
            active = false;
            previousKeyDown = keyDown;
            blockedUntilRelease |= keyDown;
            return false;
        }

        if (blockedUntilRelease) {
            if (!keyDown) {
                blockedUntilRelease = false;
                previousKeyDown = false;
            } else {
                previousKeyDown = true;
            }
            active = false;
            return false;
        }

        if (mode == Mode.HOLD) {
            active = keyDown;
        } else if (keyDown && !previousKeyDown) {
            active = !active;
        }
        previousKeyDown = keyDown;
        return active;
    }

    /** Clears held and toggled state after a disconnect or world change. */
    public void reset() {
        active = false;
        previousKeyDown = false;
        blockedUntilRelease = false;
    }
}
