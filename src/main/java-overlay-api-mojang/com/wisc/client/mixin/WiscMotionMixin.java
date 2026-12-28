package com.wisc.client.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.wisc.client.WiscHudOverlay;
import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class WiscMotionMixin {
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void wisc$blur(CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state == null) return;
        var client = Minecraft.getInstance();
        if (client.player == null) return;
        String name = state.effects.blur(client.player.getYRot(), client.player.getXRot(), System.nanoTime(),
                !WiscHudOverlay.screenOpen() && client.isWindowActive());
        if (name == null) return;
        var chain = client.getShaderManager().getPostChain(Identifier.fromNamespaceAndPath("wisc-client", name), LevelTargetBundle.MAIN_TARGETS);
        if (chain != null) chain.process(WiscHudOverlay.worldTarget(client), resourcePool);
    }
}
