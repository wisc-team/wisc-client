package com.wisc.client.module;

/**
 * Descriptor and runtime toggle state for a Wisc Client feature module.
 */
public final class ClientModule {
    private final String id;
    private final String displayName;
    private boolean enabled;

    public ClientModule(String id, String displayName, boolean enabled) {
        this.id = id;
        this.displayName = displayName;
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean toggle() {
        this.enabled = !this.enabled;
        return this.enabled;
    }
}
