package dev.veilreach;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Probes only shape and handler metadata, never runs use callbacks to discover blocks. */
final class Targets {
    private Targets() {}

    // 26.3 uses the named methods at runtime. Cache once per concrete type, including
    // inherited handlers (e.g. trapped chests) and third-party subclasses.
    private static final ClassValue<Boolean> HANDLERS = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Block.class; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("useWithoutItem", BlockState.class, Level.class, BlockPos.class,
                        Player.class, BlockHitResult.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
                try {
                    c.getDeclaredMethod("useItemOn", ItemStack.class, BlockState.class, Level.class,
                        BlockPos.class, Player.class, InteractionHand.class, BlockHitResult.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
            }
            return false;
        }
    };

    static boolean interactive(BlockState state) {
        if (state.isAir()) return false;
        Block b = state.getBlock();
        if (b instanceof DoorBlock door) return door.type().canOpenByHand();
        if (b == Blocks.IRON_TRAPDOOR) return false;
        return HANDLERS.get(b.getClass());
    }

    record Hit(BlockHitResult result, Block block, boolean behindWall) {
        BlockPos pos() { return result.getBlockPos(); }
        boolean hiddenAt(BlockPos pos) { return behindWall && pos().equals(pos); }
    }

    // Walk the same cells as vanilla's block pick. A cell counts only if the ray
    // intersects its OUTLINE shape. Skip unchecked targets only behind a wall.
    static Hit trace(BlockGetter world, CollisionContext context, Vec3 eye, Vec3 end) {
        Ray ray = new Ray(world, context, eye, end);
        return BlockGetter.traverseBlocks(eye, end, ray, Ray::visit, r -> null);
    }

    // For an entity, only the part of the ray before its first surface counts.
    static boolean wallOnly(BlockGetter world, CollisionContext context, Vec3 eye, Vec3 end) {
        Ray ray = new Ray(world, context, eye, end);
        Hit hit = BlockGetter.traverseBlocks(eye, end, ray, Ray::visit, r -> null);
        return hit == null && ray.wall;
    }

    private static final class Ray {
        private final BlockGetter world;
        private final CollisionContext context;
        private final Vec3 eye, end;
        private boolean wall;

        Ray(BlockGetter world, CollisionContext context, Vec3 eye, Vec3 end) {
            this.world = world;
            this.context = context;
            this.eye = eye;
            this.end = end;
        }

        Hit visit(BlockPos pos) {
            BlockState state = world.getBlockState(pos);
            if (state.isAir()) return null;
            VoxelShape shape = state.getShape(world, pos, context);
            if (shape.isEmpty()) return null;
            BlockHitResult hit = world.clipWithInteractionOverride(eye, end, pos, shape, state);
            if (hit == null) return null;
            if (!VeilReach.allowed().accepts(state)) {
                if (!wall && interactive(state)) return new Hit(hit.withPosition(pos.immutable()), state.getBlock(), false);
                wall = true;
                return null;
            }
            return new Hit(hit.withPosition(pos.immutable()), state.getBlock(), wall);
        }
    }

    // For an off-axis outline, sample the center of the actual outline shape.
    // Hollow blocks may have an empty center. Try their component boxes as well.
    static boolean hidden(BlockGetter world, CollisionContext ctx, Vec3 eye, BlockPos pos,
                          VoxelShape shape, double reach) {
        Vec3 offset = Vec3.atLowerCornerOf(pos);
        Hit hit = toward(world, ctx, eye, offset.add(shape.bounds().getCenter()), reach);
        if (hit != null && hit.pos().equals(pos)) return hit.behindWall();
        if (hit != null) return false;
        for (AABB box : shape.toAabbs()) {
            Vec3 nearest = new Vec3(Math.clamp(eye.x - pos.getX(), box.minX, box.maxX),
                Math.clamp(eye.y - pos.getY(), box.minY, box.maxY), Math.clamp(eye.z - pos.getZ(), box.minZ, box.maxZ));
            Vec3 inside = nearest.lerp(box.getCenter(), 0.001);
            hit = toward(world, ctx, eye, offset.add(inside), reach);
            if (hit != null && hit.hiddenAt(pos)) return true;
        }
        return false;
    }

    private static Hit toward(BlockGetter world, CollisionContext ctx, Vec3 eye, Vec3 point, double reach) {
        Vec3 delta = point.subtract(eye);
        double len = delta.length();
        if (len < 1.0e-6) return null;
        return trace(world, ctx, eye, len <= reach ? point : eye.add(delta.scale(reach / len)));
    }
}
