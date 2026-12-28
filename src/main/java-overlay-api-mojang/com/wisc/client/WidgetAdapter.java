package com.wisc.client;

import com.wisc.client.module.Widget;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.WidgetReadout;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import static com.wisc.client.module.Widget.*;

final class WidgetAdapter {
    private WidgetAdapter() {}

    static void bubbles(Minecraft client, HudReadout hud, WidgetCanvas canvas) {
        hud.tweaks.effects.draw(canvas, (id, range) -> {
            var other = client.level.getPlayerByUUID(id);
            var local = client.player;
            if (other == null || other == local || !other.isAlive() || other.isSpectator() || other.isInvisibleTo(local)
                    || local.distanceToSqr(other) > range * range || !local.hasLineOfSight(other)) return null;
            var point = client.gameRenderer.projectPointToScreen(new net.minecraft.world.phys.Vec3(other.getX(), other.getY() + other.getBbHeight() + .55, other.getZ()));
            return new com.wisc.client.ui.WorldEffects.Point(point.x, point.y, point.z);
        }, client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight(), com.wisc.client.ui.GameplayTweaks.now());
    }

    static void tick(Minecraft client, HudReadout hud, boolean moving) {
        var player = client.player;
        var world = client.level;
        var w = hud.widgets;
        hud.maxHealth(player.getMaxHealth());
        w.tick(System.nanoTime() / 1_000_000L, player.getYRot(), player.getXRot(), moving);
        var pos = player.blockPosition();
        if (w.enabled(BOSS_BAR) && WiscHudOverlay.bossOverlay(client) instanceof com.wisc.client.mixin.WiscBossAccess access) {
            var bars = access.wisc$bars();
            var first = bars.isEmpty() ? null : bars.values().iterator().next();
            w.events.boss(bars.size(), first == null ? "" : first.getName().getString(), first == null ? 0 : first.getProgress());
        }
        if (player.tickCount % 5 == 0) {
            if (w.enabled(DANGER_WARNER)) nearby(client, w, DANGER_WARNER, w.mode(DANGER_WARNER) == 0 ? 8 : 16);
            if (w.enabled(TEAM_DIRECTIONS)) nearby(client, w, TEAM_DIRECTIONS, 64);
        }
        w.events.jump(!WiscHudOverlay.screenOpen() && client.options.keyJump.isDown(), com.wisc.client.ui.GameplayTweaks.now());
        if (w.enabled(SCOREBOARD)) {
            var board = world.getScoreboard();
            var objective = board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
            var score = objective == null ? null : board.getPlayerScoreInfo(player, objective);
            w.events.scoreboard(objective == null ? null : objective.getDisplayName().getString(), score == null ? null : score.value());
        }
        if (w.enabled(LIGHT_LEVEL)) w.pair(LIGHT_LEVEL, world.getLightEngine().getLayerListener(LightLayer.BLOCK).getLightValue(pos),
                world.getLightEngine().getLayerListener(LightLayer.SKY).getLightValue(pos), " / ");
        if (w.enabled(HEIGHT_LIMIT)) w.put(HEIGHT_LIMIT, w.mode(HEIGHT_LIMIT) == 0
                ? (world.getMaxY() - pos.getY()) + " left" : world.getMinY() + " to " + world.getMaxY());
        if (w.enabled(PLAYER_COUNT)) {
            var network = client.getConnection();
            int count = network == null ? world.players().size() : network.getOnlinePlayers().size();
            w.put(PLAYER_COUNT, Math.max(0, count - w.mode(PLAYER_COUNT)));
        }
        if (w.enabled(SERVER_ADDRESS)) {
            var server = client.getCurrentServer();
            w.server(client.isLocalServer(), server == null ? null : server.name, server == null ? null : server.ip);
        }
        if (w.enabled(ENTITY_COUNT)) w.put(ENTITY_COUNT, w.mode(ENTITY_COUNT) == 0 ? world.getEntityCount() : world.players().size());
        if (w.enabled(WEATHER)) w.put(WEATHER, w.mode(WEATHER) == 1 ? (world.isRainingAt(pos) ? "Yes" : "No")
                : world.isThundering() ? "Thunder" : world.isRaining() ? "Rain" : "Clear");
        if (w.enabled(WORLD)) {
            String id = world.dimension().identifier().toString();
            w.put(WORLD, w.mode(WORLD) == 0 ? HudReadout.formatBiome(id) : id);
        }
        if (w.enabled(BLOCK_BREAK)) w.mining(client.gameMode != null && client.gameMode.isDestroying()
                ? client.gameMode.getDestroyStage() : -1);
        if (w.enabled(TARGET_BLOCK) || w.enabled(WAILA) || w.enabled(RANGE) || w.enabled(TNT_TIMER)) {
            var hit = client.hitResult;
            if (hit == null || hit.getType() == HitResult.Type.MISS) w.target(null, null, null, null, -1, -1);
            else if (hit instanceof BlockHitResult block) {
                var at = block.getBlockPos();
                w.target(w.enabled(WAILA) ? world.getBlockState(at).getBlock().getName().getString() : null,
                        at.getX() + ", " + at.getY() + ", " + at.getZ(), block.getDirection().toString(), null,
                        hit.getLocation().distanceTo(player.getEyePosition()), -1);
            } else if (hit instanceof EntityHitResult entity) {
                var target = entity.getEntity();
                w.target(null, null, null, w.enabled(WAILA) ? target.getName().getString() : null,
                        hit.getLocation().distanceTo(player.getEyePosition()), target instanceof PrimedTnt tnt ? tnt.getFuse() : -1);
            }
        }
        w.vitals(player.getFoodData().getSaturationLevel(), player.experienceLevel, player.experienceProgress,
                player.getAirSupply(), player.getMaxAirSupply(), player.getAttackStrengthScale(0));
        if (w.enabled(POTION)) w.effects(player.getActiveEffects().stream().map(effect -> new WidgetReadout.Effect(
                Component.translatable(effect.getDescriptionId()).getString(), effect.getAmplifier() + 1, effect.getDuration())).toList());
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        if (w.enabled(ARROW) || w.enabled(ITEM_COUNTER) || w.enabled(INVENTORY_TRACKER)) {
            var stacks = player.getInventory().getNonEquipmentItems();
            var match = w.mode(ITEM_COUNTER) == 0 ? main : off;
            int free = 0, normal = 0, special = 0, count = 0;
            for (int i = 0; i <= stacks.size(); i++) {
                var stack = i == stacks.size() ? off : stacks.get(i);
                if (stack.isEmpty()) {
                    if (i < stacks.size()) free++;
                    continue;
                }
                if (stack.getItem() == Items.ARROW) normal += stack.getCount();
                if (stack.getItem() == Items.TIPPED_ARROW || stack.getItem() == Items.SPECTRAL_ARROW) special += stack.getCount();
                if (stack.getItem() == match.getItem()) count += stack.getCount();
            }
            w.inventory(stacks.size(), free, normal, special, count);
        }
        hud.tweaks.beginGear();
        hud.tweaks.gear("Main hand", main.getMaxDamage(), main.getDamageValue());
        equipment(hud, OFF_HAND, off);
        equipment(hud, HELMET, player.getItemBySlot(EquipmentSlot.HEAD));
        equipment(hud, CHEST, player.getItemBySlot(EquipmentSlot.CHEST));
        equipment(hud, LEGS, player.getItemBySlot(EquipmentSlot.LEGS));
        equipment(hud, FEET, player.getItemBySlot(EquipmentSlot.FEET));
    }

