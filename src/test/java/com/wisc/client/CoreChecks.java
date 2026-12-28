package com.wisc.client;

import com.wisc.client.bridge.LauncherBridgeChecks;
import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.module.ClientModule;
import com.wisc.client.module.Widget;
import com.wisc.client.ui.WidgetReadout;
import com.wisc.client.ui.GameplayTweaks;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.HudLayout;
import com.wisc.client.ui.HudLayoutEditor;
import com.wisc.client.ui.WiscUiMath;
import com.wisc.client.util.MiniJson;
import com.wisc.client.zoom.ZoomControllerChecks;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Dependency-free regression checks for the Minecraft-free client core. */
public final class CoreChecks {
    private static int checks;

    private CoreChecks() {
    }

    public static void main(String[] args) throws Exception {
        testMiniJson();
        testConfigPersistenceAndFallback();
        testModuleRegistry();
        testUiMath();
        testMenuAndHud();
        testScaledMenu();
        testEditorGesturesAndEffects();
        testWidgets();
        testWidgetStyles();
        checks += ZoomControllerChecks.run();
        checks += LauncherBridgeChecks.run();
        System.out.println("Core checks passed (" + checks + " assertions).");
    }

    private static void testMiniJson() {
        String source = "{\"message\":\"hello \\\"world\\\"\",\"enabled\":true,\"items\":[1,null,2.5]}";
        Map<String, Object> parsed = MiniJson.parseObject(source);
        check("hello \"world\"".equals(parsed.get("message")), "JSON string escapes round-trip");
        check(Boolean.TRUE.equals(parsed.get("enabled")), "JSON booleans parse");
        check(((List<?>) parsed.get("items")).size() == 3, "JSON arrays parse");
        check(MiniJson.parseObject(MiniJson.stringify(parsed)).equals(parsed), "JSON objects serialize and parse");
        expectThrows(IllegalArgumentException.class, () -> MiniJson.parse("{} trailing"));
        expectThrows(IllegalArgumentException.class, () -> MiniJson.parseObject("[]"));
        String deeplyNested = "[".repeat(200) + "null" + "]".repeat(200);
        expectThrows(IllegalArgumentException.class, () -> MiniJson.parse(deeplyNested));
        expectThrows(IllegalArgumentException.class, () -> MiniJson.parse("1e9999"));
        for (String malformedNumber : List.of("02", "-01", "2.", ".2", "1e", "1e+")) {
            expectThrows(IllegalArgumentException.class, () -> MiniJson.parse(malformedNumber));
        }
        expectThrows(IllegalArgumentException.class, () -> MiniJson.parse("\"bad\nstring\""));
    }

