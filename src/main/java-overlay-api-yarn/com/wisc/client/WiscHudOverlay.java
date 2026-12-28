package com.wisc.client;

import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.HudLayout;
import com.wisc.client.ui.HudLayoutEditor;
import com.wisc.client.zoom.ZoomController;
import com.wisc.client.zoom.ZoomState;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.PlayerListEntry;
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
    private static final ZoomController ZOOM_CONTROLLER = new ZoomController();
    private static Object lastZoomWorld;
    private static boolean wasToggleSprintActive;
    private static boolean hasLastPos;
    private static double lastX;
    private static double lastZ;
    private static double currentSpeedBps;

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

        var timerKey = KeyBindingHelper.registerKeyBinding(createKeyBinding("key.wisc-client.stopwatch", GLFW.GLFW_KEY_UNKNOWN));
        HudReadout hud = new HudReadout(modules, config);
        hud.widgets.hardware.bind(new HardwareSensors(() -> new oshi.SystemInfo().getHardware()));
        hud.tweaks.install();
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> {
            if (signed != null && !signed.isFullyFiltered()) hud.tweaks.effects.receive(signed.getSender(),
                    signed.filterMask().filter(signed.getSignedContent()), com.wisc.client.ui.GameplayTweaks.now());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Object world = client.world;
            boolean worldChanged = world != lastZoomWorld;
            if (worldChanged) {
                hud.tweaks.effects.reset();
                ZOOM_CONTROLLER.reset();
                ZoomState.setActive(false);
                lastZoomWorld = world;
                hasLastPos = false;
                currentSpeedBps = 0.0;
            }
            boolean zoomActive = ZOOM_CONTROLLER.update(
                    modules.isEnabled("zoom"), zoomKey.isPressed(),
                    !worldChanged && client.player != null && world != null,
                    client.currentScreen != null, client.isWindowFocused(),
                    config.option("zoom", "mode", 2) == 0 ? ZoomController.Mode.HOLD : ZoomController.Mode.TOGGLE
            );
            boolean playing = world != null && client.player != null && client.currentScreen == null && client.isWindowFocused();
            hud.tweaks.update(playing, zoomActive);
            while (timerKey.wasPressed()) if (playing) hud.widgets.stopwatch(System.nanoTime() / 1_000_000L);

            if (client.player != null && world != null) {
                double px = client.player.getX();
                double pz = client.player.getZ();
                if (hasLastPos) {
                    currentSpeedBps = Math.hypot(px - lastX, pz - lastZ) * 20.0;
                }
                lastX = px;
                lastZ = pz;
                hasLastPos = true;
                WidgetAdapter.tick(client, hud, currentSpeedBps > 0.001 || client.options.jumpKey.isPressed());
            } else {
                if (worldChanged) hud.widgets.disconnect();
                hasLastPos = false;
                currentSpeedBps = 0.0;
            }

            boolean sprintActive = modules.isEnabled("toggle_sprint")
                    && client.player != null && world != null && client.currentScreen == null;
            if (config.option("toggle_sprint", "trigger", 2) == 1) {
                sprintActive &= client.options.forwardKey.isPressed();
            }
            if (sprintActive) {
                client.options.sprintKey.setPressed(true);
                wasToggleSprintActive = true;
            } else if (wasToggleSprintActive) {
                client.options.sprintKey.setPressed(false);
                wasToggleSprintActive = false;
            }

            while (openSettingsKey.wasPressed()) {
                GlassMenu menu = createMenu(modules, config, configPath, toggleHudKey, zoomKey, toggleFullbrightKey);
                client.setScreen(new WiscSettingsScreen(menu,
                        new HudLayoutEditor(config, modules, configPath), openSettingsKey, null));
            }
            while (toggleHudKey.wasPressed()) {
                boolean saved = modules.toggleAndSave("hud", config, configPath);
                if (client.player != null) {
                    client.player.sendMessage(Text.literal(saved
                            ? "Wisc HUD: " + (modules.isEnabled("hud") ? "ON" : "OFF")
                            : "Could not save Wisc settings"), true);
                }
            }
            while (toggleFullbrightKey.wasPressed()) {
                boolean saved = modules.toggleAndSave("fullbright", config, configPath);
                if (client.player != null && (!saved || config.option("fullbright", "notice", 2) == 0)) {
                    client.player.sendMessage(Text.literal(saved
                            ? "Wisc Fullbright: " + (modules.isEnabled("fullbright") ? "ON" : "OFF")
                            : "Could not save Wisc settings"), true);
                }
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof GameMenuScreen)) return;
            int bw = 84;
            int bh = 20;
            int bx = Math.max(8, scaledWidth - bw - 12);
            int by = 12;
            var widgets = Screens.getButtons(screen);
            while (overlapsAny(widgets, bx, by, bw, bh) && by + bh + 24 < scaledHeight) {
                by += 24;
            }
            widgets.add(ButtonWidget.builder(Text.literal("Wisc Menu"), button -> {
                GlassMenu menu = createMenu(modules, config, configPath, toggleHudKey, zoomKey, toggleFullbrightKey);
                client.setScreen(new WiscSettingsScreen(menu,
                        new HudLayoutEditor(config, modules, configPath), openSettingsKey, screen));
            }).dimensions(bx, by, bw, bh).build());
        });

        HudRenderCallback.EVENT.register((graphics, tickCounter) -> renderHud(graphics, hud));
    }

    private static GlassMenu createMenu(ModuleRegistry modules, WiscConfig config, Path configPath,
                                        KeyBinding toggleHudKey, KeyBinding zoomKey, KeyBinding toggleFullbrightKey) {
        return new GlassMenu(modules, config, configPath,
                toggleHudKey.getBoundKeyLocalizedText().getString(),
                zoomKey.getBoundKeyLocalizedText().getString(),
                toggleFullbrightKey.getBoundKeyLocalizedText().getString());
    }

    private static boolean overlapsAny(Iterable<ClickableWidget> widgets, int x, int y, int w, int h) {
        for (ClickableWidget widget : widgets) {
            if (x < widget.getX() + widget.getWidth() && x + w > widget.getX()
                    && y < widget.getY() + widget.getHeight() && y + h > widget.getY()) {
                return true;
            }
        }
        return false;
    }

    static void playerModel(DrawContext graphics, int x, int y, int w, int h) {
        var player = MinecraftClient.getInstance().player;
        if (player != null) net.minecraft.client.gui.screen.ingame.InventoryScreen.drawEntity(graphics,
                x, y, x + w, y + h, h * 3 / 7, 0.0625F, x + w / 2F, y + h / 4F, player);
    }

    private static void renderHud(DrawContext graphics, HudReadout hud) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || client.options.hudHidden) return;
        if (client.currentScreen instanceof WiscSettingsScreen) return;
        var options = client.options;
        var held = client.player.getMainHandStack();
        var boots = client.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET);
        var leggings = client.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS);
        var chestplate = client.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST);
        var helmet = client.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD);
        hud.updateEquipment(held.isEmpty() ? "Empty" : held.getName().getString(), held.getCount(),
                helmet.getMaxDamage(), helmet.getDamage(), chestplate.getMaxDamage(), chestplate.getDamage(),
                leggings.getMaxDamage(), leggings.getDamage(), boots.getMaxDamage(), boots.getDamage());
        int movement = (options.forwardKey.isPressed() ? 1 : 0)
                | (options.leftKey.isPressed() ? 2 : 0)
                | (options.backKey.isPressed() ? 4 : 0)
                | (options.rightKey.isPressed() ? 8 : 0)
                | (options.jumpKey.isPressed() ? 16 : 0);
        hud.updateMovement(movement, client.player.isSprinting(), client.player.isSneaking(),
                held.getMaxDamage(), held.getDamage());
        String biomeId = client.world.getBiome(client.player.getBlockPos())
                .getKey().map(k -> k.getValue().toString()).orElse("");
        int pingMs = -1;
        if (!client.isInSingleplayer() && client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) {
                pingMs = entry.getLatency();
            }
        }
        var canvas = new WidgetCanvas(graphics);
        WidgetAdapter.bubbles(client, hud, canvas);
        hud.render(canvas,
                client.getCurrentFps(),
                client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ(),
                client.player.getYaw(), biomeId, client.world.getTimeOfDay(), currentSpeedBps, pingMs,
                Math.round(client.player.getHealth()), client.player.getArmor(),
                client.player.getHungerManager().getFoodLevel(), client.getWindow().getScaledWidth(),
                client.getWindow().getScaledHeight(), client.world.getTimeOfDay());
    }
}
