package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both 26.x targets expose the world field of view on Camera. */
@Mixin(Camera.class)
abstract class WiscZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void wisc$applyZoom(CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(GameplayTweaks.fov(callback.getReturnValue()));
    }
}