    private static void testConfigPersistenceAndFallback() throws IOException {
        Path directory = Files.createTempDirectory("wisc-client-config-check-");
        try {
            Path configPath = directory.resolve("wisc-client.json");
            WiscConfig defaults = WiscConfig.load(configPath);
            check(defaults.isEnabled(), "missing config uses enabled defaults");
            check(defaults.isModuleEnabled("hud"), "missing config enables HUD by default");

            defaults.setEnabled(false);
            defaults.setModuleEnabled("coordinates", false);
            defaults.setHudPosition(0.42, 0.67);
            defaults.setModuleEnabled("unknown", true);
            defaults.save(configPath);
            WiscConfig loaded = WiscConfig.load(configPath);
            check(!loaded.isEnabled(), "enabled state persists");
            check(!loaded.isModuleEnabled("coordinates"), "module state persists");
            check(loaded.getHudX() == 0.42 && loaded.getHudY() == 0.67,
                    "HUD placement persists across reloads");
            loaded.setHudPosition(4.0, -2.0);
            check(loaded.getHudX() == 1.0 && loaded.getHudY() == 0.0,
                    "HUD placement is clamped to the screen bounds");
            check(!loaded.getModules().containsKey("unknown"), "unknown modules are ignored");

            Files.writeString(configPath, """
                    {"schema":1,"enabled":true,"account":{"username":"OldPlayer","type":"offline","uuid":"local","futureAccountField":"keep"},
                     "modules":{"hud":false,"future_module":true},"bridge":{"port":43210,"tokenFile":"token","futureBridgeField":7},
                     "futureRootField":{"preserve":true}}
                    """, StandardCharsets.UTF_8);
            WiscConfig migrated = WiscConfig.load(configPath);
            check(migrated.isEnabled(), "schema one configuration loads");
            check("OldPlayer".equals(migrated.getUsername()), "schema one account data loads");
            check(!migrated.isModuleEnabled("hud"), "schema one module state loads");
            migrated.setModuleEnabled("coordinates", false);
            migrated.save(configPath);
            Map<String, Object> migratedDocument = MiniJson.parseObject(
                    Files.readString(configPath, StandardCharsets.UTF_8));
            check(((Number) migratedDocument.get("schema")).intValue() == WiscConfig.SCHEMA_VERSION,
                    "schema one upgrades on save");
            check(Boolean.TRUE.equals(migratedDocument.get("futureRootField") instanceof Map<?, ?> future
                    ? future.get("preserve") : null), "unknown root fields survive save");
            check(Boolean.TRUE.equals(((Map<?, ?>) migratedDocument.get("modules")).get("future_module")),
                    "unknown module settings survive save");
            check("keep".equals(((Map<?, ?>) migratedDocument.get("account")).get("futureAccountField")),
                    "unknown account fields survive save");
            check(((Number) ((Map<?, ?>) migratedDocument.get("bridge")).get("futureBridgeField")).intValue() == 7,
                    "unknown bridge fields survive save");

            Files.writeString(configPath, "{\"schema\":2,\"bridge\":{\"port\":1234.5}}", StandardCharsets.UTF_8);
            WiscConfig fractionalPort = WiscConfig.load(configPath);
            check(fractionalPort.getBridgePort() == 0, "fractional bridge ports are rejected");

            Files.writeString(configPath, """
                    {"schema":2,"theme":{"contractVersion":1,"name":"Amethyst",
                     "colors":{"surface":"#0B0D0A","accent":"#7F4DB8","invalid":"red"},
                     "appearance":{"glassOpacity":1.7,"cornerScale":0.72,"borderWidth":-2,"reduceMotion":true}}}
                    """, StandardCharsets.UTF_8);
            WiscConfig themed = WiscConfig.load(configPath);
            check("Amethyst".equals(themed.getThemeName()), "launcher theme name is available to the client UI");
            check("#7F4DB8".equals(themed.getThemeColor("accent", "#46BA34")),
                    "validated launcher accent is available to the client UI");
            check("#46BA34".equals(themed.getThemeColor("invalid", "#46BA34")),
                    "invalid launcher colors use the supplied fallback");
            check(themed.getThemeColorArgb("accent", 0) == 0xFF7F4DB8,
                    "launcher theme color converts to Minecraft ARGB");
            check(themed.getGlassOpacity() == 1.0, "theme opacity is clamped to a safe range");
            check(themed.getThemeSurfaceArgb(0) == 0xFF0B0D0A,
                    "launcher surface uses configured glass opacity");
            check(themed.getCornerScale() == 0.72, "theme corner scale is available to the client UI");
            check(themed.getBorderWidth() == 0.0, "theme border width is clamped to a safe range");
            check(themed.isReduceMotionEnabled(), "reduced motion preference reaches the client UI");

            String newerConfig = "{\"schema\":99,\"enabled\":false}";
            Files.writeString(configPath, newerConfig, StandardCharsets.UTF_8);
            WiscConfig newer = WiscConfig.load(configPath);
            expectThrows(IOException.class, () -> newer.save(configPath));
            check(newerConfig.equals(Files.readString(configPath, StandardCharsets.UTF_8)),
                    "newer schema files are preserved on disk");

            for (String invalidSchema : List.of("2147483648", "2.5", "0", "null", "\"future\"")) {
                String invalidSchemaConfig = "{\"schema\":" + invalidSchema + ",\"enabled\":false}";
                Files.writeString(configPath, invalidSchemaConfig, StandardCharsets.UTF_8);
                WiscConfig invalid = WiscConfig.load(configPath);
                expectThrows(IOException.class, () -> invalid.save(configPath));
                check(invalidSchemaConfig.equals(Files.readString(configPath, StandardCharsets.UTF_8)),
                        "invalid schema values are preserved: " + invalidSchema);
            }

            String malformedNumberConfig = "{\"schema\":02,\"enabled\":false}";
            Files.writeString(configPath, malformedNumberConfig, StandardCharsets.UTF_8);
            WiscConfig malformedNumber = WiscConfig.load(configPath);
            check(malformedNumber.isEnabled(), "malformed JSON number falls back to defaults");
            try (var files = Files.list(directory)) {
                check(files.anyMatch(path -> path.getFileName().toString().contains(".corrupt-")),
                        "malformed JSON number is retained in a recovery copy");
            }

            Files.writeString(configPath, "{broken", StandardCharsets.UTF_8);
            WiscConfig fallback = WiscConfig.load(configPath);
            check(fallback.isEnabled(), "corrupt config falls back to safe defaults");
            check(fallback.isModuleEnabled("hud"), "corrupt config preserves default modules");
            try (var files = Files.list(directory)) {
                check(files.anyMatch(path -> path.getFileName().toString().contains(".corrupt-")),
                        "corrupt config is retained in a recovery copy");
            }
            byte[] invalidUtf8 = new byte[] {'{', '"', 'x', '"', ':', '"', (byte) 0xC3, '"', '}'};
            Files.write(configPath, invalidUtf8);
            WiscConfig invalidEncoding = WiscConfig.load(configPath);
            check(invalidEncoding.isEnabled(), "invalid UTF-8 falls back to defaults");
            try (var files = Files.list(directory)) {
                check(files.filter(path -> path.getFileName().toString().contains(".corrupt-"))
                                .anyMatch(path -> {
                                    try {
                                        return java.util.Arrays.equals(Files.readAllBytes(path), invalidUtf8);
                                    } catch (IOException exception) {
                                        return false;
                                    }
                                }),
                        "invalid UTF-8 config bytes are retained exactly in a recovery copy");
            }
            Files.writeString(configPath, "", StandardCharsets.UTF_8);
            WiscConfig empty = WiscConfig.load(configPath);
            check(empty.isModuleEnabled("hud"), "empty config recovers using module defaults");
            empty.save(configPath);
            check(WiscConfig.load(configPath).isModuleEnabled("hud"),
                    "empty config can be replaced after its recovery copy is preserved");
            String oversizedConfig = "{\"schema\":2,\"data\":\"" + "x".repeat(1_048_576) + "\"}";
            Files.writeString(configPath, oversizedConfig, StandardCharsets.UTF_8);
            WiscConfig oversized = WiscConfig.load(configPath);
            expectThrows(IOException.class, () -> oversized.save(configPath));
            check(oversizedConfig.equals(Files.readString(configPath, StandardCharsets.UTF_8)),
                    "oversized config is preserved instead of overwritten");
        } finally {
            deleteTree(directory);
        }
    }

    private static void testModuleRegistry() {
        WiscConfig config = new WiscConfig();
        ModuleRegistry first = new ModuleRegistry();
        check(first.isEnabled("hud"), "HUD module starts enabled");
        check(!first.isEnabled("fullbright"), "Fullbright starts disabled");
        check(first.toggle("fullbright"), "module toggle enables a disabled module");
        check(!first.toggle("missing"), "unknown module toggle is harmless");
        first.writeToConfig(config);

        ModuleRegistry restored = new ModuleRegistry();
        restored.applyConfig(config);
        check(restored.isEnabled("fullbright"), "module registry restores state from config");
        check(restored.isEnabled("hud"), "module registry preserves enabled state");
    }

