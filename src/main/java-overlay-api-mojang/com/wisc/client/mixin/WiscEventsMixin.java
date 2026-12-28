package com.wisc.client.mixin;

import com.wisc.client.module.Widget;
import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class WiscEventsMixin {
    @Inject(method = "handleDamageEvent", at = @At("RETURN"))
    private void wisc$damage(ClientboundDamageEventPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        var client = Minecraft.getInstance();
        var p = client.player;
        if (state == null || p == null || client.level == null) return;
        if (event.entityId() == p.getId()) {
            var source = client.level.getEntity(event.sourceCauseId());
            state.events().hurt(source instanceof Player && source != p, source == null ? 0 : source.getX() - p.getX(),
                    source == null ? 0 : source.getZ() - p.getZ(), p.getYRot(), GameplayTweaks.now());
        } else if (event.sourceCauseId() == p.getId() && client.level.getEntity(event.entityId()) instanceof LivingEntity target) {
            state.hit(event.entityId(), target instanceof Player);
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("RETURN"))
    private void wisc$pop(ClientboundEntityEventPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        var client = Minecraft.getInstance();
        if (state != null && event.getEventId() == EntityEvent.PROTECTED_FROM_DEATH && client.level != null
                && client.player != null && event.getEntity(client.level) == client.player) state.events().pop(GameplayTweaks.now());
    }

    @Inject(method = "handleSetTime", at = @At("RETURN"))
    private void wisc$time(ClientboundSetTimePacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state != null) state.events().time(event.gameTime(), GameplayTweaks.now());
    }

    @Inject(method = "setActionBarText", at = @At("RETURN"))
    private void wisc$action(ClientboundSetActionBarTextPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state != null) state.events().message(Widget.ACTION_BAR, event.text().getString(), GameplayTweaks.now());
    }

    @Inject(method = "setTitleText", at = @At("RETURN"))
    private void wisc$title(ClientboundSetTitleTextPacket event, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state != null) state.events().message(Widget.TITLE, event.text().getString(), GameplayTweaks.now());
    }
}
