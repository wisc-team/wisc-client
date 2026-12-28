package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ClientModule;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.module.Widget;
import com.wisc.client.config.WiscConfig.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Screen-relative placement and preview labels for the client HUD. */
public final class HudLayout {
    static final int ROW_HEIGHT = 11;
    private static final int HUD_TEXT_WIDTH = 160;

    // Reserve room for the longer values in each detached readout.
    static int width(String id) {
        return switch (id) {
            case "coordinates", "biome", "held_item", "armor_wear" -> HUD_TEXT_WIDTH;
            case "durability" -> 140;
            case "keystrokes", "speed", "ping" -> 105;
            case "fps_display" -> 60;
            default -> 88;
        };
    }

    private HudLayout() {
    }

    public static int pixelX(double fraction, int screenWidth) {
        return pixelX(fraction, screenWidth, HUD_TEXT_WIDTH);
    }

    static int pixelX(double fraction, int screenWidth, int width) {
        int maximum = Math.max(0, screenWidth - width);
        return Math.max(5, (int) Math.round(clamp01(fraction) * maximum));
    }

    public static int pixelY(double fraction, int screenHeight, int visibleRows) {
        int contentHeight = Math.max(0, visibleRows * ROW_HEIGHT + 10);
        int maximum = Math.max(0, screenHeight - contentHeight);
        return Math.max(5, (int) Math.round(clamp01(fraction) * maximum));
    }

    public static double fractionX(int pixel, int screenWidth) {
        return fractionX(pixel, screenWidth, HUD_TEXT_WIDTH);
    }

    static double fractionX(int pixel, int screenWidth, int width) {
        int maximum = Math.max(0, screenWidth - width);
        return maximum == 0 ? 0.0 : (double) clamp(pixel, 0, maximum) / maximum;
    }

    public static double fractionY(int pixel, int screenHeight, int visibleRows) {
        int contentHeight = Math.max(0, visibleRows * ROW_HEIGHT + 10);
        int maximum = Math.max(0, screenHeight - contentHeight);
        return maximum == 0 ? 0.0 : (double) clamp(pixel, 0, maximum) / maximum;
    }

    public static int visibleRows(ModuleRegistry modules, WiscConfig config) {
        int rows = config.option("hud", "brand", 2);
        for (ClientModule module : modules.all()) {
            if (module.getCategory() == ClientModule.Category.HUD
                    && !"hud".equals(module.getId()) && module.isEnabled() && config.widgetPosition(module.getId()) == null) {
                rows++;
            }
        }
        return rows;
    }

    public interface Painter {
        int hudWidth(String label);
        void hudFill(int x, int y, int width, int height, int argb);
        void hudLabel(String label, int x, int y, int color, boolean shadow);
        default void hudPlayer(int x, int y, int width, int height) {}
        default void hudIcon(String id, int x, int y, int size, boolean item) {}
        default void scaledLabel(String text, int x, int y, int argb, boolean shadow, float scale) {
            hudLabel(text, x, y, argb, shadow);
        }
    }

    static final int[] SCALES = {75, 100, 125, 150, 175, 200};
    static boolean hasMeter(String id) {
        return switch (id) {
            case "health", "armor", "food", "durability", "attack_indicator", "experience", "air", "saturation",
                 "helmet", "chest", "legs", "feet", "off_hand", "boss_bar", "block_break", "memory", "battery" -> true;
            default -> false;
        };
    }
    static int scaleIndex(WiscConfig config, String id) { return config.option(id, "scale", SCALES.length); }
    static boolean showIcon(WiscConfig config, String id) {
        if (id.equals("paper_doll")) return false;
        return switch (config.option(id, "visual", 5)) {
            case 1 -> false;
            case 2, 3, 4 -> true;
            default -> switch (id) {
                case "hud", "fps_display", "coordinates", "health", "armor", "food", "direction", "biome",
                     "clock", "speed", "ping", "keystrokes", "held_item", "durability", "armor_wear", "arrow",
                     "off_hand", "feet", "legs", "chest", "helmet", "potion", "experience", "totem_pops", "air",
                     "saturation", "attack_indicator", "tnt_timer", "item_counter", "inventory_tracker", "weather",
                     "waila", "target_block", "light_level", "battery", "cps", "sprint_status" -> true;
                default -> false;
            };
        };
    }

