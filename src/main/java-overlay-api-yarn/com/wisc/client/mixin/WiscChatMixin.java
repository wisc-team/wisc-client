package com.wisc.client.mixin;

import com.wisc.client.ui.GameplayTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatHud.class)
abstract class WiscChatMixin {
    @ModifyVariable(method = "addVisibleMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private ChatHudLine wisc$prefix(ChatHudLine line) {
        var state = GameplayTweaks.current();
        if (state == null) return line;
        var player = MinecraftClient.getInstance().player;
        String time = state.chat.time(line);
        int color = player == null || !state.chat.mentions() ? 0 : state.chat.marker(line.content().getString(), player.getName().getString());
        if (time.isEmpty() && color == 0) return line;
        var text = Text.empty().append(Text.literal(time).withColor(0xAAAAAA));
        if (color != 0) text.append(Text.literal("@ ").withColor(color));
        return new ChatHudLine(line.creationTick(), text.append(line.content()), line.signature(), line.indicator());
    }
}
