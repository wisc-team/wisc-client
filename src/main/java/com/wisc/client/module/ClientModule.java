package com.wisc.client.module;

/**
 * Descriptor and runtime toggle state for a Wisc Client feature module.
 */
public final class ClientModule {
    public enum Category {
        HUD("HUD"),
        UTILITY("Utility");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final String id;
    private final String displayName;
    private final String description;
    private final Category category;
    private final int iconIndex;
    private boolean enabled;

    public ClientModule(String id, String displayName, boolean enabled) {
        this(id, displayName, "", Category.UTILITY, 0, enabled);
    }

    public ClientModule(String id, String displayName, String description, Category category, boolean enabled) {
        this(id, displayName, description, category, 0, enabled);
    }

    public ClientModule(String id, String displayName, String description, Category category, int iconIndex, boolean enabled) {
        this.id = id;
        this.displayName = displayName;
        this.description = description == null ? "" : description;
        this.category = category == null ? Category.UTILITY : category;
        this.iconIndex = Math.max(0, Math.min(28, iconIndex));
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public int getIconIndex() {
        return iconIndex;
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
