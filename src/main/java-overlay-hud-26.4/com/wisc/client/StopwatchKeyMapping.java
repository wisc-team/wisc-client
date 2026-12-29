package com.wisc.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

final class StopwatchKeyMapping extends KeyMapping {
    StopwatchKeyMapping(Category category) {
        super("key.wisc-client.stopwatch", InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(), category);
    }

    @Override
    public void setKey(InputConstants.Key key) {
        // Older profiles saved GLFW's -1 for unbound. SDL would poll it as a keyboard index.
        boolean legacyUnbound = key.getType() == InputConstants.Type.KEYBOARD && key.getValue() == -1;
        super.setKey(legacyUnbound ? InputConstants.UNKNOWN : key);
    }
}
