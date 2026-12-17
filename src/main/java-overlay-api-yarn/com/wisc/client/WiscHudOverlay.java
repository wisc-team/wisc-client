package com.wisc.client;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.zoom.ZoomController;
import com.wisc.client.zoom.ZoomState;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Minimal fail-safe HUD and utility keybind hooks for Yarn-mapped Fabric releases.
 */
public final class WiscHudOverlay {
    private static final String CATEGORY = "category.wisc-client";
    private static final System.Logger LOGGER = System.getLogger(WiscHudOverlay.class.getName());
    private static final ZoomController ZOOM_CONTROLLER = new ZoomController();
    private static Object lastZoomWorld;

    private WiscHudOverlay() {
    }

    private static KeyBinding createKeyBinding(String translationKey, int keyCode) {
        try {
            Constructor<KeyBinding> legacy = KeyBinding.class.getConstructor(
                    String.class, InputUtil.Type.class, int.class, String.class);
            return legacy.newInstance(translationKey, InputUtil.Type.KEYSYM, keyCode, CATEGORY);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError legacyFailure) {
            try {
                return ModernKeyBindings.create(translationKey, keyCode);
            } catch (RuntimeException | LinkageError modernFailure) {
                modernFailure.addSuppressed(legacyFailure);
                throw new IllegalStateException("Unable to construct KeyBinding for " + translationKey, modernFailure);
            }
        }
    }

    private static final class ModernKeyBindings {
        private static final KeyBinding.Category WISC_CATEGORY = createCategory();

        private static KeyBinding.Category createCategory() {
            try {
                return KeyBinding.Category.create(Identifier.of("wisc-client", "general"));
            } catch (RuntimeException | LinkageError ex) {
                return KeyBinding.Category.MISC;
            }
        }

        static KeyBinding create(String translationKey, int keyCode) {
            return new KeyBinding(translationKey, InputUtil.Type.KEYSYM, keyCode, WISC_CATEGORY);
        }
    }

    public static void register(ModuleRegistry modules, WiscConfig config, Path configPath) {
        KeyBinding toggleHudKey = KeyBindingHelper.registerKeyBinding(
                createKeyBinding("key.wisc-client.toggle_hud", GLFW.GLFW_KEY_RIGHT_SHIFT)
        );
        KeyBinding toggleFullbrightKey = KeyBindingHelper.registerKeyBinding(
                createKeyBinding("key.wisc-client.toggle_fullbright", GLFW.GLFW_KEY_B)
        );
        KeyBinding openSettingsKey = KeyBindingHelper.registerKeyBinding(
                createKeyBinding("key.wisc-client.open_settings", GLFW.GLFW_KEY_RIGHT_CONTROL)
        );
        KeyBinding zoomKey = KeyBindingHelper.registerKeyBinding(
                createKeyBinding("key.wisc-client.zoom", GLFW.GLFW_KEY_C)
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Object world = client.world;
            boolean worldChanged = world != lastZoomWorld;
            if (worldChanged) {
                ZOOM_CONTROLLER.reset();
                ZoomState.setActive(false);
                lastZoomWorld = world;
            }
            boolean zoomActive = ZOOM_CONTROLLER.update(
                    modules.isEnabled("zoom"), zoomKey.isPressed(),
                    !worldChanged && client.player != null && world != null,
                    client.currentScreen != null, client.isWindowFocused(),
                    ZoomController.Mode.HOLD
            );
            ZoomState.setActive(zoomActive);
            while (openSettingsKey.wasPressed()) {
                GlassMenu menu = new GlassMenu(modules, config, configPath,
                        toggleHudKey.getBoundKeyLocalizedText().getString(),
                        zoomKey.getBoundKeyLocalizedText().getString(),
                        toggleFullbrightKey.getBoundKeyLocalizedText().getString());
                client.setScreen(new WiscSettingsScreen(menu, openSettingsKey));
            }
            while (toggleHudKey.wasPressed()) {
                boolean next = modules.toggle("hud");
                saveModules(modules, config, configPath);
                if (client.player != null) {
                    client.player.sendMessage(Text.literal("Wisc HUD: " + (next ? "ON" : "OFF")), true);
                }
            }
            while (toggleFullbrightKey.wasPressed()) {
                boolean next = modules.toggle("fullbright");
                saveModules(modules, config, configPath);
                if (client.player != null) {
                    client.player.sendMessage(Text.literal("Wisc Fullbright: " + (next ? "ON" : "OFF")), true);
                }
            }
        });

        HudReadout hud = new HudReadout(modules, config);
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> renderHud(graphics, hud));
    }

    private static void renderHud(DrawContext graphics, HudReadout hud) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.options.hudHidden) return;
        hud.render((text, row, color) -> graphics.drawTextWithShadow(client.textRenderer, text, 8, row, color),
                client.getCurrentFps(),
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
