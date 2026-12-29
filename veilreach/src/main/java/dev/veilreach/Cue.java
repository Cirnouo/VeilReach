package dev.veilreach;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Bit 0 lights the attack button, bit 1 lights the use button. */
final class Cue {
    static final int ATTACK=1, USE=2;
    static int inactive(int rgb) {
        // Keep the two halves distinguishable even if the user picks a grey lock color.
        int r=(rgb>>16)&255, green=(rgb>>8)&255, b=rgb&255;
        return Math.max(Math.max(r,green),b)<175 ? 0xffdfdfdf : 0xff686868;
    }

    static void draw(GuiGraphicsExtractor g, Settings settings, int mask, int x, int y) {
        if (mask == 0) return;
        int active = 0xff000000 | settings.ready();
        int dim = inactive(active);
        g.fill(x-6,y-1,x+7,y+12,0xcc101010);
        g.fill(x-5,y,x,y+5,(mask&ATTACK)!=0 ? active : dim);
        g.fill(x+1,y,x+6,y+5,(mask&USE)!=0 ? active : dim);
        g.fill(x-5,y+6,x+6,y+10,0xffaaaaaa);
    }
}
