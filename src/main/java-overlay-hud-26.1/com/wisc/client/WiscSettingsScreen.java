package com.wisc.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wisc.client.ui.GlassCanvas;
import com.wisc.client.ui.GlassMenu;
import com.wisc.client.ui.HudLayoutEditor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

public final class WiscSettingsScreen extends Screen {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, GlassCanvas.TEXTURE);
    private static final FontDescription UI_FONT = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, "ui"));
    private static final FontDescription TITLE_FONT = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, "ui_title"));
    private final GlassMenu menu;
    private final HudLayoutEditor hudEditor;
    private boolean editingHud;
    private final KeyMapping shortcut;
    private final Screen parent;

    WiscSettingsScreen(GlassMenu menu, HudLayoutEditor hudEditor, KeyMapping shortcut, Screen parent) {
        super(Component.literal("Wisc Client"));
        this.menu = menu;
        this.hudEditor = hudEditor;
        this.shortcut = shortcut;
        this.parent = parent;
    }

    private GlassCanvas canvas(GuiGraphicsExtractor graphics) {
        return new WidgetCanvas(graphics) {
            @Override public void hudPlayer(int x, int y, int w, int h) { WiscHudOverlay.playerModel(graphics, x, y, w, h); }
            @Override
            public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, sw, sh,
                        GlassCanvas.SIZE, GlassCanvas.HEIGHT, color);
            }

            @Override
            public void text(String text, int x, int y, int color) {
                graphics.text(font, Component.literal(text).withStyle(s -> s.withFont(UI_FONT)),
                        x, y, color, false);
            }

            @Override
            public void hudText(String text, int x, int y, int color) {
                graphics.text(font, text, x, y, color, true);
            }

            @Override
            public int hudWidth(String label) { return font.width(label); }

            @Override
            public void hudLabel(String label, int x, int y, int color, boolean shadow) {
                graphics.text(font, label, x, y, color, shadow);
            }

            @Override
            public void title(String text, int x, int y, int color) {
                graphics.text(font, Component.literal(text).withStyle(s -> s.withFont(TITLE_FONT)),
                        x, y, color, false);
            }

            @Override
            public int textWidth(String text) {
                return font.width(Component.literal(text).withStyle(s -> s.withFont(UI_FONT)));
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
        menu.resize(width, height, minecraft.getWindow().getGuiScale());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (!editingHud) extractBlurredBackground(graphics);
        graphics.fill(0, 0, width, height, editingHud ? 0x3C070B15 : 0x4A081322);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (editingHud) {
            hudEditor.render(canvas(graphics), width, height, mouseX, mouseY);
            return;
        }
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.scale(menu.scale());
            menu.render(canvas(graphics), mouseX, mouseY, System.nanoTime());
        } finally {
            pose.popMatrix();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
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
            onClose();
        } else if (menu.consumeHudEditorRequest()) {
            editingHud = true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!editingHud || event.button() != 0) return super.mouseDragged(event, dx, dy);
        hudEditor.drag(event.x(), event.y(), width, height);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!editingHud || event.button() != 0) return super.mouseReleased(event);
        hudEditor.release(event.x(), event.y(), width, height);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (editingHud) hudEditor.resize((int) Math.signum(scrollY));
        else menu.scroll(scrollY);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (editingHud) return true;
        if (event.isAllowedChatCharacter() && menu.typeChar((char) event.codepoint())) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (editingHud) {
            if (event.key() == InputConstants.KEY_ESCAPE || shortcut.matches(event)) {
                editingHud = hudEditor.dragging();
                hudEditor.cancelDrag();
            } else if (event.hasControlDown() && event.key() == InputConstants.KEY_Z) {
                hudEditor.undo();
            } else if (event.key() == InputConstants.KEY_RIGHT || event.key() == InputConstants.KEY_LEFT
                    || event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN) {
                int step = event.hasShiftDown() ? 8 : 1;
                hudEditor.nudge(event.key() == InputConstants.KEY_LEFT ? -step : event.key() == InputConstants.KEY_RIGHT ? step : 0,
                        event.key() == InputConstants.KEY_UP ? -step : event.key() == InputConstants.KEY_DOWN ? step : 0, width, height);
            } else if (event.key() == InputConstants.KEY_TAB) {
                hudEditor.cycle(event.hasShiftDown(), width, height);
            } else if (event.key() == InputConstants.KEY_SPACE) {
                hudEditor.switchDock();
            } else if (event.key() == InputConstants.KEY_G) {
                hudEditor.toggleSnap();
            }
            return true;
        }
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            if (!menu.handleEscape()) onClose();
            else if (menu.consumeHudEditorRequest()) editingHud = true;
        } else if (shortcut.matches(event)) {
            onClose();
        } else if (key == InputConstants.KEY_F && event.hasControlDown()) {
            if (!menu.optionsOpen()) menu.focusSearch();
        } else if (key == InputConstants.KEY_BACKSPACE) {
            if (!menu.backspace()) return super.keyPressed(event);
        } else if (key == InputConstants.KEY_TAB) {
            menu.moveFocus(event.hasShiftDown());
        } else if (key == InputConstants.KEY_UP) {
            menu.moveFocus(true);
        } else if (key == InputConstants.KEY_RIGHT) {
            if (!menu.openFocusedOptions()) return super.keyPressed(event);
        } else if (key == InputConstants.KEY_DOWN) {
            menu.moveFocus(false);
        } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER
                || (key == InputConstants.KEY_SPACE && !menu.isSearchFocused())) {
            if (menu.select()) onClose();
            else if (menu.consumeHudEditorRequest()) editingHud = true;
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    @Override
    public void onClose() {
        if (minecraft != null && parent != null) {
            minecraft.setScreen(parent);
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
