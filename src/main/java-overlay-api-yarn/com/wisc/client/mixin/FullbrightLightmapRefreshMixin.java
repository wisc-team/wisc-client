package com.wisc.client.mixin;

import com.wisc.client.WiscClientMod;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rebuilds the lightmap immediately when Fullbright changes state. */
@Mixin(LightmapTextureManager.class)
public abstract class FullbrightLightmapRefreshMixin {
    @Shadow
    private boolean dirty;

    @Unique
    private boolean wisc$lastFullbright;

    @Inject(method = "update", at = @At("HEAD"))
    private void wisc$refreshOnToggle(float tickDelta, CallbackInfo callback) {
        boolean enabled = WiscClientMod.modules().isEnabled("fullbright");
        if (enabled != wisc$lastFullbright) {
            dirty = true;
            wisc$lastFullbright = enabled;
        }
    }
}
