package com.wisc.client.config;

import com.wisc.client.util.MiniJson;
import com.wisc.client.module.ModuleRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads and persists {@code config/wisc-client.json} written by Wisc Launcher. */
public final class WiscConfig {
    public static final int SCHEMA_VERSION = 2;
    private static final int MAX_CONFIG_BYTES = 1_048_576;
    private static final System.Logger LOGGER = System.getLogger(WiscConfig.class.getName());

    private boolean enabled = true;
    private String username = "Player";
    private String accountType = "offline";
    private String accountUuid = "";
    private int bridgePort;
    private String bridgeTokenFile = "";
    private final Map<String, Boolean> modules = defaultModules();
    private final Map<String, Object> document = new LinkedHashMap<>();
    private boolean writable = true;
    public record Position(double x, double y) {}
    private final Map<String, Position> detached = new LinkedHashMap<>();
    private final Map<String, Object> preferences = new LinkedHashMap<>();
    private double hudX = 0.05;
    private double hudY = 0.04;

    public static Map<String, Boolean> defaultModules() {
        Map<String, Boolean> map = new LinkedHashMap<>();
        for (var mod : new ModuleRegistry().all()) map.put(mod.getId(), mod.isEnabled());
        map.put("freelook", Boolean.FALSE);
        return map;
    }

    public static WiscConfig load(Path configPath) {
        WiscConfig config = new WiscConfig();
        if (configPath == null || !Files.isRegularFile(configPath)) {
            return config;
        }
        try {
            long size = Files.size(configPath);
            if (size > MAX_CONFIG_BYTES) {
                throw new IOException("Client configuration size is outside the supported limit");
            }
            byte[] bytes;
            try (InputStream input = Files.newInputStream(configPath)) {
                bytes = input.readNBytes(MAX_CONFIG_BYTES + 1);
            }
            if (bytes.length == 0 || bytes.length > MAX_CONFIG_BYTES) {
                throw new IOException("Client configuration size is outside the supported limit");
            }
            Map<String, Object> root = MiniJson.parseObject(decodeUtf8(bytes));
            config.document.putAll(root);
            Object schemaValue = root.get("schema");
            Integer schema = schemaVersion(schemaValue);
            if (root.containsKey("schema") && schema == null) {
                config.writable = false;
                LOGGER.log(System.Logger.Level.WARNING,
                        "Client configuration has an invalid schema value; preserving it without saving.");
            } else if (schema != null && schema > SCHEMA_VERSION) {
                config.writable = false;
                LOGGER.log(System.Logger.Level.WARNING,
                        "Client configuration uses a newer schema; preserving it without saving.");
            }
            config.readKnownFields(root);
        } catch (Exception exception) {
            if (!preserveUnreadableFile(configPath)) {
                config.writable = false;
            }
            LOGGER.log(System.Logger.Level.WARNING,
                    "Client configuration could not be read; using defaults ({0}).",
                    exception.getClass().getSimpleName());
        }
        return config;
    }

    private void readKnownFields(Map<String, Object> root) {
        if (root.get("enabled") instanceof Boolean value) {
            enabled = value;
        }
        if (root.get("account") instanceof Map<?, ?> account) {
            username = stringValue(account.get("username"), username, 64);
            accountType = stringValue(account.get("type"), accountType, 32);
            accountUuid = stringValue(account.get("uuid"), accountUuid, 64);
        }
        if (root.get("modules") instanceof Map<?, ?> savedModules) {
            for (Map.Entry<?, ?> entry : savedModules.entrySet()) {
                String key = String.valueOf(entry.getKey());
                if (modules.containsKey(key) && entry.getValue() instanceof Boolean value) {
                    modules.put(key, value);
                }
            }
        }
        preferences.putAll(copyObject(root.get("moduleSettings")));
        if (root.get("hudPosition") instanceof Map<?, ?> position) {
            hudX = boundedFraction(position.get("x"), hudX);
            hudY = boundedFraction(position.get("y"), hudY);
            if (position.get("widgets") instanceof Map<?, ?> widgets) {
                for (String id : modules.keySet()) {
                    if (widgets.get(id) instanceof Map<?, ?> point
                            && point.get("x") instanceof Number && point.get("y") instanceof Number) {
                        detached.put(id, new Position(boundedFraction(point.get("x"), hudX),
                                boundedFraction(point.get("y"), hudY)));
                    }
                }
            }
        }
        if (root.get("bridge") instanceof Map<?, ?> bridge) {
            if (bridge.get("port") instanceof Number number) {
                double decimal = number.doubleValue();
                long port = number.longValue();
                bridgePort = Double.isFinite(decimal) && decimal == port && port >= 0 && port <= 65535
                        ? (int) port : 0;
            }
            bridgeTokenFile = stringValue(bridge.get("tokenFile"), bridgeTokenFile, 2048);
        }
    }

