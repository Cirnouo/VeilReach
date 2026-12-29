package dev.veilreach;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Bit 0 = attack, bit 1 = use. Zero and blocks never get an entity hint. */
final class Cue {
    static int color(Preferences p, int mask) {
        String rgb = p.readyColor;
        if ("COLOR".equals(p.indicatorMode)) {
            if (mask == 1) rgb = p.attackColor;
            if (mask == 2) rgb = p.interactionColor;
        }
        return 0xff000000 | Preferences.number(rgb);
    }

    static void draw(GuiGraphicsExtractor g, Preferences p, int mask, int x, int y) {
        if (mask == 0) return;
        int gold = color(p,mask);
        if ("TEXT".equals(p.indicatorMode) && mask != 3) {
            g.centeredText(Minecraft.getInstance().font, mask == 1
                ? Component.translatable("veilreach.attack_only")
                : Component.translatable("veilreach.use_only"), x, y, gold);
        }
        if ("ICON".equals(p.indicatorMode)) {
            g.fill(x-6,y-1,x+7,y+12,0xcc101010);
            g.fill(x-5,y,x,y+5,(mask&1)!=0 ? gold : 0xff686868);
            g.fill(x+1,y,x+6,y+5,(mask&2)!=0 ? gold : 0xff686868);
            g.fill(x-5,y+6,x+6,y+10,0xffaaaaaa);
        }
    }
}
