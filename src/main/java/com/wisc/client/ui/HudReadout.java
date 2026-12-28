package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;


/** Native shadowed Minecraft text. Only rebuild strings when their values change. */
public final class HudReadout {
    @FunctionalInterface
    public interface Text {
        void draw(String label, int y, int color);
    }

    @FunctionalInterface
    public interface PositionedText {
        void draw(String label, int x, int y, int color);
    }

    private static final String[] CARDINALS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final GlassCanvas.Theme theme;
    public final WidgetReadout widgets;
    public final GameplayTweaks tweaks;

    private int previousKeys = -1;
    private String keys = "Keys: - - - -";
    private int lastMax = -1, lastDamage = -1;
    private String durability = "Durability: -";
    private String motion = "Standing";

    /** The five bits represent the bound forward, left, back, right and jump actions. */
    public void updateMovement(int mask, boolean sprinting, boolean sneaking, int maxDamage, int damage) {
        if (previousKeys != mask) {
            previousKeys = mask;
            keys = "Keys: " + ((mask & 1) != 0 ? "W " : "- ") + ((mask & 2) != 0 ? "A " : "- ")
                    + ((mask & 4) != 0 ? "S " : "- ") + ((mask & 8) != 0 ? "D" : "-")
                    + ((mask & 16) != 0 ? " Jump" : "");
        }
        motion = sneaking ? "Sneaking" : sprinting ? "Sprinting" : (mask & 15) == 0 ? "Standing" : "Walking";
        if (lastMax != maxDamage || lastDamage != damage) {
            lastMax = maxDamage;
            lastDamage = damage;
            durability = maxDamage > 0 ? "Durability: " + Math.max(0, maxDamage - damage) + " / " + maxDamage
                    : "Durability: -";
        }
    }

    public void updateEquipment(String itemName, int itemCount,
                                int helmetMax, int helmetDamage,
                                int chestMax, int chestDamage,
                                int legsMax, int legsDamage,
                                int bootsMax, int bootsDamage) {
        String cleanName = itemName == null ? "" : itemName.trim();
        if (cleanName.isEmpty()) cleanName = "Empty";
        if (!cleanName.equals(previousItemName) || itemCount != previousItemCount) {
            previousItemName = cleanName;
            previousItemCount = itemCount;
            heldItem = "Held: " + cleanName + (itemCount > 1 ? " x" + itemCount : "");
        }
        boolean armorChanged = previousArmor[0] != helmetMax || previousArmor[1] != helmetDamage
                || previousArmor[2] != chestMax || previousArmor[3] != chestDamage
                || previousArmor[4] != legsMax || previousArmor[5] != legsDamage
                || previousArmor[6] != bootsMax || previousArmor[7] != bootsDamage;
        if (armorChanged) {
            previousArmor[0] = helmetMax;
            previousArmor[1] = helmetDamage;
            previousArmor[2] = chestMax;
            previousArmor[3] = chestDamage;
            previousArmor[4] = legsMax;
            previousArmor[5] = legsDamage;
            previousArmor[6] = bootsMax;
            previousArmor[7] = bootsDamage;
            armorWear = "Armor B/L/C/H: " + remaining(bootsMax, bootsDamage) + "/"
                    + remaining(legsMax, legsDamage) + "/" + remaining(chestMax, chestDamage) + "/"
                    + remaining(helmetMax, helmetDamage);
        }
    }

    private static String remaining(int maximum, int damage) {
        if (maximum <= 0) return "-";
        int used = Math.max(0, Math.min(maximum, damage));
        return Long.toString((long) (maximum - used) * 100L / maximum);
    }

    private String fps;
    private String coords;
    private String direction;
    private String biome;
    private String clock;
    private String speed;
    private String ping;
    private String dayCounter;
    private String heldItem = "Held: Empty";
    private String armorWear = "Armor B/L/C/H: -/-/-/-";
    private String memory;
    private float memoryFraction;
    private float maxHealth = 20;
    public void maxHealth(float value) { maxHealth = Math.max(1, value); }
    private long memoryUpdatedAt;
    private String previousItemName;
    private int previousItemCount = Integer.MIN_VALUE;
    private final int[] previousArmor = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

