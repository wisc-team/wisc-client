# Wisc Client reference

Wisc Client runs on the Minecraft client with Fabric Loader. See the
[build guide](../README.md) and [version brackets](../brackets.json) for
configured targets. A declared range describes the intended compatibility.

## Controls and defaults

The Fabric API integration registers the HUD and key controls when available.
Without Fabric API, the entrypoint skips this registration.

| Feature | Module ID | Default | Control |
| --- | --- | --- | --- |
| Settings | — | Available with the hooks | Right Control / Pause Menu |
| Wisc HUD | `hud` | On | Right Shift |
| FPS counter | `fps_display` | On | Settings |
| Coordinates | `coordinates` | On | Settings |
| Direction | `direction` | Off | Settings |
| Biome | `biome` | Off | Settings |
| Game Clock | `clock` | Off | Settings |
| Speed | `speed` | Off | Settings |
| Ping | `ping` | Off | Settings |
| Health | `health` | Off | Settings |
| Armor | `armor` | Off | Settings |
| Food | `food` | Off | Settings |
| Day Counter | `day_counter` | Off | Settings |
| Keystrokes | `keystrokes` | Off | Settings |
| Sprint status | `sprint_status` | Off | Settings |
| Durability | `durability` | Off | Settings |
| Held item | `held_item` | Off | Settings |
| Armor wear | `armor_wear` | Off | Settings |
| Memory use | `memory` | Off | Settings |
| Zoom | `zoom` | On | Hold C |
| Fullbright | `fullbright` | Off | B |
| Toggle Sprint | `toggle_sprint` | Off | Settings |
| Freelook | `freelook` | Unavailable | None |

## Additional widgets and utilities

All 51 additional HUD cards and 15 additional utilities start **off**. Search for a name below and click its switch. The [widget catalog](../src/main/java/com/wisc/client/module/Widget.java) lists IDs, choices and previews. IDs use the lowercase enum name, for example `light_level`.

| HUD cards | What to try |
| --- | --- |
| CPS, Rotation, F-direction | Count either mouse button or both in a rolling second. Show yaw, pitch, the facing axis or the debug quadrant. |
| Light level, Height limit, Dimension, Weather | Inspect block and sky light, build limits, the dimension ID and current in-game rain or thunder. |
| Target block, Waila, Reach, Block break, TNT timer | Aim at a block or entity. Get the position, face, name or distance to the hit point. Mining reports crack stages. Aim at primed TNT for its fuse. |
| Player count, Server info, Entities, Server TPS | Compare the player list with loaded entities. Server info hides the address until selected. TPS is estimated from world time updates; network delays affect it and stale readings disappear. |
| Local clock, Date, Playtime, AFK timer, Stopwatch | Choose calendar and clock formats. Session and idle timers use elapsed real time. **Stopwatch** starts unbound. Set a shortcut in Minecraft Controls, then press it to start, pause and reset in sequence. Minecraft 26.4.x profiles with the old unbound value are corrected automatically. |
| Saturation, Potions, Experience, Oxygen, Attack charge | Inspect food saturation, the next expiring effect, effect count or first three effects, XP progress, air and attack cooldown. |
| Arrows, Item counter, Inventory, Offhand | Count ordinary or special arrows and items of the same type as the selected hand, including the offhand. Inventory counts used or free slots in the main inventory and hotbar. |
| Helmet, Chestplate, Leggings, Boots, Player model | Show individual equipment names, uses or percentages. Drag the equipped player model in Edit HUD and choose one of three sizes. |
| Combo, PvP stats, Totem pops, Hit direction, Jump timing | See consecutive hits on one player, player hits dealt/taken, your death protection activations, source bearing and time to your next jump input. These depend on received game events. Jump timing only measures input within one second of damage. |
| Action bar, Title, Scoreboard, Boss bar | Keep server messages for 3 or 10 seconds. Mirror the sidebar objective and personal score, or the first boss's health or number of bars. The original game displays remain available. |
| Team bearing, Danger alert | Find the closest visible teammate within 64 blocks or a visible hostile mob within 8 or 16 blocks. Hostility is based on mob type, not its current target. |
| CPU usage, System RAM, CPU temp, Battery, FPS limit | Check processor load, physical memory, temperature, battery charge and the frame cap. Temperature and battery use Minecraft's bundled OSHI library in the background. Unsupported sensors show **Unavailable**. |

