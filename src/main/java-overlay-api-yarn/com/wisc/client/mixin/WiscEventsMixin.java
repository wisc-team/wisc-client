package com.wisc.client.mixin;

import com.wisc.client.module.Widget;
import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
abstract class WiscEventsMixin {
    @Inject(method = "onEntityDamage", at = @At("RETURN"))
    private void wisc$damage(EntityDamageS2CPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        var client = MinecraftClient.getInstance();
        var p = client.player;
        if (state == null || p == null || client.world == null) return;
        if (event.entityId() == p.getId()) {
            var source = client.world.getEntityById(event.sourceCauseId());
            state.events().hurt(source instanceof PlayerEntity && source != p, source == null ? 0 : source.getX() - p.getX(),
                    source == null ? 0 : source.getZ() - p.getZ(), p.getYaw(), GameplayTweaks.now());
        } else if (event.sourceCauseId() == p.getId() && client.world.getEntityById(event.entityId()) instanceof LivingEntity target) {
            state.hit(event.entityId(), target instanceof PlayerEntity);
        }
    }

    @Inject(method = "onEntityStatus", at = @At("RETURN"))
    private void wisc$pop(EntityStatusS2CPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        var client = MinecraftClient.getInstance();
        if (state != null && event.getStatus() == EntityStatuses.USE_TOTEM_OF_UNDYING && client.world != null
                && client.player != null && event.getEntity(client.world) == client.player) state.events().pop(GameplayTweaks.now());
    }

    @Inject(method = "onWorldTimeUpdate", at = @At("RETURN"))
    private void wisc$time(WorldTimeUpdateS2CPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state != null) state.events().time(event.time(), GameplayTweaks.now());
    }

    @Inject(method = "onOverlayMessage", at = @At("RETURN"))
    private void wisc$action(OverlayMessageS2CPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state != null) state.events().message(Widget.ACTION_BAR, event.text().getString(), GameplayTweaks.now());
    }

    @Inject(method = "onTitle", at = @At("RETURN"))
    private void wisc$title(TitleS2CPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state != null) state.events().message(Widget.TITLE, event.text().getString(), GameplayTweaks.now());
    }
}