    public void save(Path configPath) throws IOException {
        if (configPath == null) {
            return;
        }
        if (!writable) {
            throw new IOException("Client configuration is invalid or unsupported and was preserved");
        }

        Map<String, Object> root = new LinkedHashMap<>(document);
        root.put("schema", SCHEMA_VERSION);
        root.put("enabled", enabled);

        Map<String, Object> account = copyObject(root.get("account"));
        account.put("username", username);
        account.put("type", accountType);
        account.put("uuid", accountUuid);
        root.put("account", account);

        Map<String, Object> savedModules = copyObject(root.get("modules"));
        savedModules.putAll(modules);
        root.put("modules", savedModules);
        root.put("moduleSettings", new LinkedHashMap<>(preferences));

        Map<String, Object> savedPosition = copyObject(root.get("hudPosition"));
        savedPosition.put("x", hudX);
        savedPosition.put("y", hudY);
        Map<String, Object> widgets = copyObject(savedPosition.get("widgets"));
        for (String id : modules.keySet()) {
            Position point = detached.get(id);
            if (point == null) {
                widgets.remove(id);
            } else {
                Map<String, Object> fields = copyObject(widgets.get(id));
                fields.put("x", point.x());
                fields.put("y", point.y());
                widgets.put(id, fields);
            }
        }
        savedPosition.put("widgets", widgets);
        root.put("hudPosition", savedPosition);

        Map<String, Object> bridge = copyObject(root.get("bridge"));
        bridge.put("port", bridgePort);
        bridge.put("tokenFile", bridgeTokenFile);
        root.put("bridge", bridge);

        byte[] bytes = MiniJson.stringify(root).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_CONFIG_BYTES) {
            throw new IOException("Client configuration exceeds the supported size limit");
        }
        Path parent = configPath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path directory = parent != null ? parent : Path.of(".").toAbsolutePath();
        Path temporary = Files.createTempFile(directory, ".wisc-client-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, configPath, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, configPath, StandardCopyOption.REPLACE_EXISTING);
            }
            document.clear();
            document.putAll(root);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUsername() {
        return username;
    }

    public String getAccountType() {
        return accountType;
    }

    public String getAccountUuid() {
        return accountUuid;
    }

    public int getBridgePort() {
        return bridgePort;
    }

    public String getBridgeTokenFile() {
        return bridgeTokenFile;
    }

    public boolean isModuleEnabled(String id) {
        return Boolean.TRUE.equals(modules.get(id));
    }

    public void setModuleEnabled(String id, boolean value) {
        if (modules.containsKey(id)) {
            modules.put(id, value);
        }
    }

    public Map<String, Boolean> getModules() {
        return new LinkedHashMap<>(modules);
    }

    public double getHudX() {
        return hudX;
    }

    public double getHudY() {
        return hudY;
    }

    public void setHudPosition(double x, double y) {
        hudX = clamp(x, 0.0, 1.0, hudX);
        hudY = clamp(y, 0.0, 1.0, hudY);
    }

    public int option(String module, String key, int choices) {
        if (preferences.get(module) instanceof Map<?, ?> settings && settings.get(key) instanceof Number n) {
            int value = n.intValue();
            if (value >= 0 && value < choices && n.doubleValue() == value) return value;
        }
        // Preserve explicit clear/legacy colors, including a saved zero.
        if (choices > 1 && (key.equals("background") || key.equals("scale") || key.equals("color") && choices == 8)) return 1;
        return 0;
    }

    public void setOption(String module, String key, int index) {
        var settings = copyObject(preferences.get(module));
        settings.put(key, index);
        preferences.put(module, settings);
    }

    public double zoomFactor() {
        return switch (option("zoom", "factor", 5)) {
            case 1 -> 2;
            case 2 -> 4;
            case 3 -> 6;
            case 4 -> 8;
            default -> 3;
        };
    }

    public Position widgetPosition(String id) {
        return detached.get(id);
    }

