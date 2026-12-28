package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HandledScreen.class)
abstract class WiscInventoryMixin extends Screen {
    @Unique private TextFieldWidget wisc$search;

    protected WiscInventoryMixin(Text title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void wisc$init(CallbackInfo ci) {
        wisc$search = null;
        var state = GameplayTweaks.current();
        if (state == null || !state.inventory.searchable()) return;
        Text hint = Text.literal("Find item");
        wisc$search = new TextFieldWidget(textRenderer, width / 2 - 68, 2, 136, 14, hint);
        wisc$search.setPlaceholder(hint);
        wisc$search.setMaxLength(48);
        wisc$search.setVisible(false);
        addDrawableChild(wisc$search);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void wisc$key(KeyInput event, CallbackInfoReturnable<Boolean> ci) {
        if (wisc$search == null) return;
        if (event.hasCtrl() && event.key() == GLFW.GLFW_KEY_F) {
            wisc$search.setVisible(true);
            setFocused(wisc$search);
        } else if (wisc$search.isVisible() && event.key() == GLFW.GLFW_KEY_ESCAPE) {
            wisc$search.setText("");
            wisc$search.setVisible(false);
            if (getFocused() == wisc$search) setFocused(null);
        } else if (wisc$search.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) setFocused(null);
            else wisc$search.keyPressed(event);
        } else return;
        ci.setReturnValue(true);
    }

    @Inject(method = "drawSlots", at = @At("TAIL"))
    private void wisc$slots(DrawContext graphics, int mx, int my, CallbackInfo ci) {
        var state = GameplayTweaks.current();
        if (state == null) return;
        var lens = state.inventory;
        String query = wisc$search == null ? "" : wisc$search.getText().strip().toLowerCase(Locale.ROOT);
        if (query.isEmpty() && !lens.alerts()) return;
        for (var slot : ((HandledScreen<?>) (Object) this).getScreenHandler().slots) {
            var stack = slot.getStack();
            if (!slot.isEnabled() || stack.isEmpty()) continue;
            int tint = query.isEmpty() ? 0 : lens.tint(stack.getName().getString(), query);
            int warning = lens.warning(stack.getCount(), stack.getMaxCount(), stack.getDamage(), stack.getMaxDamage());
            if (tint != 0) graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, tint);
            if (warning != 0) graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 2, warning);
        }
    }
}
