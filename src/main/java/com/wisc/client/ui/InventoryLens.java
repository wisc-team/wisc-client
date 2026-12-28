package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import java.util.Locale;

/** Read-only container hints. Query text stays with the open screen. */
public final class InventoryLens {
    private static final int[] LIMITS = {10, 5, 15, 25};
    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final int highlight;

    public InventoryLens(ModuleRegistry modules, WiscConfig config) {
        this.modules = modules;
        this.config = config;
        highlight = WiscUiMath.withAlpha(new GlassCanvas.Theme(config).accent(), .47F);
    }

    public boolean searchable() { return modules.isEnabled("item_search"); }
    public boolean alerts() { return modules.isEnabled("slot_alerts"); }

    public int tint(String name, String query) {
        if (query.isEmpty() || !searchable()) return 0;
        String label = name.toLowerCase(Locale.ROOT);
        boolean found = switch (config.option("item_search", "match", 3)) {
            case 1 -> label.startsWith(query);
            case 2 -> label.equals(query);
            default -> label.contains(query);
        };
        int style = config.option("item_search", "style", 3);
        return found ? (style == 2 ? 0 : highlight) : (style == 1 ? 0 : 0x99000000);
    }

    public int warning(int count, int capacity, int damage, int durability) {
        if (!alerts() || count <= 0) return 0;
        int mode = config.option("slot_alerts", "watch", 3);
        int limit = LIMITS[config.option("slot_alerts", "limit", 4)];
        if (durability > 0 && mode != 1 && (durability - damage) * 100L <= limit * (long) durability) return 0xFFFF5555;
        if (capacity > 1 && mode != 0 && count * 100L <= limit * (long) capacity) return 0xFFFFBA48;
        return 0;
    }
}
