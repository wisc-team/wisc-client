package com.wisc.client;

import com.wisc.client.module.Widget;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.WidgetReadout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.LightType;

import static com.wisc.client.module.Widget.*;

final class WidgetAdapter {
    private WidgetAdapter() {}

    static void bubbles(MinecraftClient client, HudReadout hud, WidgetCanvas canvas) {
        hud.tweaks.effects.draw(canvas, (id, range) -> {
            var other = client.world.getPlayerByUuid(id);
            var local = client.player;
            if (other == null || other == local || !other.isAlive() || other.isSpectator() || other.isInvisibleTo(local)
                    || local.squaredDistanceTo(other) > range * range || !local.canSee(other)) return null;
            var point = client.gameRenderer.project(new net.minecraft.util.math.Vec3d(other.getX(), other.getY() + other.getHeight() + .55, other.getZ()));
            return new com.wisc.client.ui.WorldEffects.Point(point.x, point.y, point.z);
        }, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight(), com.wisc.client.ui.GameplayTweaks.now());
    }

    static void tick(MinecraftClient client, HudReadout hud, boolean moving) {
        var player = client.player;
        var world = client.world;
        var w = hud.widgets;
        hud.maxHealth(player.getMaxHealth());
        w.tick(System.nanoTime() / 1_000_000L, player.getYaw(), player.getPitch(), moving);
        var pos = player.getBlockPos();
        if (w.enabled(BOSS_BAR) && client.inGameHud.getBossBarHud() instanceof com.wisc.client.mixin.WiscBossAccess access) {
            var bars = access.wisc$bars();
            var first = bars.isEmpty() ? null : bars.values().iterator().next();
            w.events.boss(bars.size(), first == null ? "" : first.getName().getString(), first == null ? 0 : first.getPercent());
        }
        if (player.age % 5 == 0) {
            if (w.enabled(DANGER_WARNER)) nearby(client, w, DANGER_WARNER, w.mode(DANGER_WARNER) == 0 ? 8 : 16);
            if (w.enabled(TEAM_DIRECTIONS)) nearby(client, w, TEAM_DIRECTIONS, 64);
        }
        w.events.jump(client.currentScreen == null && client.options.jumpKey.isPressed(), com.wisc.client.ui.GameplayTweaks.now());
        if (w.enabled(SCOREBOARD)) {
            var board = world.getScoreboard();
            var objective = board.getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
            var score = objective == null ? null : board.getScore(player, objective);
            w.events.scoreboard(objective == null ? null : objective.getDisplayName().getString(), score == null ? null : score.getScore());
        }
        if (w.enabled(LIGHT_LEVEL)) w.pair(LIGHT_LEVEL, world.getLightLevel(LightType.BLOCK, pos),
                world.getLightLevel(LightType.SKY, pos), " / ");
        if (w.enabled(HEIGHT_LIMIT)) w.put(HEIGHT_LIMIT, w.mode(HEIGHT_LIMIT) == 0
                ? (world.getTopYInclusive() - pos.getY()) + " left" : world.getBottomY() + " to " + world.getTopYInclusive());
        if (w.enabled(PLAYER_COUNT)) {
            var network = client.getNetworkHandler();
            int count = network == null ? world.getPlayers().size() : network.getPlayerList().size();
            w.put(PLAYER_COUNT, Math.max(0, count - w.mode(PLAYER_COUNT)));
        }
        if (w.enabled(SERVER_ADDRESS)) {
            var server = client.getCurrentServerEntry();
            w.server(client.isInSingleplayer(), server == null ? null : server.name, server == null ? null : server.address);
        }
        if (w.enabled(ENTITY_COUNT)) w.put(ENTITY_COUNT, w.mode(ENTITY_COUNT) == 0 ? world.getRegularEntityCount() : world.getPlayers().size());
        if (w.enabled(WEATHER)) w.put(WEATHER, w.mode(WEATHER) == 1 ? (world.hasRain(pos) ? "Yes" : "No")
                : world.isThundering() ? "Thunder" : world.isRaining() ? "Rain" : "Clear");
        if (w.enabled(WORLD)) {
            String id = world.getRegistryKey().getValue().toString();
            w.put(WORLD, w.mode(WORLD) == 0 ? HudReadout.formatBiome(id) : id);
        }
        if (w.enabled(BLOCK_BREAK)) w.mining(client.interactionManager != null && client.interactionManager.isBreakingBlock()
                ? client.interactionManager.getBlockBreakingProgress() : -1);
        if (w.enabled(TARGET_BLOCK) || w.enabled(WAILA) || w.enabled(RANGE) || w.enabled(TNT_TIMER)) {
            var hit = client.crosshairTarget;
            if (hit == null || hit.getType() == HitResult.Type.MISS) w.target(null, null, null, null, -1, -1);
            else if (hit instanceof BlockHitResult block) {
                var at = block.getBlockPos();
                w.target(w.enabled(WAILA) ? world.getBlockState(at).getBlock().getName().getString() : null,
                        at.getX() + ", " + at.getY() + ", " + at.getZ(), block.getSide().toString(), null,
                        hit.getPos().distanceTo(player.getEyePos()), -1);
            } else if (hit instanceof EntityHitResult entity) {
                var target = entity.getEntity();
                w.target(null, null, null, w.enabled(WAILA) ? target.getName().getString() : null,
                        hit.getPos().distanceTo(player.getEyePos()), target instanceof TntEntity tnt ? tnt.getFuse() : -1);
            }
        }
        w.vitals(player.getHungerManager().getSaturationLevel(), player.experienceLevel, player.experienceProgress,
                player.getAir(), player.getMaxAir(), player.getAttackCooldownProgress(0));
        if (w.enabled(POTION)) w.effects(player.getStatusEffects().stream().map(effect -> new WidgetReadout.Effect(
                Text.translatable(effect.getTranslationKey()).getString(), effect.getAmplifier() + 1, effect.getDuration())).toList());
        var main = player.getMainHandStack();
        var off = player.getOffHandStack();
        if (w.enabled(ARROW) || w.enabled(ITEM_COUNTER) || w.enabled(INVENTORY_TRACKER)) {
            var stacks = player.getInventory().getMainStacks();
            var match = w.mode(ITEM_COUNTER) == 0 ? main : off;
            int free = 0, normal = 0, special = 0, count = 0;
            for (int i = 0; i <= stacks.size(); i++) {
                var stack = i == stacks.size() ? off : stacks.get(i);
                if (stack.isEmpty()) {
                    if (i < stacks.size()) free++;
                    continue;
                }
                if (stack.isOf(Items.ARROW)) normal += stack.getCount();
                if (stack.isOf(Items.TIPPED_ARROW) || stack.isOf(Items.SPECTRAL_ARROW)) special += stack.getCount();
                if (stack.getItem() == match.getItem()) count += stack.getCount();
            }
            w.inventory(stacks.size(), free, normal, special, count);
        }
        hud.tweaks.beginGear();
        hud.tweaks.gear("Main hand", main.getMaxDamage(), main.getDamage());
        equipment(hud, OFF_HAND, off);
        equipment(hud, HELMET, player.getEquippedStack(EquipmentSlot.HEAD));
        equipment(hud, CHEST, player.getEquippedStack(EquipmentSlot.CHEST));
        equipment(hud, LEGS, player.getEquippedStack(EquipmentSlot.LEGS));
        equipment(hud, FEET, player.getEquippedStack(EquipmentSlot.FEET));
    }