    private static void testMenuAndHud() throws IOException {
        Path directory = Files.createTempDirectory("wisc-menu");
        try {
            Path path = directory.resolve("client.json");
            Files.writeString(path, """
                    {"theme":{"colors":{"accent":"#C95F85"},
                    "appearance":{"reduceMotion":true,"glassOpacity":0.62}}}
                    """);
            WiscConfig config = WiscConfig.load(path);
            ModuleRegistry modules = new ModuleRegistry();
            GlassMenu menu = new GlassMenu(modules, config, path, "Right Shift", "C", "B");
            menu.resize(320, 240);
            var colors = new java.util.HashSet<Integer>();
            menu.render(new com.wisc.client.ui.GlassCanvas() {
                private int clipLeft, clipTop, clipRight = 320, clipBottom = 240;
                private boolean clipped;

                @Override public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {
                    int left = clipped ? Math.max(x, clipLeft) : x;
                    int top = clipped ? Math.max(y, clipTop) : y;
                    int right = clipped ? Math.min(x + w, clipRight) : x + w;
                    int bottom = clipped ? Math.min(y + h, clipBottom) : y + h;
                    if (left < 0 || top < 0 || right > 320 || bottom > 240) {
                        throw new AssertionError("Drawing outside compact GUI");
                    }
                    colors.add(color);
                }

                @Override public void pushClip(int x, int y, int w, int h) {
                    clipLeft = x;
                    clipTop = y;
                    clipRight = x + w;
                    clipBottom = y + h;
                    clipped = true;
                }

                @Override public void popClip() { clipped = false; }
            }, -1, -1, 1);
            check(colors.contains(0xFFC95F85) && colors.contains(0x9E0B0D0A),
                    "menu uses launcher accent and glass opacity");
            HudReadout hud = new HudReadout(modules, config);
            var lines = new java.util.ArrayList<String>();
            HudReadout.Text draw = (text, y, color) -> lines.add(y + " " + text);
            hud.render(draw, 144, -5, 64, 1);
            check(lines.equals(List.of("12 144 FPS", "30 XYZ: -5, 64, 1")),
                    "badge is hidden and default widgets reserve icon height: " + lines);

            // Test extended HUD modules
            modules.setEnabled("direction", true);
            modules.setEnabled("biome", true);
            modules.setEnabled("clock", true);
            modules.setEnabled("speed", true);
            modules.setEnabled("ping", true);
            lines.clear();
            hud.render(draw, 144, -5, 64, 1, 180.0F, "minecraft:cherry_grove", 6000L, 4.32, 24);
            check(lines.stream().map(line -> line.substring(line.indexOf(' ') + 1)).toList().equals(List.of(
                    "144 FPS", "XYZ: -5, 64, 1", "Facing: N", "Biome: Cherry Grove", "Time: 12:00",
                    "Speed: 4.3 m/s", "Ping: 24 ms")),
                    "extended HUD modules format cleanly: " + lines);
            modules.setEnabled("direction", false);
            modules.setEnabled("biome", false);
            modules.setEnabled("clock", false);
            modules.setEnabled("speed", false);
            modules.setEnabled("ping", false);

            modules.setEnabled("health", true);
            modules.setEnabled("armor", true);
            modules.setEnabled("food", true);
            modules.setEnabled("day_counter", true);
            var positionedLines = new java.util.ArrayList<String>();
            hud.render((text, x, y, color) -> positionedLines.add(x + "," + y + " " + text),
                    144, -5, 64, 1, 0.0F, "", 0L, 0.0, 24,
                    18, 16, 17, 320, 240, 48000L);
            check(positionedLines.stream().anyMatch(line -> line.endsWith("Health: 18")),
                    "health module displays the current health value");
            check(positionedLines.stream().anyMatch(line -> line.endsWith("Armor: 16")),
                    "armor module displays the current armor value");
            check(positionedLines.stream().anyMatch(line -> line.endsWith("Food: 17")),
                    "food module displays the current hunger value");
            check(positionedLines.stream().anyMatch(line -> line.endsWith("Day: 3")),
                    "day counter displays the current world day");
            modules.setEnabled("held_item", true);
            modules.setEnabled("armor_wear", true);
            modules.setEnabled("memory", true);
            hud.updateEquipment("Diamond Pickaxe", 2,
                    100, 0, 80, 12, 60, 12, 50, 25);
            positionedLines.clear();
            hud.render((text, x, y, color) -> positionedLines.add(x + "," + y + " " + text),
                    144, -5, 64, 1, 0.0F, "", 0L, 0.0, 24,
                    18, 16, 17, 480, 320, 48000L);
            check(positionedLines.stream().anyMatch(line -> line.endsWith("Held: Diamond Pickaxe x2")),
                    "held item card displays the main-hand name and count");
            check(positionedLines.stream().anyMatch(line -> line.endsWith("Armor B/L/C/H: 50/80/85/100")),
                    "armor wear card shows remaining durability in slot order");
            check(positionedLines.stream().anyMatch(line -> line.contains("Memory: ") && line.endsWith(" GiB")),
                    "memory card displays used and available Java heap");
            modules.setEnabled("held_item", false);
            modules.setEnabled("armor_wear", false);
            modules.setEnabled("memory", false);
            modules.setEnabled("health", false);
            modules.setEnabled("armor", false);
            modules.setEnabled("food", false);
            modules.setEnabled("day_counter", false);

            check(!menu.click(235, 54) && menu.consumeHudEditorRequest(),
                    "settings toolbar opens the HUD layout editor");
            GlassMenu keyboardMenu = new GlassMenu(modules, config, path, "Right Shift", "C", "B");
            keyboardMenu.resize(320, 240);
            for (int index = 0; index < modules.all().size() + 2; index++) {
                keyboardMenu.moveFocus(false);
            }
            check(!keyboardMenu.select() && keyboardMenu.consumeHudEditorRequest(),
                    "keyboard focus can open the HUD layout editor");
            HudLayoutEditor layoutEditor = new HudLayoutEditor(config, modules, path);
            layoutEditor.click(80, 90, 320, 240);
            layoutEditor.release(80, 90, 320, 240);
            var origin = new java.util.ArrayList<String>();
            hud.render((text, x, y, color) -> origin.add(x + "," + y + " " + text),
                    144, 120, 64, -240, 0, "", 0, 0, 24, 18, 16, 17, 320, 240, 48000L);
            check(config.getHudX() == .05 && config.getHudY() == .04 && config.widgetPosition("fps_display") == null
                    && !layoutEditor.dragging(), "empty space never places a widget");
            var positionedHud = new java.util.ArrayList<String>();
            hud.render((text, x, y, color) -> positionedHud.add(x + " " + text),
                    144, -5, 64, 1, 0.0F, "", 0L, 0.0, 24,
                    18, 16, 17, 320, 240, 48000L);
            check(positionedHud.stream().anyMatch(line -> line.endsWith(" XYZ: -5, 64, 1") && !line.startsWith("-5 ")),
                    "positioned HUD keeps screen coordinates separate from player coordinates");
            WiscConfig savedLayout = WiscConfig.load(path);
            check(savedLayout.getHudX() == config.getHudX() && savedLayout.getHudY() == config.getHudY(),
                    "HUD editor saves placement immediately");
            layoutEditor.click(17, 13, 320, 240);
            layoutEditor.drag(140, 50, 320, 240);
            check(config.widgetPosition("fps_display") == null, "drag does not persist until release");
            layoutEditor.cancelDrag();
            layoutEditor.release(140, 50, 320, 240);
            check(config.widgetPosition("fps_display") == null, "cancel discards the drag");
            layoutEditor.click(17, 13, 320, 240);
            layoutEditor.drag(140, 50, 320, 240);
            layoutEditor.release(140, 50, 320, 240);
            WiscConfig.Position point = WiscConfig.load(path).widgetPosition("fps_display");
            check(point != null && Math.round(point.x() * (320 - 61 - 5)) == 130 && Math.round(point.y() * 219) == 45,
                    "dragging snaps to the screen center and grid: " + point);
            check(HudLayout.visibleRows(modules, config) == 1, "detached row leaves no gap");
            positionedHud.clear();
            hud.render((text, x, y, color) -> positionedHud.add(x + "," + y + " " + text),
                    144, -5, 64, 1, 0, "", 0, 0, 24, 18, 16, 17, 320, 240, 48000L);
            check(positionedHud.contains("147,49 144 FPS"), "game HUD follows the snapped detached position: " + positionedHud);
            layoutEditor.resize(1);
            check(WiscConfig.load(path).option("fps_display", "scale", 6) == 2, "resized widget saved independently");
            layoutEditor.undo();
            check(WiscConfig.load(path).option("fps_display", "scale", 6) == 1, "undo restores size");
            layoutEditor.toggleSnap();
            check(!layoutEditor.isSnapEnabled(), "snap can be disabled for precise placement");
            layoutEditor.click(130, 45, 320, 240);
            layoutEditor.drag(80, 90, 320, 240);
            layoutEditor.release(80, 90, 320, 240);
            origin.clear();
            hud.render((text, x, y, color) -> origin.add(x + "," + y + " " + text),
                    144, 120, 64, -240, 0, "", 0, 0, 24, 18, 16, 17, 320, 240, 48000L);
            check(origin.contains("97,94 144 FPS"), "free placement preserves the pointer location");
            layoutEditor.toggleSnap();
            layoutEditor.click(230, 203, 320, 240);
            check(!layoutEditor.click(230, 203, 320, 240)
                            && WiscConfig.load(path).widgetPosition("fps_display") == null
                            && config.getHudX() == 0.05 && config.getHudY() == 0.04,
                    "HUD editor reset restores the default placement");
            check(layoutEditor.click(270, 203, 320, 240),
                    "HUD editor Done returns to settings");
            var editorBounds = new java.util.ArrayList<String>();
            layoutEditor.render((x, y, w, h, u, v, sw, sh, color) -> {
                if (x < 0 || y < 0 || x + w > 320 || y + h > 240) {
                    throw new AssertionError("HUD editor draws outside compact GUI");
                }
                editorBounds.add(x + "," + y + "," + w + "," + h);
            }, 320, 240);
            check(!editorBounds.isEmpty(), "HUD editor fits the compact GUI");

            // Search & category filter checks
            check(menu.getFilteredModules().size() == modules.all().size(), "All filter includes every registered module");
            menu.setFilter(GlassMenu.Filter.UTILITY);
            check(menu.getFilteredModules().size() == 18 && menu.getFilteredModules().stream().allMatch(m ->
                    m.getCategory() == ClientModule.Category.UTILITY), "Utility filter excludes widgets");
            menu.setFilter(GlassMenu.Filter.ALL);
            menu.typeChar('b');
            menu.typeChar('i');
            menu.typeChar('o');
            check(menu.getFilteredModules().size() == 1
                    && "biome".equals(menu.getFilteredModules().get(0).getId()),
                    "search bar filters modules live");
            check(menu.handleEscape() && menu.getSearchQuery().isEmpty(),
                    "escape clears non-empty search query first");
            check(!menu.handleEscape(), "escape closes when search query is empty");

            for (String id : List.of("keystrokes", "sprint_status", "durability")) modules.setEnabled(id, true);
            hud.updateMovement(25, true, false, 250, 37);
            lines.clear();
            hud.render(draw, 144, 1, 2, 3);
            check(lines.stream().map(line -> line.substring(line.indexOf(' ') + 1)).toList()
                    .containsAll(List.of("W", "A", "S", "D", "Jump")), "movement keycaps render by default");
            config.setOption("keystrokes", "keyLayout", 1);
            hud.render(draw, 144, 1, 2, 3);
            check(lines.stream().anyMatch(line -> line.endsWith("Keys: W - - D Jump")), "optional movement key readout");
            check(lines.stream().anyMatch(line -> line.endsWith("Sprinting")), "sprint readout");
            check(lines.stream().anyMatch(line -> line.endsWith("Durability: 213 / 250")), "held tool durability");
            for (String id : List.of("keystrokes", "sprint_status", "durability")) modules.setEnabled(id, false);
            menu.click(60, 124);
            check(menu.optionsOpen() && modules.isEnabled("hud"), "cards open settings without toggling");
            menu.click(245, 118);
            check(WiscConfig.load(path).option("hud", "brand", 2) == 1, "badge visibility saves");
            lines.clear();
            hud.render(draw, 144, 1, 2, 3);
            check(lines.get(0).endsWith(" Wisc Client"), "brand is independently enabled");
            menu.select();
            check(menu.handleEscape() && !menu.optionsOpen(), "Escape returns from settings");
            menu.setFilter(GlassMenu.Filter.UTILITY);
            menu.moveFocus(false);
            check(menu.openFocusedOptions(), "keyboard opens Zoom options");
            menu.select();
            menu.moveFocus(false);
            menu.select();
            check(WiscConfig.load(path).zoomFactor() == 2 && config.option("zoom", "mode", 2) == 1,
                    "zoom input and factor save independently");
            menu.handleEscape();
            menu.setFilter(GlassMenu.Filter.ALL);
            menu.resize(640, 400);
            menu.click(546, 144);
            check(!modules.isEnabled("coordinates"), "third column is clickable on wide screens");
            menu.click(546, 144);
            menu.resize(320, 240);
            menu.click(160, 108);
            check(modules.isEnabled("hud") && modules.isEnabled("fps_display"), "gap ignores clicks");
            menu.setFilter(GlassMenu.Filter.HUD);
            menu.scroll(-100);
            menu.render((x, y, w, h, u, v, sw, sh, color) -> {}, -1, -1, 2);
            var cards = menu.getFilteredModules();
            var lastCard = cards.get(cards.size() - 1);
            int lastSwitch = cards.size() % 2 == 0 ? 274 : 139;
            boolean wasEnabled = lastCard.isEnabled();
            menu.click(lastSwitch, 174);
            check(lastCard.isEnabled() != wasEnabled, "compact scrolling reaches the last card");
            menu.click(lastSwitch, 174);
            menu.setFilter(GlassMenu.Filter.ALL);
            menu.click(274, 124);
            check(!WiscConfig.load(path).isModuleEnabled("fps_display"), "row click saves FPS choice");
            lines.clear();
            hud.render(draw, 145, -6, 64, 2);
            check(lines.equals(List.of("12 XYZ: -6, 64, 2")), "coordinates move up: " + lines);

            menu.moveFocus(true); // moves from row 1 (fps_display) to row 0 (hud)
            menu.select();
            lines.clear();
            hud.render(draw, 145, -6, 64, 2);
            check(lines.isEmpty() && modules.isEnabled("coordinates"), "master hides HUD and retains choices");
            menu.moveFocus(true); // wraps from row 0 to the HUD editor button
            check(!menu.select() && menu.consumeHudEditorRequest(), "reverse tab reaches the HUD editor");
            menu.moveFocus(true); // moves from the HUD editor button to close
            check(menu.select(), "reverse tab reaches close after the HUD editor");

            Files.writeString(path, "{\"schema\":999}");
            WiscConfig locked = WiscConfig.load(path);
            ModuleRegistry lockedModules = new ModuleRegistry();
            check(!lockedModules.toggleAndSave("hud", locked, path) && lockedModules.isEnabled("hud")
                    && locked.isModuleEnabled("hud"), "failed HUD shortcut preserves the visible and saved states");
            GlassMenu blocked = new GlassMenu(lockedModules, locked, path, "Right Shift", "C", "B");
            blocked.resize(320, 240);
            blocked.setSearchQuery("fullbright");
            check(blocked.pinAt(60, 124) && locked.option("fullbright", "pinned", 2) == 0,
                    "pinning rolls back when the profile cannot be saved");
            blocked.click(139, 124);
            blocked.click(60, 124);
            blocked.select();
            check(locked.option("fullbright", "notice", 2) == 0, "failed option save rolls back");
            HudLayoutEditor blockedEditor = new HudLayoutEditor(locked, new ModuleRegistry(), path);
            blockedEditor.click(80, 90, 320, 240);
            blockedEditor.release(80, 90, 320, 240);
            check(locked.getHudX() == 0.05 && locked.getHudY() == 0.04, "failed placement rolls back");
            check(!locked.isModuleEnabled("fullbright"), "failed save restores switch state");
        } finally {
            deleteTree(directory);
        }
    }

