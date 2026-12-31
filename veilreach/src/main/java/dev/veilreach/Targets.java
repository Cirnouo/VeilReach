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

        boolean hidden(BlockPos pos, VoxelShape shape, double reach) {
            Vec3 offset = Vec3.atLowerCornerOf(pos);
            Hit center = toward(offset.add(shape.bounds().getCenter()), reach);
            if (center.hiddenAt(pos)) return true;
            boolean centerHit = center.result() != null;
            boolean fullBlock = Block.isShapeFullBlock(shape);
            if (fullBlock && centerHit) return false;

            List<AABB> boxes = shape.toAabbs();
            Vec3 localEye = eye.subtract(offset);
            // Keep the existing fallback for hollow shapes when the center misses.
            // For an inconclusive hit, reserve some of the new budget for corners.
            int nearestCount = centerHit ? Math.min(8, boxes.size()) : boxes.size();
            for (int i = 0; i < nearestCount; i++) {
                AABB box = boxes.get(i);
                Vec3 nearest = new Vec3(Math.clamp(localEye.x, box.minX, box.maxX),
                    Math.clamp(localEye.y, box.minY, box.maxY), Math.clamp(localEye.z, box.minZ, box.maxZ));
                Vec3 inside = nearest.lerp(box.getCenter(), 0.001);
                if (toward(offset.add(inside), reach).hiddenAt(pos)) return true;
            }
            if (fullBlock) return false;

            // The center can go through a gap or stop at a nearer checked target.
            // Probe inset corners too, keeping extra work bounded for multipart outlines.
            int probes = centerHit ? 16 - nearestCount : 16;
            for (AABB box : boxes) {
                Vec3 middle = box.getCenter();
                for (int corner = 0; corner < 8; corner++) {
                    if (probes-- == 0) return false;
                    Vec3 point = new Vec3((corner & 1) == 0 ? box.minX : box.maxX,
                        (corner & 2) == 0 ? box.minY : box.maxY, (corner & 4) == 0 ? box.minZ : box.maxZ);
                    if (toward(offset.add(point.lerp(middle, 0.001)), reach).hiddenAt(pos)) return true;
                }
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
