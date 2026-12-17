package com.wisc.client.mixin;

import com.wisc.client.zoom.ZoomState;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies zoom to the camera field of view on the 26.4 adapter. */
@Mixin(Camera.class)
abstract class WiscZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void wisc$applyZoom(CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(ZoomState.apply(callback.getReturnValue()));
    }
}