    private static void testScaledMenu() throws IOException {
        Path directory = Files.createTempDirectory("wisc-scaled-menu");
        try {
            ModuleRegistry mods = new ModuleRegistry();
            GlassMenu menu = new GlassMenu(mods, new WiscConfig(), directory.resolve("client.json"), "Right Shift", "C", "B");
            menu.resize(456, 249, 3);
            var labels = new java.util.ArrayList<String>();
            var canvas = new com.wisc.client.ui.GlassCanvas() {
                @Override public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {}
                @Override public void text(String label, int x, int y, int color) { labels.add(label); }
            };
            menu.render(canvas, 156, 87, 1);
            check(labels.contains("Disable Wisc HUD"), "scaled hover lands on the first switch");
            check(menu.pinAt(222, 87) && menu.getFilteredModules().get(0).getId().equals("fps_display")
                    && mods.all().iterator().next().getId().equals("hud") && mods.isEnabled("fps_display")
                    && WiscConfig.load(directory.resolve("client.json")).option("fps_display", "pinned", 2) == 1,
                    "right-click pins a card persistently without moving HUD rows or toggling");
            check(menu.pinAt(99, 87) && menu.getFilteredModules().get(0).getId().equals("hud"), "unpin restores default order");
            check(mods.all().stream().filter(m -> labels.contains(m.getDisplayName())).count() == 15,
                    "five complete rows fit a 1366-wide window at 3x");
            menu.click(156, 87);
            check(!mods.isEnabled("hud") && !menu.optionsOpen(), "scaled clicks match the switch preview");
            menu.click(99, 87);
            check(menu.optionsOpen() && menu.handleEscape(), "scaled label opens settings independently");
            menu.typeChar('/');
            menu.setSearchQuery("zoom");
            menu.select();
            check(menu.optionsOpen() && mods.isEnabled("zoom"), "Enter opens the first search result without toggling it");
            menu.resize(320, 240, 1);
            check(menu.scale() == 1 && menu.handleEscape(), "resizing with settings open restores native scale");
        } finally {
            deleteTree(directory);
        }
    }

