package com.wisc.client.ui;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ClientModule;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.module.Widget;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.wisc.client.ui.WiscUiMath.*;

/**
 * Modern glass settings menu with Outfit typography, icons, category tabs, and universal search.
 */
public final class GlassMenu {
    public enum Filter {
        ALL("All", null),
        HUD("HUD", ClientModule.Category.HUD),
        COMBAT("Combat", null), GEAR("Gear", null), WORLD("World", null),
        VISUALS("Visuals", null), CHAT("Chat", null), SYSTEM("System", null),
        UTILITY("Utility", ClientModule.Category.UTILITY),
        ENABLED("Active", null);

        private final String label;
        private final ClientModule.Category category;

        Filter(String label, ClientModule.Category category) {
            this.label = label;
            this.category = category;
        }

        public String label() {
            return label;
        }

        boolean matches(ClientModule module) {
            if (this == ENABLED) return module.isEnabled();
            if (category != null) return module.getCategory() == category;
            return this == ALL || this == topic(module.getId());
        }

        static Filter topic(String id) {
            return switch (id) {
                case "cps", "health", "armor", "attack_indicator", "combo", "pvp_stats", "hit_markers", "totem_pops",
                     "damage_direction", "jump_reset", "tnt_timer", "low_health", "potion", "range", "team_directions",
                     "danger_warner", "boss_bar", "crosshair" -> COMBAT;
                case "helmet", "chest", "legs", "feet", "off_hand", "held_item", "durability", "armor_wear", "arrow",
                     "item_counter", "inventory_tracker", "item_search", "gear_warning", "slot_alerts" -> GEAR;
                case "coordinates", "rotation", "direction", "biome", "world", "light_level", "height_limit", "clock",
                     "day_counter", "fdirection", "weather", "waila", "block_break", "target_block", "entity_count" -> WORLD;
                case "motion_blur", "steady_view", "fov_changer", "zoom", "fullbright", "clear_view", "particles", "paper_doll" -> VISUALS;
                case "chat_time", "mentions", "chat_bubbles", "title", "action_bar" -> CHAT;
                case "fps_display", "memory", "system_memory", "cpu_temperature", "battery", "system_cpu", "fps_limit",
                     "dynamic_fps", "ping", "tps", "server_address", "player_count" -> SYSTEM;
                default -> HUD;
            };
        }
    }

    private static final int ROW_HEIGHT = 34;
    private static final int ROW_GAP = 6;
    private static final int ROW_STEP = ROW_HEIGHT + ROW_GAP;
    private static final int MAX_SEARCH_LENGTH = 40;

    private final ModuleRegistry modules;
    private final WiscConfig config;
    private final Path path;
    private final GlassCanvas.Theme theme;
    private final Map<String, String> keyLabels = new LinkedHashMap<>();
    private final Map<String, Float> switchAnim = new LinkedHashMap<>();
    private final Map<String, Float> rowHover = new LinkedHashMap<>();
    private final float[] tabHover = new float[Filter.values().length];
    private float closeHover;
    private float editorHover;
    private float tabPosition;
    private float tabWidth;
    private float scale = 1;

    private final List<ClientModule> filtered = new ArrayList<>();
    private Filter activeFilter = Filter.ALL;
    private String searchQuery = "";
    private boolean searchFocused;

    private Box gridPanel;
    private Box panel = new Box(0, 0, 296, 212);
    private Box closeBox = new Box(0, 0, 24, 24);
    private Box searchBox = new Box(0, 0, 200, 22);
    private Box clearBox = new Box(0, 0, 18, 20);
    private final Box[] tabBoxes = new Box[Filter.values().length];
    private Box listBox = new Box(0, 0, 200, 100);
    private Box editorBox = new Box(0, 0, 100, 24);

    private double scrollOffset;
    private double displayedScrollOffset;
    private int focusIndex = -1; // -1 = none, 0..filtered.size()-1 = rows, filtered.size() = close
    private boolean saveError;
    private boolean hudEditorRequested;
    private long lastFrame;
    private ClientModule selected;
    private List<Choice> choices = List.of();
    private int choiceIndex;
    private int firstChoice;
    private boolean fromEditor;
    private int sortMode;

    private record Choice(String key, String title, List<String> values) {
        Choice(String key, String title, String... values) {
            this(key, title, List.of(values));
        }
    }

    private void openOptions(int index) {
        focusIndex = index;
        configure(filtered.get(index));
    }

    public void editStyle(String id) {
        fromEditor = true;
        configure(modules.get(id));
    }

    private void backToMods() {
        selected = null;
        panel = gridPanel;
        closeBox = gridCloseBox();
        hudEditorRequested = fromEditor;
        fromEditor = false;
    }