| Utility cards | Controls |
| --- | --- |
| Item search, Slot alerts | Press **Ctrl+F** in a chest or inventory, type part of the item name, then press **Enter** to keep the filter or **Escape** to clear it. Choose contains, prefix or exact matching. Slot alerts mark worn gear and low stacks at a chosen threshold. |
| Low health, Gear warning, Hit markers | Set a heart threshold, a remaining durability percentage for held or equipped gear, or a 150/300 ms hit flash for players or all living targets. |
| Aim marker, Steady view, FOV changer | Add a colored dot, cross or ring; suppress walking bob, hurt tilt or both; adjust world FOV before zoom. |
| Clear view, Particles, Dynamic FPS | Hide the fire or water overlay, reduce new particles, or cap FPS at 5, 15, 30 or 60 when unfocused. A lower game limit still wins. |
| Chat clock, Mentions | Add local timestamps to displayed lines or mark your name with a colored @. Choose name matching or explicit @name only. |
| Chat bubbles | Show a recent player chat message above a visible sender within 8, 16 or 32 blocks. Choose 3, 5 or 8 seconds. Messages without a player identity, including many server announcements, don't produce bubbles. |
| Motion blur | Choose Light, Medium or Strong directional blur during camera turns. Reduced motion disables this effect. |

## Find and configure a mod

