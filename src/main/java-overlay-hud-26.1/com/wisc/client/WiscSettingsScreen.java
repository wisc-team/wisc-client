package com.wisc.client;

import com.wisc.client.ui.GlassCanvas;
import com.wisc.client.ui.GlassMenu;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class WiscSettingsScreen extends Screen {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, GlassCanvas.TEXTURE);
    private final GlassMenu menu;
    private final KeyMapping shortcut;

    WiscSettingsScreen(GlassMenu menu, KeyMapping shortcut) {
        super(Component.literal("Wisc Client"));
        this.menu = menu;
        this.shortcut = shortcut;
    }

    private static GlassCanvas canvas(GuiGraphicsExtractor graphics) {
        return (x, y, w, h, u, v, sw, sh, color) ->
                graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, sw, sh,
                        GlassCanvas.SIZE, GlassCanvas.SIZE, color);
    }

    @Override
    protected void init() {
        menu.resize(width, height);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        extractBlurredBackground(graphics);
        graphics.fill(0, 0, width, height, 0x3C070B15);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        menu.render(canvas(graphics), mouseX, mouseY, System.nanoTime());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() != 0) return super.mouseClicked(event, doubled);
        if (menu.click(event.x(), event.y())) onClose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE || shortcut.matches(event)) {
            onClose();
        } else if (key == InputConstants.KEY_TAB) {
            menu.moveFocus(event.hasShiftDown());
        } else if (key == InputConstants.KEY_SPACE || key == InputConstants.KEY_RETURN
                || key == InputConstants.KEY_NUMPADENTER) {
            if (menu.select()) onClose();
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
