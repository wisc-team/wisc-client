package com.wisc.client;

import com.wisc.client.ui.GlassCanvas;
import com.wisc.client.ui.ModArt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

/** Native items honor resource packs, durability and the player's actual equipment. */
class WidgetCanvas implements GlassCanvas {
    private static final Identifier ART = Identifier.of(WiscClientMod.MOD_ID, ModArt.TEXTURE);
    private static final Identifier ATLAS = Identifier.of(WiscClientMod.MOD_ID, TEXTURE);
    private final DrawContext g;
    private final MinecraftClient client = MinecraftClient.getInstance();
    WidgetCanvas(DrawContext graphics) { g = graphics; }

    public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, x,y,u,v,w,h,sw,sh,SIZE,HEIGHT,color);
    }
    public void hudPlayer(int x, int y, int w, int h) { WiscHudOverlay.playerModel(g, x, y, w, h); }
    public int hudWidth(String label) { return client.textRenderer.getWidth(label); }
    public void hudFill(int x, int y, int w, int h, int color) { g.fill(x, y, x+w, y+h, color); }
    public void hudLabel(String text, int x, int y, int color, boolean shadow) {
        g.drawText(client.textRenderer, text, x, y, color, shadow);
    }
    public void scaledLabel(String text, int x, int y, int color, boolean shadow, float scale) {
        var pose = g.getMatrices();
        pose.pushMatrix();
        try { pose.translate(x,y).scale(scale); hudLabel(text,0,0,color,shadow); }
        finally { pose.popMatrix(); }
    }
    public void caption(String text, int x, int y, int color) {
        var pose = g.getMatrices();
        pose.pushMatrix();
        try { pose.translate(x,y).scale(.75F); text(text,0,0,color); }
        finally { pose.popMatrix(); }
    }
    public void hudIcon(String id, int x, int y, int size, boolean item) {
        String sprite = item ? ModArt.vanillaSprite(id) : null;
        if (sprite != null) {
            g.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("minecraft", sprite), x, y, size, size);
            return;
        }
        ItemStack stack = item && client.player != null ? stack(id) : ItemStack.EMPTY;
        if (stack.isEmpty()) {
            int tile = ModArt.tile(id);
            if (tile >= 0) g.drawTexture(RenderPipelines.GUI_TEXTURED, ART, x,y,tile%10*32,tile/10*32,size,size,32,32,320,288,-1);
            return;
        }
        var pose = g.getMatrices();
        pose.pushMatrix();
        try { pose.translate(x,y).scale(size/16F); g.drawItem(stack,0,0); }
        finally { pose.popMatrix(); }
    }
    private ItemStack stack(String id) {
        var p = client.player;
        return switch (id) {
            case "held_item", "durability" -> p.getMainHandStack();
            case "off_hand" -> p.getOffHandStack();
            case "helmet" -> p.getEquippedStack(EquipmentSlot.HEAD);
            case "chest" -> p.getEquippedStack(EquipmentSlot.CHEST);
            case "legs" -> p.getEquippedStack(EquipmentSlot.LEGS);
            case "feet" -> p.getEquippedStack(EquipmentSlot.FEET);
            case "clock" -> Items.CLOCK.getDefaultStack();
            case "coordinates" -> Items.COMPASS.getDefaultStack();
            case "arrow" -> Items.ARROW.getDefaultStack();
            case "potion" -> Items.POTION.getDefaultStack();
            case "food" -> Items.COOKED_BEEF.getDefaultStack();
            case "saturation" -> Items.GOLDEN_CARROT.getDefaultStack();
            case "experience" -> Items.EXPERIENCE_BOTTLE.getDefaultStack();
            case "light_level" -> Items.TORCH.getDefaultStack();
            case "totem_pops" -> Items.TOTEM_OF_UNDYING.getDefaultStack();
            case "tnt_timer" -> Items.TNT.getDefaultStack();
            case "inventory_tracker" -> Items.CHEST.getDefaultStack();
            case "waila", "target_block" -> client.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit
                    && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK && client.world != null
                    ? client.world.getBlockState(hit.getBlockPos()).getBlock().asItem().getDefaultStack() : ItemStack.EMPTY;
            default -> ItemStack.EMPTY;
        };
    }
}
