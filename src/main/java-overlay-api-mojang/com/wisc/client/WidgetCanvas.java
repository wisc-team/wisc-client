package com.wisc.client;

import com.wisc.client.ui.GlassCanvas;
import com.wisc.client.ui.ModArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

class WidgetCanvas implements GlassCanvas {
    private static final Identifier ART = Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, ModArt.TEXTURE);
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(WiscClientMod.MOD_ID, TEXTURE);
    private final GuiGraphicsExtractor g;
    private final Minecraft client = Minecraft.getInstance();
    WidgetCanvas(GuiGraphicsExtractor graphics) { g = graphics; }

    public void blit(int x, int y, int w, int h, int u, int v, int sw, int sh, int color) {
        WiscHudOverlay.texture(g, ATLAS, x,y,u,v,w,h,sw,sh,SIZE,HEIGHT,color);
    }
    public void hudPlayer(int x, int y, int w, int h) { WiscHudOverlay.playerModel(g, x, y, w, h); }
    public int hudWidth(String label) { return client.font.width(label); }
    public void hudFill(int x, int y, int w, int h, int color) { g.fill(x, y, x+w, y+h, color); }
    public void hudLabel(String text, int x, int y, int color, boolean shadow) {
        g.text(client.font, text, x, y, color, shadow);
    }
    public void scaledLabel(String text, int x, int y, int color, boolean shadow, float scale) {
        var pose = g.pose();
        pose.pushMatrix();
        try { pose.translate(x,y).scale(scale); hudLabel(text,0,0,color,shadow); }
        finally { pose.popMatrix(); }
    }
    public void caption(String text, int x, int y, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        try { pose.translate(x,y).scale(.75F); text(text,0,0,color); }
        finally { pose.popMatrix(); }
    }
    public void hudIcon(String id, int x, int y, int size, boolean item) {
        String sprite = item ? ModArt.vanillaSprite(id) : null;
        if (sprite != null) {
            WiscHudOverlay.sprite(g, Identifier.fromNamespaceAndPath("minecraft", sprite), x, y, size);
            return;
        }
        ItemStack stack = item && client.player != null ? stack(id) : ItemStack.EMPTY;
        if (stack.isEmpty()) {
            int tile = ModArt.tile(id);
            if (tile >= 0) WiscHudOverlay.texture(g, ART, x,y,tile%10*32,tile/10*32,size,size,32,32,320,288,-1);
            return;
        }
        var pose = g.pose();
        pose.pushMatrix();
        try { pose.translate(x,y).scale(size/16F); g.item(stack,0,0); }
        finally { pose.popMatrix(); }
    }
    private ItemStack stack(String id) {
        var p = client.player;
        return switch (id) {
            case "held_item", "durability" -> p.getMainHandItem();
            case "off_hand" -> p.getOffhandItem();
            case "helmet" -> p.getItemBySlot(EquipmentSlot.HEAD);
            case "chest" -> p.getItemBySlot(EquipmentSlot.CHEST);
            case "legs" -> p.getItemBySlot(EquipmentSlot.LEGS);
            case "feet" -> p.getItemBySlot(EquipmentSlot.FEET);
            case "clock" -> Items.CLOCK.getDefaultInstance();
            case "coordinates" -> Items.COMPASS.getDefaultInstance();
            case "arrow" -> Items.ARROW.getDefaultInstance();
            case "potion" -> Items.POTION.getDefaultInstance();
            case "food" -> Items.COOKED_BEEF.getDefaultInstance();
            case "saturation" -> Items.GOLDEN_CARROT.getDefaultInstance();
            case "experience" -> Items.EXPERIENCE_BOTTLE.getDefaultInstance();
            case "light_level" -> Items.TORCH.getDefaultInstance();
            case "totem_pops" -> Items.TOTEM_OF_UNDYING.getDefaultInstance();
            case "tnt_timer" -> Items.TNT.getDefaultInstance();
            case "inventory_tracker" -> Items.CHEST.getDefaultInstance();
            case "waila", "target_block" -> client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                    && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && client.level != null
                    ? client.level.getBlockState(hit.getBlockPos()).getBlock().asItem().getDefaultInstance() : ItemStack.EMPTY;
            default -> ItemStack.EMPTY;
        };
    }
}