    private static void nearby(Minecraft client, WidgetReadout w, Widget type, int range) {
        var p = client.player;
        var candidates = type == TEAM_DIRECTIONS ? client.level.players() : client.level.getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(range), e -> e instanceof net.minecraft.world.entity.monster.Enemy);
        double nearest = -1, dx = 0, dz = 0;
        for (var entity : candidates) {
            if (entity == p || entity.isSpectator() || !entity.isAlive() || entity.isInvisibleTo(p)) continue;
            if (type == TEAM_DIRECTIONS && (p.getTeam() == null || !p.isAlliedTo(entity))) continue;
            double d = p.distanceToSqr(entity);
            if (d > range * range || nearest >= 0 && d >= nearest || !p.hasLineOfSight(entity)) continue;
            nearest = d;
            dx = entity.getX() - p.getX();
            dz = entity.getZ() - p.getZ();
        }
        w.events.bearing(type, dx, dz, nearest, p.getYRot());
    }

    private static void equipment(HudReadout hud, Widget slot, ItemStack stack) {
        hud.tweaks.gear(slot.label, stack.getMaxDamage(), stack.getDamageValue());
        if (hud.widgets.enabled(slot)) hud.widgets.equipment(slot, stack.getHoverName().getString(), stack.getCount(),
                stack.getMaxDamage(), stack.getDamageValue());
    }
}
