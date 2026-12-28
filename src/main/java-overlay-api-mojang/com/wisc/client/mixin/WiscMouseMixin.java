package com.wisc.client.mixin;

import com.wisc.client.WiscHudOverlay;
import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class WiscMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void wisc$press(long window, MouseButtonInfo event, int action, CallbackInfo ci) {
        if (action == 1 && GameplayTweaks.hasInput() && !WiscHudOverlay.screenOpen()) GameplayTweaks.mouse(event.button());
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void wisc$wheel(long window, double x, double y, CallbackInfo ci) {
        if (GameplayTweaks.hasInput() && !WiscHudOverlay.screenOpen() && GameplayTweaks.scroll(y)) ci.cancel();
    }
}
