package com.wisc.client.module;

import com.wisc.client.config.WiscConfig;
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
        register(new ClientModule("hud", "Wisc HUD", true));
        register(new ClientModule("fps_display", "FPS Counter", true));
        register(new ClientModule("coordinates", "Coordinates", true));
        register(new ClientModule("zoom", "Zoom", true));
        register(new ClientModule("fullbright", "Fullbright", false));
        register(new ClientModule("freelook", "Freelook", false));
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