    private static void testEditorGesturesAndEffects() {
        var mods = new ModuleRegistry();
        var config = new WiscConfig();
        var editor = new HudLayoutEditor(config, mods, null);
        var icons = new java.util.ArrayList<String>();
        var labels = new java.util.ArrayList<String>();
        var colors = new java.util.ArrayList<Integer>();
        var canvas = new com.wisc.client.ui.GlassCanvas() {
            @Override public void blit(int x,int y,int w,int h,int u,int v,int sw,int sh,int color) {}
            @Override public void hudIcon(String id, int x, int y, int size, boolean item) { icons.add(id); }
            @Override public void hudLabel(String label, int x, int y, int color, boolean shadow) {
                labels.add(label);
                colors.add(color);
            }
        };
        editor.render(canvas, 320, 240);
        check(icons.equals(List.of("fps_display", "coordinates")) && colors.stream().allMatch(c -> c == -1),
                "default native labels are white with icons and no brand");
        editor.click(15, 10, 320, 240);
        editor.release(15, 10, 320, 240);
        editor.click(70, 24, 320, 240);
        editor.drag(105, 32, 320, 240);
        check(config.option("fps_display", "scale", 6) > 1, "corner resize previews a larger widget");
        editor.cancelDrag();
        check(config.option("fps_display", "scale", 6) == 1 && config.widgetPosition("fps_display") == null,
                "cancel restores scale and leaves widget in stack");
        mods.setEnabled("fps_display", false);
        mods.setEnabled("coordinates", false);
        editor.render(canvas, 320, 240);
        editor.click(112, 61, 320, 240);
        editor.drag(92, 41, 320, 240);
        editor.release(92, 41, 320, 240);
        editor.cycle(false, 320, 240);
        check(!editor.dragging() && config.getHudX() == .05 && config.getHudY() == .04, "empty HUD accepts blank clicks and Tab");
        check(editor.click(24, 201, 320, 240) && editor.consumeAddRequest(), "Add opens catalog even without enabled widgets");
        var fx = new com.wisc.client.ui.WorldEffects(mods, config);
        mods.setEnabled("motion_blur", true);
        check(fx.blur(179.9F,0,0,true) == null && fx.blur(-179.9F,0,20_000_000,true) == null,
                "crossing north slowly does not produce a full camera spin");
        check("motion_y1".equals(fx.blur(-179.9F,2,40_000_000,true)) && fx.blur(0,0,60_000_000,false) == null,
                "vertical turn selects vertical pass and leaving gameplay suspends blur");
        mods.setEnabled("chat_bubbles", true);
        var sender = java.util.UUID.randomUUID();
        fx.receive(sender, "hello", 0);
        fx.draw(canvas, (id, range) -> null, 320, 240, 1);
        check(!labels.contains("hello"), "no bubble without visible sender");
        com.wisc.client.ui.WorldEffects.Projector visible = (id, range) -> new com.wisc.client.ui.WorldEffects.Point(0,0,.8);
        fx.draw(canvas, visible, 320, 240, 1000);
        fx.draw(canvas, visible, 320, 240, 5000);
        check(java.util.Collections.frequency(labels, "hello") == 1, "bubble expires at selected duration");
        var tiles = new java.util.HashSet<Integer>();
        for (var mod : mods.all()) {
            int tile = com.wisc.client.ui.ModArt.tile(mod.getId());
            if (tile < 0 || tile >= 90 || !tiles.add(tile)) throw new AssertionError("Missing or duplicate tile: " + mod.getId());
        }
    }

