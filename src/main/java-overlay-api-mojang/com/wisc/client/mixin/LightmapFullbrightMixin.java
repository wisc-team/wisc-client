package com.wisc.client.mixin;

import com.wisc.client.WiscClientMod;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies full brightness only while the player's client setting is enabled. */
@Mixin(Lightmap.class)
public abstract class LightmapFullbrightMixin {
    @Inject(method = "getBrightness", at = @At("HEAD"), cancellable = true)
    private static void wisc$useFullbright(DimensionType dimension, int lightLevel,
                                           CallbackInfoReturnable<Float> callback) {
        if (WiscClientMod.modules().isEnabled("fullbright")) {
            callback.setReturnValue(1.0F);
        }
    }
}