Press **Right Control** or choose **Wisc Menu** in the pause menu. Type to
search by name, description or shortcut. **/** or **Ctrl+F** focuses search.
Press **Enter** while searching to open the first match. Browse the 87 cards by **Combat**, **Gear**, **World**, **Visuals**, **Chat** or **System**. **HUD** and **Utility** show all cards of that type, and **Active** shows enabled cards. The bottom-right sort control cycles through
**Default**, **A to Z** and **Active first**. These controls leave the HUD
layout intact. The [module registry](../src/main/java/com/wisc/client/module/ModuleRegistry.java)
defines the default order and initial states. Right-click a card to pin or unpin it. Pins appear first under **Default** and persist across restarts.

Click a card's name or icon for settings. Click its right-hand switch to turn a mod
on or off. Tab, Shift+Tab and the up and down arrows move focus. Right opens the
focused card. Enter or Space toggles a focused mod or cycles a setting.
Escape goes back, clears a focused search or closes the menu. If saving
fails, the client restores the previous choice and shows an error.

### HUD appearance

Text widgets show a sample in Minecraft's font. Player model uses the equipped character. The sample updates as
you change settings, even if that mod is off. On smaller screens, scroll
through the settings below the sample.

| Setting | What it changes |
| --- | --- |
| Display | Choose the standard or compact label. Sprint status offers a labeled alternative. |
| Wisc badge | Open **Wisc HUD** to show the name and rabbit. Hidden by default. The Wisc HUD switch controls the entire HUD independently. |
| Icon | Auto chooses an icon for supported readouts. None hides it, Pixel uses the menu sprite, Game uses Minecraft sprites or items where available and falls back to pixel art. Glyph uses Minecraft's font. |
| Scale | Size each widget from 75% to 200% in 25-point steps. |
| Meter | Toggle the colored bar on supported readouts, including health, armor and tool durability. |
| Text | White by default. Select Theme to follow launcher text color. |
| Background | Translucent black by default. Choose the checkerboard for transparency. |
| Opacity | Colored backgrounds start at 60%. Choose 20% through 100% in steps of 20%. |
| Shadow | Toggle Minecraft's text shadow. It starts on. |
| Padding | Auto adds space around a background or accent line. Tight and Roomy set fixed spacing. |
| Accent line | Add a line on the left in the theme accent or text color. It starts off. |
| Row gap | Open **Wisc HUD** to choose Normal, Tight or Wide spacing for the stack. |

Keystrokes highlights WASD and Jump keycaps as you move. Choose Text to show a single line instead. Durability shows the remaining uses of the item in your main hand.
Held item shows its name and count. Armor wear lists remaining durability for
boots, leggings, chestplate and helmet. Memory use reports Java heap use once
per second.

### Edit HUD

Choose **Edit HUD** to arrange sample values. The [editor](../src/main/java/com/wisc/client/ui/HudLayoutEditor.java),
card preview and game share the same [text measurements and styling](../src/main/java/com/wisc/client/ui/HudLayout.java).

1. Click a widget or use **Tab** and **Shift+Tab** to select one. Clicking empty space clears selection without moving anything. **+ Add** opens the HUD catalog. **Style** opens the selection's settings and **Layout** returns to the editor.
2. Drag a widget to move it. Switch **Individual** to **Stack** to drag all attached widgets together. **Rejoin** puts a detached widget back in the stack. **G** toggles snapping. Arrow keys nudge a widget by one pixel or eight with **Shift**.
3. Drag the lower-right handle, scroll or use **−/+** to resize. Release to save a drag, or press **Escape** to cancel it. **Dock** or **Space** moves the toolbar to the other edge.
4. **Undo** or **Ctrl+Z** reverses layout changes. Click **Reset** twice to regroup widgets and restore default sizes while retaining colors and icons.
5. **Done** returns to the cards. Right Shift hides or restores the HUD during play and keeps the individual readout choices.

### Utility settings

Zoom offers Hold or Toggle and 2x, 3x, 4x, 6x or 8x magnification. It starts
at 3x and resets on focus loss, menus and world changes. The wheel selects hotbar slots by default. Choose **Fine zoom** or **Fast zoom** to adjust magnification while zooming. Optional thin or wide cinema bars appear during zoom. Fullbright changes
the lightmap and can hide the shortcut notification. Toggle Sprint can require
forward input.

## Configuration

[WiscConfig](../src/main/java/com/wisc/client/config/WiscConfig.java) reads
`config/wisc-client.json` in the game directory. It saves module choices in
schema 2, carries forward schema 1 settings and preserves unknown fields. The
normalized `hudPosition.x` and `hudPosition.y` store the stack position.
`hudPosition.widgets` holds detached positions by module ID. `moduleSettings`
stores each mod's option indices, including `pinned`, `detail`, `scale`, `visual`, `meter`, `keyLayout`, `brand`, background, opacity and spacing. Explicit saved styling takes precedence over defaults.

The client limits input to 1 MiB and writes through a temporary file. Invalid or
newer schema values prevent saving. Malformed input needs a recovery copy
before the client can save defaults.

The settings panel uses Minecraft's menu background blur and the launcher's
`theme` palette, corner and reduced-motion settings at launch. Panel opacity
follows the theme up to 70% so the world stays visible behind the controls.
With menu blur off, the panel remains translucent. Short ASCII key names
reflect the current bindings. Other bindings remain available in Controls.
Missing theme values use built-in defaults. The optional [local bridge](../src/main/java/com/wisc/client/bridge/LauncherBridgeClient.java)
checks launcher health and sends a readiness event in the background when
configured. Local modules do not require a response.

## Menu artwork

The [shared menu](../src/main/java/com/wisc/client/ui/GlassMenu.java) uses
compact borderless cards with animated switches, hover descriptions, category
filters, search, eased scrolling and keyboard focus. The menu adapts to the
window: at 3× GUI scale on a 1366×768 display, it renders at 2×. The HUD editor
keeps the game's scale so placement matches gameplay.
Interface text uses bundled Outfit fonts, while the in-game HUD retains
Minecraft's native lettering. The menu uses the launcher's theme
and Minecraft's menu blur.

The [32×32 module icons](../src/main/resources/assets/wisc-client/textures/ui/modules.png) are generated with `python tools/draw_mods.py` using Pillow. The separate interface atlas contains the rounded surfaces and custom line icons. The
bundled Outfit fonts use the [SIL Open Font License 1.1](../src/main/resources/assets/wisc-client/font/ofl.txt).
To regenerate the atlas, install Pillow and run `python tools/draw_ui.py` from the client root.
The checked-in texture is sufficient for normal builds.
