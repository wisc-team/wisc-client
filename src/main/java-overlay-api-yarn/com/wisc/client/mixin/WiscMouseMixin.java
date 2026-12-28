package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
abstract class WiscMouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void wisc$press(long window, MouseInput event, int action, CallbackInfo ci) {
        if (action == 1 && MinecraftClient.getInstance().currentScreen == null) GameplayTweaks.mouse(event.button());
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void wisc$wheel(long window, double x, double y, CallbackInfo ci) {
        if (MinecraftClient.getInstance().currentScreen == null && GameplayTweaks.scroll(y)) ci.cancel();
    }
}