    public void placeWidget(String id, Position point) {
        if (point == null) detached.remove(id);
        else if (modules.containsKey(id)) detached.put(id, new Position(
                clamp(point.x(), 0, 1, hudX), clamp(point.y(), 0, 1, hudY)));
    }

    public String getThemeName() {
        Object theme = document.get("theme");
        if (theme instanceof Map<?, ?> values) {
            return stringValue(values.get("name"), "Wisc Dark", 48);
        }
        return "Wisc Dark";
    }

    public String getThemeColor(String role, String fallback) {
        Object theme = document.get("theme");
        if (!(theme instanceof Map<?, ?> values) || !(values.get("colors") instanceof Map<?, ?> colors)) {
            return fallback;
        }
        Object value = colors.get(role);
        if (!(value instanceof String color)
                || !(color.matches("#[0-9a-fA-F]{6}") || color.matches("#[0-9a-fA-F]{8}"))) {
            return fallback;
        }
        return color;
    }

    public int getThemeColorArgb(String role, int fallback) {
        String value = getThemeColor(role, "");
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            long color = Long.parseLong(value.substring(1), 16);
            if (value.length() == 7) {
                color |= 0xFF000000L;
            }
            return (int) color;
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public int getThemeSurfaceArgb(int fallback) {
        int surface = getThemeColorArgb("surface", fallback);
        int alpha = (int) Math.round(255.0 * getGlassOpacity());
        return (surface & 0x00FFFFFF) | (alpha << 24);
    }

    public double getGlassOpacity() {
        Object value = themeAppearanceValue("glassOpacity");
        return value instanceof Number number ? clamp(number.doubleValue(), 0.25, 1.0, 0.62) : 0.62;
    }

    public double getCornerScale() {
        Object value = themeAppearanceValue("cornerScale");
        return value instanceof Number number ? clamp(number.doubleValue(), 0.5, 1.5, 1.0) : 1.0;
    }

    public double getBorderWidth() {
        Object value = themeAppearanceValue("borderWidth");
        return value instanceof Number number ? clamp(number.doubleValue(), 0.0, 2.0, 1.0) : 1.0;
    }

    public boolean isReduceMotionEnabled() {
        return Boolean.TRUE.equals(themeAppearanceValue("reduceMotion"));
    }

    private Object themeAppearanceValue(String key) {
        Object theme = document.get("theme");
        if (!(theme instanceof Map<?, ?> values) || !(values.get("appearance") instanceof Map<?, ?> appearance)) {
            return null;
        }
        return appearance.get(key);
    }

    private static String stringValue(Object value, String fallback, int maxLength) {
        if (!(value instanceof String string) || string.length() > maxLength) {
            return fallback;
        }
        return string;
    }

    private static Integer schemaVersion(Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        double decimal = number.doubleValue();
        long integer = number.longValue();
        if (!Double.isFinite(decimal) || decimal != integer || integer < 1 || integer > Integer.MAX_VALUE) {
            return null;
        }
        return (int) integer;
    }

    private static double boundedFraction(Object value, double fallback) {
        return value instanceof Number number
                ? clamp(number.doubleValue(), 0.0, 1.0, fallback)
                : fallback;
    }

    private static String decodeUtf8(byte[] bytes) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
    }

    private static double clamp(double value, double minimum, double maximum, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static Map<String, Object> copyObject(Object value) {
        Map<String, Object> copy = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> object) {
            for (Map.Entry<?, ?> entry : object.entrySet()) {
                if (entry.getKey() instanceof String key) {
                    copy.put(key, entry.getValue());
                }
            }
        }
        return copy;
    }

    private static boolean preserveUnreadableFile(Path configPath) {
        if (configPath == null || !Files.isRegularFile(configPath)) {
            return false;
        }
        try {
            long size = Files.size(configPath);
            if (size > MAX_CONFIG_BYTES) {
                return false;
            }
            byte[] bytes;
            try (InputStream input = Files.newInputStream(configPath)) {
                bytes = input.readNBytes(MAX_CONFIG_BYTES + 1);
            }
            if (bytes.length > MAX_CONFIG_BYTES) {
                return false;
            }
            Path backup = configPath.resolveSibling(configPath.getFileName()
                    + ".corrupt-" + System.nanoTime());
            Files.write(backup, bytes);
            return true;
        } catch (IOException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Unreadable client configuration could not be backed up ({0}).",
                    exception.getClass().getSimpleName());
            return false;
        }
    }
}
