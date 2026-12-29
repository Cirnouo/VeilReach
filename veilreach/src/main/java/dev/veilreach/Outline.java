package dev.veilreach;

import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

record Outline(int color, float width) {
    static float strength(double distance, double reach) {
        if (reach <= 0) return 0;
        float t = (float)Math.clamp(1.0 - distance / reach, 0.0, 1.0);
        return t * t * (3.0f - 2.0f * t);
    }

    static int alpha(int far, int near, float strength) {
        return Math.round(255 * (100 - far + (far - near) * strength) / 100f);
    }

    static int textureAlpha(Settings settings, double distance, double reach) {
        var p = settings.values();
        return alpha(p.farModelTransparency, p.nearModelTransparency, strength(distance,reach));
    }

    static Outline style(Settings prefs, double distance, double reach, float progress) {
        float strength = strength(distance, reach);
        float width = 1.2f + 2.7f * strength;
        if (progress >= 1) return new Outline(0xff000000 | prefs.ready(), width + 1.7f);
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (prefs.far() >> shift) & 255;
            int b = (prefs.near() >> shift) & 255;
            rgb |= Math.round(a + (b - a) * strength) << shift;
        }
        int alpha = alpha(prefs.values().farOutlineTransparency, prefs.values().nearOutlineTransparency, strength);
        return new Outline((alpha << 24) | rgb, width + progress * 1.25f);
    }

    void draw(BlockPos pos, VoxelShape shape) {
        if ((color >>> 24) == 0) return;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) ->
            Gizmos.line(new Vec3(x + x1, y + y1, z + z1),
                        new Vec3(x + x2, y + y2, z + z2), color, width).setAlwaysOnTop());
    }
}
