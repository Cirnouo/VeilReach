package dev.veilreach;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Bit 0 lights the attack button, bit 1 lights the use button. */
final class Cue {
    static final int ATTACK=1, USE=2;
    static final float HIDDEN = -1;
    private static final int WIDTH = 13;
    static int inactive(int rgb) {
        // Keep the two halves distinguishable even if the user picks a grey lock color.
        int r=(rgb>>16)&255, green=(rgb>>8)&255, b=rgb&255;
        return Math.max(Math.max(r,green),b)<175 ? 0xffdfdfdf : 0xff686868;
    }

    static int trackColor(int rgb) {
        int brightness = 299*((rgb>>16)&255) + 587*((rgb>>8)&255) + 114*(rgb&255);
        return brightness < 135_000 ? 0xffe8e8e8 : 0xff282828;
    }

    static void draw(GuiGraphicsExtractor g, Settings settings, int mask, float progress, int x, int y) {
        int active = 0xff000000 | settings.ready();
        if (mask == 0) {
            if (progress == HIDDEN) return;
            int left = x - WIDTH / 2;
            int filled = Math.min(WIDTH - 1, Math.round(WIDTH * progress));
            g.fill(left, y+4, left+WIDTH, y+7, trackColor(active));
            if (filled > 0) g.fill(left, y+4, left+filled, y+7, active);
            return;
        }
        int dim = inactive(active);
        g.fill(x-6,y-1,x+7,y+12,0xcc101010);
        g.fill(x-5,y,x,y+5,(mask&ATTACK)!=0 ? active : dim);
        g.fill(x+1,y,x+6,y+5,(mask&USE)!=0 ? active : dim);
        g.fill(x-5,y+6,x+6,y+10,0xffaaaaaa);
    }
}
