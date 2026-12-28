package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InactivityFpsLimiter.class)
abstract class WiscFpsMixin {
    @Inject(method = "update", at = @At("RETURN"), cancellable = true)
    private void wisc$limit(CallbackInfoReturnable<Integer> ci) {
        int cap = GameplayTweaks.fps(ci.getReturnValueI(), MinecraftClient.getInstance().isWindowFocused());
        if (cap != ci.getReturnValueI()) ci.setReturnValue(cap);
    }
}
