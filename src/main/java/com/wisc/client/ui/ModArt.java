package com.wisc.client.ui;

import java.util.HashMap;
import java.util.Map;

/** Source order for tools/draw_mods.py. Separate from sorting, filters and enabled state. */
public final class ModArt {
    public static final String TEXTURE = "textures/ui/modules.png";
    private static final String TILES = """
            hud fps_display coordinates direction biome clock speed ping health armor
            food day_counter keystrokes sprint_status durability held_item armor_wear memory cps rotation
            light_level target_block waila range block_break height_limit player_count server_address entity_count weather
            world local_clock date playtime afk_timer stopwatch saturation potion experience air
            attack_indicator arrow item_counter inventory_tracker off_hand helmet chest legs feet system_cpu
            system_memory tnt_timer combo pvp_stats totem_pops damage_direction jump_reset tps action_bar title
            scoreboard fdirection boss_bar team_directions danger_warner fps_limit paper_doll cpu_temperature battery zoom
            fullbright toggle_sprint low_health gear_warning dynamic_fps steady_view fov_changer crosshair hit_markers item_search
            slot_alerts clear_view particles chat_time mentions chat_bubbles motion_blur
            """;
    private static final Map<String, Integer> INDEX = new HashMap<>();
    static {
        for (String id : TILES.strip().split("\\s+")) INDEX.put(id, INDEX.size());
    }
    private ModArt() {}
    public static int tile(String id) { return INDEX.getOrDefault(id, -1); }

    /** Read the active Minecraft GUI sprite atlas instead of bundling game textures. */
    public static String vanillaSprite(String id) {
        return switch (id) {
            case "health" -> "hud/heart/full";
            case "armor" -> "hud/armor_full";
            case "food" -> "hud/food_full";
            case "air" -> "hud/air";
            default -> null;
        };
    }

    public static String symbol(String id) {
        return switch (id) {
            case "health", "food", "saturation" -> "♥";
            case "armor", "armor_wear", "helmet", "chest", "legs", "feet" -> "♦";
            case "light_level", "clock", "day_counter", "weather" -> "☀";
            case "coordinates", "direction", "fdirection", "rotation", "target_block" -> "◎";
            case "speed", "sprint_status", "fps_display", "battery" -> "⚡";
            case "combo", "attack_indicator", "pvp_stats" -> "⚔";
            case "arrow", "team_directions", "damage_direction" -> "➜";
            case "ping", "tps", "server_address" -> "▥";
            default -> "★";
        };
    }
}
