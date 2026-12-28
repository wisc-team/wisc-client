package com.wisc.client.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FramerateLimitTracker.class)
abstract class WiscFpsMixin {
    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void wisc$limit(CallbackInfoReturnable<Integer> ci) {
        int cap = GameplayTweaks.fps(ci.getReturnValueI(), Minecraft.getInstance().isWindowActive());
        if (cap != ci.getReturnValueI()) ci.setReturnValue(cap);
    }
}
