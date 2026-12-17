# Wisc Client reference

Wisc Client runs on the Minecraft client with Fabric Loader. See the
[build guide](../README.md) and [version brackets](../brackets.json) for
configured targets. A declared range describes the intended compatibility.

## Controls and defaults

The Fabric API integration registers the HUD and key controls when available.
Without Fabric API, the entrypoint skips this registration.

| Feature | Module ID | Default | Control |
| --- | --- | --- | --- |
| Settings | — | Available with the hooks | Right Control |
| Wisc HUD | `hud` | On | Right Shift |
| FPS counter | `fps_display` | On | Settings |
| Coordinates | `coordinates` | On | Settings |
| Zoom | `zoom` | On | Hold C |
| Fullbright | `fullbright` | Off | B |
| Freelook | `freelook` | Unavailable | None |

Open settings with Right Control. Click a row, or move with Tab and Shift+Tab
and press Enter or Space to toggle it. Press Escape, use the settings shortcut
or click the close icon to return to play. Changes save immediately. A failed
save restores the previous setting and displays an error in the header.

The HUD keeps Minecraft's shadowed text. The HUD switch hides the whole
overlay while preserving the FPS and coordinate choices. Zoom adjusts the rendered field
of view while held and resets on focus loss, menus and world changes.
Fullbright changes the lightmap. The [module registry](../src/main/java/com/wisc/client/module/ModuleRegistry.java)
defines the feature IDs and initial states.

## Configuration

[WiscConfig](../src/main/java/com/wisc/client/config/WiscConfig.java) reads
`config/wisc-client.json` in the game directory. It saves module choices in
schema 2, carries forward schema 1 settings and preserves unknown fields.
It limits input to 1 MiB and writes through a temporary file. Invalid or
newer schema values prevent saving. Malformed input needs a recovery copy
before the client can save defaults.

The settings panel uses Minecraft's menu background blur and the launcher's
`theme` palette, opacity, corner, border and reduced-motion settings at launch.
With menu blur off, the panel remains translucent. Short ASCII key names
reflect the current bindings. Other bindings remain available in Controls.
Missing theme values use built-in defaults. The optional [local bridge](../src/main/java/com/wisc/client/bridge/LauncherBridgeClient.java)
checks launcher health and sends a readiness event in the background when
configured. Local modules do not require a response.

## Menu artwork

The [shared menu](../src/main/java/com/wisc/client/ui/GlassMenu.java) draws
from a single texture with custom line icons and English labels rendered in
[Outfit](https://github.com/google/fonts/tree/main/ofl/outfit) (SIL OFL 1.1).
To regenerate it, install Pillow and run
`python tools/draw_ui.py "path/to/Outfit[wght].ttf"` from the client root.
The checked-in texture is sufficient for normal builds.
