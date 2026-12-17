package com.wisc.client.zoom;

/** Dependency-free checks for Zoom's key and lifecycle state. */
public final class ZoomControllerChecks {
    private ZoomControllerChecks() {
    }

    public static int run() {
        int checks = 0;
        ZoomController controller = new ZoomController();

        check(controller.update(true, true, true, false, true, ZoomController.Mode.HOLD),
                "hold mode activates while its key is down");
        checks++;
        check(!controller.update(true, false, true, false, true, ZoomController.Mode.HOLD),
                "hold mode releases immediately with its key");
        checks++;

        check(controller.update(true, true, true, false, true, ZoomController.Mode.TOGGLE),
                "toggle mode activates on key press");
        checks++;
        check(controller.update(true, true, true, false, true, ZoomController.Mode.TOGGLE),
                "toggle mode stays active while the key remains down");
        checks++;
        check(controller.update(true, false, true, false, true, ZoomController.Mode.TOGGLE),
                "toggle mode stays active after key release");
        checks++;
        check(!controller.update(true, true, true, false, true, ZoomController.Mode.TOGGLE),
                "toggle mode deactivates on the next key press");
        checks++;

        check(!controller.update(true, true, true, true, true, ZoomController.Mode.TOGGLE),
                "opening a screen disables zoom and consumes the held key");
        checks++;
        check(!controller.update(true, true, true, false, true, ZoomController.Mode.TOGGLE),
                "closing a screen while the key stays down does not toggle zoom");
        checks++;
        check(!controller.update(true, true, true, false, true, ZoomController.Mode.HOLD),
                "hold zoom remains blocked while the key is held through a screen");
        checks++;
        check(!controller.update(true, false, true, false, true, ZoomController.Mode.HOLD),
                "releasing the key clears the screen hold block");
        checks++;
        check(controller.update(true, true, true, false, true, ZoomController.Mode.HOLD),
                "hold zoom works after a fresh press");
        checks++;
        check(!controller.update(false, true, true, false, true, ZoomController.Mode.HOLD),
                "disabling the module resets zoom immediately");
        checks++;
        check(!controller.update(true, true, false, false, true, ZoomController.Mode.HOLD),
                "leaving the world resets zoom immediately");
        checks++;
        check(!controller.update(true, true, true, false, false, ZoomController.Mode.HOLD),
                "losing window focus disables zoom immediately");
        checks++;
        return checks;
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