    private void configure(ClientModule module) {
        selected = module;
        firstChoice = 0;
        searchFocused = false;
        choiceIndex = 0;
        choices = switch (selected.getId()) {
            case "zoom" -> List.of(new Choice("mode", "Activation", "Hold", "Toggle"),
                    new Choice("factor", "Zoom", "3x", "2x", "4x", "6x", "8x"),
                    new Choice("scroll", "Wheel", "Hotbar", "Fine zoom", "Fast zoom"),
                    new Choice("bars", "Cinema bars", "Off", "Thin", "Wide"));
            case "fullbright" -> List.of(new Choice("notice", "Key notice", "Show", "Hide"));
            case "toggle_sprint" -> List.of(new Choice("trigger", "Sprint", "Always", "Forward only"));
            case "low_health" -> List.of(new Choice("limit", "Hearts", "3", "2", "4", "5"));
            case "hit_markers" -> List.of(new Choice("target", "Targets", "Players", "All living"),
                    new Choice("duration", "Flash", "150 ms", "300 ms"));
            case "item_search" -> List.of(new Choice("match", "Match", "Contains", "Prefix", "Exact"),
                    new Choice("style", "Highlight", "Both", "Matches", "Dim rest"));
            case "slot_alerts" -> List.of(new Choice("watch", "Watch", "Gear", "Stacks", "Both"),
                    new Choice("limit", "Remaining", "10%", "5%", "15%", "25%"));
            case "gear_warning" -> List.of(new Choice("limit", "Remaining", "10%", "5%", "15%", "20%"));
            case "dynamic_fps" -> List.of(new Choice("limit", "FPS cap", "15", "5", "30", "60"));
            case "clear_view" -> List.of(new Choice("hide", "Suppress", "Fire", "Water", "Both"));
            case "particles" -> List.of(new Choice("keep", "Keep", "50%", "25%", "10%", "None"));
            case "chat_time" -> List.of(new Choice("clock", "Clock", "24 hour", "12 hour", "Seconds"));
            case "chat_bubbles" -> List.of(new Choice("duration", "Keep", "5 sec", "3 sec", "8 sec"),
                    new Choice("distance", "Distance", "16 m", "8 m", "32 m"));
            case "motion_blur" -> List.of(new Choice("strength", "Strength", "Light", "Medium", "Strong"));
            case "mentions" -> List.of(new Choice("match", "Match", "Name", "@name"),
                    new Choice("color", "Marker", "Gold", "Aqua", "Green"));
            case "steady_view" -> List.of(new Choice("hide", "Suppress", "Both", "Bobbing", "Hurt tilt"));
            case "fov_changer" -> List.of(new Choice("offset", "Offset", "+10", "+5", "+20", "-5", "-10"));
            case "crosshair" -> List.of(new Choice("shape", "Shape", "Dot", "Cross", "Ring"),
                    new Choice("size", "Size", "Small", "Medium", "Large"),
                    new Choice("ink", "Color", "Accent", "White", "Red", "Aqua"));
            default -> {
                List<Choice> options = new ArrayList<>();
                Widget widget = Widget.find(module.getId());
                if (module.getId().equals("hud")) {
                    options.add(new Choice("brand", "Wisc badge", "Hidden", "Visible"));
                    options.add(new Choice("gap", "Row gap", "Normal", "Tight", "Wide"));
                }
                if (widget != null) options.add(new Choice("detail", widget.option, widget.choices));
                if (module.getId().equals("keystrokes")) options.add(new Choice("keyLayout", "Show", "Keycaps", "Text"));
                if (HudLayout.hasMeter(module.getId())) options.add(new Choice("meter", "Meter", "Show", "Hide"));
                if (widget != Widget.PAPER_DOLL) {
                    String title = module.getId().equals("keystrokes") ? "Text icon" : "Icon";
                    options.add(new Choice("visual", title, "Auto", "None", "Pixel", "Game", "Glyph"));
                }
                options.add(new Choice("scale", "Scale", "75", "100", "125", "150", "175", "200"));
                if (widget == Widget.PAPER_DOLL) {
                    options.add(new Choice("background", "Background", "Clear", "Black", "Slate", "Navy", "Plum", "Pine", "Accent", "White"));
                    options.add(new Choice("opacity", "Opacity", "60%", "20%", "40%", "80%", "100%"));
                    options.add(new Choice("padding", "Padding", "Auto", "Tight", "Roomy"));
                    yield options;
                }
                options.add(new Choice("format", "Display", "Standard",
                        module.getId().equals("sprint_status") ? "Labeled" : "Compact"));
                options.add(new Choice("color", "Text", "Theme", "White", "Accent",
                        "Gold", "Aqua", "Red", "Mint", "Ink"));
                options.add(new Choice("background", "Background", "Clear", "Black", "Slate", "Navy", "Plum", "Pine", "Accent", "White"));
                options.add(new Choice("opacity", "Opacity", "60%", "20%", "40%", "80%", "100%"));
                options.add(new Choice("shadow", "Shadow", "On", "Off"));
                options.add(new Choice("padding", "Padding", "Auto", "Tight", "Roomy"));
                options.add(new Choice("edge", "Accent line", "None", "Accent", "Text"));
                yield options;
            }
        };
        sizeOptions();
    }

    private void sizeOptions() {
        int width = Math.min(366, gridPanel.w);
        // A final option can fit in the margins left by whole grid rows.
        int height = Math.min(gridPanel.h + Math.max(0, 2 * (gridPanel.y - 8)), optionsTop() + choices.size() * 27 + 20);
        panel = new Box(gridPanel.x + (gridPanel.w - width) / 2,
                gridPanel.y + (gridPanel.h - height) / 2, width, height);
        closeBox = new Box(panel.right() - 34, panel.y + 6, 24, 24);
        revealChoice();
    }

    public boolean openFocusedOptions() {
        if (selected != null || focusIndex < 0 || focusIndex >= filtered.size()) return false;
        openOptions(focusIndex);
        return true;
    }

    public boolean optionsOpen() {
        return selected != null;
    }

    private int optionsTop() {
        if (selected.getId().equals(Widget.PAPER_DOLL.id)) return 177;
        if (selected.getId().equals("keystrokes")) return 145;
        return selected.getCategory() == ClientModule.Category.HUD ? 101 : 57;
    }

    private int capacity() {
        return Math.max(1, (panel.h - optionsTop() - 17) / 27);
    }

    private Box optionBox(int index) {
        int width = Math.min(330, panel.w - 30);
        int x = panel.x + (panel.w - width) / 2;
        return new Box(x, panel.y + optionsTop() + (index - firstChoice) * 27, width, 22);
    }

    private Box valueBox(int index, int value) {
        Box row = optionBox(index);
        Choice choice = choices.get(index);
        int count = choice.values.size();
        if (choice.key.equals("factor") && value < 2) value = 1 - value;
        if (choice.key.equals("opacity") && value < 3) value = (value + 2) % 3;
        int width = row.w - (row.w < 255 ? 64 : 78);
        int start = row.right() - width + value * width / count;
        int end = row.right() - width + (value + 1) * width / count;
        return new Box(start, row.y, end - start, row.h);
    }

