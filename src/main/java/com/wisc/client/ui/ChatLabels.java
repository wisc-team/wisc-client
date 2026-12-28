package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.WeakHashMap;

/** Display-only chat prefix. Keep receipt times only while the game retains each line. */
public final class ChatLabels {
    private static final DateTimeFormatter[] TIME = {
            DateTimeFormatter.ofPattern("HH:mm"), DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("HH:mm:ss")};
    private final WeakHashMap<Object, LocalTime> times = new WeakHashMap<>();
    private final ModuleRegistry modules;
    private final WiscConfig config;

    ChatLabels(ModuleRegistry modules, WiscConfig config) {
        this.modules = modules;
        this.config = config;
    }

    public String time(Object line) {
        if (!modules.isEnabled("chat_time")) return "";
        LocalTime time = times.computeIfAbsent(line, key -> LocalTime.now());
        return "[" + TIME[config.option("chat_time", "clock", 3)].format(time) + "] ";
    }

    public boolean mentions() { return modules.isEnabled("mentions"); }

    public int marker(String message, String player) {
        if (!mentions() || player.isBlank()) return 0;
        String key = (config.option("mentions", "match", 2) == 1 ? "@" : "") + player.toLowerCase(Locale.ROOT);
        String text = message.toLowerCase(Locale.ROOT);
        for (int i = text.indexOf(key); i >= 0; i = text.indexOf(key, i + 1)) {
            int end = i + key.length();
            if (i > 0 && word(text.charAt(i - 1)) || end < text.length() && word(text.charAt(end))) continue;
            if (i == 1 && text.startsWith("<") && text.startsWith(">", end)) continue;
            return switch (config.option("mentions", "color", 3)) {
                case 1 -> 0x55FFFF; case 2 -> 0x55FF55; default -> 0xFFAA00;
            };
        }
        return 0;
    }

    private static boolean word(char c) { return c == '_' || Character.isLetterOrDigit(c); }
}
