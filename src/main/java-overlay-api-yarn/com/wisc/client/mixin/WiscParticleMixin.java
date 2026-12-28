package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
abstract class WiscParticleMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void wisc$reduce(CallbackInfo ci) { if (GameplayTweaks.skipParticle()) ci.cancel(); }
}
