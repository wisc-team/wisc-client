package com.wisc.client;

import com.wisc.client.ui.GlassCanvas;
import com.wisc.client.ui.GlassMenu;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class WiscSettingsScreen extends Screen {
    private static final Identifier ATLAS = Identifier.of(WiscClientMod.MOD_ID, GlassCanvas.TEXTURE);
    private final GlassMenu menu;
    private final KeyBinding shortcut;

    WiscSettingsScreen(GlassMenu menu, KeyBinding shortcut) {
        super(Text.literal("Wisc Client"));
        this.menu = menu;
        this.shortcut = shortcut;
    }

    private static GlassCanvas canvas(DrawContext graphics) {
        return (x, y, w, h, u, v, sw, sh, color) ->
                graphics.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, sw, sh,
                        GlassCanvas.SIZE, GlassCanvas.SIZE, color);
    }

    @Override
    protected void init() {
        menu.resize(width, height);
    }

    @Override
    public void renderBackground(DrawContext graphics, int mouseX, int mouseY, float delta) {
        applyBlur(graphics);
        graphics.fill(0, 0, width, height, 0x3C070B15);
    }

    @Override
    public void render(DrawContext graphics, int mouseX, int mouseY, float delta) {
        menu.render(canvas(graphics), mouseX, mouseY, System.nanoTime());
    }

    @Override
    public boolean mouseClicked(Click event, boolean doubled) {
        if (event.button() != 0) return super.mouseClicked(event, doubled);
        if (menu.click(event.x(), event.y())) close();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE || shortcut.matchesKey(event)) {
            close();
        } else if (key == GLFW.GLFW_KEY_TAB) {
            menu.moveFocus(event.hasShift());
        } else if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER
                || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (menu.select()) close();
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
