package com.wisc.client.mixin;

import com.wisc.client.WiscClientMod;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Uses full light levels while enabled without changing saved video settings. */
@Mixin(LightmapTextureManager.class)
public abstract class LightmapFullbrightMixin {
    @Inject(method = "getBrightness(Lnet/minecraft/world/dimension/DimensionType;I)F",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void wisc$brighten(DimensionType dimension, int lightLevel,
                                      CallbackInfoReturnable<Float> callback) {
        if (WiscClientMod.modules().isEnabled("fullbright")) {
            callback.setReturnValue(1.0F);
        }
    }

    @Redirect(method = "update(F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/dimension/DimensionType;ambientLight()F"),
            require = 0)
    private float wisc$fullbrightAmbientLight(DimensionType dimension) {
        if (WiscClientMod.modules().isEnabled("fullbright")) {
            return 1.0F;
        }
        return dimension.ambientLight();
    }
}
