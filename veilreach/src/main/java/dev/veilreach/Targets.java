package dev.veilreach;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Selects targets by their outlines and reads handler metadata without running use callbacks. */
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

    record Candidate(Entity entity, AABB box, AABB pickBox, boolean allowed) {}

    record Hit(HitResult result, boolean occluded) {
        boolean hiddenAt(BlockPos pos) {
            return occluded && result instanceof BlockHitResult block && block.getBlockPos().equals(pos);
        }
    }

    record Sight(BlockGetter world, CollisionContext context, Vec3 eye, List<Candidate> pickable) {
        Hit trace(Vec3 end, Entity ignored) {
            BlockRay ray = new BlockRay(world, context, eye, end);
            BlockHitResult block = BlockGetter.traverseBlocks(eye, end, ray, BlockRay::visit, r -> null);
            Vec3 limit = block == null ? end : block.getLocation();
            double best = eye.distanceToSqr(limit);
            if (best == 0) return new Hit(block, false);
            double minX = Math.min(eye.x, limit.x), maxX = Math.max(eye.x, limit.x);
            double minY = Math.min(eye.y, limit.y), maxY = Math.max(eye.y, limit.y);
            double minZ = Math.min(eye.z, limit.z), maxZ = Math.max(eye.z, limit.z);
            double occluder = ray.occluder;
            Entity nearest = null;
            Vec3 location = null;

            for (Candidate candidate : pickable) {
                if (candidate.entity() == ignored) continue;
                AABB box = candidate.pickBox();
                if (box.maxX < minX || box.minX > maxX || box.maxY < minY || box.minY > maxY
                    || box.maxZ < minZ || box.minZ > maxZ) continue;
                Vec3 point = box.contains(eye) ? eye : box.clip(eye, limit).orElse(null);
                if (point == null) continue;
                double distance = eye.distanceToSqr(point);
                if (distance >= best) continue;
                if (candidate.allowed()) {
                    best = distance;
                    nearest = candidate.entity();
                    location = point;
                } else {
                    occluder = Math.min(occluder, distance);
                }
            }
            return new Hit(nearest == null ? block : new EntityHitResult(nearest, location), occluder < best);
        }

        // An off-axis target may have a hollow outline. Sample its component boxes
        // if the center ray finds no target.
        boolean hidden(BlockPos pos, VoxelShape shape, double reach) {
            Vec3 offset = Vec3.atLowerCornerOf(pos);
            Hit center = toward(offset.add(shape.bounds().getCenter()), reach);
            if (center.result() != null) return center.hiddenAt(pos);

            for (AABB box : shape.toAabbs()) {
                Vec3 nearest = new Vec3(Math.clamp(eye.x - pos.getX(), box.minX, box.maxX),
                    Math.clamp(eye.y - pos.getY(), box.minY, box.maxY), Math.clamp(eye.z - pos.getZ(), box.minZ, box.maxZ));
                Vec3 inside = nearest.lerp(box.getCenter(), 0.001);
                if (toward(offset.add(inside), reach).hiddenAt(pos)) return true;
            }
            return false;
        }

        private Hit toward(Vec3 point, double reach) {
            Vec3 delta = point.subtract(eye);
            double length = delta.length();
            if (length < 1.0e-6) return new Hit(null, false);
            return trace(length <= reach ? point : eye.add(delta.scale(reach / length)), null);
        }
    }

    // Traverse vanilla's block cells using each state's actual outline shape.
    private static final class BlockRay {
        private final BlockGetter world;
        private final CollisionContext context;
        private final Vec3 eye, end;
        private double occluder = Double.POSITIVE_INFINITY;

        BlockRay(BlockGetter world, CollisionContext context, Vec3 eye, Vec3 end) {
            this.world = world;
            this.context = context;
            this.eye = eye;
            this.end = end;
        }

        BlockHitResult visit(BlockPos pos) {
            BlockState state = world.getBlockState(pos);
            if (state.isAir()) return null;
            VoxelShape shape = state.getShape(world, pos, context);
            if (shape.isEmpty()) return null;
            BlockHitResult hit = world.clipWithInteractionOverride(eye, end, pos, shape, state);
            if (hit == null) return null;
            if (VeilReach.allowed().accepts(state)) return hit.withPosition(pos.immutable());
            occluder = Math.min(occluder, eye.distanceToSqr(hit.getLocation()));
            return null;
        }
    }
}
