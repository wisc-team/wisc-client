package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class WiscViewMixin {
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void wisc$bob(CallbackInfo ci) { if (GameplayTweaks.suppress(false)) ci.cancel(); }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void wisc$hurt(CallbackInfo ci) { if (GameplayTweaks.suppress(true)) ci.cancel(); }
}
