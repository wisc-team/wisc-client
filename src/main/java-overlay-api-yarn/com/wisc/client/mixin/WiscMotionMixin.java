package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.Pool;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class WiscMotionMixin {
    @Shadow @Final private Pool pool;

    @Inject(method = "renderWorld", at = @At("TAIL"))
    private void wisc$blur(CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state == null) return;
        var client = MinecraftClient.getInstance();
        var camera = client.gameRenderer.getCamera();
        String name = state.effects.blur(camera.getYaw(), camera.getPitch(), System.nanoTime(),
                client.currentScreen == null && client.isWindowFocused() && client.player != null);
        if (name == null) return;
        var chain = client.getShaderLoader().loadPostEffect(Identifier.of("wisc-client", name), DefaultFramebufferSet.MAIN_ONLY);
        if (chain != null) chain.render(client.getFramebuffer(), pool);
    }
}
