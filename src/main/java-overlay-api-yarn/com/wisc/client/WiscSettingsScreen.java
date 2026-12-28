package com.wisc.client;

import com.wisc.client.ui.GlassCanvas;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.ui.HudLayoutEditor;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class WiscSettingsScreen extends Screen {
    private static final Identifier ATLAS = Identifier.of(WiscClientMod.MOD_ID, GlassCanvas.TEXTURE);
    private static final StyleSpriteSource UI_FONT = new StyleSpriteSource.Font(
            Identifier.of(WiscClientMod.MOD_ID, "ui"));
    private static final StyleSpriteSource TITLE_FONT = new StyleSpriteSource.Font(
            Identifier.of(WiscClientMod.MOD_ID, "ui_title"));
    private final GlassMenu menu;
    private final HudLayoutEditor hudEditor;
    private boolean editingHud;
    private final KeyBinding shortcut;
    private final Screen parent;

    WiscSettingsScreen(GlassMenu menu, HudLayoutEditor hudEditor, KeyBinding shortcut, Screen parent) {
        super(Text.literal("Wisc Client"));
        this.menu = menu;
        this.hudEditor = hudEditor;
        this.shortcut = shortcut;
        this.parent = parent;
    }

    private GlassCanvas canvas(DrawContext graphics) {
        return new WidgetCanvas(graphics) {
            @Override public void hudPlayer(int x, int y, int w, int h) { WiscHudOverlay.playerModel(graphics, x, y, w, h); }
            @Override
            public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {
                graphics.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, sw, sh,
                        GlassCanvas.SIZE, GlassCanvas.HEIGHT, color);
            }

            @Override
            public void text(String text, int x, int y, int color) {
                graphics.drawText(textRenderer, Text.literal(text).styled(s -> s.withFont(UI_FONT)),
                        x, y, color, false);
            }

            @Override
            public void hudText(String text, int x, int y, int color) {
                graphics.drawTextWithShadow(textRenderer, text, x, y, color);
            }

            @Override
            public int hudWidth(String label) { return textRenderer.getWidth(label); }

            @Override
            public void hudLabel(String label, int x, int y, int color, boolean shadow) {
                graphics.drawText(textRenderer, label, x, y, color, shadow);
            }

            @Override
            public void title(String text, int x, int y, int color) {
                graphics.drawText(textRenderer, Text.literal(text).styled(s -> s.withFont(TITLE_FONT)),
                        x, y, color, false);
            }

            @Override
            public int textWidth(String text) {
                return textRenderer.getWidth(Text.literal(text).styled(s -> s.withFont(UI_FONT)));
            }

            @Override
            public void pushClip(int x, int y, int w, int h) {
                graphics.enableScissor(x, y, x + w, y + h);
            }

            @Override
            public void popClip() {
                graphics.disableScissor();
            }
        };
    }

    @Override
    protected void init() {
        hudEditor.cancelDrag();
        menu.resize(width, height, client.getWindow().getScaleFactor());
    }

    @Override
    public void renderBackground(DrawContext graphics, int mouseX, int mouseY, float delta) {
        if (!editingHud) applyBlur(graphics);
        graphics.fill(0, 0, width, height, editingHud ? 0x3C070B15 : 0x4A081322);
    }

    @Override
    public void render(DrawContext graphics, int mouseX, int mouseY, float delta) {
        if (editingHud) {
            hudEditor.render(canvas(graphics), width, height, mouseX, mouseY);
            return;
        }
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(menu.scale());
            menu.render(canvas(graphics), mouseX, mouseY, System.nanoTime());
        } finally {
            pose.popMatrix();
        }
    }

    @Override
    public boolean mouseClicked(Click event, boolean doubled) {
        if (!editingHud && event.button() == 1 && menu.pinAt(event.x(), event.y())) return true;
        if (event.button() != 0) return super.mouseClicked(event, doubled);
        if (editingHud) {
            if (hudEditor.click(event.x(), event.y(), width, height)) editingHud = false;
            if (hudEditor.consumeAddRequest()) menu.browseWidgets();
            String style = hudEditor.consumeStyleRequest();
            if (style != null) {
                menu.editStyle(style);
                editingHud = false;
            }
        } else if (menu.click(event.x(), event.y())) {
            close();
        } else if (menu.consumeHudEditorRequest()) {
            editingHud = true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click event, double dx, double dy) {
        if (!editingHud || event.button() != 0) return super.mouseDragged(event, dx, dy);
        hudEditor.drag(event.x(), event.y(), width, height);
        return true;
    }

    @Override
    public boolean mouseReleased(Click event) {
        if (!editingHud || event.button() != 0) return super.mouseReleased(event);
        hudEditor.release(event.x(), event.y(), width, height);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (editingHud) hudEditor.resize((int) Math.signum(verticalAmount));
        else menu.scroll(verticalAmount);
        return true;
    }

    @Override
    public boolean charTyped(CharInput event) {
        if (editingHud) return true;
        if (event.isValidChar() && menu.typeChar((char) event.codepoint())) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyInput event) {
        if (editingHud) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || shortcut.matchesKey(event)) {
                editingHud = hudEditor.dragging();
                hudEditor.cancelDrag();
            } else if (event.hasCtrl() && event.key() == GLFW.GLFW_KEY_Z) {
                hudEditor.undo();
            } else if (event.key() >= GLFW.GLFW_KEY_RIGHT && event.key() <= GLFW.GLFW_KEY_UP) {
                int step = event.hasShift() ? 8 : 1;
                hudEditor.nudge(event.key() == GLFW.GLFW_KEY_LEFT ? -step : event.key() == GLFW.GLFW_KEY_RIGHT ? step : 0,
                        event.key() == GLFW.GLFW_KEY_UP ? -step : event.key() == GLFW.GLFW_KEY_DOWN ? step : 0, width, height);
            } else if (event.key() == GLFW.GLFW_KEY_TAB) {
                hudEditor.cycle(event.hasShift(), width, height);
            } else if (event.key() == GLFW.GLFW_KEY_SPACE) {
                hudEditor.switchDock();
            } else if (event.key() == GLFW.GLFW_KEY_G) {
                hudEditor.toggleSnap();
            }
            return true;
        }
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!menu.handleEscape()) close();
            else if (menu.consumeHudEditorRequest()) editingHud = true;
        } else if (shortcut.matchesKey(event)) {
            close();
        } else if (key == GLFW.GLFW_KEY_F && event.hasCtrl()) {
            if (!menu.optionsOpen()) menu.focusSearch();
        } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!menu.backspace()) return super.keyPressed(event);
        } else if (key == GLFW.GLFW_KEY_TAB) {
            menu.moveFocus(event.hasShift());
        } else if (key == GLFW.GLFW_KEY_UP) {
            menu.moveFocus(true);
        } else if (key == GLFW.GLFW_KEY_RIGHT) {
            if (!menu.openFocusedOptions()) return super.keyPressed(event);
        } else if (key == GLFW.GLFW_KEY_DOWN) {
            menu.moveFocus(false);
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER
                || (key == GLFW.GLFW_KEY_SPACE && !menu.isSearchFocused())) {
            if (menu.select()) close();
            else if (menu.consumeHudEditorRequest()) editingHud = true;
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    @Override
    public void close() {
        if (client != null && parent != null) {
            client.setScreen(parent);
        } else {
            super.close();
        }
    }

    @Override
    public boolean shouldPause() {
        return true;
    }
}