    private static void testWidgets() throws IOException {
        Path directory = Files.createTempDirectory("wisc-widgets");
        try {
            Path path = directory.resolve("client.json");
            var mods = new ModuleRegistry();
            var config = new WiscConfig();
            for (var module : mods.all()) {
                check(config.getModules().containsKey(module.getId()) && config.isModuleEnabled(module.getId()) == module.isEnabled(),
                        "registry and profile agree for " + module.getId());
                module.setEnabled(true);
            }
            mods.writeToConfig(config);
            config.setOption("rotation", "detail", 2);
            config.placeWidget("memory", new WiscConfig.Position(.2, .6));
            config.save(path);
            var saved = WiscConfig.load(path);
            check(mods.all().stream().allMatch(m -> saved.isModuleEnabled(m.getId())) && saved.widgetPosition("memory") != null,
                    "all switches and previously missing widget positions survive reload");
            var hud = new HudReadout(mods, saved);
            var w = hud.widgets;
            var hardware = new com.wisc.client.ui.HardwareReadout.Sample(50, .752, true, true);
            check(hardware.temperature(1).equals("122 F") && hardware.battery(0).equals("75% Charging"),
                    "temperature conversion and charging state");
            var missing = new com.wisc.client.ui.HardwareReadout.Sample(0, -1, false, false);
            check(missing.temperature(0).equals("Unavailable") && missing.battery(1).equals("Unavailable"),
                    "absent sensors do not show invented zero measurements");
            w.tick(0, 0, 0, false);
            w.press(0, 10);
            w.press(0, 110);
            w.press(1, 900);
            w.stopwatch(100);
            w.tick(1010, 30, -12, false);
            check(w.label("cps").equals("CPS: 1 | 1"), "rolling CPS distinguishes buttons and expires old clicks");
            check(w.label("rotation").equals("Rotation: -12") && HudLayout.sample(saved, "rotation").equals("Rotation: 12"),
                    "pitch only setting reaches live and preview text");
            w.stopwatch(1650);
            w.tick(60000, 30, -12, false);
            check(w.label("stopwatch").endsWith("0:00:01") && w.label("playtime").endsWith("0:01:00"), "paused timer and playtime are independent");
            w.stopwatch(60000);
            w.tick(62000, 30, -12, false);
            check(w.label("stopwatch").endsWith("0:00:00") && w.label("afk_timer").endsWith("0:01:00"), "reset timer keeps idle time");
            w.effects(List.of(new WidgetReadout.Effect("Night Vision", 1, -1), new WidgetReadout.Effect("Speed", 2, 1201)));
            check(w.label("potion").equals("Effects: Speed 2 1:01"), "next expiring effect outranks infinite effects");
            w.inventory(36, 18, 22, 7, 88);
            check(w.label("arrow").equals("Arrows: 29") && w.label("item_counter").equals("Items: 88"), "item counts include special arrows");
            w.server(false, "Test", "example.org");
            check(w.label("server_address").equals("Server: Multiplayer"), "server details are opt-in");
            w.target(null, null, null, "TNT", 2.13, 47);
            check(w.label("range").endsWith("2.1 m") && w.label("tnt_timer").endsWith("2.4 s"), "target distance and fuse use different units");
            w.target(null, null, null, null, -1, -1);
            check(w.label("tnt_timer") == null && w.label("waila").endsWith("-"), "miss clears old target");
            var events = w.events;
            events.boss(1, "Wither", .714F);
            events.bearing(Widget.TEAM_DIRECTIONS, -6, 0, 36, 0);
            check(w.label("boss_bar").equals("Boss: Wither 71%") && w.label("team_directions").endsWith("Right 6 m"),
                    "boss progress and teammate direction use game coordinates");
            events.boss(0, "", 0);
            events.bearing(Widget.TEAM_DIRECTIONS, 0, 0, -1, 0);
            check(w.label("boss_bar") == null && w.label("team_directions") == null, "absent bosses and teammates clear their readouts");
            events.time(500, 63000);
            events.time(520, 64250);
            events.hit(17, 64100);
            events.hit(17, 64500);
            events.pop(64500);
            events.message(Widget.ACTION_BAR, "Checkpoint", 64500);
            w.tick(64600, 0, 0, false);
            check(w.label("combo").endsWith(": 2") && w.label("tps").endsWith("16.0"), "hit streak and time update estimate");
            events.hurt(true, 1, 0, 0, 64700);
            events.jump(true, 64800);
            w.tick(64800, 0, 0, false);
            check(w.label("combo").endsWith(": 0") && w.label("pvp_stats").endsWith("2 / 1")
                    && w.label("damage_direction").endsWith("Left") && w.label("jump_reset").endsWith("100 ms"),
                    "damage resets chain and reports relative bearing and jump delay");
            w.tick(70000, 0, 0, false);
            check(w.label("damage_direction") == null && w.label("action_bar") == null && w.label("tps").endsWith("-")
                    && w.label("totem_pops").endsWith(": 1"), "transient messages expire independently of session counters");
            w.disconnect();
            check(w.label("playtime") == null && w.label("server_address") == null, "session data clears on disconnect");
            hud.tweaks.install();
            var lens = hud.tweaks.inventory;
            var chat = hud.tweaks.chat;
            check(chat.marker("<Alex> hello", "Alex") == 0 && chat.marker("alex_123", "Alex") == 0
                    && chat.marker("Hey ALEX!", "Alex") != 0, "mention boundaries skip sender and similar names");
            saved.setOption("mentions", "match", 1);
            check(chat.marker("Hey Alex", "Alex") == 0 && chat.marker("Hey @Alex", "Alex") != 0, "explicit mention mode");
            check(GameplayTweaks.hideOverlay(true) && !GameplayTweaks.hideOverlay(false), "fire and water are independently selectable");
            check(GameplayTweaks.skipParticle() != GameplayTweaks.skipParticle(), "half-density keeps alternating particles");
            check(lens.tint("Iron Pickaxe", "pick") != lens.tint("Stone", "pick"), "item search distinguishes partial matches");
            saved.setOption("item_search", "match", 2);
            saved.setOption("item_search", "style", 1);
            check(lens.tint("Iron Pickaxe", "pick") == 0 && lens.tint("Iron Pickaxe", "iron pickaxe") != 0,
                    "exact matches ignore case and leave other slots untouched");
            saved.setOption("slot_alerts", "watch", 2);
            check(lens.warning(1, 1, 90, 100) != 0 && lens.warning(6, 64, 0, 0) != 0
                    && lens.warning(7, 64, 0, 0) == 0 && lens.warning(1, 1, 0, 0) == 0,
                    "gear and stack thresholds exclude unstackable tools without durability");
            var positions = new java.util.ArrayList<int[]>();
            var editor = new HudLayoutEditor(config, mods, path);
            config.placeWidget("memory", null);
            config.setOption("keystrokes", "keyLayout", 1);
            editor.render(new com.wisc.client.ui.GlassCanvas() {
                @Override public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {}
                @Override public void hudLabel(String text, int x, int y, int color, boolean shadow) {
                    positions.add(new int[]{x, y, hudWidth(text), 9});
                }
                @Override public void hudPlayer(int x, int y, int width, int height) {
                    positions.add(new int[]{x, y, width, height});
                }
            }, 320, 240);
            check(positions.size() == mods.all().stream().filter(m -> m.getCategory() == ClientModule.Category.HUD && !m.getId().equals("hud")).count(),
                    "editor renders every enabled widget");
            for (int[] a : positions) {
                if (a[0] < 0 || a[1] < 0 || a[0] + a[2] > 320 || a[1] + a[3] > 240) throw new AssertionError("HUD outside compact viewport");
                for (int[] b : positions) if (a != b && a[1] < b[1] + b[3] && b[1] < a[1] + a[3] && a[0] < b[0] + b[2] && b[0] < a[0] + a[2]) {
                    throw new AssertionError("Stacked HUD columns overlap");
                }
            }
            saved.setOption("zoom", "scroll", 1);
            hud.tweaks.update(true, true);
            check(GameplayTweaks.scroll(1) && GameplayTweaks.fov(55) == 20, "FOV offset precedes fine zoom");
            hud.tweaks.update(false, false);
            check(!GameplayTweaks.scroll(1) && GameplayTweaks.fps(144, true) == 144 && GameplayTweaks.fps(144, false) == 15
                    && GameplayTweaks.fps(5, false) == 5, "menu wheel passes through and background cap respects lower limits");
            mods.setEnabled("hud", false);
            hud.tweaks.beginGear();
            hud.tweaks.gear("Helmet", 100, 93);
            hud.tweaks.gear("Boots", 100, 98);
            var alerts = new java.util.ArrayList<String>();
            hud.render((label, x, y, color) -> alerts.add(label), 60, 0, 0, 0, 0, "", 0, 0, 0, 5, 10, 9, 320, 240, 0);
            check(alerts.equals(List.of("Low health", "Boots: 2% left")), "utility alerts select weakest slot independently of HUD");
        } finally {
            deleteTree(directory);
        }
    }

