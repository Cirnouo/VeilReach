package dev.veilreach;

import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

record Outline(int color, float width) {
    static float strength(double distance, double reach) {
        float t = (float)Math.clamp(1.0 - distance / reach, 0.0, 1.0);
        return t * t * (3.0f - 2.0f * t);
    }

    static int textureAlpha(double distance, double reach) {
        return Math.round(40 + 205 * strength(distance, reach));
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
        int alpha = Math.min(248, Math.round(54 + 173 * strength + 48 * progress));
        return new Outline((alpha << 24) | rgb, width + progress * 1.25f);
    }

    void draw(BlockPos pos, VoxelShape shape) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) ->
            Gizmos.line(new Vec3(x + x1, y + y1, z + z1),
                        new Vec3(x + x2, y + y2, z + z2), color, width).setAlwaysOnTop());
    }
}
