package com.wisc.client.module;

import java.util.List;
import java.util.Locale;

/** Each widget declares its data choice and the matching editor samples together. */
public enum Widget {
    CPS("CPS", "Mouse clicks per second", 17, "Buttons", "CPS", "Both", "7 | 3", "Left", "7", "Right", "3"),
    ROTATION("Rotation", "Camera yaw and pitch", 6, "Angles", "Rotation", "Both", "-45 / 12", "Yaw", "-45", "Pitch", "12"),
    LIGHT_LEVEL("Light level", "Block and sky light at your feet", 4, "Source", "Light", "Both", "9 / 15", "Block", "9", "Sky", "15"),
    TARGET_BLOCK("Target block", "Targeted block under the crosshair", 24, "Show", "Block", "Position", "120, 63, -240", "Face", "Up"),
    WAILA("Waila", "Name of the block or entity in view", 12, "Target", "Looking at", "Both", "Oak Log", "Blocks", "Oak Log", "Entities", "Cow"),
    RANGE("Reach", "Distance to the crosshair hit point", 2, "Precision", "Range", "Tenths", "3.4 m", "Hundredths", "3.42 m"),
    BLOCK_BREAK("Block break", "Mining progress by crack stage", 19, "Show", "Mining", "Percent", "70%", "Stage", "7 / 10"),
    HEIGHT_LIMIT("Height limit", "World build ceiling and remaining height", 18, "Show", "Height", "Remaining", "255 left", "Limits", "-64 to 319"),
    PLAYER_COUNT("Player count", "Online players from the player list", 27, "Show", "Players", "Everyone", "12", "Others", "11"),
    SERVER_ADDRESS("Server info", "Server name or address, hidden by default", 10, "Privacy", "Server", "Hidden", "Multiplayer", "Name", "Example", "Address", "example.org"),
    ENTITY_COUNT("Entities", "Loaded entities or nearby players", 27, "Count", "Loaded", "Entities", "103", "Players", "4"),
    WEATHER("Weather", "Current Minecraft weather", 4, "Show", "Weather", "Sky", "Rain", "Wet here", "Yes"),
    WORLD("Dimension", "Current dimension identifier", 7, "Show", "World", "Name", "Overworld", "ID", "minecraft:overworld"),
    LOCAL_CLOCK("Local clock", "Real time on this computer", 8, "Clock", "Clock", "24 hour", "16:35", "12 hour", "4:35 PM", "Seconds", "16:35:12"),
    DATE("Date", "Local calendar date", 16, "Order", "Date", "YMD", "2026-12-19", "DMY", "19/12/2026", "MDY", "12/19/2026"),
    PLAYTIME("Playtime", "Time since joining this game", 8, "Units", "Session", "Clock", "1:14:09", "Minutes", "74 min"),
    AFK_TIMER("AFK timer", "Time since movement, looking around or a click", 8, "Show", "Idle", "Always", "0:01:12", "After 1m", "0:01:12"),
    STOPWATCH("Stopwatch", "Start, pause and reset with a bound key", 8, "Precision", "Timer", "Seconds", "0:02:15", "Tenths", "0:02:15.4"),
    SATURATION("Saturation", "Food saturation points", 15, "Units", "Saturation", "Points", "8.5", "Percent", "43%"),
    POTION("Potions", "Active status effects and time left", 1, "Show", "Effects", "Soonest", "Speed 2 1:20", "Count", "3", "First three", "Speed 2, Haste 1, Luck 1"),
    EXPERIENCE("Experience", "XP level and next level progress", 11, "Show", "XP", "Both", "18 (65%)", "Level", "18", "Progress", "65%"),
    AIR("Oxygen", "Remaining underwater air supply", 1, "Units", "Air", "Percent", "60%", "Ticks", "180 / 300"),
    ATTACK_INDICATOR("Attack charge", "Melee attack cooldown", 18, "Show", "Attack", "Percent", "86%", "State", "Charging"),
    ARROW("Arrows", "Arrows in inventory and offhand", 18, "Type", "Arrows", "All", "48", "Normal", "40", "Special", "8"),
    ITEM_COUNTER("Item counter", "Count stacks matching the held item type", 24, "Match", "Items", "Main hand", "128", "Offhand", "24"),
    INVENTORY_TRACKER("Inventory", "Main inventory and hotbar capacity", 27, "Slots", "Slots", "Free", "14 free", "Used", "22 / 36"),
    OFF_HAND("Offhand", "Secondary hand item and wear", 14, "Show", "Offhand", "Stack", "Shield", "Wear", "82%"),
    HELMET("Helmet", "Head slot equipment durability", 14, "Show", "Helmet", "Percent", "82%", "Uses", "298 / 363", "Name", "Diamond Helmet"),
    CHEST("Chestplate", "Chest slot equipment durability", 14, "Show", "Chest", "Percent", "82%", "Uses", "434 / 528", "Name", "Diamond Chestplate"),
    LEGS("Leggings", "Leg slot equipment durability", 14, "Show", "Legs", "Percent", "82%", "Uses", "407 / 495", "Name", "Diamond Leggings"),
    FEET("Boots", "Feet slot equipment durability", 14, "Show", "Boots", "Percent", "82%", "Uses", "353 / 429", "Name", "Diamond Boots"),
    SYSTEM_CPU("CPU usage", "System processor load", 26, "Scope", "CPU", "System", "38%", "Java", "17%"),
    SYSTEM_MEMORY("System RAM", "Physical memory in use", 26, "Units", "RAM", "Percent", "42%", "GiB", "6.7 / 16.0 GiB"),
    TNT_TIMER("TNT timer", "Fuse of the primed TNT in view", 24, "Units", "TNT", "Seconds", "2.4 s", "Ticks", "48 ticks"),
    COMBO("Combo", "Successive hits against one player", 18, "Timeout", "Combo", "2 sec", "4", "4 sec", "6"),
    PVP_STATS("PvP stats", "Player hits dealt and received this session", 14, "Hits", "PvP", "Both", "8 / 3", "Dealt", "8", "Taken", "3"),
    TOTEM_POPS("Totem pops", "Your death protection activations", 13, "Show", "Pops", "Session", "3", "Recent", "1"),
    DAMAGE_DIRECTION("Hit direction", "Bearing of the last damage source", 6, "Bearing", "Hit from", "Relative", "Left", "Compass", "West"),
    JUMP_RESET("Jump timing", "Time from taking damage to pressing jump", 11, "Units", "Jump", "Milliseconds", "110 ms", "Ticks", "2 ticks"),
    TPS("Server TPS", "Estimated tick rate from world time updates", 1, "Sample", "Est. TPS", "Smoothed", "19.8", "Latest", "20.0"),
    ACTION_BAR("Action bar", "Last server action bar message", 0, "Keep", "Action", "3 sec", "Checkpoint", "10 sec", "Checkpoint"),
    TITLE("Title", "Last server title", 0, "Keep", "Title", "3 sec", "Round one", "10 sec", "Round one"),
    SCOREBOARD("Scoreboard", "Sidebar objective and personal score", 27, "Show", "Sidebar", "Both", "Coins 42", "Objective", "Coins", "Score", "42"),
    FDIRECTION("F-direction", "Debug facing axis and quadrant number", 6, "Show", "Facing", "Axis", "-Z", "Number", "2"),
    BOSS_BAR("Boss bar", "First active boss health bar or bar count", 13, "Show", "Boss", "Both", "Wither 72%", "Health", "72%", "Count", "1"),
    TEAM_DIRECTIONS("Team bearing", "Closest visible scoreboard teammate", 6, "Show", "Team", "Bearing", "Right 12 m", "Distance", "12 m"),
    DANGER_WARNER("Danger alert", "Nearest visible hostile mob", 11, "Range", "Hostile", "8 m", "Left 6 m", "16 m", "Front 13 m"),
    FPS_LIMIT("FPS limit", "Window focus and effective frame cap", 1, "Show", "Limit", "Both", "Background 15", "State", "Background", "Cap", "15"),
    PAPER_DOLL("Player model", "Paper doll of your equipped character", 14, "Size", "Model", "Small", "Small", "Medium", "Medium", "Large", "Large"),
    CPU_TEMPERATURE("CPU temp", "Processor temperature when available", 26, "Units", "CPU temp", "Celsius", "52 C", "Fahrenheit", "126 F"),
    BATTERY("Battery", "Battery charge and power source", 11, "Show", "Battery", "Both", "74% charging", "Percent", "74%", "Power", "Charging");

    public final String id, option, label;
    public final List<String> choices;
    private final List<String> examples;
    private final String title, description;
    private final int icon;

    Widget(String title, String description, int icon, String option, String label, String... pairs) {
        this.id = name().toLowerCase(Locale.ROOT);
        this.title = title;
        this.description = description;
        this.icon = icon;
        this.option = option;
        this.label = label;
        var names = new java.util.ArrayList<String>();
        var samples = new java.util.ArrayList<String>();
        for (int i = 0; i < pairs.length; i += 2) {
            names.add(pairs[i]);
            samples.add(pairs[i + 1]);
        }
        choices = List.copyOf(names);
        examples = List.copyOf(samples);
    }

    ClientModule module() { return new ClientModule(id, title, description, ClientModule.Category.HUD, icon, false); }
    public String sample(int index) { return label + ": " + examples.get(index); }
    private static final java.util.Map<String, Widget> BY_ID = new java.util.HashMap<>();
    static { for (Widget widget : values()) BY_ID.put(widget.id, widget); }
    public static Widget find(String id) { return BY_ID.get(id); }
}
