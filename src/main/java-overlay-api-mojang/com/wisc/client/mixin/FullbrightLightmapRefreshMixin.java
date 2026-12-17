package com.wisc.client.mixin;

import com.wisc.client.WiscClientMod;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rebuilds the lightmap immediately when Fullbright changes state. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class FullbrightLightmapRefreshMixin {
    @Shadow
    private boolean needsUpdate;

    @Unique
    private boolean wisc$lastFullbright;

    @Inject(method = "extract", at = @At("HEAD"))
    private void wisc$refreshOnToggle(LightmapRenderState state, float tickDelta, CallbackInfo callback) {
        boolean enabled = WiscClientMod.modules().isEnabled("fullbright");
        if (enabled != wisc$lastFullbright) {
            needsUpdate = true;
            wisc$lastFullbright = enabled;
        }
    }
}
