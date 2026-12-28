package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.config.WiscConfig.Position;
import com.wisc.client.module.ClientModule;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.ui.HudLayout.Row;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.wisc.client.ui.WiscUiMath.withAlpha;

/** Selection is separate from an active move or resize. Only release commits a gesture. */
public final class HudLayoutEditor {
    private final WiscConfig config;
    private final ModuleRegistry modules;
    private final Path path;
    private final GlassCanvas.Theme theme;
    private final ArrayDeque<Layout> history = new ArrayDeque<>();
    private record Placement(Position point, int scale) {}
    private record Layout(double x, double y, Map<String, Placement> widgets) {}
    private record Button(String label, String help, int x, int y, int w, boolean enabled) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 18; }
    }
    private String selected, styleRequest;
    private Row grabbed;
    private List<Row> last = List.of(), anchors = List.of();
    private int lastWidth, lastHeight, guideX = -1, guideY = -1;
    private boolean top, snap = true, group, resizing, confirm, saveError, addRequested;
    private double startX, startY;
    private int left, upper, boxWidth, boxHeight;
    private Position pending;
    private Layout before;

    public HudLayoutEditor(WiscConfig config, ModuleRegistry modules, Path path) {
        this.config = config;
        this.modules = modules;
        this.path = path;
        theme = new GlassCanvas.Theme(config);
    }

    public String consumeStyleRequest() {
        String result = styleRequest;
        styleRequest = null;
        return result;
    }

    public boolean consumeAddRequest() {
        boolean result = addRequested;
        addRequested = false;
        return result;
    }

    private Layout snapshot() {
        Map<String, Placement> map = new LinkedHashMap<>();
        for (ClientModule mod : modules.all()) if (mod.getCategory() == ClientModule.Category.HUD) {
            String id = mod.getId();
            map.put(id, new Placement(config.widgetPosition(id), HudLayout.scaleIndex(config, id)));
        }
        return new Layout(config.getHudX(), config.getHudY(), map);
    }

    private void restore(Layout layout) {
        config.setHudPosition(layout.x, layout.y);
        layout.widgets.forEach((id, placement) -> {
            config.placeWidget(id, placement.point);
            if (HudLayout.scaleIndex(config, id) != placement.scale) config.setOption(id, "scale", placement.scale);
        });
    }

    private void save(Layout old, boolean undo) {
        if (snapshot().equals(old)) {
            if (undo) history.removeFirst();
            return;
        }
        try {
            config.save(path);
            if (undo) history.removeFirst();
            else {
                history.addFirst(old);
                if (history.size() > 32) history.removeLast();
            }
            saveError = false;
        } catch (IOException ex) {
            restore(old);
            saveError = true;
        }
        last = List.of();
    }

    public void undo() {
        cancelDrag();
        if (history.isEmpty()) return;
        Layout old = snapshot();
        restore(history.getFirst());
        save(old, true);
    }

    private List<Row> rows(int width, int height) {
        if (width == lastWidth && height == lastHeight && !last.isEmpty()) return last;
        GlassCanvas fallback = (x,y,w,h,u,v,sw,sh,color) -> {};
        return HudLayout.arrange(fallback, modules, config, theme, width, height, id -> HudLayout.sample(config, id), null, null);
    }

    private static Row hit(List<Row> rows, double x, double y) {
        for (int i = rows.size() - 1; i >= 0; i--) if (rows.get(i).contains(x,y)) return rows.get(i);
        return null;
    }

    private Row selection(List<Row> rows) {
        for (var row : rows) if (row.id().equals(selected)) return row;
        return null;
    }

    public void cycle(boolean backwards, int width, int height) {
        if (grabbed != null) cancelDrag();
        var rows = rows(width, height);
        if (rows.isEmpty()) return;
        int index = rows.indexOf(selection(rows));
        if (index < 0 && backwards) index = 0;
        selected = rows.get(Math.floorMod(index + (backwards ? -1 : 1), rows.size())).id();
        group = false;
    }

    public void switchDock() { top = !top; }
    public void toggleSnap() { snap = !snap; guideX = guideY = -1; }
    public boolean isSnapEnabled() { return snap; }
    public boolean dragging() { return grabbed != null; }
    private int dockY(int height) { return top ? 6 : height - 71; }
    private int dockWidth(int width) { return Math.min(356, width - 12); }
    private boolean overDock(double x, double y, int width, int height) {
        return Math.abs(x - width / 2.0) <= dockWidth(width) / 2.0 && y >= dockY(height) && y < dockY(height) + 65;
    }

    private List<Button> buttons(int width, int height) {
        int w = dockWidth(width), x = (width - w) / 2 + 5, y = dockY(height) + 4;
        int right = x + w - 10;
        boolean active = selected != null;
        int scale = active ? HudLayout.scaleIndex(config, selected) : 1;
        return List.of(
            new Button("-", "Shrink selected widget", right - 199, y, 19, active && scale > 0),
            new Button("+", "Enlarge selected widget", right - 142, y, 19, active && scale < HudLayout.SCALES.length - 1),
            new Button("Style", "Change icons, text, background and opacity", right - 119, y, 41, active),
            new Button("Rejoin", "Return this widget to the stack", right - 75, y, 44, active && config.widgetPosition(selected) != null),
            new Button("Dock", "Move controls to the other edge (Space)", right - 29, y, 29, true),
            new Button("+ Add", "Choose widgets to show on your HUD", x, y + 21, 42, true),
            new Button(group ? "Stack" : "Individual", "Switch between moving one widget and the stack", x + 45, y + 21, 62, true),
            new Button(snap ? "Snap on" : "Free", "Align to edges, centers and an 8 px grid (G)", x + 110, y + 21, 51, true),
            new Button("Undo", "Undo the last move or resize (Ctrl+Z)", x + 164, y + 21, 38, !history.isEmpty()),
            new Button(confirm ? "Sure?" : "Reset", "Reset positions and sizes; keep colors and icons", x + 205, y + 21, 41, true),
            new Button("Done", "Return to mods. Changes save automatically", x + 249, y + 21, right - x - 249, true));
    }

    private boolean handle(Row row, double x, double y) {
        return row != null && Math.abs(x - row.x() - row.w()) <= 4 && Math.abs(y - row.y() - row.h()) <= 4;
    }

    public boolean click(double mx, double my, int width, int height) {
        if (grabbed != null) cancelDrag();
        if (overDock(mx, my, width, height)) {
            var buttons = buttons(width, height);
            for (int i = 0; i < buttons.size(); i++) {
                var button = buttons.get(i);
                if (!button.hit(mx, my) || !button.enabled) continue;
                if (i != 9) confirm = false;
                switch (i) {
                    case 0, 1 -> resize(i == 0 ? -1 : 1);
                    case 2 -> styleRequest = selected;
                    case 3 -> {
                        Layout old = snapshot();
                        config.placeWidget(selected, null);
                        save(old, false);
                    }
                    case 4 -> switchDock();
                    case 5 -> { addRequested = true; return true; }
                    case 6 -> group = !group;
                    case 7 -> toggleSnap();
                    case 8 -> undo();
                    case 9 -> {
                        if (!confirm) { confirm = true; break; }
                        confirm = false;
                        Layout old = snapshot();
                        config.setHudPosition(.05, .04);
                        old.widgets.keySet().forEach(id -> {
                            config.placeWidget(id, null);
                            if (HudLayout.scaleIndex(config, id) != 1) config.setOption(id, "scale", 1);
                        });
                        save(old, false);
                    }
                    case 10 -> { return true; }
                }
                break;
            }
            return false;
        }
        confirm = false;
        List<Row> rows = rows(width, height);
        resizing = handle(selection(rows), mx, my);
        grabbed = resizing ? selection(rows) : hit(rows, mx, my);
        if (grabbed == null) { selected = null; return false; }
        selected = grabbed.id();
        if (config.widgetPosition(selected) != null) group = false;
        startX = mx;
        startY = my;
        left = grabbed.x(); upper = grabbed.y();
        int right = left + grabbed.w(), bottom = upper + grabbed.h();
        anchors = new ArrayList<>();
        for (Row other : rows) {
            if (group && !resizing && config.widgetPosition(other.id()) == null) {
                left = Math.min(left, other.x()); upper = Math.min(upper, other.y());
                right = Math.max(right, other.x() + other.w()); bottom = Math.max(bottom, other.y() + other.h());
            } else if (other != grabbed) anchors.add(other);
        }
        boxWidth = right - left; boxHeight = bottom - upper;
        before = snapshot();
        return false;
    }

    public void resize(int delta) {
        if (selected == null || grabbed != null || delta == 0) return;
        int index = HudLayout.scaleIndex(config, selected);
        int next = Math.max(0, Math.min(HudLayout.SCALES.length - 1, index + delta));
        if (next == index) return;
        Layout old = snapshot();
        config.setOption(selected, "scale", next);
        save(old, false);
    }

    public void nudge(int dx, int dy, int width, int height) {
        if (grabbed != null) return;
        Row row = selection(rows(width, height));
        if (row == null) return;
        Layout old = snapshot();
        config.placeWidget(selected, position(row.x() + dx, row.y() + dy, width - row.w() - 5, height - row.h() - 5));
        save(old, false);
    }

    private static Position position(int x, int y, int maxX, int maxY) {
        return new Position(Math.min(1, Math.max(5, x) / (double) Math.max(5, maxX)),
                Math.min(1, Math.max(5, y) / (double) Math.max(5, maxY)));
    }

    private int align(int value, int size, int screen, int max, boolean horizontal) {
        int clamped = Math.max(5, Math.min(value, max));
        if (!snap) return clamped;
        int best = clamped, guide = -1, nearest = 4;
        for (int i = -1; i < anchors.size(); i++) {
            Row row = i < 0 ? null : anchors.get(i);
            int start = row == null ? 5 : horizontal ? row.x() : row.y();
            int extent = row == null ? screen - 10 : horizontal ? row.w() : row.h();
            for (int part = 0; part < 3; part++) {
                int line = start + extent * part / 2;
                int at = line - size * part / 2;
                int distance = Math.abs(at - clamped);
                if (at < 5 || at > max || distance >= nearest) continue;
                best = at; nearest = distance; guide = line;
            }
        }
        if (guide < 0) best = guide = Math.max(5, Math.min(max, 5 + Math.round((clamped - 5) / 8F) * 8));
        if (horizontal) guideX = guide; else guideY = guide;
        return best;
    }

    public void drag(double mx, double my, int width, int height) {
        if (grabbed == null) return;
        int dx = (int) Math.round(mx - startX), dy = (int) Math.round(my - startY);
        if (!resizing && pending == null && Math.abs(dx) + Math.abs(dy) < 3) return;
        if (resizing) {
            double ratio = 1 + (dx * (double) boxWidth + dy * (double) boxHeight) / (boxWidth * boxWidth + boxHeight * boxHeight);
            int index = Math.max(0, Math.min(5, (int) Math.round(grabbed.scale() * ratio * 4) - 3));
            if (index != HudLayout.scaleIndex(config, selected)) config.setOption(selected, "scale", index);
            return;
        }
        int maxX = width - boxWidth - 5, maxY = height - boxHeight - (group ? 12 : 5);
        int x = align(left + dx, boxWidth, width, maxX, true);
        int y = align(upper + dy, boxHeight, height, maxY, false);
        pending = position(x, y, maxX, maxY);
    }

    public void release(double mx, double my, int width, int height) {
        if (grabbed == null) return;
        if (pending != null || resizing) drag(mx, my, width, height);
        if (pending != null) {
            if (group) config.setHudPosition(pending.x(), pending.y());
            else config.placeWidget(selected, pending);
        }
        if (pending != null || resizing) save(before, false);
        before = null;
        cancelDrag();
    }

    public void cancelDrag() {
        if (resizing && before != null) restore(before);
        if (resizing || pending != null) last = List.of();
        before = null;
        grabbed = null;
        pending = null;
        resizing = false;
        anchors = List.of();
        guideX = guideY = -1;
    }

    public void render(GlassCanvas c, int width, int height) { render(c, width, height, -1, -1); }

    public void render(GlassCanvas c, int width, int height, int mx, int my) {
        lastWidth = width; lastHeight = height;
        last = HudLayout.arrange(c, modules, config, theme, width, height, id -> HudLayout.sample(config, id),
                pending == null ? null : group ? "stack" : selected, pending);
        Row active = selection(last);
        if (active == null) selected = null;
        Row hover = overDock(mx, my, width, height) ? null : hit(last, mx, my);
        if (pending != null && snap) {
            if (guideX >= 0) c.fill(guideX, 0, 1, height, withAlpha(theme.accent(), .7F));
            if (guideY >= 0) c.fill(0, guideY, width, 1, withAlpha(theme.accent(), .7F));
        }
        for (Row row : last) {
            if (row == active || row == hover || (group && config.widgetPosition(row.id()) == null)) {
                c.panel(row.x() - 2, row.y() - 2, row.w() + 4, row.h() + 4, 3,
                        row == active ? theme.accent() : withAlpha(theme.text(), .6F), true);
            }
            row.draw(c);
        }
        if (active != null) {
            int x = active.x() + active.w(), y = active.y() + active.h();
            c.panel(x - 3, y - 3, 7, 7, 2, theme.accent(), false);
            c.fill(x - 1, y - 1, 3, 3, 0xFFFFFFFF);
        }
        if (pending != null) return;
        int w = dockWidth(width), x = (width - w) / 2, y = dockY(height);
        c.panel(x, y, w, 65, 9, theme.surface() | 0xEF000000, false);
        String name = selected == null ? "HUD editor" : modules.get(selected).getDisplayName();
        c.centerText(name, x + 9, y + 13, theme.text());
        String size = selected == null ? "Size" : HudLayout.SCALES[HudLayout.scaleIndex(config, selected)] + "%";
        c.centerText(size, x + w - 166 - c.textWidth(size) / 2, y + 13, theme.muted());
        String hint = last.isEmpty() ? "No widgets yet. Choose + Add to get started." : active == null
                ? "Click a widget to edit it, or drag to move it" : "Drag corner or scroll to resize. Arrows move.";
        if (hover != null) hint = modules.get(hover.id()).getDisplayName() + "   /   Drag to move";
        if (handle(active, mx, my) || resizing) hint = "Drag this corner to resize";
        var buttons = buttons(width, height);
        for (int i = 0; i < buttons.size(); i++) {
            Button b = buttons.get(i);
            boolean over = b.hit(mx, my);
            if (over) hint = b.help;
            boolean on = i == 7 && snap || i == 6 && group;
            int bg = i == 10 ? theme.accent() : on ? withAlpha(theme.accent(), .28F) : withAlpha(theme.text(), over && b.enabled ? .18F : .07F);
            c.panel(b.x, b.y, b.w, 18, 5, bg, false);
            int color = !b.enabled ? withAlpha(theme.text(), .38F) : i == 10 ? theme.accentText() : theme.text();
            c.centerText(b.label, b.x + (b.w - c.textWidth(b.label)) / 2, b.y + 9, color);
        }
        if (!modules.isEnabled("hud")) hint = "Preview only: Wisc HUD is off. Enable it in Mods.";
        if (saveError) hint = "Save failed. Previous layout restored.";
        c.centerText(hint, x + (w - c.textWidth(hint)) / 2, y + 54, saveError ? 0xFFFF8888 : theme.muted());
    }
}
