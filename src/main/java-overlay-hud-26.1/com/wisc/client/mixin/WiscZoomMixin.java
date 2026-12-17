package com.wisc.client.mixin;

import com.wisc.client.zoom.ZoomState;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies zoom to the computed camera field of view on the 26.1-26.3 adapter. */
@Mixin(GameRenderer.class)
abstract class WiscZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void wisc$applyZoom(Camera camera, float tickProgress, boolean changingFov,
                                CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(ZoomState.apply(callback.getReturnValue()));
    }
}