    private static void testWidgetStyles() throws IOException {
        Path directory = Files.createTempDirectory("wisc-style");
        try {
            Path file = directory.resolve("style.json");
            WiscConfig config = new WiscConfig();
            ModuleRegistry mods = new ModuleRegistry();
            GlassMenu menu = new GlassMenu(mods, config, file, "Right Shift", "C", "B");
            menu.resize(320, 240);
            var fills = new java.util.ArrayList<Integer>();
            var labels = new java.util.ArrayList<String>();
            var canvas = new com.wisc.client.ui.GlassCanvas() {
                @Override public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {
                    if (v + sh > HEIGHT || u + sw > SIZE) throw new AssertionError("Atlas overflow");
                }
                @Override public void hudFill(int x, int y, int w, int h, int color) { fills.add(color); }
                @Override public void hudLabel(String text, int x, int y, int color, boolean shadow) {
                    labels.add(text + " " + shadow);
                }
            };
            menu.editStyle("fps_display");
            menu.render(canvas, -1, -1, 1);
            check(fills.equals(List.of(0x99000000)) && labels.equals(List.of("144 FPS true")), "default preview uses a tinted black background");
            fills.clear();
            for (int i = 0; i < 5; i++) menu.moveFocus(false);
            for (int i = 0; i < 3; i++) menu.select();
            menu.moveFocus(false);
            menu.select();
            labels.clear();
            menu.render(canvas, -1, -1, 2);
            check(fills.equals(List.of(0xCC000000)) && labels.equals(List.of("144 FPS false")),
                    "compact preview uses chosen opacity and shadow");
            fills.clear();
            labels.clear();
            new HudReadout(mods, WiscConfig.load(file)).render(canvas, 144, 1, 2, 3, 0, "", 0, 0, 24,
                    18, 16, 17, 320, 240, 48000L);
            check(fills.equals(List.of(0xCC000000, 0x99000000)) && labels.contains("144 FPS false") && !labels.contains("Wisc Client true"),
                    "only the styled widget changes opacity after reload");
            menu.moveFocus(true);
            menu.moveFocus(true);
            menu.click(117, 119);
            check(WiscConfig.load(file).option("fps_display", "background", 8) == 0, "checkerboard restores transparency");
            check(menu.handleEscape() && menu.consumeHudEditorRequest(), "return to the layout after styling");
            menu.editStyle("coordinates");
            config.setOption("coordinates", "background", 0);
            for (int step = 0; step < 5; step++) menu.moveFocus(false);
            menu.select();
            check(config.option("coordinates", "shadow", 2) == 1, "keyboard skips inactive opacity on a clear HUD");
            menu.moveFocus(true);
            menu.select();
            menu.moveFocus(false);
            menu.select();
            check(config.option("coordinates", "opacity", 5) == 1, "a colored background enables opacity again");
            menu.handleEscape();
            menu.consumeHudEditorRequest();
            menu.setFilter(GlassMenu.Filter.ENABLED);
            check(menu.getFilteredModules().stream().allMatch(m -> m.isEnabled()), "active filter excludes disabled mods");
            menu.setFilter(GlassMenu.Filter.ALL);
            menu.click(264, 205);
            var names = menu.getFilteredModules().stream().map(ClientModule::getDisplayName).toList();
            check(names.equals(names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList()),
                    "alphabetical sort uses display names across the entire catalog");
            menu.click(264, 205);
            check(menu.getFilteredModules().get(0).isEnabled(), "active-first sort prioritizes enabled mods");
            HudLayoutEditor editor = new HudLayoutEditor(config, mods, file);
            editor.cycle(false, 320, 240);
            editor.click(208, 183, 320, 240);
            check("fps_display".equals(editor.consumeStyleRequest()), "toolbar edits the selected widget");
            editor.nudge(10, 0, 320, 240);
            check(config.widgetPosition("fps_display") != null, "nudge moves selection");
            editor.click(180, 203, 320, 240);
            check(WiscConfig.load(file).widgetPosition("fps_display") == null, "undo restores persisted placement");
        } finally {
            deleteTree(directory);
        }
    }

