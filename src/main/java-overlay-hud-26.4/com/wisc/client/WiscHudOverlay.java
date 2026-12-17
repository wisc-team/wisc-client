package com.wisc.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.zoom.ZoomController;
import com.wisc.client.zoom.ZoomState;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Minimal fail-safe HUD and utility keybind hooks for Minecraft 26.4.x.
 */
public final class WiscHudOverlay {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, "general")
    );
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, "hud");
    private static final System.Logger LOGGER = System.getLogger(WiscHudOverlay.class.getName());
    private static final ZoomController ZOOM_CONTROLLER = new ZoomController();
    private static Object lastZoomWorld;

    private WiscHudOverlay() {
    }

    public static void register(ModuleRegistry modules, WiscConfig config, Path configPath) {
        KeyMapping toggleHudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.wisc-client.toggle_hud",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RSHIFT,
                CATEGORY
        ));
        KeyMapping toggleFullbrightKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.wisc-client.toggle_fullbright",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_B,
                CATEGORY
        ));
        KeyMapping openSettingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.wisc-client.open_settings",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RCONTROL,
                CATEGORY
        ));
        KeyMapping zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.wisc-client.zoom",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_C,
                CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Object world = client.level;
            boolean worldChanged = world != lastZoomWorld;
            if (worldChanged) {
                ZOOM_CONTROLLER.reset();
                ZoomState.setActive(false);
                lastZoomWorld = world;
            }
            boolean zoomActive = ZOOM_CONTROLLER.update(
                    modules.isEnabled("zoom"), zoomKey.isDown(),
                    !worldChanged && client.player != null && world != null,
                    client.gui.screen() != null, client.getWindow().isFocused(),
                    ZoomController.Mode.HOLD
            );
            ZoomState.setActive(zoomActive);
            while (openSettingsKey.consumeClick()) {
                GlassMenu menu = new GlassMenu(modules, config, configPath,
                        toggleHudKey.getTranslatedKeyMessage().getString(),
                        zoomKey.getTranslatedKeyMessage().getString(),
                        toggleFullbrightKey.getTranslatedKeyMessage().getString());
                client.setScreenAndShow(new WiscSettingsScreen(menu, openSettingsKey));
            }
            while (toggleHudKey.consumeClick()) {
                boolean next = modules.toggle("hud");
                saveModules(modules, config, configPath);
                if (client.player != null) {
                    client.player.sendOverlayMessage(Component.literal("Wisc HUD: " + (next ? "ON" : "OFF")));
                }
            }
            while (toggleFullbrightKey.consumeClick()) {
                boolean next = modules.toggle("fullbright");
                saveModules(modules, config, configPath);
                if (client.player != null) {
                    client.player.sendOverlayMessage(Component.literal("Wisc Fullbright: " + (next ? "ON" : "OFF")));
                }
            }
        });

        HudReadout hud = new HudReadout(modules, config);
        HudElementRegistry.addLast(HUD_ID, graphics -> renderHud(graphics, hud));
    }

    private static void renderHud(GuiGraphicsExtractor graphics, HudReadout hud) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.gui.hud.isHidden()) return;
        hud.render((text, row, color) -> graphics.text(client.font, text, 8, row, color, true),
                client.getFps(),
                client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ());
    }

    private static void saveModules(ModuleRegistry modules, WiscConfig config, Path configPath) {
        modules.writeToConfig(config);
        try {
            config.save(configPath);
        } catch (IOException ex) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Unable to save Wisc Client settings ({0}).",
                    ex.getClass().getSimpleName());
        }
    }
}
