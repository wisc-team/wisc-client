package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
abstract class WiscChatMixin {
    @ModifyVariable(method = "addMessageToDisplayQueue", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private GuiMessage wisc$prefix(GuiMessage line) {
        var state = GameplayTweaks.current();
        if (state == null) return line;
        var player = Minecraft.getInstance().player;
        String time = state.chat.time(line);
        int color = player == null || !state.chat.mentions() ? 0 : state.chat.marker(line.content().getString(), player.getName().getString());
        if (time.isEmpty() && color == 0) return line;
        var text = Component.empty().append(Component.literal(time).withColor(0xAAAAAA));
        if (color != 0) text.append(Component.literal("@ ").withColor(color));
        return new GuiMessage(line.addedTime(), text.append(line.content()), line.signature(), line.source(), line.tag());
    }
}