    private static void testUiMath() {
        check(WiscUiMath.clamp01(-0.5F) == 0.0F, "clamp01 clamps negative values");
        check(WiscUiMath.clamp01(1.8F) == 1.0F, "clamp01 clamps values above one");
        check(WiscUiMath.easeOutCubic(0.0F) == 0.0F, "easeOutCubic starts at zero");
        check(WiscUiMath.easeOutCubic(1.0F) == 1.0F, "easeOutCubic ends at one");
        check(WiscUiMath.mix(0xFF000000, 0xFFFFFFFF, 0.5F) == 0xFF808080, "mix interpolates ARGB midpoints");
        check(WiscUiMath.withAlpha(0xFF46BA34, 0.5F) == 0x8046BA34, "withAlpha scales alpha channel");
        check(WiscUiMath.roundedRowInset(0, 20, 6) > 0, "roundedRowInset insets top corner row");
        check(WiscUiMath.roundedRowInset(10, 20, 6) == 0, "roundedRowInset leaves middle rows flush");
    }

    private static void deleteTree(Path directory) throws IOException {
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted((left, right) -> right.compareTo(left)).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void check(boolean condition, String description) {
        checks++;
        if (!condition) {
            throw new AssertionError(description);
        }
    }

    private static void expectThrows(Class<? extends Throwable> expected, ThrowingRunnable action) {
        checks++;
        try {
            action.run();
        } catch (Throwable actual) {
            if (expected.isInstance(actual)) {
                return;
            }
            throw new AssertionError("Expected " + expected.getSimpleName() + " but got " + actual, actual);
        }
        throw new AssertionError("Expected " + expected.getSimpleName() + " to be thrown");
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
