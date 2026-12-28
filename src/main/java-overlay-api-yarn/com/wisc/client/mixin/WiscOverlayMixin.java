package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
abstract class WiscOverlayMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void wisc$fire(CallbackInfo ci) { if (GameplayTweaks.hideOverlay(true)) ci.cancel(); }

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void wisc$water(CallbackInfo ci) { if (GameplayTweaks.hideOverlay(false)) ci.cancel(); }
}