    private final String[] vitalLabels = new String[3];
    private final int[] vitals = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

    private String vital(int index, String name, int value) {
        if (vitals[index] != value || vitalLabels[index] == null) {
            vitals[index] = value;
            vitalLabels[index] = value < 0 ? name + "Unknown" : name + value;
        }
        return vitalLabels[index];
    }

    private int frames = Integer.MIN_VALUE;
    private int x = Integer.MIN_VALUE;
    private int y = Integer.MIN_VALUE;
    private int z = Integer.MIN_VALUE;
    private int dirIndex = -1;
    private String rawBiome;
    private int clockMinute = -1;
    private int speedTenths = -1;
    private int pingMs = Integer.MIN_VALUE;
    private long dayCounterValue = Long.MIN_VALUE;

    public HudReadout(ModuleRegistry modules, WiscConfig config) {
        this.modules = modules;
        this.config = config;
        theme = new GlassCanvas.Theme(config);
        widgets = new WidgetReadout(modules, config);
        tweaks = new GameplayTweaks(modules, config, widgets);
    }

    public void render(Text text, int rate, int bx, int by, int bz) {
        render(text, rate, bx, by, bz, 0.0F, "", 0L, 0.0, -1);
    }

    public void render(Text text, int rate, int bx, int by, int bz,
                       float yaw, String biomeId, long timeOfDay, double blocksPerSec, int latencyMs) {
        render((label, x, y, color) -> text.draw(label, y, color), rate, bx, by, bz, yaw,
                biomeId, timeOfDay, blocksPerSec, latencyMs, -1, -1, -1, 320, 240, -1L);
    }

    public void render(PositionedText text, int rate, int bx, int by, int bz,
                       float yaw, String biomeId, long timeOfDay, double blocksPerSec, int latencyMs,
                       int health, int armor, int food, int screenWidth, int screenHeight, long worldTime) {
        render(new HudLayout.Painter() {
            public int hudWidth(String label) { return label.length() * 6; }
            public void hudFill(int x, int y, int w, int h, int color) {}
            public void hudLabel(String label, int x, int y, int color, boolean shadow) { text.draw(label, x, y, color); }
        }, rate, bx, by, bz, yaw, biomeId, timeOfDay, blocksPerSec, latencyMs,
                health, armor, food, screenWidth, screenHeight, worldTime);
    }