    private static void nearby(MinecraftClient client, WidgetReadout w, Widget type, int range) {
        var p = client.player;
        var candidates = type == TEAM_DIRECTIONS ? client.world.getPlayers() : client.world.getEntitiesByClass(
                net.minecraft.entity.LivingEntity.class, p.getBoundingBox().expand(range), e -> e instanceof net.minecraft.entity.mob.Monster);
        double nearest = -1, dx = 0, dz = 0;
        for (var entity : candidates) {
            if (entity == p || entity.isSpectator() || !entity.isAlive() || entity.isInvisibleTo(p)) continue;
            if (type == TEAM_DIRECTIONS && (p.getScoreboardTeam() == null || !p.isTeammate(entity))) continue;
            double d = p.squaredDistanceTo(entity);
            if (d > range * range || nearest >= 0 && d >= nearest || !p.canSee(entity)) continue;
            nearest = d;
            dx = entity.getX() - p.getX();
            dz = entity.getZ() - p.getZ();
        }
        w.events.bearing(type, dx, dz, nearest, p.getYaw());
    }

    private static void equipment(HudReadout hud, Widget slot, ItemStack stack) {
        hud.tweaks.gear(slot.label, stack.getMaxDamage(), stack.getDamage());
        if (hud.widgets.enabled(slot)) hud.widgets.equipment(slot, stack.getName().getString(), stack.getCount(),
                stack.getMaxDamage(), stack.getDamage());
    }
}
