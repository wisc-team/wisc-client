package com.wisc.client.module;

import com.wisc.client.config.WiscConfig;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Central registry for Wisc Client's modular HUD and utility features.
 */
public final class ModuleRegistry {
    private final Map<String, ClientModule> modules = new LinkedHashMap<>();

    public ModuleRegistry() {
        register(new ClientModule("hud", "Wisc HUD", "Show all widgets or turn on the Wisc badge",
                ClientModule.Category.HUD, 0, true));
        register(new ClientModule("fps_display", "FPS counter", "Frames per second",
                ClientModule.Category.HUD, 1, true));
        register(new ClientModule("coordinates", "Coordinates", "Block position",
                ClientModule.Category.HUD, 2, true));
        register(new ClientModule("direction", "Direction", "Compass heading",
                ClientModule.Category.HUD, 6, false));
        register(new ClientModule("biome", "Biome", "Current world biome",
                ClientModule.Category.HUD, 7, false));
        register(new ClientModule("clock", "Game Clock", "In-game 24-hour time",
                ClientModule.Category.HUD, 8, false));
        register(new ClientModule("speed", "Speed", "Horizontal speed in m/s",
                ClientModule.Category.HUD, 9, false));
        register(new ClientModule("ping", "Ping", "Server latency in ms",
                ClientModule.Category.HUD, 10, false));
        register(new ClientModule("health", "Health", "Current health points",
                ClientModule.Category.HUD, 13, false));
        register(new ClientModule("armor", "Armor", "Current armor points",
                ClientModule.Category.HUD, 14, false));
        register(new ClientModule("food", "Food", "Hunger bar level",
                ClientModule.Category.HUD, 15, false));
        register(new ClientModule("day_counter", "Day Counter", "World day",
                ClientModule.Category.HUD, 16, false));
        register(new ClientModule("keystrokes", "Keystrokes", "Movement and jump",
                ClientModule.Category.HUD, 17, false));
        register(new ClientModule("sprint_status", "Sprint status", "Movement mode",
                ClientModule.Category.HUD, 18, false));
        register(new ClientModule("durability", "Durability", "Main hand uses left",
                ClientModule.Category.HUD, 19, false));
        register(new ClientModule("held_item", "Held item", "Name and count of the item in hand",
                ClientModule.Category.HUD, 24, false));
        register(new ClientModule("armor_wear", "Armor wear", "Remaining durability for each armor piece",
                ClientModule.Category.HUD, 25, false));
        register(new ClientModule("memory", "Memory use", "Java heap use against its limit",
                ClientModule.Category.HUD, 26, false));
        for (Widget widget : Widget.values()) register(widget.module());
        register(new ClientModule("zoom", "Zoom", "Adjust camera zoom",
                ClientModule.Category.UTILITY, 3, true));
        register(new ClientModule("fullbright", "Fullbright", "Boost brightness",
                ClientModule.Category.UTILITY, 4, false));
        register(new ClientModule("toggle_sprint", "Toggle Sprint", "Sprint automatically",
                ClientModule.Category.UTILITY, 11, false));
        utility("low_health", "Low health", "Warn when health runs low", 13);
        utility("gear_warning", "Gear warning", "Warn before equipment breaks", 19);
        utility("dynamic_fps", "Dynamic FPS", "Limit FPS while the window is unfocused", 1);
        utility("steady_view", "Steady view", "Suppress walking bob or damage tilt", 6);
        utility("fov_changer", "FOV changer", "Adjust world field of view before zoom", 3);
        utility("crosshair", "Aim marker", "Add a colored center dot or cross", 2);
        utility("hit_markers", "Hit markers", "Flash on damage attributed to you", 2);
        utility("item_search", "Item search", "Ctrl+F in inventories and chests", 12);
        utility("slot_alerts", "Slot alerts", "Mark worn gear or low stacks in containers", 19);
        utility("clear_view", "Clear view", "Hide fire and underwater overlays", 4);
        utility("particles", "Particles", "Reduce newly spawned client particles", 7);
        utility("chat_time", "Chat clock", "Show local timestamps beside chat lines", 8);
        utility("mentions", "Mentions", "Highlight your name in incoming chat", 12);
        utility("chat_bubbles", "Chat bubbles", "Show recent chat above visible players", 12);
        utility("motion_blur", "Motion blur", "Soften the world during quick camera turns", 9);
    }

    private void utility(String id, String title, String description, int icon) {
        register(new ClientModule(id, title, description, ClientModule.Category.UTILITY, icon, false));
    }

    public void register(ClientModule module) {
        modules.put(module.getId(), module);
    }

    public ClientModule get(String id) {
        return modules.get(id);
    }

    public boolean isEnabled(String id) {
        ClientModule mod = modules.get(id);
        return mod != null && mod.isEnabled();
    }

    public void setEnabled(String id, boolean enabled) {
        ClientModule mod = modules.get(id);
        if (mod != null) {
            mod.setEnabled(enabled);
        }
    }

    public boolean toggle(String id) {
        ClientModule mod = modules.get(id);
        return mod != null && mod.toggle();
    }

    /** Menu switches and game shortcuts must agree on the last saved state. */
    public boolean toggleAndSave(String id, WiscConfig config, Path path) {
        ClientModule module = modules.get(id);
        if (module == null) return false;
        boolean previous = module.isEnabled();
        boolean saved = config.isModuleEnabled(id);
        config.setModuleEnabled(id, !previous);
        try {
            config.save(path);
            module.setEnabled(!previous);
            return true;
        } catch (IOException ex) {
            config.setModuleEnabled(id, saved);
            System.getLogger(ModuleRegistry.class.getName()).log(System.Logger.Level.WARNING,
                    "Unable to save Wisc Client settings ({0}).", ex.getClass().getSimpleName());
            return false;
        }
    }

    public Collection<ClientModule> all() {
        return Collections.unmodifiableCollection(modules.values());
    }

    public void applyConfig(WiscConfig config) {
        if (config == null) {
            return;
        }
        for (ClientModule mod : modules.values()) {
            mod.setEnabled(config.isModuleEnabled(mod.getId()));
        }
    }

    public void writeToConfig(WiscConfig config) {
        if (config == null) {
            return;
        }
        for (ClientModule mod : modules.values()) {
            config.setModuleEnabled(mod.getId(), mod.isEnabled());
        }
    }
}