    public void render(HudLayout.Painter painter, int rate, int bx, int by, int bz,
                       float yaw, String biomeId, long timeOfDay, double blocksPerSec, int latencyMs,
                       int health, int armor, int food, int screenWidth, int screenHeight, long worldTime) {
        tweaks.draw(painter, screenWidth, screenHeight, health, theme.accent());
        if (!modules.isEnabled("hud")) return;
        if (modules.isEnabled("fps_display")) {
            if (fps == null || frames != rate) {
                frames = rate;
                fps = frames + " FPS";
            }
        }

        if (modules.isEnabled("coordinates")) {
            if (coords == null || x != bx || y != by || z != bz) {
                x = bx;
                y = by;
                z = bz;
                coords = "XYZ: " + x + ", " + y + ", " + z;
            }
        }

        if (modules.isEnabled("direction")) {
            int nextDir = Math.floorMod(Math.round(yaw / 45.0F), 8);
            if (direction == null || dirIndex != nextDir) {
                dirIndex = nextDir;
                direction = "Facing: " + CARDINALS[dirIndex];
            }
        }

        if (modules.isEnabled("biome")) {
            String safeBiome = biomeId == null ? "" : biomeId;
            if (biome == null || !safeBiome.equals(rawBiome)) {
                rawBiome = safeBiome;
                biome = "Biome: " + formatBiome(rawBiome);
            }
        }

        if (modules.isEnabled("clock")) {
            long dayTicks = Math.floorMod(timeOfDay, 24000L);
            int totalMinutes = (int) (((dayTicks + 6000L) % 24000L) * 1440L / 24000L);
            if (clock == null || clockMinute != totalMinutes) {
                clockMinute = totalMinutes;
                int hh = clockMinute / 60;
                int mm = clockMinute % 60;
                clock = "Time: " + (hh < 10 ? "0" : "") + hh + ":" + (mm < 10 ? "0" : "") + mm;
            }
        }

        if (modules.isEnabled("speed")) {
            int tenths = Math.max(0, (int) Math.round(blocksPerSec * 10.0));
            if (speed == null || speedTenths != tenths) {
                speedTenths = tenths;
                speed = "Speed: " + (speedTenths / 10) + "." + (speedTenths % 10) + " m/s";
            }
        }

        if (modules.isEnabled("ping")) {
            if (ping == null || pingMs != latencyMs) {
                pingMs = latencyMs;
                ping = pingMs < 0 ? "Ping: Local" : "Ping: " + pingMs + " ms";
            }
        }

        if (modules.isEnabled("day_counter")) {
            long day = worldTime < 0 ? -1 : worldTime / 24000L + 1L;
            if (dayCounter == null || dayCounterValue != day) {
                dayCounterValue = day;
                dayCounter = day < 0 ? "Day: Unknown" : "Day: " + day;
            }
        }

        if (modules.isEnabled("memory")) {
            long now = System.nanoTime();
            if (memory == null || now - memoryUpdatedAt >= 1_000_000_000L) {
                Runtime runtime = Runtime.getRuntime();
                long maximum = runtime.maxMemory();
                long used = runtime.totalMemory() - runtime.freeMemory();
                memoryFraction = (float) used / maximum;
                memory = "Memory: " + gib(used) + " / " + gib(maximum) + " GiB";
                memoryUpdatedAt = now;
            }
        }

        var rows = HudLayout.arrange(painter, modules, config, theme, screenWidth, screenHeight,
                id -> switch (id) {
                case "hud" -> "Wisc Client";
                case "paper_doll" -> "Player";
                case "fps_display" -> fps;
                case "coordinates" -> coords;
                case "direction" -> direction;
                case "biome" -> biome;
                case "clock" -> clock;
                case "speed" -> speed;
                case "ping" -> ping;
                case "health" -> vital(0, "Health: ", health);
                case "armor" -> vital(1, "Armor: ", armor);
                case "food" -> vital(2, "Food: ", food);
                case "day_counter" -> dayCounter;
                case "held_item" -> heldItem;
                case "armor_wear" -> armorWear;
                case "memory" -> memory;
                case "keystrokes" -> keys;
                case "sprint_status" -> motion;
                case "durability" -> durability;
                default -> widgets.label(id);
                }, null, null);
        for (var row : rows) {
            float level = switch (row.id()) {
                case "health" -> health / maxHealth;
                case "armor" -> armor / 20F;
                case "food" -> food / 20F;
                case "memory" -> memoryFraction;
                case "durability" -> lastMax > 0 ? (lastMax - lastDamage) / (float) lastMax : -1;
                default -> row.meter() ? widgets.fraction(row.id()) : -1;
            };
            row.draw(painter, level, Math.max(0, previousKeys));
        }
    }

    static String gib(long bytes) {
        long tenths = Math.max(0, bytes) / 107_374_182L;
        return (tenths / 10) + "." + (tenths % 10);
    }

    public static String formatBiome(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "Unknown";
        }
        int colon = raw.indexOf(':');
        String path = colon >= 0 ? raw.substring(colon + 1) : raw;
        if (path.isEmpty()) {
            return "Unknown";
        }
        StringBuilder out = new StringBuilder(path.length());
        boolean capNext = true;
        for (int i = 0; i < path.length(); i++) {
            char ch = path.charAt(i);
            if (ch == '_' || ch == '/' || ch == '-') {
                out.append(' ');
                capNext = true;
            } else if (capNext) {
                out.append(Character.toUpperCase(ch));
                capNext = false;
            } else {
                out.append(Character.toLowerCase(ch));
            }
        }
        return out.toString().trim();
    }
}
