package com.wisc.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wisc.client.config.WiscConfig;
import com.wisc.client.module.ModuleRegistry;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.ui.HudReadout;
import com.wisc.client.ui.HudLayout;
import com.wisc.client.ui.HudLayoutEditor;
import com.wisc.client.zoom.ZoomController;
import com.wisc.client.zoom.ZoomState;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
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
    private static final ZoomController ZOOM_CONTROLLER = new ZoomController();
    private static Object lastZoomWorld;
    private static boolean wasToggleSprintActive;
    private static boolean hasLastPos;
    private static double lastX;
    private static double lastZ;
    private static double currentSpeedBps;

    private WiscHudOverlay() {
    }

    public static boolean screenOpen() { return Minecraft.getInstance().gui.screen() != null; }
    public static com.mojang.blaze3d.pipeline.RenderTarget worldTarget(Minecraft client) { return client.gameRenderer.mainRenderTarget(); }

    static Object bossOverlay(Minecraft client) { return client.gui.hud.getBossOverlay(); }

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

        var timerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.wisc-client.stopwatch",
                InputConstants.Type.KEYBOARD, -1, CATEGORY));
        HudReadout hud = new HudReadout(modules, config);
        hud.widgets.hardware.bind(new HardwareSensors(() -> new oshi.ffm.SystemInfo().getHardware()));
        hud.tweaks.install();
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> {
            if (signed != null && !signed.isFullyFiltered()) hud.tweaks.effects.receive(signed.sender(),
                    signed.filterMask().apply(signed.signedContent()), com.wisc.client.ui.GameplayTweaks.now());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Object world = client.level;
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
                    modules.isEnabled("zoom"), zoomKey.isDown(),
                    !worldChanged && client.player != null && world != null,
                    client.gui.screen() != null, client.getWindow().isFocused(),
                    config.option("zoom", "mode", 2) == 0 ? ZoomController.Mode.HOLD : ZoomController.Mode.TOGGLE
            );
            boolean playing = world != null && client.player != null && client.gui.screen() == null && client.getWindow().isFocused();
            hud.tweaks.update(playing, zoomActive);
            while (timerKey.consumeClick()) if (playing) hud.widgets.stopwatch(System.nanoTime() / 1_000_000L);

            if (client.player != null && world != null) {
                double px = client.player.getX();
                double pz = client.player.getZ();
                if (hasLastPos) {
                    currentSpeedBps = Math.hypot(px - lastX, pz - lastZ) * 20.0;
                }
                lastX = px;
                lastZ = pz;
                hasLastPos = true;
                WidgetAdapter.tick(client, hud, currentSpeedBps > 0.001 || client.options.keyJump.isDown());
            } else {
                if (worldChanged) hud.widgets.disconnect();
                hasLastPos = false;
                currentSpeedBps = 0.0;
            }

            boolean sprintActive = modules.isEnabled("toggle_sprint")
                    && client.player != null && world != null && client.gui.screen() == null;
            if (config.option("toggle_sprint", "trigger", 2) == 1) {
                sprintActive &= client.options.keyUp.isDown();
            }
            if (sprintActive) {
                client.options.keySprint.setDown(true);
                wasToggleSprintActive = true;
            } else if (wasToggleSprintActive) {
                client.options.keySprint.setDown(false);
                wasToggleSprintActive = false;
            }

            while (openSettingsKey.consumeClick()) {
                GlassMenu menu = createMenu(modules, config, configPath, toggleHudKey, zoomKey, toggleFullbrightKey);
                client.setScreenAndShow(new WiscSettingsScreen(menu,
                        new HudLayoutEditor(config, modules, configPath), openSettingsKey, null));
            }
            while (toggleHudKey.consumeClick()) {
                boolean saved = modules.toggleAndSave("hud", config, configPath);
                if (client.player != null) {
                    client.player.sendOverlayMessage(Component.literal(saved
                            ? "Wisc HUD: " + (modules.isEnabled("hud") ? "ON" : "OFF")
                            : "Could not save Wisc settings"));
                }
            }
            while (toggleFullbrightKey.consumeClick()) {
                boolean saved = modules.toggleAndSave("fullbright", config, configPath);
                if (client.player != null && (!saved || config.option("fullbright", "notice", 2) == 0)) {
                    client.player.sendOverlayMessage(Component.literal(saved
                            ? "Wisc Fullbright: " + (modules.isEnabled("fullbright") ? "ON" : "OFF")
                            : "Could not save Wisc settings"));
                }
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof PauseScreen)) return;
            int bw = 84;
            int bh = 20;
            int bx = Math.max(8, scaledWidth - bw - 12);
            int by = 12;
            var widgets = Screens.getWidgets(screen);
            while (overlapsAny(widgets, bx, by, bw, bh) && by + bh + 24 < scaledHeight) {
                by += 24;
            }
            widgets.add(Button.builder(Component.literal("Wisc Menu"), button -> {
                GlassMenu menu = createMenu(modules, config, configPath, toggleHudKey, zoomKey, toggleFullbrightKey);
                client.setScreenAndShow(new WiscSettingsScreen(menu,
                        new HudLayoutEditor(config, modules, configPath), openSettingsKey, screen));
            }).bounds(bx, by, bw, bh).build());
        });

        HudElementRegistry.addLast(HUD_ID, graphics -> renderHud(graphics, hud));
    }

    private static GlassMenu createMenu(ModuleRegistry modules, WiscConfig config, Path configPath,
                                        KeyMapping toggleHudKey, KeyMapping zoomKey, KeyMapping toggleFullbrightKey) {
        return new GlassMenu(modules, config, configPath,
                toggleHudKey.getTranslatedKeyMessage().getString(),
                zoomKey.getTranslatedKeyMessage().getString(),
                toggleFullbrightKey.getTranslatedKeyMessage().getString());
    }

    private static boolean overlapsAny(Iterable<AbstractWidget> widgets, int x, int y, int w, int h) {
        for (AbstractWidget widget : widgets) {
            if (x < widget.getX() + widget.getWidth() && x + w > widget.getX()
                    && y < widget.getY() + widget.getHeight() && y + h > widget.getY()) {
                return true;
            }
        }
        return false;
    }

    static void texture(GuiGraphicsExtractor g, Identifier id, int x, int y, int u, int v, int w, int h, int sw, int sh, int tw, int th, int color) {
        g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, id, x,y,u,v,w,h,sw,sh,tw,th,color);
    }

    static void sprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int size) {
        graphics.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, sprite, x, y, size, size);
    }

    static void playerModel(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        var player = Minecraft.getInstance().player;
        if (player != null) net.minecraft.client.gui.screens.social.EntityPortraitWidget.extractEntityInInventoryFollowsMouse(
                graphics, x, y, x + w, y + h, h * 3F / 7, 0.0625F, player);
    }

    private static void renderHud(GuiGraphicsExtractor graphics, HudReadout hud) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null || client.gui.hud.isHidden()) return;
        if (client.gui.screen() instanceof WiscSettingsScreen) return;
        var options = client.options;
        var held = client.player.getMainHandItem();
        var boots = client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET);
        var leggings = client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS);
        var chestplate = client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        var helmet = client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        hud.updateEquipment(held.isEmpty() ? "Empty" : held.getHoverName().getString(), held.getCount(),
                helmet.getMaxDamage(), helmet.getDamageValue(), chestplate.getMaxDamage(), chestplate.getDamageValue(),
                leggings.getMaxDamage(), leggings.getDamageValue(), boots.getMaxDamage(), boots.getDamageValue());
        int movement = (options.keyUp.isDown() ? 1 : 0)
                | (options.keyLeft.isDown() ? 2 : 0)
                | (options.keyDown.isDown() ? 4 : 0)
                | (options.keyRight.isDown() ? 8 : 0)
                | (options.keyJump.isDown() ? 16 : 0);
        hud.updateMovement(movement, client.player.isSprinting(), client.player.isShiftKeyDown(),
                held.getMaxDamage(), held.getDamageValue());
        String biomeId = client.level.getBiome(
                client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ())
                .unwrapKey().map(k -> k.identifier().toString()).orElse("");
        int pingMs = -1;
        if (!client.isLocalServer() && client.getConnection() != null) {
            PlayerInfo info = client.getConnection().getPlayerInfo(client.player.getUUID());
            if (info != null) {
                pingMs = info.getLatency();
            }
        }
        var canvas = new WidgetCanvas(graphics);
        WidgetAdapter.bubbles(client, hud, canvas);
        hud.render(canvas,
                client.getFps(),
                client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ(),
                client.player.getYRot(), biomeId, client.level.getDefaultClockTime(), currentSpeedBps, pingMs,
                Math.round(client.player.getHealth()), client.player.getArmorValue(),
                client.player.getFoodData().getFoodLevel(), client.getWindow().getGuiScaledWidth(),
                client.getWindow().getGuiScaledHeight(), client.level.getDefaultClockTime());
    }
}
