package com.wisc.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.wisc.client.ui.GameplayTweaks;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class WiscInventoryMixin extends Screen {
    @Unique private EditBox wisc$search;
    @Shadow protected int leftPos;
    @Shadow protected int topPos;

    protected WiscInventoryMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void wisc$init(CallbackInfo ci) {
        wisc$search = null;
        var state = GameplayTweaks.current();
        if (state == null || !state.inventory.searchable()) return;
        Component hint = Component.literal("Find item");
        wisc$search = new EditBox(font, width / 2 - 68, 2, 136, 14, hint);
        wisc$search.setHint(hint);
        wisc$search.setMaxLength(48);
        wisc$search.setVisible(false);
        addRenderableWidget(wisc$search);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void wisc$key(KeyEvent event, CallbackInfoReturnable<Boolean> ci) {
        if (wisc$search == null) return;
        if (event.hasControlDown() && event.key() == InputConstants.KEY_F) {
            wisc$search.setVisible(true);
            setFocused(wisc$search);
        } else if (wisc$search.isVisible() && event.key() == InputConstants.KEY_ESCAPE) {
            wisc$search.setValue("");
            wisc$search.setVisible(false);
            if (getFocused() == wisc$search) setFocused(null);
        } else if (wisc$search.isFocused()) {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) setFocused(null);
            else wisc$search.keyPressed(event);
        } else return;
        ci.setReturnValue(true);
    }

    // 26.1 still passes pointer coordinates; 26.4 stores them on the extractor.
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("TAIL"), require = 0)
    private void wisc$slotsWithMouse(GuiGraphicsExtractor graphics, int mx, int my, float delta, CallbackInfo ci) {
        wisc$highlight(graphics);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"), require = 0)
    private void wisc$slots(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        wisc$highlight(graphics);
    }

    @Unique
    private void wisc$highlight(GuiGraphicsExtractor graphics) {
        var state = GameplayTweaks.current();
        if (state == null) return;
        var lens = state.inventory;
        String query = wisc$search == null ? "" : wisc$search.getValue().strip().toLowerCase(Locale.ROOT);
        if (query.isEmpty() && !lens.alerts()) return;
        for (var slot : ((AbstractContainerScreen<?>) (Object) this).getMenu().slots) {
            var stack = slot.getItem();
            if (!slot.isActive() || stack.isEmpty()) continue;
            int x = leftPos + slot.x, y = topPos + slot.y;
            int tint = query.isEmpty() ? 0 : lens.tint(stack.getHoverName().getString(), query);
            int warning = lens.warning(stack.getCount(), stack.getMaxStackSize(), stack.getDamageValue(), stack.getMaxDamage());
            if (tint != 0) graphics.fill(x, y, x + 16, y + 16, tint);
            if (warning != 0) graphics.fill(x, y, x + 16, y + 2, warning);
        }
    }
}