    private void revealChoice() {
        firstChoice = Math.max(0, Math.min(firstChoice, choices.size() - capacity()));
        if (choiceIndex < firstChoice) firstChoice = choiceIndex;
        if (choiceIndex >= firstChoice + capacity()) firstChoice = choiceIndex - capacity() + 1;
    }

    private boolean isTransparentOpacity(Choice choice) {
        return choice.key.equals("opacity") && config.option(selected.getId(), "background", 8) == 0;
    }

    private void changeOption(int index, int direction) {
        Choice choice = choices.get(index);
        String id = selected.getId();
        if (isTransparentOpacity(choice)) return;
        int size = choice.values.size();
        int previous = config.option(id, choice.key, size);
        config.setOption(id, choice.key, Math.floorMod(previous + direction, size));
        try {
            config.save(path);
            saveError = false;
        } catch (IOException ex) {
            config.setOption(id, choice.key, previous);
            saveError = true;
        }
    }

    private void renderOptions(GlassCanvas c, int mx, int my) {
        c.icon(21, panel.x + 12, panel.y + 11, 14, theme.text());
        c.text(fromEditor ? "Layout" : "Mods", panel.x + 29, panel.y + 13, theme.text());
        c.modIcon(selected.getId(), panel.x + 79, panel.y + 10, 16);
        c.centerTitle(selected.getDisplayName(), panel.x + 101, panel.y + 18, theme.text());
        String id = selected.getId();
        boolean hud = selected.getCategory() == ClientModule.Category.HUD;
        Box content = optionBox(firstChoice);
        c.text(fitText(c, selected.getDescription(), content.w), content.x, panel.y + 35, theme.muted());
        if (hud) {
            var row = HudLayout.measure(c, config, theme, id, HudLayout.sample(config, id), content.w);
            int center = (optionsTop() + 47) / 2;
            if (id.equals("hud") && config.option(id,"brand",2) == 0) {
                c.centerText("Wisc badge hidden", content.x, panel.y + center, theme.muted());
            } else row.at(panel.x + (panel.w - row.w()) / 2, panel.y + center - row.h() / 2).draw(c);
        }
        String hint = "";
        for (int i = firstChoice; i < Math.min(choices.size(), firstChoice + capacity()); i++) {
            Choice choice = choices.get(i);
            Box b = optionBox(i);
            int value = config.option(id, choice.key, choice.values.size());
            boolean palette = hud && (choice.key.equals("color") || choice.key.equals("background"));
            boolean background = choice.key.equals("background");
            c.text(choice.key.equals("scale") ? "Scale (%)" : choice.title, b.x, b.y + 6, theme.text());
            if (isTransparentOpacity(choice)) {
                c.text("Transparent", valueBox(i, 1).x + 5, b.y + 6, theme.muted());
                continue;
            }
            if (!palette) {
                Box start = valueBox(i, choice.key.equals("factor") || choice.key.equals("opacity") ? 1 : 0);
                c.panel(start.x, b.y, b.right() - start.x, b.h, 6, withAlpha(theme.surface(), 0.56F), false);
            }
            for (int j = 0; j < choice.values.size(); j++) {
                Box part = valueBox(i, j);
                boolean active = j == value, over = part.contains(mx, my);
                String label = choice.values.get(j);
                if (palette) {
                    int left = part.x + part.w / 2 - 9;
                    int color = HudLayout.swatch(theme, id, background, j);
                    if (background && j == 0) {
                        for (int k = 0; k < 16; k++) c.fill(left + 1 + k % 4 * 4, part.y + 3 + k / 4 * 4,
                                4, 4, (k + k / 4) % 2 == 0 ? 0xFF72767A : 0xFFC3C6CA);
                    } else c.panel(left + 1, part.y + 3, 16, 16, 5, color, false);
                    if (active || over) c.panel(left - 2, part.y, 22, 22, 7, active ? theme.text() : theme.muted(), true);
                    if (over || (i == choiceIndex && active && hint.isEmpty())) hint = choice.title + "  /  " + label;
                } else {
                    if (active || over) c.panel(part.x + 1, part.y + 1, part.w - 2, part.h - 2, 5,
                            active ? withAlpha(theme.accent(), 0.25F) : withAlpha(theme.text(), 0.13F), false);
                    label = fitText(c, label, part.w - 3);
                    if (over) hint = switch (choice.key) {
                        case "visual" -> switch (j) {
                            case 0 -> "Choose the default icon for this widget";
                            case 1 -> "Hide the icon";
                            case 2 -> "Use the pixel art from the mods menu";
                            case 3 -> "Use a game icon when available, else pixel art";
                            default -> "Use a symbol from Minecraft's font";
                        };
                        case "scale" -> "Resize this widget to " + label + "%";
                        case "brand" -> "Only affects the Wisc name and rabbit";
                        default -> choice.title + "  /  " + choice.values.get(j);
                    };
                    c.text(label, part.x + (part.w - c.textWidth(label)) / 2, part.y + 6,
                            active ? theme.text() : theme.muted());
                }
            }
            if (choiceIndex == i) c.fill(b.x - 5, b.y + 5, 2, 11, theme.focus());
        }
        if (choices.size() > capacity()) {
            int track = capacity() * 27;
            c.fill(panel.right() - 8, optionBox(firstChoice).y + firstChoice * track / choices.size(),
                    2, track * capacity() / choices.size(), theme.muted());
            if (hint.isEmpty()) hint = "Scroll for more settings";
        }
        c.text(saveError ? "Could not save" : fitText(c, hint, panel.w - 30), panel.x + 15, panel.bottom() - 16,
                saveError ? 0xFFFF9D99 : theme.muted());
    }

