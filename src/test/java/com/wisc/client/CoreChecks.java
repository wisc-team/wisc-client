package com.wisc.client;

import com.wisc.client.bridge.LauncherBridgeChecks;
import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.ui.HudReadout;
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
            defaults.setModuleEnabled("unknown", true);
            defaults.save(configPath);
            WiscConfig loaded = WiscConfig.load(configPath);
            check(!loaded.isEnabled(), "enabled state persists");
            check(!loaded.isModuleEnabled("coordinates"), "module state persists");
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
            menu.render((x, y, w, h, u, v, sw, sh, color) -> {
                if (x < 0 || y < 0 || x + w > 320 || y + h > 240) {
                    throw new AssertionError("Drawing outside compact GUI");
                }
                colors.add(color);
            }, -1, -1, 1);
            check(colors.contains(0xFFC95F85) && colors.contains(0x9E0B0D0A),
                    "menu uses launcher accent and glass opacity");
            HudReadout hud = new HudReadout(modules, config);
            var lines = new java.util.ArrayList<String>();
            HudReadout.Text draw = (text, y, color) -> lines.add(y + " " + text);
            hud.render(draw, 144, -5, 64, 1);
            check(lines.equals(List.of("8 Wisc Client", "19 144 FPS", "30 XYZ: -5, 64, 1")),
                    "HUD keeps native stacked labels");
            menu.click(200, 100);
            check(!WiscConfig.load(path).isModuleEnabled("fps_display"), "row click saves FPS choice");
            lines.clear();
            hud.render(draw, 145, -6, 64, 2);
            check(lines.equals(List.of("8 Wisc Client", "19 XYZ: -6, 64, 2")), "coordinates move up");
            menu.moveFocus(false);
            menu.select();
            lines.clear();
            hud.render(draw, 145, -6, 64, 2);
            check(lines.isEmpty() && modules.isEnabled("coordinates"), "master hides HUD and retains choices");
            menu.moveFocus(true);
            check(menu.select(), "reverse tab wraps to close");
            Files.writeString(path, "{\"schema\":999}");
            WiscConfig locked = WiscConfig.load(path);
            GlassMenu blocked = new GlassMenu(new ModuleRegistry(), locked, path, "Right Shift", "C", "B");
            blocked.resize(320, 240);
            blocked.click(200, 200);
            check(!locked.isModuleEnabled("fullbright"), "failed save restores switch state");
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
