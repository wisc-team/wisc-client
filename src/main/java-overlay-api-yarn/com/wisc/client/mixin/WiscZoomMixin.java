package com.wisc.client.mixin;

import com.wisc.client.zoom.ZoomState;
import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class WiscZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void wisc$applyZoom(Camera camera, float tickProgress, boolean changingFov,
                                CallbackInfoReturnable<Float> callback) {
        float vanilla = callback.getReturnValue();
        callback.setReturnValue(changingFov ? GameplayTweaks.fov(vanilla) : ZoomState.apply(vanilla));
    }
}