    public record Row(String id, String label, int x, int y, int w, int h, int pad,
                      int foreground, int background, int edge, boolean shadow, float scale, int icon, int visual,
                      boolean meter, boolean keys) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        public Row at(int left, int top) {
            return new Row(id, label, left, top, w, h, pad, foreground, background, edge, shadow, scale, icon, visual, meter, keys);
        }

        public void draw(Painter painter) {
            float sample = switch (id) {
                case "health" -> .9F;
                case "armor" -> 1F;
                case "food", "durability" -> .85F;
                case "saturation" -> .425F;
                case "air" -> .6F;
                case "experience" -> .65F;
                case "helmet", "chest", "legs", "feet", "off_hand" -> .82F;
                case "attack_indicator" -> .86F;
                case "memory" -> .30F;
                case "battery" -> .74F;
                case "block_break" -> .7F;
                default -> .72F;
            };
            draw(painter, sample, 25);
        }

        public void draw(Painter painter, float fraction, int pressed) {
            if (background != 0) painter.hudFill(x, y, w, h, background);
            if (edge != 0) painter.hudFill(x, y, 1, h, edge);
            int left = x + pad + (edge == 0 ? 0 : 2);
            if (id.equals(Widget.PAPER_DOLL.id)) painter.hudPlayer(left, y + pad, x + w - pad - left, h - 2 * pad);
            else if (keys) {
                int cell = Math.round(14 * scale), gap = Math.max(1, Math.round(scale));
                for (int i = 0; i < 5; i++) {
                    int col = i == 0 ? 1 : i == 4 ? 0 : i - 1;
                    int row = i == 0 ? 0 : i == 4 ? 2 : 1;
                    int kx = left + col * cell, ky = y + pad + row * cell;
                    int kw = (i == 4 ? 3 : 1) * cell - gap;
                    boolean down = (pressed & (1 << i)) != 0;
                    painter.hudFill(kx, ky, kw, cell - gap, down ? 0xFF66E9BC : 0x42FFFFFF);
                    String key = i == 4 ? "Jump" : "WASD".substring(i, i + 1);
                    painter.scaledLabel(key, kx + (kw - Math.round(painter.hudWidth(key) * scale)) / 2,
                            ky + Math.round(3 * scale), down ? 0xFF102923 : foreground, !down && shadow, scale);
                }
            }
            else {
                int bar = meter ? Math.max(1, Math.round(2 * scale)) : 0;
                if (bar > 0 && fraction >= 0) {
                    int track = w - 2 * pad - (edge == 0 ? 0 : 2);
                    int filled = Math.round(track * Math.min(1, fraction));
                    int tint = switch (id) {
                        case "health" -> 0xFFFF536F;
                        case "food", "saturation" -> 0xFFFFB64C;
                        case "boss_bar" -> 0xFFC18DFF;
                        case "armor", "air" -> 0xFF61CAFF;
                        default -> fraction < .2F ? 0xFFFF745E : 0xFF60E6AE;
                    };
                    if (track > 0) painter.hudFill(left, y + h - pad - bar, track, bar, 0x44FFFFFF);
                    if (filled > 0) painter.hudFill(left, y + h - pad - bar, filled, bar, tint);
                }
                if (icon > 0) {
                    if (visual == 4) {
                        String glyph = ModArt.symbol(id);
                        int center = left + (icon - Math.round(painter.hudWidth(glyph) * scale)) / 2;
                        painter.scaledLabel(glyph, center, y + (h - bar - Math.round(8 * scale)) / 2, foreground, shadow, scale);
                    } else painter.hudIcon(id, left, y + (h - bar - icon) / 2, icon, visual != 2);
                    left += icon + Math.round(3 * scale);
                }
                painter.scaledLabel(label, left, y + (h - bar - Math.round(8 * scale)) / 2, foreground, shadow, scale);
            }
        }
    }

    static final int[] INK = {0, 0xFFFFFFFF, 0, 0xFFFFAA00, 0xFF55FFFF, 0xFFFF7777, 0xFFAAFFAA, 0xFF191922};
    static final int[] PAPER = {0, 0xFF000000, 0xFF20242B, 0xFF142752, 0xFF48253C, 0xFF143B2B, 0, 0xFFFFFFFF};
    static final int[] OPACITY = {60, 20, 40, 80, 100};

    static int swatch(GlassCanvas.Theme theme, String id, boolean paper, int index) {
        if (paper) return index == 6 ? theme.accent() : PAPER[index];
        if (index == 0) return theme.text();
        if (index == 2) return theme.accent();
        return INK[index];
    }

    static Row measure(Painter painter, WiscConfig config, GlassCanvas.Theme theme, String id, String raw, int limit) {
        int bg = config.option(id, "background", PAPER.length);
        int opacity = OPACITY[config.option(id, "opacity", OPACITY.length)];
        int background = WiscUiMath.withAlpha(swatch(theme, id, true, bg), opacity / 100F);
        int color = swatch(theme, id, false, config.option(id, "color", INK.length));
        int edge = switch (config.option(id, "edge", 3)) {
            case 1 -> theme.accent();
            case 2 -> color;
            default -> 0;
        };
        int pad = switch (config.option(id, "padding", 3)) {
            case 1 -> 1;
            case 2 -> 3;
            default -> bg == 0 && edge == 0 ? 0 : 2;
        };
        float scale = SCALES[scaleIndex(config, id)] / 100F;
        pad = Math.round(pad * scale);
        int extras = 2 * pad + (edge == 0 ? 0 : 2);
        if (id.equals(Widget.PAPER_DOLL.id)) {
            int height = Math.round((36 + 12 * config.option(id, "detail", 3)) * scale);
            return new Row(id, raw, 0, 0, Math.min(limit, height * 3 / 4 + extras), height + 2 * pad,
                    pad, color, background, edge, false, scale, 0, 0, false, false);
        }
        if (id.equals("keystrokes") && config.option(id, "keyLayout", 2) == 0 && Math.round(14 * scale) * 3 + extras <= limit) {
            int side = Math.round(14 * scale) * 3 - Math.max(1, Math.round(scale));
            return new Row(id, raw, 0, 0, side + extras, side + 2 * pad, pad, color, background, edge,
                    config.option(id,"shadow",2) == 0, scale, 0, 0, false, true);
        }
        boolean meter = hasMeter(id) && config.option(id, "meter", 2) == 0;
        int icon = showIcon(config, id) ? Math.round(12 * scale) : 0;
        if (icon > 0) extras += icon + Math.round(3 * scale);
        int budget = (int) Math.floor((limit - extras) / scale);
        String label = format(config, id, raw);
        if (painter.hudWidth(label) > budget) {
            int low = 0, high = label.codePointCount(0, label.length());
            while (low < high) {
                int mid = (low + high + 1) / 2;
                String candidate = label.substring(0, label.offsetByCodePoints(0, mid)) + "...";
                if (painter.hudWidth(candidate) <= budget) low = mid;
                else high = mid - 1;
            }
            label = budget < painter.hudWidth("...") ? "" : label.substring(0, label.offsetByCodePoints(0, low)) + "...";
        }
        return new Row(id, label, 0, 0, (int) Math.ceil(painter.hudWidth(label) * scale) + extras,
                Math.max(icon, Math.round(9 * scale)) + 2 * pad + (meter ? Math.round(3 * scale) : 0), pad, color, background, edge,
                config.option(id, "shadow", 2) == 0, scale, icon, config.option(id, "visual", 5), meter, false);
    }

    /** The game and editor use identical metrics, clipping, order and placement. */
    static List<Row> arrange(Painter painter, ModuleRegistry modules, WiscConfig config, GlassCanvas.Theme theme,
                             int width, int height, Function<String, String> labels, String moving, Position pending) {
        List<Row> stack = new ArrayList<>();
        List<Row> separate = new ArrayList<>();
        int widest = 0, total = 0;
        for (ClientModule module : modules.all()) {
            String id = module.getId();
            if (module.getCategory() != ClientModule.Category.HUD || (!id.equals("hud") && !module.isEnabled())) continue;
            if (id.equals("hud") && config.option("hud", "brand", 2) == 0) continue;
            String label = labels.apply(id);
            if (label == null) continue;
            Row row = measure(painter, config, theme, id, label, width - 10);
            Position point = id.equals(moving) && pending != null ? pending : config.widgetPosition(id);
            if (point == null) {
                stack.add(row);
                widest = Math.max(widest, row.w);
                total += row.h;
            } else {
                int left = pixelX(point.x(), width, row.w + 5);
                int top = Math.max(5, (int) Math.round(point.y() * Math.max(0, height - row.h - 5)));
                separate.add(row.at(left, top));
            }
        }
        int gap = switch (config.option("hud", "gap", 3)) { case 1 -> 0; case 2 -> 4; default -> 2; };
        int count = stack.size();
        if (count > 1) gap = Math.max(0, Math.min(gap, (height - 10 - total) / (count - 1)));
        int extent = total + gap * Math.max(0, count - 1);
        // Keep long labels from pushing later columns on top of earlier ones.
        int columns = 1, used = 0;
        for (Row row : stack) {
            if (used + row.h > height - 10) {
                columns++;
                used = 0;
            }
            used += row.h + gap;
        }
        if (columns > 1) {
            int limit = Math.max(1, (width - 5) / columns - 5);
            widest = 0;
            for (int i = 0; i < count; i++) {
                Row row = stack.get(i);
                if (row.w > limit) {
                    row = measure(painter, config, theme, row.id, labels.apply(row.id), limit);
                    stack.set(i, row);
                }
                widest = Math.max(widest, row.w);
            }
        }
        boolean floating = "stack".equals(moving) && pending != null;
        double fx = floating ? pending.x() : config.getHudX();
        double fy = floating ? pending.y() : config.getHudY();
        int x = pixelX(fx, width, columns * (widest + 5));
        if (fx > .5) x += (columns - 1) * (widest + 5);
        int y = Math.max(5, (int) Math.round(fy * (height - extent - 12)));
        for (int i = 0; i < count; i++) {
            Row row = stack.get(i);
            if (y + row.h > height - 5) {
                y = 5;
                x = Math.max(5, Math.min(width - widest - 5, x + (fx > .5 ? -1 : 1) * (widest + 5)));
            }
            stack.set(i, row.at(x, y));
            y += row.h + gap;
        }
        stack.addAll(separate);
        return stack;
    }

    static String format(WiscConfig config, String id, String value) {
        if (config.option(id, "format", 2) == 0) return value;
        if (id.equals("hud")) return "Wisc";
        if (id.equals("fps_display")) return value.replace(" FPS", "");
        if (id.equals("sprint_status")) return "Move: " + value;
        int split = value.indexOf(": ");
        return split < 0 ? value : value.substring(split + 2);
    }

    public static String sample(WiscConfig config, String id) {
        Widget widget = Widget.find(id);
        return widget == null ? sample(id) : widget.sample(config.option(id, "detail", widget.choices.size()));
    }

    public static String sample(String id) {
        Widget widget = Widget.find(id);
        if (widget != null) return widget.sample(0);
        return switch (id) {
            case "hud" -> "Wisc Client";
            case "keystrokes" -> "Keys: W - - D Jump";
            case "sprint_status" -> "Sprinting";
            case "durability" -> "Durability: 213 / 250";
            case "fps_display" -> "144 FPS";
            case "coordinates" -> "XYZ: 120, 64, -240";
            case "direction" -> "Facing: N";
            case "biome" -> "Biome: Plains";
            case "clock" -> "Time: 12:00";
            case "speed" -> "Speed: 4.2 m/s";
            case "ping" -> "Ping: 42 ms";
            case "health" -> "Health: 18";
            case "armor" -> "Armor: 20";
            case "food" -> "Food: 17";
            case "day_counter" -> "Day: 12";
            case "held_item" -> "Held: Diamond Pickaxe x2";
            case "armor_wear" -> "Armor B/L/C/H: 58/72/86/100";
            case "memory" -> "Memory: 1.2 / 4.0 GiB";
            default -> id;
        };
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double clamp01(double value) {
        return Double.isFinite(value) ? Math.max(0.0, Math.min(1.0, value)) : 0.0;
    }
}