    private record Box(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }

        int right() {
            return x + w;
        }

        int bottom() {
            return y + h;
        }

        int middle() {
            return y + h / 2;
        }
    }

    public GlassMenu(ModuleRegistry modules, WiscConfig config, Path path,
                     String hudKey, String zoomKey, String lightKey) {
        this.modules = modules;
        this.config = config;
        this.path = path;
        this.theme = new GlassCanvas.Theme(config);

        putKey("hud", hudKey, false);
        putKey("zoom", zoomKey, true);
        putKey("fullbright", lightKey, false);

        for (ClientModule mod : modules.all()) {
            switchAnim.put(mod.getId(), mod.isEnabled() ? 1.0F : 0.0F);
            rowHover.put(mod.getId(), 0.0F);
        }
        rebuildFiltered();
    }

    private void putKey(String id, String label, boolean hold) {
        String clean = sanitizeKey(label);
        if (!clean.isEmpty()) {
            keyLabels.put(id, hold ? "Hold  " + clean : clean);
        }
    }

    private static String sanitizeKey(String label) {
        if (label == null) return "";
        String trimmed = label.trim();
        if (trimmed.isEmpty() || trimmed.length() > 14) return "";
        return trimmed.chars().allMatch(c -> c >= 32 && c <= 126) ? trimmed : "";
    }

    /** Keep menu pixels crisp at high GUI scales; HUD editing stays in game coordinates. */
    public void resize(int width, int height, int guiScale) {
        int density = Math.min(guiScale, Math.max(2, height * guiScale / 480));
        scale = (float) density / guiScale;
        width = Math.round(width / scale);
        height = Math.round(height / scale);
        int w = Math.min(522, width - 24);
        boolean narrow = w < 482;
        int header = narrow ? 96 : 76;
        int chrome = header + 28;
        int available = Math.max(1, (height - Math.max(16, height / 6) - chrome + ROW_GAP) / ROW_STEP);
        int h = Math.min(height - 16, chrome + Math.min(7, available) * ROW_STEP - ROW_GAP);
        int left = (width - w) / 2;
        int top = (height - h) / 2;
        gridPanel = panel = new Box(left, top, w, h);
        closeBox = gridCloseBox();
        editorBox = new Box(closeBox.x - 5 - 76, top + 11, 76, 24);
        int searchWidth = Math.min(200, w - 207);
        searchBox = new Box(editorBox.x - 7 - searchWidth, top + 11, searchWidth, 24);
        clearBox = new Box(searchBox.right() - 20, searchBox.middle() - 10, 18, 20);
        Filter[] tabs = Filter.values();
        int perRow = narrow ? 5 : tabs.length;
        for (int start = 0; start < tabs.length; start += perRow) {
            int tabX = left + 14, spare = w - 28;
            for (int i = start; i < start + perRow; i++) spare -= tabs[i].label.length() * 6;
            for (int i = start; i < start + perRow; i++) {
                int tw = tabs[i].label.length() * 6 + spare / perRow;
                tabBoxes[i] = new Box(tabX, top + 43 + start / perRow * 23, tw - 2, 21);
                tabX += tw;
            }
        }
        listBox = new Box(left + 14, top + header, w - 28, h - chrome);
        clampScroll();
        if (selected != null) sizeOptions();
        ensureFocusVisible();
        Box tab = tabBoxes[activeFilter.ordinal()];
        tabWidth = tab.w;
        tabPosition = tab.x;
    }

    public void resize(int width, int height) {
        resize(width, height, 1);
    }

    public float scale() { return scale; }

    private Box gridCloseBox() {
        return new Box(gridPanel.right() - 34, gridPanel.y + 11, 24, 24);
    }

    private void rebuildFiltered() {
        filtered.clear();
        String needle = searchQuery.trim().toLowerCase(Locale.ROOT);
        for (ClientModule mod : modules.all()) {
            if (!activeFilter.matches(mod)) {
                continue;
            }
            if (!needle.isEmpty() && !matchesSearch(mod, needle)) {
                continue;
            }
            filtered.add(mod);
        }
        if (sortMode == 0) filtered.sort(java.util.Comparator.comparing(this::pinned).reversed());
        if (sortMode == 1) filtered.sort(java.util.Comparator.comparing(ClientModule::getDisplayName,
                String.CASE_INSENSITIVE_ORDER));
        if (sortMode == 2) filtered.sort(java.util.Comparator.comparing(ClientModule::isEnabled).reversed());
        if (focusIndex >= filtered.size()) {
            focusIndex = filtered.isEmpty() ? -1 : filtered.size() - 1;
        }
        clampScroll();
    }

    private boolean matchesSearch(ClientModule mod, String needle) {
        if (mod.getDisplayName().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (mod.getDescription().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (mod.getCategory().label().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (mod.getId().toLowerCase(Locale.ROOT).contains(needle)) return true;
        String key = keyLabels.get(mod.getId());
        return key != null && key.toLowerCase(Locale.ROOT).contains(needle);
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public Filter getActiveFilter() {
        return activeFilter;
    }

    public List<ClientModule> getFilteredModules() {
        return List.copyOf(filtered);
    }

    public boolean isSearchFocused() {
        return searchFocused;
    }

    public boolean consumeHudEditorRequest() {
        boolean requested = hudEditorRequested;
        hudEditorRequested = false;
        return requested;
    }

    public void focusSearch() {
        searchFocused = true;
        focusIndex = -1;
    }

    public void browseWidgets() {
        setSearchQuery("");
        setFilter(Filter.HUD);
        focusSearch();
        displayedScrollOffset = scrollOffset = 0;
    }

    public void setFilter(Filter filter) {
        if (filter == null || filter == activeFilter) return;
        activeFilter = filter;
        displayedScrollOffset = scrollOffset = 0;
        focusIndex = -1;
        rebuildFiltered();
    }

    public void setSearchQuery(String query) {
        String next = query == null ? "" : query;
        if (next.length() > MAX_SEARCH_LENGTH) {
            next = next.substring(0, MAX_SEARCH_LENGTH);
        }
        if (!next.equals(searchQuery)) {
            searchQuery = next;
            displayedScrollOffset = scrollOffset = 0;
            rebuildFiltered();
        }
    }

    public boolean typeChar(char ch) {
        if (selected != null) return true;
        if (!searchFocused && ch == '/') {
            focusSearch();
            return true;
        }
        if (ch < 32 || ch == 127) {
            return false;
        }
        if (!searchFocused) {
            if (!Character.isLetterOrDigit(ch)) {
                return false;
            }
            focusSearch();
        }
        if (searchQuery.length() < MAX_SEARCH_LENGTH) {
            setSearchQuery(searchQuery + ch);
        }
        return true;
    }

    public boolean backspace() {
        if (!searchFocused || searchQuery.isEmpty()) {
            return false;
        }
        setSearchQuery(searchQuery.substring(0, searchQuery.length() - 1));
        return true;
    }

    /** Returns true if Escape was consumed by clearing the search bar instead of closing the screen. */
    public boolean handleEscape() {
        if (selected != null) {
            backToMods();
            return true;
        }
        if (searchFocused && !searchQuery.isEmpty()) {
            setSearchQuery("");
            return true;
        }
        if (searchFocused) {
            searchFocused = false;
            return false;
        }
        return false;
    }

    public void scroll(double deltaY) {
        if (selected != null) {
            if (deltaY == 0) return;
            firstChoice = Math.max(0, Math.min(choices.size() - capacity(), firstChoice + (deltaY < 0 ? 1 : -1)));
            choiceIndex = Math.max(firstChoice, Math.min(choiceIndex, firstChoice + capacity() - 1));
            if (isTransparentOpacity(choices.get(choiceIndex))) {
                choiceIndex += choiceIndex == firstChoice ? 1 : -1;
            }
            return;
        }
        int maxScroll = maxScroll();
        if (maxScroll <= 0) {
            scrollOffset = 0;
            return;
        }
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - deltaY * ROW_STEP));
    }

    private int maxScroll() {
        int contentRows = (filtered.size() + columnCount() - 1) / columnCount();
        int contentHeight = contentRows == 0 ? 0 : contentRows * ROW_STEP - ROW_GAP;
        return Math.max(0, contentHeight - listBox.h);
    }

    private int columnCount() {
        return Math.max(1, Math.min(3, (listBox.w + ROW_GAP) / (130 + ROW_GAP)));
    }

    private void clampScroll() {
        int max = maxScroll();
        if (scrollOffset < 0) scrollOffset = 0;
        if (scrollOffset > max) scrollOffset = max;
        displayedScrollOffset = Math.min(displayedScrollOffset, max);
    }

    public void moveFocus(boolean reverse) {
        if (selected != null) {
            do {
                choiceIndex = Math.floorMod(choiceIndex + (reverse ? -1 : 1), choices.size());
            } while (isTransparentOpacity(choices.get(choiceIndex)));
            revealChoice();
            return;
        }
        searchFocused = false;
        int total = filtered.size() + 2;
        if (focusIndex < 0 && reverse) {
            focusIndex = 0;
        }
        focusIndex = Math.floorMod(focusIndex + (reverse ? -1 : 1), total);
        ensureFocusVisible();
    }

    private void ensureFocusVisible() {
        if (focusIndex < 0 || focusIndex >= filtered.size()) return;
        int itemTop = focusIndex / columnCount() * ROW_STEP;
        int itemBottom = itemTop + ROW_HEIGHT;
        if (itemTop < scrollOffset) {
            scrollOffset = itemTop;
        } else if (itemBottom > scrollOffset + listBox.h) {
            scrollOffset = itemBottom - listBox.h;
        }
        clampScroll();
    }

    private boolean pinned(ClientModule mod) {
        return config.option(mod.getId(), "pinned", 2) == 1;
    }

    /** Pinning changes default menu order only, never registry or HUD order. */
    public boolean pinAt(double x, double y) {
        x /= scale;
        y /= scale;
        if (selected != null || !listBox.contains(x, y)) return false;
        int index = hitRow(x, y);
        if (index < 0) return false;
        ClientModule mod = filtered.get(index);
        int previous = pinned(mod) ? 1 : 0;
        config.setOption(mod.getId(), "pinned", 1 - previous);
        try {
            config.save(path);
            saveError = false;
            searchFocused = false;
            rebuildFiltered();
            focusIndex = filtered.indexOf(mod);
            ensureFocusVisible();
        } catch (IOException ex) {
            config.setOption(mod.getId(), "pinned", previous);
            saveError = true;
        }
        return true;
    }

    public boolean click(double x, double y) {
        x /= scale;
        y /= scale;
        if (closeBox.contains(x, y)) {
            if (fromEditor) { backToMods(); return false; }
            return true;
        }
        if (selected != null) {
            if (new Box(panel.x + 7, panel.y + 6, 65, 28).contains(x, y)) backToMods();
            else for (int i = firstChoice; i < Math.min(choices.size(), firstChoice + capacity()); i++) {
                if (optionBox(i).contains(x, y) && !isTransparentOpacity(choices.get(i))) {
                    choiceIndex = i;
                    Choice choice = choices.get(i);
                    int current = config.option(selected.getId(), choice.key, choice.values.size());
                    for (int value = 0; value < choice.values.size(); value++) {
                        if (valueBox(i, value).contains(x, y)) changeOption(i, value - current);
                    }
                    break;
                }
            }
            return false;
        }
        if (sortBox().contains(x, y)) {
            sortMode = (sortMode + 1) % 3;
            focusIndex = -1;
            displayedScrollOffset = scrollOffset = 0;
            rebuildFiltered();
            return false;
        }
        if (searchBox.contains(x, y)) {
            searchFocused = true;
            focusIndex = -1;
            if (!searchQuery.isEmpty() && clearBox.contains(x, y)) {
                setSearchQuery("");
            }
            return false;
        }
        if (editorBox.contains(x, y)) {
            searchFocused = false;
            hudEditorRequested = true;
            return false;
        }
        searchFocused = false;
        for (int i = 0; i < tabBoxes.length; i++) {
            if (tabBoxes[i] != null && tabBoxes[i].contains(x, y)) {
                setFilter(Filter.values()[i]);
                return false;
            }
        }
        if (listBox.contains(x, y)) {
            int rowIndex = hitRow(x, y);
            if (rowIndex >= 0) {
                focusIndex = rowIndex;
                if (switchBox(card(rowIndex)).contains(x, y)) toggleModule(filtered.get(rowIndex));
                else openOptions(rowIndex);
            }
        }
        return false;
    }

    private Box sortBox() { return new Box(listBox.right() - 78, gridPanel.bottom() - 25, 78, 22); }

    private Box switchBox(Box card) {
        return new Box(card.right() - 37, card.y, 37, card.h);
    }

    private Box card(int index) {
        int columns = columnCount();
        int span = listBox.w + ROW_GAP;
        int col = index % columns;
        int x = listBox.x + col * span / columns;
        int width = listBox.x + (col + 1) * span / columns - ROW_GAP - x;
        int y = listBox.y + index / columns * ROW_STEP - (int) Math.round(displayedScrollOffset);
        return new Box(x, y, width, ROW_HEIGHT);
    }

    private int hitRow(double x, double y) {
        for (int i = 0; i < filtered.size(); i++) {
            if (card(i).contains(x, y)) return i;
        }
        return -1;
    }

    public boolean select() {
        if (selected != null) {
            changeOption(choiceIndex, 1);
            return false;
        }
        if (searchFocused && !searchQuery.isBlank() && !filtered.isEmpty()) {
            openOptions(0);
            return false;
        }
        if (focusIndex == filtered.size()) {
            return true;
        }
        if (focusIndex == filtered.size() + 1) {
            hudEditorRequested = true;
            return false;
        }
        if (focusIndex >= 0 && focusIndex < filtered.size()) {
            toggleModule(filtered.get(focusIndex));
        }
        return false;
    }

    private void toggleModule(ClientModule mod) {
        saveError = !modules.toggleAndSave(mod.getId(), config, path);
        if (saveError) return;
        if (activeFilter == Filter.ENABLED || sortMode == 2) {
            rebuildFiltered();
            if (sortMode == 2) focusIndex = filtered.indexOf(mod);
            ensureFocusVisible();
        }
    }

    private float animate(float current, boolean targetOn, float dt) {
        float target = targetOn ? 1.0F : 0.0F;
        return theme.still() || current == target ? target : approach(current, target, dt, 24);
    }

    public void render(GlassCanvas c, int mx, int my, long now) {
        mx = (int) Math.floor(mx / scale);
        my = (int) Math.floor(my / scale);
        float dt = lastFrame == 0 ? 0.016F : Math.min(0.08F, Math.max(0.0F, (now - lastFrame) / 1_000_000_000F));
        lastFrame = now;
        displayedScrollOffset = theme.still() ? scrollOffset
                : approach((float) displayedScrollOffset, (float) scrollOffset, dt, 16.0F);

        int x = panel.x, y = panel.y, w = panel.w, h = panel.h;
        int r = theme.radius();

        // Preserve the blurred world's color even with high-opacity launcher themes.
        for (int spread = 5; spread >= 1; spread -= 2) {
            c.panel(x - spread, y + 2 - spread, w + 2 * spread, h + 2 * spread,
                    r + spread, 0x08000000, false);
        }
        int surface = theme.surface();
        float opacity = (surface >>> 24) / 255F;
        int glass = withAlpha(surface | 0xFF000000, Math.min(0.70F, opacity));
        c.panel(x, y, w, h, r, glass, false);
        c.blit(x, y, w, h, 2, 160, 216, 60, 0x43DFEEFF);

        if (selected == null) {
            c.icon(22, x + 14, searchBox.middle() - 11, 22, theme.text());
            c.centerTitle("Wisc", x + 42, searchBox.middle(), theme.text());
        }
        boolean overClose = closeBox.contains(mx, my);
        closeHover = animate(closeHover, overClose, dt);
        if (closeHover > 0) {
            c.panel(closeBox.x, closeBox.y, closeBox.w, closeBox.h, Math.max(4, r / 2),
                    withAlpha(mix(theme.hover(), theme.text(), 0.12F), 0.52F * closeHover), false);
        }
        if (selected == null && focusIndex == filtered.size()) {
            c.panel(closeBox.x, closeBox.y, closeBox.w, closeBox.h, Math.max(4, r / 2), theme.focus(), true);
        }
        c.icon(5, closeBox.x + 4, closeBox.y + 4, 16, mix(theme.muted(), theme.text(), closeHover));

        if (selected != null) {
            renderOptions(c, mx, my);
            return;
        }
        // Search bar
        renderSearchBar(c, mx, my, r);

        renderTabs(c, mx, my, dt);

        // Scrollable module list
        renderList(c, mx, my, dt, r);

        editorHover = animate(editorHover, editorBox.contains(mx, my), dt);
        int editorColor = mix(theme.text(), theme.accent(), editorHover * 0.16F);
        c.panel(editorBox.x, editorBox.y, editorBox.w, editorBox.h, 7,
                withAlpha(theme.text(), 0.09F + 0.09F * editorHover), false);
        if (focusIndex == filtered.size() + 1) {
            c.panel(editorBox.x, editorBox.y, editorBox.w, editorBox.h, 6, theme.focus(), true);
        }
        String label = "Edit HUD";
        int labelX = editorBox.x + (editorBox.w - c.textWidth(label) + 18) / 2;
        c.icon(20, labelX - 18, editorBox.middle() - 7, 14, editorColor);
        c.centerText(label, labelX, editorBox.middle(), editorColor);

        int hovered = listBox.contains(mx, my) ? hitRow(mx, my) : -1;
        int detailIndex = hovered >= 0 ? hovered : focusIndex;
        String detail = searchFocused && !searchQuery.isBlank() && !filtered.isEmpty()
                ? "Enter to open " + filtered.get(0).getDisplayName() : "Click to edit   /   Right-click to pin";
        if (detailIndex >= 0 && detailIndex < filtered.size()) {
            ClientModule mod = filtered.get(detailIndex);
            detail = mod.getDescription();
            if (keyLabels.containsKey(mod.getId())) {
                String key = keyLabels.get(mod.getId());
                if (mod.getId().equals("zoom") && config.option("zoom", "mode", 2) == 1) {
                    key = key.replace("Hold  ", "Toggle  ");
                }
                detail += "   /   " + key;
            }
            if (pinned(mod)) detail = "Pinned   /   " + detail;
            if (hovered >= 0 && switchBox(card(hovered)).contains(mx, my)) {
                detail = (mod.isEnabled() ? "Disable " : "Enable ") + mod.getDisplayName();
            }
            if (mod.getCategory() == ClientModule.Category.HUD && !modules.isEnabled("hud")
                    && !mod.getId().equals("hud")) detail = "HUD off   /   " + detail;
        }
        if (saveError) detail = "Could not save";
        String sort = switch (sortMode) { case 1 -> "A to Z"; case 2 -> "Active first"; default -> "Default"; };
        int sortX = listBox.right() - c.textWidth(sort) - 1;
        int sortColor = sortBox().contains(mx, my) ? theme.text() : theme.muted();
        c.icon(28, sortX - 17, sortBox().middle() - 7, 14, sortColor);
        c.centerText(sort, sortX, sortBox().middle(), sortColor);
        int footer = panel.bottom() - 14;
        if (sortBox().contains(mx, my)) detail = "Click to change sort order";
        c.centerText(fitText(c, detail, listBox.w - 83), listBox.x + 2, footer,
                saveError ? 0xFFFF9D99 : theme.muted());
    }

    private void renderSearchBar(GlassCanvas c, int mx, int my, int r) {
        int sr = Math.max(5, r / 2);
        int bg = withAlpha(theme.surface(), searchFocused ? 0.66F : searchBox.contains(mx, my) ? 0.48F : 0.34F);
        c.panel(searchBox.x, searchBox.y, searchBox.w, searchBox.h, sr, bg, false);
        if (searchFocused) c.panel(searchBox.x, searchBox.y, searchBox.w, searchBox.h, sr,
                withAlpha(theme.focus(), 0.62F), true);

        int textX = searchBox.x + 25;
        int textY = searchBox.middle() - 5;
        c.icon(12, searchBox.x + 7, searchBox.middle() - 7, 14,
                mix(withAlpha(theme.text(), 0.76F), theme.accent(), searchFocused ? 0.18F : 0.0F));
        if (searchQuery.isEmpty()) {
            c.text(searchBox.w >= 140 ? "Search mods" : "Search", textX, textY, theme.muted());
            if (!searchFocused && searchBox.w >= 140) {
                c.panel(searchBox.right() - 21, searchBox.middle() - 8, 16, 16, 4,
                        withAlpha(theme.text(), 0.10F), false);
                c.centerText("/", searchBox.right() - 13 - c.textWidth("/") / 2, searchBox.middle(), theme.text());
            }
        } else {
            String visible = searchQuery;
            while (!visible.isEmpty() && c.textWidth(visible) > clearBox.x - textX - 4) {
                visible = visible.substring(1);
            }
            c.text(visible, textX, textY, theme.text());
            if (searchFocused && ((System.nanoTime() / 500_000_000L) % 2L == 0L)) {
                int cursorX = textX + c.textWidth(visible);
                if (cursorX < clearBox.x - 2) {
                    c.fill(cursorX + 1, searchBox.middle() - 6, 1, 12, theme.accent());
                }
            }
            boolean overClear = clearBox.contains(mx, my);
            c.icon(5, clearBox.x + 2, clearBox.y + 3, 14,
                    overClear ? theme.text() : withAlpha(theme.muted(), 0.80F));
        }
    }

    private void renderTabs(GlassCanvas c, int mx, int my, float dt) {

        Box selected = tabBoxes[activeFilter.ordinal()];
        int target = selected.x;
        tabPosition = theme.still() ? target : approach(tabPosition, target, dt, 22);
        tabWidth = theme.still() ? selected.w : approach(tabWidth, selected.w, dt, 22);
        c.panel(Math.round(tabPosition), selected.y, Math.round(tabWidth), selected.h, 7,
                withAlpha(theme.accent(), 0.26F), false);
        Filter[] filters = Filter.values();
        for (int i = 0; i < filters.length; i++) {
            Box tb = tabBoxes[i];
            if (tb == null) continue;
            boolean active = filters[i] == activeFilter;
            boolean hovered = tb.contains(mx, my);
            tabHover[i] = animate(tabHover[i], hovered, dt);

            String label = filters[i].label();
            int tx = tb.x + (tb.w - c.textWidth(label)) / 2;
            int ink = active ? theme.text() : mix(theme.muted(), theme.text(), tabHover[i] * 0.8F);
            c.centerText(label, tx, tb.middle(), ink);
        }
    }

    private void renderList(GlassCanvas c, int mx, int my, float dt, int r) {
        if (filtered.isEmpty()) {
            String empty = searchQuery.isEmpty()
                    ? "No mods in this category"
                    : "No mods match \"" + searchQuery + "\"";
            empty = fitText(c, empty, listBox.w - 12);
            int tx = listBox.x + Math.max(0, (listBox.w - c.textWidth(empty)) / 2);
            c.text(empty, tx, listBox.y + 24, withAlpha(theme.muted(), 0.80F));
            return;
        }

        int maxScroll = maxScroll();
        int columns = columnCount();
        int pointedRow = listBox.contains(mx, my) ? hitRow(mx, my) : -1;
        boolean hudMasterOn = modules.isEnabled("hud");
        int rowRadius = Math.max(5, r / 2);

        c.pushClip(listBox.x, listBox.y, listBox.w, listBox.h);
        for (int i = 0; i < filtered.size(); i++) {
            ClientModule mod = filtered.get(i);
            Box bounds = card(i);
            int cardX = bounds.x, ry = bounds.y, rowW = bounds.w;
            if (bounds.bottom() <= listBox.y || ry >= listBox.bottom()) {
                continue;
            }
            String id = mod.getId();
            float over = animate(rowHover.getOrDefault(id, 0.0F), pointedRow == i, dt);
            rowHover.put(id, over);

            float on = animate(switchAnim.get(id), mod.isEnabled(), dt);
            switchAnim.put(id, on);
            boolean focused = focusIndex == i;
            float highlight = Math.max(over, focused ? 0.80F : 0F);
            int frost = mix(theme.text(), theme.accent(), 0.24F * on);
            c.panel(cardX, ry, rowW, ROW_HEIGHT, rowRadius,
                    withAlpha(frost, 0.085F + on * 0.035F + highlight * 0.09F), false);
            boolean dimmed = mod.getCategory() == ClientModule.Category.HUD && !id.equals("hud") && !hudMasterOn;
            int middle = bounds.middle();
            int iconX = cardX + (rowW < 145 ? 7 : 10);
            int nameX = iconX + (rowW < 145 ? 21 : 25);
            Box toggle = switchBox(bounds);
            if (focused) c.panel(iconX - 3, middle - 11, 22, 22, 6, withAlpha(theme.focus(), 0.42F), false);
            c.modIcon(id, iconX, middle - 8, 16);
            if (pinned(mod)) c.blit(iconX + 13, middle - 12, 5, 5, 82, 2, 32, 32, theme.accent());
            c.centerText(fitText(c, mod.getDisplayName(), toggle.x - nameX), nameX, middle - 6,
                    dimmed ? theme.muted() : theme.text());
            String description = switch (id) {
                case "hud" -> "Show all widgets";
                case "speed" -> "Travel speed";
                case "health" -> "Health points";
                case "armor" -> "Armor points";
                case "cps" -> "Clicks per sec";
                case "range" -> "Target distance";
                case "motion_blur" -> "Blur on turns";
                case "chat_bubbles" -> "Overhead chat";
                case "attack_indicator" -> "Melee cooldown";
                case "waila" -> "Target name";
                case "afk_timer" -> "Time idle";
                case "tps" -> "Server tick rate";
                case "rotation" -> "Yaw and pitch";
                case "item_search" -> "Find with Ctrl+F";
                case "player_count" -> "Players online";
                case "inventory_tracker" -> "Free or used slots";
                case "slot_alerts" -> "Low stacks & wear";
                case "gear_warning" -> "Low durability";
                case "dynamic_fps" -> "Background cap";
                case "jump_reset" -> "Jump after hit";
                case "paper_doll" -> "3D character";
                case "steady_view" -> "Reduce shake";
                case "saturation" -> "Food reserve";
                case "air" -> "Breath left";
                case "low_health" -> "Heart warning";
                case "armor_wear" -> "Gear durability";
                case "memory" -> "Java heap usage";
                case "ping" -> "Server latency";
                case "block_break" -> "Mining progress";
                case "danger_warner" -> "Hostile mobs";
                case "potion" -> "Effect timers";
                case "scoreboard" -> "Sidebar score";
                case "off_hand", "helmet", "chest", "legs", "feet" -> "Item and wear";
                case "chat_time" -> "Time on messages";
                case "mentions" -> "Name highlights";
                default -> mod.getDescription();
            };
            int max = (int) ((toggle.x - nameX) / .75F);
            c.caption(fitText(c, description, max), nameX, middle + 2, withAlpha(theme.text(), .72F));
            boolean overSwitch = pointedRow == i && toggle.contains(mx, my);
            int track = mix(withAlpha(theme.text(), overSwitch ? 0.36F : 0.20F), theme.accent(), on);
            c.toggle(toggle.x + 5, middle, on, track, mix(theme.text(), theme.accentText(), on));
        }
        c.popClip();

        // Subtle floating scrollbar thumb when content overflows
        if (maxScroll > 0) {
            int trackX = listBox.right() + 6;
            int totalH = ((filtered.size() + columns - 1) / columns) * ROW_STEP - ROW_GAP;
            int thumbH = Math.max(18, Math.round((float) listBox.h * listBox.h / totalH));
            int thumbY = listBox.y + Math.round((float) ((listBox.h - thumbH) * (displayedScrollOffset / maxScroll)));
            c.fill(trackX, thumbY, 2, thumbH, withAlpha(theme.muted(), 0.42F));
        }
    }

    private static String fitText(GlassCanvas canvas, String text, int maxWidth) {
        String visible = text == null ? "" : text;
        if (canvas.textWidth(visible) <= maxWidth) return visible;
        int budget = maxWidth - canvas.textWidth("...");
        while (!visible.isEmpty() && canvas.textWidth(visible) > budget) {
            visible = visible.substring(0, visible.length() - 1);
        }
        return visible + "...";
    }
}
